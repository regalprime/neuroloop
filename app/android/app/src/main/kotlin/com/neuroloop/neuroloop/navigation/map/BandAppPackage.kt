package com.neuroloop.neuroloop.navigation.map

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.neuroloop.neuroloop.navigation.direct.DirectBandConfig
import com.neuroloop.neuroloop.navigation.direct.DirectBandLink
import com.neuroloop.neuroloop.navigation.direct.InstallOutcome
import com.neuroloop.neuroloop.navigation.mifit.MiFitnessControl
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.IOException

/** FileProvider riêng để không đụng FileProvider của plugin Flutter khác khi gộp manifest. */
class BandFileProvider : FileProvider()

/**
 * File `.rpk` của app bản đồ trên vòng tay, đóng gói sẵn trong APK (assets/band/neuroloop-map.rpk).
 *
 * Cách cài phổ biến trong cộng đồng Mi Band 9: dùng AstroBox (mã nguồn mở) — đăng nhập tài khoản Xiaomi
 * để lấy auth key, kết nối vòng tay rồi cài file .rpk. App chỉ cần đưa file cho AstroBox.
 */
object BandAppPackage {

    private const val ASSET = "band/neuroloop-map.rpk"

    fun isBundled(context: Context): Boolean = try {
        context.assets.open(ASSET).close()
        true
    } catch (_: IOException) {
        false
    }

    fun readBundled(context: Context): ByteArray? = try {
        context.assets.open(ASSET).use { it.readBytes() }
    } catch (_: IOException) {
        null
    }

    /** Tên file có kèm tên gói để khỏi nhầm bản dev / prod. */
    fun fileName(context: Context) = "${context.packageName}.neuroloop-map.rpk"

    /**
     * Lưu vào thư mục Download/NeuroLoop để AstroBox trên Android chọn được.
     * @return đường dẫn hiển thị, hoặc null nếu không lưu được (Android < 10: dùng [share]).
     */
    fun saveToDownloads(context: Context): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val name = fileName(context)
        val resolver = context.contentResolver
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val relative = Environment.DIRECTORY_DOWNLOADS + "/NeuroLoop"

        // Xoá bản cũ do chính app tạo để không sinh "(1)", "(2)"…
        try {
            resolver.delete(
                collection,
                "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
                arrayOf(name, "$relative%"),
            )
        } catch (_: Exception) {
        }

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
            put(MediaStore.MediaColumns.RELATIVE_PATH, relative)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values) ?: return null
        return try {
            resolver.openOutputStream(uri)?.use { out ->
                context.assets.open(ASSET).use { it.copyTo(out) }
            } ?: return null
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "$relative/$name"
        } catch (_: Exception) {
            resolver.delete(uri, null, null)
            null
        }
    }

    /** Chia sẻ file .rpk (chọn AstroBox, Drive, Telegram… để chuyển sang máy tính). */
    fun share(activity: Activity): Boolean {
        return try {
            val dir = File(activity.cacheDir, "band").apply { mkdirs() }
            val file = File(dir, fileName(activity))
            activity.assets.open(ASSET).use { input -> file.outputStream().use { input.copyTo(it) } }
            val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.navigation.fileprovider", file)
            val send = Intent(Intent.ACTION_SEND)
                .setType("application/octet-stream")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .putExtra(Intent.EXTRA_SUBJECT, file.name)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            activity.startActivity(Intent.createChooser(send, "Gửi file .rpk tới AstroBox"))
            true
        } catch (_: Exception) {
            false
        }
    }
}

/**
 * Kiểm tra vòng tay khi đang mở tab (không chạy phiên bản đồ): đã kết nối chưa, đã cài app chưa.
 * Kết quả ghi vào [MapSessionRepository.link].
 */
object BandLinkMonitor {

    private var link: BandLink? = null

