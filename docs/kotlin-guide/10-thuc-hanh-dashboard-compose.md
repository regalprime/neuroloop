# 10 — Thực hành: Dashboard bằng Jetpack Compose (Kotlin thuần)

Bạn sẽ thay nội dung tab Dashboard (hiện là `DashboardView` Flutter + `AlarmBloc`) bằng UI Compose gọi thẳng `AlarmManagerHelper`.

> Đọc [08](08-tich-hop-flutter-kotlin.md) và [09](09-nhung-compose-vao-flutter.md) trước. Làm **lần lượt từng bước**, build sau mỗi bước.
> Nhớ: sửa Kotlin xong phải **Stop → Run lại**, hot reload không có tác dụng.

## Tính năng sẽ làm (bám Dashboard hiện tại)

- Chọn kiểu hẹn: **Sau bao lâu** / **Giờ cụ thể**
- "Sau bao lâu": các chip 5 / 15 / 25 / 45 phút + thanh trượt 1–120 phút
- "Giờ cụ thể": nút mở bộ chọn giờ
- Danh sách **báo thức nhanh** (bật/tắt) — mỗi mục là một báo thức hẹn sau N phút
- Nút **Đặt báo thức**, hiện Snackbar khi xong
- Nếu thiếu quyền exact alarm → hộp thoại dẫn tới màn hình cài đặt
- Hỗ trợ dark mode theo Flutter (qua `creationParams`)

## Phiên bản (rất quan trọng)

Dự án dùng **Kotlin 1.8.22** (`android/settings.gradle`). Nên dùng bộ này (đã tương thích với nhau):

| Thư viện | Phiên bản |
|----------|-----------|
| Compose Compiler (`kotlinCompilerExtensionVersion`) | **1.4.8** |
| Compose BOM | **2023.06.01** (Material3 1.1.1, UI 1.4.3) |
| `androidx.activity:activity-compose` | 1.7.2 |

> Muốn dùng Compose mới hơn (Material3 1.2+, `HorizontalDivider`, `SegmentedButton`…): phải nâng Kotlin lên ≥ 1.9.20 (hoặc 2.0 với plugin compose) *và* AGP/Gradle tương ứng. Đó là một việc riêng, rủi ro cao hơn — để sau.

---

## Bước 1 — Gradle: bật Compose

Sửa `app/android/app/build.gradle`.

**1a.** Trong khối `android { ... }`, thêm (đặt gần `compileOptions`):

```groovy
    buildFeatures {
        compose true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.4.8"
    }
```

**1b.** Thay khối `dependencies` bằng:

```groovy
    dependencies {
        implementation 'com.tom-roush:pdfbox-android:2.0.27.0'
        implementation 'org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1'

        // ---- Jetpack Compose ----
        def composeBom = platform('androidx.compose:compose-bom:2023.06.01')
        implementation composeBom

        implementation 'androidx.compose.ui:ui'
        implementation 'androidx.compose.material3:material3'
        implementation 'androidx.compose.ui:ui-tooling-preview'
        debugImplementation 'androidx.compose.ui:ui-tooling'

        implementation 'androidx.activity:activity-compose:1.7.2'
    }
```

> Lưu ý: trong file hiện tại, khối `dependencies` đang nằm **bên trong** `android { }` (ngay trước `flutter { }`). Cứ sửa tại chỗ cho an toàn; đưa nó ra ngoài `android { }` là cách chuẩn nhưng không bắt buộc.

**Kiểm tra bước 1:** Sync Gradle → `flutter run --flavor dev -t lib/main/main_dev.dart` vẫn chạy như cũ. Chưa có gì thay đổi trên màn hình là đúng.

---

## Bước 2 — Đổi `MainActivity` sang `FlutterFragmentActivity`

Sửa `app/android/app/src/main/kotlin/com/neuroloop/neuroloop/MainActivity.kt`:

```kotlin
// import đổi từ:
// import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.android.FlutterFragmentActivity

// khai báo class đổi từ:
// class MainActivity : FlutterActivity() {
class MainActivity : FlutterFragmentActivity() {
```

Phần còn lại giữ nguyên. Chạy lại app: alarm/pdf phải hoạt động bình thường.

---

## Bước 3 — Tạo thư mục & mô hình trạng thái

Tạo thư mục: `app/android/app/src/main/kotlin/com/neuroloop/neuroloop/dashboard/`

### `DashboardUiState.kt`

