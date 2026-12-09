import 'package:flutter/material.dart';

import '../../theme/tokens/app_theme_extension.dart';

enum AppCardVariant {
  /// Tinted surface, no border — default for grouped content.
  filled,

  /// Page-colored surface with a hairline border.
  outlined,

  /// Floating surface with a shadow — use sparingly.
  elevated,
}

/// Container for a group of related content. Becomes tappable (with ink
/// ripple and button semantics) when [onTap] is set.
class AppCard extends StatelessWidget {
  const AppCard({
    super.key,
    required this.child,
    this.variant = AppCardVariant.filled,
    this.padding,
    this.onTap,
    this.onLongPress,
    this.semanticLabel,
  });

  final Widget child;
  final AppCardVariant variant;

  /// Defaults to `spacing.md` on all sides.
  final EdgeInsetsGeometry? padding;
  final VoidCallback? onTap;
  final VoidCallback? onLongPress;
  final String? semanticLabel;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    final c = t.colors;
    final radius = BorderRadius.circular(t.radius.lg);

    final (Color bg, Border? border, List<BoxShadow> shadow) =
        switch (variant) {
      AppCardVariant.filled => (c.surfaceSecondary, null, t.elevation.level0),
      AppCardVariant.outlined => (
          c.surfacePrimary,
          Border.all(color: c.borderSecondary),
          t.elevation.level0
        ),
      AppCardVariant.elevated => (c.surfaceElevated, null, t.elevation.level1),
    };

    Widget content =
        Padding(padding: padding ?? EdgeInsets.all(t.spacing.md), child: child);
    if (onTap != null || onLongPress != null) {
      content = InkWell(
          onTap: onTap,
          onLongPress: onLongPress,
          borderRadius: radius,
          child: content);
    }

    return Semantics(
      container: true,
      button: onTap != null,
      label: semanticLabel,
      child: DecoratedBox(
        decoration: BoxDecoration(borderRadius: radius, boxShadow: shadow),
        child: Material(
          color: bg,
          shape: RoundedRectangleBorder(
            borderRadius: radius,
            side: border?.top ?? BorderSide.none,
          ),
          clipBehavior: Clip.antiAlias,
          child: content,
        ),
      ),
    );
  }
}
