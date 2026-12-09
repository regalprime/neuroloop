import 'package:equatable/equatable.dart';

/// A day is stored as an `int` key `yyyymmdd` (local calendar day), which is
/// compact, sortable and immune to time-zone / DST drift.
abstract final class HabitDay {
  static int key(DateTime d) => d.year * 10000 + d.month * 100 + d.day;

  static DateTime fromKey(int key) =>
      DateTime(key ~/ 10000, (key ~/ 100) % 100, key % 100);

  static DateTime today() {
    final now = DateTime.now();
    return DateTime(now.year, now.month, now.day);
  }

  static int todayKey() => key(DateTime.now());
}

final class Habit extends Equatable {
  const Habit({
    required this.id,
    required this.name,
    this.description = '',
    required this.iconIndex,
    required this.colorIndex,
    required this.createdAt,
    this.archived = false,
    this.completions = const {},
  });

  final String id;
  final String name;
  final String description;

  /// Index into the presentation layer's icon set (kept as an index so icon
  /// fonts can still be tree-shaken in release builds).
  final int iconIndex;

  /// Index into the presentation layer's color palette.
  final int colorIndex;
  final DateTime createdAt;
  final bool archived;

  /// Completed days as [HabitDay] keys.
  final Set<int> completions;

  bool isDoneOn(DateTime day) => completions.contains(HabitDay.key(day));

  bool get isDoneToday => completions.contains(HabitDay.todayKey());

  int get totalCompletions => completions.length;

  /// Consecutive completed days ending today — or yesterday, so a streak
  /// isn't shown as broken before the user has had a chance to check in.
  int get currentStreak {
    var day = HabitDay.today();
    if (!isDoneOn(day)) day = day.subtract(const Duration(days: 1));
    var streak = 0;
    while (isDoneOn(day)) {
      streak++;
      day = DateTime(day.year, day.month, day.day - 1);
    }
    return streak;
  }

  int get bestStreak {
    if (completions.isEmpty) return 0;
    final days = completions.map(HabitDay.fromKey).toList()..sort();
    var best = 1;
    var run = 1;
    for (var i = 1; i < days.length; i++) {
      final expected =
          DateTime(days[i - 1].year, days[i - 1].month, days[i - 1].day + 1);
      run = days[i] == expected ? run + 1 : 1;
      if (run > best) best = run;
    }
    return best;
  }

  /// Share of days completed since the habit was created (0..1).
  double get completionRate {
    final start = DateTime(createdAt.year, createdAt.month, createdAt.day);
    final earliest = completions.isEmpty
        ? start
        : completions
            .map(HabitDay.fromKey)
            .reduce((a, b) => a.isBefore(b) ? a : b);
    final from = earliest.isBefore(start) ? earliest : start;
    final days = HabitDay.today().difference(from).inDays + 1;
    if (days <= 0) return 0;
    return (completions.length / days).clamp(0, 1).toDouble();
  }

  Habit copyWith({
    String? name,
    String? description,
    int? iconIndex,
    int? colorIndex,
    bool? archived,
    Set<int>? completions,
  }) {
    return Habit(
      id: id,
      name: name ?? this.name,
      description: description ?? this.description,
      iconIndex: iconIndex ?? this.iconIndex,
      colorIndex: colorIndex ?? this.colorIndex,
      createdAt: createdAt,
      archived: archived ?? this.archived,
      completions: completions ?? this.completions,
    );
  }

  Habit toggled(DateTime day) {
    final key = HabitDay.key(day);
    final next = {...completions};
    if (!next.remove(key)) next.add(key);
    return copyWith(completions: next);
  }

  @override
  List<Object?> get props => [
        id,
        name,
        description,
        iconIndex,
        colorIndex,
        createdAt,
        archived,
        completions
      ];
}
