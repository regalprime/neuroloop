package com.neuroloop.neuroloop.navigation.direct

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.zip.CRC32

fun hex(s: String): ByteArray = s.replace(" ", "").chunked(2).map { it.toInt(16).toByte() }.toByteArray()
fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

class ProtoTest {

    @Test
    fun varintEncoding() {
        assertEquals("08ac02", ProtoWriter().uint(1, 300L).toByteArray().toHex())
    }

    @Test
    fun roundTripAllTypes() {
        val inner = ProtoWriter().string(1, "a.b").bytes(2, byteArrayOf(1, 2, 3))
        val bytes = ProtoWriter()
            .uint(1, 20)
            .uint(2, 0xFFFFFFFFL)
            .bool(3, true)
            .float(4, 34.0f)
            .message(22, inner)
            .message(22, ProtoWriter().string(1, "c.d"))
            .toByteArray()
        val m = Proto.parse(bytes)
        assertEquals(20L, m.uint(1))
        assertEquals(0xFFFFFFFFL, m.uint(2))
        assertEquals(1L, m.uint(3))
        assertEquals(34.0f, m.float(4)!!, 0f)
        assertEquals(2, m.messages(22).size)
        assertEquals("c.d", m.message(22)!!.string(1)) // giá trị cuối thắng
        assertEquals("a.b", m.messages(22)[0].string(1))
        assertArrayEquals(byteArrayOf(1, 2, 3), m.messages(22)[0].bytes(2))
        assertTrue(m.has(4))
        assertNull(m.uint(99))
    }

    @Test(expected = ProtoException::class)
    fun truncatedInputThrows() {
        Proto.parse(hex("1205 6162"))
    }
}

class WearCryptoTest {

    @Test
    fun ccmMatchesNistExample1() {
        val key = hex("404142434445464748494a4b4c4d4e4f")
        val nonce = hex("10111213141516")
        val aad = hex("0001020304050607")
        val c = WearCrypto.ccmEncrypt(key, nonce, hex("20212223"), aad, tagLen = 4)
        assertEquals("7162015b4dac255d", c.toHex())
        assertArrayEquals(hex("20212223"), WearCrypto.ccmDecrypt(key, nonce, c, aad, tagLen = 4))
        c[0] = (c[0].toInt() xor 1).toByte()
        assertNull(WearCrypto.ccmDecrypt(key, nonce, c, aad, tagLen = 4))
    }

    @Test
    fun ccmLongPlaintextRoundTrip() {
        val key = ByteArray(16) { it.toByte() }
        val nonce = ByteArray(12) { (it * 3).toByte() }
        val p = ByteArray(100) { (it * 7).toByte() }
        val c = WearCrypto.ccmEncrypt(key, nonce, p)
        assertEquals(104, c.size)
        assertArrayEquals(p, WearCrypto.ccmDecrypt(key, nonce, c))
    }

    @Test
    fun ctrIsSymmetricAndKeystreamRestartsEachCall() {
        val key = ByteArray(16) { (it + 1).toByte() }
        val data = "xin chào vòng tay".toByteArray()
        val enc = WearCrypto.ctr(key, data)
        assertArrayEquals(enc, WearCrypto.ctr(key, data))
        assertArrayEquals(data, WearCrypto.ctr(key, enc))
    }

    @Test
    fun deriveKeysSplitsAndSignsConsistently() {
        val auth = ByteArray(16) { 0x11 }
        val phone = ByteArray(16) { 0x22 }
        val device = ByteArray(16) { 0x33 }
        val k = WearCrypto.deriveKeys(auth, phone, device)
        assertEquals(16, k.dec.size)
        assertEquals(16, k.enc.size)
        assertEquals(4, k.decNonce.size)
        assertEquals(4, k.encNonce.size)
        // T1 = HMAC(HMAC(phone‖device, auth), "miwear-auth"‖01) → dec ‖ enc
        val prk = WearCrypto.hmacSha256(phone + device, auth)
        val t1 = WearCrypto.hmacSha256(prk, "miwear-auth".toByteArray() + byteArrayOf(1))
        assertArrayEquals(t1.copyOfRange(0, 16), k.dec)
        assertArrayEquals(t1.copyOfRange(16, 32), k.enc)
        assertArrayEquals(WearCrypto.hmacSha256(k.dec, device + phone), WearCrypto.deviceSign(k, phone, device))
        assertArrayEquals(WearCrypto.hmacSha256(k.enc, phone + device), WearCrypto.appSign(k, phone, device))
        assertEquals(12, WearCrypto.authNonce(k.encNonce).size)
    }

    @Test
    fun parseAuthKey() {
        val h = "0123456789abcdef0123456789ABCDEF"
        assertEquals(h.lowercase(), WearCrypto.parseAuthKey(h)!!.toHex())
        assertEquals(h.lowercase(), WearCrypto.parseAuthKey("0x$h")!!.toHex())
        assertEquals(h.lowercase(), WearCrypto.parseAuthKey("  $h \n")!!.toHex())
        assertNull(WearCrypto.parseAuthKey(h.drop(1)))
        assertNull(WearCrypto.parseAuthKey("zz" + h.drop(2)))
    }
}

