package com.neuroloop.neuroloop.navigation.map

/** Trạng thái kênh điện thoại ↔ app trên vòng tay (qua Mi Fitness SDK hoặc kết nối thẳng). */
enum class BandLinkState(val label: String) {
    SDK_MISSING("Thiếu SDK Xiaomi (xms-wearable-lib) trong app"),
    CONNECTING("Đang kết nối vòng tay…"),
    NO_DEVICE("Không thấy vòng tay — mở Mi Fitness và kết nối Mi Band"),
    NEED_PERMISSION("Chưa được Mi Fitness cấp quyền"),
    APP_NOT_INSTALLED("Chưa cài app NeuroLoop trên vòng tay"),
    READY("Đã kết nối vòng tay"),
    ERROR("Lỗi kết nối vòng tay"),

    // Kết nối thẳng (không qua Mi Fitness)
    NEED_KEY("Chưa có auth key của vòng tay"),
    BAND_BUSY("Vòng tay đang bận — tắt Mi Fitness rồi thử lại"),
    AUTH_FAILED("Auth key không đúng với vòng tay"),
}

/**
 * Kênh gửi/nhận tin nhắn với quick app trên vòng tay.
 * Bản thật nằm ở `src/xms/kotlin` (cần file AAR của Xiaomi), bản giả lập ở `src/noxms/kotlin`.
 */
interface BandLink {
    val sdkAvailable: Boolean

    /** Các bước kết nối đã kiểm tra (✓ / ✗), để người dùng thấy kẹt ở đâu. */
    val trace: List<String> get() = emptyList()
    fun connect(onState: (BandLinkState, String?) -> Unit)
    fun setOnMessage(handler: (String) -> Unit)
    /** @return true nếu vòng tay (hoặc Mi Fitness) xác nhận đã nhận. */
    suspend fun send(text: String): Boolean
    fun launchWearApp()
    fun close()
}
