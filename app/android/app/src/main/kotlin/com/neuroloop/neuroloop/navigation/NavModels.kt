package com.neuroloop.neuroloop.navigation

/**
 * Hướng rẽ được nhận diện từ chỉ dẫn của Google Maps.
 * [arrow] là ký tự gửi lên Mi Band (chọn các mũi tên Unicode cơ bản
 * để font của vòng tay hiển thị được).
 */
enum class Maneuver(val arrow: String, val label: String) {
    LEFT("←", "Rẽ trái"),
    RIGHT("→", "Rẽ phải"),
    SLIGHT_LEFT("↖", "Chếch trái"),
    SLIGHT_RIGHT("↗", "Chếch phải"),
    SHARP_LEFT("↙", "Rẽ gắt trái"),
    SHARP_RIGHT("↘", "Rẽ gắt phải"),
    U_TURN("↩", "Quay đầu"),
    ROUNDABOUT("↻", "Vòng xuyến"),
    STRAIGHT("↑", "Đi thẳng"),
    ARRIVE("◉", "Đến nơi"),
    UNKNOWN("•", ""),
}

/** Phương tiện, [code] là tham số `mode` của intent `google.navigation:`. */
enum class TravelMode(val code: String, val label: String) {
    MOTORBIKE("l", "Xe máy"),
    DRIVING("d", "Ô tô"),
    WALKING("w", "Đi bộ"),
    BICYCLING("b", "Xe đạp"),
}

/** Một bước chỉ dẫn đọc được từ thông báo dẫn đường của Google Maps. */
data class NavInstruction(
    val maneuver: Maneuver,
    val instruction: String,
    val distanceText: String?,
    val distanceMeters: Int?,
    val eta: String?,
    val updatedAt: Long,
)

/** Lộ trình / điểm đến được chia sẻ từ Google Maps hoặc nhập tay. */
data class SharedRoute(
    val id: Long,
    val title: String,
    val address: String?,
    val url: String?,
    /** Chuỗi tìm kiếm cho `google.navigation:q=`; null thì mở thẳng [url]. */
    val navigationQuery: String?,
    val sharedAt: Long,
    /** Không có điểm đến (chia sẻ "tiến độ chuyến đi" khi Maps đang dẫn đường) → vòng tay theo chỉ dẫn của Maps. */
    val followMaps: Boolean = false,
)

data class NavigationUiState(
    val forwardingEnabled: Boolean = true,
    val includeEta: Boolean = false,
    val travelMode: TravelMode = TravelMode.MOTORBIKE,
    val listenerConnected: Boolean = false,
    val current: NavInstruction? = null,
    val lastSentText: String? = null,
    val lastSentAt: Long? = null,
    val sentCount: Int = 0,
    val history: List<SharedRoute> = emptyList(),
)
