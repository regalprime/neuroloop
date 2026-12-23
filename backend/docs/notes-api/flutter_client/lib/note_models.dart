class Note {
  const Note({
    required this.id,
    required this.title,
    required this.body,
    required this.createdAt,
    required this.updatedAt,
  });

  factory Note.fromJson(Map<String, dynamic> json) => Note(
        id: json['id'] as String,
        title: json['title'] as String,
        body: json['body'] as String,
        createdAt: DateTime.parse(json['created_at'] as String).toLocal(),
        updatedAt: DateTime.parse(json['updated_at'] as String).toLocal(),
      );

  final String id;
  final String title;
  final String body;
  final DateTime createdAt;
  final DateTime updatedAt;
}

class NotePage {
  const NotePage({required this.items, required this.nextCursor});

  factory NotePage.fromJson(Map<String, dynamic> json) => NotePage(
        items: [
          for (final item in json['items'] as List<dynamic>)
            Note.fromJson(item as Map<String, dynamic>),
        ],
        nextCursor: json['next_cursor'] as String?,
      );

  final List<Note> items;

  /// Truyền lại vào `list(cursor: ...)` để tải trang sau. `null` là đã hết.
  final String? nextCursor;

  bool get hasMore => nextCursor != null;
}
