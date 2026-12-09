import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:intl/intl.dart';
import 'package:neuroloop/core/theme/tokens/app_theme_extension.dart';
import 'package:neuroloop/domain/extension/app_extension.dart';
import 'package:neuroloop/features/habit/domain/entities/habit.dart';
import 'package:neuroloop/features/habit/presentation/bloc/habit_bloc.dart';
import 'package:neuroloop/features/habit/presentation/pages/habit_editor_view.dart';
import 'package:neuroloop/features/habit/presentation/widgets/habit_card.dart';
import 'package:neuroloop/features/habit/presentation/widgets/habit_heatmap.dart';
import 'package:neuroloop/features/habit/presentation/widgets/habit_style.dart';

enum _MenuAction { archive, delete }

class HabitDetailView extends StatelessWidget {
  const HabitDetailView({super.key, required this.habitId});

  final String habitId;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    final l10n = context.l10n;

    return BlocSelector<HabitBloc, HabitState, Habit?>(
      selector: (state) => state.byId(habitId),
      builder: (context, habit) {
        // Deleted while open: show an empty page until the pop completes.
        if (habit == null) {
          return Scaffold(backgroundColor: t.colors.surfacePrimary);
        }
        final color = HabitPalette.of(habit.colorIndex);

        return Scaffold(
          backgroundColor: t.colors.surfacePrimary,
          appBar: AppBar(
            backgroundColor: t.colors.surfacePrimary,
            actions: [
              IconButton(
                tooltip: l10n.habitEdit,
                onPressed: () => _edit(context, habit),
                icon: const Icon(Icons.edit_outlined),
              ),
              PopupMenuButton<_MenuAction>(
                onSelected: (action) => switch (action) {
                  _MenuAction.archive => _toggleArchive(context, habit),
                  _MenuAction.delete => _delete(context, habit),
                },
                itemBuilder: (_) => [
                  PopupMenuItem(
                    value: _MenuAction.archive,
                    child: Text(habit.archived
                        ? l10n.habitUnarchive
                        : l10n.habitArchive),
                  ),
                  PopupMenuItem(
                    value: _MenuAction.delete,
                    child: Text(l10n.delete,
                        style: TextStyle(color: t.colors.statusError)),
                  ),
                ],
              ),
            ],
          ),
          body: SafeArea(
            child: ListView(
              padding: EdgeInsets.fromLTRB(
                  t.spacing.md, 0, t.spacing.md, t.spacing.xl),
              children: [
                Row(
                  children: [
                    HabitIconBadge(habit: habit, size: 56),
                    SizedBox(width: t.spacing.md),
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            habit.name,
                            style: t.typography.headlineSmall.copyWith(
                              color: t.colors.contentPrimary,
                              fontWeight: FontWeight.w600,
                            ),
                          ),
                          if (habit.description.isNotEmpty)
                            Text(
                              habit.description,
                              style: t.typography.bodyMedium
                                  .copyWith(color: t.colors.contentSecondary),
                            ),
                        ],
                      ),
                    ),
                  ],
                ),
                if (habit.archived) ...[
                  SizedBox(height: t.spacing.md),
                  _ArchivedBanner(
                      onRestore: () => _toggleArchive(context, habit)),
                ],
                SizedBox(height: t.spacing.lg),
                _StatsGrid(habit: habit, color: color),
                SizedBox(height: t.spacing.lg),
                _Section(
                  child: _MonthCalendar(
                    habit: habit,
                    color: color,
                    onToggle: (day) {
                      HapticFeedback.selectionClick();
                      context
                          .read<HabitBloc>()
                          .add(HabitDayToggled(habitId: habit.id, day: day));
                    },
                  ),
                ),
                SizedBox(height: t.spacing.md),
                _Section(
                  title: l10n.habitHistory,
                  child: HabitHeatmap(
                    habit: habit,
                    color: color,
                    weeks: 53,
                    cellSize: 13,
                    showMonthLabels: true,
                  ),
                ),
              ],
            ),
          ),
        );
      },
    );
  }

  void _edit(BuildContext context, Habit habit) {
    final bloc = context.read<HabitBloc>();
    Navigator.of(context).push(
      MaterialPageRoute(
        builder: (_) => BlocProvider.value(
            value: bloc, child: HabitEditorView(habit: habit)),
      ),
    );
  }

  void _toggleArchive(BuildContext context, Habit habit) {
    context.read<HabitBloc>().add(HabitArchiveToggled(habit.id));
    if (!habit.archived) Navigator.of(context).pop();
  }

  Future<void> _delete(BuildContext context, Habit habit) async {
    final l10n = context.l10n;
    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: Text(l10n.habitDeleteTitle),
        content: Text(l10n.habitDeleteBody(habit.name)),
        actions: [
          TextButton(
              onPressed: () => Navigator.pop(ctx, false),
              child: Text(l10n.cancel)),
          TextButton(
              onPressed: () => Navigator.pop(ctx, true),
              child: Text(l10n.delete)),
        ],
      ),
    );
    if (ok != true || !context.mounted) return;
    context.read<HabitBloc>().add(HabitDeleted(habit.id));
    Navigator.of(context).pop();
  }
}

