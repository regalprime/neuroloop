package com.neuroloop.neuroloop.navigation.ui

import android.Manifest
import android.app.Activity
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.compose.runtime.LaunchedEffect
import com.neuroloop.neuroloop.navigation.map.BandAppPackage
import com.neuroloop.neuroloop.navigation.map.BandLinkMonitor
import com.neuroloop.neuroloop.navigation.map.MapNavigationService
import com.neuroloop.neuroloop.navigation.map.MapSessionRepository
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.neuroloop.neuroloop.navigation.BandNotifier
import com.neuroloop.neuroloop.navigation.GoogleMapsLauncher
import com.neuroloop.neuroloop.navigation.NavInstruction
import com.neuroloop.neuroloop.navigation.NavigationPermissions
import com.neuroloop.neuroloop.navigation.NavigationRepository
import com.neuroloop.neuroloop.navigation.NavigationUiState
import com.neuroloop.neuroloop.navigation.SharedRoute
import com.neuroloop.neuroloop.navigation.TravelMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class PermissionSnapshot(
    val listenerEnabled: Boolean,
    val canNotify: Boolean,
    val mapsInstalled: Boolean,
    val wearableApp: String?,
)

@Composable
fun NavigationScreen(activity: Activity) {
    remember { NavigationRepository.init(activity.applicationContext) }
    val state by NavigationRepository.state.collectAsState()

    // Kiểm tra lại quyền mỗi khi người dùng quay về từ màn hình Cài đặt
    var resumeTick by remember { mutableStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val permissions = remember(resumeTick) {
        PermissionSnapshot(
            listenerEnabled = NavigationPermissions.isListenerEnabled(activity),
            canNotify = NavigationPermissions.canPostNotifications(activity),
            mapsInstalled = NavigationPermissions.isMapsInstalled(activity),
            wearableApp = NavigationPermissions.installedWearableApp(activity),
        )
    }

    fun toast(msg: String) = Toast.makeText(activity, msg, Toast.LENGTH_SHORT).show()

    fun navigate(route: SharedRoute) {
        when (GoogleMapsLauncher.startNavigation(activity, route, state.travelMode)) {
            GoogleMapsLauncher.Result.NAVIGATING -> Unit
            GoogleMapsLauncher.Result.ROUTE_PREVIEW ->
                toast("Bấm \"Bắt đầu\" trong Google Maps để gửi chỉ dẫn lên Mi Band")
            GoogleMapsLauncher.Result.FAILED -> toast("Không mở được Google Maps")
        }
    }

    remember { MapSessionRepository.init(activity.applicationContext) }
    val mapState by MapSessionRepository.state.collectAsState()
    val rpkBundled = remember { BandAppPackage.isBundled(activity) }
    // Mỗi lần quay lại tab (vd. sau khi cài bằng AstroBox) kiểm tra lại vòng tay
    LaunchedEffect(resumeTick) { BandLinkMonitor.check(activity) }

    fun startBandMap(route: SharedRoute) {
        if (!MapNavigationService.hasLocationPermission(activity)) {
            ActivityCompat.requestPermissions(
                activity,
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                7703,
            )
            toast("Cho phép quyền vị trí rồi bấm lại")
            return
        }
        MapNavigationService.start(activity, route, state.travelMode)
        if (mapState.openGoogleMaps) navigate(route)
        else toast("Đang chuẩn bị bản đồ cho Mi Band…")
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Header() }
            item {
                PermissionCard(
                    permissions = permissions,
                    listenerConnected = state.listenerConnected,
                    onGrantListener = { NavigationPermissions.openListenerSettings(activity) },
                    onGrantNotify = { NavigationPermissions.requestPostNotifications(activity) },
                    onOpenWearable = {
                        if (!NavigationPermissions.openWearableApp(activity)) toast("Không mở được Mi Fitness")
                    },
                )
            }
            item { CurrentInstructionCard(state) }
            item {
                StartNavigationCard(
                    mode = state.travelMode,
                    mapsInstalled = permissions.mapsInstalled,
                    onModeChange = NavigationRepository::setTravelMode,
                    onStart = { destination ->
                        val now = System.currentTimeMillis()
                        val route = SharedRoute(now, destination, null, null, destination, now)
                        NavigationRepository.addSharedRoute(route)
                        navigate(route)
                    },
                    onOpenMaps = {
                        if (!GoogleMapsLauncher.openMaps(activity)) toast("Chưa cài Google Maps")
                    },
                    onStartMap = { destination ->
                        val now = System.currentTimeMillis()
                        val route = SharedRoute(now, destination, null, null, destination, now)
                        NavigationRepository.addSharedRoute(route)
                        startBandMap(route)
                    },
                )
            }
            item {
                BandAppSetupCard(
                    link = mapState.linkState,
                    rpkBundled = rpkBundled,
                    onSave = {
                        val path = BandAppPackage.saveToDownloads(activity)
                        if (path != null) toast("Đã lưu: $path")
                        else if (!BandAppPackage.share(activity)) toast("Không lưu được file .rpk")
                    },
                    onShare = {
                        if (!BandAppPackage.share(activity)) toast("Không chia sẻ được file .rpk")
                    },
                    onCheck = { BandLinkMonitor.check(activity) },
                    onLaunch = { BandLinkMonitor.launchWearApp() },
                )
            }
            item {
                BandMapCard(
                    state = mapState,
                    onStop = { MapNavigationService.stop(activity) },
                    onShowTilesChange = MapSessionRepository::setShowMapTiles,
                    onOpenMapsChange = MapSessionRepository::setOpenGoogleMaps,
                    onAutoStartChange = MapSessionRepository::setAutoStartOnShare,
                )
            }
            item {
                SettingsCard(
                    state = state,
                    onForwardingChange = { NavigationRepository.setForwardingEnabled(activity, it) },
                    onEtaChange = NavigationRepository::setIncludeEta,
                    onSendTest = {
                        val sent = BandNotifier.showTest(activity)
                        if (sent == null) {
                            toast("Chưa có quyền gửi thông báo")
                        } else {
                            NavigationRepository.recordTestSent(sent)
                            toast("Đã gửi. Nếu Mi Band không rung, kiểm tra cài đặt trong Mi Fitness")
                        }
                    },
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Lộ trình đã chia sẻ",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    if (state.history.isNotEmpty()) {
                        TextButton(onClick = NavigationRepository::clearHistory) { Text("Xoá tất cả") }
                    }
                }
            }
            if (state.history.isEmpty()) {
                item {
                    Text(
                        "Chưa có. Trong Google Maps, chọn địa điểm hoặc lộ trình → Chia sẻ → " +
                            "\"Dẫn đường Mi Band\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                items(state.history, key = { it.id }) { route ->
                    RouteItem(
                        route = route,
                        onNavigate = { navigate(route) },
                        onBandMap = { startBandMap(route) },
                        onDelete = { NavigationRepository.removeRoute(route.id) },
                    )
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun Header() {
    Column {
        Text("Dẫn đường Mi Band", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            "Chỉ dẫn rẽ từ Google Maps được gửi lên Mi Band 9 dưới dạng thông báo.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PermissionCard(
    permissions: PermissionSnapshot,
    listenerConnected: Boolean,
    onGrantListener: () -> Unit,
    onGrantNotify: () -> Unit,
    onOpenWearable: () -> Unit,
) {
    val allGood = permissions.listenerEnabled && permissions.canNotify && permissions.mapsInstalled
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (allGood) MaterialTheme.colorScheme.surfaceVariant
            else MaterialTheme.colorScheme.errorContainer,
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Thiết lập", style = MaterialTheme.typography.titleMedium)
            PermissionRow(
                ok = permissions.listenerEnabled,
                title = "Đọc thông báo Google Maps",
                detail = when {
                    !permissions.listenerEnabled -> "Bật \"Truy cập thông báo\" cho NeuroLoop"
                    listenerConnected -> "Đang lắng nghe"
                    else -> "Đã cấp quyền, đang chờ hệ thống kết nối"
                },
                action = "Cấp quyền",
                onAction = onGrantListener,
            )
            PermissionRow(
                ok = permissions.canNotify,
                title = "Gửi thông báo",
                detail = if (permissions.canNotify) "Đã cho phép" else "Cần để chuyển chỉ dẫn lên vòng tay",
                action = "Cho phép",
                onAction = onGrantNotify,
            )
            PermissionRow(
                ok = permissions.mapsInstalled,
                title = "Google Maps",
                detail = if (permissions.mapsInstalled) "Đã cài" else "Chưa cài Google Maps",
                action = null,
                onAction = {},
            )
            Divider()
            Row(verticalAlignment = Alignment.Top) {
                Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("Mi Fitness", fontWeight = FontWeight.SemiBold)
                    Text(
                        "Vào Mi Fitness → Thiết bị → Thông báo ứng dụng, bật NeuroLoop. " +
                            "Nếu có tuỳ chọn chỉ nhận thông báo khi màn hình khoá, hãy tắt nó " +
                            "vì lúc dẫn đường màn hình điện thoại thường đang bật.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    TextButton(onClick = onOpenWearable, contentPadding = PaddingValues(0.dp)) {
                        Text(if (permissions.wearableApp != null) "Mở Mi Fitness" else "Cài Mi Fitness")
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    ok: Boolean,
    title: String,
    detail: String,
    action: String?,
    onAction: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (ok) Icons.Filled.CheckCircle else Icons.Filled.Warning,
            contentDescription = null,
            tint = if (ok) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(detail, style = MaterialTheme.typography.bodySmall)
        }
        if (!ok && action != null) {
            FilledTonalButton(onClick = onAction) { Text(action) }
        }
    }
}

@Composable
private fun CurrentInstructionCard(state: NavigationUiState) {
    val current: NavInstruction? = state.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                if (current != null) "Đang dẫn đường" else "Chưa dẫn đường",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(Modifier.height(8.dp))
            if (current == null) {
                Text(
                    "Bắt đầu dẫn đường trong Google Maps, chỉ dẫn sẽ hiện ở đây và trên Mi Band.",
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .padding(2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
                            Box(Modifier.size(68.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    current.maneuver.arrow,
                                    fontSize = 38.sp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        current.distanceText?.let {
                            Text(it, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            current.instruction.ifBlank { current.maneuver.label },
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        current.eta?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            if (state.lastSentText != null && state.lastSentAt != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "Đã gửi lên vòng tay ${state.sentCount} lần · gần nhất ${formatTime(state.lastSentAt)}:\n" +
                        state.lastSentText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StartNavigationCard(
    mode: TravelMode,
    mapsInstalled: Boolean,
    onModeChange: (TravelMode) -> Unit,
    onStart: (String) -> Unit,
    onOpenMaps: () -> Unit,
    onStartMap: (String) -> Unit,
) {
    var destination by remember { mutableStateOf("") }
    val submit = {
        val d = destination.trim()
        if (d.isNotEmpty()) {
            onStart(d)
            destination = ""
        }
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Bắt đầu dẫn đường", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TravelMode.values().forEach { m ->
                    FilterChip(
                        selected = m == mode,
                        onClick = { onModeChange(m) },
                        label = { Text(m.label, fontSize = 12.sp) },
                    )
                }
            }
            OutlinedTextField(
                value = destination,
                onValueChange = { destination = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Điểm đến") },
                placeholder = { Text("VD: Chợ Bến Thành") },
                leadingIcon = { Icon(Icons.Filled.Place, contentDescription = null) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { submit() }),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = submit,
                    enabled = mapsInstalled && destination.isNotBlank(),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Dẫn đường")
                }
                OutlinedButton(onClick = onOpenMaps, enabled = mapsInstalled) { Text("Mở Maps") }
            }
            OutlinedButton(
                onClick = {
                    val d = destination.trim()
                    if (d.isNotEmpty()) {
                        onStartMap(d)
                        destination = ""
                    }
                },
                enabled = destination.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.LocationOn, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Bản đồ trên Mi Band")
            }
            Text(
                "Hoặc trong Google Maps: chọn địa điểm/lộ trình → Chia sẻ → \"Dẫn đường Mi Band\".",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SettingsCard(
    state: NavigationUiState,
    onForwardingChange: (Boolean) -> Unit,
    onEtaChange: (Boolean) -> Unit,
    onSendTest: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Mi Band", style = MaterialTheme.typography.titleMedium)
            SwitchRow(
                title = "Gửi chỉ dẫn lên Mi Band",
                detail = "Chỉ rung khi sang bước mới hoặc còn 500 / 200 / 100 / 50 m",
                checked = state.forwardingEnabled,
                onChange = onForwardingChange,
            )
            SwitchRow(
                title = "Kèm thời gian đến (ETA)",
                detail = "Thêm giờ đến / quãng đường còn lại vào thông báo",
                checked = state.includeEta,
                onChange = onEtaChange,
            )
            FilledTonalButton(onClick = onSendTest, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Send, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Gửi thử lên Mi Band")
            }
        }
    }
}

@Composable
private fun SwitchRow(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(detail, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun RouteItem(route: SharedRoute, onNavigate: () -> Unit, onBandMap: () -> Unit, onDelete: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onNavigate)) {
        Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(route.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                route.address?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    formatTime(route.sharedAt) + if (route.navigationQuery == null) " · lộ trình" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onBandMap) {
                Icon(Icons.Filled.LocationOn, contentDescription = "Bản đồ trên Mi Band")
            }
            IconButton(onClick = onNavigate) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "Dẫn đường")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "Xoá")
            }
        }
    }
}

private fun formatTime(millis: Long): String =
    SimpleDateFormat("HH:mm dd/MM", Locale.getDefault()).format(Date(millis))
