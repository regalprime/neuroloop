# 04 — Coroutines & Flow (đối chiếu Future / Stream / Bloc)

Đây là bài **quan trọng nhất** của Phần I. Đồng hồ đọc/ghi đĩa, chờ hệ thống, cập nhật UI mỗi giây — tất cả đều bất đồng bộ.

Bản cơ bản hơn: [kotlin-guide/04](../kotlin-guide/04-coroutines-va-flow.md).

## 1. `suspend fun` ≈ `Future` + `async/await`

```kotlin
suspend fun saveSession(session: TimerSession) {
    dataStore.edit { ... }          // ghi đĩa — có thể mất vài ms
}

// gọi:
repository.saveSession(TimerSession.Idle)   // KHÔNG có chữ await
```

```dart
Future<void> saveSession(TimerSession s) async { await dataStore.edit(...); }
await repository.saveSession(Idle());
```

| | Dart | Kotlin |
|---|---|---|
| Đánh dấu hàm bất đồng bộ | `async`, trả `Future<T>` | `suspend`, trả thẳng `T` |
| Chờ kết quả | `await` | **tự động** — cứ gọi như hàm thường |
| Gọi từ code không bất đồng bộ | được (bỏ await) | ❌ **chỉ** gọi được từ `suspend` khác hoặc trong coroutine |

Quy tắc thứ ba là chỗ người mới hay vấp:

```kotlin
fun onClick() {
    repository.saveSession(Idle)   // ❌ lỗi: Suspend function should be called only from a coroutine
}
fun onClick() {
    viewModelScope.launch { repository.saveSession(Idle) }   // ✅ mở một coroutine
}
```

## 2. Coroutine, `launch`, scope

**Coroutine** = một "luồng công việc nhẹ" có thể tạm dừng (suspend) mà không chặn thread. `launch` mở một coroutine trong một **scope**.

```kotlin
viewModelScope.launch {      // coroutine sống cùng ViewModel
    pauseTimer()
}
```

**Scope** quyết định coroutine **sống bao lâu**. Scope bị huỷ → mọi coroutine trong đó bị huỷ. Không bao giờ rò rỉ.

| Scope | Sống đến khi | Dùng trong đồng hồ |
|---|---|---|
| `viewModelScope` | ViewModel bị huỷ (rời màn hình hẳn) | `AlarmClockViewModel`, `RingingViewModel` |
| `LaunchedEffect` | composable rời khỏi màn hình | thu effect trong `AlarmClockRoute` |
| `CoroutineScope(SupervisorJob() + ...)` tự tạo | bạn gọi `scope.cancel()` | `AlarmRingingService` (huỷ ở `onDestroy`) |
| `@ApplicationScope` (Hilt cung cấp) | cả đời app | các BroadcastReceiver |
| `GlobalScope` | không bao giờ | ❌ **không dùng** |

Dart không có khái niệm scope; một `Future` cứ chạy đến hết dù widget đã dispose — đó là lý do Flutter hay có lỗi "setState() called after dispose()". Kotlin giải quyết tận gốc bằng **structured concurrency**.

### `SupervisorJob` là gì?

```kotlin
CoroutineScope(SupervisorJob() + Dispatchers.Default)
```

Mặc định, một coroutine con lỗi sẽ huỷ **cả scope** và anh em của nó. `SupervisorJob` nói "con nào lỗi thì con đó chết thôi". Dùng cho scope sống lâu (service, app) — một lần đọc đĩa lỗi không được làm chết cả service.

## 3. Dispatcher — chạy trên thread nào

| Dispatcher | Thread | Dùng cho |
|---|---|---|
| `Dispatchers.Main` | UI thread | cập nhật UI (`viewModelScope` mặc định dùng cái này) |
| `Dispatchers.IO` | pool cho I/O | đọc/ghi file, mạng |
| `Dispatchers.Default` | pool cho CPU | tính toán nặng |

Bạn sẽ thấy code đồng hồ **gần như không** gọi `withContext(Dispatchers.IO)`. Vì sao? DataStore **tự** chuyển sang IO bên trong. Quy tắc senior: *hàm suspend phải "main-safe"* — ai gọi từ Main cũng an toàn; lớp nào chạm I/O thì lớp đó tự chuyển dispatcher.

