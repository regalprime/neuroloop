package com.neuroloop.neuroloop.navigation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.neuroloop.neuroloop.navigation.map.MapSessionState
import com.neuroloop.neuroloop.navigation.map.MapThemeMode

/** Phần "Bản đồ & màn hình vòng tay" của màn Cài đặt. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BandMapCard(
    state: MapSessionState,
    onShowTilesChange: (Boolean) -> Unit,
    onThemeChange: (MapThemeMode) -> Unit,
    onCustomize: () -> Unit,
    onOpenMapsChange: (Boolean) -> Unit,
    onAutoStartChange: (Boolean) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Bản đồ & màn hình vòng tay", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Kiểu màn hình: ${state.display.style.label}", fontWeight = FontWeight.SemiBold)
                    Text(state.display.style.detail, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(onClick = onCustomize) { Text("Tùy chỉnh") }
            }
            Divider()
            Text("Nền bản đồ", fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MapThemeMode.values().forEach { mode ->
                    FilterChip(
                        selected = state.themeMode == mode,
                        onClick = { onThemeChange(mode) },
                        label = { Text(mode.label) },
                    )
                }
            }
            Text(
                "Sáng ban ngày, tối ban đêm (Tự động: tối từ 18:00 tới 6:00).",
                style = MaterialTheme.typography.bodySmall,
            )
            SwitchLine(
                title = "Hiện đường phố trên bản đồ",
                detail = "Tắt để khung nhẹ hơn (chỉ còn tuyến đường), gửi nhanh hơn",
                checked = state.showMapTiles,
                onChange = onShowTilesChange,
            )
            Divider()
            SwitchLine(
                title = "Tự bắt đầu khi chia sẻ từ Google Maps",
                detail = "Google Maps → Chia sẻ → \"Dẫn đường Mi Band\": vòng tay hiện bản đồ theo đúng lộ trình đó",
                checked = state.autoStartOnShare,
                onChange = onAutoStartChange,
            )
            SwitchLine(
                title = "Mở kèm Google Maps",
                detail = "Khi bắt đầu, mở luôn Google Maps để dùng chữ chỉ dẫn của Google (chính xác hơn)",
                checked = state.openGoogleMaps,
                onChange = onOpenMapsChange,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "Tuyến: OSRM · Bản đồ: © OpenStreetMap © CARTO",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SwitchLine(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(detail, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
