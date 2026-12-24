package com.neuroloop.neuroloop.navigation.map

import com.neuroloop.neuroloop.navigation.direct.DirectBandConfig
import com.neuroloop.neuroloop.navigation.direct.DirectBandLink
import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.BitmapFactory
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.neuroloop.neuroloop.navigation.Maneuver
import com.neuroloop.neuroloop.navigation.NavigationRepository
import com.neuroloop.neuroloop.navigation.SharedRoute
import com.neuroloop.neuroloop.navigation.TravelMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Dịch vụ nền của chế độ "Bản đồ trên Mi Band":
 * GPS → bám tuyến OSRM → vẽ khung 192×490 → gửi PNG theo khúc qua Mi Fitness → chờ vòng tay xác nhận → lặp.
 */
class MapNavigationService : Service() {

    companion object {
        private const val ACTION_START = "com.neuroloop.neuroloop.map.START"
        private const val ACTION_STOP = "com.neuroloop.neuroloop.map.STOP"
        private const val ACTION_LAUNCH_BAND = "com.neuroloop.neuroloop.map.LAUNCH_BAND"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_ADDRESS = "address"
        private const val EXTRA_URL = "url"
        private const val EXTRA_QUERY = "query"
        private const val EXTRA_MODE = "mode"
        private const val EXTRA_FOLLOW = "follow_maps"

        private const val CHANNEL_ID = "neuroloop_band_map_service"
        private const val NOTIFICATION_ID = 77_010

        private const val MIN_FRAME_INTERVAL_MS = 1_500L
        private const val ACK_TIMEOUT_MS = 8_000L
        private const val IDLE_REFRESH_MS = 10_000L
        /** Lúc bắt đầu: điểm xuất phát của lộ trình chia sẻ ở gần → coi như đã ở đó. */
        private const val START_STOP_RADIUS = 150.0
        private const val PASSED_STOP_RADIUS = 60.0

        fun start(context: Context, route: SharedRoute, mode: TravelMode) {
            val intent = Intent(context, MapNavigationService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_TITLE, route.title)
                .putExtra(EXTRA_ADDRESS, route.address)
                .putExtra(EXTRA_URL, route.url)
                .putExtra(EXTRA_QUERY, route.navigationQuery)
                .putExtra(EXTRA_MODE, mode.name)
                .putExtra(EXTRA_FOLLOW, route.followMaps)
            ContextCompat.startForegroundService(context, intent)
        }

        /** Mở lại app trên vòng tay (sau khi người dùng đã thoát). Chỉ có tác dụng khi đang dẫn đường. */
        fun launchOnBand(context: Context) {
            if (!MapSessionRepository.isRunning) return
            context.startService(Intent(context, MapNavigationService::class.java).setAction(ACTION_LAUNCH_BAND))
        }

        fun stop(context: Context) {
            context.startService(Intent(context, MapNavigationService::class.java).setAction(ACTION_STOP))
        }

        fun hasLocationPermission(context: Context) =
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var session: Job? = null

    private lateinit var link: BandLink
    private lateinit var tiles: TileCache
    private val bandRenderer = NavMapRenderer(NavMapRenderer.Layout.BAND)
    private lateinit var phoneRenderer: NavMapRenderer
    /** Mỗi phiên dẫn đường tự mở app trên vòng tay đúng một lần; người dùng thoát thì thôi. */
    @Volatile private var presence = BandAppPresence()
    private var wakeLock: PowerManager.WakeLock? = null
    private var locationManager: LocationManager? = null

    // ---- trạng thái phiên (chỉ sửa trên luồng của scope, trừ các biến @Volatile)
    @Volatile private var location: Location? = null
    @Volatile private var linkReady = false
    @Volatile private var awaitingAck = -1
    @Volatile private var forceFrame = true

    private var destination: LatLng? = null
    /** Điểm dừng còn lại của lộ trình Google Maps (không gồm điểm đến), theo thứ tự. */
    private val stops = ArrayList<LatLng>()
    private var mode = TravelMode.MOTORBIKE
    private var route: Route? = null
    private var tracker: RouteTracker? = null
    private var heading = 0.0
    private var frameId = 0
    private var lastSendAt = 0L
    private var lastSignature: String? = null
    private var lastPhoneAt = 0L
    private var lastPhoneSignature: String? = null
    @Volatile private var phoneTilesLoading = false
    private var offRouteCount = 0
    private var lastRouteAt = 0L
    private var routing = false
    private var arrivedAt = 0L
    /** Lời chia sẻ không có điểm đến → không tự tính tuyến, hiện chỉ dẫn của Google Maps (xem [FollowGuidance]). */
    private var followMaps = false
    /** Lần cuối còn thấy chỉ dẫn của Google Maps (chế độ theo Maps). */
    private var followSeenAt = 0L
    private val alerter = TurnAlerter()
    /** Giá trị "giữ sáng" đã gửi cho app vòng tay (null = chưa gửi / app vừa mở lại). */
    @Volatile private var sentKeepScreen: Boolean? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        NavigationRepository.init(applicationContext)
        MapSessionRepository.init(applicationContext)
        tiles = TileCache(applicationContext)
        phoneRenderer = NavMapRenderer(
            NavMapRenderer.Layout.phone(resources.displayMetrics.widthPixels.coerceIn(360, 1080)),
            buffers = 2, // giao diện còn đang vẽ ảnh trước khi dịch vụ vẽ ảnh sau
        )
        BandLinkMonitor.release() // kết nối thẳng chỉ cho một phiên: nhường cho dịch vụ
        openLink()
    }

