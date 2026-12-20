# 03 — Hàm bậc cao, Lambda, Scope function, Collection

Compose, Flow, Hilt… đều xây trên **lambda**. Hiểu bài này thì đọc code Android hiện đại sẽ không còn thấy "toàn ngoặc nhọn".

Bản cơ bản hơn: [kotlin-guide/03](../kotlin-guide/03-collections-va-lambda.md).

## 1. Lambda

```kotlin
val onClick: () -> Unit = { println("bấm") }
val toMillis: (Int) -> Long = { minutes -> minutes * 60_000L }
val double: (Int) -> Int = { it * 2 }          // 1 tham số → tên ngầm định `it`
```

```dart
final onClick = () => print('bấm');
final toMillis = (int minutes) => minutes * 60000;
```

| | Dart | Kotlin |
|---|---|---|
| Kiểu hàm | `void Function()` · `int Function(int)` | `() -> Unit` · `(Int) -> Int` |
| Viết lambda | `(x) => x * 2` hoặc `(x) { return x * 2; }` | `{ x -> x * 2 }` |
| Tham số duy nhất | phải đặt tên | `it` |
| Giá trị trả về | `return` / `=>` | **dòng cuối** của lambda |

⚠ Trong lambda, `return` trần sẽ thoát **hàm bao ngoài** (nếu lambda inline). Muốn thoát lambda dùng nhãn: `return@forEach`. Người mới hay vướng chỗ này — mặc định cứ để dòng cuối là giá trị trả về.

## 2. Trailing lambda — lý do Compose trông như vậy

Nếu tham số **cuối** là hàm, được viết lambda **ngoài ngoặc**:

```kotlin
repeat(3, { index -> println(index) })   // viết thường
repeat(3) { index -> println(index) }     // trailing lambda — cách chuẩn
```

Chỉ có một tham số là lambda → bỏ luôn `()`:

```kotlin
list.forEach { println(it) }
```

Giờ đọc lại Compose:

```kotlin
Button(onClick = { onEvent(AlarmClockEvent.Stop) }, modifier = Modifier.weight(1f)) {
    Text("Dừng")          // ← đây là tham số `content: @Composable () -> Unit` cuối cùng
}
```

```dart
// Flutter tương đương
ElevatedButton(onPressed: () => onEvent(Stop()), child: Text('Dừng'));
```

Flutter truyền widget con qua `child:`; Compose truyền **một lambda vẽ con** qua trailing lambda.

## 3. Hàm nhận hàm (higher-order function)

```kotlin
private fun launchScheduling(action: suspend () -> ScheduleResult?) {
    viewModelScope.launch {
        if (action() == ScheduleResult.MISSING_EXACT_ALARM_PERMISSION) {
            _effects.send(AlarmClockEffect.OpenPermissionSettings(AlarmPermission.EXACT_ALARM))
        }
    }
}

launchScheduling { extendTimer() }
launchScheduling { resumeTimer() }
```

Thay vì lặp lại khối "chạy → nếu thiếu quyền thì báo" ở 6 chỗ, ta viết một lần và truyền **hành động** vào. Đây là DRY bằng hàm bậc cao. `suspend () -> ...` là kiểu của lambda được phép gọi hàm suspend (bài 04).

### Tham chiếu hàm `::`

```kotlin
AlarmClockScreen(state = state, onEvent = viewModel::onEvent)   // truyền chính hàm onEvent
RingingRoute(onClosed = ::finish)                               // hàm của Activity hiện tại
preferences.map(TimerPreferences::readSession)                 // hàm của object
```

Dart: `onEvent: viewModel.onEvent` (tear-off). Kotlin cần `::`.

## 4. Scope function: `let`, `apply`, `also`, `run`, `with`

Năm hàm này làm người mới rối nhất. Thực tế chỉ cần nhớ **3** cái hay dùng:

### `apply` — cấu hình object rồi trả về chính nó

```kotlin
val player = MediaPlayer().apply {
    setAudioAttributes(alarmAttributes)   // this = MediaPlayer
    setDataSource(context, alarmUri())
    isLooping = true
    prepare()
}
```

Dart: cascade `..`:

```dart
final player = MediaPlayer()
  ..setAudioAttributes(alarmAttributes)
  ..isLooping = true;
```

### `let` — làm gì đó nếu không null

```kotlin
mediaPlayer?.let { player ->
    player.stop()
    player.release()
}

val next = (session.kind as? TimerKind.Pomodoro)?.let { PomodoroCycle.next(it, settings).phase }
```

Dart: `if (mediaPlayer != null) { ... }` hoặc `mediaPlayer?.let(...)` (không có sẵn).

### `also` — làm thêm việc phụ, trả về chính nó

```kotlin
val session = repository.session.first().also { Log.d("Timer", "session=$it") }
```

### Bảng chọn nhanh

| Hàm | Bên trong gọi object là | Trả về | Dùng khi |
|---|---|---|---|
| `apply` | `this` | chính object | cấu hình/khởi tạo |
| `also` | `it` | chính object | log, side-effect phụ |
| `let` | `it` | kết quả lambda | xử lý giá trị nullable, đổi kiểu |
| `run` | `this` | kết quả lambda | tính toán dùng nhiều thuộc tính của object |
| `with(x)` | `this` | kết quả lambda | như `run` nhưng không phải extension |

