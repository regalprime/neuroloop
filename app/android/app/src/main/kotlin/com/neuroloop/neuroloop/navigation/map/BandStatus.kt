package com.neuroloop.neuroloop.navigation.map

/**
 * Trạng thái "thẻ Mi Band" ở đầu tab Navi (kiểu trang thiết bị của Mi Fitness / Zepp):
 * hình vòng tay hiện đúng thứ đang có trên mặt vòng tay, một dòng trạng thái và MỘT nút chính.
 * Thuần Kotlin để kiểm thử được; giao diện ở ui/BandHeroCard.kt.
 */

/** Màn hình vòng tay đang hiện gì (để vẽ lại y hệt trên điện thoại). */
enum class BandScreenKind {
    /** Không kết nối: màn tối. */
    OFF,
    /** Đang kiểm tra kết nối. */
    CONNECTING,
    /** Đã kết nối nhưng chưa có app bản đồ trên vòng tay. */
    NOT_INSTALLED,
    /** App bản đồ đang đóng → vòng tay hiện mặt đồng hồ. */
    WATCH_FACE,
    /** App bản đồ đang mở, chưa có khung bản đồ (màn chờ của app vòng tay). */
    WAITING,
    /** Khung bản đồ thật vừa gửi lên vòng tay. */
    LIVE,
}

enum class HeroAction { NONE, OPEN_MI_FITNESS, RECHECK, INSTALL, PICK_LOG, FORCE_STOP, LAUNCH_ON_BAND, STOP }

enum class StatusTone { GOOD, WORKING, PROBLEM }

data class BandStatusInput(
    val link: BandLinkState?,
    val linkDetail: String?,
    /** true app vòng tay đang mở, false người dùng đã thoát, null chưa biết. */
    val bandAppOpen: Boolean?,
    val running: Boolean,
    val hasPreview: Boolean,
    /** Trạng thái phiên dẫn đường (cũng là chữ vòng tay hiện khi chưa có khung). */
    val status: String,
    /** Đang cài app lên vòng tay: chữ tiến trình. */
    val installing: String?,
    val waitingForceStop: Boolean,
    /** Đã có auth key (từ file log) → cài được ngay. */
    val hasKey: Boolean,
)

data class BandHero(
    val tone: StatusTone,
    val title: String,
    val detail: String?,
    val screen: BandScreenKind,
    val primary: HeroAction,
    val secondary: HeroAction = HeroAction.NONE,
)

object BandStatus {

    const val LOG_HINT =
        "Trong Mi Fitness: Hồ sơ → Giới thiệu ứng dụng → chạm logo 10 lần → OK. Rồi bấm nút dưới và chọn file zip vừa lưu " +
            "(Download/wearablelog). App tự cài lên vòng tay."

