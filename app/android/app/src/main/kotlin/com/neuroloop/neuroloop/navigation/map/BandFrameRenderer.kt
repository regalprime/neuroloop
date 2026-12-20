package com.neuroloop.neuroloop.navigation.map

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.neuroloop.neuroloop.navigation.Maneuver
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Vẽ toàn bộ màn hình Mi Band 9 (192×490) trên điện thoại:
 *  - Bảng trên: mũi tên rẽ, khoảng cách, chỉ dẫn (chữ tiếng Việt do Android vẽ).
 *  - Giữa: bản đồ xoay theo hướng đi, tuyến màu xanh, vị trí là mũi tên trắng.
 *  - Dưới: quãng đường còn lại · giờ đến.
 * Vòng tay không có canvas nên chỉ việc hiển thị ảnh này.
 */
class BandFrameRenderer {

    data class Frame(
        val position: LatLng,
        val bearing: Double,
        val zoom: Int,
        /** Phần tuyến còn lại, bắt đầu từ vị trí hiện tại. */
        val routeAhead: List<LatLng>,
        val nextManeuverPoint: LatLng?,
        val destination: LatLng?,
        /** Điểm dừng còn lại của lộ trình Google Maps. */
        val stops: List<LatLng> = emptyList(),
        val maneuver: Maneuver,
        val distanceText: String,
        val instruction: String,
        val footer: String,
        val tile: ((z: Int, x: Int, y: Int) -> Bitmap?)?,
        val message: String? = null,
    )

    private val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
    private val canvas = Canvas(bitmap)

