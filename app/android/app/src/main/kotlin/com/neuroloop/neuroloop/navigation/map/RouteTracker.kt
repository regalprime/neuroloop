package com.neuroloop.neuroloop.navigation.map

/**
 * Theo dõi vị trí trên tuyến: điểm đã đi tới, quãng còn lại, bước rẽ kế tiếp, lệch tuyến.
 * Thuần Kotlin — test được.
 */
class RouteTracker(val route: Route) {

    data class State(
        val segment: Int,
        val snapped: LatLng,
        val offRouteMeters: Double,
        val along: Double,
        val remaining: Double,
        val nextStep: RouteStep?,
        val distanceToNextStep: Double,
        /** Hướng của tuyến tại vị trí hiện tại (độ). */
        val routeBearing: Double,
    )

    private var segment = 0

    fun update(position: LatLng): State {
        val pts = route.points
        // Tìm gần vị trí cũ trước (nhanh, tránh nhảy sang đoạn tuyến song song); không thấy thì tìm cả tuyến.
        var proj = Geo.project(pts, position, segment - 3, segment + 80)
        if (proj == null || proj.distance > 60) {
            val global = Geo.project(pts, position)
            if (global != null && (proj == null || global.distance < proj.distance)) proj = global
        }
        val p = proj ?: Geo.Projection(0, 0.0, pts.first(), Geo.distance(pts.first(), position))
        segment = p.segment

        val segLen = route.cumulative[p.segment + 1] - route.cumulative[p.segment]
        val along = route.cumulative[p.segment] + segLen * p.t
        val next = route.steps.firstOrNull { route.cumulative[it.index] > along + 3 }
        val toNext = next?.let { route.cumulative[it.index] - along } ?: (route.length - along)

        return State(
            segment = p.segment,
            snapped = p.point,
            offRouteMeters = p.distance,
            along = along,
            remaining = (route.length - along).coerceAtLeast(0.0),
            nextStep = next,
            distanceToNextStep = toNext.coerceAtLeast(0.0),
            routeBearing = Geo.bearing(pts[p.segment], pts[p.segment + 1]),
        )
    }
}
