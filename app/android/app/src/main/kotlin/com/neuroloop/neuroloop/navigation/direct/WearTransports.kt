package com.neuroloop.neuroloop.navigation.direct

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.os.Build
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

/**
 * Bluetooth Classic SPP (RFCOMM) — cách Gadgetbridge nói chuyện với Mi Band 9.
 * Dùng thiết bị đã ghép đôi sẵn (Mi Fitness đã ghép), không cần quét.
 */
@SuppressLint("MissingPermission")
class SppTransport(private val device: BluetoothDevice) : WearTransport {
    override val kind = KIND
    override val needsVersionProbe = true

    @Volatile
    private var socket: BluetoothSocket? = null
    private var output: OutputStream? = null

    @Volatile
    private var closed = false

    override suspend fun open(onBytes: (ByteArray) -> Unit, onClosed: (Throwable?) -> Unit) = withContext(Dispatchers.IO) {
        val s = connectSocket()
        socket = s
        output = s.outputStream
        val input = s.inputStream
        Thread({ readLoop(input, onBytes, onClosed) }, "neuroloop-spp").apply { isDaemon = true }.start()
    }

    private fun connectSocket(): BluetoothSocket {
        val attempts = listOf<() -> BluetoothSocket>(
            { device.createRfcommSocketToServiceRecord(SPP_UUID) },
            { device.createInsecureRfcommSocketToServiceRecord(SPP_UUID) },
            { rfcommChannel(5) },
            { rfcommChannel(1) },
        )
        var last: Exception? = null
        for (make in attempts) {
            if (closed) break
            val s = try {
                make()
            } catch (e: Exception) {
                last = e
                continue
            }
            try {
                s.connect()
                return s
            } catch (e: IOException) {
                last = e
                try {
                    s.close()
                } catch (_: IOException) {
                }
            }
        }
        throw IOException("Không mở được SPP tới vòng tay", last)
    }

    /** Kênh RFCOMM cố định (API ẩn) — dự phòng khi vòng tay không quảng bá UUID SPP. */
    private fun rfcommChannel(channel: Int): BluetoothSocket =
        device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
            .invoke(device, channel) as BluetoothSocket

    private fun readLoop(input: InputStream, onBytes: (ByteArray) -> Unit, onClosed: (Throwable?) -> Unit) {
        val buf = ByteArray(4096)
        try {
            while (!closed) {
                val n = input.read(buf)
                if (n < 0) break
                if (n > 0) onBytes(buf.copyOf(n))
            }
            if (!closed) onClosed(null)
        } catch (e: IOException) {
            if (!closed) onClosed(e)
        }
    }

    override suspend fun write(bytes: ByteArray) = withContext(Dispatchers.IO) {
        val out = output ?: throw IOException("Chưa kết nối")
        out.write(bytes)
        out.flush()
    }

    override fun close() {
        closed = true
        try {
            socket?.close()
        } catch (_: IOException) {
        }
    }

    companion object {
        const val KIND = "Bluetooth Classic"
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805f9b34fb")
    }
}

/**
 * BLE: dịch vụ FE95, đặc tính …005E (nhận, notify) và …005F (gửi) — cách AstroBox nối Band 9/10.
 */
@SuppressLint("MissingPermission")
class BleTransport(private val context: Context, private val device: BluetoothDevice) : WearTransport {
    override val kind = KIND
    override val needsVersionProbe = false

    private var gatt: BluetoothGatt? = null
    private var tx: BluetoothGattCharacteristic? = null
    private var mtu = 23
    private val writeLock = Mutex()

    @Volatile
    private var writeDone: CompletableDeferred<Boolean>? = null

    @Volatile
    private var closed = false

