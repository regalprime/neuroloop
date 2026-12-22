package com.neuroloop.neuroloop.navigation.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.neuroloop.neuroloop.navigation.map.BandLinkState
import com.neuroloop.neuroloop.navigation.map.MapSessionState

/**
 * Bản đồ dẫn đường kiểu Google Maps trên điện thoại (cùng tuyến, cùng chỉ dẫn với vòng tay)
 * + trạng thái app trên vòng tay và nút mở lại khi người dùng đã thoát app trên vòng tay.
 */
@Composable
fun LiveMapCard(
    state: MapSessionState,
    onStop: () -> Unit,
    onLaunchOnBand: () -> Unit,
    onCustomize: () -> Unit,
) {
    var showBand by remember { mutableStateOf(false) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        state.destinationTitle ?: "Dẫn đường",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                    )
                    Text(state.status, style = MaterialTheme.typography.bodySmall)
                }
                FilledTonalButton(onClick = onStop) {
                    Icon(Icons.Filled.Close, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Dừng")
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(360f / 420f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFE8EAED)),
                contentAlignment = Alignment.Center,
            ) {
                val map = state.phoneMap
                if (map != null) {
                    // phoneMapVersion đổi mỗi lần vẽ → vẽ lại dù bitmap được dùng lại
                    androidx.compose.runtime.key(state.phoneMapVersion) {
                        Image(
                            bitmap = map.asImageBitmap(),
                            contentDescription = "Bản đồ dẫn đường",
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.Medium,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(Modifier.size(32.dp))
                        Spacer(Modifier.size(8.dp))
                        Text(state.status, color = Color(0xFF5F6368))
                    }
                }
            }

            state.routeSource?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }

            BandAppRow(state, onLaunchOnBand)

            TextButton(onClick = { showBand = !showBand }) {
                Text(if (showBand) "Ẩn màn hình vòng tay" else "Xem màn hình vòng tay")
            }
            if (showBand) {
                Row(verticalAlignment = Alignment.Top) {
                    BandMockup(
                        screen = state.preview,
                        version = state.framesSent,
                        modifier = Modifier.width(130.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Kiểu: ${state.display.style.label}\nĐây là đúng ảnh 16 màu đang hiện trên Mi Band." +
                                "\nKhung đã gửi: ${state.framesSent}" +
                                if (state.lastFrameBytes > 0) {
                                    "\nKhung gần nhất: " + String.format("%.1f KB", state.lastFrameBytes / 1024.0) +
                                        " · ${state.lastFrameMillis} ms"
                                } else "",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        OutlinedButton(onClick = onCustomize) { Text("Tùy chỉnh giao diện") }
                    }
                }
            }
        }
    }
}

@Composable
private fun BandAppRow(state: MapSessionState, onLaunchOnBand: () -> Unit) {
    val ready = state.linkState == BandLinkState.READY
    val text = when {
        !ready -> state.linkDetail ?: state.linkState?.label ?: "Đang kết nối vòng tay…"
        state.bandAppOpen == true -> "Đang hiện trên Mi Band · vuốt phải trên vòng tay để thoát"
        state.bandAppOpen == false -> "Bạn đã thoát app trên Mi Band — bản đồ chỉ còn hiện trên điện thoại"
        else -> "Đang mở app trên Mi Band…"
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (state.bandAppOpen == false) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.weight(1f),
        )
        if (ready && state.bandAppOpen != true) {
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = onLaunchOnBand) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Mở trên vòng tay")
            }
        }
    }
}