class _Section extends StatelessWidget {
  const _Section({this.title, required this.child});

  final String? title;
  final Widget child;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    return Container(
      padding: EdgeInsets.all(t.spacing.md),
      decoration: BoxDecoration(
        color: t.colors.surfaceSecondary,
        borderRadius: BorderRadius.circular(20),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          if (title != null) ...[
            Text(title!,
                style: t.typography.titleSmall
                    .copyWith(color: t.colors.contentPrimary)),
            SizedBox(height: t.spacing.md),
          ],
          child,
        ],
      ),
    );
  }
}

class _ArchivedBanner extends StatelessWidget {
  const _ArchivedBanner({required this.onRestore});

  final VoidCallback onRestore;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    final l10n = context.l10n;
    return Container(
      padding: EdgeInsets.only(left: t.spacing.md),
      decoration: BoxDecoration(
        color: t.colors.statusWarning.withValues(alpha: 0.12),
        borderRadius: BorderRadius.circular(14),
      ),
      child: Row(
        children: [
          Icon(Icons.inventory_2_outlined,
              size: 20, color: t.colors.statusWarning),
          SizedBox(width: t.spacing.sm),
          Expanded(
            child: Text(
              l10n.habitArchivedNote,
              style: t.typography.bodyMedium
                  .copyWith(color: t.colors.contentPrimary),
            ),
          ),
          TextButton(onPressed: onRestore, child: Text(l10n.habitUnarchive)),
        ],
      ),
    );
  }
}

class _StatsGrid extends StatelessWidget {
  const _StatsGrid({required this.habit, required this.color});

  final Habit habit;
  final Color color;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    final l10n = context.l10n;
    final stats = [
      (
        Icons.local_fire_department_rounded,
        l10n.habitCurrentStreak,
        l10n.habitDays(habit.currentStreak)
      ),
      (
        Icons.emoji_events_rounded,
        l10n.habitBestStreak,
        l10n.habitDays(habit.bestStreak)
      ),
      (
        Icons.check_circle_rounded,
        l10n.habitTotal,
        '${habit.totalCompletions}'
      ),
      (
        Icons.percent_rounded,
        l10n.habitCompletionRate,
        '${(habit.completionRate * 100).round()}%'
      ),
    ];
    return GridView.count(
      crossAxisCount: 2,
      shrinkWrap: true,
      physics: const NeverScrollableScrollPhysics(),
      mainAxisSpacing: t.spacing.sm,
      crossAxisSpacing: t.spacing.sm,
      childAspectRatio: 2.1,
      children: [
        for (final (icon, label, value) in stats)
          Container(
            padding: EdgeInsets.all(t.spacing.sm + 4),
            decoration: BoxDecoration(
              color: t.colors.surfaceSecondary,
              borderRadius: BorderRadius.circular(16),
            ),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              mainAxisAlignment: MainAxisAlignment.center,
              children: [
                Row(
                  children: [
                    Icon(icon, size: 16, color: color),
                    SizedBox(width: t.spacing.xs),
                    Expanded(
                      child: Text(
                        label,
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: t.typography.labelSmall
                            .copyWith(color: t.colors.contentSecondary),
                      ),
                    ),
                  ],
                ),
                SizedBox(height: t.spacing.xs),
                Text(
                  value,
                  style: t.typography.titleLarge.copyWith(
                    color: t.colors.contentPrimary,
                    fontWeight: FontWeight.w700,
                  ),
                ),
              ],
            ),
          ),
      ],
    );
  }
}

