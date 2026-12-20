package com.neuroloop.neuroloop.navigation.map

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.util.zip.CRC32
import java.util.zip.Deflater

/**
 * Mã hoá PNG 4-bit 16 màu (palette). Ảnh bản đồ 192×490 nén còn vài KB,
 * đủ nhỏ để gửi qua Mi Fitness theo từng khúc.
 */
object IndexedPng {

    /** Bảng 16 màu: thang xám cho nền bản đồ + màu nhấn cho tuyến, vị trí, điểm đến. */
    val PALETTE: IntArray = intArrayOf(
        0x000000, 0x161616, 0x262626, 0x383838,
        0x4C4C4C, 0x646464, 0x808080, 0xA6A6A6,
        0xD0D0D0, 0xFFFFFF, 0x00E5FF, 0x00838F,
        0xFF9800, 0xF44336, 0x4CAF50, 0xFFD54F,
    )

    /** [argb]: pixel ARGB theo hàng. Pixel được đưa về màu gần nhất trong [palette]. */
    fun encode(argb: IntArray, width: Int, height: Int, palette: IntArray = PALETTE): ByteArray {
        require(argb.size == width * height) { "pixel count mismatch" }
        require(palette.size in 1..16) { "palette must have 1..16 colors" }

        val cache = HashMap<Int, Int>(256)
        val rowBytes = (width + 1) / 2
        val raw = ByteArray((rowBytes + 1) * height)
        var o = 0
        for (y in 0 until height) {
            raw[o++] = 0 // filter: None
            var x = 0
            while (x < width) {
                val hi = nearest(argb[y * width + x], palette, cache)
                val lo = if (x + 1 < width) nearest(argb[y * width + x + 1], palette, cache) else 0
                raw[o++] = ((hi shl 4) or lo).toByte()
                x += 2
            }
        }

        val out = ByteArrayOutputStream()
        val data = DataOutputStream(out)
        data.write(byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 13, 10, 26, 10))

        val ihdr = ByteArrayOutputStream().also {
            val d = DataOutputStream(it)
            d.writeInt(width)
            d.writeInt(height)
            d.writeByte(4) // bit depth
            d.writeByte(3) // color type: indexed
            d.writeByte(0)
            d.writeByte(0)
            d.writeByte(0)
        }.toByteArray()
        chunk(data, "IHDR", ihdr)

        val plte = ByteArray(palette.size * 3)
        palette.forEachIndexed { i, c ->
            plte[i * 3] = (c shr 16 and 0xFF).toByte()
            plte[i * 3 + 1] = (c shr 8 and 0xFF).toByte()
            plte[i * 3 + 2] = (c and 0xFF).toByte()
        }
        chunk(data, "PLTE", plte)

        val deflater = Deflater(Deflater.BEST_COMPRESSION)
        deflater.setInput(raw)
        deflater.finish()
        val z = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (!deflater.finished()) {
            val n = deflater.deflate(buf)
            z.write(buf, 0, n)
        }
        deflater.end()
        chunk(data, "IDAT", z.toByteArray())
        chunk(data, "IEND", ByteArray(0))
        data.flush()
        return out.toByteArray()
    }

    private fun nearest(argb: Int, palette: IntArray, cache: HashMap<Int, Int>): Int {
        val rgb = argb and 0xFFFFFF
        cache[rgb]?.let { return it }
        val r = rgb shr 16 and 0xFF
        val g = rgb shr 8 and 0xFF
        val b = rgb and 0xFF
        var best = 0
        var bestD = Int.MAX_VALUE
        for (i in palette.indices) {
            val c = palette[i]
            val dr = r - (c shr 16 and 0xFF)
            val dg = g - (c shr 8 and 0xFF)
            val db = b - (c and 0xFF)
            // Trọng số theo độ nhạy mắt người
            val d = 3 * dr * dr + 4 * dg * dg + 2 * db * db
            if (d < bestD) {
                bestD = d
                best = i
            }
        }
        if (cache.size < 4096) cache[rgb] = best
        return best
    }

    private fun chunk(out: DataOutputStream, type: String, body: ByteArray) {
        val typeBytes = type.toByteArray(Charsets.US_ASCII)
        out.writeInt(body.size)
        out.write(typeBytes)
        out.write(body)
        val crc = CRC32()
        crc.update(typeBytes)
        crc.update(body)
        out.writeInt(crc.value.toInt())
    }
}
