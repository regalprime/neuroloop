import 'package:flutter/material.dart';

import '../../theme/tokens/app_theme_extension.dart';
import 'app_button.dart';

/// Confirmation dialog. Returns `true` when confirmed, `false` / `null`
/// otherwise.
///
/// ```dart
/// final ok = await showAppConfirmDialog(
///   context,
///   title: 'Delete habit',
///   message: 'This cannot be undone.',
///   confirmLabel: 'Delete',
///   destructive: true,
/// );
/// ```
///
/// Use [destructive] for irreversible actions: the confirm button turns red
/// and the *cancel* button gets initial focus, so a stray Enter/tap is safe.
Future<bool?> showAppConfirmDialog(
  BuildContext context, {
  required String title,
  String? message,
  required String confirmLabel,
  String? cancelLabel,
  bool destructive = false,
  IconData? icon,
}) {
  return showDialog<bool>(
    context: context,
    builder: (ctx) {
      final t = ctx.tokens;
      final c = t.colors;
      final accent = destructive ? c.statusError : c.interactivePrimary;
      return Dialog(
        insetPadding: EdgeInsets.all(t.spacing.lg),
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 400),
          child: Padding(
            padding: EdgeInsets.all(t.spacing.lg),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                if (icon != null) ...[
                  Container(
                    width: 48,
                    height: 48,
                    decoration: BoxDecoration(
                      color: destructive
                          ? c.statusErrorSubtle
                          : c.interactiveSecondary,
                      shape: BoxShape.circle,
                    ),
                    child: Icon(icon, color: accent),
                  ),
                  SizedBox(height: t.spacing.md),
                ],
                Text(title,
                    style: t.typography.titleLarge
                        .copyWith(color: c.contentPrimary)),
                if (message != null) ...[
                  SizedBox(height: t.spacing.sm),
                  Text(message,
                      style: t.typography.bodyMedium
                          .copyWith(color: c.contentSecondary)),
                ],
                SizedBox(height: t.spacing.lg),
                Row(
                  children: [
                    Expanded(
                      child: Focus(
                        autofocus: destructive,
                        child: AppButton(
                          label: cancelLabel ??
                              MaterialLocalizations.of(ctx).cancelButtonLabel,
                          variant: AppButtonVariant.outline,
                          expand: true,
                          onPressed: () => Navigator.of(ctx).pop(false),
                        ),
                      ),
                    ),
                    SizedBox(width: t.spacing.sm + 4),
                    Expanded(
                      child: AppButton(
                        label: confirmLabel,
                        variant: destructive
                            ? AppButtonVariant.destructive
                            : AppButtonVariant.primary,
                        expand: true,
                        onPressed: () => Navigator.of(ctx).pop(true),
                      ),
                    ),
                  ],
                ),
              ],
            ),
          ),
        ),
      );
    },
  );
}
