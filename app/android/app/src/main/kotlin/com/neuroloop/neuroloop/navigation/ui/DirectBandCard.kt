package com.neuroloop.neuroloop.navigation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.neuroloop.neuroloop.navigation.direct.DirectBandConfig
import com.neuroloop.neuroloop.navigation.map.BandLinkState

/**
 * Thẻ "Mi Band": chọn file zip log Mi Fitness → app tự cài app bản đồ lên vòng tay → xong.
 * Hằng ngày bản đồ đi qua Mi Fitness (không cần tắt). Chỉ lúc cài, nếu Mi Fitness đang giữ vòng tay,
 * mới hiện nút "Buộc dừng Mi Fitness"; quay lại là app tự cài tiếp rồi mở lại Mi Fitness.
 */
@Composable
fun DirectBandCard(
    band: DirectBandConfig.Band?,
    link: BandLinkState?,
    linkDetail: String?,
    busy: String?,
    installProgress: Int?,
    rpkBundled: Boolean,
    waitingForceStop: Boolean,
    useDirect: Boolean,
    onUseDirectChange: (Boolean) -> Unit,
    /** Đang tự bật vì Mi Fitness không cho app gửi tin tới vòng tay. */
    autoDirect: Boolean = false,
    onPickLog: () -> Unit,
    onInstall: () -> Unit,
    onForceStop: () -> Unit,
    onOpenMiFitness: () -> Unit,
    onManualKey: (String) -> Unit,
    onCheck: () -> Unit,
    onLaunch: () -> Unit,
    onForget: () -> Unit,
) {
    val ready = link == BandLinkState.READY
    var showMore by remember { mutableStateOf(false) }
    var manualKey by remember { mutableStateOf("") }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (ready) MaterialTheme.colorScheme.surfaceVariant
            else MaterialTheme.colorScheme.secondaryContainer,
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Bản đồ trên Mi Band — cài app", style = MaterialTheme.typography.titleMedium)
            Text(
                link?.label ?: "Đang kiểm tra…",
                fontWeight = FontWeight.SemiBold,
                color = if (ready) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurface,
            )
            linkDetail?.let { Text(it, style = MaterialTheme.typography.bodySmall) }

            when {
                busy != null -> {
                    Text(busy, fontWeight = FontWeight.SemiBold)
                    if (installProgress != null) {
                        LinearProgressIndicator(progress = installProgress / 100f, modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }

                waitingForceStop -> {
                    Text(
                        "Mi Fitness đang giữ vòng tay. Bấm nút dưới → \"Buộc dừng\" → quay lại NeuroLoop. " +
                            "App sẽ tự cài tiếp rồi mở lại Mi Fitness.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button(onClick = onForceStop, modifier = Modifier.fillMaxWidth()) { Text("Buộc dừng Mi Fitness") }
                    TextButton(onClick = onInstall) { Text("Thử lại ngay") }
                }

                ready -> {
                    Text("App NeuroLoop Map đã có trên Mi Band ✓", color = Color(0xFF2E7D32))
                    Button(onClick = onLaunch, modifier = Modifier.fillMaxWidth()) { Text("Mở app trên Mi Band") }
                    // App bản cũ trên vòng tay chưa có nút thoát → cài đè bản mới đóng gói trong APK
                    TextButton(onClick = onInstall, enabled = rpkBundled) { Text("Cập nhật app trên Mi Band") }
                }

                band == null -> {
                    Text(
                        "1. Trong Mi Fitness: Hồ sơ → Giới thiệu ứng dụng này → chạm logo 10 lần → OK " +
                            "(file zip lưu ở Download/wearablelog).\n2. Chọn file zip đó — app tự cài lên Mi Band.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button(onClick = onPickLog, enabled = rpkBundled, modifier = Modifier.fillMaxWidth()) {
                        Text("Chọn file zip log Mi Fitness")
                    }
                    OutlinedButton(onClick = onOpenMiFitness, contentPadding = PaddingValues(horizontal = 12.dp)) {
                        Text("Mở Mi Fitness")
                    }
                }

                link == BandLinkState.NEED_PERMISSION || link == BandLinkState.NO_DEVICE -> {
                    Text(
                        "Mở Mi Fitness, chờ vòng tay kết nối và bấm Đồng ý nếu được hỏi quyền cho NeuroLoop.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onOpenMiFitness) { Text("Mở Mi Fitness") }
                        OutlinedButton(onClick = onCheck) { Text("Kiểm tra") }
                    }
                    TextButton(onClick = onInstall) { Text("Cài lại app lên Mi Band") }
                }

                else -> {
                    Text(
                        "${band.name ?: "Mi Band"} · key ••••${band.keyTail}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Button(onClick = onInstall, enabled = rpkBundled, modifier = Modifier.fillMaxWidth()) {
                        Text("Hiện trên Mi Band")
                    }
                }
            }

            if (!rpkBundled) {
                Text(
                    "APK này chưa kèm file .rpk — build band-app rồi build lại APK.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            TextButton(onClick = { showMore = !showMore }, contentPadding = PaddingValues(0.dp)) {
                Text(if (showMore) "Ẩn tuỳ chọn" else "Tuỳ chọn khác")
            }
            if (showMore) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onPickLog, enabled = busy == null) { Text("Chọn file zip khác") }
                    OutlinedButton(onClick = onCheck, enabled = busy == null) { Text("Kiểm tra") }
                }
                OutlinedTextField(
                    value = manualKey,
                    onValueChange = { manualKey = it.trim() },
                    label = { Text("Hoặc dán auth key (32 ký tự hex)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = {
                        onManualKey(manualKey)
                        manualKey = ""
                    },
                    enabled = manualKey.removePrefix("0x").length == 32,
                ) { Text("Lưu key") }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Nối thẳng khi dẫn đường", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Chỉ bật nếu Mi Fitness không chuyển tin tới vòng tay. Khi bật, Mi Fitness phải tắt lúc dẫn đường.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Switch(checked = useDirect || autoDirect, onCheckedChange = onUseDirectChange, enabled = band != null)
                }
                if (autoDirect && !useDirect) {
                    Text(
                        "Đang tự bật: Mi Fitness không cho NeuroLoop gửi tin tới vòng tay (chỉ app được Xiaomi duyệt mới dùng được kênh đó). " +
                            "Tắt để thử lại qua Mi Fitness.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    "Xoá file zip trong Download/wearablelog sau khi xong — trong đó có khoá của vòng tay. " +
                        "Khoá chỉ lưu (đã mã hoá) trên điện thoại này.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (band != null) {
                    TextButton(onClick = onForget, contentPadding = PaddingValues(0.dp)) { Text("Quên vòng tay này") }
                }
            }
        }
    }
}