    private val tilePaint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
        // Ô CARTO tối khá mờ → tăng sáng để đường phố nổi trên màn AMOLED
        colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setScale(2.6f, 2.6f, 2.6f, 1f) })
    }
    private val routeOutline = strokePaint(0xFF000000.toInt(), 13f)
    private val routePaint = strokePaint(0xFF00E5FF.toInt(), 8f)
    private val arrowStroke = strokePaint(0xFFFFFFFF.toInt(), 8f)
    private val fillWhite = fillPaint(0xFFFFFFFF.toInt())
    private val fillBlack = fillPaint(0xFF000000.toInt())
    private val fillOrange = fillPaint(0xFFFF9800.toInt())
    private val fillRed = fillPaint(0xFFF44336.toInt())
    private val fillYellow = fillPaint(0xFFFFD54F.toInt())
    private val distancePaint = textPaint(0xFFFFFFFF.toInt(), 34f, bold = true)
    private val instructionPaint = textPaint(0xFFD0D0D0.toInt(), 19f, bold = false)
    private val footerPaint = textPaint(0xFFA6A6A6.toInt(), 16f, bold = false).apply { textAlign = Paint.Align.CENTER }
    private val attributionPaint = textPaint(0xFF808080.toInt(), 9f, bold = false).apply { textAlign = Paint.Align.RIGHT }
    private val messagePaint = textPaint(0xFFFFFFFF.toInt(), 20f, bold = false).apply { textAlign = Paint.Align.CENTER }

    /** @return ảnh ARGB 192×490 (dùng lại một bitmap — sao chép nếu cần giữ lâu). */
    fun render(frame: Frame): Bitmap {
        canvas.drawColor(0xFF000000.toInt())
        drawMap(frame)
        drawPanel(frame)
        drawFooter(frame)
        frame.message?.let { drawMessage(it) }
        return bitmap
    }

    fun encodePng(frame: Frame): ByteArray {
        val bmp = render(frame)
        val pixels = IntArray(WIDTH * HEIGHT)
        bmp.getPixels(pixels, 0, WIDTH, 0, 0, WIDTH, HEIGHT)
        return IndexedPng.encode(pixels, WIDTH, HEIGHT)
    }

    // ---------------------------------------------------------------- map

    private fun drawMap(f: Frame) {
        canvas.save()
        canvas.clipRect(0f, MAP_TOP.toFloat(), WIDTH.toFloat(), MAP_BOTTOM.toFloat())
        canvas.drawColor(0xFF0A0A0A.toInt())
        canvas.translate(ME_X, ME_Y)
        canvas.rotate(-f.bearing.toFloat())

        val (px, py) = Geo.worldPx(f.position, f.zoom)
        val tile = f.tile
        if (tile != null) {
            for ((z, x, y) in tilesFor(f.position, f.zoom)) {
                val bmp = tile(z, x, y) ?: continue
                canvas.drawBitmap(bmp, (x * Geo.TILE_SIZE - px).toFloat(), (y * Geo.TILE_SIZE - py).toFloat(), tilePaint)
            }
        }

        if (f.routeAhead.size >= 2) {
            val path = Path()
            f.routeAhead.forEachIndexed { i, p ->
                val (wx, wy) = Geo.worldPx(p, f.zoom)
                val x = (wx - px).toFloat()
                val y = (wy - py).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            canvas.drawPath(path, routeOutline)
            canvas.drawPath(path, routePaint)
        }

        f.nextManeuverPoint?.let { p ->
            val (wx, wy) = Geo.worldPx(p, f.zoom)
            canvas.drawCircle((wx - px).toFloat(), (wy - py).toFloat(), 7f, fillBlack)
            canvas.drawCircle((wx - px).toFloat(), (wy - py).toFloat(), 5f, fillWhite)
        }
        for (p in f.stops) {
            val (wx, wy) = Geo.worldPx(p, f.zoom)
            canvas.drawCircle((wx - px).toFloat(), (wy - py).toFloat(), 8f, fillBlack)
            canvas.drawCircle((wx - px).toFloat(), (wy - py).toFloat(), 6f, fillYellow)
        }
        f.destination?.let { p ->
            val (wx, wy) = Geo.worldPx(p, f.zoom)
            canvas.drawCircle((wx - px).toFloat(), (wy - py).toFloat(), 9f, fillBlack)
            canvas.drawCircle((wx - px).toFloat(), (wy - py).toFloat(), 7f, fillRed)
        }
        canvas.restore()

        // Vị trí: mũi tên trắng luôn hướng lên (bản đồ đã xoay theo hướng đi)
        val me = Path().apply {
            moveTo(ME_X, ME_Y - 15)
            lineTo(ME_X + 11, ME_Y + 11)
            lineTo(ME_X, ME_Y + 5)
            lineTo(ME_X - 11, ME_Y + 11)
            close()
        }
        canvas.drawPath(me, strokePaint(0xFF000000.toInt(), 5f))
        canvas.drawPath(me, fillOrange)

        if (f.tile != null) {
            canvas.drawText("© OpenStreetMap © CARTO", WIDTH - 3f, MAP_BOTTOM - 3f, attributionPaint)
        }
    }

    // ---------------------------------------------------------------- panel

    private fun drawPanel(f: Frame) {
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), MAP_TOP.toFloat(), fillBlack)
        drawManeuverIcon(f.maneuver, RectF(6f, 8f, 70f, 72f))

        fitText(f.distanceText, distancePaint, 34f, WIDTH - 82f)
        canvas.drawText(f.distanceText, 78f, 54f, distancePaint)

        val lines = wrap(f.instruction, instructionPaint, WIDTH - 12f, maxLines = 2)
        lines.forEachIndexed { i, line -> canvas.drawText(line, 6f, 98f + i * 23f, instructionPaint) }
    }

    private fun drawFooter(f: Frame) {
        canvas.drawRect(0f, MAP_BOTTOM.toFloat(), WIDTH.toFloat(), HEIGHT.toFloat(), fillBlack)
        canvas.drawText(f.footer, WIDTH / 2f, HEIGHT - 11f, footerPaint)
    }

    private fun drawMessage(text: String) {
        val box = RectF(8f, ME_Y - 150f, WIDTH - 8f, ME_Y - 60f)
        canvas.drawRoundRect(box, 12f, 12f, fillPaint(0xE0000000.toInt()))
        val lines = wrap(text, messagePaint, box.width() - 12f, maxLines = 3)
        val startY = box.centerY() - (lines.size - 1) * 12f + 7f
        lines.forEachIndexed { i, l -> canvas.drawText(l, box.centerX(), startY + i * 24f, messagePaint) }
    }

    /** Vẽ mũi tên rẽ bằng Path (không phụ thuộc font). */
    private fun drawManeuverIcon(m: Maneuver, r: RectF) {
        fun px(x: Float) = r.left + x / 64f * r.width()
        fun py(y: Float) = r.top + y / 64f * r.height()
        fun arrow(vararg pts: Float) {
            val path = Path()
            path.moveTo(px(pts[0]), py(pts[1]))
            var i = 2
            while (i < pts.size) {
                path.lineTo(px(pts[i]), py(pts[i + 1]))
                i += 2
            }
            canvas.drawPath(path, arrowStroke)
            val n = pts.size
            arrowHead(px(pts[n - 4]), py(pts[n - 3]), px(pts[n - 2]), py(pts[n - 1]))
        }

        when (m) {
            Maneuver.LEFT -> arrow(40f, 60f, 40f, 30f, 12f, 30f)
            Maneuver.RIGHT -> arrow(24f, 60f, 24f, 30f, 52f, 30f)
            Maneuver.SLIGHT_LEFT -> arrow(38f, 60f, 38f, 40f, 16f, 14f)
            Maneuver.SLIGHT_RIGHT -> arrow(26f, 60f, 26f, 40f, 48f, 14f)
            Maneuver.SHARP_LEFT -> arrow(40f, 60f, 40f, 16f, 14f, 44f)
            Maneuver.SHARP_RIGHT -> arrow(24f, 60f, 24f, 16f, 50f, 44f)
            Maneuver.U_TURN -> {
                val path = Path().apply {
                    moveTo(px(44f), py(60f))
                    lineTo(px(44f), py(28f))
                    arcTo(RectF(px(20f), py(16f), px(44f), py(40f)), 0f, -180f, false)
                    lineTo(px(20f), py(46f))
                }
                canvas.drawPath(path, arrowStroke)
                arrowHead(px(20f), py(36f), px(20f), py(52f))
            }
            Maneuver.ROUNDABOUT -> {
                canvas.drawCircle(px(32f), py(30f), r.width() * 13f / 64f, arrowStroke)
                arrow(32f, 62f, 32f, 43f)
                arrow(41f, 21f, 54f, 8f)
            }
            Maneuver.ARRIVE -> {
                canvas.drawCircle(px(32f), py(30f), r.width() * 18f / 64f, fillRed)
                canvas.drawCircle(px(32f), py(30f), r.width() * 7f / 64f, fillWhite)
                val stem = Path().apply {
                    moveTo(px(20f), py(40f)); lineTo(px(32f), py(62f)); lineTo(px(44f), py(40f)); close()
                }
                canvas.drawPath(stem, fillRed)
            }
            else -> arrow(32f, 60f, 32f, 10f)
        }
    }

    private fun arrowHead(x0: Float, y0: Float, x1: Float, y1: Float) {
        val angle = atan2((y1 - y0).toDouble(), (x1 - x0).toDouble())
        val size = 15.0
        val spread = Math.toRadians(30.0)
        val path = Path().apply {
            moveTo(x1 + (cos(angle) * 4).toFloat(), y1 + (sin(angle) * 4).toFloat())
            lineTo((x1 - size * cos(angle - spread)).toFloat(), (y1 - size * sin(angle - spread)).toFloat())
            lineTo((x1 - size * cos(angle + spread)).toFloat(), (y1 - size * sin(angle + spread)).toFloat())
            close()
        }
        canvas.drawPath(path, fillWhite)
    }

    // ---------------------------------------------------------------- helpers

    companion object {
        const val WIDTH = 192
        const val HEIGHT = 490
        const val MAP_TOP = 146
        const val MAP_BOTTOM = 456
        private const val ME_X = WIDTH / 2f
        private const val ME_Y = 400f

        /** Các ô cần để phủ vùng bản đồ quanh vị trí (bán kính đủ cho mọi góc xoay). */
        fun tilesFor(position: LatLng, zoom: Int): List<Triple<Int, Int, Int>> {
            val (px, py) = Geo.worldPx(position, zoom)
            val radius = 300.0 // > khoảng cách xa nhất từ vị trí tới góc vùng bản đồ
            val x0 = floor((px - radius) / Geo.TILE_SIZE).toInt()
            val x1 = floor((px + radius) / Geo.TILE_SIZE).toInt()
            val y0 = floor((py - radius) / Geo.TILE_SIZE).toInt()
            val y1 = floor((py + radius) / Geo.TILE_SIZE).toInt()
            val list = ArrayList<Triple<Int, Int, Int>>()
            for (x in x0..x1) for (y in y0..y1) list += Triple(zoom, x, y)
            return list
        }

        private fun strokePaint(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = width
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        private fun fillPaint(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
        }

        private fun textPaint(color: Int, size: Float, bold: Boolean) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = size
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

        private fun fitText(text: String, paint: Paint, maxSize: Float, maxWidth: Float) {
            paint.textSize = maxSize
            while (paint.measureText(text) > maxWidth && paint.textSize > 14f) paint.textSize -= 1f
        }

        private fun wrap(text: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
            val words = text.split(' ').filter { it.isNotEmpty() }
            val lines = ArrayList<String>()
            var current = ""
            for (w in words) {
                val candidate = if (current.isEmpty()) w else "$current $w"
                if (paint.measureText(candidate) <= maxWidth) {
                    current = candidate
                } else {
                    if (current.isNotEmpty()) lines += current
                    current = w
                    if (lines.size == maxLines) break
                }
            }
            if (current.isNotEmpty() && lines.size < maxLines) lines += current
            if (lines.size == maxLines && words.isNotEmpty()) {
                val joined = lines.joinToString(" ")
                if (joined.length < text.trim().length) {
                    var last = lines.last()
                    while (last.isNotEmpty() && paint.measureText("$last…") > maxWidth) last = last.dropLast(1)
                    lines[lines.size - 1] = "$last…"
                }
            }
            return lines
        }
    }
}
