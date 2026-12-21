package com.neuroloop.neuroloop.navigation.direct

import java.io.ByteArrayOutputStream

/**
 * Khung truyền "V2" của vòng tay Xiaomi (dùng chung cho Bluetooth Classic SPP và BLE):
 *
 *   A5 A5 | loại (4 bit thấp) | seq | độ dài u16 LE | CRC-16/ARC u16 LE (trên payload) | payload
 *
 * Payload của khung DATA là "L2": kênh | opcode | thân.
 */
object WearFraming {

    const val TYPE_NAK = 0
    const val TYPE_ACK = 1
    const val TYPE_CONFIG = 2
    const val TYPE_DATA = 3

    const val CH_PB = 1
    const val CH_MASS = 2

    const val OP_PLAIN = 1
    const val OP_ENC = 2

    const val CONFIG_START_REQUEST = 1
    const val CONFIG_START_RESPONSE = 2

    const val HEADER = 8

    /** Gói hỏi phiên bản kiểu V1 mà Gadgetbridge gửi đầu tiên khi nối SPP. */
    val SPP_VERSION_PROBE: ByteArray
        get() = byteArrayOf(
            0xBA.toByte(), 0xDC.toByte(), 0xFE.toByte(), 0x00, 0xC0.toByte(), 0x03, 0x00, 0x00, 0x00, 0x00, 0xEF.toByte(),
        )

    class Frame(val type: Int, val seq: Int, val payload: ByteArray)

    fun crc16Arc(data: ByteArray, offset: Int = 0, length: Int = data.size - offset): Int {
        var crc = 0
        for (i in offset until offset + length) {
            crc = crc xor (data[i].toInt() and 0xFF)
            repeat(8) { crc = if (crc and 1 != 0) (crc ushr 1) xor 0xA001 else crc ushr 1 }
        }
        return crc and 0xFFFF
    }

    fun frame(type: Int, seq: Int, payload: ByteArray): ByteArray {
        require(payload.size <= 0xFFFF) { "payload quá lớn" }
        val crc = crc16Arc(payload)
        val out = ByteArray(HEADER + payload.size)
        out[0] = 0xA5.toByte()
        out[1] = 0xA5.toByte()
        out[2] = (type and 0x0F).toByte()
        out[3] = seq.toByte()
        out[4] = payload.size.toByte()
        out[5] = (payload.size ushr 8).toByte()
        out[6] = crc.toByte()
        out[7] = (crc ushr 8).toByte()
        System.arraycopy(payload, 0, out, HEADER, payload.size)
        return out
    }

    /**
     * Cấu hình phiên mà app chính hãng gửi: phiên bản 1.0.0, khung tối đa 0xFC00,
     * cửa sổ gửi 32, thời gian chờ 10 000 ms. Mỗi mục: khoá u8 | độ dài u16 LE | giá trị.
     */
    fun sessionConfigPayload(): ByteArray {
        val o = ByteArrayOutputStream()
        o.write(CONFIG_START_REQUEST)
        fun tlv(key: Int, vararg value: Int) {
            o.write(key)
            o.write(value.size)
            o.write(0)
            value.forEach { o.write(it) }
        }
        tlv(1, 0x01, 0x00, 0x00)
        tlv(2, 0x00, 0xFC)
        tlv(3, 0x20, 0x00)
        tlv(4, 0x10, 0x27)
        return o.toByteArray()
    }

    fun l2(channel: Int, opcode: Int, body: ByteArray): ByteArray {
        val out = ByteArray(2 + body.size)
        out[0] = (channel and 0x0F).toByte()
        out[1] = opcode.toByte()
        System.arraycopy(body, 0, out, 2, body.size)
        return out
    }
}

/**
 * Tách khung V2 từ luồng byte (socket có thể trả về nửa khung, hoặc nhiều khung một lúc).
 * Bỏ qua rác, khung trả lời V1 (BA DC FE … EF) và khung sai CRC.
 */
class FrameParser {
    private var buf = ByteArray(0)

    /** Số khung trả lời V1 (SPP hỏi phiên bản) đã thấy. */
    @Volatile
    var v1Replies = 0
        private set

    fun feed(bytes: ByteArray): List<WearFraming.Frame> {
        buf += bytes
        val out = mutableListOf<WearFraming.Frame>()
        var pos = 0
        while (true) {
            val remain = buf.size - pos
            if (remain < 2) break
            val b0 = buf[pos].toInt() and 0xFF
            val b1 = buf[pos + 1].toInt() and 0xFF
            if (b0 == 0xA5 && b1 == 0xA5) {
                if (remain < WearFraming.HEADER) break
                val len = (buf[pos + 4].toInt() and 0xFF) or ((buf[pos + 5].toInt() and 0xFF) shl 8)
                if (remain < WearFraming.HEADER + len) break
                val crc = (buf[pos + 6].toInt() and 0xFF) or ((buf[pos + 7].toInt() and 0xFF) shl 8)
                if (WearFraming.crc16Arc(buf, pos + WearFraming.HEADER, len) == crc) {
                    out += WearFraming.Frame(
                        type = buf[pos + 2].toInt() and 0x0F,
                        seq = buf[pos + 3].toInt() and 0xFF,
                        payload = buf.copyOfRange(pos + WearFraming.HEADER, pos + WearFraming.HEADER + len),
                    )
                    pos += WearFraming.HEADER + len
                } else {
                    pos += 1 // CRC sai: dò lại từ byte kế tiếp
                }
            } else if (b0 == 0xBA && b1 == 0xDC) {
                if (remain < 7) break
                // V1: BA DC FE | kênh | cờ | độ dài u16 LE (gồm 3 byte đầu payload) | … | EF
                val len = (buf[pos + 5].toInt() and 0xFF) or ((buf[pos + 6].toInt() and 0xFF) shl 8)
                if (remain < 8 + len) break
                v1Replies++
                pos += 8 + len
            } else {
                pos += 1
            }
        }
        buf = buf.copyOfRange(pos, buf.size)
        if (buf.size > 256 * 1024) buf = ByteArray(0) // phòng hờ rác vô hạn
        return out
    }
}
