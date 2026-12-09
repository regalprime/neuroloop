import 'package:flutter/material.dart';

import '../../theme/tokens/app_theme_extension.dart';
import '../foundation/app_tone.dart';

/// Inline, persistent message inside the page (unlike a toast, it stays
/// until the condition is resolved or the user dismisses it).
class AppBanner extends StatelessWidget {
  const AppBanner({
    super.key,
    required this.message,
    this.title,
    this.tone = AppTone.info,
    this.icon,
    this.actionLabel,
    this.onAction,
    this.onDismiss,
  });

  final String message;
  final String? title;
  final AppTone tone;
  final IconData? icon;
  final String? actionLabel;
  final VoidCallback? onAction;
  final VoidCallback? onDismiss;

  IconData get _defaultIcon => switch (tone) {
        AppTone.success => Icons.check_circle_outline_rounded,
        AppTone.warning => Icons.warning_amber_rounded,
        AppTone.error => Icons.error_outline_rounded,
        _ => Icons.info_outline_rounded,
      };

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    final c = t.colors;
    final colors = tone.resolve(context);
    return Semantics(
      liveRegion: tone == AppTone.error || tone == AppTone.warning,
      container: true,
      child: Container(
        padding: EdgeInsets.fromLTRB(
            t.spacing.md, t.spacing.sm + 4, t.spacing.xs, t.spacing.sm + 4),
        decoration: BoxDecoration(
          color: colors.subtle,
          borderRadius: BorderRadius.circular(t.radius.md),
          border: Border.all(color: colors.solid.withValues(alpha: 0.3)),
        ),
        child: Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Padding(
              padding: const EdgeInsets.only(top: 1),
              child: Icon(icon ?? _defaultIcon,
                  size: t.size.iconSm + 2, color: colors.solid),
            ),
            SizedBox(width: t.spacing.sm + 4),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  if (title != null)
                    Text(title!,
                        style: t.typography.titleSmall
                            .copyWith(color: c.contentPrimary)),
                  Text(message,
                      style: t.typography.bodyMedium
                          .copyWith(color: c.contentPrimary)),
                  if (actionLabel != null && onAction != null)
                    Padding(
                      padding: EdgeInsets.only(top: t.spacing.xs),
                      child: GestureDetector(
                        onTap: onAction,
                        child: Text(
                          actionLabel!,
                          style: t.typography.labelLarge.copyWith(
                            color: colors.solid,
                            fontWeight: FontWeight.w700,
                          ),
                        ),
                      ),
                    ),
                ],
              ),
            ),
            if (onDismiss != null)
              IconButton(
                visualDensity: VisualDensity.compact,
                tooltip: MaterialLocalizations.of(context).closeButtonTooltip,
                onPressed: onDismiss,
                icon: Icon(Icons.close_rounded,
                    size: t.size.iconSm, color: c.contentSecondary),
              )
            else
              SizedBox(width: t.spacing.sm + 4),
          ],
        ),
      ),
    );
  }
}
