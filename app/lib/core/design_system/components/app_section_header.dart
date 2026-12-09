import 'package:flutter/material.dart';

import '../../theme/tokens/app_theme_extension.dart';

/// Title for a block of content, with an optional trailing action
/// ("See all", a menu, ...).
class AppSectionHeader extends StatelessWidget {
  const AppSectionHeader({
    super.key,
    required this.title,
    this.subtitle,
    this.action,
  });

  final String title;
  final String? subtitle;
  final Widget? action;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    return Semantics(
      header: true,
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.center,
        children: [
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(title,
                    style: t.typography.titleMedium
                        .copyWith(color: t.colors.contentPrimary)),
                if (subtitle != null)
                  Text(subtitle!,
                      style: t.typography.bodySmall
                          .copyWith(color: t.colors.contentSecondary)),
              ],
            ),
          ),
          if (action != null) action!,
        ],
      ),
    );
  }
}
