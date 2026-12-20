# 02 — Mô hình dữ liệu: class, data class, sealed, enum, object

Domain của đồng hồ chỉ gồm vài kiểu dữ liệu. Bài này dùng **chính các kiểu đó** để dạy cách Kotlin mô hình hoá dữ liệu — và vì sao cách đó an toàn hơn khi app lớn lên.

Bản cơ bản hơn: [kotlin-guide/02](../kotlin-guide/02-class-va-oop.md).

## 1. `class` và constructor chính

```kotlin
class StopTimerUseCase(
    private val repository: TimerRepository,
    private val scheduler: AlarmScheduler,
)
```

Một dòng này làm 3 việc: khai báo class, khai báo constructor, **khai báo luôn 2 thuộc tính** (`private val`). Dart cần:

```dart
class StopTimerUseCase {
  StopTimerUseCase(this._repository, this._scheduler);
  final TimerRepository _repository;
  final AlarmScheduler _scheduler;
}
```

- Tham số có `val`/`var` → trở thành thuộc tính. Không có → chỉ là tham số constructor.
- Khối khởi tạo: `init { ... }` (≈ thân constructor Dart).
- Không có từ khoá `new` (Dart cũng bỏ rồi).
- Class trong Kotlin mặc định **`final`** (không cho kế thừa). Muốn cho kế thừa phải ghi `open class`. Dart thì ngược lại (mặc định kế thừa được, Dart 3 mới có `final class`).

### Constructor có annotation

```kotlin
class StopTimerUseCase @Inject constructor(
    private val repository: TimerRepository,
)
```

Muốn gắn annotation (`@Inject` của Hilt) vào constructor chính thì phải viết rõ chữ `constructor`. Bài [06](06-dependency-injection-hilt.md) giải thích `@Inject`.

## 2. `data class` — "value object" miễn phí

```kotlin
data class PomodoroSettings(
    val focusMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val sessionsBeforeLongBreak: Int = 4,
)
```

Chữ `data` sinh tự động:

| Sinh ra | Dùng để | Dart phải tự viết / dùng gói |
|---|---|---|
| `equals()` / `hashCode()` | so sánh theo **giá trị** | `Equatable` / `==` override |
| `toString()` | in ra `PomodoroSettings(focusMinutes=25, …)` | tự viết |
| `copy(...)` | tạo bản sao đổi vài trường | `copyWith` (tự viết hoặc `freezed`) |
| `component1()`… | tách biến `val (a, b) = x` | records/patterns |

```kotlin
val s = PomodoroSettings()
val longer = s.copy(focusMinutes = 50)     // các trường khác giữ nguyên
s == PomodoroSettings()                    // true — so theo giá trị
```

Trong dự án Flutter, `Alarm` dùng `Equatable` + `props` — Kotlin làm việc đó bằng một chữ `data`.

**Quy tắc senior cho data class:**
- Mọi thuộc tính là `val` → **bất biến**. Muốn "sửa" thì `copy()`.
- Đây là nền tảng của `UiState`: UI không bao giờ sửa state, chỉ nhận state mới.

### Thuộc tính tính toán (getter)

```kotlin
data class AlarmClockUiState(val session: TimerSession, val nowMillis: Long, ...) {
    val remainingMillis: Long
        get() = when (val s = session) {
            is TimerSession.Running -> (s.endAtMillis - nowMillis).coerceAtLeast(0L)
            is TimerSession.Paused -> s.remainingMillis
            else -> 0L
        }
}
```

Dart: `int get remainingMillis => ...;`. Getter **không** nằm trong `equals`/`copy` (chỉ các tham số constructor mới nằm).

### Hàm trong data class

```kotlin
fun sanitized(): PomodoroSettings = copy(
    focusMinutes = focusMinutes.coerceIn(FOCUS_RANGE),
    ...
)
```

Model "tự biết làm sạch chính nó" — logic gắn liền dữ liệu, không rải rác khắp UI.

## 3. `enum class`

```kotlin
enum class PomodoroPhase { FOCUS, SHORT_BREAK, LONG_BREAK }

PomodoroPhase.FOCUS.name       // "FOCUS"   — dùng để lưu xuống DataStore
PomodoroPhase.FOCUS.ordinal    // 0
PomodoroPhase.entries           // danh sách tất cả giá trị (Kotlin 1.9+; bản cũ dùng values())
```

```dart
enum PomodoroPhase { focus, shortBreak, longBreak }
PomodoroPhase.focus.name; PomodoroPhase.values;
```

Quy ước Kotlin: hằng enum viết `HOA_GẠCH_DƯỚI`. Enum có thể có thuộc tính & hàm, như Dart "enhanced enum":

```kotlin
enum class AlarmClockTab(val titleRes: Int) { NAP(R.string.alarm_tab_nap), POMODORO(R.string.alarm_tab_pomodoro) }
```

