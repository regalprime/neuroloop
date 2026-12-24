package com.neuroloop.neuroloop.navigation.mifit

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Binder
import android.os.IBinder
import android.os.Parcel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Gọi dịch vụ `com.xiaomi.wearable.XMS_WEARABLE_SERVICE` của Mi Fitness trực tiếp bằng Binder
 * (tự đóng gói Parcel theo giao diện AIDL `com.xiaomi.xms.wearable.IWearableInterface`), thay cho file AAR.
 *
 * Mã giao dịch = FIRST_CALL_TRANSACTION + thứ tự hàm trong giao diện:
 *  0 getServiceApiLevel · 1 checkPermission · 2 checkPermissions · 3 requestPermission · 4 getConnectedNodes
 *  5 isWearAppInstalled · 6 launchWearApp · 7 query · 8 subscribe · 9 unsubscribe · 10 sendMessage
 *  11 addListener · 12 removeListener · 13 setServiceConnectedListener · 14 sendNotify
 */
class XmsBinderApi private constructor(private val remote: IBinder) : XmsApi {

    // Giữ tham chiếu mạnh tới listener để Mi Fitness gọi về được
    private var messageListener: CallbackBinder? = null
    private val serviceListener = object : CallbackBinder(D_SERVICE_LISTENER) {
        override fun handle(index: Int, data: Parcel) = Unit
    }

