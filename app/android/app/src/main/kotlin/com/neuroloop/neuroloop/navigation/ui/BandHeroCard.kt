package com.neuroloop.neuroloop.navigation.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neuroloop.neuroloop.navigation.map.BandHero
import com.neuroloop.neuroloop.navigation.map.BandProtocol
import com.neuroloop.neuroloop.navigation.map.BandScreenKind
import com.neuroloop.neuroloop.navigation.map.HeroAction
import com.neuroloop.neuroloop.navigation.map.StatusTone
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Thẻ thiết bị ở đầu tab Navi (kiểu Mi Fitness / Zepp): hình Mi Band hiện đúng thứ đang có trên mặt vòng tay,
 * chấm trạng thái kết nối và một nút chính theo tình huống. Chạm vào hình vòng tay → tuỳ chỉnh màn hình.
 */
@Composable
fun BandHeroCard(
    hero: BandHero,
    deviceName: String,
    preview: Bitmap?,
    previewVersion: Int,
    /** Chữ app vòng tay đang hiện ở màn chờ (trạng thái phiên khi đang dẫn đường). */
    waitText: String,
    installProgress: Int?,
    onAction: (HeroAction) -> Unit,
    onCustomize: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            BandMockup(
                modifier = Modifier
                    .width(108.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onCustomize),
                dimmed = hero.screen == BandScreenKind.OFF,
            ) {
                BandScreen(hero.screen, preview, previewVersion, waitText)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    deviceName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                StatusPill(hero.tone, hero.title)
                hero.detail?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (hero.primary == HeroAction.NONE && hero.screen == BandScreenKind.CONNECTING) {
                    if (installProgress != null) {
                        LinearProgressIndicator(progress = installProgress / 100f, modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
                if (hero.primary != HeroAction.NONE) {
                    val danger = hero.primary == HeroAction.STOP
                    Button(
                        onClick = { onAction(hero.primary) },
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        colors = if (danger) {
                            ButtonDefaults.buttonColors(containerColor = Color(0xFFD93025))
                        } else ButtonDefaults.buttonColors(),
                    ) {
                        actionIcon(hero.primary)?.let {
                            Icon(it, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(actionLabel(hero.primary, secondary = false), maxLines = 1)
                    }
                }
                if (hero.secondary != HeroAction.NONE) {
                    OutlinedButton(
                        onClick = { onAction(hero.secondary) },
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(actionLabel(hero.secondary, secondary = true), maxLines = 1)
                    }
                }
                TextButton(onClick = onCustomize, contentPadding = PaddingValues(0.dp), modifier = Modifier.height(32.dp)) {
                    Text("Tùy chỉnh màn hình vòng tay", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

private fun actionLabel(action: HeroAction, secondary: Boolean): String = when (action) {
    HeroAction.OPEN_MI_FITNESS -> "Mở Mi Fitness"
    HeroAction.RECHECK -> "Kiểm tra lại"
    HeroAction.INSTALL -> if (secondary) "Thử cài lại" else "Cài app lên vòng tay"
    HeroAction.PICK_LOG -> "Chọn file log Mi Fitness"
    HeroAction.FORCE_STOP -> "Buộc dừng Mi Fitness"
    HeroAction.LAUNCH_ON_BAND -> "Mở trên vòng tay"
    HeroAction.STOP -> "Dừng dẫn đường"
    HeroAction.NONE -> ""
}

private fun actionIcon(action: HeroAction) = when (action) {
    HeroAction.LAUNCH_ON_BAND -> Icons.Filled.PlayArrow
    HeroAction.STOP -> Icons.Filled.Close
    HeroAction.RECHECK -> Icons.Filled.Refresh
    else -> null
}

private fun toneColor(tone: StatusTone) = when (tone) {
    StatusTone.GOOD -> Color(0xFF1E8E3E)
    StatusTone.WORKING -> Color(0xFFE37400)
    StatusTone.PROBLEM -> Color(0xFFD93025)
}

@Composable
private fun StatusPill(tone: StatusTone, text: String) {
    val color = toneColor(tone)
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(text, color = color, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}

/**
 * Vẽ lại màn hình vòng tay. Màn chờ dùng đúng chữ, màu và cỡ chữ của app vòng tay (band-app index.ux),
 * thu nhỏ theo bề ngang 192 px.
 */
@Composable
private fun BandScreen(kind: BandScreenKind, preview: Bitmap?, version: Int, waitText: String) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val scale = maxWidth.value / 192f
        fun px(v: Float): TextUnit = (v * scale).sp
        when (kind) {
            BandScreenKind.LIVE -> if (preview != null) {
                androidx.compose.runtime.key(version, preview) {
                    Image(
                        bitmap = preview.asImageBitmap(),
                        contentDescription = "Màn hình Mi Band",
                        contentScale = ContentScale.FillBounds,
                        filterQuality = FilterQuality.Medium,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            BandScreenKind.WAITING -> Column(
                Modifier.fillMaxSize().padding(horizontal = (10 * scale).dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text("NeuroLoop", color = Color(0xFF8AB4F8), fontSize = px(28f))
                Spacer(Modifier.height((16 * scale).dp))
                Text(waitText, color = Color.White, fontSize = px(20f), textAlign = TextAlign.Center, lineHeight = px(25f))
                Spacer(Modifier.height((24 * scale).dp))
                Text(
                    "Chạm để thoát · vuốt phải để quay lại",
                    color = Color(0xFF9AA0A6),
                    fontSize = px(15f),
                    textAlign = TextAlign.Center,
                    lineHeight = px(19f),
                )
            }

            BandScreenKind.WATCH_FACE -> {
                val now by produceState(Date()) {
                    while (true) {
                        value = Date()
                        delay(15_000)
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        SimpleDateFormat("HH", Locale.getDefault()).format(now),
                        color = Color.White,
                        fontSize = px(76f),
                        fontWeight = FontWeight.Light,
                        lineHeight = px(80f),
                    )
                    Text(
                        SimpleDateFormat("mm", Locale.getDefault()).format(now),
                        color = Color(0xFF8AB4F8),
                        fontSize = px(76f),
                        fontWeight = FontWeight.Light,
                        lineHeight = px(80f),
                    )
                    Spacer(Modifier.height((10 * scale).dp))
                    Text(
                        SimpleDateFormat("EEE dd/MM", Locale.forLanguageTag("vi")).format(now),
                        color = Color(0xFF9AA0A6),
                        fontSize = px(18f),
                    )
                }
                Text(
                    "App bản đồ đang đóng",
                    color = Color(0xFF5F6368),
                    fontSize = px(15f),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = (26 * scale).dp),
                )
            }

            BandScreenKind.NOT_INSTALLED -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = (12 * scale).dp),
            ) {
                Icon(
                    Icons.Filled.AddCircle,
                    contentDescription = null,
                    tint = Color(0xFF8AB4F8),
                    modifier = Modifier.size((56 * scale).dp),
                )
                Spacer(Modifier.height((14 * scale).dp))
                Text("Chưa có app bản đồ", color = Color.White, fontSize = px(20f), textAlign = TextAlign.Center)
            }

            BandScreenKind.CONNECTING -> CircularProgressIndicator(
                color = Color(0xFF8AB4F8),
                strokeWidth = 2.dp,
                modifier = Modifier.size((44 * scale).dp),
            )

            BandScreenKind.OFF -> Text(
                "Không có\nkết nối",
                lineHeight = px(23f),
                color = Color(0xFF5F6368),
                fontSize = px(18f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Chữ màn chờ của app vòng tay theo tình huống (giống tin "msg" điện thoại gửi). */
fun bandWaitText(running: Boolean, status: String): String =
    if (running) status else BandProtocol.IDLE_TEXT