```kotlin
package com.neuroloop.neuroloop.dashboard

enum class ScheduleType { AFTER_DURATION, SPECIFIC_TIME }

/** Toàn bộ dữ liệu màn hình. Bất biến — đổi bằng copy(). */
data class DashboardUiState(
    val scheduleType: ScheduleType = ScheduleType.AFTER_DURATION,
    val durationMinutes: Int = 25,
    val specificHour: Int = 8,
    val specificMinute: Int = 0,
    val enabledQuickAlarms: Set<Int> = emptySet(),
    /** Thông báo hiện một lần (Snackbar). UI hiển thị xong phải gọi onMessageShown(). */
    val message: String? = null,
    /** true → hiện hộp thoại xin quyền exact alarm. */
    val showExactAlarmDialog: Boolean = false,
) {
    val specificTimeText: String
        get() = "%02d:%02d".format(specificHour, specificMinute)
}

/** Các mốc báo thức nhanh (phút). */
val QuickAlarmMinutes = listOf(5, 10, 15, 25)

/** Các chip chọn nhanh thời lượng. */
val DurationPresets = listOf(5, 15, 25, 45)
```

> Giờ/phút được giữ bằng hai `Int` thay vì `java.time.LocalTime` vì `LocalTime` cần API 26+, trong khi `flutter.minSdkVersion` có thể thấp hơn.

### `DashboardStateHolder.kt`

```kotlin
package com.neuroloop.neuroloop.dashboard

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.os.Build
import com.neuroloop.neuroloop.alarm.AlarmManagerHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.util.Calendar

/**
 * Giữ state + logic của màn Dashboard. Không phụ thuộc Compose → dễ test.
 * Vòng đời gắn với PlatformView (xem DashboardPlatformView).
 */
class DashboardStateHolder(private val context: Context) {

    private val _state = MutableStateFlow(DashboardUiState())
    val state: StateFlow<DashboardUiState> = _state

    // ---------- Sự kiện từ UI ----------

    fun onScheduleTypeChange(type: ScheduleType) {
        _state.update { it.copy(scheduleType = type) }
    }

    fun onDurationChange(minutes: Int) {
        _state.update { it.copy(durationMinutes = minutes.coerceIn(1, 120)) }
    }

    fun onSpecificTimeChange(hour: Int, minute: Int) {
        _state.update { it.copy(specificHour = hour, specificMinute = minute) }
    }

    fun onQuickAlarmToggle(minutes: Int, enabled: Boolean) {
        val id = quickAlarmId(minutes)
        if (enabled) {
            val ok = schedule(
                id = id,
                triggerAtMillis = System.currentTimeMillis() + minutes * 60_000L,
                title = "NeuroLoop",
                body = "Đã đến lúc quay lại tập trung ($minutes phút)",
            )
            if (ok) {
                _state.update { it.copy(enabledQuickAlarms = it.enabledQuickAlarms + minutes) }
            }
        } else {
            AlarmManagerHelper.cancel(context, id)
            _state.update { it.copy(enabledQuickAlarms = it.enabledQuickAlarms - minutes) }
        }
    }

    fun onScheduleClick() {
        val s = _state.value
        val triggerAt = when (s.scheduleType) {
            ScheduleType.AFTER_DURATION ->
                System.currentTimeMillis() + s.durationMinutes * 60_000L

            ScheduleType.SPECIFIC_TIME -> nextOccurrence(s.specificHour, s.specificMinute)
        }
        val ok = schedule(
            id = CUSTOM_ALARM_ID,
            triggerAtMillis = triggerAt,
            title = "NeuroLoop",
            body = "Nhắc bạn quay lại tập trung",
        )
        if (ok) _state.update { it.copy(message = "Đã đặt báo thức") }
    }

    fun onMessageShown() {
        _state.update { it.copy(message = null) }
    }

    fun onExactAlarmDialogDismiss() {
        _state.update { it.copy(showExactAlarmDialog = false) }
    }

    fun onOpenExactAlarmSettings() {
        _state.update { it.copy(showExactAlarmDialog = false) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.startActivity(
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    // ---------- Nội bộ ----------

    /** @return true nếu đặt được; false nếu thiếu quyền (đồng thời bật hộp thoại). */
    private fun schedule(id: Int, triggerAtMillis: Long, title: String, body: String): Boolean {
        val ok = AlarmManagerHelper.schedule(
            context = context,
            id = id,
            timestamp = triggerAtMillis,
            title = title,
            body = body,
        )
        if (!ok) _state.update { it.copy(showExactAlarmDialog = true) }
        return ok
    }

    /** Mốc thời gian kế tiếp của hh:mm (hôm nay nếu chưa qua, ngược lại ngày mai). */
    private fun nextOccurrence(hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= System.currentTimeMillis()) cal.add(Calendar.DAY_OF_YEAR, 1)
        return cal.timeInMillis
    }

    private fun quickAlarmId(minutes: Int) = QUICK_ALARM_ID_BASE + minutes

    private companion object {
        const val CUSTOM_ALARM_ID = 1000
        const val QUICK_ALARM_ID_BASE = 2000   // 2005, 2010, 2015, 2025
    }
}
```

