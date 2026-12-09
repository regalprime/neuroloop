import 'package:flutter/material.dart';

import '../../theme/tokens/app_theme_extension.dart';
import '../foundation/app_tone.dart';

/// Key metric: icon + big value + caption, e.g. "🔥 12 days · Current streak".
class AppStatTile extends StatelessWidget {
  const AppStatTile({
    super.key,
    required this.label,
    required this.value,
    this.icon,
    this.tone = AppTone.brand,
  });

  final String label;
  final String value;
  final IconData? icon;
  final AppTone tone;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    final c = t.colors;
    final colors = tone.resolve(context);
    return Semantics(
      container: true,
      label: '$label: $value',
      excludeSemantics: true,
      child: Container(
        padding: EdgeInsets.all(t.spacing.md),
        decoration: BoxDecoration(
          color: c.surfaceSecondary,
          borderRadius: BorderRadius.circular(t.radius.lg),
        ),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          mainAxisSize: MainAxisSize.min,
          children: [
            if (icon != null) ...[
              Container(
                padding: EdgeInsets.all(t.spacing.xs + 2),
                decoration: BoxDecoration(
                    color: colors.subtle,
                    borderRadius: BorderRadius.circular(t.radius.sm)),
                child: Icon(icon, size: t.size.iconSm, color: colors.solid),
              ),
              SizedBox(height: t.spacing.sm + 4),
            ],
            Text(
              value,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: t.typography.headlineSmall.copyWith(
                  color: c.contentPrimary, fontWeight: FontWeight.w700),
            ),
            Text(
              label,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style:
                  t.typography.labelMedium.copyWith(color: c.contentSecondary),
            ),
          ],
        ),
      ),
    );
  }
}