    private val mainHandler by lazy { android.os.Handler(android.os.Looper.getMainLooper()) }

    private fun openLink() {
        val l = BandLinks.create(applicationContext)
        link = l
        l.setOnMessage(::onBandMessage)
        l.connect { state, detail ->
            // Mi Fitness không cho app gửi tin mà đã có auth key → nhớ lại và chuyển sang nối thẳng (như tab Navi)
            if (LinkRoute.shouldFallBackToDirect(state, DirectBandConfig.isConfigured(applicationContext), viaMiFitness = l !is DirectBandLink)) {
                DirectBandConfig.setMiFitnessBlocked(applicationContext, true)
                MapSessionRepository.link(BandLinkState.CONNECTING, "Mi Fitness không cho kết nối — chuyển sang nối thẳng…", l.trace)
                mainHandler.post {
                    if (link === l) {
                        l.close()
                        openLink()
                    }
                }
                return@connect
            }
            linkReady = state == BandLinkState.READY
            MapSessionRepository.link(state, detail, l.trace)
            if (linkReady) {
                forceFrame = true
                awaitingAck = -1
                // Trước đây mỗi lần kết nối lại đều mở app → người dùng thoát xong app lại bật lên.
                if (presence.onLinkReady()) link.launchWearApp()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_LAUNCH_BAND) {
            if (session == null) {
                stopSelf()
                return START_NOT_STICKY
            }
            presence.onManualLaunch()
            MapSessionRepository.bandAppOpen(null)
            forceFrame = true
            awaitingAck = -1
            if (linkReady) link.launchWearApp()
            return START_NOT_STICKY
        }
        startInForeground()
        if (!hasLocationPermission(this)) {
            MapSessionRepository.status("Thiếu quyền vị trí")
            stopSelf()
            return START_NOT_STICKY
        }
        val shared = SharedRoute(
            id = System.currentTimeMillis(),
            title = intent?.getStringExtra(EXTRA_TITLE) ?: "Điểm đến",
            address = intent?.getStringExtra(EXTRA_ADDRESS),
            url = intent?.getStringExtra(EXTRA_URL),
            navigationQuery = intent?.getStringExtra(EXTRA_QUERY),
            sharedAt = System.currentTimeMillis(),
            followMaps = intent?.getBooleanExtra(EXTRA_FOLLOW, false) == true,
        )
        mode = intent?.getStringExtra(EXTRA_MODE)
            ?.let { runCatching { TravelMode.valueOf(it) }.getOrNull() } ?: TravelMode.MOTORBIKE

        acquireWakeLock()
        startLocationUpdates()
        session?.cancel()
        // Phiên mới (tuyến mới) → được mở app trên vòng tay lại một lần
        presence = BandAppPresence()
        if (linkReady && presence.onLinkReady()) link.launchWearApp()
        session = scope.launch { runSession(shared) }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        session?.cancel()
        locationManager?.removeUpdates(locationListener)
        // Báo vòng tay kết thúc (cố gửi nhanh trước khi huỷ scope)
        val l = link
        CoroutineScope(Dispatchers.Default).launch {
            withTimeoutOrNull(3_000) { l.send(BandProtocol.end()) }
            l.close()
        }
        scope.cancel()
        wakeLock?.let { if (it.isHeld) it.release() }
        MapSessionRepository.stopped()
        super.onDestroy()
    }

    // ------------------------------------------------------------------ phiên dẫn đường

    private suspend fun runSession(shared: SharedRoute) {
        MapSessionRepository.started(shared.title)
        resetSession()
        followMaps = shared.followMaps
        followSeenAt = 0L

        if (followMaps) {
            // "Tiến độ chuyến đi": không có điểm đến → không tự tính tuyến, theo chỉ dẫn của Google Maps
            destination = null
            stops.clear()
            MapSessionRepository.routeSource(FollowGuidance.SOURCE)
        } else if (!resolveShared(shared)) {
            return
        }

        status("Đang chờ GPS…")
        val firstFix = withTimeoutOrNull(90_000) {
            while (location == null) delay(300)
            location
        }
        if (firstFix == null) {
            status("Không bắt được GPS — ra chỗ thoáng và thử lại")
            return
        }

        if (!followMaps) {
            val start = LatLng(firstFix.latitude, firstFix.longitude)
            dropPassedStops(start, START_STOP_RADIUS)
            if (!computeRoute(start, null)) return
        }
        status("Đang dẫn đường")

        while (scope.isActive) {
            try {
                tick()
            } catch (t: Throwable) {
                status("Lỗi: ${t.message}")
            }
            if (followMaps && FollowGuidance.ended(followSeenAt, System.currentTimeMillis())) {
                status("Google Maps đã dừng dẫn đường")
                stopSelf()
                return
            }
            if (arrivedAt > 0 && System.currentTimeMillis() - arrivedAt > 25_000) {
                stopSelf()
                return
            }
            delay(400)
        }
    }

    /** Đọc toạ độ điểm đến / các điểm của lộ trình được chia sẻ. */
    private suspend fun resolveShared(shared: SharedRoute): Boolean {
        status("Đang đọc lộ trình Google Maps…")
        val resolved = withContext(Dispatchers.IO) {
            runCatching { DestinationResolver.resolveRoute(shared) }.getOrNull()
        }
        if (resolved == null) {
            status("Không tìm được toạ độ \"${shared.title}\"")
            return false
        }
        destination = resolved.destination
        stops.clear()
        stops.addAll(resolved.waypoints.dropLast(1))
        resolved.mode?.let { mode = it }
        val source = if (resolved.fromGoogleRoute) {
            "Theo lộ trình Google Maps · ${resolved.waypoints.size} điểm"
        } else {
            "Theo điểm đến đã chọn"
        }
        MapSessionRepository.routeSource(source)
        return true
    }

    private fun resetSession() {
        route = null
        tracker = null
        frameId = 0
        lastSendAt = 0
        lastSignature = null
        lastPhoneSignature = null
        lastPhoneAt = 0
        offRouteCount = 0
        arrivedAt = 0
        alerter.reset()
        sentKeepScreen = null
        forceFrame = true
        awaitingAck = -1
    }

    /**
     * Tuyến đi từ vị trí hiện tại qua các điểm dừng còn lại của lộ trình Google Maps tới điểm đến,
     * đúng thứ tự trong link chia sẻ.
     */
    private suspend fun computeRoute(from: LatLng, bearing: Double?): Boolean {
        val dest = destination ?: return false
        routing = true
        lastRouteAt = System.currentTimeMillis()
        val points = listOf(from) + stops + dest
        val result = withContext(Dispatchers.IO) {
            runCatching { OsrmClient.fetch(points, mode, bearing) }
        }
        routing = false
        val r = result.getOrElse {
            status("Không tính được tuyến: ${it.message}")
            return false
        }
        route = r
        tracker = RouteTracker(r)
        offRouteCount = 0
        forceFrame = true
        return true
    }

    /** Những gì bản đồ hiện ở một nhịp (chung cho điện thoại và vòng tay). */
    private class Guidance(
        val maneuver: Maneuver,
        val distanceText: String,
        val instruction: String,
        val thenManeuver: Maneuver?,
        val durationText: String,
        val detailText: String,
        val turnProgress: Float?,
        val ahead: List<LatLng>,
        val nextManeuverPoint: LatLng?,
    )

    private suspend fun tick() {
        val loc = location ?: return
        val now = System.currentTimeMillis()
        val pos = LatLng(loc.latitude, loc.longitude)
        val g = (if (followMaps) followGuidance(loc, now) else routeGuidance(loc, pos, now)) ?: return
        render(loc, pos, now, g)
    }

    private suspend fun onArrived(now: Long) {
        if (arrivedAt != 0L) return
        arrivedAt = now
        if (MapSessionRepository.state.value.display.vibration != VibrationMode.OFF) sendBuzz(long = true)
        status("Đã đến nơi")
    }

    /** Chế độ theo Google Maps: bản đồ quanh vị trí hiện tại, chữ và mũi tên lấy từ thông báo của Maps. */
    private suspend fun followGuidance(loc: Location, now: Long): Guidance {
        val google = NavigationRepository.state.value.current
        if (google != null) followSeenAt = now
        if (loc.hasBearing() && loc.hasSpeed() && loc.speed > 1.5f) heading = loc.bearing.toDouble()
        val v = FollowGuidance.view(google)
        if (v.arrived) onArrived(now) else maybeAlert(v.maneuver, v.instruction, v.distanceMeters)
        return Guidance(
            maneuver = v.maneuver,
            distanceText = v.distanceText,
            instruction = v.instruction,
            thenManeuver = null,
            durationText = if (v.arrived) "Đã đến nơi" else v.durationText,
            detailText = FollowGuidance.SOURCE,
            turnProgress = null,
            ahead = emptyList(),
            nextManeuverPoint = null,
        )
    }

    /** Tuyến tự tính (OSRM) theo lộ trình chia sẻ; null = nhịp này không vẽ (đang tính lại tuyến…). */
    private suspend fun routeGuidance(loc: Location, pos: LatLng, now: Long): Guidance? {
        val r = route ?: return null
        val t = tracker ?: return null
        dropPassedStops(pos, PASSED_STOP_RADIUS)
        val st = t.update(pos)

        // ---- lệch tuyến → tính lại
        val limit = max(40.0, if (loc.hasAccuracy()) loc.accuracy * 1.5 else 40.0)
        offRouteCount = if (st.offRouteMeters > limit) offRouteCount + 1 else 0
        if (offRouteCount >= 3 && !routing && now - lastRouteAt > 15_000) {
            status("Lệch tuyến — đang tính lại…")
            val h = if (loc.hasBearing() && loc.speed > 2) loc.bearing.toDouble() else null
            if (computeRoute(pos, h)) status("Đang dẫn đường")
            return null
        }

        // ---- hướng bản đồ: hướng di chuyển GPS, đứng yên thì theo hướng tuyến
        heading = when {
            loc.hasBearing() && loc.hasSpeed() && loc.speed > 1.5f -> loc.bearing.toDouble()
            st.offRouteMeters < 25 -> st.routeBearing
            else -> heading
        }

        // ---- chỉ dẫn: ưu tiên chữ của Google Maps nếu Maps đang dẫn đường
        val google = NavigationRepository.state.value.current?.takeIf { now - it.updatedAt < 8_000 }
        val arrived = st.remaining < 25 || destination?.let { Geo.distance(pos, it) < 25 } == true
        val maneuver: Maneuver
        val distanceText: String
        val distanceMeters: Int?
        val instruction: String
        when {
            arrived -> {
                maneuver = Maneuver.ARRIVE
                distanceText = "Đến nơi"
                distanceMeters = 0
                instruction = MapSessionRepository.state.value.destinationTitle ?: ""
                onArrived(now)
            }
            google != null -> {
                maneuver = google.maneuver
                distanceText = google.distanceText ?: Geo.formatDistance(st.distanceToNextStep)
                distanceMeters = google.distanceMeters
                instruction = google.instruction
            }
            else -> {
                val step = st.nextStep
                maneuver = step?.maneuver ?: Maneuver.STRAIGHT
                distanceText = Geo.formatDistance(st.distanceToNextStep)
                distanceMeters = st.distanceToNextStep.roundToInt()
                instruction = step?.instruction ?: "Đi theo tuyến"
            }
        }

        if (!arrived) maybeAlert(maneuver, instruction, distanceMeters)

        // "Sau đó": lần rẽ kế tiếp nữa cách lần rẽ sắp tới < 250 m (chỉ biết khi dùng chỉ dẫn OSRM)
        val thenManeuver = if (google == null && !arrived) {
            st.nextStep?.let { next ->
                val after = r.steps.getOrNull(r.steps.indexOf(next) + 1)
                after?.takeIf { r.cumulative[it.index] - r.cumulative[next.index] < 250 }?.maneuver
            }
        } else null
        val avgSpeed = max(r.distance / max(r.duration, 1.0), 1.0)
        val remainingSec = st.remaining / avgSpeed
        val eta = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now + (remainingSec * 1000).toLong()))
        // Tiến độ tới chỗ rẽ: phần đã đi của đoạn từ chỗ rẽ trước tới chỗ rẽ kế tiếp
        val turnProgress = st.nextStep?.let { next ->
            val idx = r.steps.indexOf(next)
            val start = if (idx > 0) r.cumulative[r.steps[idx - 1].index] else 0.0
            val len = r.cumulative[next.index] - start
            if (len > 1) (1.0 - st.distanceToNextStep / len).toFloat().coerceIn(0f, 1f) else null
        } ?: if (r.length > 1) (st.along / r.length).toFloat().coerceIn(0f, 1f) else null

