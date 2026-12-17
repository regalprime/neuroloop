# 07 — State trong Compose

Đây là bài quan trọng nhất của phần UI. Nếu hiểu bài này, bạn viết được mọi màn hình.

## 1. State cục bộ: `remember` + `mutableStateOf`

```kotlin
@Composable
fun Counter() {
    var count by remember { mutableStateOf(0) }

    Button(onClick = { count++ }) {
        Text("Đã bấm $count lần")
    }
}
```

| Thành phần | Ý nghĩa |
|------------|---------|
| `mutableStateOf(0)` | Hộp chứa giá trị; **đổi giá trị → Compose recompose** các chỗ đọc nó |
| `remember { }` | Ghi nhớ giá trị qua các lần recompose (nếu không, mỗi lần vẽ lại sẽ về 0) |
| `by` | Cú pháp delegate để dùng `count` như biến thường thay vì `count.value` |

Import cần: `androidx.compose.runtime.getValue` và `setValue` (Android Studio tự gợi ý).

Giống `setState`, nhưng thay vì gọi hàm, bạn **gán biến**.

### `rememberSaveable` — sống sót qua tạo lại Activity / xoay màn hình

```kotlin
var minutes by rememberSaveable { mutableStateOf(25) }
```

Dùng cho state nhập liệu của người dùng. Chỉ lưu được kiểu đơn giản (Int, String, Bundle…). Với data class cần `Saver` hoặc `@Parcelize`.

## 2. State hoisting — nâng state lên

Đây là mẫu thiết kế cốt lõi: composable **không giữ state**, nhận **giá trị + callback**. Giống `StatelessWidget` + truyền `value` và `onChanged`.

```kotlin
// ❌ Giữ state bên trong — khó tái sử dụng, khó test
@Composable
fun DurationSlider() {
    var v by remember { mutableStateOf(25f) }
    Slider(value = v, onValueChange = { v = it }, valueRange = 1f..120f)
}

// ✅ Hoisted — giá trị đi xuống, sự kiện đi lên
@Composable
fun DurationSlider(
    minutes: Int,
    onMinutesChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text("$minutes phút")
        Slider(
            value = minutes.toFloat(),
            onValueChange = { onMinutesChange(it.toInt()) },
            valueRange = 1f..120f,
        )
    }
}
```

> **State đi xuống, event đi lên** (Unidirectional Data Flow). Đây chính là tinh thần của Bloc: UI chỉ hiển thị state và phát event.

## 3. Mô hình đề xuất cho một màn hình (hợp với Dashboard)

```
            ┌────────────────────────────┐
 sự kiện →  │  StateHolder / ViewModel   │  → StateFlow<UiState>
 (onClick)  │  - giữ UiState (data class)│
            │  - hàm onXxx() cập nhật    │
            │  - gọi AlarmManagerHelper  │
            └────────────────────────────┘
                         ▲  │
        onDurationChange │  │ collectAsState()
                         │  ▼
            ┌────────────────────────────┐
            │  DashboardScreen(state,    │   ← composable "stateless":
            │       onXxx = { ... })     │     dễ Preview, dễ test
            └────────────────────────────┘
```

### Bước 1 — `UiState` là data class bất biến

```kotlin
data class DashboardUiState(
    val scheduleType: ScheduleType = ScheduleType.AFTER_DURATION,
    val durationMinutes: Int = 25,
    val specificTime: LocalTime = LocalTime.of(8, 0),
    val isScheduling: Boolean = false,
    val message: String? = null,          // thông báo một lần (snackbar)
    val needsExactAlarmPermission: Boolean = false,
)
```

### Bước 2 — Holder giữ state

```kotlin
class DashboardStateHolder(private val appContext: Context) {
    private val _state = MutableStateFlow(DashboardUiState())
    val state: StateFlow<DashboardUiState> = _state

    fun onDurationChange(minutes: Int) {
        _state.update { it.copy(durationMinutes = minutes.coerceIn(1, 120)) }
    }
}
```

### Bước 3 — UI đọc state

```kotlin
@Composable
fun DashboardRoot(holder: DashboardStateHolder) {
    val state by holder.state.collectAsState()      // chuyển Flow → State của Compose
    DashboardScreen(
        state = state,
        onDurationChange = holder::onDurationChange,
    )
}
```

Nên tách 2 tầng:
- `DashboardRoot` — biết holder, đọc state (tầng "stateful").
- `DashboardScreen(state, onXxx…)` — chỉ nhận data + callback (tầng "stateless", có `@Preview`).