> **ID báo thức**: `AlarmBloc` (Dart) dùng `100000 + phút` cho báo thức nhanh và `DateTime.now().millisecondsSinceEpoch` cho báo thức tuỳ chỉnh, nên các hằng `1000` và `2000 + phút` ở đây **không trùng**. Nếu bạn đổi hằng số, tránh dải `100000+`.
>
> ⚠️ **Kiểm tra Manifest**: `AndroidManifest.xml` hiện **chưa khai báo `<receiver>` cho `AlarmReceiver`**. Android chỉ gọi BroadcastReceiver đã khai báo, nên nếu báo thức đặt được mà không thấy thông báo, hãy thêm vào trong `<application>`:
>
> ```xml
> <receiver android:name=".alarm.AlarmReceiver" android:exported="false" />
> ```
>
> (Đây là lỗi có sẵn của app, không phải do Compose. Kiểm tra lại `AlarmReceiver.kt` xem có thêm yêu cầu nào khác, ví dụ channel thông báo.)

Vì sao `Intent` thêm `FLAG_ACTIVITY_NEW_TASK`? Vì `context` ta giữ có thể không phải Activity; cờ này giúp `startActivity` luôn hợp lệ.

---

## Bước 4 — Theme Compose

### `NeuroLoopComposeTheme.kt`

```kotlin
package com.neuroloop.neuroloop.dashboard

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF4F46E5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = Color(0xFF1E1B4B),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA5B4FC),
    onPrimary = Color(0xFF1E1B4B),
    primaryContainer = Color(0xFF3730A3),
    onPrimaryContainer = Color(0xFFE0E7FF),
)

@Composable
fun NeuroLoopComposeTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
```

> Màu chính chỉ là ví dụ. Muốn trùng với design token của Flutter, mở `app/lib/core/theme/tokens/` copy mã màu sang đây — đây là chỗ "hai thế giới" phải đồng bộ thủ công (xem bảng đánh đổi ở bài 09).

---

## Bước 5 — Composable màn hình

### `DashboardScreen.kt`

