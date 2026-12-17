# 12 — Lộ trình học & bài tập

Giả định mỗi ngày học 1–2 giờ. Kết thúc tuần 3 bạn tự làm được Dashboard; tuần 4–5 là củng cố.

## Tuần 1 — Ngôn ngữ Kotlin

| Ngày | Nội dung | Việc làm |
|------|----------|----------|
| 1 | [00](00-chuan-bi-moi-truong.md) + [01](01-kotlin-co-ban.md) mục 1–4 | Cài đặt, chạy Playground, làm bài tập 01 |
| 2 | [01](01-kotlin-co-ban.md) mục 5–9 | `when`, vòng lặp, hàm |
| 3 | [02](02-class-va-oop.md) mục 1–5 | class, data class, object |
| 4 | [02](02-class-va-oop.md) mục 6–11 | enum, sealed, extension; đọc `PdfMethodChannel.kt` |
| 5 | [03](03-collections-va-lambda.md) | map/filter, lambda, trailing lambda |
| 6 | [04](04-coroutines-va-flow.md) | suspend, launch, withContext, StateFlow |
| 7 | Ôn tập | Làm **Dự án mini 1** (dưới) |

## Tuần 2 — Android + Compose

| Ngày | Nội dung | Việc làm |
|------|----------|----------|
| 8 | [05](05-android-co-ban.md) | Đọc `AndroidManifest.xml`, `build.gradle`, `MainActivity.kt` |
| 9 | [06](06-jetpack-compose.md) mục 1–5 | Layout, Modifier, theme |
| 10 | [06](06-jetpack-compose.md) mục 6–9 | LazyColumn, Preview |
| 11 | [07](07-state-trong-compose.md) | remember, hoisting, StateFlow |
| 12–13 | Bài tập 06 + 07 | Dựng lại 1 màn hình Flutter của bạn bằng Compose (trong `@Preview`) |
| 14 | Ôn tập | **Dự án mini 2** |

## Tuần 3 — Tích hợp & Dashboard

| Ngày | Nội dung |
|------|----------|
| 15 | [08](08-tich-hop-flutter-kotlin.md) — đọc kỹ cặp `alarm_platform_service.dart` ↔ `MainActivity.kt` |
| 16 | [09](09-nhung-compose-vao-flutter.md) |
| 17–19 | [10](10-thuc-hanh-dashboard-compose.md) Bước 1–7 |
| 20 | [10](10-thuc-hanh-dashboard-compose.md) Bước 8–9 + chạy checklist |
| 21 | [11](11-loi-thuong-gap.md), tổng kết |

## Tuần 4–5 — Củng cố & mở rộng

- Làm các mục "Mở rộng" cuối bài 10.
- Refactor alarm channel khỏi `MainActivity` thành `AlarmMethodChannel` (bài 08, mục 1).
- Viết unit test cho `DashboardStateHolder`.
- Đọc thêm: tài liệu chính thức *Kotlin Koans/Kotlin Docs*, *Jetpack Compose Basics* (codelab), *Compose Phases*.

---

## Dự án mini 1 — CLI Kotlin (cuối tuần 1)

Viết trên Playground, không cần Android: **Quản lý thói quen**.

Yêu cầu:
- `data class Habit(val id: Int, val name: String, val done: Boolean = false)`.
- `class HabitRepository` giữ `MutableList<Habit>`, có `add`, `toggle(id)`, `remove(id)`, `progressPercent()`.
- `sealed interface Command` (Add, Toggle, Remove, Quit) + hàm `parse(line: String): Command?`.
- Vòng lặp đọc lệnh bằng `readlnOrNull()`, in danh sách bằng `joinToString`.

Tiêu chí hoàn thành: dùng đủ `val`, `data class`, `sealed`, `when`, `map/filter`, null-safety, không có `!!`.

<details>
<summary>Gợi ý khung</summary>

