# 06 — Jetpack Compose: UI khai báo bằng Kotlin

Compose là **"Flutter của Android"**: UI khai báo, viết bằng hàm, tự rebuild khi state đổi. Bạn đã biết 80% khái niệm — chỉ cần học tên mới.

## 1. Đối chiếu Flutter ↔ Compose

| Flutter | Compose |
|---------|---------|
| `Widget` / `build()` | hàm `@Composable` |
| `StatelessWidget` | `@Composable fun Foo(...)` |
| `StatefulWidget` + `setState` | `remember { mutableStateOf(...) }` |
| `Column` / `Row` / `Stack` | `Column` / `Row` / `Box` |
| `ListView.builder` | `LazyColumn { items(list) { ... } }` |
| `Container(padding, color, ...)` | `Modifier.padding().background()` |
| `Padding` / `SizedBox` / `Expanded` | `Modifier.padding()` / `Spacer` / `Modifier.weight(1f)` |
| `Text` | `Text` |
| `ElevatedButton` | `Button` |
| `TextField` | `TextField` / `OutlinedTextField` |
| `Slider` | `Slider` |
| `ListTile` | `ListItem` |
| `Card` | `Card` |
| `Theme.of(context)` | `MaterialTheme.colorScheme / typography` |
| `Scaffold` | `Scaffold` |
| `ThemeData` | `MaterialTheme(colorScheme = ..., typography = ...)` |
| `SnackBar` | `SnackbarHost` + `SnackbarHostState` |
| `AlertDialog` | `AlertDialog` |
| `InheritedWidget` | `CompositionLocal` |
| Hot reload | `@Preview` (xem trước ngay trong IDE) |

## 2. Composable đầu tiên

```kotlin
@Composable
fun Greeting(name: String) {
    Text(text = "Xin chào, $name!")
}
```

Quy tắc:
- Có `@Composable`, tên **viết hoa** (như widget).
- **Không trả về** gì — nó "phát" UI trực tiếp.
- Gọi composable khác như gọi hàm.
- Tham số = đầu vào (như thuộc tính widget).

## 3. Layout

```kotlin
Column(
    modifier = Modifier.fillMaxWidth().padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),   // khoảng cách giữa các con (như `spacing`)
    horizontalAlignment = Alignment.Start,
) {
    Text("Tiêu đề")
    Text("Mô tả")
}

Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier = Modifier.fillMaxWidth(),
) {
    Text("Trái")
    Text("Phải")
}

Box(contentAlignment = Alignment.Center, modifier = Modifier.size(100.dp)) {
    Text("Giữa")       // các con xếp chồng lên nhau, như Stack
}
```

| Flutter | Compose |
|---------|---------|
| `mainAxisAlignment` | `verticalArrangement` (Column) / `horizontalArrangement` (Row) |
| `crossAxisAlignment` | `horizontalAlignment` (Column) / `verticalAlignment` (Row) |
| `Expanded(child)` | `Modifier.weight(1f)` |
| `SizedBox(height: 8)` | `Spacer(Modifier.height(8.dp))` |
| `SingleChildScrollView` | `Modifier.verticalScroll(rememberScrollState())` |

## 4. Modifier — thay cho "widget lồng widget"

Flutter: bọc `Padding(child: Container(child: ...))`. Compose: **xâu chuỗi modifier**:

```kotlin
Text(
    "Hello",
    modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(MaterialTheme.colorScheme.primaryContainer)
        .clickable { /* ... */ }
        .padding(16.dp),
)
```

> **Thứ tự quan trọng!** `.background(...).padding(16.dp)` → nền phủ cả vùng padding; `.padding(16.dp).background(...)` → nền chỉ phủ phần bên trong padding. Đọc từ trên xuống: mỗi modifier bọc phần phía dưới nó.

Đơn vị: `dp` (kích thước), `sp` (cỡ chữ). Viết `16.dp`, `14.sp`.

Quy ước: composable tái sử dụng nên nhận `modifier: Modifier = Modifier` làm **tham số tùy chọn đầu tiên**, và áp lên phần tử gốc.

```kotlin
@Composable
fun StatCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) { ... }
}
```

## 5. Material 3: màu, chữ, theme

