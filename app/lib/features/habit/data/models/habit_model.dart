import 'package:neuroloop/features/habit/domain/entities/habit.dart';

abstract final class HabitModel {
  static Map<String, dynamic> toJson(Habit h) => {
        'id': h.id,
        'name': h.name,
        'description': h.description,
        'icon': h.iconIndex,
        'color': h.colorIndex,
        'createdAt': h.createdAt.millisecondsSinceEpoch,
        'archived': h.archived,
        'completions': (h.completions.toList()..sort()),
      };

  static Habit fromJson(Map<String, dynamic> json) => Habit(
        id: json['id'] as String,
        name: json['name'] as String? ?? '',
        description: json['description'] as String? ?? '',
        iconIndex: json['icon'] as int? ?? 0,
        colorIndex: json['color'] as int? ?? 0,
        createdAt:
            DateTime.fromMillisecondsSinceEpoch(json['createdAt'] as int? ?? 0),
        archived: json['archived'] as bool? ?? false,
        completions: ((json['completions'] as List?) ?? const [])
            .whereType<int>()
            .toSet(),
      );
}
