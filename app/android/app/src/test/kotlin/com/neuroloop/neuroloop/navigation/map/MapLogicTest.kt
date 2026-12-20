package com.neuroloop.neuroloop.navigation.map

import com.neuroloop.neuroloop.navigation.Maneuver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.nio.ByteBuffer
import java.util.zip.CRC32
import java.util.zip.Inflater
import kotlin.math.abs

class MapLogicTest {

    // Tuyến giả: đi thẳng lên Bắc ~222 m rồi rẽ phải sang Đông ~218 m (gần chợ Bến Thành)
    private val osrmJson = """
        {"code":"Ok","routes":[{"distance":440.0,"duration":60.0,"legs":[{"steps":[
          {"name":"Lê Lợi","geometry":{"coordinates":[[106.6980,10.7700],[106.6980,10.7710],[106.6980,10.7720]]},
           "maneuver":{"type":"depart","modifier":"","location":[106.6980,10.7700]}},
          {"name":"Pasteur","geometry":{"coordinates":[[106.6980,10.7720],[106.6990,10.7720],[106.7000,10.7720]]},
           "maneuver":{"type":"turn","modifier":"right","location":[106.6980,10.7720]}},
          {"name":"","geometry":{"coordinates":[[106.7000,10.7720],[106.7000,10.7720]]},
           "maneuver":{"type":"arrive","modifier":"","location":[106.7000,10.7720]}}
        ]}]}]}
    """.trimIndent()

    @Test
    fun osrmParse_buildsPointsAndSteps() {
        val r = OsrmClient.parse(osrmJson)
        assertEquals(5, r.points.size)
        assertEquals(3, r.steps.size)
        assertEquals(Maneuver.RIGHT, r.steps[1].maneuver)
        assertEquals("Rẽ phải vào Pasteur", r.steps[1].instruction)
        assertEquals(2, r.steps[1].index)
        assertEquals(Maneuver.ARRIVE, r.steps[2].maneuver)
        assertTrue(abs(r.length - 440) < 10)
    }

    @Test
    fun tracker_findsNextTurnAndDistance() {
        val r = OsrmClient.parse(osrmJson)
        val tracker = RouteTracker(r)
        // Đứng giữa đoạn đầu, lệch đông 5 m
        val st = tracker.update(LatLng(10.7710, 106.69805))
        assertEquals(Maneuver.RIGHT, st.nextStep?.maneuver)
        assertTrue("dist ${st.distanceToNextStep}", abs(st.distanceToNextStep - 111) < 5)
        assertTrue("off ${st.offRouteMeters}", st.offRouteMeters in 3.0..8.0)
        assertTrue("bearing ${st.routeBearing}", st.routeBearing < 1 || st.routeBearing > 359)

        // Qua chỗ rẽ → bước kế tiếp là đến nơi
        val st2 = tracker.update(LatLng(10.7720, 106.6990))
        assertEquals(Maneuver.ARRIVE, st2.nextStep?.maneuver)
        assertTrue(abs(st2.remaining - 109) < 6)
    }

    @Test
    fun tracker_detectsOffRoute() {
        val tracker = RouteTracker(OsrmClient.parse(osrmJson))
        val st = tracker.update(LatLng(10.7710, 106.6990)) // cách tuyến ~109 m
        assertTrue(st.offRouteMeters > 90)
    }

    @Test
    fun coordsFromGoogleUrls() {
        val place = "https://www.google.com/maps/place/Ch%E1%BB%A3+B%E1%BA%BFn+Th%C3%A0nh/" +
            "@10.7721,106.6960,17z/data=!3m1!4b1!4m6!3m5!1s0x0:0x0!8m2!3d10.772512!4d106.698027"
        assertEquals(LatLng(10.772512, 106.698027), DestinationResolver.coordsFromUrl(place))

        val dir = "https://www.google.com/maps/dir/A/B/@10.77,106.69,14z/data=!4m8!4m7" +
            "!1m2!1d106.6601!2d10.7626!1m2!1d106.7009!2d10.7769"
        assertEquals(LatLng(10.7769, 106.7009), DestinationResolver.coordsFromUrl(dir))

        assertEquals(
            LatLng(21.0285, 105.8542),
            DestinationResolver.coordsFromUrl("https://maps.google.com/?q=21.0285,105.8542"),
        )
        assertNull(DestinationResolver.coordsFromUrl("https://maps.app.goo.gl/AbCdEf"))
        assertNotNull(DestinationResolver.parseLatLng(" 10.5, 106.7 "))
    }

