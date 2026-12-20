# 01 — Kotlin nền tảng (đối chiếu Dart)

> Chạy thử mọi ví dụ trên https://play.kotlinlang.org. **Gõ lại bằng tay**, đừng copy.
> Bản cơ bản hơn: [kotlin-guide/01](../kotlin-guide/01-kotlin-co-ban.md). Bài này đi sâu vào những gì code đồng hồ thật sự dùng.

## 1. File, package, import

```kotlin
package com.neuroloop.neuroloop.alarmclock.domain.model   // dòng đầu file

import kotlinx.coroutines.flow.first                       // import một thứ
import com.neuroloop.neuroloop.alarmclock.domain.model.PomodoroPhase.FOCUS  // import cả hằng enum
```

```dart
// Dart
import 'package:neuroloop/features/habit/domain/entities/habit.dart';
```

| | Dart | Kotlin |
|---|---|---|
| Đơn vị tổ chức | **file** (mỗi file là một thư viện) | **package** (nhiều file chung một package) |
| Import | đường dẫn file | tên đầy đủ của **class/hàm** |
| Riêng tư | tên bắt đầu `_` → riêng trong file | từ khoá `private` / `internal` |
| Nhiều class một file | được | được |

**Quy ước:** tên thư mục = tên package. File `alarmclock/domain/model/TimerKind.kt` có `package ...alarmclock.domain.model`. Android Studio tự làm việc này khi bạn tạo file trong thư mục.

### Visibility (phạm vi nhìn thấy)

| Kotlin | Ý nghĩa | Gần nhất trong Dart |
|---|---|---|
| `public` (mặc định) | ai cũng thấy | tên thường |
| `private` | trong file (top-level) hoặc trong class | `_tên` |
| `internal` | trong cùng **module** Gradle (ở đây: cả app Android) | không có |
| `protected` | class con thấy | `@protected` |

Trong code đồng hồ, `TimerPreferences` là `internal object` — chỉ lớp data dùng, nhưng test cùng module vẫn đọc được.

## 2. `val`, `var`, `const val`

```kotlin
val endAt = clock.nowMillis() + durationMillis   // không gán lại được (≈ final)
var mediaPlayer: MediaPlayer? = null             // gán lại được
const val DEFAULT_EXTRA_MINUTES = 5              // hằng lúc biên dịch (≈ const)
```

```dart
final endAt = clock.nowMillis() + durationMillis;
MediaPlayer? mediaPlayer;
const defaultExtraMinutes = 5;
```

- `const val` chỉ dùng được ở **top-level** hoặc trong `object`/`companion object`, và chỉ với kiểu nguyên thuỷ / String.
- Quy tắc senior: **mặc định `val`**. Thấy `var` là phải hỏi "có thật cần đổi không?".

### Số và hậu tố

```kotlin
val minutes = 25            // Int (32-bit)
val millis = 1_500_000L     // Long (64-bit) — mọi mốc thời gian dùng Long
val ratio = 0.5f            // Float — Compose dùng Float cho progress, góc vẽ
```

Dart chỉ có `int` 64-bit. Kotlin phân biệt `Int`/`Long` và **không tự đổi**:

```kotlin
val m: Int = 5
val x: Long = m * 60_000L   // ✅ Int * Long → Long
// val y: Long = m          // ❌ lỗi: Int không phải Long
val y: Long = m.toLong()    // ✅ đổi tường minh
```

Đó là lý do có extension `Int.minutesInMillis` trong code (bài 02):
```kotlin
val Int.minutesInMillis: Long get() = this * 60_000L
25.minutesInMillis  // 1_500_000L
```

## 3. Null safety — đọc kỹ phần này

Kotlin và Dart (null-safe) **giống nhau về ý tưởng**: kiểu có `?` mới được null.

```kotlin
val a: String = "x"     // không bao giờ null
val b: String? = null   // có thể null
```

| Toán tử | Kotlin | Dart | Ý nghĩa |
|---|---|---|---|
| Gọi an toàn | `b?.length` | `b?.length` | null thì cả biểu thức null |
| Giá trị dự phòng (Elvis) | `b ?: "mặc định"` | `b ?? "mặc định"` | null thì lấy vế phải |
| Ép không-null | `b!!` | `b!` | null thì **crash** |
| Ép kiểu an toàn | `x as? Running` | — (dùng `is` + biến) | sai kiểu → null thay vì crash |

### Elvis + `return` — mẫu cực kỳ phổ biến

```kotlin
suspend operator fun invoke() {
    val running = repository.session.first() as? TimerSession.Running ?: return
    // từ đây running chắc chắn là Running, không null
    scheduler.cancel()
}
```

