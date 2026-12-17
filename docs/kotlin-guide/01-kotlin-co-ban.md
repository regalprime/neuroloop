# 01 — Kotlin cơ bản

> Chạy mọi ví dụ trên https://play.kotlinlang.org. Gõ lại bằng tay, đừng copy — tay nhớ lâu hơn mắt.

## 1. Hello, Kotlin

```kotlin
fun main() {
    println("Hello, Kotlin")
}
```

| Dart | Kotlin |
|------|--------|
| `void main() { print('hi'); }` | `fun main() { println("hi") }` |
| Có `;` cuối câu | **Không cần** `;` |
| Chuỗi `'...'` hoặc `"..."` | Chuỗi chỉ dùng `"..."` (ký tự đơn dùng `'a'`) |

## 2. Biến: `val` và `var`

```kotlin
val name = "An"      // bất biến (như `final` trong Dart) — NÊN dùng mặc định
var age = 20         // đổi được
age = 21             // OK
// name = "Bình"     // ❌ lỗi: Val cannot be reassigned
```

Kotlin **suy luận kiểu** (type inference). Muốn ghi rõ kiểu:

```kotlin
val score: Int = 100
val price: Double = 9.99
val isOk: Boolean = true
val letter: Char = 'K'
val text: String = "abc"
val big: Long = 10_000_000_000L   // hậu tố L; dấu _ để dễ đọc
val ratio: Float = 1.5f           // hậu tố f
```

Bảng kiểu cơ bản:

| Kotlin | Dart tương đương | Ghi chú |
|--------|------------------|---------|
| `Int` | `int` | 32-bit. 64-bit là `Long` |
| `Long` | `int` | **Cẩn thận khi qua MethodChannel**: Dart `int` có thể về `Int` hoặc `Long` tùy độ lớn (xem tài liệu 08) |
| `Double` / `Float` | `double` | |
| `Boolean` | `bool` | |
| `String` | `String` | |
| `Unit` | `void` | |
| `Any` | `Object` | |
| `Nothing` | — | hàm không bao giờ trả về (ném lỗi) |

> Quy tắc: **`val` trước, `var` sau**. Chỉ đổi sang `var` khi thật sự cần gán lại.

## 3. String template

```kotlin
val name = "An"
val age = 20
println("Tên: $name, tuổi: $age")            // $biến
println("Năm sau: ${age + 1} tuổi")          // ${biểu thức}
```

Giống `$name` và `${...}` của Dart.

Chuỗi nhiều dòng:

```kotlin
val msg = """
    Dòng 1
    Dòng 2
""".trimIndent()
```

## 4. Null safety — phần quan trọng nhất

Giống Dart: kiểu mặc định **không** nhận `null`, thêm `?` để cho phép.

```kotlin
var a: String = "abc"
// a = null              // ❌ lỗi biên dịch
var b: String? = "abc"
b = null                 // OK
```

Các toán tử (gần như y hệt Dart):

| Mục đích | Kotlin | Dart |
|----------|--------|------|
| Gọi an toàn | `b?.length` | `b?.length` |
| Giá trị mặc định | `b ?: "rỗng"` | `b ?? 'rỗng'` |
| Khẳng định non-null | `b!!.length` | `b!.length` |
| Return/throw khi null | `val x = b ?: return` | `if (b == null) return;` |

Ví dụ thật trong dự án — `MainActivity.kt` đọc tham số từ Dart:

```kotlin
val id = call.argument<Int>("alarmId")       // kiểu Int? (có thể null)
val title = call.argument<String>("title")   // kiểu String?

if (id == null || title == null) {
    result.error("INVALID_ARGUMENT", "Invalid alarm arguments", null)
    return@setMethodCallHandler
}
// Từ đây trở xuống Kotlin TỰ BIẾT id và title không null (smart cast)
AlarmManagerHelper.schedule(context = this, id = id, ...)
```

**Smart cast**: sau khi kiểm tra `!= null`, Kotlin tự coi biến là kiểu không null — không cần `!!`.

Một số hàm tiện: `isNullOrBlank()` (đã dùng trong `PdfMethodChannel.kt`), `isNullOrEmpty()`.

> Tránh `!!` — nó là "ném NullPointerException cho tôi nếu sai". Dùng `?.`, `?:`, hoặc kiểm tra `if`.

## 5. Điều kiện: `if` là biểu thức

```kotlin
val grade = if (score >= 8) "Giỏi" else "Khá"   // if trả về giá trị, không cần toán tử ?:
```

### `when` — thay `switch`, mạnh hơn nhiều

```kotlin
fun describe(x: Int): String = when (x) {
    0 -> "không"
    1, 2, 3 -> "nhỏ"
    in 4..9 -> "vừa"          // khoảng
    else -> "lớn"
}
```

`when` không có đối số — thay chuỗi `if / else if`:

```kotlin
val label = when {
    age < 13 -> "Trẻ em"
    age < 18 -> "Thiếu niên"
    else -> "Người lớn"
}
```

Dùng thật trong dự án (`MainActivity.kt`):

```kotlin
when (call.method) {
    "scheduleAlarm" -> { ... }
    "cancelAlarm" -> { ... }
    else -> result.notImplemented()
}
```

