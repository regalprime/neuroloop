package com.neuroloop.neuroloop.navigation.mifit

import com.neuroloop.neuroloop.navigation.map.BandLinkState
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList

/** Dịch vụ XMS giả lập của Mi Fitness. */
class FakeXms(
    var nodes: List<XmsNode> = listOf(XmsNode("node-1", "Xiaomi Smart Band 9")),
    var permitted: Boolean = true,
    var grantOnRequest: Boolean = true,
    var installed: Boolean = true,
    var sendStatus: Int = XmsStatus.SUCCESS,
    var failNodesWith: Int? = null,
    var failCheckWith: Int? = null,
) : XmsApi {
    val sent = CopyOnWriteArrayList<String>()
    val launches = CopyOnWriteArrayList<String>()
    var requested = 0
    var listener: ((ByteArray) -> Unit)? = null
    var closed = false

    override suspend fun connectedNodes(): List<XmsNode> {
        failNodesWith?.let { throw XmsException(it) }
        return nodes
    }

    override suspend fun checkPermission(nodeId: String, permission: String): Boolean {
        failCheckWith?.let { throw XmsException(it) }
        return permitted
    }

    override suspend fun requestPermission(nodeId: String, permissions: List<String>): List<String> {
        requested++
        return if (grantOnRequest) permissions else emptyList()
    }

    override suspend fun isWearAppInstalled(nodeId: String) = installed

    override suspend fun launchWearApp(nodeId: String, uri: String): Int {
        launches += uri
        return XmsStatus.SUCCESS
    }

    override suspend fun sendMessage(nodeId: String, data: ByteArray): Int {
        if (sendStatus == XmsStatus.SUCCESS) sent += data.toString(Charsets.UTF_8)
        return sendStatus
    }

    override suspend fun addListener(nodeId: String, onMessage: (ByteArray) -> Unit): Int {
        listener = onMessage
        return XmsStatus.SUCCESS
    }

    override suspend fun removeListener(nodeId: String): Int {
        listener = null
        return XmsStatus.SUCCESS
    }

    override fun diagnostics() = listOf("Dữ liệu vòng tay thô: 4B 00000000")

    override fun close() {
        closed = true
    }
}

class MiFitnessBandLinkTest {

    private class Recorder {
        val states = CopyOnWriteArrayList<Pair<BandLinkState, String?>>()
        val last get() = states.lastOrNull()?.first
    }

    private fun link(api: XmsApi?) = MiFitnessBandLink(openApi = { api }, retryDelayMs = 50)

    private suspend fun until(cond: () -> Boolean) = withTimeout(3_000) { while (!cond()) delay(10) }

    private fun connect(api: XmsApi?): Pair<MiFitnessBandLink, Recorder> {
        val r = Recorder()
        val l = link(api)
        l.connect { s, d -> r.states += s to d }
        return l to r
    }

    @Test
    fun readyThenSendReceiveAndLaunch() = runBlocking {
        val fake = FakeXms()
        val (l, r) = connect(fake)
        val got = CopyOnWriteArrayList<String>()
        l.setOnMessage { got += it }
        until { r.last == BandLinkState.READY }
        assertTrue(r.states.last().second!!.contains("không cần tắt Mi Fitness"))

        assertTrue(l.send("""{"t":"msg","s":"Xin chào"}"""))
        assertEquals(listOf("""{"t":"msg","s":"Xin chào"}"""), fake.sent)

        fake.listener!!.invoke("""{"t":"hi"}""".toByteArray())
        assertEquals(listOf("""{"t":"hi"}"""), got)

        l.launchWearApp()
        until { fake.launches.isNotEmpty() }
        assertEquals("pages/index", fake.launches.single())

        l.close()
        until { fake.closed }
    }

    @Test
    fun noMiFitness() = runBlocking {
        val (_, r) = connect(null)
        until { r.last == BandLinkState.NO_DEVICE }
    }

    @Test
    fun bandNotConnectedInMiFitness() = runBlocking {
        val (l, r) = connect(FakeXms(nodes = emptyList()))
        until { r.last == BandLinkState.NO_DEVICE }
        assertFalse(l.send("x"))
    }

    @Test
    fun asksPermissionAndHandlesRefusal() = runBlocking {
        val granted = FakeXms(permitted = false)
        val (_, r1) = connect(granted)
        until { r1.last == BandLinkState.READY }
        assertEquals(1, granted.requested)

        val refused = FakeXms(permitted = false, grantOnRequest = false)
        val (_, r2) = connect(refused)
        until { r2.states.size >= 3 }
        assertEquals(BandLinkState.NEED_PERMISSION, r2.last)
    }

    @Test
    fun appMissingOnBand() = runBlocking {
        val (_, r) = connect(FakeXms(installed = false))
        until { r.last == BandLinkState.APP_NOT_INSTALLED }
    }

    @Test
    fun signatureFailureOnSendSurfacesError() = runBlocking {
        val fake = FakeXms(sendStatus = XmsStatus.SIGNATURE_VERIFY_FAILED)
        val (l, r) = connect(fake)
        until { r.last == BandLinkState.READY }
        assertFalse(l.send("x"))
        assertEquals(BandLinkState.ERROR, r.last)
        assertTrue(r.states.last().second!!.contains("Chữ ký"))
    }

    @Test
    fun serviceErrorMapsToState() = runBlocking {
        val (_, r) = connect(FakeXms(failNodesWith = XmsStatus.PERMISSION_DENIED))
        until { r.last == BandLinkState.NEED_PERMISSION }
        assertEquals(XmsStatus.text(XmsStatus.PERMISSION_DENIED), r.states.last().second)
    }

    // Mi Fitness chỉ tạo mục quyền sau khi app xin quyền lần đầu: lỗi lúc KIỂM TRA quyền vẫn phải xin quyền
    @Test
    fun permissionCheckFailureStillRequestsPermission() = runBlocking {
        val fake = FakeXms(failCheckWith = XmsStatus.PERMISSION_DENIED)
        val (_, r) = connect(fake)
        until { r.last == BandLinkState.READY }
        assertEquals(1, fake.requested)
    }

    // Mi Fitness vừa khởi động lại chưa kịp nối vòng tay → tự thử lại, không đứng ở "Chưa kết nối"
    @Test
    fun retriesUntilBandAppearsWithoutFlashingConnecting() = runBlocking {
        val fake = FakeXms(nodes = emptyList())
        val (l, r) = connect(fake)
        until { r.last == BandLinkState.NO_DEVICE }
        fake.nodes = listOf(XmsNode("node-1", "Xiaomi Smart Band 9"))
        until { r.last == BandLinkState.READY }
        val afterFirstFail = r.states.dropWhile { it.first != BandLinkState.NO_DEVICE }
        assertFalse(afterFirstFail.any { it.first == BandLinkState.CONNECTING })
        l.close()
    }

    @Test
    fun traceExplainsEachStep() = runBlocking {
        val (l, r) = connect(FakeXms(nodes = emptyList()))
        until { r.last == BandLinkState.NO_DEVICE }
        val trace = l.trace.joinToString("\n")
        assertTrue(trace, trace.contains("✓ Đã mở dịch vụ Mi Fitness"))
        assertTrue(trace, trace.contains("✗ Mi Fitness chưa thấy vòng tay"))
        assertTrue("raw Mi Fitness reply must be shown when no band is found", trace.contains("Dữ liệu vòng tay thô: 4B 00000000"))
        l.close()
    }
}