class WearFramingTest {

    @Test
    fun crc16ArcCheckValue() {
        assertEquals(0xBB3D, WearFraming.crc16Arc("123456789".toByteArray()))
        assertEquals(0, WearFraming.crc16Arc(ByteArray(0)))
    }

    @Test
    fun sppProbeAndSessionConfigBytes() {
        assertEquals("badcfe00c00300000000ef", WearFraming.SPP_VERSION_PROBE.toHex())
        assertEquals(11, WearFraming.SPP_VERSION_PROBE.size)
        assertEquals(
            "01" + "010300010000" + "020200" + "00fc" + "030200" + "2000" + "040200" + "1027",
            WearFraming.sessionConfigPayload().toHex(),
        )
        assertEquals(22, WearFraming.sessionConfigPayload().size)
    }

    @Test
    fun frameLayout() {
        val payload = byteArrayOf(1, 2, 3)
        val f = WearFraming.frame(WearFraming.TYPE_DATA, 7, payload)
        val crc = WearFraming.crc16Arc(payload)
        assertEquals(
            "a5a5" + "03" + "07" + "0300" + "%02x%02x".format(crc and 0xFF, crc shr 8) + "010203",
            f.toHex(),
        )
        assertEquals("a5a5010900000000", WearFraming.frame(WearFraming.TYPE_ACK, 9, ByteArray(0)).toHex())
        assertEquals("0102aabb", WearFraming.l2(1, 2, hex("aabb")).toHex())
    }

    @Test
    fun parserHandlesSplitsGarbageV1AndBadCrc() {
        val a = WearFraming.frame(WearFraming.TYPE_DATA, 1, byteArrayOf(10, 20, 30, 40))
        val b = WearFraming.frame(WearFraming.TYPE_ACK, 2, ByteArray(0))
        val bad = WearFraming.frame(WearFraming.TYPE_DATA, 3, byteArrayOf(5, 6)).also { it[it.size - 1] = 9 }
        val v1Reply = hex("badcfe 00 80 0400 00 00 00 02 ef")
        val stream = hex("0001ff") + v1Reply + a + bad + b
        val p = FrameParser()
        val out = mutableListOf<WearFraming.Frame>()
        stream.toList().chunked(5).forEach { out += p.feed(it.toByteArray()) }
        assertEquals(2, out.size)
        assertEquals(WearFraming.TYPE_DATA, out[0].type)
        assertEquals(1, out[0].seq)
        assertArrayEquals(byteArrayOf(10, 20, 30, 40), out[0].payload)
        assertEquals(WearFraming.TYPE_ACK, out[1].type)
        assertEquals(2, out[1].seq)
    }
}

class WearPacketsTest {

    private val info = BasicInfo("com.neuroloop.neuroloop.dev", ByteArray(20) { it.toByte() })

    @Test
    fun authPackets() {
        val nonce = ByteArray(16) { 7 }
        val p = WearPacket.parse(WearPackets.authVerify(nonce))
        assertEquals(1, p.type)
        assertEquals(26, p.id)
        assertArrayEquals(nonce, p.body.message(3)!!.message(30)!!.bytes(1))

        val c = WearPacket.parse(WearPackets.authConfirm(ByteArray(32) { 1 }, byteArrayOf(9, 9)))
        assertEquals(27, c.id)
        val confirm = c.body.message(3)!!.message(32)!!
        assertEquals(32, confirm.bytes(1)!!.size)
        assertArrayEquals(byteArrayOf(9, 9), confirm.bytes(2))

        val dev = Proto.parse(WearPackets.companionDevice(34f, "Pixel", "VN"))
        assertEquals(0L, dev.uint(1))
        assertEquals(34f, dev.float(2)!!, 0f)
        assertEquals("Pixel", dev.string(3))
        assertEquals(224L, dev.uint(4))
        assertEquals("VN", dev.string(5))
    }

