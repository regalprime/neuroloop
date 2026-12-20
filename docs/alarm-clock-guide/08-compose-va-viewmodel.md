# 08 — Jetpack Compose + ViewModel: UiState, Event, Effect

Cơ bản Compose (Column, Row, Modifier, remember…) đã có ở [kotlin-guide/06](../kotlin-guide/06-jetpack-compose.md) và [07](../kotlin-guide/07-state-trong-compose.md). Bài này tập trung vào **cách tổ chức một màn hình chuẩn production**: ViewModel nói chuyện với UI thế nào.

## 1. Compose trong 60 giây (cho dân Flutter)

| Flutter | Compose |
|---|---|
| `class X extends StatelessWidget { build() }` | `@Composable fun X()` |
| `Column(children: [...])` | `Column { ... }` (trailing lambda) |
| `Padding`, `SizedBox`, `Container`… lồng nhau | `Modifier.padding().size().background()` xâu chuỗi |
| `Expanded(child: …)` | `Modifier.weight(1f)` |
| `SizedBox(height: 12)` | `Spacer(Modifier.height(12.dp))` |
| `setState` / `StatefulWidget` | `remember { mutableStateOf(...) }` |
| `ThemeData` / `Theme.of(context)` | `MaterialTheme(colorScheme=…)` / `MaterialTheme.colorScheme` |
| `CustomPainter` | `Canvas { drawArc(...) }` |
| `Text(AppLocalizations.of(context).x)` | `Text(stringResource(R.string.x))` |

**Recomposition** ≈ rebuild: khi state được đọc trong composable đổi, Compose gọi lại hàm đó. Giống Flutter, đừng làm việc nặng hay gọi API trong thân composable.

**Thứ tự Modifier có ý nghĩa**: `Modifier.padding(16.dp).background(c)` ≠ `Modifier.background(c).padding(16.dp)` (cái sau tô màu cả phần padding). Đọc từ trái sang phải như lớp bọc từ ngoài vào trong.

## 2. Ba hợp đồng giữa UI và ViewModel

```kotlin
data class AlarmClockUiState(...)          // ViewModel → UI : "vẽ cái này"
sealed interface AlarmClockEvent { ... }   // UI → ViewModel : "người dùng vừa làm cái này"
sealed interface AlarmClockEffect { ... }  // ViewModel → UI : "làm việc này MỘT LẦN"
```

Đặt Event và Effect chung một file `AlarmClockContract.kt` — mở một file là thấy toàn bộ "giao kèo" của màn hình.

### UiState — ảnh chụp đầy đủ

```kotlin
data class AlarmClockUiState(
    val isLoading: Boolean = true,
    val selectedTab: AlarmClockTab = AlarmClockTab.NAP,
    val session: TimerSession = TimerSession.Idle,
    val nowMillis: Long = 0L,
    val pomodoroSettings: PomodoroSettings = PomodoroSettings(),
    val customNapMinutes: Int = 20,
    val missingPermissions: Set<AlarmPermission> = emptySet(),
    val pendingStart: PendingStart? = null,      // != null → hiện hộp thoại "Thay phiên?"
) {
    val remainingMillis: Long get() = ...
    val progress: Float get() = ...
}
```

Nguyên tắc:
- **Mọi thứ** màn hình cần đều có trong state. Không có biến "lén" trong composable (trừ thứ thuần giao diện như trạng thái cuộn).
- Giá trị mặc định cho mọi trường → `AlarmClockUiState()` là state hợp lệ (dùng làm `initialValue`, và cho `@Preview`).
- Logic hiển thị (còn bao nhiêu ms, tiến độ %) là **getter trong state** → test được bằng unit test, không cần UI.
- Hộp thoại cũng là state (`pendingStart`). Xoay màn hình → hộp thoại vẫn còn. Đây là khác biệt với `showDialog()` của Flutter.

### Event — mọi thứ người dùng làm được

```kotlin
sealed interface AlarmClockEvent {
    data class StartNap(val minutes: Int) : AlarmClockEvent
    data object StartPomodoro : AlarmClockEvent
    data object Pause : AlarmClockEvent
    ...
}

fun onEvent(event: AlarmClockEvent) {
    when (event) {
        is AlarmClockEvent.StartNap -> requestStart(PendingStart.Nap(event.minutes))
        AlarmClockEvent.Pause -> viewModelScope.launch { pauseTimer() }
        ...
    }
}
```

UI chỉ cần **một** callback `onEvent: (AlarmClockEvent) -> Unit`. Thêm nút mới → thêm một Event, trình biên dịch nhắc bạn xử lý trong `when`. Rất giống `bloc.add(Event)`.

