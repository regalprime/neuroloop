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
    /** Ảnh giống hệt khung gửi lên vòng tay. */
    val preview: Bitmap? = null,
    val framesSent: Int = 0,
    val lastFrameBytes: Int = 0,
    val lastFrameMillis: Long = 0,
    val showMapTiles: Boolean = true,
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
        )
    }

    internal fun routeSource(text: String) = _state.update { it.copy(routeSource = text) }

    internal fun stopped() = _state.update { it.copy(running = false, status = "Đã dừng") }

    internal fun status(text: String) = _state.update { it.copy(status = text) }

    internal fun link(state: BandLinkState, detail: String?) =
        _state.update { it.copy(linkState = state, linkDetail = detail) }

    internal fun preview(bitmap: Bitmap) = _state.update { it.copy(preview = bitmap) }

    internal fun frameSent(bytes: Int, millis: Long) = _state.update {
        it.copy(framesSent = it.framesSent + 1, lastFrameBytes = bytes, lastFrameMillis = millis)
    }
}
