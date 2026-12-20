package com.neuroloop.neuroloop.navigation.map

import android.content.Context
import com.xiaomi.xms.wearable.Wearable
import com.xiaomi.xms.wearable.auth.Permission
import com.xiaomi.xms.wearable.message.OnMessageReceivedListener
import com.xiaomi.xms.wearable.service.OnServiceConnectionListener
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** Bản thật: dùng SDK xms-wearable 1.4 của Xiaomi, tin nhắn đi qua Mi Fitness. */
object BandLinkFactory {
    fun create(context: Context): BandLink = XmsBandLink(context.applicationContext)
}

private class XmsBandLink(private val context: Context) : BandLink {

    override val sdkAvailable = true

    private val nodeApi = Wearable.getNodeApi(context)
    private val authApi = Wearable.getAuthApi(context)
    private val messageApi = Wearable.getMessageApi(context)
    private val serviceApi = Wearable.getServiceApi(context)

    @Volatile private var nodeId: String? = null
    @Volatile private var handler: ((String) -> Unit)? = null
    private var onState: ((BandLinkState, String?) -> Unit)? = null

    private val listener = OnMessageReceivedListener { _, payload ->
        val text = try {
            String(payload, Charsets.UTF_8)
        } catch (_: Throwable) {
            return@OnMessageReceivedListener
        }
        handler?.invoke(text)
    }

    private val connection = object : OnServiceConnectionListener {
        override fun onServiceConnected() {
            findNode()
        }

        override fun onServiceDisconnected() {
            onState?.invoke(BandLinkState.CONNECTING, "Mi Fitness ngắt kết nối")
        }
    }

    override fun connect(onState: (BandLinkState, String?) -> Unit) {
        this.onState = onState
        onState(BandLinkState.CONNECTING, null)
        try {
            serviceApi.registerServiceConnectionListener(connection)
        } catch (_: Throwable) {
        }
        findNode()
    }

    private fun findNode() {
        try {
            nodeApi.getConnectedNodes()
                .addOnSuccessListener { nodes ->
                    val id = nodes?.firstOrNull()?.id
                    if (id.isNullOrBlank()) {
                        onState?.invoke(BandLinkState.NO_DEVICE, null)
                    } else {
                        nodeId = id
                        checkPermission(id)
                    }
                }
                .addOnFailureListener { e -> onState?.invoke(BandLinkState.ERROR, e.message) }
        } catch (t: Throwable) {
            onState?.invoke(BandLinkState.ERROR, t.message)
        }
    }

    private fun checkPermission(id: String) {
        authApi.checkPermission(id, Permission.DEVICE_MANAGER)
            .addOnSuccessListener { granted ->
                if (granted == true) {
                    checkInstalled(id)
                } else {
                    authApi.requestPermission(id, Permission.DEVICE_MANAGER)
                        .addOnSuccessListener { result ->
                            if (result != null && result.isNotEmpty()) checkInstalled(id)
                            else onState?.invoke(BandLinkState.NEED_PERMISSION, null)
                        }
                        .addOnFailureListener { e -> onState?.invoke(BandLinkState.NEED_PERMISSION, e.message) }
                }
            }
            .addOnFailureListener { e -> onState?.invoke(BandLinkState.ERROR, e.message) }
    }

    private fun checkInstalled(id: String) {
        nodeApi.isWearAppInstalled(id)
            .addOnSuccessListener { installed ->
                if (installed == true) {
                    try {
                        messageApi.removeListener(id)
                    } catch (_: Throwable) {
                    }
                    messageApi.addListener(id, listener)
                        .addOnFailureListener { e -> onState?.invoke(BandLinkState.ERROR, e.message) }
                    onState?.invoke(BandLinkState.READY, null)
                } else {
                    onState?.invoke(BandLinkState.APP_NOT_INSTALLED, null)
                }
            }
            .addOnFailureListener { e -> onState?.invoke(BandLinkState.ERROR, e.message) }
    }

    override fun setOnMessage(handler: (String) -> Unit) {
        this.handler = handler
    }

    override suspend fun send(text: String): Boolean {
        val id = nodeId ?: return false
        val bytes = text.toByteArray(Charsets.UTF_8)
        return withTimeoutOrNull(6_000) {
            suspendCancellableCoroutine { cont ->
                try {
                    messageApi.sendMessage(id, bytes)
                        .addOnSuccessListener { if (cont.isActive) cont.resume(true) }
                        .addOnFailureListener { if (cont.isActive) cont.resume(false) }
                } catch (_: Throwable) {
                    if (cont.isActive) cont.resume(false)
                }
            }
        } ?: false
    }

    override fun launchWearApp() {
        val id = nodeId ?: return
        try {
            nodeApi.launchWearApp(id, "pages/index")
        } catch (_: Throwable) {
        }
    }

    override fun close() {
        nodeId?.let {
            try {
                messageApi.removeListener(it)
            } catch (_: Throwable) {
            }
        }
        try {
            serviceApi.unregisterServiceConnectionListener(connection)
        } catch (_: Throwable) {
        }
        handler = null
        onState = null
    }
}