    fun hero(i: BandStatusInput): BandHero {
        val ready = i.link == BandLinkState.READY
        if (i.installing != null) {
            return BandHero(StatusTone.WORKING, "Đang cài app bản đồ", i.installing, BandScreenKind.CONNECTING, HeroAction.NONE)
        }
        if (i.waitingForceStop) {
            return BandHero(
                StatusTone.PROBLEM, "Mi Fitness đang giữ vòng tay",
                "Bấm \"Buộc dừng\" trong trang vừa mở rồi quay lại — app tự cài tiếp và mở lại Mi Fitness.",
                BandScreenKind.OFF, HeroAction.FORCE_STOP, HeroAction.INSTALL,
            )
        }
        if (i.running) {
            return when {
                !ready -> BandHero(
                    StatusTone.PROBLEM, "Mất kết nối vòng tay",
                    (i.linkDetail ?: i.link?.label ?: "Đang kết nối lại…") + " · bản đồ vẫn hiện trên điện thoại",
                    BandScreenKind.OFF, HeroAction.STOP,
                )
                i.bandAppOpen == false -> BandHero(
                    StatusTone.WORKING, "Đang dẫn đường",
                    "Bạn đã thoát app trên vòng tay — bản đồ chỉ còn hiện trên điện thoại",
                    BandScreenKind.WATCH_FACE, HeroAction.STOP, HeroAction.LAUNCH_ON_BAND,
                )
                else -> BandHero(
                    StatusTone.GOOD, "Đang hiện trên Mi Band", i.status,
                    if (i.hasPreview) BandScreenKind.LIVE else BandScreenKind.WAITING, HeroAction.STOP,
                )
            }
        }
        return when (i.link) {
            null, BandLinkState.CONNECTING -> BandHero(
                StatusTone.WORKING, "Đang kết nối…", i.linkDetail, BandScreenKind.CONNECTING, HeroAction.NONE,
            )
            BandLinkState.READY -> if (i.bandAppOpen == true) {
                BandHero(
                    StatusTone.GOOD, "Đã kết nối · app bản đồ đang mở",
                    "Chọn điểm đến bên dưới để bắt đầu", BandScreenKind.WAITING, HeroAction.NONE,
                )
            } else {
                BandHero(StatusTone.GOOD, "Đã kết nối", i.linkDetail, BandScreenKind.WATCH_FACE, HeroAction.LAUNCH_ON_BAND)
            }
            BandLinkState.APP_NOT_INSTALLED -> BandHero(
                StatusTone.WORKING, "Đã kết nối · chưa có app bản đồ",
                if (i.hasKey) "Bấm Cài — mất khoảng 1 phút" else LOG_HINT,
                BandScreenKind.NOT_INSTALLED, if (i.hasKey) HeroAction.INSTALL else HeroAction.PICK_LOG,
            )
            BandLinkState.NO_DEVICE, BandLinkState.NEED_PERMISSION, BandLinkState.ERROR -> BandHero(
                StatusTone.PROBLEM, "Chưa kết nối", i.linkDetail ?: i.link.label,
                BandScreenKind.OFF, HeroAction.OPEN_MI_FITNESS, HeroAction.RECHECK,
            )
            BandLinkState.SDK_MISSING -> BandHero(
                StatusTone.PROBLEM, "Thiếu thư viện kết nối", i.linkDetail ?: i.link.label, BandScreenKind.OFF, HeroAction.NONE,
            )
            BandLinkState.NEED_KEY, BandLinkState.AUTH_FAILED -> BandHero(
                StatusTone.PROBLEM, i.link.label, LOG_HINT, BandScreenKind.OFF, HeroAction.PICK_LOG,
            )
            BandLinkState.BAND_BUSY -> BandHero(
                StatusTone.PROBLEM, "Vòng tay đang bận", i.linkDetail ?: i.link.label,
                BandScreenKind.OFF, HeroAction.FORCE_STOP, HeroAction.RECHECK,
            )
        }
    }
}

/** Các bước thiết lập một lần (kiểu danh sách việc của Pixel Watch / Zepp); xong hết thì ẩn. */
enum class SetupKind(val title: String, val detail: String) {
    LOCATION("Vị trí", "Để vẽ bản đồ và bám tuyến khi đi"),
    NOTIFICATION_ACCESS("Đọc chỉ dẫn Google Maps", "Bật \"Truy cập thông báo\" cho NeuroLoop"),
    POST_NOTIFICATIONS("Gửi thông báo", "Để chuyển chỉ dẫn rẽ lên vòng tay"),
    BAND_CONNECTED("Kết nối Mi Band", "Qua Mi Fitness — không cần tắt Mi Fitness"),
    BAND_APP("Cài app bản đồ lên vòng tay", "Chọn file log Mi Fitness, app tự cài"),
}

data class SetupStep(val kind: SetupKind, val done: Boolean)

object SetupChecklist {

    fun steps(location: Boolean, notificationAccess: Boolean, postNotifications: Boolean, link: BandLinkState?) = listOf(
        SetupStep(SetupKind.LOCATION, location),
        SetupStep(SetupKind.NOTIFICATION_ACCESS, notificationAccess),
        SetupStep(SetupKind.POST_NOTIFICATIONS, postNotifications),
        SetupStep(SetupKind.BAND_CONNECTED, link == BandLinkState.READY || link == BandLinkState.APP_NOT_INSTALLED),
        SetupStep(SetupKind.BAND_APP, link == BandLinkState.READY),
    )

    /** Ẩn khi xong hết; lúc đang kiểm tra vòng tay thì chỉ hiện nếu thiếu quyền (tránh nháy). */
    fun visible(steps: List<SetupStep>, link: BandLinkState?): Boolean {
        val bandKinds = setOf(SetupKind.BAND_CONNECTED, SetupKind.BAND_APP)
        val missingPermission = steps.any { it.kind !in bandKinds && !it.done }
        val checking = link == null || link == BandLinkState.CONNECTING
        return missingPermission || (!checking && steps.any { !it.done })
    }
}
