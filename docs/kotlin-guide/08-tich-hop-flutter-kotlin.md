# 08 — Tích hợp Flutter ↔ Kotlin

Có **3 cơ chế** để Dart và Kotlin nói chuyện với nhau. Dự án bạn đã dùng cơ chế số 1; Dashboard Compose sẽ dùng cơ chế số 3.

| # | Cơ chế | Hướng | Dùng cho | Có trong dự án? |
|---|--------|-------|----------|-----------------|
| 1 | **MethodChannel** | Dart ⇄ Kotlin (hỏi–đáp) | Gọi hàm native, nhận kết quả | ✅ alarm, pdf |
| 2 | **EventChannel** | Kotlin → Dart (luồng sự kiện) | Sensor, tiến trình, sự kiện liên tục | ❌ |
| 3 | **PlatformView** | Kotlin vẽ UI trong cây widget Dart | Nhúng view native (Compose, Map, Camera) | ❌ → bài 09–10 |

(Ngoài ra còn *Pigeon* — sinh code type-safe cho channel; và *FFI/JNI* — gọi C/C++. Chưa cần.)

---

## 1. MethodChannel — đọc code có sẵn của bạn

### Phía Dart — `app/lib/core/platform/alarm_platform_service.dart`

```dart
final _channel = const MethodChannel('com.neuroloop.neuroloop/alarm');

Future<String> scheduleAlarm({...}) async {
  final result = await _channel.invokeMethod<String>('scheduleAlarm', {
    'alarmId': alarmId,
    'timestamp': scheduledAt.millisecondsSinceEpoch,
    'title': title,
    'body': body,
  });
  return result ?? 'unknown';
}
```

### Phía Kotlin — `MainActivity.kt`

```kotlin
MethodChannel(flutterEngine.dartExecutor.binaryMessenger, "com.neuroloop.neuroloop/alarm")
    .setMethodCallHandler { call, result ->
        when (call.method) {
            "scheduleAlarm" -> {
                val id = call.argument<Int>("alarmId")
                ...
                result.success("scheduled")        // trả về cho Dart
            }
            else -> result.notImplemented()        // Dart nhận MissingPluginException
        }
    }
```

### Ba "hợp đồng" phải khớp nhau

1. **Tên channel** — `'com.neuroloop.neuroloop/alarm'` ở cả hai phía (sai 1 ký tự → `MissingPluginException`). Quy ước: `<applicationId>/<tính năng>`.
2. **Tên method** — `'scheduleAlarm'`.
3. **Kiểu & tên tham số** — Dart gửi `Map`, Kotlin đọc `call.argument<T>("key")`.

### Bảng ánh xạ kiểu dữ liệu (StandardMessageCodec)

| Dart | Kotlin |
|------|--------|
| `null` | `null` |
| `bool` | `Boolean` |
| `int` | `Int` (nếu vừa 32-bit) **hoặc** `Long` |
| `double` | `Double` |
| `String` | `String` |
| `Uint8List` | `ByteArray` |
| `List` | `List<*>` (`ArrayList`) |
| `Map` | `Map<*, *>` (`HashMap`) |

> ⚠️ **Bẫy `int`**: `millisecondsSinceEpoch` rất lớn nên tới Kotlin là `Long` ✔. Nhưng một số nhỏ như `alarmId = 5` tới là `Int`. Nếu bạn viết `call.argument<Long>("alarmId")` mà Dart gửi số nhỏ → **ClassCastException**. Cách an toàn: `call.argument<Number>("x")?.toLong()`.

### Trả kết quả — mỗi lời gọi phải phản hồi đúng 1 lần

```kotlin
result.success(value)                    // thành công (value có thể null)
result.error("CODE", "message", details) // Dart nhận PlatformException(code, message, details)
result.notImplemented()                  // method không tồn tại
```

Quên gọi → Dart `await` treo mãi. Gọi 2 lần → crash. Trong `PdfMethodChannel.kt` bạn thấy đủ mọi nhánh (`error` khi thiếu path, `success` khi xong, `error` khi exception).

### Phía Dart xử lý lỗi

```dart
try {
  await _channel.invokeMethod('...');
} on PlatformException catch (e) {
  // e.code, e.message
} on MissingPluginException {
  // chạy trên iOS/web/desktop, hoặc quên đăng ký phía native
}
```

### Quy tắc thread

