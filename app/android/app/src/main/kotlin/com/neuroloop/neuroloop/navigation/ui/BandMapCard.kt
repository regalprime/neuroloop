package com.neuroloop.neuroloop.navigation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.neuroloop.neuroloop.navigation.map.BandLinkState
import com.neuroloop.neuroloop.navigation.map.MapSessionState
import com.neuroloop.neuroloop.navigation.map.MapThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BandMapCard(
    state: MapSessionState,
    onStop: () -> Unit,
    onShowTilesChange: (Boolean) -> Unit,
    onThemeChange: (MapThemeMode) -> Unit,
    onCustomize: () -> Unit,
    onOpenMapsChange: (Boolean) -> Unit,
    onAutoStartChange: (Boolean) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Bản đồ trên Mi Band", style = MaterialTheme.typography.titleMedium)
            Text(
                "Vẽ bản đồ quanh vị trí + tuyến đường lên màn hình vòng tay. Bấm biểu tượng ghim 📍 ở một " +
                    "lộ trình bên dưới, hoặc nút \"Bản đồ\" ở thẻ Bắt đầu dẫn đường.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            LinkRow(state.linkState, state.linkDetail)

            if (state.running) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Đang dẫn đường tới ${state.destinationTitle ?: "điểm đến"} — bản đồ ở đầu trang",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    FilledTonalButton(onClick = onStop) {
                        Icon(Icons.Filled.Close, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Dừng")
                    }
                }
            }

            Text("Giao diện bản đồ", fontWeight = FontWeight.SemiBold)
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
                "Kiểu Google Maps: nền sáng ban ngày, nền tối ban đêm (Tự động: tối từ 18:00 tới 6:00).",
                style = MaterialTheme.typography.bodySmall,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Màn hình đồng hồ: ${state.display.style.label}", fontWeight = FontWeight.SemiBold)
                    Text(state.display.style.detail, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(onClick = onCustomize) { Text("Tùy chỉnh") }
            }

            SwitchLine(
                title = "Nền bản đồ đường phố",
                detail = "Tắt để khung nhẹ hơn (chỉ còn tuyến đường), gửi nhanh hơn",
                checked = state.showMapTiles,
                onChange = onShowTilesChange,
            )
            SwitchLine(
                title = "Tự bật khi chia sẻ từ Google Maps",
                detail = "Google Maps → Chia sẻ → \"Dẫn đường Mi Band\": vòng tay hiện bản đồ theo đúng lộ trình đó",
                checked = state.autoStartOnShare,
                onChange = onAutoStartChange,
            )
            SwitchLine(
                title = "Mở kèm Google Maps",
                detail = "Dùng chữ chỉ dẫn của Google Maps trên bản đồ (chính xác hơn)",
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
private fun LinkRow(link: BandLinkState?, detail: String?) {
    val ok = link == BandLinkState.READY
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (ok) Icons.Filled.CheckCircle else Icons.Filled.Warning,
            contentDescription = null,
            tint = if (ok) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Column {
            Text(link?.label ?: "Vòng tay: kiểm tra khi bắt đầu", style = MaterialTheme.typography.bodyMedium)
            val hint = detail ?: when (link) {
                BandLinkState.SDK_MISSING ->
                    "Đặt xms-wearable-lib_1.4_release.aar vào android/app/libs rồi build lại. " +
                        "Vẫn xem trước được ở đây."
                BandLinkState.APP_NOT_INSTALLED -> "Cài file .rpk từ thư mục band-app lên vòng tay."
                BandLinkState.NEED_PERMISSION -> "Mở Mi Fitness và đồng ý cấp quyền cho NeuroLoop."
                else -> null
            }
            hint?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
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
