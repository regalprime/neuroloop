import 'package:neuroloop/features/habit/domain/entities/habit.dart';

abstract interface class HabitRepository {
  Future<List<Habit>> getHabits();

  /// Inserts or replaces the habit with the same id.
  Future<void> saveHabit(Habit habit);

  Future<void> deleteHabit(String id);

  /// Persists the full list in the given order.
  Future<void> saveOrder(List<Habit> habits);
}
