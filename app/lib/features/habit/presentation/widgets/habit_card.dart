import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:neuroloop/core/theme/tokens/app_theme_extension.dart';
import 'package:neuroloop/domain/extension/app_extension.dart';
import 'package:neuroloop/features/habit/domain/entities/habit.dart';
import 'package:neuroloop/features/habit/presentation/widgets/habit_heatmap.dart';
import 'package:neuroloop/features/habit/presentation/widgets/habit_style.dart';

class HabitCard extends StatelessWidget {
  const HabitCard({
    super.key,
    required this.habit,
    required this.onTap,
    required this.onToggleToday,
  });

  final Habit habit;
  final VoidCallback onTap;
  final VoidCallback onToggleToday;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    final color = HabitPalette.of(habit.colorIndex);
    final streak = habit.currentStreak;

    return Material(
      color: t.colors.surfaceSecondary,
      borderRadius: BorderRadius.circular(20),
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: onTap,
        child: Padding(
          padding: EdgeInsets.all(t.spacing.md),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                children: [
                  HabitIconBadge(habit: habit, size: 44),
                  SizedBox(width: t.spacing.sm + 4),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          habit.name,
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                          style: t.typography.titleMedium.copyWith(
                            color: t.colors.contentPrimary,
                            fontWeight: FontWeight.w600,
                          ),
                        ),
                        if (habit.description.isNotEmpty)
                          Text(
                            habit.description,
                            maxLines: 1,
                            overflow: TextOverflow.ellipsis,
                            style: t.typography.bodySmall
                                .copyWith(color: t.colors.contentSecondary),
                          )
                        else if (streak > 0)
                          Text(
                            '🔥 ${context.l10n.habitDays(streak)}',
                            style: t.typography.bodySmall
                                .copyWith(color: t.colors.contentSecondary),
                          ),
                      ],
                    ),
                  ),
                  SizedBox(width: t.spacing.sm),
                  _CheckButton(
                    done: habit.isDoneToday,
                    color: color,
                    onPressed: onToggleToday,
                  ),
                ],
              ),
              SizedBox(height: t.spacing.md),
              HabitHeatmap(habit: habit, color: color),
            ],
          ),
        ),
      ),
    );
  }
}

class HabitIconBadge extends StatelessWidget {
  const HabitIconBadge({super.key, required this.habit, this.size = 44});

  final Habit habit;
  final double size;

  @override
  Widget build(BuildContext context) {
    final color = HabitPalette.of(habit.colorIndex);
    return Container(
      width: size,
      height: size,
      decoration: BoxDecoration(
        color: color.withValues(alpha: 0.18),
        borderRadius: BorderRadius.circular(size * 0.3),
      ),
      child:
          Icon(HabitIcons.of(habit.iconIndex), color: color, size: size * 0.55),
    );
  }
}

class _CheckButton extends StatelessWidget {
  const _CheckButton(
      {required this.done, required this.color, required this.onPressed});

  final bool done;
  final Color color;
  final VoidCallback onPressed;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    return Semantics(
      button: true,
      checked: done,
      child: GestureDetector(
        onTap: () {
          HapticFeedback.lightImpact();
          onPressed();
        },
        child: AnimatedContainer(
          duration: t.motion.fast,
          curve: t.motion.easeOut,
          width: 44,
          height: 44,
          decoration: BoxDecoration(
            color: done ? color : color.withValues(alpha: 0.14),
            borderRadius: BorderRadius.circular(14),
          ),
          child: Icon(
            Icons.check_rounded,
            color: done ? onColor(color) : color,
            size: 26,
          ),
        ),
      ),
    );
  }
}