    override suspend fun open(onBytes: (ByteArray) -> Unit, onClosed: (Throwable?) -> Unit) {
        val ready = CompletableDeferred<Unit>()
        val callback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    g.discoverServices()
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    val e = IOException("BLE ngắt kết nối (mã $status)")
                    if (!ready.isCompleted) ready.completeExceptionally(e) else if (!closed) onClosed(e)
                    writeDone?.complete(false)
                    g.close()
                }
            }

            override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
                val service = g.getService(SERVICE)
                val rxChar = service?.getCharacteristic(RX)
                tx = service?.getCharacteristic(TX)
                if (rxChar == null || tx == null) {
                    ready.completeExceptionally(IOException("Vòng tay không có dịch vụ BLE FE95/5E/5F"))
                    return
                }
                g.setCharacteristicNotification(rxChar, true)
                if (!g.requestMtu(512)) enableNotify(g, rxChar)
            }

            override fun onMtuChanged(g: BluetoothGatt, newMtu: Int, status: Int) {
                if (status == BluetoothGatt.GATT_SUCCESS) mtu = newMtu
                g.getService(SERVICE)?.getCharacteristic(RX)?.let { enableNotify(g, it) }
            }

            override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) {
                if (status == BluetoothGatt.GATT_SUCCESS) ready.complete(Unit)
                else ready.completeExceptionally(IOException("Không bật được notify (mã $status)"))
            }

            override fun onCharacteristicWrite(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
                writeDone?.complete(status == BluetoothGatt.GATT_SUCCESS)
            }

            @Deprecated("API < 33")
            override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
                @Suppress("DEPRECATION")
                if (c.uuid == RX) c.value?.let { onBytes(it.copyOf()) }
            }

            override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) {
                if (c.uuid == RX) onBytes(value.copyOf())
            }
        }
        gatt = device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
            ?: throw IOException("Không mở được BLE")
        val ok = withTimeoutOrNull(20_000) {
            try {
                ready.await()
                true
            } catch (e: Exception) {
                throw IOException(e.message, e)
            }
        }
        if (ok == null) {
            close()
            throw IOException("BLE: hết thời gian chờ vòng tay")
        }
    }

    @Suppress("DEPRECATION")
    private fun enableNotify(g: BluetoothGatt, rx: BluetoothGattCharacteristic) {
        val d = rx.getDescriptor(CCCD) ?: return
        if (Build.VERSION.SDK_INT >= 33) {
            g.writeDescriptor(d, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
        } else {
            d.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            g.writeDescriptor(d)
        }
    }

    @Suppress("DEPRECATION")
    override suspend fun write(bytes: ByteArray) = writeLock.withLock {
        val g = gatt ?: throw IOException("Chưa kết nối")
        val c = tx ?: throw IOException("Chưa kết nối")
        val chunk = (mtu - 3).coerceAtLeast(20)
        var off = 0
        while (off < bytes.size) {
            val part = bytes.copyOfRange(off, minOf(bytes.size, off + chunk))
            val done = CompletableDeferred<Boolean>().also { writeDone = it }
            val type = BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
            val started = if (Build.VERSION.SDK_INT >= 33) {
                g.writeCharacteristic(c, part, type) == BluetoothGatt.GATT_SUCCESS
            } else {
                c.writeType = type
                c.value = part
                g.writeCharacteristic(c)
            }
            if (!started) throw IOException("BLE từ chối ghi")
            if (withTimeoutOrNull(3_000) { done.await() } != true) throw IOException("BLE ghi lỗi")
            off += part.size
        }
    }

    override fun close() {
        closed = true
        try {
            gatt?.disconnect()
            gatt?.close()
        } catch (_: Exception) {
        }
        gatt = null
    }

    companion object {
        const val KIND = "BLE"
        val SERVICE: UUID = UUID.fromString("0000fe95-0000-1000-8000-00805f9b34fb")
        val RX: UUID = UUID.fromString("0000005e-0000-1000-8000-00805f9b34fb")
        val TX: UUID = UUID.fromString("0000005f-0000-1000-8000-00805f9b34fb")
        val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }
}
