# 03 — Collections & Lambda

## 1. Collections: chỉ đọc vs đổi được

Kotlin phân biệt rõ hai loại:

| Chỉ đọc | Đổi được | Tạo bằng |
|---------|----------|----------|
| `List<T>` | `MutableList<T>` | `listOf(...)` / `mutableListOf(...)` |
| `Set<T>` | `MutableSet<T>` | `setOf(...)` / `mutableSetOf(...)` |
| `Map<K,V>` | `MutableMap<K,V>` | `mapOf(k to v)` / `mutableMapOf(...)` |

```kotlin
val names = listOf("An", "Bình", "Chi")      // không add/remove được
val todo = mutableListOf("a", "b")
todo.add("c")
todo += "d"                                   // toán tử +=
todo.removeAt(0)

val ages = mapOf("An" to 20, "Bình" to 21)    // `to` tạo cặp
println(ages["An"])                           // 20  (kiểu Int? — có thể null)
val m = mutableMapOf<String, Int>()
m["Chi"] = 22
```

> Với **state của UI**: dùng `List` chỉ đọc + tạo list mới khi thay đổi (`list + item`, `list.filter {...}`), đừng sửa tại chỗ.

## 2. Lambda

Lambda là khối code truyền đi như một giá trị:

```kotlin
val double = { x: Int -> x * 2 }
println(double(4))            // 8

val sum: (Int, Int) -> Int = { a, b -> a + b }   // kiểu hàm: (Int, Int) -> Int
```

| Dart | Kotlin |
|------|--------|
| `(x) => x * 2` | `{ x -> x * 2 }` |
| `int Function(int, int)` | `(Int, Int) -> Int` |
| `void Function()` | `() -> Unit` |
| `void Function(String)?` | `((String) -> Unit)?` |

### Quy tắc `it`

Lambda có đúng **1 tham số** thì không cần đặt tên, dùng `it`:

```kotlin
listOf(1, 2, 3).map { it * 2 }      // [2, 4, 6]
```

### Trailing lambda — cú pháp quan trọng nhất của Compose

Nếu tham số **cuối cùng** của hàm là lambda, viết **ra ngoài ngoặc**:

```kotlin
fun repeatAction(times: Int, action: (Int) -> Unit) { ... }

repeatAction(3, { i -> println(i) })   // đúng nhưng dài
repeatAction(3) { i -> println(i) }    // trailing lambda — dùng cách này
```

Nếu hàm chỉ có tham số lambda, bỏ luôn ngoặc tròn:

```kotlin
Button(onClick = { doSomething() }) { Text("OK") }
//                                    └─ trailing lambda: nội dung (content) của Button
```

Bạn sẽ thấy dạng này ở mọi dòng code Compose. Trong dự án hiện tại:

```kotlin
MethodChannel(...).setMethodCallHandler { call, result -> ... }   // trailing lambda
```

### `return@label`

Trong lambda không dùng `return` thường (nó sẽ thoát hàm bao ngoài). Muốn thoát riêng lambda, dùng nhãn:

```kotlin
.setMethodCallHandler { call, result ->
    if (id == null) {
        result.error(...)
        return@setMethodCallHandler       // thoát lambda này
    }
}
```

Đây chính là dòng bạn thấy trong `MainActivity.kt`.

## 3. Hàm xử lý collection (thay cho vòng `for` dài dòng)

```kotlin
val nums = listOf(1, 2, 3, 4, 5, 6)

nums.filter { it % 2 == 0 }          // [2, 4, 6]
nums.map { it * it }                 // [1, 4, 9, 16, 25, 36]
nums.sum()                           // 21
nums.sumOf { it * 2 }                // 42
nums.any { it > 5 }                  // true
nums.all { it > 0 }                  // true
nums.count { it < 3 }                // 2
nums.first { it > 3 }                // 4  (không có → ném lỗi)
nums.firstOrNull { it > 100 }        // null
nums.take(2)                         // [1, 2]
nums.drop(4)                         // [5, 6]
nums.sortedByDescending { it }       // [6, 5, 4, 3, 2, 1]
nums.groupBy { it % 3 }              // {1=[1,4], 2=[2,5], 0=[3,6]}
nums.partition { it > 3 }            // ([4,5,6], [1,2,3])
nums.joinToString(", ")              // "1, 2, 3, 4, 5, 6"
```

Với object:

```kotlin
data class Habit(val name: String, val done: Boolean)
val habits = listOf(Habit("Đọc sách", true), Habit("Thiền", false))

val doneNames = habits.filter { it.done }.map { it.name }
val percent = habits.count { it.done } * 100 / habits.size
```

### Chuỗi lớn: `asSequence()`

```kotlin
bigList.asSequence().filter { ... }.map { ... }.take(10).toList()
```
Xử lý lười, không tạo list trung gian — chỉ cần khi dữ liệu rất lớn.

## 4. Scope functions — `let`, `apply`, `also`, `run`, `with`

Năm hàm nhìn giống nhau nhưng khác ở **`this` hay `it`** và **trả về gì**:

| Hàm | Truy cập object bằng | Trả về | Dùng khi |
|-----|---------------------|--------|----------|
| `let` | `it` | kết quả lambda | xử lý giá trị nullable, biến đổi |
| `apply` | `this` | chính object | **cấu hình object** (như cascade `..` Dart) |
| `also` | `it` | chính object | phụ việc (log) mà không đổi chuỗi |
| `run` | `this` | kết quả lambda | tính toán nhóm trên object |
| `with(obj)` | `this` | kết quả lambda | gọi nhiều hàm trên 1 object |

Ví dụ thật — `AlarmManagerHelper.kt`:

```kotlin
val intent = Intent(context, AlarmReceiver::class.java).apply {
    putExtra("alarm_id", id)       // this = Intent, gọi putExtra không cần `intent.`
    putExtra("title", title)
}
```

`let` với nullable:

```kotlin
val title: String? = call.argument("title")
title?.let { println("Title dài ${it.length}") }   // chỉ chạy khi title != null
```

## 5. Hàm bậc cao tự viết

```kotlin
fun <T> retry(times: Int, block: () -> T): T {
    var lastError: Exception? = null
    repeat(times) {
        try { return block() } catch (e: Exception) { lastError = e }
    }
    throw lastError ?: IllegalStateException()
}

val data = retry(3) { loadFromNetwork() }     // trailing lambda
```

## 6. Tham chiếu hàm `::`

```kotlin
listOf("1", "2").map(String::toInt)        // thay vì { it.toInt() }
channel.setMethodCallHandler(::handleMethodCall)   // PdfMethodChannel.kt
```

## Bài tập

1. Cho `val words = listOf("kotlin", "flutter", "dart", "compose")` — in ra các từ dài hơn 5 ký tự, viết hoa, nối bằng `" | "`.
2. Cho danh sách `Habit(name, done)` — tính phần trăm hoàn thành làm tròn, trả `0` nếu danh sách rỗng.
3. Viết hàm `fun Int.times(action: () -> Unit)` — gọi `3.times { println("hi") }` in 3 lần.

<details>
<summary>Gợi ý</summary>

```kotlin
words.filter { it.length > 5 }.map { it.uppercase() }.joinToString(" | ")

fun percentDone(h: List<Habit>) =
    if (h.isEmpty()) 0 else h.count { it.done } * 100 / h.size

fun Int.times(action: () -> Unit) { repeat(this) { action() } }
```
</details>

⬅️ [02](02-class-va-oop.md) · ➡️ [04 — Coroutines & Flow](04-coroutines-va-flow.md)