```kotlin
data class Habit(val id: Int, val name: String, val done: Boolean = false)

class HabitRepository {
    private val items = mutableListOf<Habit>()
    private var nextId = 1

    fun add(name: String) { items += Habit(nextId++, name) }
    fun toggle(id: Int) {
        val i = items.indexOfFirst { it.id == id }
        if (i >= 0) items[i] = items[i].copy(done = !items[i].done)
    }
    fun remove(id: Int) { items.removeAll { it.id == id } }
    fun all(): List<Habit> = items.toList()
    fun progressPercent(): Int =
        if (items.isEmpty()) 0 else items.count { it.done } * 100 / items.size
}

sealed interface Command {
    data class Add(val name: String) : Command
    data class Toggle(val id: Int) : Command
    data class Remove(val id: Int) : Command
    object Quit : Command
}

fun parse(line: String): Command? {
    val parts = line.trim().split(" ", limit = 2)
    return when (parts[0]) {
        "add" -> parts.getOrNull(1)?.let { Command.Add(it) }
        "toggle" -> parts.getOrNull(1)?.toIntOrNull()?.let { Command.Toggle(it) }
        "remove" -> parts.getOrNull(1)?.toIntOrNull()?.let { Command.Remove(it) }
        "quit" -> Command.Quit
        else -> null
    }
}
```
</details>

## Dự án mini 2 — Màn Thói quen bằng Compose (cuối tuần 2)

Dựng một màn hình `HabitsScreen` (chỉ Preview, chưa nhúng vào Flutter):

- Header + thanh tiến độ (`LinearProgressIndicator`) hiện `% hoàn thành`.
- `LazyColumn` các thói quen; mỗi mục có `Checkbox`, tên (gạch ngang khi hoàn thành: `TextDecoration.LineThrough`).
- Ô nhập + nút "Thêm".
- State nằm trong `HabitsStateHolder` (`StateFlow<HabitsUiState>`), `HabitsScreen` là stateless.

Tiêu chí: Preview chạy được ở cả light/dark; thêm/tick/xóa đều cập nhật UI; `HabitsScreen` không biết holder.

> Bạn đã có `features/habit` trong Flutter — đây là cơ hội so sánh cách làm Bloc với StateFlow.

## Bài tập tích hợp (tuỳ chọn, nâng cao)

1. **Bridge habit**: viết `HabitPlatformView` (PlatformView thứ hai) hiển thị `HabitsScreen`; đăng ký thêm vào `MainActivity`.
2. **Hai chiều**: khi tick một thói quen trong Compose, gửi sự kiện về Dart qua EventChannel; Dart in log.
3. **Theme đồng bộ**: lấy màu primary từ `ThemeData` Flutter, truyền qua `creationParams` (dạng `int` ARGB) và áp vào `lightColorScheme(primary = Color(argb))`.
4. **Test**: viết JUnit test cho holder bằng `runTest` (`kotlinx-coroutines-test`).

## Tự đánh giá (checklist kiến thức)

Bạn đã sẵn sàng khi trả lời được, không cần tra:

- [ ] `val` khác `var`, `?.` khác `?:` khác `!!` như thế nào?
- [ ] Vì sao `data class` + `copy` hợp với UI state?
- [ ] `launch` khác `async`? `withContext(Dispatchers.IO)` để làm gì?
- [ ] `StateFlow` khác `SharedFlow` ở đâu?
- [ ] Thứ tự `Modifier` ảnh hưởng gì?
- [ ] State hoisting là gì, vì sao `DashboardScreen` không biết holder?
- [ ] Vì sao phải đổi sang `FlutterFragmentActivity` để nhúng Compose?
- [ ] Hot reload có áp dụng cho Kotlin không? Phải làm gì thay thế?
- [ ] MethodChannel và PlatformView khác nhau thế nào, khi nào dùng cái nào?

## Tài nguyên tham khảo

- Kotlin Docs: https://kotlinlang.org/docs/home.html
- Kotlin Playground: https://play.kotlinlang.org
- Jetpack Compose (Android Developers): https://developer.android.com/jetpack/compose
- Codelab "Jetpack Compose basics"
- Flutter — Platform channels: https://docs.flutter.dev/platform-integration/platform-channels
- Flutter — Hosting native Android views: https://docs.flutter.dev/platform-integration/android/platform-views

⬅️ [11](11-loi-thuong-gap.md) · [Về mục lục](README.md)
