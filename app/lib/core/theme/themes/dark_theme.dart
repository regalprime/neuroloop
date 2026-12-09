import 'package:flutter/material.dart';

import '../tokens/app_theme_extension.dart';
import '../tokens/color_tokens.dart';
import '../tokens/elevation_tokens.dart';
import '../tokens/motion_tokens.dart';
import '../tokens/primitives/app_palette.dart';
import '../tokens/radius_tokens.dart';
import '../tokens/size_tokens.dart';
import '../tokens/spacing_tokens.dart';
import 'app_theme.dart';
import 'light_theme.dart' show LightTypographyTokens;
import 'theme_data_builder.dart';

/// Dark semantic colors. Depth comes from progressively *lighter* surfaces
/// (not shadows), and brand/status colors use lighter ramp steps so they
/// keep ≥ 4.5:1 contrast on dark backgrounds.
class DarkColorTokens extends ColorTokens {
  const DarkColorTokens();

  @override
  Color get surfacePrimary => AppPalette.neutral950;
  @override
  Color get surfaceSecondary => AppPalette.neutral900;
  @override
  Color get surfaceTertiary => AppPalette.neutral800;
  @override
  Color get surfaceElevated => AppPalette.neutral850;
  @override
  Color get surfaceInverse => AppPalette.neutral50;
  @override
  Color get overlayScrim => AppPalette.black.withValues(alpha: 0.6);

  @override
  Color get contentPrimary => AppPalette.neutral50;
  @override
  Color get contentSecondary => AppPalette.neutral400;
  @override
  Color get contentTertiary => AppPalette.neutral500;
  @override
  Color get contentDisabled => AppPalette.neutral700;
  @override
  Color get contentInverse => AppPalette.neutral900;
  @override
  Color get contentOnBrand => AppPalette.neutral0;
  @override
  Color get contentLink => AppPalette.brand300;

  @override
  Color get borderPrimary => AppPalette.neutral700;
  @override
  Color get borderSecondary => AppPalette.neutral800;
  @override
  Color get borderFocus => AppPalette.brand400;

  @override
  Color get interactivePrimary => AppPalette.brand500;
  @override
  Color get interactivePrimaryHover => AppPalette.brand400;
  @override
  Color get interactivePrimaryPressed => AppPalette.brand300;
  @override
  Color get interactiveSecondary => AppPalette.brand900;
  @override
  Color get interactiveDisabled => AppPalette.neutral800;

  @override
  Color get statusSuccess => AppPalette.green400;
  @override
  Color get statusWarning => AppPalette.amber400;
  @override
  Color get statusError => AppPalette.red400;
  @override
  Color get statusInfo => AppPalette.sky400;

  @override
  Color get statusSuccessSubtle => AppPalette.green900;
  @override
  Color get statusWarningSubtle => AppPalette.amber900;
  @override
  Color get statusErrorSubtle => AppPalette.red900;
  @override
  Color get statusInfoSubtle => AppPalette.sky900;
}

class DarkAppTheme extends AppTheme {
  const DarkAppTheme();

  @override
  String get id => 'dark';

  @override
  String get label => 'Dark';

  @override
  Brightness get brightness => Brightness.dark;

  @override
  AppThemeExtension get tokens => const AppThemeExtension(
        colors: DarkColorTokens(),
        typography: LightTypographyTokens(), // type scale is shared
        spacing: AppSpacingTokens(),
        motion: AppMotionTokens(),
        radius: AppRadiusTokens(),
        elevation: DarkElevationTokens(),
        size: AppSizeTokens(),
      );

  @override
  ThemeData get themeData => buildThemeData(tokens, brightness);
}
