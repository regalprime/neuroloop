package com.neuroloop.neuroloop.navigation.direct

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/** Kênh byte tới vòng tay (Bluetooth Classic SPP, BLE, hoặc giả lập khi test). */
interface WearTransport {
    val kind: String

    /** SPP: gửi gói hỏi phiên bản V1 trước (như Gadgetbridge). */
    val needsVersionProbe: Boolean

    /** Mở kết nối. [onBytes] được gọi tuần tự trên một luồng đọc. Lỗi kết nối → ném IOException. */
    suspend fun open(onBytes: (ByteArray) -> Unit, onClosed: (Throwable?) -> Unit)

    suspend fun write(bytes: ByteArray)

    fun close()
}

class WearException(val reason: Reason, message: String, cause: Throwable? = null) : Exception(message, cause) {
    enum class Reason { CONNECT, TIMEOUT, AUTH_FAILED, PROTOCOL, CLOSED }
}

/**
 * Một phiên với vòng tay: cấu hình phiên → xác thực bằng auth key → trao đổi gói protobuf đã mã hoá.
 *
 * Độ tin cậy: mỗi khung DATA gửi đi chờ ACK cùng seq; quá [resendMillis] thì gửi lại, quá [maxResends]
 * lần thì coi như mất kết nối. Khung DATA nhận được luôn được ACK; khung trùng seq (do vòng tay gửi lại)
 * chỉ ACK, không xử lý lại.
 */
