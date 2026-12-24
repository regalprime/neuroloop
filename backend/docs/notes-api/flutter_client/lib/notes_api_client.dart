import 'dart:convert';

import 'package:http/http.dart' as http;

import 'auth_models.dart';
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

  /// Phiên đã hết hẳn: đưa người dùng về màn hình đăng nhập.
  bool get isSignedOut =>
      code == 'unauthenticated' || code == 'invalid_refresh_token';

  @override
  String toString() => 'ApiException($statusCode, $code): $message';
}

class NotesApiClient {
  NotesApiClient({
    required this.baseUrl,
    required this.tokens,
    http.Client? httpClient,
  }) : _http = httpClient ?? http.Client();

  /// Ví dụ `http://10.0.2.2:3000` khi chạy trên Android Emulator.
  final String baseUrl;

  final TokenStorage tokens;

  final http.Client _http;

  /// Lần làm mới token đang chạy, nếu có. Nhiều request cùng gặp 401 thì dùng chung.
  Future<void>? _refreshing;

  static const _timeout = Duration(seconds: 15);

  // ---------- Tài khoản ----------

  /// Thành công nghĩa là "hãy mở hộp thư", chưa phải là đăng nhập được.
  Future<void> register(String email, String password) => _call(
        'POST',
        '/auth/register',
        body: {'email': email, 'password': password},
      );

  /// [token] lấy từ liên kết trong email.
  Future<void> verifyEmail(String token) =>
      _call('POST', '/auth/verify-email', body: {'token': token});

  Future<void> resendVerification(String email) =>
      _call('POST', '/auth/resend-verification', body: {'email': email});

  Future<void> login(String email, String password) async {
    final json = await _call(
      'POST',
      '/auth/login',
      body: {'email': email, 'password': password},
    );
    await tokens.write(AuthTokens.fromJson(json!));
  }

  /// Máy này luôn quên token, kể cả khi đang mất mạng.
  Future<void> logout() async {
    final current = await tokens.read();
    await tokens.clear();
    if (current == null) return;
    await _call(
      'POST',
      '/auth/logout',
      body: {'refresh_token': current.refresh},
    );
  }

  Future<void> forgotPassword(String email) =>
      _call('POST', '/auth/forgot-password', body: {'email': email});

  Future<void> resetPassword(String token, String newPassword) => _call(
        'POST',
        '/auth/reset-password',
        body: {'token': token, 'password': newPassword},
      );

  // ---------- Ghi chú ----------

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

  /// Gọi đường dẫn cần đăng nhập. Access token hết hạn thì tự xin token mới rồi gọi lại một lần.
  Future<Map<String, dynamic>?> _send(
    String method,
    String path, {
    Map<String, String>? query,
    Map<String, dynamic>? body,
  }) async {
    final used = await tokens.read();
    try {
      return await _call(method, path,
          query: query, body: body, accessToken: used?.access);
    } on ApiException catch (e) {
      if (e.code != 'unauthenticated' || used == null) rethrow;
    }

    await _refresh(used);
    final renewed = await tokens.read();
    return _call(method, path,
        query: query, body: body, accessToken: renewed?.access);
  }

  Future<void> _refresh(AuthTokens used) async {
    // Đang có request khác làm mới: chờ kết quả của nó, không gọi thêm.
    final running = _refreshing;
    if (running != null) return running;

    final refreshing = _doRefresh(used);
    _refreshing = refreshing;
    try {
      await refreshing;
    } finally {
      _refreshing = null;
    }
  }

  Future<void> _doRefresh(AuthTokens used) async {
    // Request khác vừa làm mới xong, hoặc người dùng vừa đăng xuất.
    if ((await tokens.read())?.refresh != used.refresh) return;

    try {
      final json = await _call(
        'POST',
        '/auth/refresh',
        body: {'refresh_token': used.refresh},
      );
      // Trong lúc chờ mà người dùng đã đăng xuất thì không ghi token trở lại.
      if ((await tokens.read())?.refresh == used.refresh) {
        await tokens.write(AuthTokens.fromJson(json!));
      }
    } on ApiException catch (e) {
      if (e.isSignedOut) await tokens.clear();
      rethrow;
    }
  }

  /// Gửi đúng một request.
  Future<Map<String, dynamic>?> _call(
    String method,
    String path, {
    Map<String, String>? query,
    Map<String, dynamic>? body,
    String? accessToken,
  }) async {
    final uri =
        Uri.parse('$baseUrl/api/v1$path').replace(queryParameters: query);
    final request = http.Request(method, uri);

    if (accessToken != null) {
      request.headers['Authorization'] = 'Bearer $accessToken';
    }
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