```kotlin
package com.neuroloop.neuroloop.dashboard

import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/** Tầng "stateful": biết holder, đọc state, nối sự kiện. */
@Composable
fun DashboardRoot(holder: DashboardStateHolder, modifier: Modifier = Modifier) {
    val state by holder.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    // Side-effect: hiện Snackbar khi có message mới, rồi "tiêu thụ" message.
    LaunchedEffect(state.message) {
        state.message?.let { text ->
            snackbarHostState.showSnackbar(text)
            holder.onMessageShown()
        }
    }

    DashboardScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        onScheduleTypeChange = holder::onScheduleTypeChange,
        onDurationChange = holder::onDurationChange,
        onSpecificTimeChange = holder::onSpecificTimeChange,
        onQuickAlarmToggle = holder::onQuickAlarmToggle,
        onScheduleClick = holder::onScheduleClick,
        onExactAlarmDialogDismiss = holder::onExactAlarmDialogDismiss,
        onOpenExactAlarmSettings = holder::onOpenExactAlarmSettings,
        modifier = modifier,
    )
}

/** Tầng "stateless": chỉ nhận dữ liệu + callback → dễ Preview, dễ test. */
@Composable
fun DashboardScreen(
    state: DashboardUiState,
    snackbarHostState: SnackbarHostState,
    onScheduleTypeChange: (ScheduleType) -> Unit,
    onDurationChange: (Int) -> Unit,
    onSpecificTimeChange: (hour: Int, minute: Int) -> Unit,
    onQuickAlarmToggle: (minutes: Int, enabled: Boolean) -> Unit,
    onScheduleClick: () -> Unit,
    onExactAlarmDialogDismiss: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Header()

            ScheduleTypeSelector(
                selected = state.scheduleType,
                onSelected = onScheduleTypeChange,
            )

            when (state.scheduleType) {
                ScheduleType.AFTER_DURATION -> DurationSection(
                    minutes = state.durationMinutes,
                    onMinutesChange = onDurationChange,
                )

                ScheduleType.SPECIFIC_TIME -> TimeSection(
                    timeText = state.specificTimeText,
                    hour = state.specificHour,
                    minute = state.specificMinute,
                    onTimePicked = onSpecificTimeChange,
                )
            }

            QuickAlarmSection(
                enabled = state.enabledQuickAlarms,
                onToggle = onQuickAlarmToggle,
            )

            Button(
                onClick = onScheduleClick,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Đặt báo thức")
            }
        }
    }

    if (state.showExactAlarmDialog) {
        AlertDialog(
            onDismissRequest = onExactAlarmDialogDismiss,
            title = { Text("Cần cấp quyền") },
            text = { Text("Ứng dụng cần quyền \"Báo thức & lời nhắc\" để đặt báo thức chính xác.") },
            confirmButton = {
                TextButton(onClick = onOpenExactAlarmSettings) { Text("Mở cài đặt") }
            },
            dismissButton = {
                TextButton(onClick = onExactAlarmDialogDismiss) { Text("Để sau") }
            },
        )
    }
}

// ------------------------------------------------------------------
// Các khối con — mỗi khối là một composable nhỏ, nhận data + callback
// ------------------------------------------------------------------

@Composable
private fun Header() {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Alarm", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Nhắc bạn quay lại tập trung",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleTypeSelector(
    selected: ScheduleType,
    onSelected: (ScheduleType) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = selected == ScheduleType.AFTER_DURATION,
            onClick = { onSelected(ScheduleType.AFTER_DURATION) },
            label = { Text("Sau bao lâu") },
        )
        FilterChip(
            selected = selected == ScheduleType.SPECIFIC_TIME,
            onClick = { onSelected(ScheduleType.SPECIFIC_TIME) },
            label = { Text("Giờ cụ thể") },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DurationSection(
    minutes: Int,
    onMinutesChange: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Thời lượng", style = MaterialTheme.typography.titleMedium)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DurationPresets.forEach { preset ->
                FilterChip(
                    selected = minutes == preset,
                    onClick = { onMinutesChange(preset) },
                    label = { Text("$preset phút") },
                )
            }
        }

        Text("$minutes phút", style = MaterialTheme.typography.headlineSmall)

        Slider(
            value = minutes.toFloat(),
            onValueChange = { onMinutesChange(it.toInt()) },
            valueRange = 1f..120f,
        )
    }
}

@Composable
private fun TimeSection(
    timeText: String,
    hour: Int,
    minute: Int,
    onTimePicked: (Int, Int) -> Unit,
) {
    val context = LocalContext.current

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Giờ báo", style = MaterialTheme.typography.titleMedium)
        Text(timeText, style = MaterialTheme.typography.displaySmall)
        OutlinedButton(
            onClick = {
                TimePickerDialog(
                    context,
                    { _, h, m -> onTimePicked(h, m) },
                    hour,
                    minute,
                    true, // định dạng 24 giờ
                ).show()
            },
        ) {
            Text("Chọn giờ")
        }
    }
}

@Composable
private fun QuickAlarmSection(
    enabled: Set<Int>,
    onToggle: (Int, Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Báo thức nhanh", style = MaterialTheme.typography.titleMedium)

        Card {
            Column {
                QuickAlarmMinutes.forEach { minutes ->
                    ListItem(
                        headlineContent = { Text("$minutes phút") },
                        supportingContent = { Text("Nhắc sau $minutes phút kể từ bây giờ") },
                        trailingContent = {
                            Switch(
                                checked = minutes in enabled,
                                onCheckedChange = { onToggle(minutes, it) },
                            )
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

// ------------------------------------------------------------------
// Preview — xem UI ngay trong Android Studio, không cần chạy app
// ------------------------------------------------------------------

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun DashboardScreenPreview() {
    NeuroLoopComposeTheme(darkTheme = false) {
        DashboardScreen(
            state = DashboardUiState(enabledQuickAlarms = setOf(15)),
            snackbarHostState = remember { SnackbarHostState() },
            onScheduleTypeChange = {},
            onDurationChange = {},
            onSpecificTimeChange = { _, _ -> },
            onQuickAlarmToggle = { _, _ -> },
            onScheduleClick = {},
            onExactAlarmDialogDismiss = {},
            onOpenExactAlarmSettings = {},
        )
    }
}
```

