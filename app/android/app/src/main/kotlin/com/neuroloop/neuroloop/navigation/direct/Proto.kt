package com.neuroloop.neuroloop.navigation.direct

import java.io.ByteArrayOutputStream

/**
 * Bộ mã hoá/giải mã protobuf (proto2) tối giản cho các gói tin vòng tay Xiaomi.
 * Chỉ hỗ trợ những gì cần: varint, length-delimited, fixed32 (float), fixed64 (bỏ qua).
 */
class ProtoException(message: String) : Exception(message)

class ProtoWriter {
    private val out = ByteArrayOutputStream()

    fun uint(field: Int, value: Long): ProtoWriter = apply {
        tag(field, WIRE_VARINT)
        varint(value)
    }

    fun uint(field: Int, value: Int): ProtoWriter = uint(field, value.toLong() and 0xFFFFFFFFL)

    fun bool(field: Int, value: Boolean): ProtoWriter = uint(field, if (value) 1L else 0L)

    fun bytes(field: Int, value: ByteArray): ProtoWriter = apply {
        tag(field, WIRE_LEN)
        varint(value.size.toLong())
        out.write(value)
    }

    fun string(field: Int, value: String): ProtoWriter = bytes(field, value.toByteArray(Charsets.UTF_8))

    fun message(field: Int, value: ProtoWriter): ProtoWriter = bytes(field, value.toByteArray())

    fun float(field: Int, value: Float): ProtoWriter = apply {
        tag(field, WIRE_FIXED32)
        val bits = java.lang.Float.floatToIntBits(value)
        for (i in 0 until 4) out.write((bits ushr (8 * i)) and 0xFF)
    }

    fun toByteArray(): ByteArray = out.toByteArray()

    private fun tag(field: Int, wire: Int) = varint(((field shl 3) or wire).toLong())

    private fun varint(v: Long) {
        var x = v
        while (x and 0x7FL.inv() != 0L) {
            out.write(((x and 0x7F) or 0x80).toInt())
            x = x ushr 7
        }
        out.write(x.toInt())
    }

    companion object {
        const val WIRE_VARINT = 0
        const val WIRE_FIXED64 = 1
        const val WIRE_LEN = 2
        const val WIRE_FIXED32 = 5
    }
}

/** Một message đã giải mã: số trường → danh sách giá trị theo thứ tự xuất hiện. */
class ProtoMessage internal constructor(private val fields: Map<Int, List<Any>>) {

    private class Fixed32(val bits: Int)
    private class Fixed64(val bits: Long)

    fun has(field: Int): Boolean = fields[field]?.isNotEmpty() == true

    /** proto2: với trường đơn, giá trị xuất hiện sau cùng thắng. */
    fun uint(field: Int): Long? = fields[field]?.lastOrNull { it is Long } as Long?

    fun bytes(field: Int): ByteArray? = fields[field]?.lastOrNull { it is ByteArray } as ByteArray?

    fun string(field: Int): String? = bytes(field)?.toString(Charsets.UTF_8)

    fun float(field: Int): Float? =
        (fields[field]?.lastOrNull { it is Fixed32 } as Fixed32?)?.let { java.lang.Float.intBitsToFloat(it.bits) }

    fun message(field: Int): ProtoMessage? = bytes(field)?.let { Proto.parse(it) }

    fun messages(field: Int): List<ProtoMessage> =
        fields[field].orEmpty().filterIsInstance<ByteArray>().map { Proto.parse(it) }

    companion object {
        internal fun fixed32(bits: Int): Any = Fixed32(bits)
        internal fun fixed64(bits: Long): Any = Fixed64(bits)
    }
}

object Proto {

    fun parse(bytes: ByteArray): ProtoMessage {
        val fields = LinkedHashMap<Int, MutableList<Any>>()
        var pos = 0

        fun readVarint(): Long {
            var shift = 0
            var result = 0L
            while (true) {
                if (pos >= bytes.size) throw ProtoException("varint bị cắt")
                val b = bytes[pos++].toInt() and 0xFF
                result = result or ((b and 0x7F).toLong() shl shift)
                if (b and 0x80 == 0) return result
                shift += 7
                if (shift > 63) throw ProtoException("varint quá dài")
            }
        }

        fun need(n: Int) {
            if (n < 0 || pos + n > bytes.size) throw ProtoException("dữ liệu bị cắt")
        }

        while (pos < bytes.size) {
            val key = readVarint()
            val field = (key ushr 3).toInt()
            if (field <= 0) throw ProtoException("số trường sai")
            val value: Any = when ((key and 7).toInt()) {
                ProtoWriter.WIRE_VARINT -> readVarint()
                ProtoWriter.WIRE_LEN -> {
                    val len = readVarint()
                    if (len > Int.MAX_VALUE) throw ProtoException("độ dài sai")
                    need(len.toInt())
                    bytes.copyOfRange(pos, pos + len.toInt()).also { pos += len.toInt() }
                }
                ProtoWriter.WIRE_FIXED32 -> {
                    need(4)
                    var bits = 0
                    for (i in 0 until 4) bits = bits or ((bytes[pos + i].toInt() and 0xFF) shl (8 * i))
                    pos += 4
                    ProtoMessage.fixed32(bits)
                }
                ProtoWriter.WIRE_FIXED64 -> {
                    need(8)
                    var bits = 0L
                    for (i in 0 until 8) bits = bits or ((bytes[pos + i].toLong() and 0xFF) shl (8 * i))
                    pos += 8
                    ProtoMessage.fixed64(bits)
                }
                else -> throw ProtoException("wire type không hỗ trợ")
            }
            fields.getOrPut(field) { mutableListOf() }.add(value)
        }
        return ProtoMessage(fields)
    }
}
