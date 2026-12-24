package com.neuroloop.neuroloop.navigation.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.neuroloop.neuroloop.navigation.map.MapSessionState

/**
 * Bản đồ dẫn đường kiểu Google Maps trên điện thoại (cùng tuyến, cùng chỉ dẫn với vòng tay).
 * Trạng thái vòng tay, nút Dừng / Mở trên vòng tay nằm ở thẻ Mi Band phía trên.
 */
@Composable
fun LiveMapCard(state: MapSessionState) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.padding(horizontal = 4.dp)) {
                Text(
                    state.destinationTitle?.takeIf { it == com.neuroloop.neuroloop.navigation.MapsShareParser.FOLLOW_TITLE }
                        ?: "Đến ${state.destinationTitle ?: "điểm đến"}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                state.routeSource?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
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
            if (state.framesSent > 0) {
                Text(
                    "Đã gửi ${state.framesSent} khung lên vòng tay" +
                        if (state.lastFrameBytes > 0) {
                            " · khung gần nhất " + String.format("%.1f KB", state.lastFrameBytes / 1024.0) +
                                ", ${state.lastFrameMillis} ms"
                        } else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}
