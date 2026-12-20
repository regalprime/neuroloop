package com.neuroloop.neuroloop.navigation.map

import com.neuroloop.neuroloop.navigation.SharedRoute
import com.neuroloop.neuroloop.navigation.TravelMode
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Đọc lộ trình được chia sẻ từ Google Maps, hoàn toàn miễn phí:
 * 1. Mở link rút gọn (maps.app.goo.gl) bằng cách đọc redirect → link đầy đủ.
 * 2. Link lộ trình: lấy mọi điểm (xuất phát, điểm dừng, điểm kéo tuyến, điểm đến) + phương tiện.
 *    Link địa điểm: lấy toạ độ địa điểm.
 * 3. Không có toạ độ → tìm theo tên bằng Nominatim (OpenStreetMap).
 *
 * Google không cho lấy đường vẽ (polyline) của tuyến miễn phí, nên app tính lại tuyến bằng OSRM
 * đi qua ĐÚNG các điểm đó theo đúng thứ tự.
 */
object DestinationResolver {

    private val placeRegex = Regex("""!3d(-?\d+\.\d+)!4d(-?\d+\.\d+)""")
    private val dirRegex = Regex("""!1d(-?\d+\.\d+)!2d(-?\d+\.\d+)""")
    private val atRegex = Regex("""@(-?\d+\.\d+),(-?\d+\.\d+)""")
    private val latLngRegex = Regex("""^\s*(-?\d{1,2}\.\d+)\s*,\s*(-?\d{1,3}\.\d+)\s*$""")

    /**
     * Lộ trình lấy từ link Google Maps.
     * [waypoints]: các điểm theo đúng thứ tự trong link (điểm xuất phát nếu là địa điểm cố định,
     * các điểm dừng / điểm kéo tuyến, điểm đến cuối cùng). Luôn có ít nhất 1 điểm (điểm đến).
     */
    data class ResolvedRoute(
        val waypoints: List<LatLng>,
        /** Phương tiện chọn trong Google Maps (null = không rõ, dùng lựa chọn trong app). */
        val mode: TravelMode?,
        /** true nếu lấy được từ link lộ trình (/dir/) của Google Maps. */
        val fromGoogleRoute: Boolean,
    ) {
        val destination: LatLng get() = waypoints.last()
    }

    /** Gọi mạng — chạy trên luồng IO. */
    fun resolveRoute(route: SharedRoute): ResolvedRoute? {
        route.url?.let { url ->
            fromUrl(url)?.let { return it }
            followRedirects(url)?.let { finalUrl -> fromUrl(finalUrl)?.let { return it } }
        }
        return resolve(route)?.let { ResolvedRoute(listOf(it), null, false) }
    }

    private fun fromUrl(url: String): ResolvedRoute? {
        val waypoints = waypointsFromUrl(url)
        if (waypoints.isNotEmpty()) return ResolvedRoute(waypoints, modeFromUrl(url), true)
        return coordsFromUrl(url)?.let { ResolvedRoute(listOf(it), modeFromUrl(url), false) }
    }

    /** Chỉ điểm đến. Gọi mạng — chạy trên luồng IO. */
    fun resolve(route: SharedRoute): LatLng? {
        route.url?.let { url ->
            coordsFromUrl(url)?.let { return it }
            followRedirects(url)?.let { finalUrl ->
                coordsFromUrl(finalUrl)?.let { return it }
            }
        }
        val query = route.navigationQuery
            ?: listOfNotNull(route.title, route.address).joinToString(", ")
        parseLatLng(query)?.let { return it }
        return nominatim(query) ?: route.address?.let { nominatim(it) }
    }

