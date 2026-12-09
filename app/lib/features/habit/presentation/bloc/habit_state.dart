part of 'habit_bloc.dart';

enum HabitStatus { initial, loading, success, failure }

final class HabitState extends Equatable {
  const HabitState({
    this.status = HabitStatus.initial,
    this.habits = const [],
    this.errorMessage,
  });

  final HabitStatus status;
  final List<Habit> habits;
  final String? errorMessage;

  List<Habit> get active => habits.where((h) => !h.archived).toList();

  List<Habit> get archived => habits.where((h) => h.archived).toList();

  Habit? byId(String id) {
    for (final h in habits) {
      if (h.id == id) return h;
    }
    return null;
  }

  HabitState copyWith({
    HabitStatus? status,
    List<Habit>? habits,
    String? errorMessage,
  }) {
    return HabitState(
      status: status ?? this.status,
      habits: habits ?? this.habits,
      errorMessage: errorMessage,
    );
  }

  @override
  List<Object?> get props => [status, habits, errorMessage];
}
