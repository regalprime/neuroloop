package com.neuroloop.neuroloop.navigation.map

/** Kiểu nền bản đồ CARTO (dữ liệu © OpenStreetMap, kiểu © CARTO). */
data class TileStyle(val path: String, val retina: Boolean) {
    /** Tên thư mục cache, không chứa '/'. */
    val cacheKey: String get() = path.replace('/', '-') + if (retina) "@2x" else ""
}

/** Bảng màu giao diện dẫn đường kiểu Google Maps. */
data class NavColors(
    val banner: Int,
    val bannerText: Int,
    val bannerSubText: Int,
    val thenStrip: Int,
    val mapBackground: Int,
    val route: Int,
    val routeOutline: Int,
    val me: Int,
    val meOutline: Int,
    val destination: Int,
    val stop: Int,
    val sheet: Int,
    val sheetText: Int,
    val sheetSubText: Int,
    val eta: Int,
    val badge: Int,
    val badgeText: Int,
    /** Hệ số tăng sáng ô nền (R, G, B) — ô tối CARTO quá mờ trên AMOLED. */
    val tileGain: FloatArray? = null,
) {
    /** Các màu giao diện cố định cho PNG 16 màu; phần còn lại dành cho màu nền bản đồ. */
    fun fixedPalette(): IntArray = linkedSetOf(
        banner, bannerText, route, routeOutline, destination, stop, sheet, sheetText, sheetSubText, eta,
    ).map { it and 0xFFFFFF }.toIntArray()
}

enum class MapTheme(val colors: NavColors) {
    DAY(
        NavColors(
            banner = 0xFF137333.toInt(),
            bannerText = 0xFFFFFFFF.toInt(),
            bannerSubText = 0xFFFFFFFF.toInt(),
            thenStrip = 0xFF0D5C28.toInt(),
            mapBackground = 0xFFF1EFE8.toInt(),
            route = 0xFF4285F4.toInt(),
            routeOutline = 0xFF1967D2.toInt(),
            me = 0xFF1967D2.toInt(),
            meOutline = 0xFFFFFFFF.toInt(),
            destination = 0xFFEA4335.toInt(),
            stop = 0xFFFBBC04.toInt(),
            sheet = 0xFFFFFFFF.toInt(),
            sheetText = 0xFF202124.toInt(),
            sheetSubText = 0xFF5F6368.toInt(),
            eta = 0xFF137333.toInt(),
            badge = 0xFFFFFFFF.toInt(),
            badgeText = 0xFF202124.toInt(),
        )
    ),
    NIGHT(
        NavColors(
            banner = 0xFF0B5E2E.toInt(),
            bannerText = 0xFFFFFFFF.toInt(),
            bannerSubText = 0xFFE8EAED.toInt(),
            thenStrip = 0xFF07401F.toInt(),
            mapBackground = 0xFF1F2835.toInt(),
            route = 0xFF8AB4F8.toInt(),
            routeOutline = 0xFF1967D2.toInt(),
            me = 0xFF8AB4F8.toInt(),
            meOutline = 0xFFFFFFFF.toInt(),
            destination = 0xFFF28B82.toInt(),
            stop = 0xFFFDD663.toInt(),
            sheet = 0xFF202124.toInt(),
            sheetText = 0xFFFFFFFF.toInt(),
            sheetSubText = 0xFF9AA0A6.toInt(),
            eta = 0xFF81C995.toInt(),
            badge = 0xFF303134.toInt(),
            badgeText = 0xFFFFFFFF.toInt(),
            tileGain = floatArrayOf(1.5f, 1.7f, 2.1f),
        )
    );

    /** Vòng tay: không nhãn chữ (chữ quá nhỏ, lại bị xoay). Điện thoại: có tên đường. */
    fun tileStyle(labels: Boolean, retina: Boolean = false): TileStyle = TileStyle(
        path = when (this) {
            DAY -> if (labels) "rastertiles/voyager" else "rastertiles/voyager_nolabels"
            NIGHT -> if (labels) "dark_all" else "dark_nolabels"
        },
        retina = retina,
    )
}

/** Lựa chọn của người dùng: theo giờ, luôn sáng, luôn tối. */
enum class MapThemeMode(val label: String) {
    AUTO("Tự động"),
    DAY("Sáng"),
    NIGHT("Tối");

    /** Tự động: tối từ 18:00 tới 6:00. */
    fun resolve(hour: Int): MapTheme = when (this) {
        DAY -> MapTheme.DAY
        NIGHT -> MapTheme.NIGHT
        AUTO -> if (hour in 6..17) MapTheme.DAY else MapTheme.NIGHT
    }
}

object NavText {
    /** "12 phút", "1 giờ 5 phút" — như dòng thời gian của Google Maps. */
    fun duration(seconds: Double): String {
        val minutes = kotlin.math.max(1L, Math.round(seconds / 60.0))
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h == 0L -> "$m phút"
            m == 0L -> "$h giờ"
            else -> "$h giờ $m phút"
        }
    }
}

/**
 * App trên vòng tay đang mở hay đã bị người dùng thoát.
 * Điện thoại chỉ tự mở app trên vòng tay MỘT lần mỗi phiên — trước đây cứ kết nối lại là mở lại,
 * nên người dùng không thoát được app.
 */
class BandAppPresence {
    private var launched = false

    /** null = chưa biết (chưa có tin "hi"/"bye"). */
    @Volatile var isOpen: Boolean? = null
        private set

    /** @return true nếu nên gọi lệnh mở app trên vòng tay. */
    @Synchronized fun onLinkReady(): Boolean {
        if (launched) return false
        launched = true
        return true
    }

    fun onHello() {
        isOpen = true
    }

    fun onBye() {
        isOpen = false
    }

    /** Người dùng bấm "Mở trên vòng tay" trên điện thoại. */
    @Synchronized fun onManualLaunch() {
        launched = true
        isOpen = null
    }

    /** Không gửi khung khi người dùng đã thoát app trên vòng tay (đỡ tốn pin, tránh lỗi gửi). */
    val shouldSendFrames: Boolean get() = isOpen != false
}