Kiểu khác cũng phổ biến: mỗi hành động một hàm public (`fun onDismiss()`, `fun onSnooze()`) — `RingingViewModel` dùng kiểu này vì chỉ có 3 hành động. Cả hai đều "chuẩn"; chọn sealed Event khi màn hình có nhiều hành động.

### Effect — việc một lần

```kotlin
sealed interface AlarmClockEffect {
    data class OpenPermissionSettings(val permission: AlarmPermission) : AlarmClockEffect
}
```

Mở màn cài đặt, hiện Snackbar, điều hướng… không phải "trạng thái". Đi qua `Channel` (bài [04](04-coroutines-flow.md), mục 8).

## 3. Route và Screen

```kotlin
@Composable
fun AlarmClockRoute(viewModel: AlarmClockViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // … xử lý effect, quyền, vòng đời …
    AlarmClockScreen(state = state, onEvent = viewModel::onEvent, onFixPermission = fixPermission)
}

@Composable
fun AlarmClockScreen(
    state: AlarmClockUiState,
    onEvent: (AlarmClockEvent) -> Unit,
    onFixPermission: (AlarmPermission) -> Unit,
    modifier: Modifier = Modifier,
) { ... }
```

| | Route | Screen và các component |
|---|---|---|
| Biết ViewModel | ✅ | ❌ |
| Biết Context, quyền, lifecycle | ✅ | ❌ |
| `@Preview` được | ❌ | ✅ |
| Flutter tương đương | `BlocProvider` + `BlocConsumer` | widget nhận `state` qua constructor |

Quy ước Compose: mọi composable public nhận `modifier: Modifier = Modifier` làm **tham số tuỳ chọn đầu tiên** và áp nó cho phần tử gốc — để nơi gọi tuỳ chỉnh được kích thước/khoảng cách.

## 4. Thu thập state: `collectAsStateWithLifecycle`

```kotlin
val state by viewModel.uiState.collectAsStateWithLifecycle()
```

- Biến `StateFlow` thành `State<T>` mà Compose đọc được.
- **WithLifecycle**: tự ngừng thu khi app xuống nền (STOPPED) → `WhileSubscribed(5_000)` của ViewModel thấy không còn ai nghe → ticker dừng → không tốn pin.
- `by` là **property delegation**: `state` dùng như `AlarmClockUiState` trực tiếp, không cần `.value`. Cần `import androidx.compose.runtime.getValue`.

Flutter: `BlocBuilder<AlarmBloc, AlarmState>(builder: (context, state) => ...)`.

## 5. Side-effect trong Compose — chọn đúng công cụ

### `LaunchedEffect(key)` — chạy coroutine khi vào màn / khi key đổi

```kotlin
val currentFixPermission by rememberUpdatedState(fixPermission)
LaunchedEffect(viewModel) {
    viewModel.effects.collect { effect ->
        when (effect) {
            is AlarmClockEffect.OpenPermissionSettings -> currentFixPermission(effect.permission)
        }
    }
}
```

- Key = `viewModel`: chạy một lần trong suốt đời ViewModel; tự huỷ khi composable rời màn hình.
- `rememberUpdatedState`: lambda `fixPermission` được tạo lại mỗi lần recompose. Nếu dùng thẳng trong `LaunchedEffect` (không chạy lại), nó sẽ giữ **bản cũ**. `rememberUpdatedState` luôn trỏ tới bản mới nhất. Đây là bẫy kinh điển.

Flutter: `BlocListener(listener: (context, state) { ... })`.

### `DisposableEffect` — đăng ký & huỷ đăng ký

```kotlin
val lifecycleOwner = LocalLifecycleOwner.current
DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
        if (event == Lifecycle.Event.ON_RESUME) viewModel.onEvent(AlarmClockEvent.RefreshPermissions)
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }   // bắt buộc
}
```

Người dùng bấm "Cấp quyền" → sang màn cài đặt → bật → quay lại app (**ON_RESUME**) → kiểm tra quyền lại → thẻ cảnh báo biến mất. Flutter: `WidgetsBindingObserver.didChangeAppLifecycleState`.

### `rememberLauncherForActivityResult` — xin quyền runtime

```kotlin
val notificationLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission(),
) { granted ->
    if (!granted) context.startActivity(permissionSettingsIntent(context, AlarmPermission.NOTIFICATIONS))
    viewModel.onEvent(AlarmClockEvent.RefreshPermissions)
}
notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
```

Flutter: gói `permission_handler` → `Permission.notification.request()`.

### `produceState` — biến vòng lặp thành State

```kotlin
val now by produceState(initialValue = System.currentTimeMillis()) {
    while (true) { value = System.currentTimeMillis(); delay(1_000) }
}
```

