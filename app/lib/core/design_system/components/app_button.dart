import 'package:flutter/material.dart';

import '../../theme/tokens/app_theme_extension.dart';

/// Visual emphasis, highest to lowest. Use at most one [primary] per screen
/// region — it marks *the* action the user is most likely to take.
enum AppButtonVariant { primary, secondary, outline, ghost, destructive }

enum AppButtonSize { sm, md, lg }

/// The single button component of the design system.
///
/// ```dart
/// AppButton(label: 'Save', onPressed: _save)
/// AppButton(label: 'Delete', variant: AppButtonVariant.destructive, leadingIcon: Icons.delete_outline, onPressed: ...)
/// AppButton(label: 'Uploading', isLoading: true, onPressed: ...)
/// ```
///
/// * `onPressed == null` → disabled.
/// * [isLoading] swaps the content for a spinner and blocks taps, while
///   keeping the button's width stable (no layout jump).
class AppButton extends StatelessWidget {
  const AppButton({
    super.key,
    required this.label,
    required this.onPressed,
    this.variant = AppButtonVariant.primary,
    this.size = AppButtonSize.md,
    this.leadingIcon,
    this.trailingIcon,
    this.isLoading = false,
    this.expand = false,
    this.semanticLabel,
  });

  final String label;
  final VoidCallback? onPressed;
  final AppButtonVariant variant;
  final AppButtonSize size;
  final IconData? leadingIcon;
  final IconData? trailingIcon;
  final bool isLoading;

  /// Stretch to the parent's full width.
  final bool expand;
  final String? semanticLabel;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    final c = t.colors;
    final enabled = onPressed != null && !isLoading;

    final height = switch (size) {
      AppButtonSize.sm => t.size.controlSm,
      AppButtonSize.md => t.size.controlMd,
      AppButtonSize.lg => t.size.controlLg,
    };
    final textStyle = size == AppButtonSize.sm
        ? t.typography.labelMedium
        : t.typography.labelLarge;
    final iconSize = size == AppButtonSize.sm ? t.size.iconXs : t.size.iconSm;
    final hPadding =
        size == AppButtonSize.sm ? t.spacing.sm + 4 : t.spacing.md + 4;

    final (Color bg, Color fg, BorderSide? border) = switch (variant) {
      AppButtonVariant.primary => (
          c.interactivePrimary,
          c.contentOnBrand,
          null
        ),
      AppButtonVariant.secondary => (
          c.interactiveSecondary,
          c.interactivePrimary,
          null
        ),
      AppButtonVariant.outline => (
          Colors.transparent,
          c.contentPrimary,
          BorderSide(color: c.borderPrimary)
        ),
      AppButtonVariant.ghost => (
          Colors.transparent,
          c.interactivePrimary,
          null
        ),
      AppButtonVariant.destructive => (c.statusError, c.contentOnBrand, null),
    };
    final pressedBg = variant == AppButtonVariant.primary
        ? c.interactivePrimaryPressed
        : null;
    final solid = variant == AppButtonVariant.primary ||
        variant == AppButtonVariant.destructive;

    final style = ButtonStyle(
      minimumSize: WidgetStatePropertyAll(Size(t.size.minTouchTarget, height)),
      fixedSize:
          expand ? WidgetStatePropertyAll(Size.fromHeight(height)) : null,
      padding:
          WidgetStatePropertyAll(EdgeInsets.symmetric(horizontal: hPadding)),
      textStyle: WidgetStatePropertyAll(
          textStyle.copyWith(fontWeight: FontWeight.w600)),
      shape: WidgetStatePropertyAll(
        RoundedRectangleBorder(
            borderRadius: BorderRadius.circular(t.radius.md)),
      ),
      side: border == null
          ? null
          : WidgetStateProperty.resolveWith(
              (s) => s.contains(WidgetState.disabled)
                  ? BorderSide(color: c.borderSecondary)
                  : border,
            ),
      backgroundColor: WidgetStateProperty.resolveWith((s) {
        // A loading button keeps its colors; only a truly disabled one greys out.
        if (s.contains(WidgetState.disabled) && !isLoading) {
          return solid || variant == AppButtonVariant.secondary
              ? c.interactiveDisabled
              : Colors.transparent;
        }
        if (s.contains(WidgetState.pressed) && pressedBg != null) {
          return pressedBg;
        }
        return bg;
      }),
      foregroundColor: WidgetStateProperty.resolveWith(
        (s) => s.contains(WidgetState.disabled) && !isLoading
            ? c.contentDisabled
            : fg,
      ),
      overlayColor: WidgetStateProperty.resolveWith((s) {
        if (s.contains(WidgetState.pressed)) {
          return fg.withValues(alpha: t.size.opacityPressed);
        }
        if (s.contains(WidgetState.hovered) ||
            s.contains(WidgetState.focused)) {
          return fg.withValues(alpha: t.size.opacityHover);
        }
        return null;
      }),
      elevation: const WidgetStatePropertyAll(0),
    );

    final content = Row(
      mainAxisSize: MainAxisSize.min,
      mainAxisAlignment: MainAxisAlignment.center,
      children: [
        if (leadingIcon != null) ...[
          Icon(leadingIcon, size: iconSize),
          SizedBox(width: t.spacing.sm),
        ],
        Flexible(
            child: Text(label, maxLines: 1, overflow: TextOverflow.ellipsis)),
        if (trailingIcon != null) ...[
          SizedBox(width: t.spacing.sm),
          Icon(trailingIcon, size: iconSize),
        ],
      ],
    );

    return Semantics(
      button: true,
      enabled: enabled,
      label: semanticLabel,
      child: TextButton(
        onPressed: enabled ? onPressed : null,
        style: style,
        child: isLoading
            ? Stack(
                alignment: Alignment.center,
                children: [
                  // Invisible content keeps the width stable while loading.
                  Opacity(opacity: 0, child: content),
                  SizedBox.square(
                    dimension: iconSize,
                    child: CircularProgressIndicator(strokeWidth: 2, color: fg),
                  ),
                ],
              )
            : content,
      ),
    );
  }
}
