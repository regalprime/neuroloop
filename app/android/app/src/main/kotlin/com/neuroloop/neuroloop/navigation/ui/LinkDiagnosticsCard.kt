package com.neuroloop.neuroloop.navigation.ui

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.neuroloop.neuroloop.navigation.map.MapSessionState
import com.neuroloop.neuroloop.navigation.mifit.XmsBinderApi
import java.security.MessageDigest

/**
 * "Chi tiết kết nối": từng bước app đã kiểm tra với Mi Fitness (✓ / ✗), để biết kẹt ở đâu.
 * Nút sao chép gom thêm phiên bản máy / Mi Fitness / chữ ký APK để gửi khi cần hỗ trợ.
 */
@Composable
fun LinkDiagnosticsCard(trace: List<String>, onCopy: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { open = !open },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    "Chi tiết kết nối",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 10.dp),
                )
                Icon(
                    Icons.Filled.ArrowDropDown,
                    contentDescription = if (open) "Thu gọn" else "Mở rộng",
                    modifier = Modifier.rotate(if (open) 180f else 0f),
                )
            }
            if (open) {
                trace.forEach { line ->
                    Text(line, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                }
                OutlinedButton(onClick = onCopy) { Text("Sao chép để gửi hỗ trợ") }
            }
        }
    }
}

/** Văn bản chẩn đoán (không chứa auth key hay dữ liệu cá nhân). */
fun bandDiagnosticsText(context: Context, state: MapSessionState): String {
    val pm = context.packageManager
    fun version(pkg: String): String? = try {
        @Suppress("DEPRECATION")
        pm.getPackageInfo(pkg, 0).versionName ?: "?"
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }
    val miFitness = XmsBinderApi.PACKAGES.mapNotNull { p -> version(p)?.let { "$p $it" } }
        .ifEmpty { listOf("chưa cài") }
        .joinToString()
    return buildString {
        appendLine("NeuroLoop ${context.packageName} ${version(context.packageName)}")
        appendLine("Chữ ký APK (SHA-256): ${signingDigest(context) ?: "?"}")
        appendLine("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("Mi Fitness: $miFitness")
        appendLine("Dịch vụ XMS: ${if (XmsBinderApi.serviceIntent(context) != null) "có" else "không thấy"}")
        appendLine("Trạng thái: ${state.linkState} · ${state.linkDetail ?: ""}")
        state.linkTrace.forEach { appendLine(it) }
    }.trimEnd()
}

private fun signingDigest(context: Context): String? = try {
    val pm = context.packageManager
    val cert = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            .signingInfo?.apkContentsSigners?.firstOrNull()
    } else {
        @Suppress("DEPRECATION")
        pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures?.firstOrNull()
    }
    cert?.let { s ->
        MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString(":") { "%02X".format(it) }.take(23) + "…"
    }
} catch (_: Exception) {
    null
}