> Bước 10 nâng dự án lên **Kotlin 1.9.24** nên dùng được `entries` (trả `List`, rẻ hơn `values()` vốn tạo mảng mới mỗi lần gọi). Code cũ trên mạng hay dùng `values()` — cùng ý nghĩa.

## 4. `sealed interface` — trái tim của mô hình

**Vấn đề:** đồng hồ có 4 trạng thái, mỗi trạng thái mang dữ liệu khác nhau:
- `Idle`: không có gì
- `Running`: kind, endAt, total
- `Paused`: kind, remaining, total
- `Finished`: kind, finishedAt

Cách "người mới": một class nhiều trường nullable.

```kotlin
// ❌ ĐỪNG
data class Timer(val state: String, val endAt: Long?, val remaining: Long?, val finishedAt: Long?)
// state = "running" nhưng endAt = null? Ai đảm bảo? Không ai cả → bug.
```

Cách senior: **làm cho trạng thái sai không thể biểu diễn được** ("make illegal states unrepresentable").

```kotlin
sealed interface TimerSession {
    data object Idle : TimerSession
    data class Running(val kind: TimerKind, val endAtMillis: Long, val totalMillis: Long) : TimerSession
    data class Paused(val kind: TimerKind, val remainingMillis: Long, val totalMillis: Long) : TimerSession
    data class Finished(val kind: TimerKind, val finishedAtMillis: Long) : TimerSession
}
```

`Running` **luôn** có `endAtMillis`. Không thể có "Running mà thiếu mốc kết thúc".

```dart
// Dart 3 — tương đương
sealed class TimerSession {}
final class Idle extends TimerSession {}
final class Running extends TimerSession {
  Running(this.kind, this.endAtMillis, this.totalMillis);
  final TimerKind kind; final int endAtMillis; final int totalMillis;
}
```

**"sealed" nghĩa là:** mọi lớp con phải khai báo trong **cùng package + cùng module**. Trình biên dịch biết danh sách là đóng → `when` không cần `else`:

```kotlin
when (session) {
    TimerSession.Idle -> ...
    is TimerSession.Running -> ...
    is TimerSession.Paused -> ...
    is TimerSession.Finished -> ...
}   // thêm trạng thái thứ 5 → mọi `when` thiếu nhánh báo lỗi đỏ
```

- Dùng `is` cho lớp con là **class** (có nhiều instance), dùng tên trực tiếp cho **object** (chỉ một instance): `TimerSession.Idle ->`.
- `sealed interface` vs `sealed class`: interface linh hoạt hơn (một class có thể "thuộc" nhiều sealed interface, không bị ép constructor). Mặc định chọn `sealed interface` trừ khi cần trường chung có giá trị.

### Sealed lồng: `TimerKind`

```kotlin
sealed interface TimerKind {
    data class Nap(val minutes: Int) : TimerKind
    data class Pomodoro(val phase: PomodoroPhase, val focusCount: Int) : TimerKind
}
```

`Running(kind = TimerKind.Nap(20), ...)` — đọc lên như tiếng Anh. Thêm chế độ thứ ba (vd. "Hẹn giờ nấu ăn") chỉ cần thêm một lớp con, trình biên dịch chỉ ra mọi chỗ phải sửa.

## 5. `object` — singleton có sẵn

```kotlin
object PomodoroCycle {
    fun first(): TimerKind.Pomodoro = TimerKind.Pomodoro(PomodoroPhase.FOCUS, focusCount = 1)
    fun next(current: TimerKind.Pomodoro, settings: PomodoroSettings): TimerKind.Pomodoro = ...
}

PomodoroCycle.next(kind, settings)   // gọi trực tiếp, không cần tạo
```

Dart không có `object`; bạn sẽ viết class có `static` method hoặc biến top-level `final pomodoroCycle = PomodoroCycle._();`.

Dùng `object` cho:
- Hàm thuần không có trạng thái (`PomodoroCycle`, `TimeFormat`).
- Lớp con sealed không có dữ liệu (`TimerSession.Idle`, `PendingStart.Pomodoro`).

⚠ **Không** dùng `object` cho thứ cần thay thế khi test (repository, scheduler…). Đó là lý do code cũ `object AlarmManagerHelper` khó test, còn code mới dùng `interface AlarmScheduler` + Hilt.

> **`data object`** (Kotlin 1.9+): `object` thường in ra `Idle@1a2b3c`; `data object` tự sinh `toString()` = `"Idle"` cùng `equals`/`hashCode` hợp lý. Dùng `data object` cho lớp con sealed không có dữ liệu (`TimerSession.Idle`, các Event không tham số); dùng `object` thường cho "hộp chứa hàm" như `PomodoroCycle`.

## 6. `companion object` — "static" của Kotlin

```kotlin
class StartNapUseCase(...) {
    companion object {
        val NAP_RANGE = 1..180
    }
}

StartNapUseCase.NAP_RANGE
```

```dart
class StartNapUseCase { static const napRange = (1, 180); }
```

