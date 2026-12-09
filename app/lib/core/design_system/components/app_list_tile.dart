import 'package:flutter/material.dart';

import '../../theme/tokens/app_theme_extension.dart';

/// One row in a list or settings group.
///
/// [leading] / [trailing] accept any widget (icon, avatar, switch, badge);
/// when [onTap] is set and [trailing] is null a chevron is shown, signalling
/// navigation.
class AppListTile extends StatelessWidget {
  const AppListTile({
    super.key,
    required this.title,
    this.subtitle,
    this.leading,
    this.leadingIcon,
    this.trailing,
    this.onTap,
    this.destructive = false,
    this.showChevron = true,
  });

  final String title;
  final String? subtitle;
  final Widget? leading;

  /// Shortcut for a tinted icon container as [leading].
  final IconData? leadingIcon;
  final Widget? trailing;
  final VoidCallback? onTap;

  /// Renders title and icon in the error color (e.g. "Delete account").
  final bool destructive;
  final bool showChevron;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    final c = t.colors;
    final accent = destructive ? c.statusError : c.interactivePrimary;

    Widget? lead = leading;
    if (lead == null && leadingIcon != null) {
      lead = Container(
        width: 36,
        height: 36,
        decoration: BoxDecoration(
          color: destructive ? c.statusErrorSubtle : c.interactiveSecondary,
          borderRadius: BorderRadius.circular(t.radius.sm + 2),
        ),
        child: Icon(leadingIcon, size: t.size.iconSm + 2, color: accent),
      );
    }

    final trail = trailing ??
        (onTap != null && showChevron
            ? Icon(Icons.chevron_right_rounded,
                color: c.contentTertiary, size: t.size.iconMd)
            : null);

    return InkWell(
      onTap: onTap,
      borderRadius: BorderRadius.circular(t.radius.md),
      child: ConstrainedBox(
        constraints: BoxConstraints(minHeight: t.size.minTouchTarget + 8),
        child: Padding(
          padding: EdgeInsets.symmetric(
              horizontal: t.spacing.md, vertical: t.spacing.sm),
          child: Row(
            children: [
              if (lead != null) ...[lead, SizedBox(width: t.spacing.sm + 4)],
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    Text(
                      title,
                      style: t.typography.bodyLarge.copyWith(
                        color: destructive ? c.statusError : c.contentPrimary,
                      ),
                    ),
                    if (subtitle != null)
                      Text(subtitle!,
                          style: t.typography.bodySmall
                              .copyWith(color: c.contentSecondary)),
                  ],
                ),
              ),
              if (trail != null) ...[SizedBox(width: t.spacing.sm), trail],
            ],
          ),
        ),
      ),
    );
  }
}
