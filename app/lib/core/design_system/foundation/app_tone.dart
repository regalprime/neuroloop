import 'package:flutter/widgets.dart';

import '../../theme/tokens/app_theme_extension.dart';

/// Semantic intent shared by every feedback component (badge, banner,
/// toast, ...). One enum means "error" looks identical everywhere.
enum AppTone { neutral, brand, success, warning, error, info }

/// Resolved colors for an [AppTone] in the current theme.
@immutable
class ToneColors {
  const ToneColors(
      {required this.solid, required this.subtle, required this.onSolid});

  /// Strong color: icons, text on subtle backgrounds, solid fills.
  final Color solid;

  /// Tinted background.
  final Color subtle;

  /// Content placed on top of [solid].
  final Color onSolid;
}

extension AppToneX on AppTone {
  ToneColors resolve(BuildContext context) {
    final c = context.tokens.colors;
    return switch (this) {
      AppTone.neutral => ToneColors(
          solid: c.contentSecondary,
          subtle: c.surfaceTertiary,
          onSolid: c.surfacePrimary),
      AppTone.brand => ToneColors(
          solid: c.interactivePrimary,
          subtle: c.interactiveSecondary,
          onSolid: c.contentOnBrand),
      AppTone.success => ToneColors(
          solid: c.statusSuccess,
          subtle: c.statusSuccessSubtle,
          onSolid: c.contentOnBrand),
      AppTone.warning => ToneColors(
          solid: c.statusWarning,
          subtle: c.statusWarningSubtle,
          onSolid: c.contentOnBrand),
      AppTone.error => ToneColors(
          solid: c.statusError,
          subtle: c.statusErrorSubtle,
          onSolid: c.contentOnBrand),
      AppTone.info => ToneColors(
          solid: c.statusInfo,
          subtle: c.statusInfoSubtle,
          onSolid: c.contentOnBrand),
    };
  }
}
