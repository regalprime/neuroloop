import 'package:flutter/material.dart';

import '../../theme/tokens/app_theme_extension.dart';

enum AppIconButtonVariant { standard, filled, tonal, outline }

/// Icon-only button. [tooltip] is **required**: an icon alone has no
/// accessible name, so screen readers would announce just "button".
class AppIconButton extends StatelessWidget {
  const AppIconButton({
    super.key,
    required this.icon,
    required this.tooltip,
    required this.onPressed,
    this.variant = AppIconButtonVariant.standard,
    this.color,
  });

  final IconData icon;
  final String tooltip;
  final VoidCallback? onPressed;
  final AppIconButtonVariant variant;

  /// Overrides the foreground color (standard / outline variants only).
  final Color? color;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    final c = t.colors;
    final iconWidget = Icon(icon, size: t.size.iconMd);
    return switch (variant) {
      AppIconButtonVariant.standard => IconButton(
          tooltip: tooltip,
          onPressed: onPressed,
          color: color ?? c.contentSecondary,
          icon: iconWidget,
        ),
      AppIconButtonVariant.filled => IconButton.filled(
          tooltip: tooltip,
          onPressed: onPressed,
          style: IconButton.styleFrom(
            backgroundColor: c.interactivePrimary,
            foregroundColor: c.contentOnBrand,
            disabledBackgroundColor: c.interactiveDisabled,
          ),
          icon: iconWidget,
        ),
      AppIconButtonVariant.tonal => IconButton.filledTonal(
          tooltip: tooltip,
          onPressed: onPressed,
          style: IconButton.styleFrom(
            backgroundColor: c.interactiveSecondary,
            foregroundColor: c.interactivePrimary,
          ),
          icon: iconWidget,
        ),
      AppIconButtonVariant.outline => IconButton.outlined(
          tooltip: tooltip,
          onPressed: onPressed,
          color: color ?? c.contentPrimary,
          style: IconButton.styleFrom(side: BorderSide(color: c.borderPrimary)),
          icon: iconWidget,
        ),
    };
  }
}
