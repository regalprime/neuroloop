package com.neuroloop.neuroloop.navigation.map

import com.neuroloop.neuroloop.navigation.Maneuver
import com.neuroloop.neuroloop.navigation.NavInstruction

/**
 * Chế độ "theo Google Maps": lời chia sẻ không có điểm đến (Maps đang dẫn đường chỉ chia sẻ được "tiến độ chuyến đi",
 * link đó không chứa toạ độ). Không có tuyến để tự tính → vòng tay hiện bản đồ quanh vị trí hiện tại + chỉ dẫn rẽ
 * đọc từ thông báo của Google Maps.
 */
object FollowGuidance {

    const val WAITING = "Đang chờ chỉ dẫn từ Google Maps"
    const val SOURCE = "Theo chỉ dẫn Google Maps"

    /** Google Maps không còn thông báo dẫn đường lâu thế này → coi như đã dừng dẫn đường. */
    const val ENDED_AFTER_MS = 45_000L

    data class View(
        val maneuver: Maneuver,
        val distanceText: String,
        val distanceMeters: Int?,
        val instruction: String,
        val durationText: String,
        val arrived: Boolean,
    )

    /**
     * Maps chỉ cập nhật thông báo khi chỉ dẫn đổi (đi thẳng lâu thì không), nên dùng chỉ dẫn mới nhất bất kể đã cũ bao lâu;
     * Maps dừng dẫn đường thì kho chỉ dẫn tự xoá (→ null).
     */
    fun view(google: NavInstruction?): View = when {
        google == null -> View(Maneuver.STRAIGHT, "", null, WAITING, "", arrived = false)
        google.maneuver == Maneuver.ARRIVE -> View(
            Maneuver.ARRIVE, "Đến nơi", 0, google.instruction, google.eta.orEmpty(), arrived = true,
        )
        else -> View(
            google.maneuver, google.distanceText.orEmpty(), google.distanceMeters, google.instruction,
            google.eta.orEmpty(), arrived = false,
        )
    }

    /** @param lastSeenAt lần cuối còn thấy chỉ dẫn của Maps (0 = chưa thấy lần nào). */
    fun ended(lastSeenAt: Long, now: Long): Boolean = lastSeenAt > 0 && now - lastSeenAt > ENDED_AFTER_MS
}