Kotlin không có từ khoá `static`; mọi thứ "thuộc về class" để trong `companion object`. Có thể `private companion object` khi chỉ class đó dùng (xem `AlarmRingingService`).

## 7. `interface`

```kotlin
interface AlarmScheduler {
    fun canScheduleExactAlarms(): Boolean
    fun schedule(triggerAtMillis: Long)
    fun cancel()
}

class AndroidAlarmScheduler(...) : AlarmScheduler {
    override fun schedule(triggerAtMillis: Long) { ... }   // override bắt buộc ghi
    ...
}
```

```dart
abstract interface class AlarmScheduler {
  bool canScheduleExactAlarms();
  void schedule(int triggerAtMillis);
  void cancel();
}
class AndroidAlarmScheduler implements AlarmScheduler { @override void schedule(...) {...} }
```

- Kotlin dùng `:` cho cả `extends` và `implements`. Kế thừa class thì có `()` (gọi constructor cha): `: BroadcastReceiver()`; interface thì không: `: AlarmScheduler`.
- `override` là **từ khoá bắt buộc** (Dart chỉ là annotation `@override` khuyến nghị).

### `fun interface` — interface một hàm

```kotlin
fun interface Clock {
    fun nowMillis(): Long
}

val fixed = Clock { 1_000L }           // tạo nhanh bằng lambda (SAM conversion)
```

Dart gần nhất: `typedef Clock = int Function();`.

## 8. Extension — thêm hàm cho class có sẵn

```kotlin
val Int.minutesInMillis: Long get() = this * 60_000L    // extension property
fun PomodoroPhase.labelRes(): Int = when (this) { ... } // extension function

25.minutesInMillis
PomodoroPhase.FOCUS.labelRes()
```

```dart
extension on int { int get minutesInMillis => this * 60000; }
```

Y hệt Dart `extension`. Extension **không thực sự sửa class** — chỉ là hàm tĩnh với cú pháp đẹp. Dùng để:
- Giữ model domain sạch (labelRes là chuyện UI → để ở `presentation/common/Labels.kt`, không nhét vào enum domain).
- Thêm tiện ích cho kiểu bạn không sở hữu (`Int`, `TimerSession`).

```kotlin
val TimerSession.kindOrNull: TimerKind?
    get() = when (this) {
        TimerSession.Idle -> null
        is TimerSession.Running -> kind
        is TimerSession.Paused -> kind
        is TimerSession.Finished -> kind
    }
```

## 9. Generics (nhắc nhanh)

```kotlin
interface TimerRepository {
    val session: Flow<TimerSession>     // Flow<T> ≈ Stream<T>
}
val scope: Set<AlarmPermission> = emptySet()
fun <T> List<T>.secondOrNull(): T? = getOrNull(1)
```

Giống Dart `Stream<TimerSession>`, `Set<AlarmPermission>`. Bạn sẽ thấy `out`/`in` (variance) trong thư viện — chưa cần hiểu sâu để làm bài này.

## 10. Annotation

```kotlin
@HiltViewModel
class AlarmClockViewModel @Inject constructor(...) : ViewModel()

@Suppress("DEPRECATION")
vibrator.vibrate(pattern, 0)
```

Giống `@override`, `@immutable` của Dart, nhưng trong Android **annotation thường kích hoạt sinh code** (Hilt, Room) qua `kapt` — bài 06.

## Tổng kết: mô hình domain đầy đủ

```kotlin
enum class PomodoroPhase { FOCUS, SHORT_BREAK, LONG_BREAK }

sealed interface TimerKind {
    data class Nap(val minutes: Int) : TimerKind
    data class Pomodoro(val phase: PomodoroPhase, val focusCount: Int) : TimerKind
}

sealed interface TimerSession {
    data object Idle : TimerSession
    data class Running(val kind: TimerKind, val endAtMillis: Long, val totalMillis: Long) : TimerSession
    data class Paused(val kind: TimerKind, val remainingMillis: Long, val totalMillis: Long) : TimerSession
    data class Finished(val kind: TimerKind, val finishedAtMillis: Long) : TimerSession
}

data class PomodoroSettings(val focusMinutes: Int = 25, ...)
```

Mười mấy dòng, mô tả **chính xác** mọi trạng thái hợp lệ của tính năng — không hơn, không kém.

## Bài tập

1. Thêm vào `TimerKind` một lớp con `Countdown(val label: String, val minutes: Int)`. Biên dịch và đếm xem bao nhiêu `when` báo lỗi thiếu nhánh. Đó là "trình biên dịch làm QA cho bạn".
2. Viết `data class NapPreset(val minutes: Int, val label: String)` và tạo list 8 preset. Thử `preset.copy(label = "Power nap")`.
3. Viết extension `fun TimerSession.isActive(): Boolean` (true khi không phải Idle).

Đi tiếp: [03 — Hàm bậc cao & Collection](03-kotlin-ham-bac-cao-collection.md)