/// Month grid (Monday first). Tap a past day or today to check it in/out.
class _MonthCalendar extends StatefulWidget {
  const _MonthCalendar(
      {required this.habit, required this.color, required this.onToggle});

  final Habit habit;
  final Color color;
  final ValueChanged<DateTime> onToggle;

  @override
  State<_MonthCalendar> createState() => _MonthCalendarState();
}

class _MonthCalendarState extends State<_MonthCalendar> {
  late DateTime _month = DateTime(DateTime.now().year, DateTime.now().month);

  bool get _isCurrentMonth {
    final now = DateTime.now();
    return _month.year == now.year && _month.month == now.month;
  }

  void _shift(int delta) =>
      setState(() => _month = DateTime(_month.year, _month.month + delta));

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    final locale = Localizations.localeOf(context).toString();
    final today = HabitDay.today();
    final daysInMonth = DateTime(_month.year, _month.month + 1, 0).day;
    final leading = _month.weekday - 1; // Monday = 0
    final cells = leading + daysInMonth;
    final rows = (cells / 7).ceil();
    // A Monday-first week, labelled in the current locale.
    final weekdayLabels = [
      for (var i = 0; i < 7; i++)
        DateFormat.E(locale)
            .format(DateTime(2024, 1, 1 + i)), // 2024-01-01 is a Monday
    ];

    return Column(
      children: [
        Row(
          children: [
            Expanded(
              child: Text(
                DateFormat.yMMMM(locale).format(_month),
                style: t.typography.titleSmall
                    .copyWith(color: t.colors.contentPrimary),
              ),
            ),
            IconButton(
              visualDensity: VisualDensity.compact,
              onPressed: () => _shift(-1),
              icon: const Icon(Icons.chevron_left_rounded),
            ),
            IconButton(
              visualDensity: VisualDensity.compact,
              onPressed: _isCurrentMonth ? null : () => _shift(1),
              icon: const Icon(Icons.chevron_right_rounded),
            ),
          ],
        ),
        SizedBox(height: t.spacing.sm),
        Row(
          children: [
            for (final label in weekdayLabels)
              Expanded(
                child: Center(
                  child: Text(
                    label,
                    style: t.typography.labelSmall
                        .copyWith(color: t.colors.contentTertiary),
                  ),
                ),
              ),
          ],
        ),
        SizedBox(height: t.spacing.xs),
        for (var r = 0; r < rows; r++)
          Row(
            children: [
              for (var c = 0; c < 7; c++)
                Expanded(
                  child: AspectRatio(
                    aspectRatio: 1,
                    child: Builder(builder: (_) {
                      final dayNumber = r * 7 + c - leading + 1;
                      if (dayNumber < 1 || dayNumber > daysInMonth) {
                        return const SizedBox();
                      }
                      final day =
                          DateTime(_month.year, _month.month, dayNumber);
                      return _DayCell(
                        day: dayNumber,
                        done: widget.habit.isDoneOn(day),
                        isToday: day == today,
                        isFuture: day.isAfter(today),
                        color: widget.color,
                        onTap: () => widget.onToggle(day),
                      );
                    }),
                  ),
                ),
            ],
          ),
      ],
    );
  }
}

class _DayCell extends StatelessWidget {
  const _DayCell({
    required this.day,
    required this.done,
    required this.isToday,
    required this.isFuture,
    required this.color,
    required this.onTap,
  });

  final int day;
  final bool done;
  final bool isToday;
  final bool isFuture;
  final Color color;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    return Padding(
      padding: const EdgeInsets.all(3),
      child: InkWell(
        customBorder: const CircleBorder(),
        onTap: isFuture ? null : onTap,
        child: AnimatedContainer(
          duration: t.motion.fast,
          decoration: BoxDecoration(
            shape: BoxShape.circle,
            color: done ? color : Colors.transparent,
            border:
                isToday && !done ? Border.all(color: color, width: 2) : null,
          ),
          alignment: Alignment.center,
          child: Text(
            '$day',
            style: t.typography.bodySmall.copyWith(
              fontWeight: isToday || done ? FontWeight.w700 : FontWeight.w400,
              color: done
                  ? onColor(color)
                  : (isFuture
                      ? t.colors.contentDisabled
                      : t.colors.contentPrimary),
            ),
          ),
        ),
      ),
    );
  }
}
