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
    // Vòng tay chưa hiện trong Mi Fitness → tự kiểm tra lại sau chừng này.
    private val retryDelayMs: Long = 5_000,
) : BandLink {

    /** Từng bước đã kiểm tra (hiện ở "Chi tiết kết nối" để người dùng biết kẹt ở đâu). */
    @Volatile
    override var trace: List<String> = emptyList()
        private set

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

    private fun step(t: MutableList<String>, line: String) {
        t += line
        trace = t.toList()
        try {
            android.util.Log.i(TAG, line)
        } catch (_: Throwable) {
            // unit test (android.jar giả) — bỏ qua
        }
    }

    private fun rawInfo(a: XmsApi, t: MutableList<String>) {
        val lines = try {
            a.diagnostics()
        } catch (_: Exception) {
            emptyList()
        }
        lines.forEach { step(t, "  · $it") }
    }

    /** Thử lại sau [retryDelayMs] mà KHÔNG báo "Đang kết nối" (tránh nháy giao diện). */
    private fun retryLater() {
        if (closed) return
        job = scope.launch {
            delay(retryDelayMs)
            run(retry = true)
        }
    }

    private suspend fun run(retry: Boolean = false) {
        val t = mutableListOf<String>()
        if (!retry) {
            state(BandLinkState.CONNECTING, "Đang nối qua Mi Fitness…")
            api?.close()
            api = null
        }
        nodeId = null
        val a = api ?: try {
            openApi {
                if (!closed) {
                    api = null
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
            step(t, "✗ Không mở được dịch vụ của Mi Fitness (chưa cài Mi Fitness, hoặc Mi Fitness bị chặn chạy nền)")
            state(BandLinkState.NO_DEVICE, "Không mở được Mi Fitness — kiểm tra đã cài và cho Mi Fitness chạy nền")
            retryLater()
            return
        }
        api = a
        step(t, "✓ Đã mở dịch vụ Mi Fitness")
        try {
            val node = a.connectedNodes().firstOrNull()
            if (node == null) {
                step(t, "✗ Mi Fitness chưa thấy vòng tay nào đang kết nối")
                rawInfo(a, t)
                state(BandLinkState.NO_DEVICE, "Mi Fitness chưa kết nối vòng tay — mở Mi Fitness, chờ báo \"Đã kết nối\"")
                retryLater()
                return
            }
            step(t, "✓ Mi Fitness đang kết nối ${node.name ?: "vòng tay"}")

            // Mi Fitness chỉ tạo mục quyền cho app sau lần xin đầu tiên (và tự cấp, không hiện hộp thoại):
            // kiểm tra lỗi hay trả "chưa có" đều phải xin quyền.
            val permitted = try {
                a.checkPermission(node.id, XmsStatus.PERMISSION_DEVICE_MANAGER)
            } catch (e: XmsException) {
                step(t, "• Kiểm tra quyền: ${e.message}")
                false
            }
            if (!permitted) {
                step(t, "• Đang xin quyền gửi tin tới vòng tay…")
                state(BandLinkState.CONNECTING, "Đang xin quyền trong Mi Fitness…")
                val granted = try {
                    a.requestPermission(
                        node.id, listOf(XmsStatus.PERMISSION_DEVICE_MANAGER, XmsStatus.PERMISSION_NOTIFY),
                    )
                } catch (e: XmsException) {
                    step(t, "✗ Xin quyền lỗi: ${e.message}")
                    emptyList()
                }
                if (XmsStatus.PERMISSION_DEVICE_MANAGER !in granted) {
                    step(t, "✗ Mi Fitness chưa cấp quyền cho NeuroLoop")
                    state(BandLinkState.NEED_PERMISSION, "Mi Fitness chưa cấp quyền cho NeuroLoop")
                    return
                }
            }
            step(t, "✓ Đã có quyền gửi tin tới vòng tay")

            if (!a.isWearAppInstalled(node.id)) {
                step(t, "✗ Mi Fitness không thấy app bản đồ trên vòng tay (chưa cài, hoặc khác tên gói/chữ ký với APK)")
                state(BandLinkState.APP_NOT_INSTALLED, "Chưa có app bản đồ trên vòng tay — cài ở bước 5")
                return
            }
            step(t, "✓ Có app bản đồ trên vòng tay")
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
                step(t, "✗ Không nhận được tin từ vòng tay: ${XmsStatus.text(st)}")
                state(stateFor(st), XmsStatus.text(st))
                return
            }
            nodeId = node.id
            step(t, "✓ Sẵn sàng")
            state(BandLinkState.READY, "Qua Mi Fitness · ${node.name ?: "vòng tay"} (không cần tắt Mi Fitness)")
        } catch (e: XmsException) {
            step(t, "✗ ${e.message} (mã ${e.code})")
            rawInfo(a, t)
            val s = stateFor(e.code)
            state(s, e.message)
            if (s == BandLinkState.NO_DEVICE) retryLater()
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
        private const val TAG = "NeuroLoopBand"

        fun stateFor(code: Int): BandLinkState = when (code) {
            XmsStatus.DISCONNECTED, XmsStatus.TIMEOUT -> BandLinkState.NO_DEVICE
            XmsStatus.PERMISSION_DENIED -> BandLinkState.NEED_PERMISSION
            XmsStatus.APP_NOT_INSTALLED, XmsStatus.PACKAGE_NOT_INSTALLED -> BandLinkState.APP_NOT_INSTALLED
            else -> BandLinkState.ERROR
        }
    }
}
