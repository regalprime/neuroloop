package com.neuroloop.neuroloop.navigation

import kotlin.math.roundToInt

/**
 * Tách thông báo dẫn đường của Google Maps thành [NavInstruction].
 *
 * Google Maps không có định dạng cố định: tuỳ phiên bản, khoảng cách có thể nằm ở
 * tiêu đề ("200 m") hoặc lẫn trong câu ("Rẽ phải sau 200 m"), còn tên đường /
 * hướng rẽ nằm ở nội dung. Vì vậy bộ phân tích tìm khoảng cách ở mọi trường,
 * và nhận diện hướng rẽ bằng từ khoá tiếng Việt + tiếng Anh.
 *
 * Thuần Kotlin (không dùng API Android) để test được bằng JUnit.
 */
object MapsNotificationParser {

    // "200 m", "1,2 km", "0.3 mi", "500 ft". Không khớp "15 min" nhờ lookahead.
    private val distanceRegex =
        Regex("""(\d+(?:[.,]\d+)?)\s?(km|m|mi|ft|yd)(?!\p{L})""", RegexOption.IGNORE_CASE)

    private val etaRegex =
        Regex("""\b\d{1,2}:\d{2}\b|\bETA\b|dự kiến|\bmin\b|phút|\bgiờ\b""", RegexOption.IGNORE_CASE)

    private val separators = charArrayOf(' ', '·', '-', '–', '—', ',', '|', ':')

    fun parse(
        title: String?,
        text: String?,
        subText: String?,
        bigText: String?,
        now: Long = System.currentTimeMillis(),
    ): NavInstruction? {
        val t = title?.trim().orEmpty()
        val body = (bigText?.takeIf { it.isNotBlank() } ?: text)?.trim().orEmpty()
        if (t.isEmpty() && body.isEmpty()) return null

        val distanceMatch = distanceRegex.find(t) ?: distanceRegex.find(body)
        val distanceText = distanceMatch?.value?.replace(Regex("""\s+"""), " ")
        val distanceMeters = distanceMatch?.let { toMeters(it.groupValues[1], it.groupValues[2]) }

        val titlePart = clean(t, distanceMatch?.value)
        val bodyIsEta = body.isNotEmpty() && etaRegex.containsMatchIn(body) &&
            detectManeuver(body) == Maneuver.UNKNOWN
        val bodyPart = if (bodyIsEta) "" else clean(body, distanceMatch?.value)

        val instruction = when {
            titlePart.isEmpty() -> bodyPart
            bodyPart.isEmpty() || bodyPart.equals(titlePart, ignoreCase = true) -> titlePart
            else -> "$titlePart – $bodyPart"
        }

        if (instruction.isEmpty() && distanceMeters == null) return null

        val eta = subText?.trim()?.takeIf { it.isNotEmpty() } ?: body.takeIf { bodyIsEta }

        return NavInstruction(
            maneuver = detectManeuver(instruction),
            instruction = instruction,
            distanceText = distanceText,
            distanceMeters = distanceMeters,
            eta = eta,
            updatedAt = now,
        )
    }

    fun detectManeuver(raw: String): Maneuver {
        val s = raw.lowercase()
        fun has(vararg keys: String) = keys.any { s.contains(it) }

        return when {
            has("arrive", "your destination", "đến nơi", "điểm đến", "đã đến", "nằm ở bên") ->
                Maneuver.ARRIVE
            has("u-turn", "u turn", "make a u", "quay đầu") -> Maneuver.U_TURN
            has("roundabout", "rotary", "traffic circle", "vòng xuyến", "bùng binh", "vòng xoay") ->
                Maneuver.ROUNDABOUT
            has("sharp left", "rẽ gắt sang trái", "rẽ gắt trái", "ngoặt trái", "ngoặt sang trái") ->
                Maneuver.SHARP_LEFT
            has("sharp right", "rẽ gắt sang phải", "rẽ gắt phải", "ngoặt phải", "ngoặt sang phải") ->
                Maneuver.SHARP_RIGHT
            has(
                "slight left", "keep left", "bear left", "chếch sang trái", "chếch trái",
                "chếch về bên trái", "giữ bên trái", "đi bên trái", "giữ làn trái",
            ) -> Maneuver.SLIGHT_LEFT
            has(
                "slight right", "keep right", "bear right", "chếch sang phải", "chếch phải",
                "chếch về bên phải", "giữ bên phải", "đi bên phải", "giữ làn phải",
            ) -> Maneuver.SLIGHT_RIGHT
            else -> {
                val left = firstIndexOf(s, "left", "trái")
                val right = firstIndexOf(s, "right", "phải")
                when {
                    left >= 0 && (right < 0 || left < right) -> Maneuver.LEFT
                    right >= 0 -> Maneuver.RIGHT
                    has("continue", "straight", "head ", "đi thẳng", "tiếp tục", "đi về hướng") ->
                        Maneuver.STRAIGHT
                    else -> Maneuver.UNKNOWN
                }
            }
        }
    }

    private fun firstIndexOf(s: String, vararg keys: String): Int =
        keys.map { s.indexOf(it) }.filter { it >= 0 }.minOrNull() ?: -1

    private fun clean(source: String, distance: String?): String {
        var out = source
        if (distance != null) {
            out = out.replace(distance, " ")
            // "Rẽ phải sau  vào Lê Lợi" / "In , turn right" → bỏ giới từ còn sót
            out = out.replace(Regex("""\b(sau|trong|in|after)\s*(?=[,·–-]|\s{2,}|$)""", RegexOption.IGNORE_CASE), " ")
        }
        return out.replace(Regex("""\s+"""), " ").trim(*separators)
    }

    private fun toMeters(value: String, unit: String): Int? {
        val v = value.replace(',', '.').toDoubleOrNull() ?: return null
        val meters = when (unit.lowercase()) {
            "km" -> v * 1000
            "m" -> v
            "mi" -> v * 1609.344
            "ft" -> v * 0.3048
            "yd" -> v * 0.9144
            else -> return null
        }
        return meters.roundToInt()
    }
}
