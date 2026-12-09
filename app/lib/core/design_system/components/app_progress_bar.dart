import 'package:flutter/material.dart';

import '../../theme/tokens/app_theme_extension.dart';
import '../foundation/app_tone.dart';

/// Determinate progress (0..1) with an animated fill and optional label.
class AppProgressBar extends StatelessWidget {
  const AppProgressBar({
    super.key,
    required this.value,
    this.label,
    this.showPercent = false,
    this.tone = AppTone.brand,
    this.height = 8,
  });

  final double value;
  final String? label;
  final bool showPercent;
  final AppTone tone;
  final double height;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    final v = value.clamp(0.0, 1.0);
    final color = tone.resolve(context).solid;
    final percent = '${(v * 100).round()}%';
    return Semantics(
      label: label,
      value: percent,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        mainAxisSize: MainAxisSize.min,
        children: [
          if (label != null || showPercent) ...[
            Row(
              children: [
                if (label != null)
                  Expanded(
                    child: Text(label!,
                        style: t.typography.labelMedium
                            .copyWith(color: t.colors.contentSecondary)),
                  )
                else
                  const Spacer(),
                if (showPercent)
                  Text(percent,
                      style: t.typography.labelMedium
                          .copyWith(color: t.colors.contentPrimary)),
              ],
            ),
            SizedBox(height: t.spacing.xs + 2),
          ],
          ClipRRect(
            borderRadius: BorderRadius.circular(t.radius.full),
            child: SizedBox(
              height: height,
              child: Stack(
                children: [
                  Positioned.fill(
                      child: ColoredBox(color: t.colors.surfaceTertiary)),
                  TweenAnimationBuilder<double>(
                    tween: Tween(end: v),
                    duration: t.motion.slow,
                    curve: t.motion.easeOut,
                    builder: (_, animated, __) => FractionallySizedBox(
                      widthFactor: animated,
                      heightFactor: 1,
                      child: ColoredBox(color: color),
                    ),
                  ),
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }
}