    @Test
    fun readersForBandReplies() {
        val verify = ProtoWriter().uint(1, 1).uint(2, 26).message(
            3, ProtoWriter().message(31, ProtoWriter().bytes(1, ByteArray(16) { 4 }).bytes(2, ByteArray(32) { 5 })),
        ).toByteArray()
        val (rnd, sign) = WearPackets.deviceVerify(WearPacket.parse(verify))!!
        assertEquals(16, rnd.size)
        assertEquals(32, sign.size)

        val confirm = ProtoWriter().uint(1, 1).uint(2, 27)
            .message(3, ProtoWriter().message(33, ProtoWriter().bool(1, true))).toByteArray()
        assertEquals(true, WearPackets.deviceConfirm(WearPacket.parse(confirm)))

        val list = ProtoWriter().uint(1, 20).uint(2, 0).message(
            22, ProtoWriter().message(
                1, ProtoWriter()
                    .message(1, ProtoWriter().string(1, "a.b").bytes(2, byteArrayOf(1)).uint(3, 3))
                    .message(1, ProtoWriter().string(1, info.packageName).bytes(2, info.fingerprint).uint(3, 1)),
            ),
        ).toByteArray()
        val items = WearPackets.appItems(WearPacket.parse(list))
        assertEquals(listOf("a.b", info.packageName), items.map { it.packageName })
        assertArrayEquals(info.fingerprint, items[1].fingerprint)
        assertEquals(1L, items[1].versionCode)

        val resp = ProtoWriter().uint(1, 20).uint(2, 1)
            .message(22, ProtoWriter().message(3, ProtoWriter().uint(1, 0).uint(2, 4096))).toByteArray()
        assertEquals(0 to 4096, WearPackets.installResponse(WearPacket.parse(resp)))

        val result = ProtoWriter().uint(1, 20).uint(2, 2)
            .message(22, ProtoWriter().message(4, ProtoWriter().uint(1, 0).string(2, "a.b"))).toByteArray()
        assertEquals(0, WearPackets.installResult(WearPacket.parse(result)))

        val mass = ProtoWriter().uint(1, 22).uint(2, 0).message(
            24, ProtoWriter().message(2, ProtoWriter().bytes(1, ByteArray(16)).uint(2, 0).uint(4, 100).uint(5, 2048)),
        ).toByteArray()
        assertEquals(MassPrepare(0, 100, 2048), WearPackets.massPrepareResponse(WearPacket.parse(mass)))
    }

    @Test
    fun appPacketsCarryBasicInfo() {
        val launch = WearPacket.parse(WearPackets.launch(info, "pages/index"))
        assertEquals(20, launch.type)
        assertEquals(4, launch.id)
        val li = launch.body.message(22)!!.message(6)!!
        assertEquals(info.packageName, li.message(1)!!.string(1))
        assertEquals("pages/index", li.string(2))

        val status = WearPacket.parse(WearPackets.appStatus(info, WearPackets.STATUS_CONNECTED))
        assertEquals(7, status.id)
        assertEquals(1L, status.body.message(22)!!.message(8)!!.uint(2))

        val msg = WearPacket.parse(WearPackets.message(info, "{\"t\":\"end\"}".toByteArray()))
        assertEquals(8, msg.id)
        val (bi, content) = WearPackets.messageContent(msg)!!
        assertEquals(info, bi)
        assertEquals("{\"t\":\"end\"}", String(content))

        val req = ProtoWriter().uint(1, 20).uint(2, 6).message(
            22, ProtoWriter().message(5, ProtoWriter().string(1, info.packageName).bytes(2, info.fingerprint)),
        ).toByteArray()
        assertEquals(info, WearPackets.basicInfo(WearPacket.parse(req)))

        val prep = WearPacket.parse(WearPackets.prepareInstall("a.b", 3, 11428))
        val r = prep.body.message(22)!!.message(2)!!
        assertEquals("a.b", r.string(1))
        assertEquals(3L, r.uint(2))
        assertEquals(11428L, r.uint(3))

        val mp = WearPacket.parse(WearPackets.massPrepare(ByteArray(16) { 1 }, 11428))
        assertEquals(22, mp.type)
        assertEquals(0, mp.id)
        val m = mp.body.message(24)!!.message(1)!!
        assertEquals(64L, m.uint(1))
        assertEquals(11428L, m.uint(3))
    }

    @Test
    fun massContainerAndSlices() {
        val file = ByteArray(10_000) { (it % 251).toByte() }
        val c = Mass.container(file)
        assertEquals(file.size + 26, c.size)
        assertEquals(0, c[0].toInt())
        assertEquals(64, c[1].toInt())
        assertArrayEquals(MessageDigest.getInstance("MD5").digest(file), c.copyOfRange(2, 18))
        val bb = ByteBuffer.wrap(c).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(file.size, bb.getInt(18))
        val crc = CRC32().apply { update(c, 0, c.size - 4) }.value
        assertEquals(crc, bb.getInt(c.size - 4).toLong() and 0xFFFFFFFFL)

        val slices = Mass.slices(c, 4096)
        val per = 4096 - 6
        assertEquals((c.size + per - 1) / per, slices.size)
        slices.forEachIndexed { i, s ->
            assertTrue(s.size <= 4096 - 2)
            val h = ByteBuffer.wrap(s).order(ByteOrder.LITTLE_ENDIAN)
            assertEquals(slices.size, h.getShort(0).toInt())
            assertEquals(i + 1, h.getShort(2).toInt())
        }
        val joined = slices.fold(ByteArray(0)) { acc, s -> acc + s.copyOfRange(4, s.size) }
        assertArrayEquals(c, joined)
        assertNotNull(Mass.slices(c, 64).firstOrNull())
    }
}
