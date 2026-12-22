package com.neuroloop.neuroloop.navigation.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.neuroloop.neuroloop.navigation.Maneuver
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Ảnh xem trước màn hình vòng tay khi chưa dẫn đường: một tình huống mẫu
 * (sắp rẽ trái, 120 m) vẽ đúng như khung thật — cùng bộ vẽ, cùng PNG 16 màu.
 */
object BandPreview {

    private val renderer by lazy { NavMapRenderer(NavMapRenderer.Layout.BAND) }

    /** Gọi trên luồng IO (có thể tải ô nền bản đồ). */
    @Synchronized
    fun render(context: Context, display: BandDisplaySettings, themeMode: MapThemeMode, showTiles: Boolean): Bitmap? {
        val now = System.currentTimeMillis()
        val theme = themeMode.resolve(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
        // Mẫu: phố cổ Hà Nội, đi lên hướng Bắc rồi rẽ trái
        val pos = LatLng(21.03180, 105.85150)
        val turn = LatLng(21.03288, 105.85150)
        val route = listOf(pos, turn, LatLng(21.03295, 105.84860), LatLng(21.03400, 105.84700))
        val zoom = 16
        val style = theme.tileStyle(labels = false)
        val tiles = if (showTiles && display.style == BandDisplayStyle.MAP) {
            TileCache(context.applicationContext).also {
                runCatching { it.ensure(style, NavMapRenderer.tilesFor(pos, zoom, renderer.layout)) }
            }
        } else null
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val frame = NavMapRenderer.Frame(
            position = pos,
            bearing = 0.0,
            zoom = zoom,
            routeAhead = route,
            nextManeuverPoint = turn,
            destination = route.last(),
            maneuver = Maneuver.LEFT,
            distanceText = "120 m",
            instruction = "Rẽ trái vào Hàng Bông",
            thenManeuver = Maneuver.RIGHT,
            durationText = NavText.duration(7 * 60.0),
            detailText = "2,1 km · " + fmt.format(Date(now + 7 * 60_000L)),
            speedKmh = 34,
            theme = theme,
            tile = tiles?.provider(style),
            display = display,
            clockText = fmt.format(Date(now)),
            turnProgress = 0.62f,
        )
        val png = renderer.encodePng(frame)
        return BitmapFactory.decodeByteArray(png, 0, png.size)
    }
}
