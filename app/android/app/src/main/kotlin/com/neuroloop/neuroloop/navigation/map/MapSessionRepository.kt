package com.neuroloop.neuroloop.navigation.map

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class MapSessionState(
    val running: Boolean = false,
    val destinationTitle: String? = null,
    val status: String = "Chưa chạy",
    /** Tuyến lấy từ đâu: lộ trình Google Maps chia sẻ hay chỉ điểm đến. */
    val routeSource: String? = null,
    val linkState: BandLinkState? = null,
    val linkDetail: String? = null,
    /** Các bước kết nối đã kiểm tra (✓ / ✗) — "Chi tiết kết nối". */
    val linkTrace: List<String> = emptyList(),
    /** Ảnh giống hệt khung gửi lên vòng tay. */
    val preview: Bitmap? = null,
    /** Bản đồ dẫn đường cỡ lớn cho màn hình điện thoại (có tên đường, đủ màu). */
    val phoneMap: Bitmap? = null,
    /** Mỗi lần vẽ lại bản đồ điện thoại tăng lên (bitmap có thể được dùng lại). */
    val phoneMapVersion: Int = 0,
    /** App trên vòng tay: true đang mở, false người dùng đã thoát, null chưa biết. */
    val bandAppOpen: Boolean? = null,
    val framesSent: Int = 0,
    val lastFrameBytes: Int = 0,
    val lastFrameMillis: Long = 0,
    val showMapTiles: Boolean = true,
    val themeMode: MapThemeMode = MapThemeMode.AUTO,
    /** Kiểu màn hình vòng tay (Chữ / Bản đồ / HUD) và các tuỳ chọn hiển thị. */
    val display: BandDisplaySettings = BandDisplaySettings(),
    val openGoogleMaps: Boolean = true,
    /** Chia sẻ lộ trình từ Google Maps → tự bật bản đồ trên Mi Band. */
    val autoStartOnShare: Boolean = true,
)

/** Trạng thái chế độ bản đồ, dùng chung giữa dịch vụ nền và giao diện Compose. */
object MapSessionRepository {

    private const val PREFS = "neuroloop_band_map"
    private lateinit var prefs: SharedPreferences

    private val _state = MutableStateFlow(MapSessionState())
    val state: StateFlow<MapSessionState> = _state.asStateFlow()

    val isRunning: Boolean get() = _state.value.running

    fun init(context: Context) {
        synchronized(this) {
            if (::prefs.isInitialized) return
            prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            _state.update {
                it.copy(
                    showMapTiles = prefs.getBoolean("tiles", true),
                    themeMode = prefs.getString("theme", null)
                        ?.let { name -> runCatching { MapThemeMode.valueOf(name) }.getOrNull() }
                        ?: MapThemeMode.AUTO,
                    display = BandDisplaySettings.fromJson(prefs.getString("display", null)),
                    openGoogleMaps = prefs.getBoolean("open_maps", true),
                    autoStartOnShare = prefs.getBoolean("auto_share", true),
                )
            }
        }
    }

    fun setShowMapTiles(value: Boolean) {
        prefs.edit().putBoolean("tiles", value).apply()
        _state.update { it.copy(showMapTiles = value) }
    }

    fun setThemeMode(value: MapThemeMode) {
        prefs.edit().putString("theme", value.name).apply()
        _state.update { it.copy(themeMode = value) }
    }

    fun setDisplay(value: BandDisplaySettings) {
        prefs.edit().putString("display", value.toJson()).apply()
        _state.update { it.copy(display = value) }
    }

    /** Khôi phục mặc định cả kiểu màn hình lẫn giao diện sáng/tối. */
    fun resetDisplay() {
        setDisplay(BandDisplaySettings())
        setThemeMode(MapThemeMode.AUTO)
    }

    fun setOpenGoogleMaps(value: Boolean) {
        prefs.edit().putBoolean("open_maps", value).apply()
        _state.update { it.copy(openGoogleMaps = value) }
    }

    fun setAutoStartOnShare(value: Boolean) {
        prefs.edit().putBoolean("auto_share", value).apply()
        _state.update { it.copy(autoStartOnShare = value) }
    }

    internal fun started(title: String) = _state.update {
        it.copy(
            running = true,
            destinationTitle = title,
            status = "Đang khởi động…",
            routeSource = null,
            framesSent = 0,
            preview = null,
            phoneMap = null,
            bandAppOpen = null,
        )
    }

    internal fun routeSource(text: String) = _state.update { it.copy(routeSource = text) }

    internal fun stopped() = _state.update { it.copy(running = false, status = "Đã dừng", bandAppOpen = null) }

    internal fun status(text: String) = _state.update { it.copy(status = text) }

    internal fun link(state: BandLinkState, detail: String?, trace: List<String> = emptyList()) =
        _state.update { it.copy(linkState = state, linkDetail = detail, linkTrace = trace) }

    internal fun preview(bitmap: Bitmap) = _state.update { it.copy(preview = bitmap) }

    internal fun phoneMap(bitmap: Bitmap) =
        _state.update { it.copy(phoneMap = bitmap, phoneMapVersion = it.phoneMapVersion + 1) }

    internal fun bandAppOpen(open: Boolean?) = _state.update { it.copy(bandAppOpen = open) }

    internal fun frameSent(bytes: Int, millis: Long) = _state.update {
        it.copy(framesSent = it.framesSent + 1, lastFrameBytes = bytes, lastFrameMillis = millis)
    }
}
