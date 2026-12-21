package com.neuroloop.neuroloop.navigation.mifit

import com.neuroloop.neuroloop.navigation.map.BandLink
import com.neuroloop.neuroloop.navigation.map.BandLinkState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Kênh tới app bản đồ trên vòng tay QUA Mi Fitness (giống MiNavigateRing, VelaWatchNav, mi-band9-gaodenav…):
 * Mi Fitness vẫn chạy và giữ Bluetooth, NeuroLoop gọi dịch vụ XMS của nó. Không cần file AAR của Xiaomi.
 *
 * Điều kiện: app trên vòng tay cùng tên gói và cùng chữ ký với APK; người dùng đồng ý quyền trong Mi Fitness.
 *
 * @param openApi mở dịch vụ Mi Fitness; trả null nếu máy không có Mi Fitness. [onLost] gọi khi dịch vụ ngắt.
 */
class MiFitnessBandLink(
    private val openApi: suspend (onLost: () -> Unit) -> XmsApi?,
    private val dispatcher: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.IO,
) : BandLink {

    override val sdkAvailable = true

    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private var onState: ((BandLinkState, String?) -> Unit)? = null

    @Volatile
    private var handler: ((String) -> Unit)? = null

    @Volatile
    private var api: XmsApi? = null

    @Volatile
    private var nodeId: String? = null

    @Volatile
    private var closed = false
    private var job: Job? = null

    override fun connect(onState: (BandLinkState, String?) -> Unit) {
        this.onState = onState
        job?.cancel()
        job = scope.launch { run() }
    }

    private fun state(s: BandLinkState, detail: String?) {
        if (!closed) onState?.invoke(s, detail)
    }

    private suspend fun run() {
        state(BandLinkState.CONNECTING, "Đang nối qua Mi Fitness…")
        api?.close()
        nodeId = null
        val a = try {
            openApi {
                if (!closed) {
                    state(BandLinkState.CONNECTING, "Mi Fitness vừa ngắt — đang nối lại…")
                    job = scope.launch {
                        delay(3_000)
                        run()
                    }
                }
            }
        } catch (_: Exception) {
            null
        }
        if (a == null) {
            state(BandLinkState.NO_DEVICE, "Không mở được dịch vụ của Mi Fitness — kiểm tra đã cài và đang chạy Mi Fitness")
            return
        }
        api = a
        try {
            val node = a.connectedNodes().firstOrNull()
            if (node == null) {
                state(BandLinkState.NO_DEVICE, "Mi Fitness chưa kết nối vòng tay — mở Mi Fitness, chờ vòng tay kết nối")
                return
            }
            if (!a.checkPermission(node.id, XmsStatus.PERMISSION_DEVICE_MANAGER)) {
                state(BandLinkState.NEED_PERMISSION, "Đồng ý yêu cầu cấp quyền trong Mi Fitness…")
                val granted = a.requestPermission(
                    node.id, listOf(XmsStatus.PERMISSION_DEVICE_MANAGER, XmsStatus.PERMISSION_NOTIFY),
                )
                if (XmsStatus.PERMISSION_DEVICE_MANAGER !in granted) {
                    state(BandLinkState.NEED_PERMISSION, "Mi Fitness chưa cấp quyền cho NeuroLoop")
                    return
                }
            }
            if (!a.isWearAppInstalled(node.id)) {
                state(BandLinkState.APP_NOT_INSTALLED, "Chưa có app bản đồ trên vòng tay — cài ở thẻ \"Kết nối vòng tay\"")
                return
            }
            try {
                a.removeListener(node.id)
            } catch (_: XmsException) {
            }
            val st = a.addListener(node.id) { bytes ->
                val text = try {
                    bytes.toString(Charsets.UTF_8)
                } catch (_: Exception) {
                    null
                }
                if (text != null) handler?.invoke(text)
            }
            if (st != XmsStatus.SUCCESS) {
                state(stateFor(st), XmsStatus.text(st))
                return
            }
            nodeId = node.id
            state(BandLinkState.READY, "Qua Mi Fitness · ${node.name ?: "vòng tay"} (không cần tắt Mi Fitness)")
        } catch (e: XmsException) {
            state(stateFor(e.code), e.message)
        }
    }

    override fun setOnMessage(handler: (String) -> Unit) {
        this.handler = handler
    }

    override suspend fun send(text: String): Boolean {
        val a = api ?: return false
        val id = nodeId ?: return false
        val st = withTimeoutOrNull(8_000) {
            try {
                a.sendMessage(id, text.toByteArray(Charsets.UTF_8))
            } catch (e: XmsException) {
                e.code
            }
        } ?: XmsStatus.TIMEOUT
        if (st == XmsStatus.SIGNATURE_VERIFY_FAILED || st == XmsStatus.PERMISSION_DENIED ||
            st == XmsStatus.APP_NOT_INSTALLED
        ) {
            state(stateFor(st), XmsStatus.text(st))
        }
        return st == XmsStatus.SUCCESS
    }

    override fun launchWearApp() {
        val a = api ?: return
        val id = nodeId ?: return
        scope.launch {
            try {
                a.launchWearApp(id, "pages/index")
            } catch (_: XmsException) {
            }
        }
    }

    override fun close() {
        closed = true
        job?.cancel()
        val a = api
        val id = nodeId
        api = null
        nodeId = null
        CoroutineScope(dispatcher).launch {
            try {
                if (a != null && id != null) withTimeoutOrNull(2_000) { a.removeListener(id) }
            } catch (_: Exception) {
            } finally {
                a?.close()
                scope.cancel()
            }
        }
    }

    companion object {
        fun stateFor(code: Int): BandLinkState = when (code) {
            XmsStatus.DISCONNECTED, XmsStatus.TIMEOUT -> BandLinkState.NO_DEVICE
            XmsStatus.PERMISSION_DENIED -> BandLinkState.NEED_PERMISSION
            XmsStatus.APP_NOT_INSTALLED, XmsStatus.PACKAGE_NOT_INSTALLED -> BandLinkState.APP_NOT_INSTALLED
            else -> BandLinkState.ERROR
        }
    }
}