## 4. ViewModel hay StateHolder thường?

| | `ViewModel` (androidx) | `StateHolder` tự viết |
|---|------------------------|----------------------|
| Sống sót qua xoay màn hình | ✅ tự động | ❌ tự quản lý |
| Có `viewModelScope` | ✅ | ❌ tự tạo scope |
| Trong **PlatformView** của Flutter | ⚠️ `viewModel()` sẽ gắn vào **Activity** → mọi PlatformView dùng chung 1 instance | ✅ gắn với vòng đời PlatformView |

Vì Dashboard của bạn nhúng qua PlatformView (bài 09), ta dùng **StateHolder tự viết** — đơn giản và đúng vòng đời. Nếu bạn viết app Android thuần sau này, hãy dùng `ViewModel` (`androidx.lifecycle:lifecycle-viewmodel-compose`):

```kotlin
class DashboardViewModel : ViewModel() {
    private val _state = MutableStateFlow(DashboardUiState())
    val state = _state.asStateFlow()
    fun onDurationChange(m: Int) = _state.update { it.copy(durationMinutes = m) }
}

@Composable
fun DashboardRoute(vm: DashboardViewModel = viewModel()) {
    val state by vm.state.collectAsState()
    DashboardScreen(state, vm::onDurationChange)
}
```

## 5. Side-effect trong Compose

Composable có thể chạy lại bất kỳ lúc nào, nên "việc có tác dụng phụ" phải đặt đúng API:

### a) Phản ứng với **hành động người dùng** → đặt trong callback

```kotlin
Button(onClick = { holder.onScheduleClick() }) { Text("Đặt báo thức") }
```

### b) Chạy khi composable **vào màn hình** hoặc khi **key đổi** → `LaunchedEffect`

```kotlin
LaunchedEffect(state.message) {
    state.message?.let {
        snackbarHostState.showSnackbar(it)
        holder.onMessageShown()          // xóa message để không hiện lại
    }
}
```

`LaunchedEffect(key)` chạy coroutine; khi `key` đổi nó hủy lần cũ và chạy lại. `LaunchedEffect(Unit)` = chạy một lần.

Tương đương `BlocListener` trong Flutter của bạn — xem `dashboard_view.dart`:

```dart
listener: (context, state) {
  if (state.status == AlarmStatus.scheduled) { showSnackBar(...) }
}
```

### c) Cần dọn dẹp khi rời đi → `DisposableEffect`

```kotlin
DisposableEffect(Unit) {
    val receiver = registerSomething()
    onDispose { unregister(receiver) }
}
```

### d) Cần scope để gọi `suspend` từ callback → `rememberCoroutineScope`

```kotlin
val scope = rememberCoroutineScope()
Button(onClick = { scope.launch { snackbarHostState.showSnackbar("Xong") } }) { ... }
```

### e) Lấy Context

```kotlin
val context = LocalContext.current
```

## 6. Một số bẫy kinh điển

| Lỗi | Nguyên nhân | Cách sửa |
|-----|-------------|----------|
| UI không cập nhật dù đã đổi biến | Dùng `var x = 0` thường thay vì `mutableStateOf` | Dùng `remember { mutableStateOf }` hoặc StateFlow |
| Giá trị bị reset khi vẽ lại | Quên `remember` | Bọc `remember` |
| Snackbar hiện lặp vô hạn | Message không được "tiêu thụ" | Xóa message sau khi hiển thị (`onMessageShown`) |
| Sửa `MutableList` nhưng UI không đổi | Compose không thấy thay đổi nội bộ | Dùng `List` bất biến + tạo list mới, hoặc `mutableStateListOf` |
| Crash `IllegalStateException` khi gọi `collectAsState` | Thiếu import/dependency `runtime` | Kiểm tra dependency (bài 10) |

## Bài tập

1. Tạo `@Composable fun ToggleCard()` giữ state `enabled` bằng `remember`, hiển thị Switch + chữ "Bật"/"Tắt".
2. Refactor nó theo hoisting: `ToggleCard(enabled, onEnabledChange)`, rồi viết composable cha giữ state.
3. Tạo `CounterHolder` với `StateFlow<Int>` + `collectAsState()` hiển thị trong composable, có nút `+` và `-` (không xuống dưới 0).

⬅️ [06](06-jetpack-compose.md) · ➡️ [08 — Tích hợp Flutter ↔ Kotlin](08-tich-hop-flutter-kotlin.md)