Điểm học được ở file này:
- **Hoisting**: `DashboardScreen` không biết holder.
- **`when` trên enum** để chọn nhánh UI.
- **`forEach` trong composable** để sinh danh sách ngắn (danh sách dài mới cần `LazyColumn`).
- **`LaunchedEffect`** cho Snackbar (side-effect), như `BlocListener`.
- `holder::onDurationChange` là tham chiếu hàm — truyền làm callback.
- `TimePickerDialog` là dialog của Android View, gọi từ Compose qua `LocalContext`.

---

## Bước 6 — PlatformView + Factory

### `DashboardPlatformView.kt`

```kotlin
package com.neuroloop.neuroloop.dashboard

import android.content.Context
import android.view.View
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import io.flutter.plugin.platform.PlatformView

class DashboardPlatformView(
    context: Context,
    params: Map<*, *>?,
) : PlatformView {

    // Context của PlatformView thường là Activity; giữ appContext cho holder sống lâu.
    private val holder = DashboardStateHolder(context.applicationContext)

    private val isDark = params?.get("isDark") as? Boolean ?: false

    private val composeView = ComposeView(context).apply {
        // Hủy composition khi view bị tháo khỏi cửa sổ — đúng với vòng đời PlatformView.
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        setContent {
            NeuroLoopComposeTheme(darkTheme = isDark) {
                DashboardRoot(holder = holder)
            }
        }
    }

    override fun getView(): View = composeView

    override fun dispose() {
        composeView.disposeComposition()
    }
}
```

### `DashboardViewFactory.kt`

```kotlin
package com.neuroloop.neuroloop.dashboard

import android.content.Context
import io.flutter.plugin.common.StandardMessageCodec
import io.flutter.plugin.platform.PlatformView
import io.flutter.plugin.platform.PlatformViewFactory

class DashboardViewFactory : PlatformViewFactory(StandardMessageCodec.INSTANCE) {

    override fun create(context: Context, viewId: Int, args: Any?): PlatformView {
        return DashboardPlatformView(context, args as? Map<*, *>)
    }

    companion object {
        const val VIEW_TYPE = "neuroloop/dashboard"
    }
}
```

> Vì sao `holder` dùng `context.applicationContext`? `TimePickerDialog` ở UI vẫn dùng `LocalContext` (Activity). Còn holder chỉ cần gọi AlarmManager/`startActivity` nên context ứng dụng là đủ và **không giữ Activity** gây rò rỉ.

---

## Bước 7 — Đăng ký factory trong `MainActivity`

Trong `configureFlutterEngine(...)`, ngay sau `super.configureFlutterEngine(flutterEngine)`:

```kotlin
flutterEngine.platformViewsController.registry.registerViewFactory(
    DashboardViewFactory.VIEW_TYPE,
    DashboardViewFactory(),
)
```

Và thêm import: `com.neuroloop.neuroloop.dashboard.DashboardViewFactory`.

Bạn **có thể giữ nguyên** các case alarm trong MethodChannel — chúng vẫn dùng được cho phần Flutter còn lại.

---

## Bước 8 — Phía Flutter: hiển thị `AndroidView`

Tạo file mới `app/lib/features/dashboard/presentation/dashboard_compose_view.dart`:

```dart
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

/// Nhúng màn Dashboard viết bằng Jetpack Compose (chỉ Android).
class DashboardComposeView extends StatelessWidget {
  const DashboardComposeView({super.key});

  static const _viewType = 'neuroloop/dashboard';

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;

    return AndroidView(
      // key theo theme: đổi sáng/tối → tạo lại view với creationParams mới.
      key: ValueKey('dashboard-compose-$isDark'),
      viewType: _viewType,
      creationParams: <String, dynamic>{'isDark': isDark},
      creationParamsCodec: const StandardMessageCodec(),
    );
  }
}
```

Sửa `dashboard_view.dart` (đổi tên `DashboardView` cũ thành class fallback). Cách ít xáo trộn nhất — thêm **bộ chọn nền tảng** trong router. Sửa `app/lib/core/router/app_router.dart`, hàm `_dashboardBranch`:

