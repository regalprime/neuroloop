package com.neuroloop.neuroloop.navigation.map

import org.json.JSONObject

/** Kiểu màn hình dẫn đường trên Mi Band. */
enum class BandDisplayStyle(val label: String, val detail: String) {
    TEXT("Chữ", "Mũi tên lớn + khoảng cách + tên đường, nền đen, dễ đọc khi đang chạy xe"),
    MAP("Bản đồ", "Giống Google Maps: bản đồ xoay theo hướng đi, tuyến xanh, thanh chỉ dẫn xanh lá"),
    HUD("HUD", "Kiểu kính lái: chữ số lớn màu neon trên nền đen, tốc độ nổi bật, tiết kiệm pin"),
}

/** Khi nào rung vòng tay. */
enum class VibrationMode(val label: String, val detail: String, val thresholds: IntArray, val onNewStep: Boolean) {
    OFF("Tắt", "Không rung", intArrayOf(), false),
    NEAR_TURN("Khi sắp rẽ", "Rung ngắn còn 200 m, rung dài còn 50 m", intArrayOf(200, 50), false),
    ALL("Mọi mốc", "Sang bước mới và còn 500 / 200 / 100 / 50 m", intArrayOf(500, 200, 100, 50), true),
}

/** Tuỳ chỉnh màn hình vòng tay. Lưu dạng JSON trong SharedPreferences. */
data class BandDisplaySettings(
    val style: BandDisplayStyle = BandDisplayStyle.MAP,
    /** Chữ to hơn khoảng 20 %. */
    val largeText: Boolean = false,
    val showClock: Boolean = true,
    /** Dòng thời gian còn lại · quãng đường · giờ đến. */
    val showEta: Boolean = true,
    val showSpeed: Boolean = true,
    /** Giữ màn hình vòng tay sáng khi app bản đồ đang mở. */
    val keepScreenOn: Boolean = true,
    val vibration: VibrationMode = VibrationMode.ALL,
) {
    fun toJson(): String = JSONObject()
        .put("style", style.name)
        .put("large", largeText)
        .put("clock", showClock)
        .put("eta", showEta)
        .put("speed", showSpeed)
        .put("keep", keepScreenOn)
        .put("vibration", vibration.name)
        .toString()

    companion object {
        fun fromJson(text: String?): BandDisplaySettings {
            val d = BandDisplaySettings()
            val o = try {
                JSONObject(text ?: return d)
            } catch (_: Exception) {
                return d
            }
            return BandDisplaySettings(
                style = enumOr(o.optString("style"), d.style),
                largeText = o.optBoolean("large", d.largeText),
                showClock = o.optBoolean("clock", d.showClock),
                showEta = o.optBoolean("eta", d.showEta),
                showSpeed = o.optBoolean("speed", d.showSpeed),
                keepScreenOn = o.optBoolean("keep", d.keepScreenOn),
                vibration = enumOr(o.optString("vibration"), d.vibration),
            )
        }

        private inline fun <reified E : Enum<E>> enumOr(name: String, fallback: E): E =
            enumValues<E>().firstOrNull { it.name == name } ?: fallback
    }
}

/**
 * Quyết định rung khi đến gần chỗ rẽ. Thuần Kotlin — test được.
 * Mỗi bước rẽ (khoá = thao tác + chỉ dẫn) rung tối đa một lần mỗi mốc khoảng cách.
 */
class TurnAlerter {
    enum class Buzz { SHORT, LONG }

    private var lastKey: String? = null
    private var lastBucket = -1

    fun reset() {
        lastKey = null
        lastBucket = -1
    }

    fun update(key: String, meters: Int?, mode: VibrationMode): Buzz? {
        val t = mode.thresholds
        val bucket = meters?.let { d -> t.count { d <= it } } ?: 0
        val alert = when {
            key != lastKey -> {
                val first = lastKey == null
                lastKey = key
                lastBucket = bucket
                (mode.onNewStep && !first) || bucket > 0
            }
            bucket > lastBucket -> {
                lastBucket = bucket
                true
            }
            else -> false
        }
        if (!alert || t.isEmpty()) return null
        return if (bucket >= t.size) Buzz.LONG else Buzz.SHORT
    }
}

/** Màu cố định cho PNG 16 màu theo kiểu màn hình. */
object BandStylePalette {
    const val HUD_ACCENT = 0xFF00E5FF.toInt()
    const val HUD_ACCENT_DIM = 0xFF00838F.toInt()
    const val HUD_GOOD = 0xFF69F0AE.toInt()

    fun fixed(style: BandDisplayStyle, theme: MapTheme): IntArray = when (style) {
        BandDisplayStyle.MAP -> theme.colors.fixedPalette()
        // Nền đen: thêm vài mức xám cho viền chữ khử răng cưa
        BandDisplayStyle.TEXT -> intArrayOf(
            0x000000, 0xFFFFFF, 0x9AA0A6, 0x5F6368, 0x303134, 0xC8C8C8,
            0x81C995, 0x137333, 0x8AB4F8, 0x1A73E8, 0xF28B82, 0xFDD663,
        )
        BandDisplayStyle.HUD -> intArrayOf(
            0x000000, HUD_ACCENT and 0xFFFFFF, HUD_ACCENT_DIM and 0xFFFFFF, 0x004D55, 0xFFFFFF, 0x9AA0A6,
            0x5F6368, 0x202124, HUD_GOOD and 0xFFFFFF, 0x1B5E20, 0xFF5252, 0xFFD740,
        )
    }
}
