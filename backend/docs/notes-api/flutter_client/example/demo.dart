// Chạy khi server đang bật: dart run example/demo.dart
import 'package:notes_client/notes_api_client.dart';

Future<void> main(List<String> args) async {
  String? token;
  final api = NotesApiClient(
    baseUrl: args.isEmpty ? 'http://127.0.0.1:3000' : args.first,
    readToken: () async => token,
  );

  // Email mới mỗi lần chạy để không bị báo trùng.
  final email = 'demo${DateTime.now().microsecondsSinceEpoch}@example.com';
  await api.register(email, 'mat-khau-dai-du');
  token = await api.login(email, 'mat-khau-dai-du');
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
  api.close();
}