Đọc là: "lấy session, thử ép sang `Running`; không phải `Running` thì **thoát hàm**". Dart viết:

```dart
final session = await repository.session.first;
if (session is! Running) return;
// Dart tự hiểu session là Running từ đây (type promotion)
```

Vế phải của `?:` có thể là `return`, `throw`, `continue`… vì trong Kotlin chúng là **biểu thức** có kiểu `Nothing`.

### Smart cast (≈ type promotion của Dart)

```kotlin
val kind = state.activeKind            // TimerKind?
if (kind is TimerKind.Pomodoro) {
    println(kind.focusCount)           // tự hiểu kind là Pomodoro
}
```

⚠ Smart cast **không** hoạt động với thuộc tính `var` hoặc thuộc tính có getter tuỳ biến (vì giá trị có thể đổi giữa lúc kiểm tra và lúc dùng). Cách xử lý: gán vào `val` cục bộ trước — đúng như dòng `val kind = state.activeKind` ở trên (`activeKind` là getter).

### `lateinit` — "sẽ gán sau, hứa không null"

```kotlin
@Inject lateinit var repository: TimerRepository
```

Hilt gán giá trị sau khi object được tạo. Đọc trước khi gán → `UninitializedPropertyAccessException`. Dart tương đương: `late final TimerRepository repository;`.

## 4. Hàm

```kotlin
fun minutesFor(phase: PomodoroPhase): Int = when (phase) { ... }   // thân 1 biểu thức

fun schedule(triggerAtMillis: Long) {                               // thân khối, trả Unit
    alarmManager.setAlarmClock(info, fireIntent())
}
```

```dart
int minutesFor(PomodoroPhase phase) => switch (phase) { ... };
void schedule(int triggerAtMillis) { ... }
```

| | Dart | Kotlin |
|---|---|---|
| Kiểu trả về | trước tên | sau `)` với `:` |
| Không trả gì | `void` | `Unit` (có thể bỏ không ghi) |
| Thân 1 dòng | `=>` | `=` |
| Tham số tuỳ chọn có tên | `{int minutes = 5}` | `minutes: Int = 5` — **mọi tham số đều gọi bằng tên được** |

### Tham số mặc định & gọi bằng tên

```kotlin
suspend operator fun invoke(minutes: Int = DEFAULT_EXTRA_MINUTES): ScheduleResult

extendTimer()             // dùng mặc định 5
extendTimer(minutes = 10) // gọi bằng tên
```

Trong Kotlin **không cần** khai báo `{}` như Dart; bất kỳ tham số nào cũng có thể gọi bằng tên. Senior hay gọi bằng tên khi có ≥ 3 tham số hoặc tham số là `Boolean`/số "khó đoán nghĩa":

```kotlin
drawArc(color = progressColor, startAngle = -90f, sweepAngle = 360f * progress, useCenter = false, style = stroke)
```

### `operator fun invoke` — gọi object như gọi hàm

```kotlin
class StartNapUseCase(...) {
    suspend operator fun invoke(minutes: Int): ScheduleResult { ... }
}

val startNap = StartNapUseCase(...)
startNap(20)            // thực chất là startNap.invoke(20)
```

Dart có y hệt: `class StartNap { Future<ScheduleResult> call(int minutes) {...} }` rồi `startNap(20)`. Đây là quy ước đặt tên use case phổ biến nhất trong Android hiện đại.

### Dấu phẩy cuối (trailing comma)

```kotlin
class StopTimerUseCase @Inject constructor(
    private val repository: TimerRepository,
    private val scheduler: AlarmScheduler,
    private val ringing: RingingController,   // ← phẩy cuối được phép
)
```

Giống Dart: thêm phẩy cuối để diff git gọn khi thêm tham số.

## 5. Mọi thứ là biểu thức: `if`, `when`, `try`

Kotlin **không có** toán tử `a ? b : c`. Thay vào đó `if` trả về giá trị:

```kotlin
val color = if (index < completed) primary else surfaceVariant
```

```dart
final color = index < completed ? primary : surfaceVariant;
```

### `when` — `switch` phiên bản mạnh

```kotlin
fun PomodoroPhase.labelRes(): Int = when (this) {
    PomodoroPhase.FOCUS -> R.string.phase_focus
    PomodoroPhase.SHORT_BREAK -> R.string.phase_short_break
    PomodoroPhase.LONG_BREAK -> R.string.phase_long_break
}
```

```dart
int labelRes(PomodoroPhase p) => switch (p) {
  PomodoroPhase.focus => R.phaseFocus,
  PomodoroPhase.shortBreak => R.phaseShortBreak,
  PomodoroPhase.longBreak => R.phaseLongBreak,
};
```

