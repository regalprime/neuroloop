import 'package:flutter/material.dart';

import '../../theme/tokens/app_theme_extension.dart';
import '../foundation/app_tone.dart';

/// Small status label, e.g. "New", "Overdue", "3".
class AppBadge extends StatelessWidget {
  const AppBadge({
    super.key,
    required this.label,
    this.tone = AppTone.neutral,
    this.solid = false,
    this.icon,
  });

  final String label;
  final AppTone tone;

  /// Solid fill for high emphasis; subtle tint by default.
  final bool solid;
  final IconData? icon;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    final colors = tone.resolve(context);
    final bg = solid ? colors.solid : colors.subtle;
    final fg = solid ? colors.onSolid : colors.solid;
    return Container(
      padding: EdgeInsets.symmetric(horizontal: t.spacing.sm, vertical: 2),
      decoration: BoxDecoration(
          color: bg, borderRadius: BorderRadius.circular(t.radius.full)),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          if (icon != null) ...[
            Icon(icon, size: t.size.iconXs - 2, color: fg),
            SizedBox(width: t.spacing.xs),
          ],
          Text(label,
              style: t.typography.labelSmall
                  .copyWith(color: fg, fontWeight: FontWeight.w600)),
        ],
      ),
    );
  }
}
