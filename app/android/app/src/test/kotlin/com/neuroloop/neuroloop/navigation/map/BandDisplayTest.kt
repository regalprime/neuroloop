package com.neuroloop.neuroloop.navigation.map

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BandDisplaySettingsTest {

    @Test
    fun roundTripsThroughJson() {
        val s = BandDisplaySettings(
            style = BandDisplayStyle.HUD,
            largeText = true,
            showClock = false,
            showEta = false,
            showSpeed = false,
            keepScreenOn = false,
            vibration = VibrationMode.NEAR_TURN,
        )
        assertEquals(s, BandDisplaySettings.fromJson(s.toJson()))
    }

    @Test
    fun badOrMissingJsonGivesDefaults() {
        assertEquals(BandDisplaySettings(), BandDisplaySettings.fromJson(null))
        assertEquals(BandDisplaySettings(), BandDisplaySettings.fromJson("not json"))
        val partial = BandDisplaySettings.fromJson("{\"style\":\"TEXT\",\"vibration\":\"WHAT\"}")
        assertEquals(BandDisplayStyle.TEXT, partial.style)
        assertEquals(VibrationMode.ALL, partial.vibration)
    }

    @Test
    fun defaultIsGoogleMapsStyle() {
        assertEquals(BandDisplayStyle.MAP, BandDisplaySettings().style)
        assertTrue(BandDisplaySettings().keepScreenOn)
    }

    @Test
    fun configMessageCarriesKeepScreen() {
        val o = JSONObject(BandProtocol.config(keepScreenOn = false))
        assertEquals("cfg", o.getString("t"))
        assertFalse(o.getBoolean("keep"))
    }

    @Test
    fun stylePalettesFitIn16Colors() {
        for (t in MapTheme.values()) {
            for (style in BandDisplayStyle.values()) {
                assertTrue(BandStylePalette.fixed(style, t).size <= 16)
            }
        }
    }
}

class TurnAlerterTest {

    private fun run(mode: VibrationMode, vararg steps: Pair<String, Int>): List<TurnAlerter.Buzz?> {
        val a = TurnAlerter()
        return steps.map { (key, m) -> a.update(key, m, mode) }
    }

    @Test
    fun allModeBuzzesAtEveryThreshold() {
        val r = run(VibrationMode.ALL, "a" to 800, "a" to 450, "a" to 190, "a" to 90, "a" to 40, "b" to 900)
        assertEquals(listOf(null, TurnAlerter.Buzz.SHORT, TurnAlerter.Buzz.SHORT, TurnAlerter.Buzz.SHORT, TurnAlerter.Buzz.LONG, TurnAlerter.Buzz.SHORT), r)
    }

    @Test
    fun nearTurnBuzzesOnlyAt200And50() {
        val r = run(VibrationMode.NEAR_TURN, "a" to 800, "a" to 450, "a" to 190, "a" to 90, "a" to 40, "b" to 900)
        assertEquals(listOf(null, null, TurnAlerter.Buzz.SHORT, null, TurnAlerter.Buzz.LONG, null), r)
    }

    @Test
    fun offNeverBuzzes() {
        val r = run(VibrationMode.OFF, "a" to 800, "a" to 40, "b" to 30)
        assertTrue(r.all { it == null })
    }

    @Test
    fun doesNotRepeatWithinSameBucket() {
        val r = run(VibrationMode.ALL, "a" to 180, "a" to 170, "a" to 160)
        assertEquals(TurnAlerter.Buzz.SHORT, r[0])
        assertNull(r[1])
        assertNull(r[2])
    }
}
