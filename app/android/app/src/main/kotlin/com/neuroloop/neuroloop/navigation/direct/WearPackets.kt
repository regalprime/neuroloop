package com.neuroloop.neuroloop.navigation.direct

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.zip.CRC32

/** Gói "WearPacket": type (1), id (2) và payload ở một trường theo loại. */
class WearPacket(val type: Int, val id: Int, val body: ProtoMessage) {
    companion object {
        fun parse(bytes: ByteArray): WearPacket {
            val m = Proto.parse(bytes)
            return WearPacket(
                type = (m.uint(1) ?: throw ProtoException("thiếu type")).toInt(),
                id = (m.uint(2) ?: 0L).toInt(),
                body = m,
            )
        }
    }
}

/** Danh tính một quick app: tên gói + "fingerprint" (vòng tay cấp trong danh sách app). */
class BasicInfo(val packageName: String, val fingerprint: ByteArray) {
    override fun equals(other: Any?) =
        other is BasicInfo && other.packageName == packageName && other.fingerprint.contentEquals(fingerprint)

    override fun hashCode() = packageName.hashCode() * 31 + fingerprint.contentHashCode()
    override fun toString() = "BasicInfo($packageName)"
}

data class AppItem(val packageName: String, val fingerprint: ByteArray, val versionCode: Long) {
    val basicInfo get() = BasicInfo(packageName, fingerprint)
    override fun equals(other: Any?) = other is AppItem && basicInfo == other.basicInfo && versionCode == other.versionCode
    override fun hashCode() = basicInfo.hashCode()
}

data class MassPrepare(val status: Int, val remained: Long, val sliceLength: Int?)

/**
 * Dựng/đọc các gói tin cần cho: xác thực (type 1), quick app (type 20), truyền khối (type 22).
 * Số trường theo định nghĩa proto mà cộng đồng đã giải mã (Gadgetbridge, AstroBox).
 */
object WearPackets {

    const val TYPE_ACCOUNT = 1
    const val TYPE_APP = 20
    const val TYPE_MASS = 22

    const val ID_AUTH_VERIFY = 26
    const val ID_AUTH_CONFIRM = 27

    const val APP_LIST = 0
    const val APP_PREPARE_INSTALL = 1
    const val APP_INSTALL_RESULT = 2
    const val APP_LAUNCH = 4
    const val APP_REQUEST_STATUS = 6
    const val APP_STATUS = 7
    const val APP_MSG_TO_WATCH = 8
    const val APP_MSG_FROM_WATCH = 9

    const val MASS_PREPARE = 0
    const val MASS_TYPE_APP = 64

    const val STATUS_CONNECTED = 1
    const val STATUS_DISCONNECTED = 2

    private const val F_ACCOUNT = 3
    private const val F_APP = 22
    private const val F_MASS = 24
    private const val F_ERROR = 100

    private fun packet(type: Int, id: Int, field: Int? = null, payload: ProtoWriter? = null): ByteArray {
        val w = ProtoWriter().uint(1, type).uint(2, id)
        if (field != null && payload != null) w.message(field, payload)
        return w.toByteArray()
    }

    private fun info(i: BasicInfo) = ProtoWriter().string(1, i.packageName).bytes(2, i.fingerprint)

    // ---------- điện thoại → vòng tay ----------

    fun authVerify(phoneNonce: ByteArray): ByteArray =
        packet(TYPE_ACCOUNT, ID_AUTH_VERIFY, F_ACCOUNT, ProtoWriter().message(30, ProtoWriter().bytes(1, phoneNonce)))

    fun authConfirm(appSign: ByteArray, encryptedDevice: ByteArray): ByteArray =
        packet(
            TYPE_ACCOUNT, ID_AUTH_CONFIRM, F_ACCOUNT,
            ProtoWriter().message(32, ProtoWriter().bytes(1, appSign).bytes(2, encryptedDevice)),
        )

    /** Thông tin điện thoại gửi kèm (mã hoá CCM) ở bước xác nhận. Loại 0 = Android. */
    fun companionDevice(apiLevel: Float, name: String, region: String): ByteArray =
        ProtoWriter().uint(1, 0).float(2, apiLevel).string(3, name).uint(4, 224).string(5, region).toByteArray()

    fun installedList(): ByteArray = packet(TYPE_APP, APP_LIST)

    fun prepareInstall(packageName: String, versionCode: Long, size: Int): ByteArray =
        packet(
            TYPE_APP, APP_PREPARE_INSTALL, F_APP,
            ProtoWriter().message(
                2, ProtoWriter().string(1, packageName).uint(2, versionCode).uint(3, size),
            ),
        )

    fun massPrepare(md5: ByteArray, length: Int, dataType: Int = MASS_TYPE_APP): ByteArray =
        packet(
            TYPE_MASS, MASS_PREPARE, F_MASS,
            ProtoWriter().message(1, ProtoWriter().uint(1, dataType).bytes(2, md5).uint(3, length)),
        )

