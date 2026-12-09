import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import 'package:neuroloop/core/theme/tokens/app_theme_extension.dart';
import 'package:neuroloop/features/habit/domain/entities/habit.dart';

/// GitHub/HabitKit-style grid: one column per week (Monday on top), the
/// newest week on the right.
class HabitHeatmap extends StatelessWidget {
  const HabitHeatmap({
    super.key,
    required this.habit,
    required this.color,
    this.cellSize = 11,
    this.gap = 3,
    this.weeks,
    this.showMonthLabels = false,
  });

  final Habit habit;
  final Color color;
  final double cellSize;
  final double gap;

  /// Number of weeks to draw. When null, as many as fit the width.
  final int? weeks;
  final bool showMonthLabels;

  @override
  Widget build(BuildContext context) {
    return LayoutBuilder(
      builder: (context, constraints) {
        final step = cellSize + gap;
        final fit = ((constraints.maxWidth + gap) / step).floor();
        final count = weeks ?? fit.clamp(1, 60);
        final grid = _Grid(
          habit: habit,
          color: color,
          cellSize: cellSize,
          gap: gap,
          weeks: count,
          showMonthLabels: showMonthLabels,
        );
        if (weeks == null || count <= fit) return grid;
        // Too wide: scroll, starting from the most recent week.
        return SingleChildScrollView(
          scrollDirection: Axis.horizontal,
          reverse: true,
          child: grid,
        );
      },
    );
  }
}

class _Grid extends StatelessWidget {
  const _Grid({
    required this.habit,
    required this.color,
    required this.cellSize,
    required this.gap,
    required this.weeks,
    required this.showMonthLabels,
  });

  final Habit habit;
  final Color color;
  final double cellSize;
  final double gap;
  final int weeks;
  final bool showMonthLabels;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    final today = HabitDay.today();
    final thisMonday =
        DateTime(today.year, today.month, today.day - (today.weekday - 1));
    final firstMonday = DateTime(
        thisMonday.year, thisMonday.month, thisMonday.day - 7 * (weeks - 1));
    final empty = color.withValues(alpha: 0.14);
    final radius = BorderRadius.circular(cellSize * 0.25);
    final locale = Localizations.localeOf(context).toString();

    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      mainAxisSize: MainAxisSize.min,
      children: [
        if (showMonthLabels)
          Padding(
            padding: EdgeInsets.only(bottom: gap * 2),
            child: SizedBox(
              height: 14,
              width: weeks * (cellSize + gap) - gap,
              child: Stack(
                children: [
                  for (var w = 0; w < weeks; w++)
                    if (_startsMonth(firstMonday, w))
                      Positioned(
                        left: w * (cellSize + gap),
                        child: Text(
                          _monthLabel(locale, _weekStart(firstMonday, w)),
                          style: t.typography.labelSmall
                              .copyWith(color: t.colors.contentTertiary),
                        ),
                      ),
                ],
              ),
            ),
          ),
        Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            for (var w = 0; w < weeks; w++)
              Padding(
                padding: EdgeInsets.only(right: w == weeks - 1 ? 0 : gap),
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    for (var d = 0; d < 7; d++)
                      Padding(
                        padding: EdgeInsets.only(bottom: d == 6 ? 0 : gap),
                        child: Builder(builder: (_) {
                          final start = _weekStart(firstMonday, w);
                          final day =
                              DateTime(start.year, start.month, start.day + d);
                          final future = day.isAfter(today);
                          final done = !future && habit.isDoneOn(day);
                          return Container(
                            width: cellSize,
                            height: cellSize,
                            decoration: BoxDecoration(
                              color: future
                                  ? Colors.transparent
                                  : (done ? color : empty),
                              borderRadius: radius,
                            ),
                          );
                        }),
                      ),
                  ],
                ),
              ),
          ],
        ),
      ],
    );
  }

  static DateTime _weekStart(DateTime firstMonday, int week) =>
      DateTime(firstMonday.year, firstMonday.month, firstMonday.day + 7 * week);

  /// True when this week column contains the 1st of a month.
  static bool _startsMonth(DateTime firstMonday, int week) {
    final start = _weekStart(firstMonday, week);
    final end = DateTime(start.year, start.month, start.day + 6);
    return start.day == 1 || end.month != start.month;
  }

  static String _monthLabel(String locale, DateTime weekStart) {
    final end = DateTime(weekStart.year, weekStart.month, weekStart.day + 6);
    final month =
        weekStart.day == 1 ? weekStart : DateTime(end.year, end.month);
    return DateFormat.MMM(locale).format(month);
  }
}
