import 'package:flutter/material.dart';

import '../../theme/tokens/app_theme_extension.dart';
import 'app_button.dart';

/// Placeholder for "nothing here yet" and error screens. Always explain
/// *why* it's empty and, when possible, offer the next step via [actionLabel].
class AppEmptyState extends StatelessWidget {
  const AppEmptyState({
    super.key,
    required this.icon,
    required this.title,
    this.message,
    this.actionLabel,
    this.onAction,
    this.actionIcon,
  });

  final IconData icon;
  final String title;
  final String? message;
  final String? actionLabel;
  final VoidCallback? onAction;
  final IconData? actionIcon;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    final c = t.colors;
    return Padding(
      padding: EdgeInsets.all(t.spacing.xl),
      child: Column(
        mainAxisAlignment: MainAxisAlignment.center,
        mainAxisSize: MainAxisSize.min,
        children: [
          Container(
            width: 88,
            height: 88,
            decoration: BoxDecoration(
                color: c.surfaceSecondary, shape: BoxShape.circle),
            child:
                Icon(icon, size: t.size.iconLg + 8, color: c.contentTertiary),
          ),
          SizedBox(height: t.spacing.lg),
          Text(
            title,
            textAlign: TextAlign.center,
            style: t.typography.titleMedium.copyWith(color: c.contentPrimary),
          ),
          if (message != null) ...[
            SizedBox(height: t.spacing.xs),
            Text(
              message!,
              textAlign: TextAlign.center,
              style:
                  t.typography.bodyMedium.copyWith(color: c.contentSecondary),
            ),
          ],
          if (actionLabel != null && onAction != null) ...[
            SizedBox(height: t.spacing.lg),
            AppButton(
                label: actionLabel!,
                leadingIcon: actionIcon,
                onPressed: onAction),
          ],
        ],
      ),
    );
  }
}
