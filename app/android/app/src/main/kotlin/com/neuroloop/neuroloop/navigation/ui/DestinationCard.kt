package com.neuroloop.neuroloop.navigation.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.neuroloop.neuroloop.navigation.SharedRoute
import com.neuroloop.neuroloop.navigation.TravelMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val RECENT_COLLAPSED = 4

/**
 * "Bạn muốn đi đâu?" kiểu trang chủ Google Maps: gõ điểm đến hoặc chạm một lộ trình gần đây là bắt đầu luôn
 * (vừa gửi bản đồ lên Mi Band, vừa mở Google Maps nếu bật trong Cài đặt).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DestinationCard(
    mode: TravelMode,
    history: List<SharedRoute>,
    onModeChange: (TravelMode) -> Unit,
    onGo: (String) -> Unit,
    onStartRoute: (SharedRoute) -> Unit,
    onDeleteRoute: (SharedRoute) -> Unit,
    onClearHistory: () -> Unit,
    onOpenMaps: () -> Unit,
) {
    var destination by remember { mutableStateOf("") }
    var showAll by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val submit = {
        val d = destination.trim()
        if (d.isNotEmpty()) {
            focus.clearFocus()
            onGo(d)
            destination = ""
        }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = destination,
                onValueChange = { destination = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                placeholder = { Text("Bạn muốn đi đâu?") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (destination.isNotBlank()) {
                        FilledIconButton(onClick = submit, modifier = Modifier.padding(end = 4.dp)) {
                            Icon(Icons.Filled.ArrowForward, contentDescription = "Bắt đầu")
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { submit() }),
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TravelMode.values().forEach { m ->
                    FilterChip(
                        selected = m == mode,
                        onClick = { onModeChange(m) },
                        label = { Text(m.label) },
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Hoặc trong Google Maps: chọn lộ trình → Chia sẻ → \"Dẫn đường Mi Band\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onOpenMaps) { Text("Mở Maps") }
            }

            if (history.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Gần đây", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    if (showAll) TextButton(onClick = onClearHistory) { Text("Xoá tất cả") }
                }
                val shown = if (showAll) history else history.take(RECENT_COLLAPSED)
                shown.forEach { route ->
                    RecentRow(route, onStart = { onStartRoute(route) }, onDelete = { onDeleteRoute(route) }, deletable = showAll)
                }
                if (history.size > RECENT_COLLAPSED) {
                    TextButton(onClick = { showAll = !showAll }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                        Text(if (showAll) "Thu gọn" else "Xem tất cả (${history.size})")
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentRow(route: SharedRoute, onStart: () -> Unit, onDelete: () -> Unit, deletable: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onStart)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
            Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(route.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val kind = if (route.navigationQuery == null) "Lộ trình Google Maps" else route.address
            Text(
                listOfNotNull(kind, relativeTime(route.sharedAt)).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (deletable) {
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Close, contentDescription = "Xoá") }
        }
        IconButton(onClick = onStart) {
            Icon(Icons.Filled.PlayArrow, contentDescription = "Bắt đầu", tint = MaterialTheme.colorScheme.primary)
        }
    }
}

/** "5 phút trước", "2 giờ trước", "hôm qua", "12/12". */
internal fun relativeTime(millis: Long, now: Long = System.currentTimeMillis()): String {
    val minutes = (now - millis) / 60_000
    val dayOf = { t: Long -> Calendar.getInstance().apply { timeInMillis = t }.let { it.get(Calendar.YEAR) * 400 + it.get(Calendar.DAY_OF_YEAR) } }
    return when {
        minutes < 1 -> "vừa xong"
        minutes < 60 -> "$minutes phút trước"
        dayOf(now) == dayOf(millis) -> "${minutes / 60} giờ trước"
        dayOf(now) - dayOf(millis) == 1 -> "hôm qua"
        else -> SimpleDateFormat("dd/MM", Locale.getDefault()).format(Date(millis))
    }
}
