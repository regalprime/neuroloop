import 'package:flutter/material.dart';

import '../../theme/tokens/app_theme_extension.dart';
import '../foundation/app_tone.dart';

/// Short, transient feedback ("Saved", "Removed — Undo").
///
/// Built on [ScaffoldMessenger] so it survives page transitions and queues
/// correctly; a new toast replaces the current one instead of stacking.
abstract final class AppToast {
  static void show(
    BuildContext context, {
    required String message,
    AppTone tone = AppTone.neutral,
    String? actionLabel,
    VoidCallback? onAction,
    Duration duration = const Duration(seconds: 4),
  }) {
    final t = context.tokens;
    final c = t.colors;
    final icon = switch (tone) {
      AppTone.success => Icons.check_circle_rounded,
      AppTone.warning => Icons.warning_rounded,
      AppTone.error => Icons.error_rounded,
      AppTone.info || AppTone.brand => Icons.info_rounded,
      AppTone.neutral => null,
    };
    final iconColor = switch (tone) {
      // Lighter steps read better on the inverse (dark/light) toast surface.
      AppTone.success => c.statusSuccessSubtle,
      AppTone.warning => c.statusWarningSubtle,
      AppTone.error => c.statusErrorSubtle,
      _ => c.contentInverse,
    };

    ScaffoldMessenger.of(context)
      ..hideCurrentSnackBar()
      ..showSnackBar(
        SnackBar(
          duration: duration,
          content: Row(
            children: [
              if (icon != null) ...[
                Icon(icon, size: t.size.iconSm + 2, color: iconColor),
                SizedBox(width: t.spacing.sm + 4),
              ],
              Expanded(child: Text(message)),
            ],
          ),
          action: actionLabel == null || onAction == null
              ? null
              : SnackBarAction(label: actionLabel, onPressed: onAction),
        ),
      );
  }
}
