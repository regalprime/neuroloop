package com.neuroloop.neuroloop.navigation.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Ô nền bản đồ tối, không nhãn chữ: CARTO "dark_nolabels" (dữ liệu © OpenStreetMap, kiểu © CARTO).
 * Miễn phí cho dùng cá nhân, phi thương mại. Cache trên đĩa 14 ngày, tối đa ~60 MB,
 * nên đi lại tuyến quen gần như không tốn mạng.
 */
class TileCache(context: Context) {

    private val dir = File(context.cacheDir, "band_map_tiles").apply { mkdirs() }
    private val memory = LruCache<String, Bitmap>(40)
    private val failed = HashMap<String, Long>()

    fun cached(z: Int, x: Int, y: Int): Bitmap? {
        val key = key(z, x, y)
        memory.get(key)?.let { return it }
        val file = File(dir, "$key.png")
        if (!file.exists()) return null
        return BitmapFactory.decodeFile(file.path)?.also { memory.put(key, it) }
    }

    /** Tải các ô còn thiếu. Gọi mạng — chạy trên luồng IO. */
    fun ensure(tiles: Collection<Triple<Int, Int, Int>>) {
        for ((z, x, y) in tiles) {
            val key = key(z, x, y)
            val file = File(dir, "$key.png")
            val fresh = file.exists() && System.currentTimeMillis() - file.lastModified() < MAX_AGE_MS
            if (fresh) continue
            val lastFail = failed[key]
            if (lastFail != null && System.currentTimeMillis() - lastFail < 60_000) continue
            if (!download(z, x, y, file)) failed[key] = System.currentTimeMillis() else memory.remove(key)
        }
        trim()
    }

    private fun download(z: Int, x: Int, y: Int, file: File): Boolean {
        val max = 1 shl z
        val wx = ((x % max) + max) % max
        if (y !in 0 until max) return false
        val sub = "abcd"[(wx + y) % 4]
        val url = URL("https://$sub.basemaps.cartocdn.com/dark_nolabels/$z/$wx/$y.png")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("User-Agent", OsrmClient.USER_AGENT)
        }
        return try {
            if (conn.responseCode !in 200..299) return false
            val tmp = File(dir, "${file.name}.tmp")
            conn.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it) } }
            tmp.renameTo(file)
        } catch (_: Exception) {
            false
        } finally {
            conn.disconnect()
        }
    }

    private fun trim() {
        val files = dir.listFiles() ?: return
        var total = files.sumOf { it.length() }
        if (total <= MAX_BYTES) return
        for (f in files.sortedBy { it.lastModified() }) {
            total -= f.length()
            f.delete()
            if (total <= MAX_BYTES * 3 / 4) break
        }
    }

    private fun key(z: Int, x: Int, y: Int) = "${z}_${x}_$y"

    private companion object {
        const val MAX_AGE_MS = 14L * 24 * 3600 * 1000
        const val MAX_BYTES = 60L * 1024 * 1024
    }
}
