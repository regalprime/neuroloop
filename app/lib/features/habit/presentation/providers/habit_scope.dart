import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:neuroloop/core/di/injection.dart';
import 'package:neuroloop/features/habit/presentation/bloc/habit_bloc.dart';

class HabitScope extends StatelessWidget {
  const HabitScope({super.key, required this.child});

  final Widget child;

  @override
  Widget build(BuildContext context) {
    return BlocProvider(
      create: (_) => getIt<HabitBloc>()..add(const HabitsRequested()),
      child: child,
    );
  }
}
