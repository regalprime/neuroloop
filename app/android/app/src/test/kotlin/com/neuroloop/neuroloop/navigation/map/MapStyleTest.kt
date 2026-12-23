package com.neuroloop.neuroloop.navigation.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteBuilderTest {

    private fun dist(a: Int, b: Int): Int {
        val dr = ((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)
        val dg = ((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)
        val db = (a and 0xFF) - (b and 0xFF)
        return dr * dr + dg * dg + db * db
    }

    @Test
    fun keepsFixedColorsFirstAndCoversMapColors() {
        val w = 20
        val h = 40
        val px = IntArray(w * h) { i ->
            val y = i / w
            when {
                y < 10 -> 0xFF137333.toInt() // header
                (i % w) < 10 -> 0xFFF1EFE8.toInt() // land
                else -> 0xFFAAD3F2.toInt() // water
            }
        }
        val fixed = intArrayOf(0x137333, 0xFFFFFF)
        val palette = PaletteBuilder.build(px, w, h, fixed, mapTop = 10, mapBottom = h)
        assertTrue(palette.size <= 16)
        assertEquals(0x137333, palette[0])
        assertEquals(0xFFFFFF, palette[1])
        assertTrue("land", palette.any { dist(it, 0xF1EFE8) < 200 })
        assertTrue("water", palette.any { dist(it, 0xAAD3F2) < 200 })
    }

    @Test
    fun neverExceeds16ColorsWithNoisyInput() {
        val w = 64
        val h = 64
        var seed = 12345
        val px = IntArray(w * h) {
            seed = seed * 1103515245 + 12345
            0xFF000000.toInt() or (seed ushr 8 and 0xFFFFFF)
        }
        val palette = PaletteBuilder.build(px, w, h, intArrayOf(0x4285F4, 0xFFFFFF, 0x202124), 0, h)
        assertTrue(palette.size in 4..16)
        assertEquals(palette.size, palette.toSet().size)
    }

    @Test
    fun uniformMapStillReturnsValidPalette() {
        val px = IntArray(100) { 0xFFEEEEEE.toInt() }
        val palette = PaletteBuilder.build(px, 10, 10, intArrayOf(0x000000), 0, 10)
        assertTrue(palette.size in 2..16)
        assertTrue(palette.any { dist(it, 0xEEEEEE) < 100 })
    }
}

class MapThemeTest {

    @Test
    fun autoFollowsTimeOfDay() {
        assertEquals(MapTheme.DAY, MapThemeMode.AUTO.resolve(hour = 9))
        assertEquals(MapTheme.DAY, MapThemeMode.AUTO.resolve(hour = 17))
        assertEquals(MapTheme.NIGHT, MapThemeMode.AUTO.resolve(hour = 18))
        assertEquals(MapTheme.NIGHT, MapThemeMode.AUTO.resolve(hour = 2))
        assertEquals(MapTheme.DAY, MapThemeMode.DAY.resolve(hour = 23))
        assertEquals(MapTheme.NIGHT, MapThemeMode.NIGHT.resolve(hour = 12))
    }

    @Test
    fun tileStylesUseLightAndDarkCarto() {
        assertTrue(MapTheme.DAY.tileStyle(labels = false).path.contains("voyager_nolabels"))
        assertTrue(MapTheme.DAY.tileStyle(labels = true).path.endsWith("voyager"))
        assertTrue(MapTheme.NIGHT.tileStyle(labels = false).path.contains("dark_nolabels"))
        assertTrue(MapTheme.NIGHT.tileStyle(labels = true).path.contains("dark_all"))
    }

    @Test
    fun fixedPaletteFitsIn4Bit() {
        for (t in MapTheme.values()) assertTrue(t.colors.fixedPalette().size <= 10)
    }
}

class NavTextTest {

    @Test
    fun formatsDuration() {
        assertEquals("1 phút", NavText.duration(20.0))
        assertEquals("12 phút", NavText.duration(12 * 60.0 + 10))
        assertEquals("1 giờ", NavText.duration(3600.0))
        assertEquals("1 giờ 5 phút", NavText.duration(3900.0))
    }
}

class BandAppPresenceTest {

    @Test
    fun launchesOnlyOnFirstReady() {
        val p = BandAppPresence()
        assertTrue(p.onLinkReady())
        assertFalse("reconnect must not reopen the band app", p.onLinkReady())
        assertFalse(p.onLinkReady())
    }

    @Test
    fun byeStopsFramesUntilHello() {
        val p = BandAppPresence()
        p.onLinkReady()
        assertTrue(p.shouldSendFrames)
        p.onBye()
        assertFalse(p.shouldSendFrames)
        assertFalse(p.isOpen == true)
        assertFalse(p.onLinkReady())
        p.onHello()
        assertTrue(p.shouldSendFrames)
        assertTrue(p.isOpen == true)
    }

    @Test
    fun manualLaunchReopens() {
        val p = BandAppPresence()
        p.onLinkReady()
        p.onBye()
        p.onManualLaunch()
        assertTrue(p.shouldSendFrames)
    }

    @Test
    fun idleReplyAnswersHelloWithGuidance() {
        val reply = BandProtocol.idleReply("{\"t\":\"hi\"}")
        assertTrue("band app must get an answer while no navigation runs", reply != null)
        val o = org.json.JSONObject(reply!!)
        assertEquals("msg", o.getString("t"))
        assertEquals(BandProtocol.IDLE_TEXT, o.getString("s"))
    }

    @Test
    fun idleReplyIgnoresOtherMessages() {
        assertEquals(null, BandProtocol.idleReply("{\"t\":\"bye\"}"))
        assertEquals(null, BandProtocol.idleReply("{\"t\":\"ack\",\"id\":1}"))
        assertEquals(null, BandProtocol.idleReply("not json"))
    }

    @Test
    fun protocolParsesBye() {
        assertEquals(BandProtocol.Incoming.Bye, BandProtocol.parse("{\"t\":\"bye\"}"))
        assertEquals(BandProtocol.Incoming.Stop, BandProtocol.parse("{\"t\":\"stop\"}"))
    }
}
