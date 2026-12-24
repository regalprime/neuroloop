package com.neuroloop.neuroloop.navigation.map

import com.neuroloop.neuroloop.navigation.Maneuver
import com.neuroloop.neuroloop.navigation.NavInstruction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Theo chỉ dẫn của Google Maps khi lời chia sẻ không có điểm đến ("tiến độ chuyến đi"). */
class FollowGuidanceTest {

    private fun g(m: Maneuver, eta: String? = "10:45") =
        NavInstruction(m, "Rẽ trái vào Lê Lợi", "200 m", 200, eta, updatedAt = 0L)

    @Test
    fun showsGoogleInstructionEvenWhenNotificationIsOld() {
        val v = FollowGuidance.view(g(Maneuver.LEFT))
        assertEquals(Maneuver.LEFT, v.maneuver)
        assertEquals("200 m", v.distanceText)
        assertEquals(200, v.distanceMeters)
        assertEquals("Rẽ trái vào Lê Lợi", v.instruction)
        assertEquals("10:45", v.durationText)
        assertFalse(v.arrived)
    }

    @Test
    fun waitsForGoogleWhenNoInstructionYet() {
        val v = FollowGuidance.view(null)
        assertEquals(FollowGuidance.WAITING, v.instruction)
        assertEquals(null, v.distanceMeters)
        assertFalse(v.arrived)
    }

    @Test
    fun arriveManeuverEndsTrip() {
        assertTrue(FollowGuidance.view(g(Maneuver.ARRIVE)).arrived)
    }

    @Test
    fun endsOnlyAfterGoogleStoppedForAWhile() {
        assertFalse("never had guidance", FollowGuidance.ended(lastSeenAt = 0L, now = 999_999L))
        assertFalse(FollowGuidance.ended(lastSeenAt = 100_000L, now = 100_000L + FollowGuidance.ENDED_AFTER_MS))
        assertTrue(FollowGuidance.ended(lastSeenAt = 100_000L, now = 100_001L + FollowGuidance.ENDED_AFTER_MS))
    }
}
