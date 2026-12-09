import 'package:bloc_concurrency/bloc_concurrency.dart';
import 'package:equatable/equatable.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:neuroloop/core/utils/id_generator.dart';
import 'package:neuroloop/features/habit/domain/entities/habit.dart';
import 'package:neuroloop/features/habit/domain/repositories/habit_repository.dart';

part 'habit_event.dart';
part 'habit_state.dart';

class HabitBloc extends Bloc<HabitEvent, HabitState> {
  HabitBloc({
    required HabitRepository repository,
    required IdGenerator idGenerator,
  })  : _repository = repository,
        _idGenerator = idGenerator,
        super(const HabitState()) {
    // Every mutation reads then writes the whole list: run them one at a time.
    on<HabitEvent>(
      (event, emit) => switch (event) {
        HabitsRequested() => _onRequested(emit),
        HabitCreated() => _onCreated(event, emit),
        HabitUpdated() => _onUpdated(event, emit),
        HabitDayToggled() => _onDayToggled(event, emit),
        HabitArchiveToggled() => _onArchiveToggled(event, emit),
        HabitDeleted() => _onDeleted(event, emit),
      },
      transformer: sequential(),
    );
  }

  final HabitRepository _repository;
  final IdGenerator _idGenerator;

  Future<void> _onRequested(Emitter<HabitState> emit) async {
    emit(state.copyWith(status: HabitStatus.loading));
    try {
      final habits = await _repository.getHabits();
      emit(state.copyWith(status: HabitStatus.success, habits: habits));
    } catch (e) {
      emit(state.copyWith(
          status: HabitStatus.failure, errorMessage: e.toString()));
    }
  }

  Future<void> _onCreated(HabitCreated event, Emitter<HabitState> emit) async {
    final habit = Habit(
      id: _idGenerator.generate(),
      name: event.name.trim(),
      description: event.description.trim(),
      iconIndex: event.iconIndex,
      colorIndex: event.colorIndex,
      createdAt: DateTime.now(),
    );
    await _commit(
        emit, [...state.habits, habit], () => _repository.saveHabit(habit));
  }

  Future<void> _onUpdated(HabitUpdated event, Emitter<HabitState> emit) async {
    await _replace(emit, event.habit);
  }

  Future<void> _onDayToggled(
      HabitDayToggled event, Emitter<HabitState> emit) async {
    final habit = state.byId(event.habitId);
    if (habit == null) return;
    // Future days can't be checked in.
    if (event.day.isAfter(HabitDay.today())) return;
    await _replace(emit, habit.toggled(event.day));
  }

  Future<void> _onArchiveToggled(
      HabitArchiveToggled event, Emitter<HabitState> emit) async {
    final habit = state.byId(event.habitId);
    if (habit == null) return;
    await _replace(emit, habit.copyWith(archived: !habit.archived));
  }

  Future<void> _onDeleted(HabitDeleted event, Emitter<HabitState> emit) async {
    final next = state.habits.where((h) => h.id != event.habitId).toList();
    await _commit(emit, next, () => _repository.deleteHabit(event.habitId));
  }

  Future<void> _replace(Emitter<HabitState> emit, Habit habit) async {
    final next = [for (final h in state.habits) h.id == habit.id ? habit : h];
    await _commit(emit, next, () => _repository.saveHabit(habit));
  }

  /// Optimistic update: show the change immediately, roll back if saving fails.
  Future<void> _commit(Emitter<HabitState> emit, List<Habit> next,
      Future<void> Function() persist) async {
    final previous = state.habits;
    emit(state.copyWith(status: HabitStatus.success, habits: next));
    try {
      await persist();
    } catch (e) {
      emit(state.copyWith(
          status: HabitStatus.failure,
          habits: previous,
          errorMessage: e.toString()));
    }
  }
}
