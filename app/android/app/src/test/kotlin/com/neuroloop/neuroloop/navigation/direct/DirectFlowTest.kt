package com.neuroloop.neuroloop.navigation.direct

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private const val PKG = "com.neuroloop.neuroloop.dev"

fun fakeRpk(pkg: String = PKG, version: Int = 1, padding: Int = 9_000): ByteArray {
    val bos = ByteArrayOutputStream()
    ZipOutputStream(bos).use { z ->
        z.putNextEntry(ZipEntry("manifest.json"))
        z.write("""{"package":"$pkg","name":"NeuroLoop Map","versionName":"1.0.0","versionCode":$version}""".toByteArray())
        z.closeEntry()
        z.putNextEntry(ZipEntry("pages/index/index.js"))
        z.write(ByteArray(padding) { (it * 31 % 256).toByte() })
        z.closeEntry()
    }
    return bos.toByteArray()
}

/**
 * Vòng tay giả lập: làm phía "thiết bị" của cấu hình phiên, xác thực, cài app, quick app interconnect.
 * Dùng cùng thông số khung/mã hoá như vòng tay thật (theo tài liệu cộng đồng).
 */
class FakeBand(
    private val bandKey: ByteArray,
    var prepareStatus: Int = 0,
    val installed: MutableList<AppItem> = mutableListOf(),
) : WearTransport {
    override val kind = "fake"
    override val needsVersionProbe = true

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val outbox = Channel<ByteArray>(Channel.UNLIMITED)
    private val parser = FrameParser()
    private var onBytes: ((ByteArray) -> Unit)? = null
    private var seq = 0
    private var lastRx = -1
    private var keys: WearCrypto.SessionKeys? = null
    private var encrypt = false
    private var phoneNonce = ByteArray(0)
    private var deviceNonce = ByteArray(0)
    private val upload = ByteArrayOutputStream()
    private var pendingInstall: String? = null

    val companionDevices = mutableListOf<ProtoMessage>()
    val launches = mutableListOf<String>()
    val statuses = mutableListOf<Long>()
    val messages = mutableListOf<String>()
    var configSeen = false

    override suspend fun open(onBytes: (ByteArray) -> Unit, onClosed: (Throwable?) -> Unit) {
        this.onBytes = onBytes
        scope.launch { for (b in outbox) this@FakeBand.onBytes?.invoke(b) }
    }

    override fun close() {
        scope.cancel()
    }

    override suspend fun write(bytes: ByteArray) {
        if (bytes.size >= 3 && bytes[0] == 0xBA.toByte() && bytes[1] == 0xDC.toByte()) {
            outbox.send(hex("badcfe 00 80 0400 00 00 00 02 ef"))
            return
        }
        for (f in parser.feed(bytes)) when (f.type) {
            WearFraming.TYPE_CONFIG -> {
                configSeen = true
                outbox.send(WearFraming.frame(WearFraming.TYPE_CONFIG, 0, byteArrayOf(2) + WearFraming.sessionConfigPayload().copyOfRange(1, 22)))
            }
            WearFraming.TYPE_DATA -> {
                outbox.send(WearFraming.frame(WearFraming.TYPE_ACK, f.seq, ByteArray(0)))
                if (f.seq == lastRx) continue
                lastRx = f.seq
                val ch = f.payload[0].toInt()
                val op = f.payload[1].toInt()
                var body = f.payload.copyOfRange(2, f.payload.size)
                if (op == WearFraming.OP_ENC) body = WearCrypto.ctr(keys!!.enc, body)
                if (ch == WearFraming.CH_PB) onPacket(WearPacket.parse(body)) else onMass(body)
            }
        }
    }

    /** Vòng tay gửi tin tới điện thoại; [duplicate] = gửi lặp cùng seq như khi mất ACK. */
    suspend fun sendFromWatch(text: String, duplicate: Boolean = false) {
        val app = installed.first { it.packageName == PKG }
        val pkt = ProtoWriter().uint(1, 20).uint(2, 9).message(
            22, ProtoWriter().message(9, ProtoWriter().message(1, info(app.basicInfo)).bytes(2, text.toByteArray())),
        ).toByteArray()
        val frame = dataFrame(pkt)
        outbox.send(frame)
        if (duplicate) outbox.send(frame)
    }

    private fun info(i: BasicInfo) = ProtoWriter().string(1, i.packageName).bytes(2, i.fingerprint)

    private fun dataFrame(packet: ByteArray): ByteArray {
        val l2 = if (encrypt) WearFraming.l2(1, 2, WearCrypto.ctr(keys!!.dec, packet)) else WearFraming.l2(1, 1, packet)
        return WearFraming.frame(WearFraming.TYPE_DATA, seq++ and 0xFF, l2)
    }

    private suspend fun reply(type: Int, id: Int, field: Int, payload: ProtoWriter) {
        outbox.send(dataFrame(ProtoWriter().uint(1, type).uint(2, id).message(field, payload).toByteArray()))
    }

    private suspend fun onPacket(p: WearPacket) {
        when (p.type to p.id) {
            1 to 26 -> {
                phoneNonce = p.body.message(3)!!.message(30)!!.bytes(1)!!
                deviceNonce = ByteArray(16).also { SecureRandom().nextBytes(it) }
                keys = WearCrypto.deriveKeys(bandKey, phoneNonce, deviceNonce)
                val sign = WearCrypto.deviceSign(keys!!, phoneNonce, deviceNonce)
                reply(1, 26, 3, ProtoWriter().message(31, ProtoWriter().bytes(1, deviceNonce).bytes(2, sign)))
            }
            1 to 27 -> {
                val c = p.body.message(3)!!.message(32)!!
                val k = keys!!
                val signOk = c.bytes(1)!!.contentEquals(WearCrypto.appSign(k, phoneNonce, deviceNonce))
                val dev = WearCrypto.ccmDecrypt(k.enc, WearCrypto.authNonce(k.encNonce), c.bytes(2)!!)
                if (dev != null) companionDevices += Proto.parse(dev)
                reply(1, 27, 3, ProtoWriter().message(33, ProtoWriter().bool(1, signOk && dev != null)))
                encrypt = signOk && dev != null
            }
            20 to 0 -> {
                val list = ProtoWriter()
                installed.forEach { list.message(1, info(it.basicInfo).uint(3, it.versionCode)) }
                reply(20, 0, 22, ProtoWriter().message(1, list))
            }
            20 to 1 -> {
                pendingInstall = p.body.message(22)!!.message(2)!!.string(1)
                reply(20, 1, 22, ProtoWriter().message(3, ProtoWriter().uint(1, prepareStatus).uint(2, 1024)))
            }
            22 to 0 -> {
                val r = p.body.message(24)!!.message(1)!!
                assertEquals(64L, r.uint(1))
                upload.reset()
                reply(22, 0, 24, ProtoWriter().message(2, ProtoWriter().bytes(1, r.bytes(2)!!).uint(2, 0).uint(5, 1024)))
            }
            20 to 4 -> {
                val li = p.body.message(22)!!.message(6)!!
                launches += li.message(1)!!.string(1)!!
                val app = installed.first { it.packageName == PKG }
                reply(20, 6, 22, ProtoWriter().message(5, info(app.basicInfo)))
            }
            20 to 7 -> statuses += p.body.message(22)!!.message(8)!!.uint(2)!!
            20 to 8 -> messages += p.body.message(22)!!.message(9)!!.bytes(2)!!.toString(Charsets.UTF_8)
        }
    }

    private suspend fun onMass(slice: ByteArray) {
        val h = ByteBuffer.wrap(slice).order(ByteOrder.LITTLE_ENDIAN)
        val total = h.getShort(0).toInt()
        val idx = h.getShort(2).toInt()
        upload.write(slice, 4, slice.size - 4)
        if (idx != total) return
        val c = upload.toByteArray()
        val bb = ByteBuffer.wrap(c).order(ByteOrder.LITTLE_ENDIAN)
        val crcOk = CRC32().apply { update(c, 0, c.size - 4) }.value == (bb.getInt(c.size - 4).toLong() and 0xFFFFFFFFL)
        val file = c.copyOfRange(22, c.size - 4)
        val md5Ok = MessageDigest.getInstance("MD5").digest(file).contentEquals(c.copyOfRange(2, 18))
        val ok = crcOk && md5Ok && RpkManifest.read(file)?.packageName == pendingInstall
        if (ok) installed += AppItem(pendingInstall!!, MessageDigest.getInstance("SHA-1").digest(file), 1)
        reply(20, 2, 22, ProtoWriter().message(4, ProtoWriter().uint(1, if (ok) 0 else 1).string(2, pendingInstall ?: "")))
    }
}

