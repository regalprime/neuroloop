# 21. Gọi API từ Flutter

> **Cần có:** server ở bài 20 đang chạy.

## 1. Địa chỉ server là gì?

`127.0.0.1` trên điện thoại là **chính chiếc điện thoại**, không phải máy tính của bạn. Đây là chỗ hầu như ai cũng vấp.

| Chạy app trên | baseUrl |
|---|---|
| Windows, Chrome, iOS Simulator | `http://127.0.0.1:3000` |
| Android Emulator | `http://10.0.2.2:3000` |
| Điện thoại Android cắm USB | `http://127.0.0.1:3000` **sau khi** chạy lệnh dưới |
| Điện thoại qua Wi-Fi | `http://<IP máy tính>:3000`, server chạy với `HOST=0.0.0.0` và firewall cho phép |

Với điện thoại cắm USB, cách này gọn nhất (chạy lại mỗi khi cắm lại cáp):

```powershell
adb reverse tcp:3000 tcp:3000
```

**Quyền mạng trên Android:** app của bạn đã khai báo sẵn trong `app/android/app/src/main/AndroidManifest.xml`, không cần làm gì thêm. Với project mới thì nhớ thêm dòng này:

```xml
<uses-permission android:name="android.permission.INTERNET"/>
```

**Flutter Web** còn cần server bật `CorsLayer` (bài 15).

## 2. Thêm thư viện

Trong thư mục `app`:

```powershell
flutter pub add http
```

`dio` cũng tốt và có sẵn interceptor. Ở đây dùng `http` cho ít khái niệm.

## 3. Model

```dart
class Note {
  const Note({
    required this.id,
    required this.title,
    required this.body,
    required this.updatedAt,
  });

  final String id;
  final String title;
  final String body;
  final DateTime updatedAt;

  factory Note.fromJson(Map<String, dynamic> json) => Note(
        id: json['id'] as String,
        title: json['title'] as String,
        body: json['body'] as String,
        updatedAt: DateTime.parse(json['updated_at'] as String).toLocal(),
      );
}
```

So với `NoteResponse` bên Rust: tên khóa JSON phải trùng. `created_at` có trong JSON nhưng app không cần thì cứ bỏ qua.

## 4. Lớp gọi API

```dart
import 'dart:convert';

import 'package:http/http.dart' as http;

import 'note.dart';

class ApiException implements Exception {
  const ApiException(this.statusCode, this.message, {this.field});

  final int statusCode;
  final String message;
  final String? field; // có giá trị khi lỗi 422

  @override
  String toString() => 'ApiException($statusCode, $field): $message';
}

class NoteApi {
  NoteApi({required this.baseUrl, http.Client? client})
      : _client = client ?? http.Client();

  final String baseUrl;
  final http.Client _client;

  static const _timeout = Duration(seconds: 10);
  static const _headers = {'Content-Type': 'application/json'};

  Uri _uri(String path, [Map<String, String>? query]) =>
      Uri.parse('$baseUrl$path').replace(queryParameters: query);

  Future<List<Note>> list({int limit = 20, int offset = 0}) async {
    final res = await _client
        .get(_uri('/notes', {'limit': '$limit', 'offset': '$offset'}))
        .timeout(_timeout);
    final data = _decode(res) as List<dynamic>;
    return data.map((e) => Note.fromJson(e as Map<String, dynamic>)).toList();
  }

  Future<Note> create({required String title, String body = ''}) async {
    final res = await _client
        .post(
          _uri('/notes'),
          headers: _headers,
          body: jsonEncode({'title': title, 'body': body}),
        )
        .timeout(_timeout);
    return Note.fromJson(_decode(res) as Map<String, dynamic>);
  }

  Future<void> delete(String id) async {
    final res = await _client.delete(_uri('/notes/$id')).timeout(_timeout);
    _decode(res);
  }

  /// Trả JSON khi thành công, ném [ApiException] khi server báo lỗi.
  dynamic _decode(http.Response res) {
    // Dùng bodyBytes + utf8 để tiếng Việt không bị vỡ
    final text = utf8.decode(res.bodyBytes);
    if (res.statusCode >= 200 && res.statusCode < 300) {
      return text.isEmpty ? null : jsonDecode(text);
    }
    var message = 'Có lỗi xảy ra';
    String? field;
    try {
      final json = jsonDecode(text) as Map<String, dynamic>;
      message = json['message'] as String? ?? message;
      field = json['field'] as String?;
    } catch (_) {
      // Lỗi do axum tự trả (400, 415...) là chữ thường, không phải JSON
    }
    throw ApiException(res.statusCode, message, field: field);
  }
}
```

| Rust | Dart |
|---|---|
| `Json(req): Json<NoteRequest>` | `jsonEncode({...})` |
| `Json<NoteResponse>` | `Note.fromJson(...)` |
| `ApiError` → mã + JSON | `ApiException` |
| `StatusCode::NO_CONTENT` | `text.isEmpty` → `null` |

## 5. Ghép vào kiến trúc của app

```text
Bloc ──▶ NoteRepository (abstract, ở domain)
              ▲
              └── NoteRepositoryImpl ──▶ NoteApi ──▶ server Rust
```

```dart
getIt.registerLazySingleton(
  () => NoteApi(baseUrl: const String.fromEnvironment(
    'API_URL',
    defaultValue: 'http://10.0.2.2:3000',
  )),
);
```

Đổi địa chỉ mà không cần sửa code:

```powershell
flutter run --flavor dev -t lib/main/main_dev.dart --dart-define=API_URL=http://127.0.0.1:3000
```

Trong bloc, bắt từng loại lỗi:

```dart
try {
  final notes = await repository.list();
  emit(NotesLoaded(notes));
} on ApiException catch (e) {
  emit(NotesFailed(e.message));          // server trả lời, nhưng báo lỗi
} on TimeoutException {                  // import 'dart:async';
  emit(const NotesFailed('Mạng quá chậm'));
} on http.ClientException {
  emit(const NotesFailed('Không kết nối được máy chủ'));
}
```

## 6. Không gọi được? Kiểm tra lần lượt

1. Server có đang chạy? Mở `http://127.0.0.1:3000/health` bằng trình duyệt trên máy tính.
2. Mở địa chỉ `baseUrl` đó bằng trình duyệt **trên điện thoại hoặc emulator**.
3. `baseUrl` đúng với bảng ở mục 1 chưa?
4. Terminal server có hiện log request không? Không có nghĩa là request chưa tới nơi.
5. Có log nhưng app lỗi: xem mã trạng thái và body.

## Khi nào thì nối vào app thật?

App đang lưu cục bộ bằng drift và chạy được offline. Chuyển sang server làm phát sinh bài toán đồng bộ (bài 19, mục 8). Hãy tập với một màn hình ghi chú riêng trước, đừng thay kho dữ liệu của tính năng đang chạy.

➡️ Tra cứu: [22. Lỗi thường gặp](22-loi-thuong-gap.md) · [23. Từ điển](23-tu-dien-thuat-ngu.md)