        val ahead = ArrayList<LatLng>()
        ahead += st.snapped
        val limitAlong = st.along + 3_000
        var i = st.segment + 1
        while (i < r.points.size && r.cumulative[i] <= limitAlong) ahead += r.points[i++]
        if (i < r.points.size) ahead += r.points[i]

        return Guidance(
            maneuver = maneuver,
            distanceText = distanceText,
            instruction = instruction,
            thenManeuver = thenManeuver,
            durationText = if (arrived) "Đã đến nơi" else NavText.duration(remainingSec),
            detailText = "${Geo.formatDistance(st.remaining)} · $eta",
            turnProgress = turnProgress,
            ahead = ahead,
            nextManeuverPoint = if (google == null) st.nextStep?.let { r.points[it.index] } else null,
        )
    }

    /** Vẽ bản đồ điện thoại và gửi khung lên vòng tay khi cần. */
    private suspend fun render(loc: Location, pos: LatLng, now: Long, g: Guidance) {
        val distanceText = g.distanceText
        val instruction = g.instruction
        val thenManeuver = g.thenManeuver
        val turnProgress = g.turnProgress

        // ---- dữ liệu chung cho bản đồ điện thoại và vòng tay
        val settings = MapSessionRepository.state.value
        val theme = settings.themeMode.resolve(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
        val showTiles = settings.showMapTiles
        val zoom = when {
            mode == TravelMode.WALKING -> 17
            loc.hasSpeed() && loc.speed > 16f -> 15
            else -> 16
        }
        val speedKmh = if (loc.hasSpeed() && loc.speed > 0.8f) (loc.speed * 3.6f).roundToInt() else null
        val display = settings.display
        val clock = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now))

        fun frame(style: TileStyle, shown: BandDisplaySettings) = NavMapRenderer.Frame(
            position = pos,
            bearing = heading,
            zoom = zoom,
            routeAhead = g.ahead,
            nextManeuverPoint = g.nextManeuverPoint,
            destination = destination,
            stops = stops.toList(),
            maneuver = g.maneuver,
            distanceText = distanceText,
            instruction = instruction,
            thenManeuver = thenManeuver,
            durationText = g.durationText,
            detailText = g.detailText,
            speedKmh = speedKmh,
            theme = theme,
            tile = if (showTiles && shown.style == BandDisplayStyle.MAP) tiles.provider(style) else null,
            display = shown,
            clockText = clock,
            turnProgress = turnProgress,
        )
        // Điện thoại luôn hiện bản đồ đầy đủ (đồng hồ điện thoại đã có giờ)
        val phoneDisplay = BandDisplaySettings(style = BandDisplayStyle.MAP, showClock = false)

        val signature = listOf(
            (pos.lat * 50_000).roundToInt(), (pos.lng * 50_000).roundToInt(),
            (heading / 5).roundToInt(), distanceText, instruction, theme, showTiles, thenManeuver,
        ).joinToString("|")
        // Khung vòng tay còn phụ thuộc kiểu hiển thị, giờ, tốc độ (kiểu Chữ / HUD hiện số lớn)
        val bandSignature = listOf(
            signature, display,
            if (display.showClock) clock else "",
            if (display.showSpeed) speedKmh else "",
            if (display.style != BandDisplayStyle.MAP) turnProgress?.let { (it * 20).roundToInt() } else "",
        ).joinToString("|")

        // ---- bản đồ trên điện thoại: đủ màu, có tên đường, vẽ lại tối đa ~1 lần/giây
        val phoneStyle = theme.tileStyle(labels = true, retina = phoneRenderer.layout.scale > 1.5f)
        val phoneSignature = "$signature|$speedKmh"
        if (forceFrame || (phoneSignature != lastPhoneSignature && now - lastPhoneAt > 900) || now - lastPhoneAt > 5_000) {
            if (showTiles && !phoneTilesLoading) {
                phoneTilesLoading = true
                val tilesNeeded = NavMapRenderer.tilesFor(pos, zoom, phoneRenderer.layout)
                scope.launch(Dispatchers.IO) {
                    try {
                        tiles.ensure(phoneStyle, tilesNeeded)
                    } finally {
                        phoneTilesLoading = false
                    }
                }
            }
            MapSessionRepository.phoneMap(phoneRenderer.render(frame(phoneStyle, phoneDisplay)))
            lastPhoneSignature = phoneSignature
            lastPhoneAt = now
        }

        // ---- khung cho vòng tay: có cần khung mới không?
        val since = now - lastSendAt
        val waitingAck = awaitingAck >= 0 && since < ACK_TIMEOUT_MS
        val due = forceFrame || bandSignature != lastSignature || since > IDLE_REFRESH_MS
        if (!due || since < MIN_FRAME_INTERVAL_MS || waitingAck) return
        if (!linkReady && since < 2_500 && !forceFrame) return

        val bandStyle = theme.tileStyle(labels = false)
        if (showTiles && display.style == BandDisplayStyle.MAP) withContext(Dispatchers.IO) {
            tiles.ensure(bandStyle, NavMapRenderer.tilesFor(pos, zoom, bandRenderer.layout))
        }
        val started = System.currentTimeMillis()
        val png = bandRenderer.encodePng(frame(bandStyle, display))
        BitmapFactory.decodeByteArray(png, 0, png.size)?.let { MapSessionRepository.preview(it) }

        lastSignature = bandSignature
        lastSendAt = now
        forceFrame = false
        // Người dùng đã thoát app trên vòng tay → chỉ cập nhật điện thoại, không gửi, không tự mở lại
        if (!linkReady || !presence.shouldSendFrames) return
        if (sentKeepScreen != display.keepScreenOn && link.send(BandProtocol.config(display.keepScreenOn))) {
            sentKeepScreen = display.keepScreenOn
        }

        val id = ++frameId
        var ok = true
        for (chunk in BandProtocol.frameChunks(id, png)) {
            if (!link.send(chunk)) {
                ok = false
                break
            }
        }
        if (ok) {
            awaitingAck = id
            MapSessionRepository.frameSent(png.size, System.currentTimeMillis() - started)
        } else {
            status("Gửi khung lỗi — kiểm tra kết nối vòng tay")
            forceFrame = true
        }
    }

    /** Bỏ các điểm dừng đã tới (theo thứ tự): lúc bắt đầu bán kính rộng, khi đang đi thì 60 m. */
    private fun dropPassedStops(pos: LatLng, radius: Double) {
        while (stops.isNotEmpty() && Geo.distance(pos, stops.first()) < radius) {
            stops.removeAt(0)
            forceFrame = true
        }
    }

    /** Rung vòng tay theo tuỳ chọn Rung (Tắt / Khi sắp rẽ / Mọi mốc). */
    private suspend fun maybeAlert(maneuver: Maneuver, instruction: String, meters: Int?) {
        val key = maneuver.name + "|" + instruction.lowercase()
        val mode = MapSessionRepository.state.value.display.vibration
        when (alerter.update(key, meters, mode)) {
            TurnAlerter.Buzz.SHORT -> sendBuzz(long = false)
            TurnAlerter.Buzz.LONG -> sendBuzz(long = true)
            null -> Unit
        }
    }

    private suspend fun sendBuzz(long: Boolean) {
        if (linkReady && presence.shouldSendFrames) link.send(BandProtocol.buzz(long))
    }

    private fun onBandMessage(text: String) {
        when (val msg = BandProtocol.parse(text)) {
            BandProtocol.Incoming.Hello -> {
                presence.onHello()
                sentKeepScreen = null // app vừa mở lại → gửi lại cài đặt màn hình
                MapSessionRepository.bandAppOpen(true)
                forceFrame = true
                awaitingAck = -1
            }
            BandProtocol.Incoming.Bye -> {
                presence.onBye()
                MapSessionRepository.bandAppOpen(false)
                awaitingAck = -1
            }
            is BandProtocol.Incoming.Ack -> {
                if (presence.isOpen == null) {
                    presence.onHello()
                    MapSessionRepository.bandAppOpen(true)
                }
                if (msg.id == awaitingAck) awaitingAck = -1
            }
            BandProtocol.Incoming.Stop -> {
                presence.onBye()
                MapSessionRepository.bandAppOpen(false)
                stopSelf()
            }
            BandProtocol.Incoming.Unknown -> Unit
        }
    }

    private fun status(text: String) {
        MapSessionRepository.status(text)
        if (linkReady && presence.shouldSendFrames && MapSessionRepository.state.value.framesSent == 0) {
            scope.launch { link.send(BandProtocol.message(text)) }
        }
        updateNotification(text)
    }

    // ------------------------------------------------------------------ GPS

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(l: Location) {
            val current = location
            // Bỏ vị trí mạng kém chính xác khi đã có GPS gần đây
            if (current != null && l.provider != LocationManager.GPS_PROVIDER &&
                current.provider == LocationManager.GPS_PROVIDER &&
                l.time - current.time < 10_000
            ) return
            location = l
        }

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) = Unit
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        locationManager = lm
        lm.removeUpdates(locationListener)
        for (provider in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
            try {
                if (!lm.isProviderEnabled(provider)) continue
                lm.getLastKnownLocation(provider)?.let { last ->
                    if (System.currentTimeMillis() - last.time < 60_000 && location == null) location = last
                }
                val interval = if (provider == LocationManager.GPS_PROVIDER) 1_000L else 3_000L
                lm.requestLocationUpdates(provider, interval, 0f, locationListener, Looper.getMainLooper())
            } catch (_: Exception) {
            }
        }
    }

    // ------------------------------------------------------------------ foreground

    private fun startInForeground() {
        ensureChannel()
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        } else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification("Đang khởi động…"), type)
    }

    private fun buildNotification(text: String): Notification {
        var flags = PendingIntent.FLAG_UPDATE_CURRENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags = flags or PendingIntent.FLAG_IMMUTABLE
        val stopIntent = PendingIntent.getService(
            this, 1, Intent(this, MapNavigationService::class.java).setAction(ACTION_STOP), flags,
        )
        val openIntent = packageManager.getLaunchIntentForPackage(packageName)?.let {
            PendingIntent.getActivity(this, 2, it, flags)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_map)
            .setContentTitle("Bản đồ trên Mi Band")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openIntent)
            .addAction(0, "Dừng", stopIntent)
            .build()
    }

    @SuppressLint("MissingPermission")
    private fun updateNotification(text: String) {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIFICATION_ID, buildNotification(text))
        } catch (_: Exception) {
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Bản đồ Mi Band (chạy nền)", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Thông báo thường trực khi đang gửi bản đồ lên Mi Band"
                setShowBadge(false)
            }
        )
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "neuroloop:band-map").apply {
            setReferenceCounted(false)
            acquire(4 * 60 * 60 * 1000L) // tối đa 4 giờ
        }
    }
}