class DirectFlowTest {

    private val key = ByteArray(16) { (it * 17 + 3).toByte() }

    private suspend fun waitUntil(ms: Long = 5_000, cond: () -> Boolean) =
        withTimeout(ms) { while (!cond()) delay(20) }

    @Test
    fun fullFlowInstallLaunchAndMessaging() = runBlocking {
        val band = FakeBand(key)
        val session = WearSession(band, key, phoneName = "Test phone", apiLevel = 34f, region = "VN")
        session.start()
        assertTrue(session.isAuthenticated)
        assertTrue(band.configSeen)
        val dev = band.companionDevices.single()
        assertEquals("Test phone", dev.string(3))
        assertEquals("VN", dev.string(5))

        val client = DirectBandClient(session, PKG)
        assertNull(client.refreshApp())

        val progress = mutableListOf<Int>()
        val outcome = client.install(fakeRpk()) { progress += it }
        assertEquals(InstallOutcome.Success(), outcome)
        assertEquals(100, progress.last())
        assertNotNull(client.app)

        var opened = 0
        client.onAppOpened = { opened++ }
        assertTrue(client.launch())
        waitUntil { band.statuses.isNotEmpty() && opened == 1 }
        assertEquals(listOf(PKG), band.launches)
        assertEquals(listOf(1L), band.statuses)

        assertTrue(client.send("""{"t":"msg","s":"Xin chào"}"""))
        assertEquals(listOf("""{"t":"msg","s":"Xin chào"}"""), band.messages)

        val got = mutableListOf<String>()
        client.onMessage = { got += it }
        band.sendFromWatch("""{"t":"hi"}""", duplicate = true)
        band.sendFromWatch("""{"t":"ack","id":1,"ok":true}""")
        waitUntil { got.size >= 2 }
        delay(200)
        assertEquals(listOf("""{"t":"hi"}""", """{"t":"ack","id":1,"ok":true}"""), got)
        session.close()
    }