    @Test
    fun indexedPng_isValidAndSmall() {
        val w = 192
        val h = 490
        val px = IntArray(w * h) { i ->
            val x = i % w
            val y = i / w
            when {
                abs(x - y / 3) < 4 -> 0xFF00E5FF.toInt() // "tuyến"
                y < 146 -> 0xFF000000.toInt()
                else -> 0xFF262626.toInt()
            }
        }
        val png = IndexedPng.encode(px, w, h)
        assertTrue("size ${png.size}", png.size < 4_000)

        // Tự giải mã: chữ ký, IHDR, PLTE, IDAT → kiểm tra màu từng điểm
        val data = DataInputStream(ByteArrayInputStream(png))
        val sig = ByteArray(8).also { data.readFully(it) }
        assertEquals(0x89.toByte(), sig[0])
        assertEquals("PNG", String(sig, 1, 3, Charsets.US_ASCII))
        var palette = IntArray(0)
        val idat = java.io.ByteArrayOutputStream()
        while (true) {
            val len = data.readInt()
            val type = ByteArray(4).also { data.readFully(it) }.toString(Charsets.US_ASCII)
            val body = ByteArray(len).also { data.readFully(it) }
            val crc = data.readInt()
            val c = CRC32().apply { update(type.toByteArray(Charsets.US_ASCII)); update(body) }
            assertEquals("crc $type", c.value.toInt(), crc)
            when (type) {
                "IHDR" -> {
                    val b = ByteBuffer.wrap(body)
                    assertEquals(w, b.int)
                    assertEquals(h, b.int)
                    assertEquals(4, b.get().toInt())
                    assertEquals(3, b.get().toInt())
                }
                "PLTE" -> palette = IntArray(len / 3) { i ->
                    (body[i * 3].toInt() and 0xFF shl 16) or (body[i * 3 + 1].toInt() and 0xFF shl 8) or
                        (body[i * 3 + 2].toInt() and 0xFF)
                }
                "IDAT" -> idat.write(body)
                "IEND" -> break
            }
        }
        val inflater = Inflater().apply { setInput(idat.toByteArray()) }
        val raw = ByteArray((w / 2 + 1) * h)
        assertEquals(raw.size, inflater.inflate(raw))
        fun color(x: Int, y: Int): Int {
            val b = raw[y * (w / 2 + 1) + 1 + x / 2].toInt() and 0xFF
            return palette[if (x % 2 == 0) b shr 4 else b and 0xF]
        }
        assertEquals(0x00E5FF, color(10, 30))
        assertEquals(0x262626, color(150, 300))
        assertEquals(0x000000, color(150, 20))
    }

    @Test
    fun googleRouteWaypoints_inOrder_withMode() {
        // Lộ trình chia sẻ: A → điểm kéo tuyến → B, đi bộ (!3e2)
        val url = "https://www.google.com/maps/dir/A/B/@10.77,106.69,15z/data=!4m14!4m13" +
            "!1m5!1m1!1s0x1:0x2!2m2!1d106.6601!2d10.7626" +
            "!1m3!2m2!1d106.6800!2d10.7700" +
            "!1m5!1m1!1s0x3:0x4!2m2!1d106.7009!2d10.7769!3e2"
        assertEquals(
            listOf(LatLng(10.7626, 106.6601), LatLng(10.7700, 106.6800), LatLng(10.7769, 106.7009)),
            DestinationResolver.waypointsFromUrl(url),
        )
        assertEquals(com.neuroloop.neuroloop.navigation.TravelMode.WALKING, DestinationResolver.modeFromUrl(url))

        // Link địa điểm thì không phải lộ trình
        assertTrue(
            DestinationResolver.waypointsFromUrl("https://www.google.com/maps/place/X/@1.0,2.0,15z").isEmpty()
        )
    }

    @Test
    fun osrmMultiLeg_stopoverIsNotArrival() {
        val json = """
            {"code":"Ok","routes":[{"distance":440.0,"duration":60.0,"legs":[
              {"steps":[
                {"name":"Lê Lợi","geometry":{"coordinates":[[106.6980,10.7700],[106.6980,10.7720]]},
                 "maneuver":{"type":"depart","modifier":""}},
                {"name":"","geometry":{"coordinates":[[106.6980,10.7720],[106.6980,10.7720]]},
                 "maneuver":{"type":"arrive","modifier":""}}]},
              {"steps":[
                {"name":"Pasteur","geometry":{"coordinates":[[106.6980,10.7720],[106.7000,10.7720]]},
                 "maneuver":{"type":"depart","modifier":"right"}},
                {"name":"","geometry":{"coordinates":[[106.7000,10.7720],[106.7000,10.7720]]},
                 "maneuver":{"type":"arrive","modifier":""}}]}
            ]}]}
        """.trimIndent()
        val r = OsrmClient.parse(json)
        assertEquals(3, r.points.size)
        assertEquals(listOf("Đi theo Lê Lợi", "Qua điểm dừng 1", "Đến nơi"), r.steps.map { it.instruction })
        assertEquals(Maneuver.ARRIVE, r.steps.last().maneuver)
    }

    @Test
    fun formatDistance() {
        assertEquals("150 m", Geo.formatDistance(147.0))
        assertEquals("1,2 km", Geo.formatDistance(1234.0))
        assertEquals("15 km", Geo.formatDistance(15_400.0))
    }
}
