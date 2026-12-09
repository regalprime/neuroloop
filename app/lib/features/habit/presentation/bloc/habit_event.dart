part of 'habit_bloc.dart';

sealed class HabitEvent extends Equatable {
  const HabitEvent();

  @override
  List<Object?> get props => [];
}

final class HabitsRequested extends HabitEvent {
  const HabitsRequested();
}

final class HabitCreated extends HabitEvent {
  const HabitCreated({
    required this.name,
    required this.description,
    required this.iconIndex,
    required this.colorIndex,
  });

  final String name;
  final String description;
  final int iconIndex;
  final int colorIndex;

  @override
  List<Object?> get props => [name, description, iconIndex, colorIndex];
}

final class HabitUpdated extends HabitEvent {
  const HabitUpdated(this.habit);

  final Habit habit;

  @override
  List<Object?> get props => [habit];
}

final class HabitDayToggled extends HabitEvent {
  const HabitDayToggled({required this.habitId, required this.day});

  final String habitId;
  final DateTime day;

  @override
  List<Object?> get props => [habitId, day];
}

final class HabitArchiveToggled extends HabitEvent {
  const HabitArchiveToggled(this.habitId);

  final String habitId;

  @override
  List<Object?> get props => [habitId];
}

final class HabitDeleted extends HabitEvent {
  const HabitDeleted(this.habitId);

  final String habitId;

  @override
  List<Object?> get props => [habitId];
}
