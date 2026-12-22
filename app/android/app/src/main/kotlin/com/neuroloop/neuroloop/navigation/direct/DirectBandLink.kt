package com.neuroloop.neuroloop.navigation.direct

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.neuroloop.neuroloop.navigation.map.BandAppPackage
import com.neuroloop.neuroloop.navigation.map.BandLink
import com.neuroloop.neuroloop.navigation.map.BandLinkState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale

/**
 * Kênh tới app bản đồ trên vòng tay KHÔNG qua Mi Fitness: tự nối Bluetooth (SPP, dự phòng BLE),
 * xác thực bằng auth key lấy từ log Mi Fitness, rồi nhắn tin qua kênh quick app (type 20).
 *
 * Lưu ý: mỗi lúc chỉ một app giữ phiên với vòng tay → Mi Fitness phải đang tắt.
 */
class DirectBandLink(context: Context) : BandLink {

    private val context = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val connectLock = Mutex()
    private var onState: ((BandLinkState, String?) -> Unit)? = null
    private var handler: ((String) -> Unit)? = null
    private var session: WearSession? = null
    private var client: DirectBandClient? = null
    private var connectJob: Job? = null

    @Volatile
    private var closed = false

    /** Tên gói của app trên vòng tay = tên gói trong file .rpk đóng gói sẵn (mặc định = tên gói APK). */
    val bandPackage: String by lazy {
        BandAppPackage.readBundled(this.context)?.let { RpkManifest.read(it)?.packageName } ?: this.context.packageName
    }

    /** versionCode của app vòng tay đóng gói trong APK (để nhắc cập nhật bản cũ). */
    private val bundledVersion: Long by lazy {
        BandAppPackage.readBundled(this.context)?.let { RpkManifest.read(it)?.versionCode } ?: 0L
    }

    override val sdkAvailable = true

    override fun connect(onState: (BandLinkState, String?) -> Unit) {
        this.onState = onState
        reconnect()
    }

    fun reconnect() {
        if (closed) return
        connectJob?.cancel()
        connectJob = scope.launch { connectLock.withLock { doConnect(retries = 1) } }
    }

    override fun setOnMessage(handler: (String) -> Unit) {
        this.handler = handler
        client?.onMessage = handler
    }

    override suspend fun send(text: String): Boolean = client?.send(text) ?: false

    override fun launchWearApp() {
        scope.launch { client?.launch() }
    }

    /** Cài file .rpk lên vòng tay (cần phiên đã xác thực). */
    suspend fun installApp(rpk: ByteArray, onProgress: (Int) -> Unit): InstallOutcome {
        val c = client ?: return InstallOutcome.Failed("Chưa kết nối được vòng tay")
        val outcome = c.install(rpk, onProgress)
        if (outcome is InstallOutcome.Success) {
            state(
                if (c.app != null) BandLinkState.READY else BandLinkState.APP_NOT_INSTALLED,
                if (c.app != null) "Đã cài app bản đồ · ${session?.kind}" else "Đã gửi nhưng chưa thấy app trong danh sách",
            )
        }
        return outcome
    }

    val isConnected: Boolean get() = session?.isAuthenticated == true

    override fun close() {
        closed = true
        connectJob?.cancel()
        val c = client
        val s = session
        scope.launch {
            try {
                c?.sendStatus(false)
            } finally {
                s?.close()
                scope.cancel()
            }
        }
        client = null
        session = null
    }

    // ---------------------------------------------------------------

    private fun state(s: BandLinkState, detail: String?) {
        if (!closed) onState?.invoke(s, detail)
    }

