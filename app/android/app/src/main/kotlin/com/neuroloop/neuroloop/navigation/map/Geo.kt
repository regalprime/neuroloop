package com.neuroloop.neuroloop.navigation.map

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

data class LatLng(val lat: Double, val lng: Double)

/** Hàm địa lý thuần Kotlin (test được bằng JUnit). */
object Geo {

    private const val EARTH_RADIUS = 6_371_008.8
    const val TILE_SIZE = 256.0

    fun distance(a: LatLng, b: LatLng): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLng = Math.toRadians(b.lng - a.lng)
        val h = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLng / 2).pow(2)
        return 2 * EARTH_RADIUS * kotlin.math.asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    /** Hướng từ a tới b, độ (0 = Bắc, theo chiều kim đồng hồ). */
    fun bearing(a: LatLng, b: LatLng): Double {
        val φ1 = Math.toRadians(a.lat)
        val φ2 = Math.toRadians(b.lat)
        val dλ = Math.toRadians(b.lng - a.lng)
        val y = sin(dλ) * cos(φ2)
        val x = cos(φ1) * sin(φ2) - sin(φ1) * cos(φ2) * cos(dλ)
        return (Math.toDegrees(atan2(y, x)) + 360) % 360
    }

    /** Toạ độ pixel thế giới Web Mercator ở mức zoom [zoom] (ô 256 px). */
    fun worldPx(p: LatLng, zoom: Int): Pair<Double, Double> {
        val scale = TILE_SIZE * 2.0.pow(zoom)
        val x = (p.lng + 180.0) / 360.0 * scale
        val latRad = Math.toRadians(p.lat.coerceIn(-85.05112878, 85.05112878))
        val y = (1 - ln(tan(latRad) + 1 / cos(latRad)) / PI) / 2 * scale
        return x to y
    }

    fun metersPerPixel(lat: Double, zoom: Int): Double =
        156_543.03392 * cos(Math.toRadians(lat)) / 2.0.pow(zoom)

    data class Projection(
        /** Đoạn [segment, segment+1] gần nhất. */
        val segment: Int,
        /** Vị trí trên đoạn, 0..1. */
        val t: Double,
        val point: LatLng,
        /** Khoảng cách từ điểm tới tuyến (m). */
        val distance: Double,
    )

    /** Chiếu [p] lên polyline trong khoảng đoạn [from, to]. Dùng phép chiếu phẳng cục bộ (đủ chính xác < vài km). */
    fun project(points: List<LatLng>, p: LatLng, from: Int = 0, to: Int = points.size - 2): Projection? {
        if (points.size < 2) return null
        val lo = from.coerceIn(0, points.size - 2)
        val hi = to.coerceIn(lo, points.size - 2)
        val kx = cos(Math.toRadians(p.lat)) * 111_320.0
        val ky = 110_540.0
        var best: Projection? = null
        for (i in lo..hi) {
            val a = points[i]
            val b = points[i + 1]
            val ax = (a.lng - p.lng) * kx
            val ay = (a.lat - p.lat) * ky
            val bx = (b.lng - p.lng) * kx
            val by = (b.lat - p.lat) * ky
            val dx = bx - ax
            val dy = by - ay
            val len2 = dx * dx + dy * dy
            val t = if (len2 == 0.0) 0.0 else (-(ax * dx + ay * dy) / len2).coerceIn(0.0, 1.0)
            val cx = ax + t * dx
            val cy = ay + t * dy
            val d = sqrt(cx * cx + cy * cy)
            if (best == null || d < best.distance) {
                best = Projection(
                    segment = i,
                    t = t,
                    point = LatLng(a.lat + (b.lat - a.lat) * t, a.lng + (b.lng - a.lng) * t),
                    distance = d,
                )
            }
        }
        return best
    }

    fun formatDistance(meters: Double): String = when {
        meters < 1000 -> "${(Math.round(meters / 10.0) * 10).coerceAtLeast(0)} m"
        meters < 10_000 -> String.format("%.1f km", meters / 1000).replace('.', ',')
        else -> "${Math.round(meters / 1000)} km"
    }
}