    /**
     * Mọi điểm của link lộ trình Google Maps (`/maps/dir/…/data=…!1d<lng>!2d<lat>…`), theo thứ tự.
     * "Vị trí của bạn" không có toạ độ nên không xuất hiện — app dùng GPS cho điểm đó.
     */
    fun waypointsFromUrl(rawUrl: String): List<LatLng> {
        val url = decode(rawUrl)
        if (!url.contains("/dir/")) {
            Regex("""[?&]continue=([^&#]+)""").find(rawUrl)?.let { m ->
                return waypointsFromUrl(decode(m.groupValues[1]))
            }
            return emptyList()
        }
        val out = ArrayList<LatLng>()
        for (m in dirRegex.findAll(url)) {
            val p = LatLng(m.groupValues[2].toDouble(), m.groupValues[1].toDouble())
            if (out.isEmpty() || Geo.distance(out.last(), p) > 5) out += p
        }
        return out
    }

    /** `!3e0` ô tô · `!3e1` xe đạp · `!3e2` đi bộ (các mã khác giữ lựa chọn trong app). */
    fun modeFromUrl(rawUrl: String): TravelMode? =
        when (Regex("""!3e(\d)""").find(decode(rawUrl))?.groupValues?.get(1)) {
            "1" -> TravelMode.BICYCLING
            "2" -> TravelMode.WALKING
            else -> null
        }

    private fun decode(s: String): String = try {
        URLDecoder.decode(s, "UTF-8")
    } catch (_: Exception) {
        s
    }

    fun parseLatLng(text: String?): LatLng? {
        val m = latLngRegex.find(text ?: return null) ?: return null
        return LatLng(m.groupValues[1].toDouble(), m.groupValues[2].toDouble())
    }

    /** Thứ tự ưu tiên: điểm cuối của lộ trình → địa điểm → tham số q/daddr → tâm bản đồ (@lat,lng). */
    fun coordsFromUrl(rawUrl: String): LatLng? {
        val url = try {
            URLDecoder.decode(rawUrl, "UTF-8")
        } catch (_: Exception) {
            rawUrl
        }
        dirRegex.findAll(url).lastOrNull()?.let {
            return LatLng(it.groupValues[2].toDouble(), it.groupValues[1].toDouble())
        }
        placeRegex.findAll(url).lastOrNull()?.let {
            return LatLng(it.groupValues[1].toDouble(), it.groupValues[2].toDouble())
        }
        for (key in listOf("daddr", "destination", "q", "query", "ll")) {
            Regex("""[?&]$key=([^&#]+)""").find(url)?.let { m ->
                parseLatLng(m.groupValues[1].replace('+', ' '))?.let { return it }
            }
        }
        // Trang đồng ý cookie của Google: ?continue=<link gốc>
        Regex("""[?&]continue=([^&#]+)""").find(rawUrl)?.let { m ->
            coordsFromUrl(URLDecoder.decode(m.groupValues[1], "UTF-8"))?.let { return it }
        }
        atRegex.find(url)?.let {
            return LatLng(it.groupValues[1].toDouble(), it.groupValues[2].toDouble())
        }
        return null
    }

    private fun followRedirects(start: String): String? {
        var current = start
        repeat(6) {
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("User-Agent", OsrmClient.USER_AGENT)
            }
            try {
                val code = conn.responseCode
                val location = conn.getHeaderField("Location")
                if (code in 300..399 && location != null) {
                    current = URL(URL(current), location).toString()
                    if (coordsFromUrl(current) != null) return current
                } else {
                    return current
                }
            } catch (_: Exception) {
                return current
            } finally {
                conn.disconnect()
            }
        }
        return current
    }

    private fun nominatim(query: String): LatLng? {
        if (query.isBlank()) return null
        val url = URL(
            "https://nominatim.openstreetmap.org/search?format=jsonv2&limit=1&accept-language=vi&q=" +
                URLEncoder.encode(query, "UTF-8")
        )
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("User-Agent", OsrmClient.USER_AGENT)
        }
        return try {
            if (conn.responseCode !in 200..299) return null
            val arr = JSONArray(conn.inputStream.bufferedReader().use { it.readText() })
            if (arr.length() == 0) null
            else arr.getJSONObject(0).let { LatLng(it.getString("lat").toDouble(), it.getString("lon").toDouble()) }
        } catch (_: Exception) {
            null
        } finally {
            conn.disconnect()
        }
    }
}