    fun check(context: Context) {
        if (installing) return // đang cài bằng kết nối thẳng tạm thời
        if (MapSessionRepository.isRunning) return // dịch vụ đang giữ kết nối riêng
        link?.close()
        link = BandLinks.create(context.applicationContext).also { l ->
            // Chưa dẫn đường mà app vòng tay đã mở → trả lời để vòng tay không đứng chờ mãi
            l.setOnMessage { text ->
                if (MapSessionRepository.isRunning) return@setOnMessage
                // Thẻ Mi Band trên điện thoại hiện đúng app vòng tay đang mở hay đã đóng
                when (BandProtocol.parse(text)) {
                    BandProtocol.Incoming.Hello -> MapSessionRepository.bandAppOpen(true)
                    BandProtocol.Incoming.Bye, BandProtocol.Incoming.Stop -> MapSessionRepository.bandAppOpen(false)
                    else -> Unit
                }
                val reply = BandProtocol.idleReply(text) ?: return@setOnMessage
                idleScope.launch { l.send(reply) }
            }
            val app = context.applicationContext
            l.connect { state, detail ->
                // Mi Fitness quốc tế không cho app chưa được Xiaomi duyệt gửi tin (trả danh sách vòng tay rỗng):
                // đã có auth key thì nhớ lại và chuyển sang nối thẳng.
                if (LinkRoute.shouldFallBackToDirect(state, DirectBandConfig.isConfigured(app), viaMiFitness = l !is DirectBandLink)) {
                    DirectBandConfig.setMiFitnessBlocked(app, true)
                    MapSessionRepository.link(BandLinkState.CONNECTING, "Mi Fitness không cho kết nối — chuyển sang nối thẳng…", l.trace)
                    main.post { if (link === l) check(app) }
                } else {
                    MapSessionRepository.link(state, detail, l.trace)
                }
            }
        }
    }

    private val idleScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    @Volatile
    private var installing = false

    /** Nhả kết nối (kết nối thẳng giữ vòng tay độc quyền — dịch vụ bản đồ cần nó). */
    fun release() {
        if (installing) return
        link?.close()
        link = null
    }

    fun launchWearApp() {
        link?.launchWearApp()
    }

    /**
     * Cài app bản đồ (file .rpk đóng gói sẵn) bằng một phiên kết nối thẳng TẠM THỜI.
     * Chỉ lúc này Mi Fitness mới phải tạm tắt; cài xong nhả vòng tay để Mi Fitness nối lại.
     */
    suspend fun installBandApp(
        context: Context,
        onStatus: (String) -> Unit,
        onProgress: (Int) -> Unit,
    ): InstallOutcome {
        val rpk = BandAppPackage.readBundled(context) ?: return InstallOutcome.Failed("APK không kèm file .rpk")
        if (!DirectBandConfig.isConfigured(context)) return InstallOutcome.Failed("Chưa có auth key — chọn file log trước")
        MiFitnessControl.tryStopBackground(context)
        installing = true
        link?.close()
        link = null
        val direct = DirectBandLink(context.applicationContext)
        return try {
            val reached = CompletableDeferred<Pair<BandLinkState, String?>>()
            direct.connect { state, detail ->
                onStatus(detail ?: state.label)
                if (state != BandLinkState.CONNECTING) reached.complete(state to detail)
            }
            val (state, detail) = withTimeoutOrNull(120_000) { reached.await() }
                ?: return InstallOutcome.Failed("Không nối được vòng tay (hết thời gian)")
            if (state != BandLinkState.READY && state != BandLinkState.APP_NOT_INSTALLED) {
                return InstallOutcome.Failed(detail ?: state.label, bandBusy = state == BandLinkState.BAND_BUSY)
            }
            onStatus("Đang cài app bản đồ lên vòng tay…")
            direct.installApp(rpk, onProgress)
        } finally {
            direct.close()
            installing = false
        }
    }
}

/**
 * Chọn kênh tới vòng tay:
 * - mặc định: qua Mi Fitness (SDK chính thức nếu có file AAR, không thì tự gọi dịch vụ XMS) — không cần tắt Mi Fitness;
 * - kết nối thẳng: chỉ khi người dùng bật "Nối thẳng khi dẫn đường" (Mi Fitness phải tắt).
 */
object BandLinks {
    fun create(context: Context): BandLink =
        if (DirectBandConfig.effectiveDirect(context)) {
            DirectBandLink(context.applicationContext)
        } else {
            BandLinkFactory.create(context.applicationContext)
        }
}
