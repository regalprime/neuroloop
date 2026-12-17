# 04 — Coroutines & Flow

Coroutines là cách Kotlin làm bất đồng bộ. Nếu bạn quen `async/await`, `Future`, `Stream` của Dart thì đây là bản tương đương.

| Dart | Kotlin |
|------|--------|
| `Future<T>` + `async/await` | `suspend fun` + coroutine |
| `Stream<T>` | `Flow<T>` |
| `StreamController` | `MutableSharedFlow` / `MutableStateFlow` |
| `Isolate` / `compute` | `Dispatchers.Default` / `Dispatchers.IO` |
| `Timer` / `Future.delayed` | `delay()` |

Dự án đã có sẵn dependency: `kotlinx-coroutines-android:1.8.1` trong `app/android/app/build.gradle`.

## 1. `suspend fun`

```kotlin
suspend fun loadName(): String {
    delay(1000)          // tạm dừng 1s KHÔNG chặn thread
    return "NeuroLoop"
}
```

- `suspend` = hàm có thể tạm dừng; chỉ gọi được từ hàm `suspend` khác hoặc trong một coroutine.
- Không có `await`: gọi hàm suspend nhìn như gọi hàm thường, code tuần tự dễ đọc.

## 2. Khởi chạy coroutine

```kotlin
val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

scope.launch {                       // "bắn và quên" — như unawaited(future)
    val name = loadName()
    println(name)
}

val deferred = scope.async {         // có kết quả — như Future
    loadName()
}
val result = deferred.await()        // phải ở trong suspend/coroutine
```

Trong `runBlocking { }` (chỉ dùng để thử trên Playground/test) có thể chạy coroutine ngay trong `main`:

```kotlin
import kotlinx.coroutines.*

fun main() = runBlocking {
    launch { delay(500); println("B") }
    println("A")
}   // A rồi B
```

## 3. Dispatcher — chạy trên thread nào

| Dispatcher | Dùng cho |
|------------|----------|
| `Dispatchers.Main` | Cập nhật UI (thread chính) |
| `Dispatchers.IO` | Đọc file, mạng, database |
| `Dispatchers.Default` | Tính toán nặng (CPU) |

Chuyển thread bằng `withContext`:

```kotlin
val text = withContext(Dispatchers.IO) {
    extractor.extract(path)         // đọc PDF nặng, không chặn UI
}
// Quay lại thread cũ (Main) ở đây
```

Đây chính là đoạn trong `PdfMethodChannel.kt`:

```kotlin
scope.launch {                                   // chạy trên Main
    try {
        val text = withContext(Dispatchers.IO) { // xử lý nặng trên IO
            extractor.extract(path)
        }
        result.success(text)                     // quay lại Main để trả kết quả cho Dart
    } catch (exception: Exception) {
        result.error("PDF_EXTRACTION_ERROR", exception.message ?: "...", null)
    }
}
```

## 4. Scope, Job và hủy (cancel) — tránh rò rỉ

Mỗi coroutine thuộc 1 **scope**. Hủy scope = hủy mọi coroutine bên trong.

```kotlin
class PdfMethodChannel(...) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    fun dispose() { scope.cancel() }     // hủy khi không dùng nữa
}
```

- `SupervisorJob()` — một coroutine con lỗi **không** làm sập các con khác.
- Quy tắc vàng: **tạo scope ở đâu thì phải hủy ở đó khi vòng đời kết thúc**.
- Trên Android có scope sẵn gắn vòng đời: `viewModelScope` (ViewModel), `lifecycleScope` (Activity), `rememberCoroutineScope()` (Compose).

> `try/catch` bắt cả `CancellationException`. Nếu bắt `Exception` rộng trong coroutine, nhớ ném lại `CancellationException` khi cần hủy đúng nghĩa (chi tiết nâng cao, bạn chưa cần ngay).

## 5. Chạy song song

```kotlin
suspend fun loadDashboard() = coroutineScope {
    val alarms = async { repo.loadAlarms() }
    val stats = async { repo.loadStats() }
    Dashboard(alarms.await(), stats.await())     // chạy đồng thời, chờ cả hai
}
```

## 6. Flow — dòng dữ liệu

```kotlin
fun ticker(): Flow<Int> = flow {
    var i = 0
    while (true) {
        emit(i++)          // phát giá trị — như `yield` trong async*
        delay(1000)
    }
}

scope.launch {
    ticker()
        .map { it * 2 }
        .take(5)
        .collect { println(it) }     // lắng nghe — như stream.listen
}
```

### `StateFlow` — giữ "giá trị hiện tại" (như `ValueNotifier`/state của Bloc)

```kotlin
class CounterHolder {
    private val _count = MutableStateFlow(0)       // có giá trị khởi tạo
    val count: StateFlow<Int> = _count             // lộ ra bản chỉ đọc

    fun increment() { _count.value += 1 }
    // hoặc an toàn đa luồng:
    // _count.update { it + 1 }
}
```

Mẫu `_count` (private mutable) + `count` (public read-only) là quy ước chuẩn.

### `SharedFlow` — sự kiện một lần (như `StreamController.broadcast`)

```kotlin
private val _events = MutableSharedFlow<String>()
val events: SharedFlow<String> = _events
suspend fun send() = _events.emit("Đã đặt báo thức")
```

Dùng cho "toast/snackbar/điều hướng" — những thứ không phải state.

| Cần gì | Dùng |
|--------|------|
| Trạng thái màn hình | `StateFlow` |
| Sự kiện một lần | `SharedFlow` (hoặc `Channel`) |
| Dữ liệu lạnh (đọc DB, mạng) | `flow { }` |

### Dùng Flow trong Compose (sẽ gặp ở bài 07)

```kotlin
val count by counterHolder.count.collectAsState()
```

## 7. So sánh luồng với Bloc

```
Bloc (Dart)                              Kotlin
─────────────────────────────────────    ─────────────────────────────────────
Event  → add(AlarmDurationChanged(…))    hàm holder.onDurationChanged(…)
State  → emit(state.copyWith(…))         _state.update { it.copy(…) }
BlocBuilder                              collectAsState() trong Composable
BlocListener (side-effect)               SharedFlow + LaunchedEffect
```

Không cần học thư viện nào thêm: `data class State` + `StateFlow` + hàm là đủ cho một màn hình như Dashboard.

## Bài tập

1. Viết `suspend fun fakeSchedule(minutes: Int): String` — `delay(500)` rồi trả `"Đã đặt $minutes phút"`. Gọi trong `runBlocking` và in kết quả.
2. Viết `fun countdown(from: Int): Flow<Int>` phát `from, from-1, …, 0`, mỗi giây một số. Collect và in.
3. Tạo class `DurationHolder` có `StateFlow<Int>` (mặc định 25) và hàm `set(minutes)` giới hạn trong 1..120 (`coerceIn`).

<details>
<summary>Gợi ý</summary>

```kotlin
fun countdown(from: Int): Flow<Int> = flow {
    for (i in from downTo 0) { emit(i); delay(1000) }
}

class DurationHolder {
    private val _minutes = MutableStateFlow(25)
    val minutes: StateFlow<Int> = _minutes
    fun set(m: Int) { _minutes.value = m.coerceIn(1, 120) }
}
```
</details>

⬅️ [03](03-collections-va-lambda.md) · ➡️ [05 — Android cơ bản](05-android-co-ban.md)
