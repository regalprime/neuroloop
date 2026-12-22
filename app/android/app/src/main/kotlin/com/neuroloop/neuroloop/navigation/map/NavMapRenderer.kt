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
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/**
 * Vẽ màn hình dẫn đường kiểu Google Maps — dùng chung cho Mi Band (192×490) và điện thoại:
 *  - Thanh xanh lá phía trên: mũi tên rẽ trắng, khoảng cách, chỉ dẫn; dải "Sau đó" khi hai lần rẽ sát nhau.
 *  - Bản đồ nền sáng (CARTO Voyager) hoặc tối, xoay theo hướng đi; tuyến xanh dương viền đậm;
 *    vị trí là mũi tên xanh viền trắng; điểm đến là ghim đỏ; ô tốc độ góc dưới trái.
 *  - Tấm trắng phía dưới: thời gian còn lại (xanh lá), quãng đường · giờ đến.
 * Toạ độ vẽ tính theo đơn vị logic của [Layout]; [Layout.scale] phóng lên điểm ảnh thật.
 */
class NavMapRenderer(val layout: Layout, buffers: Int = 1) {

    data class Layout(val width: Int, val height: Int, val scale: Float) {
        val wide: Boolean get() = width >= 300
        val bannerHeight: Float get() = if (wide) 112f else 132f
        val sheetHeight: Float get() = 58f
        val meX: Float get() = width / 2f
        val meY: Float get() = height - sheetHeight - if (wide) 84f else 74f
        val pixelWidth: Int get() = (width * scale).toInt()
        val pixelHeight: Int get() = (height * scale).toInt()

        /** Khoảng cách xa nhất từ vị trí tới góc màn hình — bán kính cần phủ ô nền ở mọi góc xoay. */
        val tileRadius: Double
            get() = listOf(0f to 0f, width.toFloat() to 0f, 0f to height.toFloat(), width.toFloat() to height.toFloat())
                .maxOf { (x, y) -> hypot((x - meX).toDouble(), (y - meY).toDouble()) } + 8.0