class WearSession(
    private val transport: WearTransport,
    private val authKey: ByteArray,
    private val phoneName: String = "NeuroLoop",
    private val apiLevel: Float = 34f,
    private val region: String = "VN",
    private val resendMillis: Long = 5_000,
    private val maxResends: Int = 3,
) {
    var onPacket: ((WearPacket) -> Unit)? = null
    var onClosed: ((Throwable?) -> Unit)? = null

    val kind: String get() = transport.kind

    @Volatile
    var isAuthenticated = false
        private set

    @Volatile
    private var closed = false

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val parser = FrameParser()
    private val writeLock = Mutex()
    private var nextSeq = 0
    private var lastRxSeq = -1
    private var keys: WearCrypto.SessionKeys? = null
    private val configResponse = CompletableDeferred<Unit>()

    private class Pending(val seq: Int, val frame: ByteArray, val done: CompletableDeferred<Unit>)

    private val pending = ConcurrentHashMap<Int, Pending>()

    private class Waiter(val type: Int, val ids: Set<Int>, val result: CompletableDeferred<WearPacket>)

    private val waiters = CopyOnWriteArrayList<Waiter>()

    fun launch(block: suspend CoroutineScope.() -> Unit) {
        if (!closed) scope.launch(block = block)
    }

    // ---------------- vòng đời ----------------

    suspend fun start() {
        try {
            transport.open(::onBytes, ::onTransportClosed)
        } catch (e: Exception) {
            throw WearException(WearException.Reason.CONNECT, "Không mở được kết nối ${transport.kind}", e)
        }
        if (transport.needsVersionProbe) {
            write(WearFraming.SPP_VERSION_PROBE)
            withTimeoutOrNull(2_000) { while (parser.v1Replies == 0) delay(50) }
        }
        write(WearFraming.frame(WearFraming.TYPE_CONFIG, 0, WearFraming.sessionConfigPayload()))
        withTimeoutOrNull(5_000) { configResponse.await() } // không trả lời vẫn thử xác thực
        authenticate()
    }

    private suspend fun authenticate() {
        val phoneNonce = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val verify = request(WearPackets.authVerify(phoneNonce), WearPackets.TYPE_ACCOUNT, setOf(WearPackets.ID_AUTH_VERIFY))
        val err = WearPackets.accountError(verify) ?: WearPackets.errorCode(verify)
        val (deviceNonce, deviceSign) = WearPackets.deviceVerify(verify)
            ?: throw WearException(WearException.Reason.AUTH_FAILED, "Vòng tay từ chối xác thực (mã ${err ?: "?"})")
        val k = WearCrypto.deriveKeys(authKey, phoneNonce, deviceNonce)
        if (!WearCrypto.deviceSign(k, phoneNonce, deviceNonce).contentEquals(deviceSign)) {
            throw WearException(WearException.Reason.AUTH_FAILED, "Auth key không khớp với vòng tay")
        }
        val device = WearCrypto.ccmEncrypt(
            k.enc, WearCrypto.authNonce(k.encNonce), WearPackets.companionDevice(apiLevel, phoneName, region),
        )
        val confirm = request(
            WearPackets.authConfirm(WearCrypto.appSign(k, phoneNonce, deviceNonce), device),
            WearPackets.TYPE_ACCOUNT, setOf(WearPackets.ID_AUTH_CONFIRM),
        )
        if (WearPackets.deviceConfirm(confirm) == false) {
            throw WearException(WearException.Reason.AUTH_FAILED, "Vòng tay không xác nhận phiên")
        }
        keys = k
        isAuthenticated = true
    }

    fun close() {
        if (closed) return
        closed = true
        failAll(WearException(WearException.Reason.CLOSED, "Đã đóng kết nối"))
        try {
            transport.close()
        } catch (_: Exception) {
        }
        scope.cancel()
    }

    private fun onTransportClosed(cause: Throwable?) {
        if (closed) return
        closed = true
        failAll(WearException(WearException.Reason.CLOSED, "Mất kết nối vòng tay", cause))
        scope.cancel()
        onClosed?.invoke(cause)
    }

    private fun failAll(e: WearException) {
        pending.values.forEach { it.done.completeExceptionally(e) }
        pending.clear()
        waiters.forEach { it.result.completeExceptionally(e) }
        waiters.clear()
    }

    // ---------------- gửi ----------------

    /** Đăng ký chờ gói (type, id) — gọi TRƯỚC khi gửi lệnh để không lỡ phản hồi nhanh. */
    fun expect(type: Int, ids: Set<Int>): Deferred<WearPacket> {
        val w = Waiter(type, ids, CompletableDeferred())
        if (closed) w.result.completeExceptionally(WearException(WearException.Reason.CLOSED, "Đã đóng kết nối"))
        else waiters += w
        return w.result
    }

    suspend fun request(packet: ByteArray, type: Int, ids: Set<Int>, timeoutMs: Long = 10_000): WearPacket {
        val reply = expect(type, ids)
        sendPb(packet)
        return awaitPacket(reply, timeoutMs)
    }

    suspend fun awaitPacket(reply: Deferred<WearPacket>, timeoutMs: Long): WearPacket =
        withTimeoutOrNull(timeoutMs) { reply.await() } ?: run {
            waiters.removeAll { it.result === reply }
            throw WearException(WearException.Reason.TIMEOUT, "Vòng tay không trả lời")
        }

    /** Gửi một WearPacket (đã mã hoá nếu phiên đã xác thực) và chờ ACK. */
    suspend fun sendPb(packet: ByteArray) {
        val k = keys
        val l2 = if (k != null) WearFraming.l2(WearFraming.CH_PB, WearFraming.OP_ENC, WearCrypto.ctr(k.enc, packet))
        else WearFraming.l2(WearFraming.CH_PB, WearFraming.OP_PLAIN, packet)
        sendData(l2)
    }

    /** Gửi một khúc dữ liệu khối (không mã hoá) và chờ ACK. */
    suspend fun sendMass(slice: ByteArray) = sendData(WearFraming.l2(WearFraming.CH_MASS, WearFraming.OP_PLAIN, slice))

    private suspend fun sendData(l2: ByteArray) {
        if (closed) throw WearException(WearException.Reason.CLOSED, "Đã đóng kết nối")
        val p = writeLock.withLock {
            val seq = nextSeq
            nextSeq = (nextSeq + 1) and 0xFF
            Pending(seq, WearFraming.frame(WearFraming.TYPE_DATA, seq, l2), CompletableDeferred()).also {
                pending[seq] = it
                transport.write(it.frame)
            }
        }
        repeat(maxResends + 1) { attempt ->
            if (withTimeoutOrNull(resendMillis) { p.done.await() } != null) return
            if (attempt < maxResends && pending.containsKey(p.seq)) write(p.frame)
        }
        pending.remove(p.seq)
        throw WearException(WearException.Reason.TIMEOUT, "Vòng tay không xác nhận gói tin")
    }

    private suspend fun write(bytes: ByteArray) = writeLock.withLock { transport.write(bytes) }

    // ---------------- nhận ----------------

    private fun onBytes(bytes: ByteArray) {
        for (f in parser.feed(bytes)) {
            when (f.type) {
                WearFraming.TYPE_ACK -> ackUpTo(f.seq)
                WearFraming.TYPE_NAK -> {
                    ackUpTo((f.seq - 1) and 0xFF)
                    pending[f.seq]?.let { p -> launch { write(p.frame) } }
                }
                WearFraming.TYPE_CONFIG ->
                    if (f.payload.isNotEmpty() && f.payload[0].toInt() == WearFraming.CONFIG_START_RESPONSE) {
                        configResponse.complete(Unit)
                    }
                WearFraming.TYPE_DATA -> {
                    launch { write(WearFraming.frame(WearFraming.TYPE_ACK, f.seq, ByteArray(0))) }
                    if (f.seq == lastRxSeq) continue
                    lastRxSeq = f.seq
                    handleData(f.payload)
                }
            }
        }
    }

    /** ACK tích luỹ: mọi seq "trước hoặc bằng" [seq] (theo vòng 256) coi như đã tới. */
    private fun ackUpTo(seq: Int) {
        val it = pending.entries.iterator()
        while (it.hasNext()) {
            val e = it.next()
            if (((seq - e.key) and 0xFF) < 128) {
                e.value.done.complete(Unit)
                it.remove()
            }
        }
    }

    private fun handleData(payload: ByteArray) {
        if (payload.size < 2) return
        val channel = payload[0].toInt() and 0x0F
        val opcode = payload[1].toInt() and 0xFF
        var body = payload.copyOfRange(2, payload.size)
        if (opcode == WearFraming.OP_ENC) {
            val k = keys ?: return
            body = WearCrypto.ctr(k.dec, body)
        }
        if (channel != WearFraming.CH_PB) return
        val packet = try {
            WearPacket.parse(body)
        } catch (_: ProtoException) {
            return
        }
        val w = waiters.firstOrNull { it.type == packet.type && packet.id in it.ids }
        if (w != null) {
            waiters.remove(w)
            w.result.complete(packet)
        } else {
            onPacket?.invoke(packet)
        }
    }
}