    private fun call(index: Int, write: (Parcel) -> Unit): Int? {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(D_SERVICE)
            write(data)
            if (!remote.transact(IBinder.FIRST_CALL_TRANSACTION + index, data, reply, 0)) {
                throw XmsException(XmsStatus.REMOTE_ERROR)
            }
            reply.readException()
            if (reply.dataAvail() >= 4) reply.readInt() else null
        } catch (e: XmsException) {
            throw e
        } catch (e: Exception) {
            throw XmsException(XmsStatus.REMOTE_ERROR, "Mi Fitness từ chối lệnh: ${e.message}")
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    private suspend fun <T> await(result: CompletableDeferred<T>, timeoutMs: Long = 15_000): T =
        withTimeoutOrNull(timeoutMs) { result.await() } ?: throw XmsException(XmsStatus.TIMEOUT)

    fun apiLevel(): Int? = try {
        call(0) {}
    } catch (_: XmsException) {
        null
    }

    fun registerServiceListener() {
        try {
            call(13) { it.writeStrongBinder(serviceListener) }
        } catch (_: XmsException) {
        }
    }

    override suspend fun connectedNodes(): List<XmsNode> {
        val r = CompletableDeferred<List<XmsNode>>()
        val cb = object : CallbackBinder(D_NODE_CALLBACK) {
            override fun handle(index: Int, data: Parcel) {
                when (index) {
                    0 -> {
                        lastNodesRaw = rawWords(data)
                        r.complete(readNodes(data))
                    }
                    1 -> r.completeExceptionally(XmsException(readStatus(data)))
                }
            }
        }
        call(4) { it.writeStrongBinder(cb) }
        return await(r).also { keep(cb) }
    }

    override suspend fun checkPermission(nodeId: String, permission: String): Boolean {
        val r = CompletableDeferred<Boolean>()
        val cb = object : CallbackBinder(D_PERMISSION_CHECK_CALLBACK) {
            override fun handle(index: Int, data: Parcel) {
                when (index) {
                    0 -> r.complete(data.readInt() != 0)
                    1 -> r.completeExceptionally(XmsException(readStatus(data)))
                }
            }
        }
        call(1) {
            it.writeString(nodeId)
            writePermission(it, permission)
            it.writeStrongBinder(cb)
        }
        return await(r).also { keep(cb) }
    }

    override suspend fun requestPermission(nodeId: String, permissions: List<String>): List<String> {
        val r = CompletableDeferred<List<String>>()
        val cb = object : CallbackBinder(D_PERMISSION_CALLBACK) {
            override fun handle(index: Int, data: Parcel) {
                when (index) {
                    0 -> r.complete(readPermissions(data))
                    1 -> r.completeExceptionally(XmsException(readStatus(data)))
                }
            }
        }
        call(3) {
            it.writeString(nodeId)
            it.writeInt(permissions.size)
            permissions.forEach { p -> writePermission(it, p) }
            it.writeStrongBinder(cb)
        }
        // Người dùng phải bấm đồng ý trong Mi Fitness → chờ lâu hơn
        return await(r, 90_000).also { keep(cb) }
    }

    override suspend fun isWearAppInstalled(nodeId: String): Boolean {
        val r = CompletableDeferred<Boolean>()
        val cb = object : CallbackBinder(D_APP_INSTALLED_CALLBACK) {
            override fun handle(index: Int, data: Parcel) {
                when (index) {
                    0 -> r.complete(data.readInt() != 0)
                    1 -> r.completeExceptionally(XmsException(readStatus(data)))
                }
            }
        }
        call(5) {
            it.writeString(nodeId)
            it.writeStrongBinder(cb)
        }
        return await(r).also { keep(cb) }
    }

    override suspend fun launchWearApp(nodeId: String, uri: String): Int {
        val r = CompletableDeferred<Int>()
        val cb = object : CallbackBinder(D_APP_LAUNCHED_CALLBACK) {
            override fun handle(index: Int, data: Parcel) {
                if (index == 0) r.complete(readStatus(data))
            }
        }
        call(6) {
            it.writeString(nodeId)
            it.writeString(uri)
            it.writeStrongBinder(cb)
        }
        return await(r).also { keep(cb) }
    }

    override suspend fun sendMessage(nodeId: String, data: ByteArray): Int {
        val r = CompletableDeferred<Int>()
        val cb = messageCallback(r)
        call(10) {
            it.writeString(nodeId)
            it.writeByteArray(data)
            it.writeStrongBinder(cb)
        }
        return await(r).also { keep(cb) }
    }

    override suspend fun addListener(nodeId: String, onMessage: (ByteArray) -> Unit): Int {
        val listener = object : CallbackBinder(D_MESSAGE_LISTENER) {
            override fun handle(index: Int, data: Parcel) {
                if (index != 0) return
                data.readString() // id của vòng tay
                data.createByteArray()?.let(onMessage)
            }
        }
        messageListener = listener
        val r = CompletableDeferred<Int>()
        val cb = messageCallback(r)
        call(11) {
            it.writeString(nodeId)
            it.writeStrongBinder(listener)
            it.writeStrongBinder(cb)
        }
        return await(r).also { keep(cb) }
    }

    override suspend fun removeListener(nodeId: String): Int {
        val r = CompletableDeferred<Int>()
        val cb = messageCallback(r)
        call(12) {
            it.writeString(nodeId)
            it.writeStrongBinder(cb)
        }
        return await(r, 5_000).also {
            keep(cb)
            messageListener = null
        }
    }

    // Dữ liệu thô Mi Fitness gửi về ở lần hỏi vòng tay gần nhất (để chẩn đoán khi danh sách rỗng)
    @Volatile
    private var lastNodesRaw: String? = null

    override fun diagnostics(): List<String> = listOf(
        "Mức API dịch vụ: ${apiLevel() ?: "?"}",
        "Dữ liệu vòng tay thô: ${lastNodesRaw ?: "(chưa có)"}",
    )

    override fun close() {
        messageListener = null
    }

    private fun messageCallback(r: CompletableDeferred<Int>) = object : CallbackBinder(D_MESSAGE_CALLBACK) {
        override fun handle(index: Int, data: Parcel) {
            if (index == 0) r.complete(readStatus(data))
        }
    }

    /** Callback cần sống tới khi Mi Fitness gọi xong; giữ vài cái gần nhất là đủ. */
    private val recent = ArrayDeque<Binder>()
    private fun keep(b: Binder) = synchronized(recent) {
        recent.addLast(b)
        while (recent.size > 16) recent.removeFirst()
    }

    /** Stub Binder viết tay cho các interface callback của AIDL. */
    private abstract class CallbackBinder(private val descriptor: String) : Binder() {
        init {
            attachInterface(null, descriptor)
        }

        abstract fun handle(index: Int, data: Parcel)

        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            if (code == INTERFACE_TRANSACTION) {
                reply?.writeString(descriptor)
                return true
            }
            if (code < FIRST_CALL_TRANSACTION || code > LAST_CALL_TRANSACTION) {
                return super.onTransact(code, data, reply, flags)
            }
            data.enforceInterface(descriptor)
            try {
                handle(code - FIRST_CALL_TRANSACTION, data)
            } catch (_: Exception) {
            }
            reply?.writeNoException()
            return true
        }
    }

