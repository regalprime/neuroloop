package com.neuroloop.neuroloop.navigation.mifit

/**
 * Các lệnh của dịch vụ "XMS wearable" nằm trong Mi Fitness / 小米运动健康 — kênh mà SDK interconnect
 * chính thức của Xiaomi dùng. Mi Fitness vẫn giữ kết nối Bluetooth với vòng tay; app chỉ nhờ nó chuyển tin
 * tới quick app cùng tên gói + cùng chữ ký trên vòng tay. Không cần tắt Mi Fitness.
 */
interface XmsApi {
    suspend fun connectedNodes(): List<XmsNode>
    suspend fun checkPermission(nodeId: String, permission: String): Boolean
    suspend fun requestPermission(nodeId: String, permissions: List<String>): List<String>
    suspend fun isWearAppInstalled(nodeId: String): Boolean

    /** @return mã [XmsStatus]. */
    suspend fun launchWearApp(nodeId: String, uri: String): Int
    suspend fun sendMessage(nodeId: String, data: ByteArray): Int
    suspend fun addListener(nodeId: String, onMessage: (ByteArray) -> Unit): Int
    suspend fun removeListener(nodeId: String): Int

    /** Thông tin thô để chẩn đoán (mức API, dữ liệu Mi Fitness trả về lần hỏi vòng tay gần nhất). */
    fun diagnostics(): List<String> = emptyList()
    fun close()
}

data class XmsNode(val id: String, val name: String?)

class XmsException(val code: Int, message: String = XmsStatus.text(code)) : Exception(message)

object XmsStatus {
    const val SUCCESS = 0
    const val CANCELLED = -1
    const val TIMEOUT = -2
    const val INTERRUPTED = -3
    const val DISCONNECTED = -4
    const val PACKAGE_NOT_INSTALLED = -5
    const val SIGNATURE_VERIFY_FAILED = -6
    const val PERMISSION_DENIED = -7
    const val APP_NOT_INSTALLED = -8

    /** Mã nội bộ: gọi dịch vụ lỗi (RemoteException / SecurityException / Mi Fitness không trả lời). */
    const val REMOTE_ERROR = -100

    const val PERMISSION_DEVICE_MANAGER = "data_manager"
    const val PERMISSION_NOTIFY = "notify"

    fun text(code: Int): String = when (code) {
        SUCCESS -> "OK"
        CANCELLED -> "Đã huỷ"
        TIMEOUT -> "Vòng tay không trả lời (hết thời gian)"
        INTERRUPTED -> "Bị gián đoạn"
        DISCONNECTED -> "Mi Fitness đang không kết nối vòng tay"
        PACKAGE_NOT_INSTALLED -> "Mi Fitness không thấy app NeuroLoop (tên gói)"
        SIGNATURE_VERIFY_FAILED -> "Chữ ký app trên vòng tay khác APK — cài lại file .rpk lấy từ chính APK này"
        PERMISSION_DENIED -> "Mi Fitness chưa cho NeuroLoop gửi tin tới vòng tay"
        APP_NOT_INSTALLED -> "Chưa có app bản đồ trên vòng tay"
        REMOTE_ERROR -> "Không gọi được dịch vụ của Mi Fitness"
        else -> "Lỗi Mi Fitness (mã $code)"
    }
}
