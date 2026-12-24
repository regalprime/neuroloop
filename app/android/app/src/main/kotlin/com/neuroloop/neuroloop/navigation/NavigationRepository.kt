package com.neuroloop.neuroloop.navigation

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import com.neuroloop.neuroloop.navigation.map.MapSessionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject

/**
 * Trạng thái dùng chung giữa NotificationListener, màn hình Compose và activity chia sẻ.
 * Cài đặt + lịch sử được lưu trong SharedPreferences.
 */
object NavigationRepository {

    private const val PREFS = "neuroloop_navigation"
    private const val KEY_FORWARD = "forwarding_enabled"
    private const val KEY_ETA = "include_eta"
    private const val KEY_MODE = "travel_mode"
    private const val KEY_HISTORY = "history"
    private const val MAX_HISTORY = 20

    /** Mốc khoảng cách (m): vượt qua mốc mới thì báo lại lên vòng tay. */
    private val alertThresholds = intArrayOf(500, 200, 100, 50)

    private lateinit var prefs: SharedPreferences

    private val _state = MutableStateFlow(NavigationUiState())
    val state: StateFlow<NavigationUiState> = _state.asStateFlow()

    private var lastAlertKey: String? = null
    private var lastAlertBucket = -1

    fun init(context: Context) {
        synchronized(this) {
            if (::prefs.isInitialized) return
            prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            _state.value = NavigationUiState(
                forwardingEnabled = prefs.getBoolean(KEY_FORWARD, true),
                includeEta = prefs.getBoolean(KEY_ETA, false),
                travelMode = prefs.getString(KEY_MODE, null)
                    ?.let { runCatching { TravelMode.valueOf(it) }.getOrNull() }
                    ?: TravelMode.MOTORBIKE,
                history = loadHistory(),
            )
        }
    }

    // ---------------- Cài đặt ----------------

    fun setForwardingEnabled(context: Context, enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FORWARD, enabled).apply()
        _state.update { it.copy(forwardingEnabled = enabled) }
        if (!enabled) BandNotifier.cancel(context)
    }

    fun setIncludeEta(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ETA, enabled).apply()
        _state.update { it.copy(includeEta = enabled) }
    }

    fun setTravelMode(mode: TravelMode) {
        prefs.edit().putString(KEY_MODE, mode.name).apply()
        _state.update { it.copy(travelMode = mode) }
    }

    fun setListenerConnected(connected: Boolean) {
        _state.update { it.copy(listenerConnected = connected) }
    }

    // ---------------- Lịch sử lộ trình ----------------

    fun addSharedRoute(route: SharedRoute) {
        _state.update { s ->
            val rest = s.history.filterNot {
                (route.url != null && it.url == route.url) ||
                    (it.title == route.title && it.address == route.address)
            }
            val history = (listOf(route) + rest).take(MAX_HISTORY)
            saveHistory(history)
            s.copy(history = history)
        }
    }

    fun removeRoute(id: Long) {
        _state.update { s ->
            val history = s.history.filterNot { it.id == id }
            saveHistory(history)
            s.copy(history = history)
        }
    }

    fun clearHistory() {
        saveHistory(emptyList())
        _state.update { it.copy(history = emptyList()) }
    }

    // ---------------- Dẫn đường ----------------

    /** Gọi mỗi khi Google Maps cập nhật thông báo dẫn đường. */
    fun onMapsInstruction(context: Context, instruction: NavInstruction, icon: Bitmap?) {
        val s = _state.value
        _state.update { it.copy(current = instruction) }
        // Chế độ bản đồ đang chạy thì vòng tay đã có chỉ dẫn trên ảnh → không gửi thông báo để tránh rung đôi
        if (!s.forwardingEnabled || MapSessionRepository.isRunning || !shouldAlert(instruction)) return

        val sentText = BandNotifier.showInstruction(context, instruction, s.includeEta, icon)
        if (sentText != null) {
            _state.update {
                it.copy(
                    lastSentText = sentText,
                    lastSentAt = System.currentTimeMillis(),
                    sentCount = it.sentCount + 1,
                )
            }
        }
    }

    fun onNavigationEnded(context: Context) {
        val wasActive = _state.value.current != null
        lastAlertKey = null
        lastAlertBucket = -1
        _state.update { it.copy(current = null) }
        if (wasActive && _state.value.forwardingEnabled) {
            BandNotifier.showEnded(context)
        }
    }

    fun recordTestSent(text: String) {
        _state.update {
            it.copy(lastSentText = text, lastSentAt = System.currentTimeMillis(), sentCount = it.sentCount + 1)
        }
    }

    /**
     * Chống spam vòng tay: chỉ báo khi sang bước mới, hoặc khi khoảng cách tới chỗ rẽ
     * vừa vượt qua một mốc 500 / 200 / 100 / 50 m.
     */
    private fun shouldAlert(next: NavInstruction): Boolean {
        val key = next.maneuver.name + "|" +
            next.instruction.lowercase().replace(Regex("""\s+"""), " ").trim()
        val bucket = next.distanceMeters?.let { d -> alertThresholds.count { d <= it } } ?: 0

        if (key != lastAlertKey) {
            lastAlertKey = key
            lastAlertBucket = bucket
            return true
        }
        if (bucket > lastAlertBucket) {
            lastAlertBucket = bucket
            return true
        }
        return false
    }

    private fun loadHistory(): List<SharedRoute> = try {
        val arr = JSONArray(prefs.getString(KEY_HISTORY, "[]"))
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.getJSONObject(i)
            // Bản cũ lưu nhầm lời chia sẻ "tiến độ chuyến đi" như một địa điểm → bỏ
            if (MapsShareParser.isTripProgress(o.getString("title"))) return@mapNotNull null
            SharedRoute(
                id = o.getLong("id"),
                title = o.getString("title"),
                address = o.optStringOrNull("address"),
                url = o.optStringOrNull("url"),
                navigationQuery = o.optStringOrNull("query"),
                sharedAt = o.getLong("sharedAt"),
            )
        }
    } catch (_: Exception) {
        emptyList()
    }

    private fun saveHistory(history: List<SharedRoute>) {
        val arr = JSONArray()
        history.forEach { r ->
            arr.put(
                JSONObject()
                    .put("id", r.id)
                    .put("title", r.title)
                    .put("address", r.address)
                    .put("url", r.url)
                    .put("query", r.navigationQuery)
                    .put("sharedAt", r.sharedAt)
            )
        }
        prefs.edit().putString(KEY_HISTORY, arr.toString()).apply()
    }

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (isNull(key) || !has(key)) null else optString(key).takeIf { it.isNotEmpty() }
}
