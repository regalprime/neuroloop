class AuthTokens {
  const AuthTokens({required this.access, required this.refresh});

  factory AuthTokens.fromJson(Map<String, dynamic> json) => AuthTokens(
        access: json['access_token'] as String,
        refresh: json['refresh_token'] as String,
      );

  /// Gửi kèm mỗi request, sống 15 phút.
  final String access;

  /// Chỉ dùng để xin cặp token mới, sống 30 ngày và dùng được một lần.
  final String refresh;
}

/// Nơi cất token. Trong app hãy hiện thực bằng `flutter_secure_storage`.
abstract interface class TokenStorage {
  Future<AuthTokens?> read();
  Future<void> write(AuthTokens tokens);
  Future<void> clear();
}

/// Cất trong bộ nhớ, tắt app là mất. Dùng cho demo và test.
class InMemoryTokenStorage implements TokenStorage {
  AuthTokens? _tokens;

  @override
  Future<AuthTokens?> read() async => _tokens;

  @override
  Future<void> write(AuthTokens tokens) async => _tokens = tokens;

  @override
  Future<void> clear() async => _tokens = null;
}
