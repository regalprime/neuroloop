import 'package:neuroloop/features/habit/data/datasources/habit_local_data_source.dart';
import 'package:neuroloop/features/habit/data/models/habit_model.dart';
import 'package:neuroloop/features/habit/domain/entities/habit.dart';
import 'package:neuroloop/features/habit/domain/repositories/habit_repository.dart';

class HabitRepositoryImpl implements HabitRepository {
  HabitRepositoryImpl({required HabitLocalDataSource dataSource})
      : _dataSource = dataSource;

  final HabitLocalDataSource _dataSource;

  @override
  Future<List<Habit>> getHabits() async =>
      _dataSource.read().map(HabitModel.fromJson).toList();

  @override
  Future<void> saveHabit(Habit habit) async {
    final habits = await getHabits();
    final i = habits.indexWhere((h) => h.id == habit.id);
    if (i == -1) {
      habits.add(habit);
    } else {
      habits[i] = habit;
    }
    await saveOrder(habits);
  }

  @override
  Future<void> deleteHabit(String id) async {
    final habits = await getHabits();
    habits.removeWhere((h) => h.id == id);
    await saveOrder(habits);
  }

  @override
  Future<void> saveOrder(List<Habit> habits) =>
      _dataSource.write(habits.map(HabitModel.toJson).toList());
}
