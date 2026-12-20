package com.neuroloop.neuroloop.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MapsNotificationParserTest {

    private fun parse(title: String?, text: String?, sub: String? = null) =
        MapsNotificationParser.parse(title, text, sub, null, now = 0L)

    @Test
    fun distanceInTitle_instructionInText_vi() {
        val r = parse("200 m", "Rẽ phải vào Lê Lợi", "12 phút · 3,4 km · 10:35")!!
        assertEquals(Maneuver.RIGHT, r.maneuver)
        assertEquals("Rẽ phải vào Lê Lợi", r.instruction)
        assertEquals("200 m", r.distanceText)
        assertEquals(200, r.distanceMeters)
        assertEquals("12 phút · 3,4 km · 10:35", r.eta)
    }

    @Test
    fun distanceInsideSentence_en() {
        val r = parse("Turn left onto Main St", "In 1.2 km")!!
        assertEquals(Maneuver.LEFT, r.maneuver)
        assertEquals("Turn left onto Main St", r.instruction)
        assertEquals(1200, r.distanceMeters)
    }

    @Test
    fun prepositionRemovedAroundDistance() {
        val r = parse("Rẽ trái sau 150 m vào Hai Bà Trưng", null)!!
        assertEquals(Maneuver.LEFT, r.maneuver)
        assertEquals("Rẽ trái vào Hai Bà Trưng", r.instruction)
        assertEquals(150, r.distanceMeters)
    }

    @Test
    fun minutesAreNotMeters() {
        val r = parse("Đi thẳng", "15 min")!!
        assertNull(r.distanceMeters)
        assertEquals(Maneuver.STRAIGHT, r.maneuver)
        assertEquals("15 min", r.eta)
    }

    @Test
    fun maneuvers() {
        val d = MapsNotificationParser::detectManeuver
        assertEquals(Maneuver.SLIGHT_RIGHT, d("Keep right at the fork"))
        assertEquals(Maneuver.SLIGHT_LEFT, d("Chếch sang trái vào Nguyễn Huệ"))
        assertEquals(Maneuver.U_TURN, d("Quay đầu tại Võ Văn Kiệt"))
        assertEquals(Maneuver.ROUNDABOUT, d("Tại vòng xuyến, đi theo lối ra thứ 2"))
        assertEquals(Maneuver.SHARP_RIGHT, d("Make a sharp right"))
        assertEquals(Maneuver.ARRIVE, d("Điểm đến nằm ở bên phải"))
        assertEquals(Maneuver.UNKNOWN, d("Lê Lợi"))
    }

    @Test
    fun emptyNotificationIgnored() {
        assertNull(parse(null, "  "))
    }
}
