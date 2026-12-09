import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:neuroloop/core/theme/tokens/app_theme_extension.dart';
import 'package:neuroloop/domain/extension/app_extension.dart';
import 'package:neuroloop/features/habit/domain/entities/habit.dart';
import 'package:neuroloop/features/habit/presentation/bloc/habit_bloc.dart';
import 'package:neuroloop/features/habit/presentation/pages/habit_detail_view.dart';
import 'package:neuroloop/features/habit/presentation/pages/habit_editor_view.dart';
import 'package:neuroloop/features/habit/presentation/widgets/habit_card.dart';

class HabitsView extends StatefulWidget {
  const HabitsView({super.key});

  @override
  State<HabitsView> createState() => _HabitsViewState();
}

class _HabitsViewState extends State<HabitsView> {
  bool _showArchived = false;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    final l10n = context.l10n;

    return Scaffold(
      backgroundColor: t.colors.surfacePrimary,
      body: SafeArea(
        child: BlocBuilder<HabitBloc, HabitState>(
          builder: (context, state) {
            final habits = _showArchived ? state.archived : state.active;
            final doneToday = state.active.where((h) => h.isDoneToday).length;

            return CustomScrollView(
              slivers: [
                SliverPadding(
                  padding: EdgeInsets.fromLTRB(
                      t.spacing.md, t.spacing.md, t.spacing.sm, t.spacing.sm),
                  sliver: SliverToBoxAdapter(
                    child: Row(
                      children: [
                        Expanded(
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Text(
                                _showArchived
                                    ? l10n.habitArchived
                                    : l10n.habits,
                                style: t.typography.headlineMedium
                                    .copyWith(color: t.colors.contentPrimary),
                              ),
                              if (!_showArchived && state.active.isNotEmpty)
                                Text(
                                  l10n.habitTodayProgress(
                                      doneToday, state.active.length),
                                  style: t.typography.bodyMedium.copyWith(
                                      color: t.colors.contentSecondary),
                                ),
                            ],
                          ),
                        ),
                        IconButton(
                          tooltip:
                              _showArchived ? l10n.habits : l10n.habitArchived,
                          onPressed: () =>
                              setState(() => _showArchived = !_showArchived),
                          icon: Icon(
                            _showArchived
                                ? Icons.inventory_2
                                : Icons.inventory_2_outlined,
                            color: t.colors.contentSecondary,
                          ),
                        ),
                        IconButton.filled(
                          tooltip: l10n.habitNew,
                          onPressed: () => _openEditor(context),
                          style: IconButton.styleFrom(
                            backgroundColor: t.colors.interactivePrimary,
                            foregroundColor: t.colors.contentOnBrand,
                          ),
                          icon: const Icon(Icons.add_rounded),
                        ),
                      ],
                    ),
                  ),
                ),
                if (state.status == HabitStatus.loading && state.habits.isEmpty)
                  const SliverFillRemaining(
                      child: Center(child: CircularProgressIndicator()))
                else if (habits.isEmpty)
                  SliverFillRemaining(
                    hasScrollBody: false,
                    child: _EmptyState(
                      archived: _showArchived,
                      onCreate: () => _openEditor(context),
                    ),
                  )
                else
                  SliverPadding(
                    padding: EdgeInsets.fromLTRB(
                        t.spacing.md, t.spacing.sm, t.spacing.md, t.spacing.xl),
                    sliver: SliverList.separated(
                      itemCount: habits.length,
                      separatorBuilder: (_, __) =>
                          SizedBox(height: t.spacing.sm + 4),
                      itemBuilder: (context, i) {
                        final habit = habits[i];
                        return HabitCard(
                          key: ValueKey(habit.id),
                          habit: habit,
                          onTap: () => _openDetail(context, habit),
                          onToggleToday: () => context.read<HabitBloc>().add(
                              HabitDayToggled(
                                  habitId: habit.id, day: HabitDay.today())),
                        );
                      },
                    ),
                  ),
              ],
            );
          },
        ),
      ),
    );
  }

  void _openEditor(BuildContext context) {
    final bloc = context.read<HabitBloc>();
    Navigator.of(context).push(
      MaterialPageRoute(
        builder: (_) =>
            BlocProvider.value(value: bloc, child: const HabitEditorView()),
      ),
    );
  }

  void _openDetail(BuildContext context, Habit habit) {
    final bloc = context.read<HabitBloc>();
    Navigator.of(context).push(
      MaterialPageRoute(
        builder: (_) => BlocProvider.value(
            value: bloc, child: HabitDetailView(habitId: habit.id)),
      ),
    );
  }
}

class _EmptyState extends StatelessWidget {
  const _EmptyState({required this.archived, required this.onCreate});

  final bool archived;
  final VoidCallback onCreate;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    final l10n = context.l10n;
    return Padding(
      padding: EdgeInsets.all(t.spacing.xl),
      child: Column(
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          Icon(
            archived ? Icons.inventory_2_outlined : Icons.grid_view_rounded,
            size: 64,
            color: t.colors.contentTertiary,
          ),
          SizedBox(height: t.spacing.md),
          Text(
            archived ? l10n.habitNoArchived : l10n.habitEmptyTitle,
            textAlign: TextAlign.center,
            style: t.typography.titleMedium
                .copyWith(color: t.colors.contentPrimary),
          ),
          if (!archived) ...[
            SizedBox(height: t.spacing.xs),
            Text(
              l10n.habitEmptyBody,
              textAlign: TextAlign.center,
              style: t.typography.bodyMedium
                  .copyWith(color: t.colors.contentSecondary),
            ),
            SizedBox(height: t.spacing.lg),
            FilledButton.icon(
              onPressed: onCreate,
              style: FilledButton.styleFrom(
                backgroundColor: t.colors.interactivePrimary,
                foregroundColor: t.colors.contentOnBrand,
              ),
              icon: const Icon(Icons.add_rounded),
              label: Text(l10n.habitNew),
            ),
          ],
        ],
      ),
    );
  }
}
