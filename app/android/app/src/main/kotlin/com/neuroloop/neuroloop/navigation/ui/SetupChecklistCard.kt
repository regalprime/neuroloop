package com.neuroloop.neuroloop.navigation.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.neuroloop.neuroloop.navigation.map.SetupKind
import com.neuroloop.neuroloop.navigation.map.SetupStep

/** Các bước thiết lập một lần, đánh số kèm nút làm ngay; bước xong được gạch đi. Xong hết thì thẻ tự ẩn. */
@Composable
fun SetupChecklistCard(steps: List<SetupStep>, onAction: (SetupKind) -> Unit, onRecheck: () -> Unit) {
    val done = steps.count { it.done }
    // Bước kế tiếp: nút đặc nổi bật; các bước sau: nút viền
    val next = steps.firstOrNull { !it.done && !it.blocked }?.kind
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Thiết lập lần đầu", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text("$done/${steps.size}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
            LinearProgressIndicator(progress = done / steps.size.toFloat(), modifier = Modifier.fillMaxWidth())
            steps.forEachIndexed { index, step ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (step.done) {
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = "Đã xong",
                            tint = Color(0xFF1E8E3E),
                            modifier = Modifier.size(24.dp),
                        )
                    } else {
                        Box(
                            Modifier
                                .size(24.dp)
                                .border(BorderStroke(1.5.dp, MaterialTheme.colorScheme.onSecondaryContainer), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("${index + 1}", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            step.kind.title,
                            fontWeight = if (step.done) FontWeight.Normal else FontWeight.SemiBold,
                            textDecoration = if (step.done) TextDecoration.LineThrough else null,
                        )
                        if (!step.done) {
                            Text(
                                if (step.blocked) "Làm xong bước $index trước" else step.detail,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            step.hint?.let {
                                Text(
                                    it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            if (step.kind == SetupKind.BAND_CONNECTED && step.hint != null) {
                                TextButton(onClick = onRecheck, contentPadding = PaddingValues(0.dp)) { Text("Kiểm tra lại ngay") }
                            }
                        }
                    }
                    if (!step.done && !step.blocked) {
                        Spacer(Modifier.width(8.dp))
                        if (step.kind == next) {
                            Button(
                                onClick = { onAction(step.kind) },
                                contentPadding = PaddingValues(horizontal = 14.dp),
                            ) { Text(step.actionLabel ?: setupActionLabel(step.kind)) }
                        } else {
                            OutlinedButton(
                                onClick = { onAction(step.kind) },
                                contentPadding = PaddingValues(horizontal = 14.dp),
                            ) { Text(step.actionLabel ?: setupActionLabel(step.kind)) }
                        }
                    }
                }
            }
        }
    }
}

private fun setupActionLabel(kind: SetupKind) = when (kind) {
    SetupKind.LOCATION -> "Cho phép"
    SetupKind.NOTIFICATION_ACCESS -> "Bật"
    SetupKind.POST_NOTIFICATIONS -> "Cho phép"
    SetupKind.BAND_CONNECTED -> "Mở Mi Fitness"
    SetupKind.BAND_APP -> "Cài"
}