- Handler của MethodChannel chạy trên **main thread**. Việc nặng → `withContext(Dispatchers.IO)` (như `PdfMethodChannel`).
- Phía Dart gọi từ UI isolate là bình thường.

### Tách code cho sạch (mẫu của bạn đã làm)

`MainActivity` đang chứa cả handler alarm lẫn khởi tạo PDF. Mẫu **`PdfMethodChannel`** (một class riêng + `dispose()`) là mẫu tốt hơn — nên refactor alarm theo cùng cách khi có thời gian:

```kotlin
class AlarmMethodChannel(private val context: Context, messenger: BinaryMessenger) {
    private val channel = MethodChannel(messenger, "com.neuroloop.neuroloop/alarm")
    init { channel.setMethodCallHandler(::onMethodCall) }
    private fun onMethodCall(call: MethodCall, result: MethodChannel.Result) { ... }
    fun dispose() = channel.setMethodCallHandler(null)
}
```

---

## 2. EventChannel — Kotlin đẩy sự kiện sang Dart

Dùng khi native cần **liên tục** gửi dữ liệu (ví dụ: người dùng bấm "hoàn thành" trong Compose → Flutter cần biết).

Kotlin:

```kotlin
EventChannel(messenger, "com.neuroloop.neuroloop/dashboard_events").setStreamHandler(
    object : EventChannel.StreamHandler {
        private var sink: EventChannel.EventSink? = null
        override fun onListen(arguments: Any?, events: EventChannel.EventSink) { sink = events }
        override fun onCancel(arguments: Any?) { sink = null }
        // ở đâu đó:  sink?.success(mapOf("type" to "alarmScheduled", "id" to 5))
    }
)
```

Dart:

```dart
const EventChannel('com.neuroloop.neuroloop/dashboard_events')
    .receiveBroadcastStream()
    .listen((event) { /* event là Map */ });
```

Với Dashboard "thuần Kotlin" bạn gần như **không cần** EventChannel — nhưng nếu muốn Flutter biết (vd để cập nhật badge) thì đây là cách.

---

## 3. PlatformView — nhúng UI native

Dart:

```dart
AndroidView(
  viewType: 'neuroloop/dashboard',          // khóa nhận dạng
  creationParams: {'isDark': true},         // dữ liệu khởi tạo
  creationParamsCodec: const StandardMessageCodec(),
)
```

Kotlin: đăng ký `PlatformViewFactory` với đúng `viewType` đó — chi tiết ở [bài 09](09-nhung-compose-vao-flutter.md).

---

## 4. Flutter ↔ Kotlin: ai làm gì?

Quy tắc kiến trúc ngắn gọn cho dự án này:

| Việc | Đặt ở đâu |
|------|-----------|
| Điều hướng giữa các tab (go_router), theme chung | Flutter |
| Logic có sẵn dùng chung nhiều màn | Flutter (Bloc/domain) |
| API hệ thống Android (alarm, notification) | Kotlin |
| **Màn Dashboard** (UI + logic đặt báo thức) | **Kotlin thuần** (Compose + AlarmManagerHelper) |
| Gọi từ Dart xuống Kotlin | MethodChannel mỏng, **không** chứa logic nghiệp vụ |

Nguyên tắc "mỏng ở biên": mỗi channel chỉ dịch tham số → gọi class Kotlin thật → dịch kết quả. Logic thật nằm trong class riêng (như `AlarmManagerHelper`, `PdfTextExtractor`) để có thể test không cần Flutter.

## 5. Gỡ lỗi channel

| Triệu chứng | Nguyên nhân thường gặp |
|-------------|------------------------|
| `MissingPluginException(No implementation found for method X on channel Y)` | Sai tên channel/method; chưa rebuild native (hot reload **không** nạp lại Kotlin); chạy trên nền tảng khác Android |
| `PlatformException(INVALID_ARGUMENT…)` | Thiếu/sai key tham số |
| `ClassCastException` trong Logcat | Sai kiểu (Int ↔ Long) |
| Dart `await` treo | Kotlin quên gọi `result.*` |

Sau mỗi lần sửa Kotlin: **Stop app rồi Run lại**, đừng dùng hot reload/restart.

⬅️ [07](07-state-trong-compose.md) · ➡️ [09 — Nhúng Compose vào Flutter](09-nhung-compose-vao-flutter.md)