```kotlin
Text(
    "Tiêu đề lớn",
    style = MaterialTheme.typography.headlineMedium,
    color = MaterialTheme.colorScheme.onSurface,
)
```

Bộ màu thường dùng: `primary`, `onPrimary`, `primaryContainer`, `surface`, `onSurface`, `surfaceVariant`, `error`.
Typography: `displayLarge … headlineMedium … titleLarge … bodyLarge … labelSmall`.

Bọc toàn bộ màn hình trong theme:

```kotlin
@Composable
fun NeuroLoopTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) darkColorScheme() else lightColorScheme(),
        content = content,
    )
}
```

## 6. Danh sách

```kotlin
@Composable
fun AlarmList(items: List<Int>, onClick: (Int) -> Unit) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(items) { minutes ->
            ListItem(
                headlineContent = { Text("$minutes phút") },
                modifier = Modifier.clickable { onClick(minutes) },
            )
        }
    }
}
```

Với dữ liệu động, nên thêm `key` để Compose theo dõi đúng phần tử: `items(list, key = { it.id }) { ... }`.

> Đừng đặt `LazyColumn` bên trong `Column(verticalScroll)` — hai thứ cuộn lồng nhau sẽ báo lỗi chiều cao vô hạn. Chọn một.

## 7. Các thành phần hay dùng

```kotlin
Button(onClick = { }) { Text("Đặt báo thức") }
OutlinedButton(onClick = { }) { Text("Hủy") }
TextButton(onClick = { }) { Text("Bỏ qua") }
FilterChip(selected = true, onClick = { }, label = { Text("25 phút") })
Switch(checked = on, onCheckedChange = { on = it })
Slider(value = v, onValueChange = { v = it }, valueRange = 1f..120f)
Card { Column(Modifier.padding(16.dp)) { Text("Nội dung") } }
Divider()                               // Material3 1.2+ đổi tên thành HorizontalDivider()
CircularProgressIndicator()
Icon(Icons.Default.Add, contentDescription = "Thêm")     // contentDescription cho a11y
```

Dự án đã có tài liệu a11y (`docs/architecture/10-accessibility.md`): luôn điền `contentDescription` cho `Icon`/ảnh có ý nghĩa, truyền `null` nếu chỉ trang trí.

## 8. Preview — "hot reload" của Compose

```kotlin
@Preview(showBackground = true)
@Composable
private fun StatCardPreview() {
    NeuroLoopTheme {
        StatCard(title = "Hôm nay", value = "3 báo thức")
    }
}
```

Mở file trong Android Studio → tab **Split/Design** bên phải → thấy UI ngay, sửa code là cập nhật. Thêm `@Preview(uiMode = UI_MODE_NIGHT_YES)` để xem dark mode.

Cần dependency `ui-tooling-preview` + `debugImplementation ui-tooling` (có trong bài 10).

## 9. Recomposition — hiểu để khỏi bị bất ngờ

Khi state đổi, Compose **gọi lại** (recompose) chỉ những composable đọc state đó — giống Flutter rebuild nhưng chi tiết hơn.

Hệ quả:
1. Composable có thể bị gọi **rất nhiều lần**, thứ tự bất kỳ → **không** đặt side-effect (gọi mạng, đặt báo thức) trực tiếp trong thân composable.
2. Mọi tính toán nặng → `remember { ... }` hoặc đưa ra ngoài UI.
3. Truyền dữ liệu bất biến (`data class` với `val`, `List` chỉ đọc) để Compose bỏ qua recompose không cần thiết.

Side-effect đặt đúng chỗ — xem bài 07 (`LaunchedEffect`, callback `onClick`).

## Bài tập

1. Tạo `@Composable fun MetricTile(label: String, value: String, modifier: Modifier = Modifier)`: Card bo góc, label chữ nhỏ trên, value chữ lớn dưới. Viết `@Preview`.
2. Dựng một hàng 3 `MetricTile` chia đều chiều ngang (gợi ý: `Modifier.weight(1f)` cho từng tile).
3. Dựng danh sách 5 mục bằng `LazyColumn` + `ListItem`, mỗi mục có icon tròn chứa số phút.

⬅️ [05](05-android-co-ban.md) · ➡️ [07 — State trong Compose](07-state-trong-compose.md)