    companion object {
        const val ACTION = "com.xiaomi.wearable.XMS_WEARABLE_SERVICE"

        /** 小米运动健康 (bản Trung Quốc) trước, rồi Mi Fitness quốc tế. */
        val PACKAGES = listOf("com.mi.health", "com.xiaomi.wearable")

        private const val D_SERVICE = "com.xiaomi.xms.wearable.IWearableInterface"
        private const val D_SERVICE_LISTENER = "com.xiaomi.xms.wearable.IServiceConnectedListener"
        private const val D_NODE_CALLBACK = "com.xiaomi.xms.wearable.node.INodeCallback"
        private const val D_APP_INSTALLED_CALLBACK = "com.xiaomi.xms.wearable.node.IWearAppInstalledCallback"
        private const val D_APP_LAUNCHED_CALLBACK = "com.xiaomi.xms.wearable.node.IWearAppLaunchedCallback"
        private const val D_PERMISSION_CHECK_CALLBACK = "com.xiaomi.xms.wearable.auth.IPermissionCheckCallback"
        private const val D_PERMISSION_CALLBACK = "com.xiaomi.xms.wearable.auth.IPermissionCallback"
        private const val D_MESSAGE_CALLBACK = "com.xiaomi.xms.wearable.message.IMessageCallback"
        private const val D_MESSAGE_LISTENER = "com.xiaomi.xms.wearable.message.IMessageListener"

        // Parcelable "in": cờ có mặt (int 1) rồi tới nội dung writeToParcel
        private fun writePermission(p: Parcel, name: String) {
            p.writeInt(1)
            p.writeString(name)
        }

        private fun readStatus(p: Parcel): Int = if (p.readInt() != 0) p.readInt() else XmsStatus.REMOTE_ERROR

        /** Các từ 32-bit còn lại trong Parcel (tối đa 48), không làm đổi vị trí đọc. */
        private fun rawWords(p: Parcel): String {
            val start = p.dataPosition()
            val total = p.dataAvail()
            val words = ArrayList<String>()
            while (p.dataAvail() >= 4 && words.size < 48) words += "%08x".format(p.readInt())
            p.setDataPosition(start)
            return "${total}B " + words.joinToString(" ")
        }

        private fun readNodes(p: Parcel): List<XmsNode> {
            val n = p.readInt()
            if (n <= 0) return emptyList()
            return (0 until n).mapNotNull {
                if (p.readInt() == 0) null else XmsNode(p.readString() ?: "", p.readString())
            }.filter { it.id.isNotEmpty() }
        }

        private fun readPermissions(p: Parcel): List<String> {
            val n = p.readInt()
            if (n <= 0) return emptyList()
            return (0 until n).mapNotNull { if (p.readInt() == 0) null else p.readString() }
        }

        fun serviceIntent(context: Context): Intent? = PACKAGES.firstNotNullOfOrNull { pkg ->
            val i = Intent(ACTION).setPackage(pkg)
            if (context.packageManager.resolveService(i, 0) != null) i else null
        }

        /**
         * Bind dịch vụ Mi Fitness. Trả null nếu không có Mi Fitness hoặc bind không được trong 10 giây.
         * [onLost] được gọi khi Mi Fitness bị tắt / khởi động lại.
         */
        suspend fun open(context: Context, onLost: () -> Unit): XmsApi? {
            val app = context.applicationContext
            val intent = serviceIntent(app) ?: return null
            var conn: ServiceConnection? = null
            val api = withTimeoutOrNull(10_000) {
                suspendCancellableCoroutine<XmsBinderApi?> { cont ->
                    val c = object : ServiceConnection {
                        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                            val api = service?.let { XmsBinderApi(it) }
                            api?.registerServiceListener()
                            if (cont.isActive) cont.resume(api)
                        }

                        override fun onServiceDisconnected(name: ComponentName?) {
                            onLost()
                        }

                        override fun onBindingDied(name: ComponentName?) {
                            onLost()
                        }
                    }
                    conn = c
                    val ok = try {
                        app.bindService(intent, c, Context.BIND_AUTO_CREATE)
                    } catch (_: SecurityException) {
                        false
                    }
                    if (!ok && cont.isActive) cont.resume(null)
                }
            }
            val c = conn
            if (api == null) {
                c?.let {
                    try {
                        app.unbindService(it)
                    } catch (_: Exception) {
                    }
                }
                return null
            }
            return UnbindingApi(api, app, c)
        }
    }

    /** Bọc để close() còn unbind dịch vụ. */
    private class UnbindingApi(
        private val inner: XmsBinderApi,
        private val context: Context,
        private val conn: ServiceConnection?,
    ) : XmsApi by inner {
        override fun close() {
            inner.close()
            conn?.let {
                try {
                    context.unbindService(it)
                } catch (_: Exception) {
                }
            }
        }
    }
}