Dùng ở màn reo để đồng hồ lớn nhảy phút. Thuần giao diện, không cần ViewModel.

### Bảng chọn

| Cần | Dùng |
|---|---|
| Phản ứng với bấm nút | gọi trong `onClick` — **không** cần effect |
| Thu Flow / chạy suspend khi vào màn | `LaunchedEffect(key)` |
| Đăng ký listener có huỷ | `DisposableEffect(key)` |
| Gọi suspend từ `onClick` | `rememberCoroutineScope()` (đồng hồ không cần vì ViewModel lo) |
| Giá trị cập nhật theo thời gian, thuần UI | `produceState` |

## 6. State hoisting — component "ngốc"

```kotlin
@Composable
fun NumberStepper(
    label: String,
    value: Int,
    range: IntRange,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) { ... }
```

`NumberStepper` không giữ giá trị — cha truyền `value` vào và nhận `onValueChange` ra. Cùng một component dùng cho 4 dòng cài đặt Pomodoro và ô tuỳ chỉnh Ngủ ngắn. Flutter: widget nhận `value` + `onChanged` (như `Slider`).

## 7. Vẽ tuỳ biến: Canvas

```kotlin
Canvas(modifier = Modifier.fillMaxSize()) {
    val stroke = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
    inset(stroke.width / 2) {
        drawArc(color = trackColor, startAngle = 0f, sweepAngle = 360f, useCenter = false, style = stroke)
        drawArc(color = progressColor, startAngle = -90f, sweepAngle = 360f * progress, useCenter = false, style = stroke)
    }
}
```

- Góc 0° là "3 giờ"; `-90f` là "12 giờ".
- `dp.toPx()` chỉ gọi được **bên trong** khối vẽ (cần mật độ màn hình).
- Màu lấy từ `MaterialTheme.colorScheme` **bên ngoài** `Canvas` (vì `MaterialTheme` là composable, còn khối vẽ thì không).

Flutter: `CustomPaint(painter: RingPainter(progress))` + `canvas.drawArc(...)`.

## 8. Chuỗi hiển thị: `strings.xml`

```xml
<string name="nap_will_ring_at">Sẽ reo lúc %1$s</string>
```
```kotlin
Text(stringResource(R.string.nap_will_ring_at, TimeFormat.clock(session.endAtMillis)))
```

- `%1$s` = tham số thứ 1 kiểu chuỗi; `%1$d` = số nguyên.
- Thêm `res/values-en/strings_alarm_clock.xml` → tự đổi tiếng Anh theo ngôn ngữ máy. Flutter: file `.arb` + `AppLocalizations`.
- Notification (không phải composable) dùng `context.getString(R.string.x)`.
- Enum → chuỗi qua extension trong `presentation/common/Labels.kt` (`PomodoroPhase.labelRes()`) — domain không biết `R.string`.

## 9. Preview

```kotlin
@Preview(showBackground = true, heightDp = 800)
@Composable
private fun NapRunningPreview() {
    AlarmClockTheme(darkTheme = true) {
        AlarmClockScreen(
            state = AlarmClockUiState(isLoading = false, session = TimerSession.Running(...), nowMillis = 450_000L),
            onEvent = {}, onFixPermission = {},
        )
    }
}
```

Mở file trong Android Studio → tab **Split/Design** → thấy UI ngay, không cần chạy app. Đây là phần thưởng của việc tách Screen khỏi ViewModel. (Preview không chạy được `hiltViewModel()` — vì vậy preview **Screen**, không preview Route.)

## 10. ViewModel trong ComposeView nhúng Flutter

`hiltViewModel()` tìm `ViewModelStoreOwner` gần nhất. Trong PlatformView, `AlarmClockPlatformView` gắn `MainActivity` làm owner:

```kotlin
setViewTreeLifecycleOwner(activity)
setViewTreeViewModelStoreOwner(activity)
setViewTreeSavedStateRegistryOwner(activity)
```

Hệ quả: ViewModel sống cùng `MainActivity` — chuyển qua tab khác của Flutter rồi quay lại vẫn là ViewModel cũ. Chi tiết ở bài [15](15-buoc-6-nhung-vao-flutter.md) và [kotlin-guide/09](../kotlin-guide/09-nhung-compose-vao-flutter.md).

## Bài tập

1. Thêm Event `ResetPomodoroSettings` đưa cài đặt về mặc định. Bạn phải sửa những file nào?
2. Thêm một `@Preview` cho trạng thái Pomodoro `Paused` ở phiên 3/4.
3. Vì sao `pendingStart` nằm trong `UiState` còn `OpenPermissionSettings` lại là Effect? Viết lý do bằng một câu.

Đi tiếp: [09 — Kiểm thử](09-kiem-thu.md)
