import 'package:flutter/material.dart';

import '../../theme/tokens/app_theme_extension.dart';

/// Opens a modal bottom sheet with the design-system chrome (drag handle,
/// rounded top, optional title, safe-area & keyboard padding).
///
/// Content taller than the screen scrolls automatically.
Future<T?> showAppBottomSheet<T>(
  BuildContext context, {
  String? title,
  required WidgetBuilder builder,
  bool isDismissible = true,
}) {
  return showModalBottomSheet<T>(
    context: context,
    isScrollControlled: true,
    useSafeArea: true,
    isDismissible: isDismissible,
    builder: (ctx) {
      final t = ctx.tokens;
      return Padding(
        // Lift above the on-screen keyboard.
        padding: EdgeInsets.only(bottom: MediaQuery.viewInsetsOf(ctx).bottom),
        child: SingleChildScrollView(
          padding:
              EdgeInsets.fromLTRB(t.spacing.md, 0, t.spacing.md, t.spacing.lg),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              if (title != null) ...[
                Semantics(
                  header: true,
                  child: Text(
                    title,
                    style: t.typography.titleLarge
                        .copyWith(color: t.colors.contentPrimary),
                  ),
                ),
                SizedBox(height: t.spacing.md),
              ],
              builder(ctx),
            ],
          ),
        ),
      );
    },
  );
}
