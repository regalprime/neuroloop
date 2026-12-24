package com.neuroloop.neuroloop.navigation

import android.net.Uri

/**
 * Đọc nội dung mà Google Maps gửi qua nút "Chia sẻ".
 *
 * Ví dụ chia sẻ một địa điểm:
 * ```
 * Chợ Bến Thành
 * Lê Lợi, Phường Bến Thành, Quận 1, Hồ Chí Minh
 * https://maps.app.goo.gl/abc123
 * ```
 * Chia sẻ một lộ trình thường chỉ có link (có thể kèm "Chỉ đường đến …").
 * Với lộ trình, ta mở lại đúng link để giữ nguyên tuyến đường + điểm dừng của Maps.
 */
object MapsShareParser {

    const val FOLLOW_TITLE = "Đang dẫn đường trên Google Maps"

    private val tripProgressMarkers = listOf(
        "đang trên đường tới", "đang trên đường đến", "tiến độ đi đường", "tiến độ chuyến đi",
        "on my way", "trip progress", "follow my trip",
    )

    /** Lời chia sẻ "tiến độ chuyến đi" (Tôi đang trên đường tới… / I'm on my way…): không có điểm đến. */
    fun isTripProgress(text: String?): Boolean {
        val lower = text?.lowercase() ?: return false
        return tripProgressMarkers.any { lower.contains(it) }
    }

    private val urlRegex = Regex("""https?://\S+""")

    private val directionPrefixes = listOf(
        "chỉ đường đến", "chỉ đường tới", "đường đi đến", "đường đi tới",
        "directions to", "route to", "navigate to",
    )

    private val fromToRegex =
        Regex("""^(?:from|từ)\s+(.+?)\s+(?:to|đến|tới)\s+(.+)$""", RegexOption.IGNORE_CASE)

    fun parse(text: String?, subject: String?, now: Long = System.currentTimeMillis()): SharedRoute? {
        val raw = text?.trim().orEmpty()
        // Maps đang dẫn đường chỉ chia sẻ được "tiến độ chuyến đi": link không có điểm đến → đi theo chỉ dẫn của Maps
        if (isTripProgress(raw) || isTripProgress(subject)) {
            return SharedRoute(now, FOLLOW_TITLE, null, null, null, now, followMaps = true)
        }
        val url = urlRegex.find(raw)?.value?.trimEnd(')', '.', ',', '"', '\'')
        val lines = raw.replace(urlRegex, "")
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val subjectText = subject?.trim()?.takeIf { it.isNotEmpty() }
        val urlDestination = url?.let { destinationFromUrl(it) }

        // Lộ trình: "Chỉ đường đến X" hoặc "Từ A đến B"
        val firstLine = lines.firstOrNull() ?: subjectText
        val routeDestination = firstLine?.let { directionDestination(it) }
        val isRouteShare = routeDestination != null || url?.contains("/dir/") == true

        val title = routeDestination
            ?: urlDestination
            ?: firstLine
            ?: return url?.let {
                SharedRoute(now, "Lộ trình từ Google Maps", null, it, null, now)
            }

        val address = if (routeDestination == null) {
            lines.drop(1).joinToString(", ").takeIf { it.isNotBlank() }
        } else null

        val query = when {
            // Lộ trình có link → mở lại link để giữ nguyên tuyến của Maps
            isRouteShare && url != null -> null
            urlDestination != null -> urlDestination
            else -> listOfNotNull(title, address).joinToString(", ")
        }

        if (url == null && query.isNullOrBlank()) return null

        return SharedRoute(
            id = now,
            title = title,
            address = address,
            url = url,
            navigationQuery = query,
            sharedAt = now,
        )
    }

    private fun directionDestination(line: String): String? {
        val lower = line.lowercase()
        directionPrefixes.firstOrNull { lower.startsWith(it) }?.let { prefix ->
            return line.substring(prefix.length).trim(' ', ':', '-').takeIf { it.isNotEmpty() }
        }
        return fromToRegex.find(line)?.groupValues?.get(2)?.trim()?.takeIf { it.isNotEmpty() }
    }

    /** Lấy điểm đến từ link dài kiểu google.com/maps/dir/A/B hoặc ?daddr=… */
    private fun destinationFromUrl(url: String): String? = try {
        val uri = Uri.parse(url)
        uri.getQueryParameter("daddr")
            ?: uri.getQueryParameter("destination")
            ?: uri.pathSegments.let { segments ->
                val dirIndex = segments.indexOf("dir")
                if (dirIndex < 0) null
                else segments.drop(dirIndex + 1)
                    .filter { it.isNotBlank() && !it.startsWith("@") && !it.startsWith("data=") }
                    .lastOrNull()
                    ?.replace('+', ' ')
            }
            ?: uri.getQueryParameter("q")?.takeIf { !it.startsWith("http") }
    } catch (_: Exception) {
        null
    }
}