    @SuppressLint("MissingPermission")
    private suspend fun doConnect(retries: Int) {
        session?.close()
        session = null
        client = null
        state(BandLinkState.CONNECTING, "Đang nối thẳng tới vòng tay…")

        val band = DirectBandConfig.load(context)
        val key = DirectBandConfig.key(context)
        if (band == null || key == null) {
            state(BandLinkState.NEED_KEY, "Chọn file log Mi Fitness ở thẻ \"Kết nối vòng tay\"")
            return
        }
        if (!hasBluetoothPermission(context)) {
            state(BandLinkState.NEED_PERMISSION, "Cần quyền \"Thiết bị ở gần\" (Bluetooth) cho NeuroLoop")
            return
        }
        val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
        if (adapter == null || !adapter.isEnabled) {
            state(BandLinkState.NO_DEVICE, "Bật Bluetooth rồi thử lại")
            return
        }
        val device: BluetoothDevice = try {
            adapter.getRemoteDevice(band.mac)
        } catch (_: IllegalArgumentException) {
            state(BandLinkState.ERROR, "Địa chỉ vòng tay không hợp lệ — chọn lại file log")
            return
        }

        val makers = listOf<Pair<String, () -> WearTransport>>(
            SppTransport.KIND to { SppTransport(device) },
            BleTransport.KIND to { BleTransport(context, device) },
        ).sortedByDescending { it.first == band.lastTransport }

        var lastError: WearException? = null
        for ((kind, make) in makers) {
            if (closed) return
            val s = WearSession(
                transport = make(),
                authKey = key,
                phoneName = Build.MODEL ?: "Android",
                apiLevel = Build.VERSION.SDK_INT.toFloat(),
                region = Locale.getDefault().country.ifEmpty { "VN" },
            )
            try {
                s.start()
                DirectBandConfig.rememberTransport(context, kind)
                attach(s)
                return
            } catch (e: WearException) {
                s.close()
                if (e.reason == WearException.Reason.AUTH_FAILED) {
                    state(BandLinkState.AUTH_FAILED, "${e.message}. Xuất lại log Mi Fitness (key đổi sau mỗi lần ghép đôi lại)")
                    return
                }
                lastError = e
            }
        }
        if (retries > 0 && !closed) {
            delay(3_000)
            doConnect(retries - 1)
            return
        }
        state(
            BandLinkState.BAND_BUSY,
            "Không nối được vòng tay (${lastError?.message ?: "không rõ"}). " +
                "Buộc dừng Mi Fitness, tắt Tự khởi động của nó, để vòng tay gần điện thoại rồi bấm Thử lại.",
        )
    }

    private suspend fun attach(s: WearSession) {
        val c = DirectBandClient(s, bandPackage)
        c.onMessage = handler
        session = s
        client = c
        s.onClosed = {
            if (!closed) {
                state(BandLinkState.CONNECTING, "Mất kết nối vòng tay — đang nối lại…")
                scope.launch {
                    delay(3_000)
                    connectLock.withLock { doConnect(retries = 5) }
                }
            }
        }
        val app = try {
            c.refreshApp()
        } catch (e: WearException) {
            state(BandLinkState.ERROR, "Đã nối nhưng không đọc được danh sách app: ${e.message}")
            return
        }
        if (app == null) {
            state(BandLinkState.APP_NOT_INSTALLED, "Đã nối vòng tay (${s.kind}). Bấm \"Cài app lên vòng tay\".")
        } else if (app.versionCode in 1 until bundledVersion) {
            state(BandLinkState.READY, "Nối thẳng qua ${s.kind} · có bản mới của app trên vòng tay — bấm \"Cập nhật app trên Mi Band\"")
        } else {
            state(BandLinkState.READY, "Nối thẳng qua ${s.kind}")
        }
    }

    companion object {
        fun hasBluetoothPermission(context: Context): Boolean =
            Build.VERSION.SDK_INT < 31 ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED

        /** Các thiết bị đã ghép đôi có tên giống vòng tay Xiaomi (để khớp với MAC trong log). */
        @SuppressLint("MissingPermission")
        fun bondedBands(context: Context): List<Pair<String, String>> {
            if (!hasBluetoothPermission(context)) return emptyList()
            val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
                ?: return emptyList()
            return try {
                adapter.bondedDevices.orEmpty()
                    .map { (it.name ?: "") to it.address.uppercase() }
                    .sortedByDescending { (name, _) -> name.contains("Band", ignoreCase = true) }
            } catch (_: SecurityException) {
                emptyList()
            }
        }
    }
}
