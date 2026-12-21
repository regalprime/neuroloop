package com.neuroloop.neuroloop.navigation.direct

import java.io.BufferedInputStream
import java.io.FilterInputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream

/** Một auth key tìm thấy trong log Mi Fitness, kèm MAC / tên vòng tay nếu có ngay gần đó. */
data class KeyCandidate(val key: String, val mac: String?, val model: String?)

/**
 * Tìm auth key (32 ký tự hex) trong file log Mi Fitness xuất ra (Hồ sơ → Giới thiệu → chạm logo 10 lần
 * → zip ở Download/wearablelog). Tên trường đổi theo phiên bản: `encryptKey`, `token`, `authKey`…
 * Hỗ trợ zip lồng nhau, `.gz` và file văn bản thường.
 *
 * Thứ tự kết quả: key có MAC trước, rồi key xuất hiện sau cùng (ghép đôi gần nhất) trước.
 */
object AuthKeyExtractor {

    private val KEY = Regex(
        """(?i)\b(?:encryptKey|encrypt_key|authKey|auth_key|huamiAuthKey|token)\W{0,4}(?:0x)?([0-9a-f]{32})(?![0-9a-f])""",
    )
    private val MAC = Regex("""(?i)\b(?:[0-9a-f]{2}:){5}[0-9a-f]{2}\b""")
    private val MODEL = Regex("""(?:Xiaomi )?(?:Smart )?Band \d{1,2}(?: Pro| Active| NFC)?(?: [0-9A-F]{4})?""")

    private const val MAX_ENTRY = 64L * 1024 * 1024
    private const val MAX_TOTAL = 512L * 1024 * 1024
    private const val WINDOW = 400

    private class Hit(val key: String, var mac: String?, var model: String?, var lastSeen: Long)

    fun extract(input: InputStream, name: String): List<KeyCandidate> {
        val hits = LinkedHashMap<String, Hit>()
        val state = State()
        scan(BufferedInputStream(input), name, hits, state, depth = 0)
        return hits.values
            .sortedWith(compareByDescending<Hit> { it.mac != null }.thenByDescending { it.lastSeen })
            .map { KeyCandidate(it.key, it.mac?.uppercase(), it.model) }
    }

    private class State {
        var total = 0L
        var order = 0L
    }

    private fun scan(input: BufferedInputStream, name: String, hits: MutableMap<String, Hit>, st: State, depth: Int) {
        if (depth > 4 || st.total > MAX_TOTAL) return
        input.mark(4)
        val magic = ByteArray(4)
        var n = 0
        while (n < 4) {
            val r = input.read(magic, n, 4 - n)
            if (r < 0) break
            n += r
        }
        input.reset()
        when {
            n >= 4 && magic[0] == 'P'.code.toByte() && magic[1] == 'K'.code.toByte() -> {
                val zip = ZipInputStream(input)
                var e = zip.nextEntry
                while (e != null) {
                    if (!e.isDirectory) scan(BufferedInputStream(NonClosing(zip)), e.name, hits, st, depth + 1)
                    e = zip.nextEntry
                }
            }
            n >= 2 && magic[0] == 0x1F.toByte() && magic[1] == 0x8B.toByte() ->
                scan(BufferedInputStream(GZIPInputStream(NonClosing(input))), name.removeSuffix(".gz"), hits, st, depth + 1)
            else -> scanText(readCapped(input, st), hits, st)
        }
    }

    private fun readCapped(input: InputStream, st: State): String {
        val bytes = input.readNBytesCompat(MAX_ENTRY)
        st.total += bytes.size
        // ISO-8859-1 giữ nguyên từng byte → regex ASCII vẫn khớp với mọi mã hoá
        return String(bytes, Charsets.ISO_8859_1)
    }

    private fun scanText(text: String, hits: MutableMap<String, Hit>, st: State) {
        for (m in KEY.findAll(text)) {
            val key = m.groupValues[1].lowercase()
            if (key.all { it == '0' } || key.all { it == 'f' }) continue
            // chỉ tìm MAC / tên máy trên cùng dòng log, trong khoảng ±WINDOW ký tự
            val lineStart = text.lastIndexOf('\n', m.range.first) + 1
            val lineEnd = text.indexOf('\n', m.range.last).let { if (it < 0) text.length else it }
            val from = maxOf(lineStart, m.range.first - WINDOW)
            val to = minOf(lineEnd, m.range.last + WINDOW)
            val around = text.substring(from, to)
            val mac = MAC.find(around)?.value
            val model = MODEL.find(around)?.value?.trim()
            val hit = hits.getOrPut(key) { Hit(key, null, null, 0) }
            if (hit.mac == null) hit.mac = mac
            if (hit.model == null) hit.model = model
            hit.lastSeen = st.order++
        }
    }

    /** Đọc tối đa [limit] byte (InputStream.readNBytes chỉ có từ Android 13). */
    private fun InputStream.readNBytesCompat(limit: Long): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(64 * 1024)
        var total = 0L
        while (total < limit) {
            val r = read(buf, 0, minOf(buf.size.toLong(), limit - total).toInt())
            if (r < 0) break
            out.write(buf, 0, r)
            total += r
        }
        return out.toByteArray()
    }

    private class NonClosing(input: InputStream) : FilterInputStream(input) {
        override fun close() = Unit
    }

    /** Tiện cho nhập tay: chuỗi 32 hex (có thể có "0x"). */
    fun fromText(text: String): KeyCandidate? =
        WearCrypto.parseAuthKey(text)?.let { b -> KeyCandidate(b.joinToString("") { "%02x".format(it) }, null, null) }
}
