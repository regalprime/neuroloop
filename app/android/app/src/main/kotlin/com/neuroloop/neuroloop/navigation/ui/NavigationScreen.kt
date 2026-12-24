package com.neuroloop.neuroloop.navigation.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import com.neuroloop.neuroloop.navigation.map.BandStatus
import com.neuroloop.neuroloop.navigation.map.BandStatusInput
import com.neuroloop.neuroloop.navigation.map.HeroAction
import com.neuroloop.neuroloop.navigation.map.SetupChecklist
import com.neuroloop.neuroloop.navigation.map.SetupKind
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.rememberCoroutineScope
import com.neuroloop.neuroloop.navigation.direct.AuthKeyExtractor
import com.neuroloop.neuroloop.navigation.direct.DirectBandConfig
import com.neuroloop.neuroloop.navigation.direct.DirectBandLink
import com.neuroloop.neuroloop.navigation.direct.InstallOutcome
import com.neuroloop.neuroloop.navigation.mifit.MiFitnessControl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.core.app.ActivityCompat
import androidx.compose.runtime.LaunchedEffect
import com.neuroloop.neuroloop.navigation.map.BandAppPackage
import com.neuroloop.neuroloop.navigation.map.BandLinkMonitor
import com.neuroloop.neuroloop.navigation.map.BandLinkState
import com.neuroloop.neuroloop.navigation.map.MapNavigationService
import com.neuroloop.neuroloop.navigation.map.MapSessionRepository
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.neuroloop.neuroloop.navigation.BandNotifier
import com.neuroloop.neuroloop.navigation.GoogleMapsLauncher
import com.neuroloop.neuroloop.navigation.NavInstruction
import com.neuroloop.neuroloop.navigation.NavigationPermissions
import com.neuroloop.neuroloop.navigation.NavigationRepository
import com.neuroloop.neuroloop.navigation.NavigationUiState
import com.neuroloop.neuroloop.navigation.SharedRoute
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class PermissionSnapshot(
    val listenerEnabled: Boolean,
    val canNotify: Boolean,
    val mapsInstalled: Boolean,
    val wearableApp: String?,
    val location: Boolean,
)