    @Test
    fun wrongKeyFailsAuthentication() = runBlocking {
        val band = FakeBand(key)
        val session = WearSession(band, ByteArray(16) { 9 })
        try {
            session.start()
            fail("phải lỗi xác thực")
        } catch (e: WearException) {
            assertEquals(WearException.Reason.AUTH_FAILED, e.reason)
        }
        session.close()
    }

    @Test
    fun bandRefusesInstall() = runBlocking {
        val band = FakeBand(key, prepareStatus = 3)
        val session = WearSession(band, key).also { it.start() }
        val out = DirectBandClient(session, PKG).install(fakeRpk())
        assertTrue(out is InstallOutcome.Failed && out.reason.contains("hết bộ nhớ"))
        session.close()
    }

    @Test
    fun alreadyInstalledCountsAsSuccess() = runBlocking {
        val band = FakeBand(key, prepareStatus = 2, installed = mutableListOf(AppItem(PKG, ByteArray(20), 1)))
        val session = WearSession(band, key).also { it.start() }
        val client = DirectBandClient(session, PKG)
        assertEquals(InstallOutcome.Success(already = true), client.install(fakeRpk()))
        assertNotNull(client.app)
        session.close()
    }

    @Test
    fun sendWithoutInstalledAppReturnsFalse() = runBlocking {
        val session = WearSession(FakeBand(key), key).also { it.start() }
        val client = DirectBandClient(session, PKG)
        client.refreshApp()
        assertEquals(false, client.send("x"))
        session.close()
    }

    @Test
    fun readsManifestOfRealBandApp() {
        val dist = File("../../band-app/dist")
        val rpk = dist.listFiles { f -> f.name.endsWith(".rpk") }?.firstOrNull()
        assumeTrue("chưa build band-app", rpk != null)
        val info = RpkManifest.read(rpk!!.readBytes())!!
        assertTrue(info.packageName.startsWith("com.neuroloop.neuroloop"))
        val src = org.json.JSONObject(File("../../band-app/src/manifest.json").readText())
        assertEquals(src.getLong("versionCode"), info.versionCode)
        assertNull(RpkManifest.read(byteArrayOf(1, 2, 3)))
    }
}