        companion object {
            val BAND = Layout(192, 490, 1f)
            fun phone(widthPx: Int) = Layout(360, 420, widthPx / 360f)
        }
    }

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
        /** Lần rẽ ngay sau lần rẽ kế tiếp (nếu sát nhau) → dải "Sau đó". */
        val thenManeuver: Maneuver? = null,
        val durationText: String,
        val detailText: String,
        val speedKmh: Int? = null,
        val theme: MapTheme = MapTheme.DAY,
        val tile: ((z: Int, x: Int, y: Int) -> Bitmap?)?,
        val message: String? = null,
        /** Kiểu màn hình + tuỳ chọn hiển thị (Chữ / Bản đồ / HUD). */
        val display: BandDisplaySettings = BandDisplaySettings(),
        /** Giờ hiện tại "14:38". */
        val clockText: String? = null,
        /** Đã đi được bao nhiêu phần của đoạn tới chỗ rẽ, 0..1. */
        val turnProgress: Float? = null,
    )

    private val bitmaps = Array(buffers.coerceAtLeast(1)) {
        Bitmap.createBitmap(layout.pixelWidth, layout.pixelHeight, Bitmap.Config.ARGB_8888)
    }
    private var current = 0
    private val tileRect = RectF()

    private val tilePaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val routeOutline = stroke(12f)
    private val routePaint = stroke(8f)
    private val arrowStroke = stroke(8f)
    private val outlineStroke = stroke(5f)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG)

    /** @return ảnh ARGB [Layout.pixelWidth]×[Layout.pixelHeight]. Bitmap được dùng lại sau [buffers] lần vẽ. */
    fun render(frame: Frame): Bitmap {
        current = (current + 1) % bitmaps.size
        val bmp = bitmaps[current]
        val canvas = Canvas(bmp)
        canvas.scale(layout.scale, layout.scale)
        val c = frame.theme.colors
        when (frame.display.style) {
            BandDisplayStyle.MAP -> {
                canvas.drawColor(c.mapBackground)
                drawMap(canvas, frame)
                if (frame.display.showEta) drawSheet(canvas, frame)
                drawBanner(canvas, frame)
            }
            BandDisplayStyle.TEXT -> drawTextStyle(canvas, frame)
            BandDisplayStyle.HUD -> drawHudStyle(canvas, frame)
        }
        frame.message?.let { drawMessage(canvas, c, it) }
        return bmp
    }

    /** PNG 16 màu cho vòng tay. Chỉ dùng với [Layout.BAND] (scale 1). */
    fun encodePng(frame: Frame): ByteArray {
        val bmp = render(frame)
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        val fixed = BandStylePalette.fixed(frame.display.style, frame.theme)
        // Chỉ kiểu Bản đồ cần màu nền lấy từ ảnh; Chữ / HUD dùng bảng màu cố định
        val mapTop = if (frame.display.style == BandDisplayStyle.MAP) (layout.bannerHeight * layout.scale).toInt() else 0
        val mapBottom = if (frame.display.style == BandDisplayStyle.MAP) {
            ((layout.height - layout.sheetHeight) * layout.scale).toInt()
        } else 0
        val palette = PaletteBuilder.build(pixels, w, h, fixed, mapTop, mapBottom)
        return IndexedPng.encode(pixels, w, h, palette)
    }

    // ---------------------------------------------------------------- map

    private fun drawMap(canvas: Canvas, f: Frame) {
        val c = f.theme.colors
        val (px, py) = Geo.worldPx(f.position, f.zoom)
        val tile = f.tile
        if (tile != null) {
            tilePaint.colorFilter = c.tileGain?.let { g ->
                ColorMatrixColorFilter(ColorMatrix().apply { setScale(g[0], g[1], g[2], 1f) })
            }
            canvas.save()
            canvas.translate(layout.meX, layout.meY)
            canvas.rotate(-f.bearing.toFloat())
            for ((z, x, y) in tilesFor(f.position, f.zoom, layout)) {
                val bmp = tile(z, x, y) ?: continue
                val left = (x * Geo.TILE_SIZE - px).toFloat()
                val top = (y * Geo.TILE_SIZE - py).toFloat()
                // Chồng 0.5 px để không lộ khe giữa các ô khi xoay
                tileRect.set(left - 0.25f, top - 0.25f, left + 256.25f, top + 256.25f)
                canvas.drawBitmap(bmp, null, tileRect, tilePaint)
            }
            canvas.restore()
        }

        // Từ đây vẽ theo toạ độ màn hình (bản đồ đã xoay) để ghim, chấm luôn thẳng đứng
        val rad = Math.toRadians(-f.bearing)
        val cosT = cos(rad)
        val sinT = sin(rad)
        fun screen(p: LatLng): Pair<Float, Float> {
            val (wx, wy) = Geo.worldPx(p, f.zoom)
            val dx = wx - px
            val dy = wy - py
            return (layout.meX + dx * cosT - dy * sinT).toFloat() to (layout.meY + dx * sinT + dy * cosT).toFloat()
        }

        if (f.routeAhead.size >= 2) {
            val path = Path()
            f.routeAhead.forEachIndexed { i, p ->
                val (x, y) = screen(p)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            routeOutline.color = c.routeOutline
            routePaint.color = c.route
            canvas.drawPath(path, routeOutline)
            canvas.drawPath(path, routePaint)
        }

        f.nextManeuverPoint?.let { p ->
            val (x, y) = screen(p)
            dot(canvas, x, y, 6.5f, c.routeOutline)
            dot(canvas, x, y, 4f, 0xFFFFFFFF.toInt())
        }
        for (p in f.stops) {
            val (x, y) = screen(p)
            dot(canvas, x, y, 8f, c.sheetText)
            dot(canvas, x, y, 6f, c.stop)
        }
        f.destination?.let { p ->
            val (x, y) = screen(p)
            drawPin(canvas, x, y, c.destination)
        }

        drawPuck(canvas, c)

        if (f.display.showSpeed) f.speedKmh?.let { drawSpeed(canvas, c, it) }
        if (f.display.showClock) f.clockText?.let { drawClockChip(canvas, c, it) }

        if (f.tile != null) {
            text.typeface = Typeface.DEFAULT
            text.textSize = 8f
            text.textAlign = Paint.Align.RIGHT
            text.color = c.sheetSubText
            canvas.drawText("© OpenStreetMap © CARTO", layout.width - 4f, layout.height - layout.sheetHeight - 4f, text)
        }
    }

    /** Mũi tên vị trí kiểu Google: xanh dương, viền trắng, luôn hướng lên. */
    private fun drawPuck(canvas: Canvas, c: NavColors) {
        val x = layout.meX
        val y = layout.meY
        val path = Path().apply {
            moveTo(x, y - 17)
            lineTo(x + 13, y + 13)
            lineTo(x, y + 6)
            lineTo(x - 13, y + 13)
            close()
        }
        outlineStroke.color = c.meOutline
        outlineStroke.strokeWidth = 6f
        canvas.drawPath(path, outlineStroke)
        fill.color = c.me
        canvas.drawPath(path, fill)
    }

    private fun drawPin(canvas: Canvas, x: Float, y: Float, color: Int) {
        val r = 8f
        val cy = y - 15f
        val path = Path().apply {
            moveTo(x, y)
            lineTo(x - r * 0.8f, cy + r * 0.5f)
            lineTo(x + r * 0.8f, cy + r * 0.5f)
            close()
        }
        fill.color = color
        canvas.drawPath(path, fill)
        canvas.drawCircle(x, cy, r, fill)
        fill.color = 0xFF7A1F17.toInt()
        canvas.drawCircle(x, cy, 3f, fill)
    }

    private fun drawSpeed(canvas: Canvas, c: NavColors, kmh: Int) {
        val r = 20f
        val cx = 8f + r
        val cy = layout.height - layout.sheetHeight - 16f - r
        dot(canvas, cx, cy, r + 1.5f, c.sheetSubText)
        dot(canvas, cx, cy, r, c.badge)
        text.textAlign = Paint.Align.CENTER
        text.color = c.badgeText
        text.typeface = Typeface.DEFAULT_BOLD
        text.textSize = 17f
        canvas.drawText(kmh.toString(), cx, cy + 3f, text)
        text.typeface = Typeface.DEFAULT
        text.textSize = 8f
        canvas.drawText("km/h", cx, cy + 13f, text)
    }

    // ---------------------------------------------------------------- banner + sheet

    private fun drawBanner(canvas: Canvas, f: Frame) {
        val c = f.theme.colors
        val h = layout.bannerHeight
        val w = layout.width.toFloat()

        f.thenManeuver?.let { then ->
            fill.color = c.thenStrip
            canvas.drawRoundRect(RectF(0f, h - 20f, if (layout.wide) 124f else 112f, h + 28f), 14f, 14f, fill)
            text.typeface = Typeface.DEFAULT_BOLD
            text.textSize = 15f
            text.textAlign = Paint.Align.LEFT
            text.color = c.bannerSubText
            canvas.drawText("Sau đó", 10f, h + 19f, text)
            drawManeuverIcon(canvas, then, RectF(70f, h + 2f, 94f, h + 26f), c)
        }

        fill.color = c.banner
        canvas.drawRoundRect(RectF(0f, -24f, w, h), 18f, 18f, fill)

        text.textAlign = Paint.Align.LEFT
        text.color = c.bannerText
        if (layout.wide) {
            drawManeuverIcon(canvas, f.maneuver, RectF(12f, 16f, 76f, 80f), c)
            bold(34f)
            fit(f.distanceText, 34f, w - 100f)
            canvas.drawText(f.distanceText, 88f, 48f, text)
            regular(18f)
            text.color = c.bannerSubText
            wrap(f.instruction, w - 100f, 2).forEachIndexed { i, line ->
                canvas.drawText(line, 88f, 75f + i * 22f, text)
            }
        } else {
            drawManeuverIcon(canvas, f.maneuver, RectF(8f, 10f, 64f, 66f), c)
            bold(32f)
            fit(f.distanceText, 32f, w - 78f)
            canvas.drawText(f.distanceText, 72f, 50f, text)
            regular(19f)
            text.color = c.bannerSubText
            wrap(f.instruction, w - 18f, 2).forEachIndexed { i, line ->
                canvas.drawText(line, 9f, 93f + i * 23f, text)
            }
        }
    }

    private fun drawSheet(canvas: Canvas, f: Frame) {
        val c = f.theme.colors
        val top = layout.height - layout.sheetHeight
        fill.color = c.sheet
        canvas.drawRoundRect(RectF(0f, top, layout.width.toFloat(), layout.height + 24f), 18f, 18f, fill)
        text.textAlign = Paint.Align.CENTER
        text.color = c.eta
        bold(22f)
        fit(f.durationText, 22f, layout.width - 16f)
        canvas.drawText(f.durationText, layout.width / 2f, top + 26f, text)
        text.color = c.sheetSubText
        regular(15f)
        fit(f.detailText, 15f, layout.width - 16f)
        canvas.drawText(f.detailText, layout.width / 2f, layout.height - 10f, text)
    }

    private fun drawClockChip(canvas: Canvas, c: NavColors, clock: String) {
        regular(13f)
        val w = text.measureText(clock) + 14f
        val top = layout.bannerHeight + 8f
        val box = RectF(layout.width - 8f - w, top, layout.width - 8f, top + 22f)
        fill.color = c.badge
        canvas.drawRoundRect(box, 11f, 11f, fill)
        text.textAlign = Paint.Align.CENTER
        text.color = c.badgeText
        canvas.drawText(clock, box.centerX(), box.bottom - 6f, text)
    }

    // ---------------------------------------------------------------- kiểu Chữ

    /** Nền đen, mũi tên lớn, khoảng cách to, tên đường, tốc độ, dòng giờ đến + thanh tiến độ tới chỗ rẽ. */
    private fun drawTextStyle(canvas: Canvas, f: Frame) {
        val d = f.display
        val k = if (d.largeText) 1.18f else 1f
        val w = layout.width.toFloat()
        val cx = w / 2f
        canvas.drawColor(0xFF000000.toInt())
        text.textAlign = Paint.Align.CENTER

        if (d.showClock) f.clockText?.let {
            text.color = 0xFF9AA0A6.toInt()
            regular(16f)
            canvas.drawText(it, cx, 24f, text)
        }

        val icon = 112f * (if (d.largeText) 1.08f else 1f)
        drawManeuverIcon(canvas, f.maneuver, RectF(cx - icon / 2, 36f, cx + icon / 2, 36f + icon), 0xFFFFFFFF.toInt(), 0xFFF28B82.toInt())
        var y = 36f + icon + 52f * k

        text.color = 0xFFFFFFFF.toInt()
        bold(46f * k)
        fit(f.distanceText, 46f * k, w - 14f)
        canvas.drawText(f.distanceText, cx, y, text)

        text.color = 0xFFE8EAED.toInt()
        regular(21f * k)
        val lines = wrap(f.instruction, w - 18f, 2)
        y += 30f * k
        lines.forEachIndexed { i, l -> canvas.drawText(l, cx, y + i * 25f * k, text) }
        y += lines.size * 25f * k + 6f

        f.thenManeuver?.let { then ->
            text.color = 0xFF9AA0A6.toInt()
            regular(15f)
            val label = "Sau đó"
            val lw = text.measureText(label)
            val total = lw + 6f + 24f
            text.textAlign = Paint.Align.LEFT
            canvas.drawText(label, cx - total / 2, y + 14f, text)
            drawManeuverIcon(canvas, then, RectF(cx - total / 2 + lw + 6f, y - 4f, cx + total / 2, y + 20f), 0xFF9AA0A6.toInt(), 0xFFF28B82.toInt())
            text.textAlign = Paint.Align.CENTER
            y += 30f
        }

        if (d.showSpeed) {
            val sy = maxOf(y + 40f * k, 360f)
            if (sy < layout.height - 70f) {
                text.color = 0xFFFFFFFF.toInt()
                bold(40f * k)
                canvas.drawText(f.speedKmh?.toString() ?: "--", cx, sy, text)
                text.color = 0xFF9AA0A6.toInt()
                regular(13f)
                canvas.drawText("km/h", cx, sy + 17f, text)
            }
        }

        if (d.showEta) {
            drawProgress(canvas, f.turnProgress, layout.height - 64f, 0xFF303134.toInt(), 0xFF81C995.toInt())
            drawEtaLine(canvas, f, layout.height - 26f, 16f * k, 0xFF81C995.toInt(), 0xFFC8C8C8.toInt())
        }
    }

    // ---------------------------------------------------------------- kiểu HUD

    /** Kiểu kính lái: nền đen, mũi tên + khoảng cách neon xanh, tốc độ rất lớn ở giữa. */
    private fun drawHudStyle(canvas: Canvas, f: Frame) {
        val d = f.display
        val k = if (d.largeText) 1.15f else 1f
        val accent = BandStylePalette.HUD_ACCENT
        val dim = BandStylePalette.HUD_ACCENT_DIM
        val w = layout.width.toFloat()
        val cx = w / 2f
        canvas.drawColor(0xFF000000.toInt())
        text.textAlign = Paint.Align.CENTER

        if (d.showClock) f.clockText?.let {
            text.color = dim
            bold(15f)
            canvas.drawText(it, cx, 22f, text)
        }

        val icon = 96f
        val r = RectF(cx - icon / 2, 34f, cx + icon / 2, 34f + icon)
        drawManeuverIcon(canvas, f.maneuver, r, dim, 0xFFFF5252.toInt(), strokeScale = 1.9f) // lớp phát sáng
        drawManeuverIcon(canvas, f.maneuver, r, accent, 0xFFFF5252.toInt())

        text.color = accent
        bold(52f * k)
        fit(f.distanceText, 52f * k, w - 12f)
        canvas.drawText(f.distanceText, cx, 196f + 8f * (k - 1f) * 10f, text)

        drawProgress(canvas, f.turnProgress, 212f + 8f * (k - 1f) * 10f, 0xFF004D55.toInt(), accent)

        text.color = 0xFF9AA0A6.toInt()
        regular(17f * k)
        val lines = wrap(f.instruction, w - 18f, 2)
        val iy = 244f + 8f * (k - 1f) * 10f
        lines.forEachIndexed { i, l -> canvas.drawText(l, cx, iy + i * 21f * k, text) }

        f.thenManeuver?.let { then ->
            text.color = dim
            bold(13f)
            text.textAlign = Paint.Align.LEFT
            val label = "SAU ĐÓ"
            val lw = text.measureText(label)
            val total = lw + 6f + 22f
            val ty = iy + 2 * 21f * k + 8f
            canvas.drawText(label, cx - total / 2, ty + 12f, text)
            drawManeuverIcon(canvas, then, RectF(cx - total / 2 + lw + 6f, ty - 4f, cx + total / 2, ty + 18f), dim, dim)
            text.textAlign = Paint.Align.CENTER
        }

        if (d.showSpeed) {
            text.color = 0xFFFFFFFF.toInt()
            bold(78f * k)
            fit(f.speedKmh?.toString() ?: "--", 78f * k, w - 20f)
            val sy = if (d.largeText) 390f else 372f
            canvas.drawText(f.speedKmh?.toString() ?: "--", cx, sy, text)
            text.color = dim
            bold(15f)
            canvas.drawText("KM/H", cx, sy + 22f, text)
        }

        if (d.showEta) {
            drawEtaLine(canvas, f, layout.height - 22f, 17f * k, BandStylePalette.HUD_GOOD, 0xFF9AA0A6.toInt())
        }
    }

    private fun drawProgress(canvas: Canvas, progress: Float?, y: Float, track: Int, color: Int) {
        val p = progress ?: return
        val left = 22f
        val right = layout.width - 22f
        fill.color = track
        canvas.drawRoundRect(RectF(left, y, right, y + 6f), 3f, 3f, fill)
        fill.color = color
        val x = left + (right - left) * p.coerceIn(0f, 1f)
        if (x > left + 6f) canvas.drawRoundRect(RectF(left, y, x, y + 6f), 3f, 3f, fill)
    }

    /** "12 phút · 3,4 km · 10:35": thời gian còn lại tô màu nổi, phần sau màu phụ. */
    private fun drawEtaLine(canvas: Canvas, f: Frame, y: Float, size: Float, strong: Int, weak: Int) {
        val first = f.durationText
        val rest = "  ·  " + f.detailText
        var s = size
        fun widths(): Pair<Float, Float> {
            bold(s)
            val a = text.measureText(first)
            regular(s)
            return a to text.measureText(rest)
        }
        var (a, b) = widths()
        while (a + b > layout.width - 10f && s > 11f) {
            s -= 1f
            val wv = widths()
            a = wv.first
            b = wv.second
        }
        val start = (layout.width - a - b) / 2f
        text.textAlign = Paint.Align.LEFT
        text.color = strong
        bold(s)
        canvas.drawText(first, start, y, text)
        text.color = weak
        regular(s)
        canvas.drawText(rest, start + a, y, text)
        text.textAlign = Paint.Align.CENTER
    }

    private fun drawMessage(canvas: Canvas, c: NavColors, message: String) {
        val box = RectF(10f, layout.bannerHeight + 36f, layout.width - 10f, layout.bannerHeight + 120f)
        fill.color = c.sheet
        canvas.drawRoundRect(box, 14f, 14f, fill)
        text.textAlign = Paint.Align.CENTER
        text.color = c.sheetText
        regular(18f)
        val lines = wrap(message, box.width() - 16f, 3)
        val startY = box.centerY() - (lines.size - 1) * 11f + 6f
        lines.forEachIndexed { i, l -> canvas.drawText(l, box.centerX(), startY + i * 22f, text) }
    }

    /** Mũi tên rẽ trắng vẽ bằng Path (không phụ thuộc font). */
    private fun drawManeuverIcon(canvas: Canvas, m: Maneuver, r: RectF, c: NavColors) =
        drawManeuverIcon(canvas, m, r, c.bannerText, c.destination)

    /** [strokeScale] > 1 để vẽ lớp "phát sáng" phía dưới (kiểu HUD). */
    private fun drawManeuverIcon(
        canvas: Canvas, m: Maneuver, r: RectF, color: Int, destColor: Int, strokeScale: Float = 1f,
    ) {
        val k = r.width() / 64f
        arrowStroke.color = color
        arrowStroke.strokeWidth = 8f * k * strokeScale
        fill.color = color
        fun px(x: Float) = r.left + x * k
        fun py(y: Float) = r.top + y * k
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
            arrowHead(canvas, px(pts[n - 4]), py(pts[n - 3]), px(pts[n - 2]), py(pts[n - 1]), 15f * k * (1f + (strokeScale - 1f) * 0.5f))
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
                arrowHead(canvas, px(20f), py(36f), px(20f), py(52f), 15f * k * (1f + (strokeScale - 1f) * 0.5f))
            }
            Maneuver.ROUNDABOUT -> {
                canvas.drawCircle(px(32f), py(30f), 13f * k, arrowStroke)
                arrow(32f, 62f, 32f, 43f)
                arrow(41f, 21f, 54f, 8f)
            }
            Maneuver.ARRIVE -> {
                fill.color = destColor
                canvas.drawCircle(px(32f), py(26f), 16f * k, fill)
                canvas.drawPath(Path().apply {
                    moveTo(px(19f), py(34f)); lineTo(px(32f), py(60f)); lineTo(px(45f), py(34f)); close()
                }, fill)
                fill.color = color
                canvas.drawCircle(px(32f), py(26f), 6f * k, fill)
            }
            else -> arrow(32f, 60f, 32f, 10f)
        }
    }

    private fun arrowHead(canvas: Canvas, x0: Float, y0: Float, x1: Float, y1: Float, size: Float) {
        val angle = atan2((y1 - y0).toDouble(), (x1 - x0).toDouble())
        val spread = Math.toRadians(30.0)
        val tip = size * 0.27f
        val path = Path().apply {
            moveTo(x1 + (cos(angle) * tip).toFloat(), y1 + (sin(angle) * tip).toFloat())
            lineTo((x1 - size * cos(angle - spread)).toFloat(), (y1 - size * sin(angle - spread)).toFloat())
            lineTo((x1 - size * cos(angle + spread)).toFloat(), (y1 - size * sin(angle + spread)).toFloat())
            close()
        }
        canvas.drawPath(path, fill)
    }

    // ---------------------------------------------------------------- helpers

    private fun dot(canvas: Canvas, x: Float, y: Float, r: Float, color: Int) {
        fill.color = color
        canvas.drawCircle(x, y, r, fill)
    }

    private fun bold(size: Float) {
        text.typeface = Typeface.DEFAULT_BOLD
        text.textSize = size
    }

    private fun regular(size: Float) {
        text.typeface = Typeface.DEFAULT
        text.textSize = size
    }

    private fun fit(s: String, maxSize: Float, maxWidth: Float) {
        text.textSize = maxSize
        while (text.measureText(s) > maxWidth && text.textSize > 12f) text.textSize -= 1f
    }

    private fun wrap(s: String, maxWidth: Float, maxLines: Int): List<String> {
        val words = s.split(' ').filter { it.isNotEmpty() }
        val lines = ArrayList<String>()
        var line = ""
        var truncated = false
        for (w in words) {
            val candidate = if (line.isEmpty()) w else "$line $w"
            if (text.measureText(candidate) <= maxWidth) {
                line = candidate
            } else {
                if (line.isNotEmpty()) lines += line
                line = w
                if (lines.size == maxLines) {
                    truncated = true
                    break
                }
            }
        }
        if (!truncated && line.isNotEmpty()) {
            if (lines.size < maxLines) lines += line else truncated = true
        }
        if (truncated && lines.isNotEmpty()) {
            var last = lines.last()
            while (last.isNotEmpty() && text.measureText("$last…") > maxWidth) last = last.dropLast(1)
            lines[lines.size - 1] = "$last…"
        }
        return lines
    }

    companion object {
        /** Các ô cần để phủ màn hình quanh vị trí (đủ cho mọi góc xoay). */
        fun tilesFor(position: LatLng, zoom: Int, layout: Layout): List<Triple<Int, Int, Int>> {
            val (px, py) = Geo.worldPx(position, zoom)
            val radius = max(layout.tileRadius, 1.0)
            val x0 = floor((px - radius) / Geo.TILE_SIZE).toInt()
            val x1 = floor((px + radius) / Geo.TILE_SIZE).toInt()
            val y0 = floor((py - radius) / Geo.TILE_SIZE).toInt()
            val y1 = floor((py + radius) / Geo.TILE_SIZE).toInt()
            val list = ArrayList<Triple<Int, Int, Int>>()
            for (x in x0..x1) for (y in y0..y1) list += Triple(zoom, x, y)
            return list
        }

        private fun stroke(width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = width
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    }
}
