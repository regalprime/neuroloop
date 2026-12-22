package com.neuroloop.neuroloop.navigation.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Ô nền bản đồ CARTO (dữ liệu © OpenStreetMap, kiểu © CARTO): Voyager sáng giống Google Maps,
 * Dark Matter cho chế độ tối; có/không nhãn tên đường; @2x cho màn hình điện thoại.
 * Miễn phí cho dùng cá nhân, phi thương mại. Cache trên đĩa 14 ngày, tối đa ~80 MB,
 * nên đi lại tuyến quen gần như không tốn mạng.
 */
class TileCache(context: Context) {

    private val root = File(context.cacheDir, "band_map_tiles").apply {
        mkdirs()
        listFiles { f -> f.isFile }?.forEach { it.delete() } // ô kiểu cũ (nền tối xám) nằm thẳng ở thư mục gốc
    }
    /** Bộ nhớ đệm theo dung lượng: ô @2x nặng ~1 MB. */
    private val memory = object : LruCache<String, Bitmap>(MEMORY_BYTES) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val failed = java.util.concurrent.ConcurrentHashMap<String, Long>()

    fun cached(style: TileStyle, z: Int, x: Int, y: Int): Bitmap? {
        val key = key(style, z, x, y)
        memory.get(key)?.let { return it }
        val file = file(style, z, x, y)
        if (!file.exists()) return null
        return BitmapFactory.decodeFile(file.path)?.also { memory.put(key, it) }
    }

    /** Hàm lấy ô cho [NavMapRenderer.Frame.tile]. */
    fun provider(style: TileStyle): (Int, Int, Int) -> Bitmap? = { z, x, y -> cached(style, z, x, y) }

    /** Tải các ô còn thiếu. Gọi mạng — chạy trên luồng IO. */
    fun ensure(style: TileStyle, tiles: Collection<Triple<Int, Int, Int>>) {
        for ((z, x, y) in tiles) {
            val key = key(style, z, x, y)
            val file = file(style, z, x, y)
            val fresh = file.exists() && System.currentTimeMillis() - file.lastModified() < MAX_AGE_MS
            if (fresh) continue
            val lastFail = failed[key]
            if (lastFail != null && System.currentTimeMillis() - lastFail < 60_000) continue
            if (!download(style, z, x, y, file)) failed[key] = System.currentTimeMillis() else memory.remove(key)
        }
        trim()
    }

    private fun download(style: TileStyle, z: Int, x: Int, y: Int, file: File): Boolean {
        val max = 1 shl z
        val wx = ((x % max) + max) % max
        if (y !in 0 until max) return false
        val sub = "abcd"[(wx + y) % 4]
        val suffix = if (style.retina) "@2x" else ""
        val url = URL("https://$sub.basemaps.cartocdn.com/${style.path}/$z/$wx/$y$suffix.png")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("User-Agent", OsrmClient.USER_AGENT)
        }
        return try {
            if (conn.responseCode !in 200..299) return false
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, "${file.name}.tmp")
            conn.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it) } }
            tmp.renameTo(file)
        } catch (_: Exception) {
            false
        } finally {
            conn.disconnect()
        }
    }

    private fun trim() {
        val files = root.walkTopDown().filter { it.isFile }.toList()
        var total = files.sumOf { it.length() }
        if (total <= MAX_BYTES) return
        for (f in files.sortedBy { it.lastModified() }) {
            total -= f.length()
            f.delete()
            if (total <= MAX_BYTES * 3 / 4) break
        }
    }

    private fun file(style: TileStyle, z: Int, x: Int, y: Int) = File(File(root, style.cacheKey), "${z}_${x}_$y.png")

    private fun key(style: TileStyle, z: Int, x: Int, y: Int) = "${style.cacheKey}/${z}_${x}_$y"

    private companion object {
        const val MAX_AGE_MS = 14L * 24 * 3600 * 1000
        const val MAX_BYTES = 80L * 1024 * 1024
        const val MEMORY_BYTES = 24 * 1024 * 1024
    }
}