```dart
import 'dart:io' show Platform;
import 'package:flutter/foundation.dart' show kIsWeb;
import 'package:neuroloop/features/dashboard/presentation/dashboard_compose_view.dart';

// ...
GoRoute(
  path: AppRoutes.dashboard,
  builder: (context, state) {
    final useCompose = !kIsWeb && Platform.isAndroid;

    if (useCompose) {
      // Compose lo hết UI + logic → không cần DashboardScope/AlarmBloc.
      return const Scaffold(
        body: SafeArea(child: DashboardComposeView()),
      );
    }

    return const DashboardScope(child: DashboardView()); // fallback iOS/web/desktop
  },
),
```

Điểm cần lưu ý:
- `Platform.isAndroid` từ `dart:io` — **không** dùng trên web (nên kiểm tra `kIsWeb` trước; `defaultTargetPlatform == TargetPlatform.android` là cách an toàn không cần `dart:io`).
- Giữ file `DashboardView` cũ: iOS/web vẫn dùng được, và bạn có thể so sánh hai bản.
- `SafeArea` ở Flutter xử lý status bar; Compose không cần tự thêm inset.

---

## Bước 9 — Chạy & kiểm tra

```powershell
cd K:\my_project\neuroloop\app
flutter clean
flutter run --flavor dev -t lib/main/main_dev.dart
```

Checklist kiểm thử thủ công:

- [ ] Tab Dashboard hiển thị UI Compose (nền, chip, slider mượt)
- [ ] Đổi giữa "Sau bao lâu" / "Giờ cụ thể"
- [ ] Bấm chip 15 phút → thanh trượt nhảy tới 15
- [ ] "Đặt báo thức" lần đầu: nếu Android 12+ chưa cấp quyền → hộp thoại → Mở cài đặt
- [ ] Sau khi cấp quyền: "Đặt báo thức" 1 phút → Snackbar "Đã đặt báo thức" → đúng giờ thông báo hiện
- [ ] Bật/tắt công tắc báo thức nhanh
- [ ] Chuyển sang tab khác rồi quay lại: UI vẫn hiển thị
- [ ] Đổi dark mode trong Settings: Dashboard đổi màu theo
- [ ] Xoay màn hình, không crash
- [ ] Tab Books/PDF/Habits vẫn chạy bình thường (channel PDF còn hoạt động)

Lệnh xem log lỗi:

```powershell
adb logcat -s AndroidRuntime flutter
```

---

## Kiến trúc cuối cùng

```
app/android/app/src/main/kotlin/com/neuroloop/neuroloop/
├─ MainActivity.kt                 ← FlutterFragmentActivity + registerViewFactory
├─ alarm/AlarmManagerHelper.kt     ← (cũ) dùng lại trực tiếp
├─ pdf/...                         ← (cũ)
└─ dashboard/                      ← MỚI
   ├─ DashboardViewFactory.kt      ← cầu nối Flutter → Kotlin
   ├─ DashboardPlatformView.kt     ← giữ ComposeView + vòng đời
   ├─ DashboardStateHolder.kt      ← state + logic (không biết Compose)
   ├─ DashboardUiState.kt          ← data class state
   ├─ DashboardScreen.kt           ← UI Compose
   └─ NeuroLoopComposeTheme.kt     ← theme

app/lib/features/dashboard/presentation/
├─ dashboard_compose_view.dart     ← MỚI: AndroidView
└─ dashboard_view.dart             ← (cũ) giữ làm fallback
```

## Mở rộng (làm tiếp khi đã quen)

1. **Đồng bộ theme động**: thêm channel riêng `neuroloop/dashboard_$viewId` với method `setDarkMode` (bài 09, mục 8) để không phải tạo lại view.
2. **Lưu trạng thái**: ghi `enabledQuickAlarms` vào `SharedPreferences` (Kotlin) để mở lại app vẫn đúng.
3. **Danh sách báo thức đã đặt**: thêm `LazyColumn` + nút xóa dùng `AlarmManagerHelper.cancel`.
4. **Test**: viết unit test cho `DashboardStateHolder` (đưa `AlarmManagerHelper` sau một `interface AlarmScheduler` để giả lập).
5. **Gửi sự kiện về Flutter** bằng EventChannel khi đặt báo thức xong.
6. **Dùng `ViewModel`** nếu sau này tách Dashboard thành Activity Compose riêng.

⬅️ [09](09-nhung-compose-vao-flutter.md) · ➡️ [11 — Lỗi thường gặp](11-loi-thuong-gap.md)
