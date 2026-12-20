package com.neuroloop.neuroloop.navigation

import android.graphics.Bitmap
import android.graphics.Color

/**
 * Dự phòng khi chữ trong thông báo không nói hướng rẽ (Google Maps đôi khi chỉ ghi
 * tên đường, còn hướng rẽ nằm trong icon mũi tên).
 *
 * Cách đoán: lấy các điểm ảnh sáng (mũi tên trắng) ở nửa trên icon — nơi có đầu mũi tên —
 * rồi xem trọng tâm lệch trái hay phải. Chỉ phân biệt TRÁI / PHẢI / THẲNG, đủ để
 * vòng tay hiện đúng mũi tên cơ bản.
 */
object IconDirectionGuesser {

    private const val SAMPLE = 48

    fun guess(icon: Bitmap?): Maneuver {
        if (icon == null || icon.width < 8 || icon.height < 8) return Maneuver.UNKNOWN
        return try {
            val bmp = Bitmap.createScaledBitmap(icon, SAMPLE, SAMPLE, true)
            val pixels = IntArray(SAMPLE * SAMPLE)
            bmp.getPixels(pixels, 0, SAMPLE, 0, 0, SAMPLE, SAMPLE)
            if (bmp != icon) bmp.recycle()

            var centroid = centroidX(pixels) { c ->
                Color.alpha(c) > 128 && minOf(Color.red(c), Color.green(c), Color.blue(c)) > 180
            }
            if (centroid == null) {
                centroid = centroidX(pixels) { c -> Color.alpha(c) > 128 }
            }
            when {
                centroid == null -> Maneuver.UNKNOWN
                centroid > 0.58 -> Maneuver.RIGHT
                centroid < 0.42 -> Maneuver.LEFT
                else -> Maneuver.STRAIGHT
            }
        } catch (_: Exception) {
            Maneuver.UNKNOWN
        }
    }

    private inline fun centroidX(pixels: IntArray, isArrow: (Int) -> Boolean): Double? {
        var sum = 0L
        var count = 0
        for (y in 0 until SAMPLE / 2) {
            for (x in 0 until SAMPLE) {
                if (isArrow(pixels[y * SAMPLE + x])) {
                    sum += x
                    count++
                }
            }
        }
        // Quá ít điểm hoặc gần như kín icon (nền đặc) → không đoán được
        val total = SAMPLE * SAMPLE / 2
        if (count < total / 50 || count > total * 9 / 10) return null
        return (sum.toDouble() / count + 0.5) / SAMPLE
    }
}