Kiểm tra kiểu trong `when`:

```kotlin
fun show(x: Any) = when (x) {
    is String -> "chuỗi dài ${x.length}"   // x tự thành String
    is Int -> "số ${x + 1}"
    else -> "không rõ"
}
```

## 6. Vòng lặp & khoảng (range)

```kotlin
for (i in 1..5) print(i)          // 1 2 3 4 5   (gồm cả 5)
for (i in 1 until 5) print(i)     // 1 2 3 4     (không gồm 5)
for (i in 5 downTo 1) print(i)    // 5 4 3 2 1
for (i in 0..10 step 2) print(i)  // 0 2 4 6 8 10

val fruits = listOf("táo", "cam", "xoài")
for (f in fruits) println(f)
for ((index, f) in fruits.withIndex()) println("$index: $f")

var n = 3
while (n > 0) { println(n); n-- }
```

Range cũng dùng để kiểm tra: `if (x in 1..100)`.

## 7. Hàm

```kotlin
fun add(a: Int, b: Int): Int {
    return a + b
}

// Hàm 1 biểu thức — viết gọn
fun add2(a: Int, b: Int) = a + b

// Không trả gì → Unit (có thể bỏ)
fun greet(name: String) {
    println("Chào $name")
}
```

### Tham số mặc định & tham số có tên

```kotlin
fun createAlarm(
    title: String,
    minutes: Int = 25,
    vibrate: Boolean = true,
) { /* ... */ }

createAlarm("Học bài")                          // dùng mặc định
createAlarm("Học bài", vibrate = false)         // gọi theo tên
createAlarm(minutes = 5, title = "Nghỉ")        // đổi thứ tự được
```

Trong Dart, tham số có tên phải khai báo trong `{ }`; trong Kotlin **mọi tham số đều gọi theo tên được**. Đó là lý do `AlarmManagerHelper.schedule(context = this, id = id, ...)` đọc rất rõ.

### Dấu phẩy cuối (trailing comma)

Kotlin cho phép `,` cuối danh sách tham số — dự án đang dùng, giống Dart.

### Hàm cục bộ & hàm top-level

Hàm có thể nằm ngoài class (top-level) và lồng trong hàm khác:

```kotlin
fun main() {
    fun square(x: Int) = x * x   // hàm cục bộ
    println(square(4))
}
```

## 8. Xử lý lỗi

```kotlin
try {
    val n = "abc".toInt()
} catch (e: NumberFormatException) {
    println("Không phải số: ${e.message}")
} finally {
    println("luôn chạy")
}

// try là biểu thức
val n = try { "12".toInt() } catch (e: Exception) { 0 }

// Hoặc dùng hàm an toàn
val m = "abc".toIntOrNull() ?: 0
```

Ném lỗi: `throw IllegalArgumentException("sai rồi")`. Kiểm tra điều kiện nhanh:

```kotlin
require(minutes > 0) { "minutes phải > 0" }     // sai → IllegalArgumentException
check(isInitialized) { "chưa khởi tạo" }        // sai → IllegalStateException
```

Kotlin **không có checked exception** — không bắt buộc khai báo/bắt lỗi.

## 9. So sánh nhanh Dart ↔ Kotlin

| Khái niệm | Dart | Kotlin |
|-----------|------|--------|
| Hằng/biến | `final x = 1; var y = 2;` | `val x = 1; var y = 2` |
| Hằng compile-time | `const` | `const val` (top-level/object) |
| Nullable | `String?` | `String?` |
| `??` | `a ?? b` | `a ?: b` |
| Khởi tạo muộn | `late String s;` | `lateinit var s: String` |
| Lambda | `(x) => x + 1` | `{ x -> x + 1 }` |
| Cascade `..` | `a..b()..c()` | `a.apply { b(); c() }` |
| Ép kiểu | `x as String` | `x as String` / `x as? String` (an toàn) |
| Kiểm tra kiểu | `x is String` | `x is String` |
| `switch` | `switch/case` (Dart 3 có `switch` expression) | `when` |
| In ra | `print()` | `println()` |

## Bài tập nhỏ

1. Viết hàm `fizzBuzz(n: Int): String` dùng `when` (3→"Fizz", 5→"Buzz", cả hai→"FizzBuzz", còn lại→ chính số).
2. Viết hàm `parseMinutes(input: String?): Int` trả về số phút, trả 25 nếu `input` null/không phải số/≤ 0.
3. In ra tất cả số chẵn từ 1 đến 20 bằng `for` + `step`.

<details>
<summary>Gợi ý đáp án</summary>

```kotlin
fun fizzBuzz(n: Int): String = when {
    n % 15 == 0 -> "FizzBuzz"
    n % 3 == 0 -> "Fizz"
    n % 5 == 0 -> "Buzz"
    else -> n.toString()
}

fun parseMinutes(input: String?): Int {
    val value = input?.toIntOrNull() ?: return 25
    return if (value > 0) value else 25
}

fun main() {
    for (i in 2..20 step 2) println(i)
}
```
</details>

➡️ Tiếp: [02 — Class & OOP](02-class-va-oop.md)
