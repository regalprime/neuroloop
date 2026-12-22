package com.neuroloop.neuroloop.navigation.map

/**
 * Bảng 16 màu cho khung gửi lên vòng tay: các màu giao diện cố định (thanh xanh, tuyến, chữ…)
 * + các màu nền bản đồ chọn bằng median cut từ chính ảnh. Nhờ vậy đất, đường, công viên, sông
 * giữ đúng màu như Google Maps thay vì bị ép về thang xám.
 */
object PaletteBuilder {

    private const val MAX_COLORS = 16
    /** Pixel gần màu cố định hơn ngưỡng này (bình phương khoảng cách RGB) thì không tính là màu nền. */
    private const val FIXED_NEAR = 24 * 24

    /**
     * @param argb ảnh theo hàng, [width]×[height]
     * @param fixed màu RGB (không alpha) luôn nằm đầu bảng
     * @param mapTop/mapBottom vùng bản đồ để lấy mẫu màu nền
     * @return bảng màu RGB, tối đa 16 màu, không trùng
     */
    fun build(argb: IntArray, width: Int, height: Int, fixed: IntArray, mapTop: Int, mapBottom: Int): IntArray {
        val result = LinkedHashSet<Int>()
        fixed.forEach { result += it and 0xFFFFFF }
        val slots = MAX_COLORS - result.size
        if (slots <= 0) return result.take(MAX_COLORS).toIntArray()

        // Lấy mẫu vùng bản đồ (mỗi 2 pixel), bỏ pixel thuộc giao diện
        val samples = ArrayList<Int>()
        val top = mapTop.coerceIn(0, height)
        val bottom = mapBottom.coerceIn(top, height)
        var y = top
        while (y < bottom) {
            var x = (y / 2) % 2
            while (x < width) {
                val c = argb[y * width + x] and 0xFFFFFF
                if (result.none { dist(it, c) < FIXED_NEAR }) samples += c
                x += 2
            }
            y += 2
        }
        if (samples.isNotEmpty()) {
            for (c in medianCut(samples, slots)) {
                if (result.size >= MAX_COLORS) break
                result += c
            }
        }
        if (result.size < 2) result += if (result.contains(0)) 0xFFFFFF else 0
        return result.toIntArray()
    }

    private class Box(val colors: MutableList<Int>) {
        fun range(shift: Int): Int {
            var lo = 255
            var hi = 0
            for (c in colors) {
                val v = (c shr shift) and 0xFF
                if (v < lo) lo = v
                if (v > hi) hi = v
            }
            return hi - lo
        }

        fun widestShift(): Int {
            val r = range(16)
            val g = range(8)
            val b = range(0)
            return when {
                g >= r && g >= b -> 8
                r >= b -> 16
                else -> 0
            }
        }

        fun score(): Long = colors.size.toLong() * maxOf(range(16), range(8), range(0))

        /** Màu trung bình, làm tròn về bội số 4 để bảng màu ổn định giữa các khung. */
        fun average(): Int {
            var r = 0L
            var g = 0L
            var b = 0L
            for (c in colors) {
                r += (c shr 16) and 0xFF
                g += (c shr 8) and 0xFF
                b += c and 0xFF
            }
            val n = colors.size
            fun q(v: Long) = ((v / n).toInt() + 2 and 0xFC).coerceAtMost(255)
            return (q(r) shl 16) or (q(g) shl 8) or q(b)
        }
    }

    private fun medianCut(samples: List<Int>, count: Int): List<Int> {
        val boxes = mutableListOf(Box(samples.toMutableList()))
        while (boxes.size < count) {
            val box = boxes.filter { it.colors.size > 1 }.maxByOrNull { it.score() } ?: break
            if (box.score() == 0L) break
            val shift = box.widestShift()
            box.colors.sortBy { (it shr shift) and 0xFF }
            val mid = box.colors.size / 2
            boxes.remove(box)
            boxes += Box(box.colors.subList(0, mid).toMutableList())
            boxes += Box(box.colors.subList(mid, box.colors.size).toMutableList())
        }
        // Hộp nhiều pixel nhất lên trước
        return boxes.sortedByDescending { it.colors.size }.map { it.average() }.distinct()
    }

    private fun dist(a: Int, b: Int): Int {
        val dr = ((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)
        val dg = ((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)
        val db = (a and 0xFF) - (b and 0xFF)
        return dr * dr + dg * dg + db * db
    }
}
