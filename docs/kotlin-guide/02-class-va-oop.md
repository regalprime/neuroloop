# 02 — Class & lập trình hướng đối tượng

## 1. Class và constructor

```kotlin
class Alarm(val id: Int, val title: String, var enabled: Boolean = true)
```

Một dòng trên đã làm 3 việc: khai báo class, **primary constructor**, và tạo luôn 3 thuộc tính (`val`/`var` trước tham số = thuộc tính).

```kotlin
val a = Alarm(1, "Học bài")      // KHÔNG có từ khóa `new`
println(a.title)
a.enabled = false
```

| Dart | Kotlin |
|------|--------|
| `class Alarm { final int id; Alarm(this.id); }` | `class Alarm(val id: Int)` |
| `Alarm(1)` hoặc `new Alarm(1)` | `Alarm(1)` |

Thêm logic khởi tạo bằng khối `init`:

```kotlin
class Timer(val minutes: Int) {
    val seconds: Int

    init {
        require(minutes > 0) { "minutes phải > 0" }
        seconds = minutes * 60
    }
}
```

Constructor phụ (ít dùng): `constructor(...) : this(...)`.

### Thuộc tính, getter, setter

```kotlin
class Rectangle(val w: Int, val h: Int) {
    val area: Int get() = w * h          // tính mỗi lần đọc

    var name: String = ""
        set(value) { field = value.trim() }   // `field` = biến ẩn chứa giá trị
}
```

### Visibility (phạm vi truy cập)

| Từ khóa | Ý nghĩa |
|---------|---------|
| `public` (mặc định!) | ai cũng thấy |
| `private` | chỉ trong class (hoặc trong file nếu top-level) |
| `protected` | class + lớp con |
| `internal` | trong cùng module Gradle |

Khác Dart: **Kotlin mặc định public**, dùng `private` chứ không phải dấu `_`.

Trong `PdfMethodChannel.kt`: `private val scope = CoroutineScope(...)`.

## 2. Kế thừa — class mặc định là `final`!

```kotlin
open class Animal(val name: String) {          // `open` mới cho kế thừa
    open fun sound() = "..."                   // `open` mới cho override
}

class Dog(name: String) : Animal(name) {
    override fun sound() = "Gâu"
}
```

`MainActivity : FlutterActivity()` trong dự án là kế thừa: `FlutterActivity` là `open class`, và `configureFlutterEngine` là `open fun` được `override`.

## 3. Interface

```kotlin
interface Clickable {
    fun onClick()
    fun describe() = "Có thể bấm"       // có thể có cài đặt mặc định
}

class Button : Clickable {
    override fun onClick() { println("click") }
}
```

Một class chỉ kế thừa 1 class nhưng cài đặt nhiều interface.

## 4. `data class` — cực kỳ hay dùng

```kotlin
data class Alarm(val id: Int, val title: String, val minutes: Int)
```

Tự sinh: `equals`, `hashCode`, `toString`, `copy`, và destructuring. Tương đương `Equatable` + `copyWith` mà bạn đang viết tay trong Dart/Bloc.

```kotlin
val a = Alarm(1, "Học", 25)
val b = a.copy(minutes = 45)        // như copyWith
println(a == Alarm(1, "Học", 25))   // true — so sánh theo giá trị
println(a)                          // Alarm(id=1, title=Học, minutes=25)

val (id, title, minutes) = a        // destructuring
```

> Gợi ý: **State của UI luôn là `data class`** với các `val` — bất biến, đổi bằng `copy`.

## 5. `object` — singleton

```kotlin
object AlarmManagerHelper {
    fun schedule(...): Boolean { ... }
    fun cancel(...) { ... }
}

AlarmManagerHelper.cancel(context, 5)   // gọi thẳng, không cần khởi tạo
```

Đây chính là `app/android/.../alarm/AlarmManagerHelper.kt`. `object` = lớp chỉ có 1 thể hiện, được tạo lười (lần đầu dùng).

### `companion object` — "static" của Kotlin

Kotlin **không có `static`**. Thay bằng `companion object`:

```kotlin
class PdfMethodChannel(...) {
    companion object {
        private const val CHANNEL_NAME = "com.neuroloop.neuroloop.pdf"
    }
}
```

`const val` = hằng số compile-time (chỉ dùng cho kiểu cơ bản/String).

### `object` ẩn danh

```kotlin
val listener = object : Clickable {
    override fun onClick() { println("hi") }
}
```

## 6. `enum class`

