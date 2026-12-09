import 'package:flutter/material.dart';

import '../../theme/tokens/app_theme_extension.dart';

/// Selectable pill used for filters and single/multi choice.
class AppChip extends StatelessWidget {
  const AppChip({
    super.key,
    required this.label,
    required this.selected,
    required this.onSelected,
    this.icon,
    this.count,
  });

  final String label;
  final bool selected;
  final ValueChanged<bool>? onSelected;
  final IconData? icon;

  /// Optional counter shown after the label, e.g. "Pending · 3".
  final int? count;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    final c = t.colors;
    final fg = selected ? c.interactivePrimary : c.contentSecondary;
    return Semantics(
      selected: selected,
      button: true,
      child: Material(
        color: selected ? c.interactiveSecondary : c.surfaceSecondary,
        shape: StadiumBorder(
          side: BorderSide(
              color: selected
                  ? c.interactivePrimary.withValues(alpha: 0.4)
                  : c.borderSecondary),
        ),
        clipBehavior: Clip.antiAlias,
        child: InkWell(
          onTap: onSelected == null ? null : () => onSelected!(!selected),
          child: ConstrainedBox(
            constraints: BoxConstraints(minHeight: t.size.controlSm),
            child: Padding(
              padding: EdgeInsets.symmetric(horizontal: t.spacing.sm + 4),
              child: Row(
                mainAxisSize: MainAxisSize.min,
                children: [
                  if (selected)
                    Icon(Icons.check_rounded, size: t.size.iconSm, color: fg)
                  else if (icon != null)
                    Icon(icon, size: t.size.iconSm, color: fg),
                  if (selected || icon != null)
                    SizedBox(width: t.spacing.xs + 2),
                  Text(
                    count == null ? label : '$label · $count',
                    style: t.typography.labelLarge.copyWith(color: fg),
                  ),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }
}
