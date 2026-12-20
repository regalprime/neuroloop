package com.neuroloop.neuroloop.navigation.map

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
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
        if (MapSessionRepository.isRunning) return // dịch vụ đang giữ kết nối riêng
        link?.close()
        link = BandLinkFactory.create(context.applicationContext).also { l ->
            l.connect { state, detail -> MapSessionRepository.link(state, detail) }
        }
    }

    fun launchWearApp() {
        link?.launchWearApp()
    }
}