```kotlin
enum class ScheduleType { AFTER_DURATION, SPECIFIC_TIME }

val t = ScheduleType.AFTER_DURATION
println(t.name)            // "AFTER_DURATION"
println(ScheduleType.entries)   // danh sách (Kotlin 1.9+; bản cũ dùng values())
```

Enum có thể có thuộc tính:

```kotlin
enum class Priority(val label: String) {
    LOW("Thấp"), HIGH("Cao")
}
```

> Dự án dùng Kotlin 1.8.22 → dùng `values()`, `entries` chưa có (1.9 mới ổn định).

## 7. `sealed class` / `sealed interface` — kiểu "một trong các loại"

Dùng khi một giá trị chỉ có **một số dạng cố định**, mỗi dạng mang dữ liệu khác nhau. Tương đương `sealed class` Dart 3 và rất hợp để mô hình hóa trạng thái/sự kiện.

```kotlin
sealed interface ScheduleResult {
    data object Success : ScheduleResult                       // data object: Kotlin 1.9+
    object PermissionRequired : ScheduleResult                // bản 1.8 dùng object thường
    data class Failure(val message: String) : ScheduleResult
}

fun handle(r: ScheduleResult) = when (r) {       // when KHÔNG cần `else`: compiler biết đủ case
    ScheduleResult.Success -> "OK"
    ScheduleResult.PermissionRequired -> "Cần cấp quyền"
    is ScheduleResult.Failure -> "Lỗi: ${r.message}"
}
```

Nếu sau này thêm một case mới mà quên xử lý trong `when`, **compiler báo lỗi** — an toàn hơn chuỗi `String` như `"permission_required"` mà dự án đang dùng qua channel.

## 8. Extension function — thêm hàm cho class có sẵn

```kotlin
fun String.toTitleCase(): String =
    split(" ").joinToString(" ") { it.replaceFirstChar(Char::uppercase) }

println("hello world".toTitleCase())   // Hello World

fun Int.minutesToMillis(): Long = this * 60_000L
val ms = 25.minutesToMillis()
```

Giống `extension` của Dart (`extension on String { ... }`). Compose dùng cực nhiều: `Modifier.padding(16.dp)` — `16.dp` là extension property của `Int`.

## 9. Generic cơ bản

```kotlin
class Box<T>(val value: T)
val b = Box("abc")           // Box<String>
fun <T> firstOrDefault(list: List<T>, default: T) = list.firstOrNull() ?: default
```

## 10. `lateinit` và `by lazy`

```kotlin
class Screen {
    lateinit var title: String                 // gán sau; đọc trước khi gán → crash
    val heavy: Data by lazy { loadData() }     // tính 1 lần khi đọc lần đầu
}
```

Trong `MainActivity.kt`: `private var pdfMethodChannel: PdfMethodChannel? = null` — dùng kiểu nullable thay `lateinit`, vì cần set về `null` trong `cleanUpFlutterEngine`.

## 11. Đọc lại code thật của bạn

Mở `app/android/app/src/main/kotlin/com/neuroloop/neuroloop/pdf/brige/PdfMethodChannel.kt` và gạch chân những khái niệm đã học:

| Dòng | Khái niệm |
|------|-----------|
| `class PdfMethodChannel(context: Context, messenger: BinaryMessenger)` | primary constructor |
| `companion object { private const val ... }` | "static" + hằng |
| `private val scope = CoroutineScope(...)` | thuộc tính private, khởi tạo ngay |
| `channel.setMethodCallHandler(::handleMethodCall)` | tham chiếu hàm `::` |
| `val path = call.argument<String>("path")` + `path.isNullOrBlank()` | null-safety |
| `when (call.method) { ... else -> ... }` | `when` |
| `fun dispose()` | hàm public |

## Bài tập

1. Tạo `data class Habit(val id: Int, val name: String, val doneToday: Boolean = false)`. Tạo 1 habit rồi `copy(doneToday = true)`.
2. Tạo `sealed interface LoadState` có `Loading`, `Success(val items: List<String>)`, `Error(val message: String)` và hàm `render(state)` dùng `when` trả về chuỗi mô tả.
3. Viết extension `fun Int.toDurationText(): String` trả về `"1 giờ 5 phút"` khi gọi `65.toDurationText()`.

<details>
<summary>Gợi ý đáp án (bài 3)</summary>

```kotlin
fun Int.toDurationText(): String {
    val h = this / 60
    val m = this % 60
    return when {
        h > 0 && m > 0 -> "$h giờ $m phút"
        h > 0 -> "$h giờ"
        else -> "$m phút"
    }
}
```
</details>

⬅️ [01](01-kotlin-co-ban.md) · ➡️ [03 — Collections & Lambda](03-collections-va-lambda.md)