Dart chạy một isolate đơn luồng, không có khái niệm này (trừ `compute()`).

## 4. `goAsync()` + scope ứng dụng — coroutine trong BroadcastReceiver

```kotlin
override fun onReceive(context: Context, intent: Intent) {
    val pending = goAsync()            // "đừng giết tôi ngay khi onReceive return"
    appScope.launch {
        try {
            onAlarmFired()             // suspend: đọc DataStore, bật chuông
        } finally {
            pending.finish()           // "xong rồi" — luôn gọi, kể cả khi lỗi
        }
    }
}
```

`onReceive` chạy trên Main và hệ thống có thể giết process ngay khi nó return. `goAsync()` xin thêm thời gian (~10 giây). Mẫu `try { } finally { finish() }` là chuẩn — quên `finish()` là ANR.

## 5. Flow ≈ Stream

```kotlin
val session: Flow<TimerSession>          // dòng giá trị theo thời gian
```

```dart
Stream<TimerSession> get session;
```

| | Dart Stream | Kotlin Flow |
|---|---|---|
| Tạo | `async*` + `yield` | `flow { emit(x) }` |
| Nghe | `.listen()` / `await for` | `.collect { }` (suspend) |
| Lấy giá trị đầu | `await stream.first` | `flow.first()` |
| Biến đổi | `.map`, `.where`, `.distinct()` | `.map`, `.filter`, `.distinctUntilChanged()` |
| Lạnh/nóng | single-subscription vs broadcast | **cold** Flow vs **hot** StateFlow/SharedFlow |

### Flow lạnh (cold)

```kotlin
private val ticker: Flow<Long> = flow {
    while (true) {
        emit(clock.nowMillis())
        delay(1_000)
    }
}
```

Flow lạnh **không chạy gì** cho đến khi có người `collect`. Ngừng collect → vòng lặp dừng. `while(true)` ở đây an toàn vì `delay` là điểm huỷ: scope bị huỷ thì `delay` ném `CancellationException` và thoát.

```dart
Stream<int> ticker() async* { while (true) { yield clock.now(); await Future.delayed(Duration(seconds: 1)); } }
```

### Toán tử dùng trong đồng hồ

```kotlin
dataStore.data
    .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }  // xử lý lỗi
    .map { prefs -> TimerPreferences.readSession(prefs) }                       // đổi kiểu
    .distinctUntilChanged()                                                     // bỏ giá trị trùng liên tiếp
```

`distinctUntilChanged()` quan trọng: DataStore phát lại mỗi khi **bất kỳ** key nào đổi (vd. lưu cài đặt). Không có nó, `session` phát lại giá trị y hệt → UI vẽ lại vô ích.

## 6. StateFlow — "giá trị hiện tại" (≈ state của Bloc / ValueNotifier)

```kotlin
private val screenState = MutableStateFlow(ScreenState())   // có giá trị khởi đầu

screenState.value                                    // đọc ngay
screenState.update { it.copy(selectedTab = tab) }    // sửa an toàn (atomic)
```

```dart
final screenState = ValueNotifier(ScreenState());
screenState.value = screenState.value.copyWith(selectedTab: tab);
// hoặc trong Bloc: emit(state.copyWith(selectedTab: tab));
```

- Luôn có giá trị → UI vẽ được ngay.
- Chỉ phát khi giá trị **khác** giá trị cũ (so bằng `equals` — đó là lý do state là `data class`).
- Dùng `update { }` thay vì `value = value.copy(...)`: nếu hai coroutine cùng sửa, `update` không làm mất cập nhật.

**Mẫu chuẩn:** `private val _x = MutableStateFlow(...)` bên trong, lộ ra ngoài `val x: StateFlow<...> = _x.asStateFlow()` — người ngoài chỉ đọc, không sửa được. (Bloc: chỉ bloc được `emit`.)

## 7. `combine` + `stateIn` — xương sống của ViewModel

```kotlin
val uiState: StateFlow<AlarmClockUiState> = combine(
    repository.session,            // Flow<TimerSession>
    repository.pomodoroSettings,   // Flow<PomodoroSettings>
    repository.lastNapMinutes,     // Flow<Int>
    screenState,                   // StateFlow<ScreenState>
    ticker,                        // Flow<Long>
) { session, settings, lastNap, screen, now ->
    AlarmClockUiState(session = session, nowMillis = now, ...)
}.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = AlarmClockUiState(),
)
```

