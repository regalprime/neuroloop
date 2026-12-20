package com.neuroloop.neuroloop.navigation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.neuroloop.neuroloop.navigation.map.BandLinkState

/**
 * Hướng dẫn cài app bản đồ lên vòng tay một lần, theo cách cộng đồng Mi Band 9 thường làm:
 * AstroBox (đăng nhập tài khoản Xiaomi → auth key) + file .rpk đóng gói sẵn trong APK.
 */
@Composable
fun BandAppSetupCard(
    link: BandLinkState?,
    rpkBundled: Boolean,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onCheck: () -> Unit,
    onLaunch: () -> Unit,
) {
    val installed = link == BandLinkState.READY
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (installed) MaterialTheme.colorScheme.surfaceVariant
            else MaterialTheme.colorScheme.secondaryContainer,
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("App bản đồ trên Mi Band", style = MaterialTheme.typography.titleMedium)

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (installed) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                    contentDescription = null,
                    tint = if (installed) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    when (link) {
                        BandLinkState.READY -> "Đã cài và đã kết nối vòng tay"
                        null -> "Đang kiểm tra…"
                        else -> link.label
                    },
                    fontWeight = FontWeight.SemiBold,
                )
            }

            if (installed) {
                TextButton(onClick = onLaunch, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                    Text("Mở app trên vòng tay")
                }
                return@Column
            }

            Text("Cài một lần (cách cộng đồng Mi Band 9 hay dùng):", style = MaterialTheme.typography.bodyMedium)
            Step(1, "Cài AstroBox — công cụ mã nguồn mở cho thiết bị Xiaomi Vela — trên điện thoại này hoặc máy tính.")
            Step(2, "Trong AstroBox, đăng nhập đúng tài khoản Xiaomi đang dùng ở Mi Fitness để lấy auth key, " +
                "rồi kết nối Mi Band 9. (Có thể phải tạm đóng Mi Fitness để AstroBox bắt được Bluetooth.)")
            Step(3, "Đưa file .rpk cho AstroBox: bấm \"Lưu file\" (vào Download/NeuroLoop) hoặc \"Chia sẻ\", " +
                "rồi cài trong AstroBox.")
            Step(4, "Mở lại Mi Fitness cho vòng tay kết nối lại, quay về đây bấm \"Kiểm tra\".")

            if (!rpkBundled) {
                Text(
                    "APK này chưa kèm file .rpk — build band-app (npm run build) rồi build lại APK.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (link == BandLinkState.SDK_MISSING) {
                Text(
                    "APK này chưa có SDK Xiaomi nên chưa kiểm tra / gửi bản đồ được (xem tài liệu mục 5.1).",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onSave, enabled = rpkBundled, modifier = Modifier.weight(1f)) {
                    Text("Lưu file")
                }
                OutlinedButton(onClick = onShare, enabled = rpkBundled, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Chia sẻ")
                }
            }
            OutlinedButton(onClick = onCheck, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Kiểm tra")
            }
            Text(
                "Auth key đổi khi bạn huỷ ghép đôi rồi ghép lại trong Mi Fitness — khi đó lấy lại trong AstroBox.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Step(n: Int, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Text("$n.", fontWeight = FontWeight.Bold, modifier = Modifier.width(20.dp))
        Text(text, style = MaterialTheme.typography.bodySmall)
    }
}