- Dùng `when` như **biểu thức** với enum / sealed → trình biên dịch **bắt buộc đủ nhánh**. Thêm phase mới mà quên xử lý → lỗi biên dịch, không phải bug lúc chạy. Đây là lý do senior thích sealed + when.
- `when` không đối số = chuỗi `if-else`:

```kotlin
when {
    current.focusCount >= settings.sessionsBeforeLongBreak -> LONG_BREAK
    else -> SHORT_BREAK
}
```

- `when` với kiểm tra kiểu, có smart cast trong từng nhánh:

```kotlin
when (val s = session) {               // khai báo biến ngay trong when
    is TimerSession.Running -> s.endAtMillis - now   // s là Running
    is TimerSession.Paused -> s.remainingMillis      // s là Paused
    else -> 0L
}
```

- Nhiều giá trị một nhánh: `TimerSession.Idle, is TimerSession.Paused -> Unit`.

## 6. Range, `in`, `coerceIn`

```kotlin
val NAP_RANGE = 1..180                 // IntRange, gồm cả 1 và 180
minutes in NAP_RANGE                   // true/false
minutes.coerceIn(NAP_RANGE)            // ép về [1, 180]
(end - now).coerceAtLeast(0L)          // không cho âm
repeat(total) { index -> ... }         // lặp total lần, index 0..total-1
for (i in 0 until 4) { }               // 0,1,2,3  (until: không gồm 4)
```

Dart không có range; bạn sẽ viết `minutes.clamp(1, 180)` và `for (var i = 0; i < 4; i++)`.

## 7. Kiểm tra đầu vào: `require`, `check`, `error`

```kotlin
require(minutes in NAP_RANGE) { "minutes phải trong $NAP_RANGE, nhận $minutes" }
```

| Hàm | Ném | Dùng khi |
|---|---|---|
| `require(cond) { msg }` | `IllegalArgumentException` | **tham số** sai (lỗi của người gọi) |
| `check(cond) { msg }` | `IllegalStateException` | **trạng thái** sai |
| `error(msg)` | `IllegalStateException` | nhánh "không thể xảy ra" |

Dart: `ArgumentError.checkNotNull`, `assert` (chỉ debug), hoặc tự `throw ArgumentError(...)`. Kotlin `require` chạy cả ở release.

## 8. String template & định dạng

```kotlin
"minutes phải trong $NAP_RANGE, nhận $minutes"       // biến
"package:${context.packageName}"                     // biểu thức: ${...}
"%02d:%02d".format(minutes, seconds)                 // "05:09"
```

Dart: `'nhận $minutes'`, `'${context.packageName}'`, và `minutes.toString().padLeft(2, '0')`.

## 9. Ngoại lệ: `try` cũng là biểu thức

```kotlin
val player = try {
    MediaPlayer().apply { prepare() }
} catch (e: IOException) {
    null
}
```

Kotlin **không có checked exception** (giống Dart): không bắt buộc khai báo `throws`. Trong code đồng hồ, cách viết gọn hơn là `runCatching { ... }.getOrNull()` — xem bài [03](03-kotlin-ham-bac-cao-collection.md).

## 10. Bảng tra nhanh Dart → Kotlin

| Dart | Kotlin |
|---|---|
| `final x = 1;` | `val x = 1` |
| `late final T x;` | `lateinit var x: T` |
| `a ?? b` | `a ?: b` |
| `a!` | `a!!` |
| `c ? a : b` | `if (c) a else b` |
| `switch` biểu thức | `when` |
| `x is! T` | `x !is T` |
| `x as T` | `x as T` (sai → crash) · `x as? T` (sai → null) |
| `void` | `Unit` |
| `Never` | `Nothing` |
| `dynamic` / `Object?` | `Any?` |
| `int` | `Int` hoặc `Long` |
| `n.clamp(a, b)` | `n.coerceIn(a, b)` |
| `call()` | `operator fun invoke()` |
| `print` | `println` |

## Bài tập

1. Viết `fun describe(session: TimerSession): String` dùng `when` trả về "Rảnh", "Còn X phút", "Tạm dừng", "Đang reo". Thử bỏ một nhánh để xem lỗi biên dịch.
2. Viết hàm `fun formatMinutes(m: Int): String` trả `"1 giờ 5 phút"` khi `m = 65`, `"45 phút"` khi `m = 45`. Dùng `if` làm biểu thức.
3. Viết `fun parseMinutes(text: String): Int?` — dùng `text.toIntOrNull()` và `takeIf { it in 1..180 }`. Gọi nó với `"abc"`, `"0"`, `"30"`.

Đi tiếp: [02 — Mô hình dữ liệu](02-kotlin-mo-hinh-du-lieu.md)