    fun launch(app: BasicInfo, uri: String): ByteArray =
        packet(TYPE_APP, APP_LAUNCH, F_APP, ProtoWriter().message(6, ProtoWriter().message(1, info(app)).string(2, uri)))

    fun appStatus(app: BasicInfo, status: Int): ByteArray =
        packet(TYPE_APP, APP_STATUS, F_APP, ProtoWriter().message(8, ProtoWriter().message(1, info(app)).uint(2, status)))

    fun message(app: BasicInfo, content: ByteArray): ByteArray =
        packet(
            TYPE_APP, APP_MSG_TO_WATCH, F_APP,
            ProtoWriter().message(9, ProtoWriter().message(1, info(app)).bytes(2, content)),
        )

    // ---------- vòng tay → điện thoại ----------

    fun errorCode(p: WearPacket): Long? = p.body.uint(F_ERROR)

    /** @return (device_random, device_sign) */
    fun deviceVerify(p: WearPacket): Pair<ByteArray, ByteArray>? {
        val v = p.body.message(F_ACCOUNT)?.message(31) ?: return null
        return (v.bytes(1) ?: return null) to (v.bytes(2) ?: return null)
    }

    /** true/false theo confirm_result; null nếu gói không có trường đó. */
    fun deviceConfirm(p: WearPacket): Boolean? =
        p.body.message(F_ACCOUNT)?.message(33)?.uint(1)?.let { it != 0L }

    fun accountError(p: WearPacket): Long? = p.body.message(F_ACCOUNT)?.uint(3)

    /** @return (prepare_status, expected_slice_length) */
    fun installResponse(p: WearPacket): Pair<Int, Int?>? {
        val r = p.body.message(F_APP)?.message(3) ?: return null
        return (r.uint(1) ?: 0L).toInt() to r.uint(2)?.toInt()
    }

    fun installResult(p: WearPacket): Int? = p.body.message(F_APP)?.message(4)?.uint(1)?.toInt()

    fun massPrepareResponse(p: WearPacket): MassPrepare? {
        val r = p.body.message(F_MASS)?.message(2) ?: return null
        return MassPrepare(
            status = (r.uint(2) ?: 0L).toInt(),
            remained = r.uint(4) ?: 0L,
            sliceLength = r.uint(5)?.toInt(),
        )
    }

    fun appItems(p: WearPacket): List<AppItem> =
        p.body.message(F_APP)?.message(1)?.messages(1).orEmpty().mapNotNull { m ->
            val name = m.string(1) ?: return@mapNotNull null
            AppItem(name, m.bytes(2) ?: ByteArray(0), m.uint(3) ?: 0L)
        }

    /** basic_info (trường 5) — vòng tay gửi khi app trên vòng tay hỏi trạng thái điện thoại (20/6). */
    fun basicInfo(p: WearPacket): BasicInfo? = p.body.message(F_APP)?.message(5)?.let(::readInfo)

    fun messageContent(p: WearPacket): Pair<BasicInfo, ByteArray>? {
        val m = p.body.message(F_APP)?.message(9) ?: return null
        val i = m.message(1)?.let(::readInfo) ?: return null
        return i to (m.bytes(2) ?: ByteArray(0))
    }

    private fun readInfo(m: ProtoMessage): BasicInfo? =
        m.string(1)?.let { BasicInfo(it, m.bytes(2) ?: ByteArray(0)) }
}

/** Gói dữ liệu khối (cài app, mặt đồng hồ…) gửi trên kênh 2. */
object Mass {

    /** nén(0) | loại | MD5(16) | độ dài u32 LE | dữ liệu | CRC-32 u32 LE (trên mọi byte trước). */
    fun container(file: ByteArray, dataType: Int = WearPackets.MASS_TYPE_APP, from: Int = 0): ByteArray {
        val md5 = MessageDigest.getInstance("MD5").digest(file)
        val body = file.size - from
        val bb = ByteBuffer.allocate(22 + body + 4).order(ByteOrder.LITTLE_ENDIAN)
        bb.put(0).put(dataType.toByte()).put(md5).putInt(body).put(file, from, body)
        val crc = CRC32().apply { update(bb.array(), 0, 22 + body) }.value
        bb.putInt(crc.toInt())
        return bb.array()
    }

    /**
     * Cắt khúc: mỗi khúc = tổng số khúc u16 LE | thứ tự u16 LE (từ 1) | dữ liệu.
     * [sliceLength] tính cả 2 byte L2 (kênh, opcode) nên phần dữ liệu = sliceLength − 6.
     */
    fun slices(container: ByteArray, sliceLength: Int): List<ByteArray> {
        val per = (sliceLength - 6).coerceAtLeast(16)
        val total = (container.size + per - 1) / per
        require(total <= 0xFFFF) { "quá nhiều khúc" }
        return (0 until total).map { i ->
            val from = i * per
            val n = minOf(per, container.size - from)
            ByteBuffer.allocate(4 + n).order(ByteOrder.LITTLE_ENDIAN)
                .putShort(total.toShort()).putShort((i + 1).toShort())
                .put(container, from, n)
                .array()
        }
    }
}
