package com.neuroloop.neuroloop.navigation.map

/** Trạng thái kênh điện thoại ↔ app trên vòng tay (qua Mi Fitness). */
enum class BandLinkState(val label: String) {
    SDK_MISSING("Thiếu SDK Xiaomi (xms-wearable-lib) trong app"),
    CONNECTING("Đang kết nối Mi Fitness…"),
    NO_DEVICE("Không thấy vòng tay — mở Mi Fitness và kết nối Mi Band"),
    NEED_PERMISSION("Chưa được Mi Fitness cấp quyền"),
    APP_NOT_INSTALLED("Chưa cài app NeuroLoop trên vòng tay"),
    READY("Đã kết nối vòng tay"),
    ERROR("Lỗi kết nối Mi Fitness"),
}

/**
 * Kênh gửi/nhận tin nhắn với quick app trên vòng tay.
 * Bản thật nằm ở `src/xms/kotlin` (cần file AAR của Xiaomi), bản giả lập ở `src/noxms/kotlin`.
 */
interface BandLink {
    val sdkAvailable: Boolean
    fun connect(onState: (BandLinkState, String?) -> Unit)
    fun setOnMessage(handler: (String) -> Unit)
    /** @return true nếu Mi Fitness xác nhận đã gửi. */
    suspend fun send(text: String): Boolean
    fun launchWearApp()
    fun close()
}