- `combine`: **bất kỳ** nguồn nào phát giá trị mới → chạy lại lambda với giá trị mới nhất của **tất cả** nguồn. Ticker nhảy mỗi giây → `uiState` mới mỗi giây → đồng hồ đếm ngược. Người dùng bấm tab → `screenState` đổi → `uiState` mới.
- `stateIn`: biến Flow lạnh thành StateFlow nóng mà UI nghe được.
- `WhileSubscribed(5_000)`: chỉ chạy khi có ít nhất một người nghe; người cuối rời đi thì **đợi 5 giây** rồi mới dừng. 5 giây đủ để xoay màn hình (UI huỷ rồi tạo lại) mà không phải khởi động lại mọi thứ, và khi app ra nền thì ticker dừng — không tốn pin.

Dart/Bloc tương đương thô:

```dart
// rxdart
final uiState = Rx.combineLatest5(session, settings, lastNap, screen, ticker, (a, b, c, d, e) => UiState(...));
```

> Trong Bloc bạn **đẩy** state (`emit`) từ handler. Trong kiểu "ViewModel + StateFlow" này, state được **suy ra** (derive) từ các nguồn dữ liệu. Ưu điểm: không bao giờ có chuyện "quên emit" làm UI lệch với dữ liệu thật.

## 8. Channel — sự kiện một lần (effect)

```kotlin
private val _effects = Channel<AlarmClockEffect>(Channel.BUFFERED)
val effects: Flow<AlarmClockEffect> = _effects.receiveAsFlow()

_effects.send(AlarmClockEffect.OpenPermissionSettings(AlarmPermission.EXACT_ALARM))
```

Vì sao không nhét "mở cài đặt" vào `UiState`? Vì state được **phát lại** cho người nghe mới (xoay màn hình → mở cài đặt lần nữa!). Effect phải xảy ra **đúng một lần**. `Channel` giao mỗi phần tử cho **một** người nhận, và giữ lại (BUFFERED) nếu chưa ai nghe.

Bloc tương đương: `BlocListener` + state có cờ, hoặc một `StreamController` riêng cho side-effect.

## 9. `first()` — lấy một lần rồi thôi

```kotlin
val running = repository.session.first() as? TimerSession.Running ?: return
```

Use case không cần **nghe mãi**, chỉ cần "trạng thái bây giờ là gì". `first()` collect, lấy giá trị đầu, rồi huỷ. Dart: `await stream.first`.

## 10. Huỷ (cancellation) — điều mọi senior đều phải biết

- Coroutine bị huỷ bằng cách ném `CancellationException` tại điểm suspend tiếp theo (`delay`, `emit`, `first()`…).
- **Đừng nuốt** `CancellationException`: `catch (e: Exception)` trong coroutine nên ném lại nếu là `CancellationException`.
- `finally` vẫn chạy khi bị huỷ → dọn dẹp ở đó (như `pending.finish()`).

## Bảng tổng kết

| Nhu cầu | Dart | Kotlin |
|---|---|---|
| Một giá trị bất đồng bộ | `Future<T>` | `suspend fun(): T` |
| Dòng giá trị | `Stream<T>` | `Flow<T>` |
| Giá trị hiện tại có theo dõi | `ValueNotifier` / Bloc state | `StateFlow<T>` |
| Sự kiện một lần | `StreamController` | `Channel` / `SharedFlow` |
| Gộp nhiều nguồn | `rxdart.combineLatest` | `combine` |
| Huỷ khi rời màn hình | tự quản lý `StreamSubscription` | scope tự huỷ |

## Bài tập

1. Viết `fun countdown(from: Int): Flow<Int>` phát `from, from-1, … 0` mỗi giây. Collect trong `runBlocking` và in ra.
2. Tạo `MutableStateFlow(0)`, launch 1000 coroutine cùng `update { it + 1 }`. In kết quả. Thử lại với `value = value + 1` — có ra 1000 không?
3. Đọc `AlarmClockViewModel.uiState` (bài 14) và vẽ ra giấy: nguồn nào phát → lambda chạy lại → UI đổi gì.

Đi tiếp: [05 — Clean Architecture + MVVM](05-kien-truc-clean-mvvm.md)
