package com.neuroloop.neuroloop.navigation.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neuroloop.neuroloop.navigation.map.BandDisplaySettings
import com.neuroloop.neuroloop.navigation.map.BandDisplayStyle
import com.neuroloop.neuroloop.navigation.map.BandPreview
import com.neuroloop.neuroloop.navigation.map.MapSessionState
import com.neuroloop.neuroloop.navigation.map.MapThemeMode
import com.neuroloop.neuroloop.navigation.map.VibrationMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin

/**
 * Màn "Tùy chỉnh giao diện" màn hình Mi Band: chọn kiểu Chữ / Bản đồ / HUD, cỡ chữ, thông tin,
 * tốc độ, màn hình, rung. Hình Mi Band bên trái hiện ĐÚNG ảnh vòng tay sẽ hiển thị
 * (đang dẫn đường: khung thật; chưa dẫn đường: tình huống mẫu vẽ bằng cùng bộ vẽ).
 */
@Composable
fun BandDisplayScreen(
    state: MapSessionState,
    onBack: () -> Unit,
    onChange: (BandDisplaySettings) -> Unit,
    onThemeChange: (MapThemeMode) -> Unit,
    onReset: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val d = state.display
    var dialog by remember { mutableStateOf<String?>(null) }

    // Đang dẫn đường → khung thật; không thì ảnh mẫu theo cài đặt hiện tại
    val sample by produceState<Bitmap?>(null, d, state.themeMode, state.showMapTiles) {
        value = withContext(Dispatchers.IO) {
            runCatching { BandPreview.render(context, d, state.themeMode, state.showMapTiles) }.getOrNull()
        }
    }
    val screen = if (state.running && state.preview != null) state.preview else sample

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
                ) { Icon(Icons.Filled.ArrowBack, contentDescription = "Quay lại") }
                Spacer(Modifier.width(14.dp))
                Text("Tùy chỉnh giao diện", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            }

            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Surface(shape = RoundedCornerShape(50), tonalElevation = 2.dp, shadowElevation = 1.dp) {
                    Text(
                        "⌚  Xiaomi Smart Band 9",
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }

            StyleTabs(d.style) { onChange(d.copy(style = it)) }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                BandMockup(
                    screen = screen,
                    version = if (state.running) state.framesSent else 0,
                    modifier = Modifier.weight(0.46f).padding(top = 4.dp),
                )
                Column(Modifier.weight(0.54f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SettingRow(
                        icon = { Glyph("Aa") }, tint = Color(0xFFF9AB00),
                        title = "Cỡ chữ", value = if (d.largeText) "Lớn" else "Vừa",
                    ) { dialog = "size" }
                    SettingRow(
                        icon = { Icon(Icons.Filled.Info, null, tint = Color.White, modifier = Modifier.size(20.dp)) },
                        tint = Color(0xFF12B5CB), title = "Thông tin",
                        value = listOfNotNull("Giờ".takeIf { d.showClock }, "Giờ đến".takeIf { d.showEta })
                            .joinToString(" · ").ifEmpty { "Ẩn" },
                    ) { dialog = "info" }
                    SettingRow(
                        icon = { SpeedGlyph() }, tint = Color(0xFFEA4335),
                        title = "Tốc độ", value = if (d.showSpeed) "Hiện km/h" else "Ẩn",
                    ) { dialog = "speed" }
                    SettingRow(
                        icon = { SunGlyph() }, tint = Color(0xFFFBBC04),
                        title = "Màn hình",
                        value = (if (d.keepScreenOn) "Giữ sáng" else "Tự tắt") + " · " + state.themeMode.label,
                    ) { dialog = "screen" }
                    SettingRow(
                        icon = { Icon(Icons.Filled.Notifications, null, tint = Color.White, modifier = Modifier.size(20.dp)) },
                        tint = Color(0xFFE91E63), title = "Rung", value = d.vibration.label,
                    ) { dialog = "vibration" }
                }
            }

            Text(
                d.style.detail + if (state.running) "\nĐang dẫn đường: hình bên trái là khung thật trên vòng tay." else
                    "\nHình bên trái là mẫu, vẽ y hệt màn hình vòng tay sẽ hiện.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedButton(onClick = onReset, modifier = Modifier.fillMaxWidth()) {
                Text("Khôi phục mặc định", color = Color(0xFFB3261E))
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    when (dialog) {
        "size" -> ChoiceDialog(
            title = "Cỡ chữ",
            options = listOf("Vừa" to false, "Lớn" to true),
            selected = d.largeText,
            onPick = { onChange(d.copy(largeText = it)) },
            onDismiss = { dialog = null },
        )
        "info" -> ToggleDialog(
            title = "Thông tin trên màn hình",
            toggles = listOf(
                Triple("Giờ hiện tại", d.showClock) { v: Boolean -> onChange(d.copy(showClock = v)) },
                Triple("Thời gian còn lại · quãng đường · giờ đến", d.showEta) { v: Boolean -> onChange(d.copy(showEta = v)) },
            ),
            onDismiss = { dialog = null },
        )
        "speed" -> ToggleDialog(
            title = "Tốc độ",
            toggles = listOf(Triple("Hiện tốc độ (km/h, theo GPS điện thoại)", d.showSpeed) { v: Boolean -> onChange(d.copy(showSpeed = v)) }),
            onDismiss = { dialog = null },
        )
        "screen" -> ScreenDialog(state, d, onChange, onThemeChange) { dialog = null }
        "vibration" -> ChoiceDialog(
            title = "Rung",
            options = VibrationMode.values().map { "${it.label} — ${it.detail}" to it },
            selected = d.vibration,
            onPick = { onChange(d.copy(vibration = it)) },
            onDismiss = { dialog = null },
        )
    }
}

@Composable
private fun StyleTabs(selected: BandDisplayStyle, onSelect: (BandDisplayStyle) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp),
    ) {
        BandDisplayStyle.values().forEach { s ->
            val on = s == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (on) MaterialTheme.colorScheme.surface else Color.Transparent)
                    .selectable(selected = on, role = Role.Tab, onClick = { onSelect(s) })
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    s.label,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SettingRow(icon: @Composable () -> Unit, tint: Color, title: String, value: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(tint), contentAlignment = Alignment.Center) { icon() }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
            Icon(Icons.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Glyph(text: String) {
    Text(text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, textAlign = TextAlign.Center)
}

/** Đồng hồ tốc độ: cung + kim. */
@Composable
private fun SpeedGlyph() {
    Canvas(Modifier.size(20.dp)) {
        val s = Stroke(width = size.width * 0.12f, cap = StrokeCap.Round)
        drawArc(Color.White, 150f, 240f, false, style = s)
        val c = center
        val a = Math.toRadians(-40.0)
        drawLine(
            Color.White, c,
            Offset(c.x + (size.width * 0.36f * cos(a)).toFloat(), c.y + (size.width * 0.36f * sin(a)).toFloat()),
            strokeWidth = size.width * 0.12f, cap = StrokeCap.Round,
        )
    }
}

/** Mặt trời: tròn + tia. */
@Composable
private fun SunGlyph() {
    Canvas(Modifier.size(20.dp)) {
        drawCircle(Color.White, radius = size.width * 0.22f)
        for (i in 0 until 8) {
            val a = Math.toRadians(i * 45.0)
            val r0 = size.width * 0.32f
            val r1 = size.width * 0.46f
            drawLine(
                Color.White,
                Offset(center.x + (r0 * cos(a)).toFloat(), center.y + (r0 * sin(a)).toFloat()),
                Offset(center.x + (r1 * cos(a)).toFloat(), center.y + (r1 * sin(a)).toFloat()),
                strokeWidth = size.width * 0.09f, cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun <T> ChoiceDialog(
    title: String,
    options: List<Pair<String, T>>,
    selected: T,
    onPick: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { (label, value) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(selected = value == selected, role = Role.RadioButton) {
                                onPick(value)
                                onDismiss()
                            }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = value == selected, onClick = null)
                        Spacer(Modifier.width(8.dp))
                        Text(label)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Đóng") } },
    )
}

@Composable
private fun ToggleDialog(
    title: String,
    toggles: List<Triple<String, Boolean, (Boolean) -> Unit>>,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                toggles.forEach { (label, on, set) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(label, Modifier.weight(1f))
                        Switch(checked = on, onCheckedChange = set)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Xong") } },
    )
}

@Composable
private fun ScreenDialog(
    state: MapSessionState,
    d: BandDisplaySettings,
    onChange: (BandDisplaySettings) -> Unit,
    onThemeChange: (MapThemeMode) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Màn hình") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Giữ màn hình sáng")
                        Text(
                            "Khi app bản đồ mở trên vòng tay. Tắt để đỡ tốn pin (giơ tay để xem).",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Switch(checked = d.keepScreenOn, onCheckedChange = { onChange(d.copy(keepScreenOn = it)) })
                }
                Text("Nền bản đồ (kiểu Bản đồ)", fontWeight = FontWeight.SemiBold)
                MapThemeMode.values().forEach { m ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(selected = state.themeMode == m, role = Role.RadioButton) { onThemeChange(m) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = state.themeMode == m, onClick = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            when (m) {
                                MapThemeMode.AUTO -> "Tự động (tối từ 18:00 tới 6:00)"
                                MapThemeMode.DAY -> "Sáng — như Google Maps ban ngày"
                                MapThemeMode.NIGHT -> "Tối — đỡ chói ban đêm"
                            },
                        )
                    }
                }
                Text("Kiểu Chữ và HUD luôn dùng nền đen.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Xong") } },
    )
}
