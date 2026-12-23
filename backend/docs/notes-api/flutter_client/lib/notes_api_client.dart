import 'dart:convert';

import 'package:http/http.dart' as http;

import 'note_models.dart';

/// Server có trả lời, nhưng là báo lỗi.
/// Mất mạng hoặc quá giờ thì là `http.ClientException` hoặc `TimeoutException`.
class ApiException implements Exception {
  const ApiException({
    required this.statusCode,
    required this.code,
    required this.message,
    this.field,
  });

  final int statusCode;

  /// Dùng để xử lý trong code, ví dụ `note_not_found`, `validation_failed`.
  final String code;
  final String message;

  /// Ô nhập bị sai, có giá trị khi `code` là `validation_failed`.
  final String? field;

  bool get isUnauthorized => code == 'unauthorized';

  @override
  String toString() => 'ApiException($statusCode, $code): $message';
}

class NotesApiClient {
  NotesApiClient({
    required this.baseUrl,
    required this.readToken,
    http.Client? httpClient,
  }) : _http = httpClient ?? http.Client();

  /// Ví dụ `http://10.0.2.2:3000` khi chạy trên Android Emulator.
  final String baseUrl;

  /// Đọc token đã lưu. Trong app nên lưu bằng `flutter_secure_storage`.
  final Future<String?> Function() readToken;

  final http.Client _http;

  static const _timeout = Duration(seconds: 15);

  Future<void> register(String email, String password) => _send(
        'POST',
        '/auth/register',
        body: {'email': email, 'password': password},
      );

  /// Trả về access token, bên gọi tự lưu lại.
  Future<String> login(String email, String password) async {
    final json = await _send(
      'POST',
      '/auth/login',
      body: {'email': email, 'password': password},
    );
    return json!['access_token'] as String;
  }

  Future<NotePage> list({
    String? search,
    String? cursor,
    int limit = 20,
  }) async {
    final json = await _send('GET', '/notes', query: {
      'limit': '$limit',
      if (search != null && search.isNotEmpty) 'q': search,
      if (cursor != null) 'cursor': cursor,
    });
    return NotePage.fromJson(json!);
  }

  Future<Note> get(String id) async =>
      Note.fromJson((await _send('GET', '/notes/$id'))!);

  Future<Note> create({required String title, String body = ''}) async {
    final json = await _send(
      'POST',
      '/notes',
      body: {'title': title, 'body': body},
    );
    return Note.fromJson(json!);
  }

  /// Chỉ gửi những field cần đổi.
  Future<Note> update(String id, {String? title, String? body}) async {
    final json = await _send('PATCH', '/notes/$id', body: {
      if (title != null) 'title': title,
      if (body != null) 'body': body,
    });
    return Note.fromJson(json!);
  }

  Future<void> delete(String id) => _send('DELETE', '/notes/$id');

  void close() => _http.close();

  Future<Map<String, dynamic>?> _send(
    String method,
    String path, {
    Map<String, String>? query,
    Map<String, dynamic>? body,
  }) async {
    final uri =
        Uri.parse('$baseUrl/api/v1$path').replace(queryParameters: query);
    final request = http.Request(method, uri);

    final token = await readToken();
    if (token != null) request.headers['Authorization'] = 'Bearer $token';
    if (body != null) {
      request.headers['Content-Type'] = 'application/json';
      request.body = jsonEncode(body);
    }

    final response = await _http
        .send(request)
        .then(http.Response.fromStream)
        .timeout(_timeout);

    // Giải mã từ bytes bằng utf8 để tiếng Việt không bị vỡ.
    final text = utf8.decode(response.bodyBytes, allowMalformed: true);
    if (response.statusCode >= 200 && response.statusCode < 300) {
      return text.isEmpty ? null : jsonDecode(text) as Map<String, dynamic>;
    }
    throw _toException(response.statusCode, text);
  }

  static ApiException _toException(int statusCode, String text) {
    try {
      final json = jsonDecode(text) as Map<String, dynamic>;
      return ApiException(
        statusCode: statusCode,
        code: json['code'] as String,
        message: json['message'] as String,
        field: json['field'] as String?,
      );
    } catch (_) {
      // Lỗi từ proxy đứng trước server, hoặc 408, không có JSON.
      return ApiException(
        statusCode: statusCode,
        code: 'unknown',
        message: 'Có lỗi xảy ra, vui lòng thử lại',
      );
    }
  }
}
