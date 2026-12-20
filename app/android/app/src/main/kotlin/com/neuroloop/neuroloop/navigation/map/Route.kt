package com.neuroloop.neuroloop.navigation.map

import com.neuroloop.neuroloop.navigation.Maneuver
import com.neuroloop.neuroloop.navigation.TravelMode
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class RouteStep(
    val maneuver: Maneuver,
    val instruction: String,
    val road: String,
    /** Chỉ số điểm trong [Route.points] nơi có thao tác rẽ. */
    val index: Int,
)

class Route(
    val points: List<LatLng>,
    val steps: List<RouteStep>,
    /** Tổng quãng đường (m) và thời gian (s) theo OSRM. */
    val distance: Double,
    val duration: Double,
) {
    /** cumulative[i] = quãng đường từ điểm đầu tới points[i]. */
    val cumulative: DoubleArray = DoubleArray(points.size).also { c ->
        for (i in 1 until points.size) c[i] = c[i - 1] + Geo.distance(points[i - 1], points[i])
    }
    val length: Double get() = cumulative.lastOrNull() ?: 0.0
}

/**
 * Tính tuyến bằng OSRM của FOSSGIS (routing.openstreetmap.de) — miễn phí, dùng hợp lý.
 * Xe máy dùng hồ sơ ô tô (OSRM không có hồ sơ xe máy).
 */
object OsrmClient {

    const val USER_AGENT = "NeuroLoop/1.0 (Android; personal navigation)"

    fun profileFor(mode: TravelMode): String = when (mode) {
        TravelMode.WALKING -> "routed-foot"
        TravelMode.BICYCLING -> "routed-bike"
        TravelMode.MOTORBIKE, TravelMode.DRIVING -> "routed-car"
    }

    /**
     * Tính tuyến đi qua [points] theo đúng thứ tự (vị trí hiện tại, các điểm dừng, điểm đến).
     * Gọi mạng — chạy trên luồng IO.
     */
    fun fetch(points: List<LatLng>, mode: TravelMode, heading: Double?): Route {
        require(points.size >= 2) { "cần ít nhất 2 điểm" }
        val coords = points.joinToString(";") { "${it.lng},${it.lat}" }
        // Hướng đi hiện tại chỉ áp cho điểm đầu; các điểm sau để trống
        val bearings = heading?.let { "&bearings=${Math.round(it) % 360},60" + ";".repeat(points.size - 1) } ?: ""
        val url = URL(
            "https://routing.openstreetmap.de/${profileFor(mode)}/route/v1/driving/$coords" +
                "?overview=false&steps=true&geometries=geojson$bearings"
        )
        val conn = url.openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 15_000
        conn.setRequestProperty("User-Agent", USER_AGENT)
        try {
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IllegalStateException("OSRM HTTP $code")
            return parse(body)
        } finally {
            conn.disconnect()
        }
    }

    fun parse(json: String): Route {
        val root = JSONObject(json)
        if (root.optString("code") != "Ok") {
            throw IllegalStateException("OSRM: ${root.optString("code")} ${root.optString("message")}")
        }
        val route = root.getJSONArray("routes").getJSONObject(0)
        val points = ArrayList<LatLng>()
        val steps = ArrayList<RouteStep>()

        val legs = route.getJSONArray("legs")
        for (l in 0 until legs.length()) {
            val legSteps = legs.getJSONObject(l).getJSONArray("steps")
            for (s in 0 until legSteps.length()) {
                val step = legSteps.getJSONObject(s)
                val coords = step.getJSONObject("geometry").getJSONArray("coordinates")
                val stepIndex = if (points.isEmpty()) 0 else points.size - 1
                for (c in 0 until coords.length()) {
                    val pair = coords.getJSONArray(c)
                    val p = LatLng(pair.getDouble(1), pair.getDouble(0))
                    if (points.isEmpty() || points.last() != p) points += p
                }
                val m = step.getJSONObject("maneuver")
                val type = m.optString("type")
                val lastLeg = l == legs.length() - 1
                // Chỉ chặng cuối mới "đến nơi"; "depart" của các chặng sau trùng điểm dừng → bỏ
                if (type == "depart" && l > 0) continue
                val stopover = type == "arrive" && !lastLeg
                val maneuver = if (stopover) Maneuver.STRAIGHT else maneuverOf(type, m.optString("modifier"))
                val road = step.optString("name").ifBlank { step.optString("ref") }
                steps += RouteStep(
                    maneuver = maneuver,
                    instruction = if (stopover) "Qua điểm dừng ${l + 1}"
                    else instructionOf(type, maneuver, road, m.optInt("exit", 0)),
                    road = road,
                    index = stepIndex.coerceAtMost((points.size - 1).coerceAtLeast(0)),
                )
            }
        }
        if (points.size < 2) throw IllegalStateException("OSRM: tuyến rỗng")
        return Route(points, steps, route.optDouble("distance"), route.optDouble("duration"))
    }

    fun maneuverOf(type: String, modifier: String): Maneuver = when (type) {
        "arrive" -> Maneuver.ARRIVE
        "roundabout", "rotary", "roundabout turn", "exit roundabout", "exit rotary" -> Maneuver.ROUNDABOUT
        else -> when (modifier) {
            "uturn" -> Maneuver.U_TURN
            "sharp right" -> Maneuver.SHARP_RIGHT
            "right" -> Maneuver.RIGHT
            "slight right" -> Maneuver.SLIGHT_RIGHT
            "sharp left" -> Maneuver.SHARP_LEFT
            "left" -> Maneuver.LEFT
            "slight left" -> Maneuver.SLIGHT_LEFT
            else -> Maneuver.STRAIGHT
        }
    }

    private fun instructionOf(type: String, maneuver: Maneuver, road: String, exit: Int): String {
        val onto = if (road.isNotBlank()) " vào $road" else ""
        return when {
            type == "depart" -> if (road.isNotBlank()) "Đi theo $road" else "Xuất phát"
            maneuver == Maneuver.ARRIVE -> "Đến nơi"
            maneuver == Maneuver.ROUNDABOUT ->
                if (exit > 0) "Vào vòng xuyến, ra lối thứ $exit$onto" else "Đi qua vòng xuyến$onto"
            maneuver == Maneuver.STRAIGHT -> if (road.isNotBlank()) "Đi thẳng theo $road" else "Đi thẳng"
            else -> maneuver.label + onto
        }
    }
}