@Composable
fun NavigationScreen(activity: Activity) {
    remember { NavigationRepository.init(activity.applicationContext) }
    val state by NavigationRepository.state.collectAsState()

    // Kiểm tra lại quyền mỗi khi người dùng quay về từ màn hình Cài đặt
    var resumeTick by remember { mutableStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick++
            // Kết nối thẳng giữ vòng tay độc quyền: rời tab thì nhả cho Mi Fitness / dịch vụ bản đồ
            if (event == Lifecycle.Event.ON_PAUSE) BandLinkMonitor.release()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val permissions = remember(resumeTick) {
        PermissionSnapshot(
            listenerEnabled = NavigationPermissions.isListenerEnabled(activity),
            canNotify = NavigationPermissions.canPostNotifications(activity),
            mapsInstalled = NavigationPermissions.isMapsInstalled(activity),
            wearableApp = NavigationPermissions.installedWearableApp(activity),
            location = MapNavigationService.hasLocationPermission(activity),
        )
    }

    fun toast(msg: String) = Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()

    fun copyDiagnostics() {
        val cm = activity.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("NeuroLoop", bandDiagnosticsText(activity, MapSessionRepository.state.value)))
        toast("Đã sao chép chi tiết kết nối")
    }

    fun navigate(route: SharedRoute) {
        when (GoogleMapsLauncher.startNavigation(activity, route, state.travelMode)) {
            GoogleMapsLauncher.Result.NAVIGATING -> Unit
            GoogleMapsLauncher.Result.ROUTE_PREVIEW ->
                toast("Bấm \"Bắt đầu\" trong Google Maps để gửi chỉ dẫn lên Mi Band")
            GoogleMapsLauncher.Result.FAILED -> toast("Không mở được Google Maps")
        }
    }

    remember { MapSessionRepository.init(activity.applicationContext) }
    val mapState by MapSessionRepository.state.collectAsState()
    val rpkBundled = remember { BandAppPackage.isBundled(activity) }
    // Mỗi lần quay lại tab (vd. sau khi cài bằng AstroBox) kiểm tra lại vòng tay
    LaunchedEffect(resumeTick) { BandLinkMonitor.check(activity) }

    fun requestLocation() {
        ActivityCompat.requestPermissions(
            activity,
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
            7703,
        )
    }

    /** Một nút bắt đầu: gửi bản đồ lên Mi Band và (nếu bật) mở Google Maps để có chữ chỉ dẫn. */
    fun startBandMap(route: SharedRoute) {
        if (!MapNavigationService.hasLocationPermission(activity)) {
            requestLocation()
            toast("Cho phép quyền vị trí rồi bấm lại")
            return
        }
        MapNavigationService.start(activity, route, state.travelMode)
        if (mapState.openGoogleMaps) navigate(route)
        else toast("Đang chuẩn bị bản đồ cho Mi Band…")
    }

    // ---------- Kết nối thẳng (auth key từ log Mi Fitness) ----------
    val scope = rememberCoroutineScope()
    var directBand by remember { mutableStateOf(DirectBandConfig.load(activity)) }
    var directBusy by remember { mutableStateOf<String?>(null) }
    var installProgress by remember { mutableStateOf<Int?>(null) }
    var showAlternative by remember { mutableStateOf(false) }
    // Trang trong tab: chính / Cài đặt / Tùy chỉnh màn hình vòng tay (thay cả tab khi mở)
    var page by remember { mutableStateOf(NavPage.MAIN) }
    var displayFrom by remember { mutableStateOf(NavPage.MAIN) }
    fun openDisplay(from: NavPage) {
        displayFrom = from
        page = NavPage.DISPLAY
    }
    var useDirectLink by remember { mutableStateOf(DirectBandConfig.useDirectLink(activity)) }
    var waitingForceStop by remember { mutableStateOf(false) }
    var installRequested by remember { mutableStateOf(false) }

    fun saveBand(keyHex: String, logMac: String?, logModel: String?): Boolean {
        val bonded = DirectBandLink.bondedBands(activity)
        val match = logMac?.let { m -> bonded.firstOrNull { it.second == m.uppercase() } }
            ?: bonded.firstOrNull { it.first.contains("Band", ignoreCase = true) }
        val mac = match?.second ?: logMac
        if (mac == null) {
            toast("Không thấy Mi Band trong danh sách Bluetooth đã ghép đôi")
            return false
        }
        if (!DirectBandConfig.save(activity, mac, match?.first ?: logModel, keyHex)) {
            toast("Không lưu được key")
            return false
        }
        directBand = DirectBandConfig.load(activity)
        BandLinkMonitor.check(activity)
        return true
    }

    val logPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        directBusy = "Đang tìm auth key trong file log…"
        scope.launch {
            val found = withContext(Dispatchers.IO) {
                try {
                    activity.contentResolver.openInputStream(uri)?.use {
                        AuthKeyExtractor.extract(it, uri.lastPathSegment ?: "log")
                    }.orEmpty()
                } catch (_: Exception) {
                    emptyList()
                }
            }
            directBusy = null
            val bonded = DirectBandLink.bondedBands(activity).map { it.second }.toSet()
            val best = found.firstOrNull { it.mac != null && it.mac in bonded } ?: found.firstOrNull()
            if (best == null) {
                toast("Không thấy auth key trong file này. Mở Mi Fitness cho vòng tay đồng bộ rồi xuất log lại.")
            } else if (saveBand(best.key, best.mac, best.model)) {
                installRequested = true // chọn xong file là cài luôn
            }
        }
    }

    var afterBluetoothGrant by remember { mutableStateOf<(() -> Unit)?>(null) }
    val bluetoothPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        val next = afterBluetoothGrant
        afterBluetoothGrant = null
        if (ok) next?.invoke() else toast("Cần quyền Thiết bị ở gần để nối Bluetooth với vòng tay")
    }

    fun withBluetooth(action: () -> Unit) {
        if (DirectBandLink.hasBluetoothPermission(activity) || Build.VERSION.SDK_INT < 31) {
            action()
        } else {
            afterBluetoothGrant = action
            bluetoothPermission.launch(Manifest.permission.BLUETOOTH_CONNECT)
        }
    }

    /** Cài app bản đồ lên vòng tay; Mi Fitness bận → chờ người dùng Buộc dừng rồi tự cài tiếp khi quay lại. */
    fun runInstall() {
        if (directBusy != null) return
        withBluetooth {
            waitingForceStop = false
            directBusy = "Đang nối tới Mi Band…"
            installProgress = null
            scope.launch {
                val out = BandLinkMonitor.installBandApp(
                    activity,
                    onStatus = { s -> activity.runOnUiThread { if (directBusy != null) directBusy = s } },
                    onProgress = { p -> activity.runOnUiThread { installProgress = p } },
                )
                directBusy = null
                installProgress = null
                when {
                    out is InstallOutcome.Success -> {
                        toast(
                            (if (out.already) "Mi Band đã có app bản đồ." else "Đã cài app bản đồ lên Mi Band.") +
                                if (useDirectLink) "" else " Đang mở lại Mi Fitness — đồng ý quyền nếu được hỏi.",
                        )
                        if (!useDirectLink) MiFitnessControl.launch(activity)
                    }
                    out is InstallOutcome.Failed && out.bandBusy -> waitingForceStop = true
                    out is InstallOutcome.Failed -> toast(out.reason)
                }
                BandLinkMonitor.check(activity)
            }
        }
    }

    // Chọn file zip xong → cài luôn; quay về từ màn "Buộc dừng" → cài tiếp
    LaunchedEffect(installRequested) {
        if (installRequested) {
            installRequested = false
            runInstall()
        }
    }
    LaunchedEffect(resumeTick) {
        if (waitingForceStop) runInstall()
    }

    // Nối thẳng: người dùng bật, hoặc app tự bật vì Mi Fitness không cho gửi tin (đọc lại khi trạng thái kết nối đổi)
    val autoDirect = remember(mapState.linkState, useDirectLink, directBand) { DirectBandConfig.miFitnessBlocked(activity) }
    val directMode = remember(mapState.linkState, useDirectLink, directBand) { DirectBandConfig.effectiveDirect(activity) }

    val hero = BandStatus.hero(
        BandStatusInput(
            link = mapState.linkState,
            linkDetail = mapState.linkDetail,
            bandAppOpen = mapState.bandAppOpen,
            running = mapState.running,
            hasPreview = mapState.preview != null,
            status = mapState.status,
            installing = directBusy,
            waitingForceStop = waitingForceStop,
            hasKey = directBand != null,
            directMode = directMode,
        ),
    )

    fun pickLog() = withBluetooth { logPicker.launch(arrayOf("*/*")) }
    fun openMiFitness() {
        if (!NavigationPermissions.openWearableApp(activity)) toast("Không mở được Mi Fitness")
    }

    fun onHeroAction(action: HeroAction) {
        when (action) {
            HeroAction.OPEN_MI_FITNESS -> openMiFitness()
            HeroAction.RECHECK -> withBluetooth { BandLinkMonitor.check(activity) }
            HeroAction.INSTALL -> runInstall()
            HeroAction.PICK_LOG -> pickLog()
            HeroAction.FORCE_STOP ->
                if (!MiFitnessControl.openAppDetails(activity)) toast("Không mở được cài đặt của Mi Fitness")
            HeroAction.LAUNCH_ON_BAND ->
                if (mapState.running) MapNavigationService.launchOnBand(activity) else BandLinkMonitor.launchWearApp()
            HeroAction.STOP -> MapNavigationService.stop(activity)
            HeroAction.NONE -> Unit
        }
    }

    fun onSetupAction(kind: SetupKind) {
        when (kind) {
            SetupKind.LOCATION -> requestLocation()
            SetupKind.NOTIFICATION_ACCESS -> NavigationPermissions.openListenerSettings(activity)
            SetupKind.POST_NOTIFICATIONS -> NavigationPermissions.requestPostNotifications(activity)
            SetupKind.BAND_CONNECTED -> when {
                directMode -> onHeroAction(HeroAction.FORCE_STOP)
                SetupChecklist.needsLog(mapState.linkState, hasKey = directBand != null, direct = false) -> pickLog()
                else -> openMiFitness()
            }
            SetupKind.BAND_APP -> if (directBand != null) runInstall() else pickLog()
        }
    }

    when (page) {
        NavPage.DISPLAY -> {
            BandDisplayScreen(
                state = mapState,
                onBack = { page = displayFrom },
                onChange = MapSessionRepository::setDisplay,
                onThemeChange = MapSessionRepository::setThemeMode,
                onReset = MapSessionRepository::resetDisplay,
            )
            return
        }
        NavPage.SETTINGS -> {
            BackHandler { page = NavPage.MAIN }
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { page = NavPage.MAIN }) {
                                Icon(Icons.Filled.ArrowBack, contentDescription = "Quay lại")
                            }
                            Text("Cài đặt dẫn đường", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                    item {
                        BandMapCard(
                            state = mapState,
                            onShowTilesChange = MapSessionRepository::setShowMapTiles,
                            onThemeChange = MapSessionRepository::setThemeMode,
                            onCustomize = { openDisplay(NavPage.SETTINGS) },
                            onOpenMapsChange = MapSessionRepository::setOpenGoogleMaps,
                            onAutoStartChange = MapSessionRepository::setAutoStartOnShare,
                        )
                    }
                    item {
                        SettingsCard(
                            state = state,
                            onForwardingChange = { NavigationRepository.setForwardingEnabled(activity, it) },
                            onEtaChange = NavigationRepository::setIncludeEta,
                            onSendTest = {
                                val sent = BandNotifier.showTest(activity)
                                if (sent == null) {
                                    toast("Chưa có quyền gửi thông báo")
                                } else {
                                    NavigationRepository.recordTestSent(sent)
                                    toast("Đã gửi. Nếu Mi Band không rung, kiểm tra cài đặt trong Mi Fitness")
                                }
                            },
                        )
                    }
                    item {
                        PermissionCard(
                            permissions = permissions,
                            listenerConnected = state.listenerConnected,
                            onGrantListener = { NavigationPermissions.openListenerSettings(activity) },
                            onGrantNotify = { NavigationPermissions.requestPostNotifications(activity) },
                            onOpenWearable = ::openMiFitness,
                        )
                    }
                    item {
                        Text(
                            "Kết nối & cài app (nâng cao)",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    item {
                        DirectBandCard(
                            band = directBand,
                            link = mapState.linkState,
                            linkDetail = mapState.linkDetail,
                            busy = directBusy,
                            installProgress = installProgress,
                            rpkBundled = rpkBundled,
                            waitingForceStop = waitingForceStop,
                            onOpenMiFitness = ::openMiFitness,
                            onPickLog = ::pickLog,
                            onManualKey = { key ->
                                withBluetooth {
                                    if (AuthKeyExtractor.fromText(key) == null) toast("Key phải là 32 ký tự hex")
                                    else if (saveBand(key, directBand?.mac, directBand?.name)) toast("Đã lưu key")
                                }
                            },
                            onForceStop = { onHeroAction(HeroAction.FORCE_STOP) },
                            onInstall = { runInstall() },
                            useDirect = useDirectLink,
                            autoDirect = autoDirect,
                            onUseDirectChange = { on ->
                                DirectBandConfig.setUseDirectLink(activity, on)
                                useDirectLink = on
                                withBluetooth { BandLinkMonitor.check(activity) }
                            },
                            onCheck = { BandLinkMonitor.check(activity) },
                            onLaunch = { BandLinkMonitor.launchWearApp() },
                            onForget = {
                                DirectBandConfig.clear(activity)
                                directBand = null
                                useDirectLink = false
                                BandLinkMonitor.check(activity)
                            },
                        )
                    }
                    item {
                        TextButton(onClick = { showAlternative = !showAlternative }) {
                            Text(if (showAlternative) "Ẩn cách khác" else "Cách khác: cài bằng AstroBox")
                        }
                    }
                    if (showAlternative) item {
                        BandAppSetupCard(
                            link = mapState.linkState,
                            rpkBundled = rpkBundled,
                            onSave = {
                                val path = BandAppPackage.saveToDownloads(activity)
                                if (path != null) toast("Đã lưu: $path")
                                else if (!BandAppPackage.share(activity)) toast("Không lưu được file .rpk")
                            },
                            onShare = {
                                if (!BandAppPackage.share(activity)) toast("Không chia sẻ được file .rpk")
                            },
                            onCheck = { BandLinkMonitor.check(activity) },
                            onLaunch = { BandLinkMonitor.launchWearApp() },
                        )
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
            return
        }
        NavPage.MAIN -> Unit
    }

    val setupSteps = SetupChecklist.steps(
        location = permissions.location,
        notificationAccess = permissions.listenerEnabled,
        postNotifications = permissions.canNotify,
        link = mapState.linkState,
        linkDetail = mapState.linkDetail,
        direct = directMode,
        hasKey = directBand != null,
    )

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { TopBar(onSettings = { page = NavPage.SETTINGS }) }
            item {
                BandHeroCard(
                    hero = hero,
                    deviceName = directBand?.name ?: "Xiaomi Smart Band 9",
                    preview = mapState.preview,
                    previewVersion = mapState.framesSent,
                    waitText = bandWaitText(mapState.running, mapState.status),
                    installProgress = installProgress,
                    onAction = ::onHeroAction,
                    onCustomize = { openDisplay(NavPage.MAIN) },
                )
            }
            if (mapState.running) item { LiveMapCard(mapState) }
            if (state.current != null) item { CurrentInstructionCard(state) }
            if (SetupChecklist.visible(setupSteps, mapState.linkState)) item {
                SetupChecklistCard(setupSteps, ::onSetupAction, onRecheck = { withBluetooth { BandLinkMonitor.check(activity) } })
            }
            if (!mapState.running && mapState.linkState != BandLinkState.READY && mapState.linkTrace.isNotEmpty()) item {
                LinkDiagnosticsCard(mapState.linkTrace, onCopy = ::copyDiagnostics)
            }
            if (!mapState.running) item {
                DestinationCard(
                    mode = state.travelMode,
                    history = state.history,
                    onModeChange = NavigationRepository::setTravelMode,
                    onGo = { destination ->
                        val now = System.currentTimeMillis()
                        val route = SharedRoute(now, destination, null, null, destination, now)
                        NavigationRepository.addSharedRoute(route)
                        startBandMap(route)
                    },
                    onStartRoute = ::startBandMap,
                    onDeleteRoute = { NavigationRepository.removeRoute(it.id) },
                    onClearHistory = NavigationRepository::clearHistory,
                    onOpenMaps = {
                        if (!GoogleMapsLauncher.openMaps(activity)) toast("Chưa cài Google Maps")
                    },
                )
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

private enum class NavPage { MAIN, SETTINGS, DISPLAY }

@Composable
private fun TopBar(onSettings: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Dẫn đường Mi Band", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "Bản đồ và chỉ dẫn rẽ từ Google Maps trên vòng tay",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onSettings) {
            Icon(Icons.Filled.Settings, contentDescription = "Cài đặt")
        }
    }
}

@Composable
private fun PermissionCard(
    permissions: PermissionSnapshot,
    listenerConnected: Boolean,
    onGrantListener: () -> Unit,
    onGrantNotify: () -> Unit,
    onOpenWearable: () -> Unit,
) {
    val allGood = permissions.listenerEnabled && permissions.canNotify && permissions.mapsInstalled
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (allGood) MaterialTheme.colorScheme.surfaceVariant
            else MaterialTheme.colorScheme.errorContainer,
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Quyền & Mi Fitness", style = MaterialTheme.typography.titleMedium)
            PermissionRow(
                ok = permissions.listenerEnabled,
                title = "Đọc thông báo Google Maps",
                detail = when {
                    !permissions.listenerEnabled -> "Bật \"Truy cập thông báo\" cho NeuroLoop"
                    listenerConnected -> "Đang lắng nghe"
                    else -> "Đã cấp quyền, đang chờ hệ thống kết nối"
                },
                action = "Cấp quyền",
                onAction = onGrantListener,
            )
            PermissionRow(
                ok = permissions.canNotify,
                title = "Gửi thông báo",
                detail = if (permissions.canNotify) "Đã cho phép" else "Cần để chuyển chỉ dẫn lên vòng tay",
                action = "Cho phép",
                onAction = onGrantNotify,
            )
            PermissionRow(
                ok = permissions.mapsInstalled,
                title = "Google Maps",
                detail = if (permissions.mapsInstalled) "Đã cài" else "Chưa cài Google Maps",
                action = null,
                onAction = {},
            )
            Divider()
            Row(verticalAlignment = Alignment.Top) {
                Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("Mi Fitness", fontWeight = FontWeight.SemiBold)
                    Text(
                        "Vào Mi Fitness → Thiết bị → Thông báo ứng dụng, bật NeuroLoop. " +
                            "Nếu có tuỳ chọn chỉ nhận thông báo khi màn hình khoá, hãy tắt nó " +
                            "vì lúc dẫn đường màn hình điện thoại thường đang bật.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(onClick = onOpenWearable, contentPadding = PaddingValues(0.dp)) {
                        Text(if (permissions.wearableApp != null) "Mở Mi Fitness" else "Cài Mi Fitness")
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    ok: Boolean,
    title: String,
    detail: String,
    action: String?,
    onAction: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (ok) Icons.Filled.CheckCircle else Icons.Filled.Warning,
            contentDescription = null,
            tint = if (ok) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(detail, style = MaterialTheme.typography.bodySmall)
        }
        if (!ok && action != null) {
            FilledTonalButton(onClick = onAction) { Text(action) }
        }
    }
}

@Composable
private fun CurrentInstructionCard(state: NavigationUiState) {
    val current: NavInstruction? = state.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                if (current != null) "Đang dẫn đường" else "Chưa dẫn đường",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(Modifier.height(8.dp))
            if (current == null) {
                Text(
                    "Bắt đầu dẫn đường trong Google Maps, chỉ dẫn sẽ hiện ở đây và trên Mi Band.",
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .padding(2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
                            Box(Modifier.size(68.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    current.maneuver.arrow,
                                    fontSize = 38.sp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        current.distanceText?.let {
                            Text(it, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            current.instruction.ifBlank { current.maneuver.label },
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        current.eta?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            if (state.lastSentText != null && state.lastSentAt != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "Đã gửi lên vòng tay ${state.sentCount} lần · gần nhất ${formatTime(state.lastSentAt)}:\n" +
                        state.lastSentText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(
    state: NavigationUiState,
    onForwardingChange: (Boolean) -> Unit,
    onEtaChange: (Boolean) -> Unit,
    onSendTest: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Thông báo rẽ", style = MaterialTheme.typography.titleMedium)
            SwitchRow(
                title = "Gửi chỉ dẫn lên Mi Band",
                detail = "Chỉ rung khi sang bước mới hoặc còn 500 / 200 / 100 / 50 m",
                checked = state.forwardingEnabled,
                onChange = onForwardingChange,
            )
            SwitchRow(
                title = "Kèm thời gian đến (ETA)",
                detail = "Thêm giờ đến / quãng đường còn lại vào thông báo",
                checked = state.includeEta,
                onChange = onEtaChange,
            )
            FilledTonalButton(onClick = onSendTest, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Send, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Gửi thử lên Mi Band")
            }
        }
    }
}

@Composable
private fun SwitchRow(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(detail, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private fun formatTime(millis: Long): String =
    SimpleDateFormat("HH:mm dd/MM", Locale.getDefault()).format(Date(millis))