**Lời khuyên senior:** đừng lồng scope function trong scope function. `a?.let { b.apply { c.also { } } }` là code khó đọc. Một tầng là đủ.

## 5. `runCatching` & `Result`

```kotlin
mediaPlayer = runCatching {
    MediaPlayer().apply { ... prepare(); start() }
}.getOrNull()     // lỗi (file nhạc hỏng…) → null, app vẫn rung
```

```kotlin
fun readSession(prefs: Preferences): TimerSession = runCatching {
    ...prefs[END_AT]!!...
}.getOrDefault(TimerSession.Idle)   // dữ liệu hỏng → Idle thay vì crash
```

| | Kotlin | Dart |
|---|---|---|
| Bọc lỗi thành giá trị | `runCatching { }` → `Result<T>` | `try/catch` tự viết |
| Lấy giá trị | `.getOrNull()`, `.getOrDefault(x)`, `.getOrElse { }` | |
| Xử lý | `.onSuccess { }`, `.onFailure { }` | |

⚠ `runCatching` bắt **mọi** `Throwable`, kể cả `CancellationException` của coroutine. Đừng bọc cả một hàm `suspend` dài bằng `runCatching` — chỉ dùng cho đoạn code đồng bộ nhỏ như ở trên.

## 6. Collection

### List, Set, Map — mặc định **chỉ đọc**

```kotlin
val presets = listOf(10, 15, 20, 25, 30, 45, 60, 90)   // List<Int> — không add được
val missing = setOf(AlarmPermission.FULL_SCREEN)
val names = mapOf("focus" to 25, "short" to 5)          // `to` tạo cặp Pair

val mutable = mutableListOf<Int>()                      // muốn sửa phải nói rõ
mutable += 5
```

Dart: `const [10, 15]`, `{AlarmPermission.fullScreen}`, `{'focus': 25}`. Kotlin tách bạch **đọc** và **sửa** ngay ở kiểu dữ liệu — đây là lý do `UiState` dùng `Set<AlarmPermission>` (không phải `MutableSet`): không ai lén sửa được.

### `buildSet` / `buildList` — tạo collection có điều kiện

```kotlin
override fun missingPermissions(): Set<AlarmPermission> = buildSet {
    if (!scheduler.canScheduleExactAlarms()) add(AlarmPermission.EXACT_ALARM)
    if (!notificationsEnabled) add(AlarmPermission.NOTIFICATIONS)
}
```

```dart
Set<AlarmPermission> missing() => {
  if (!scheduler.canScheduleExactAlarms()) AlarmPermission.exactAlarm,
  if (!notificationsEnabled) AlarmPermission.notifications,
};
```

Dart có "collection if" rất đẹp; Kotlin dùng `buildSet {}`.

### Các phép biến đổi hay dùng

```kotlin
presets.chunked(4)                       // [[10,15,20,25],[30,45,60,90]] — chia hàng nút
missing.sortedBy { it.ordinal }          // sắp xếp theo thứ tự khai báo enum
SESSION_KEYS.forEach { prefs.remove(it) }
PomodoroPhase.entries.firstOrNull { it.name == name }   // tìm, không thấy → null
generateSequence(first) { next(it) }.take(9).toList()   // dãy vô hạn, lấy 9 phần tử (dùng trong test)
```

| Kotlin | Dart |
|---|---|
| `map { }` | `.map((e) => …).toList()` |
| `filter { }` | `.where(…)` |
| `firstOrNull { }` | `.firstWhereOrNull` (package collection) |
| `any { }` / `all { }` | `.any` / `.every` |
| `sumOf { }` | `.fold(0, …)` |
| `chunked(n)` | `.slices(n)` (package collection) |
| `groupBy { }` | `groupBy` (package collection) |
| `forEach { }` | `.forEach` |

Khác biệt quan trọng: `map`/`filter` của Kotlin trên `List` trả về **List ngay** (eager). Dart trả `Iterable` lười, phải `.toList()`. Muốn lười trong Kotlin dùng `.asSequence()`.

## 7. Destructuring

```kotlin
val (minutes, label) = Pair(20, "Ngủ ngắn")
for ((key, value) in map) { }
combine(a, b) { session, settings -> ... }   // lambda nhiều tham số
```

Dart 3: `final (minutes, label) = (20, 'Ngủ ngắn');`.

## Bài tập

1. Từ `listOf(10, 15, 20, 25, 30, 45, 60, 90)`, tạo list chuỗi `"10'"`, `"15'"`… chỉ cho các giá trị ≤ 30. Dùng `filter` + `map`.
2. Viết `fun totalCycleMinutes(s: PomodoroSettings): Int` = tổng phút của một chu kỳ đầy đủ (4 tập trung + 3 nghỉ ngắn + 1 nghỉ dài). Thử bằng `generateSequence` + `PomodoroCycle.next` + `take` + `sumOf`.
3. Viết lại đoạn `MediaPlayer().apply { ... }` mà **không** dùng `apply`. So sánh độ dài.

Đi tiếp: [04 — Coroutines & Flow](04-coroutines-flow.md)
