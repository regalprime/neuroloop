// Chạy khi api, worker và Mailpit đang bật: dart run example/demo.dart
import 'dart:convert';

import 'package:http/http.dart' as http;
import 'package:notes_client/auth_models.dart';
import 'package:notes_client/notes_api_client.dart';

Future<void> main(List<String> args) async {
  final tokens = InMemoryTokenStorage();
  final api = NotesApiClient(
    baseUrl: args.isEmpty ? 'http://127.0.0.1:3000' : args.first,
    tokens: tokens,
  );

  // Email mới mỗi lần chạy để luôn bắt đầu từ bước đăng ký.
  final email = 'demo${DateTime.now().microsecondsSinceEpoch}@example.com';
  await api.register(email, 'mat-khau-dai-du');
  try {
    await api.login(email, 'mat-khau-dai-du');
  } on ApiException catch (e) {
    print('Chưa xác nhận email: $e');
  }
  await api.verifyEmail(await tokenFromMailbox(email, 'verify-email'));
  await api.login(email, 'mat-khau-dai-du');
  print('Đã đăng nhập: $email');

  for (var i = 1; i <= 5; i++) {
    await api.create(title: 'Ghi chú $i', body: 'Nội dung có dấu số $i');
  }

  // Cuộn vô hạn: cứ tải tới khi hết cursor.
  String? cursor;
  do {
    final page = await api.list(limit: 2, cursor: cursor);
    print('Một trang: ${page.items.map((n) => n.title).toList()}');
    cursor = page.nextCursor;
  } while (cursor != null);

  final found = (await api.list(search: 'số 3')).items.single;
  print('Tìm thấy: ${found.title}');

  final updated = await api.update(found.id, title: 'Đã sửa');
  print('Sau khi sửa: ${updated.title} / ${updated.body}');

  await api.delete(found.id);
  try {
    await api.get(found.id);
  } on ApiException catch (e) {
    print('Đọc lại sau khi xóa: $e');
  }

  try {
    await api.create(title: '   ');
  } on ApiException catch (e) {
    print('Tiêu đề trống: field=${e.field}, message=${e.message}');
  }

  // Giả làm access token hết hạn. Ba request cùng gặp 401 nhưng chỉ xin token mới một lần.
  final before = (await tokens.read())!;
  await tokens.write(AuthTokens(access: 'het-han', refresh: before.refresh));
  final pages = await Future.wait([api.list(), api.list(), api.list()]);
  final after = (await tokens.read())!;
  print('Tự làm mới token: ${pages.length} request thành công, '
      'token đã đổi: ${after.refresh != before.refresh}');

  await api.forgotPassword(email);
  await api.resetPassword(
    await tokenFromMailbox(email, 'reset-password'),
    'mat-khau-moi',
  );
  try {
    await tokens.write(AuthTokens(access: 'het-han', refresh: after.refresh));
    await api.list();
  } on ApiException catch (e) {
    print('Đổi mật khẩu xong, phiên cũ bị đăng xuất: ${e.isSignedOut}');
  }

  await api.login(email, 'mat-khau-moi');
  await api.logout();
  print('Đã đăng xuất, còn token: ${await tokens.read() != null}');
  api.close();
}

/// Đọc mã trong thư, thay cho việc người dùng bấm vào liên kết.
/// Worker gửi thư mỗi 2 giây nên phải chờ một chút.
Future<String> tokenFromMailbox(String email, String link) async {
  const mailpit = 'http://127.0.0.1:8025/api/v1';
  for (var attempt = 0; attempt < 30; attempt++) {
    final search = Uri.parse('$mailpit/search')
        .replace(queryParameters: {'query': 'to:"$email"'});
    final found = jsonDecode((await http.get(search)).body);
    for (final message in found['messages'] as List<dynamic>) {
      final detail =
          await http.get(Uri.parse('$mailpit/message/${message['ID']}'));
      final text = jsonDecode(utf8.decode(detail.bodyBytes))['Text'] as String;
      final match = RegExp('/$link\\?token=(\\w+)').firstMatch(text);
      if (match != null) return match.group(1)!;
    }
    await Future<void>.delayed(const Duration(milliseconds: 500));
  }
  throw StateError('Không thấy thư $link. Worker đã chạy chưa?');
}
