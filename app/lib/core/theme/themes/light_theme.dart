import 'package:flutter/material.dart';

import '../tokens/app_theme_extension.dart';
import '../tokens/color_tokens.dart';
import '../tokens/elevation_tokens.dart';
import '../tokens/motion_tokens.dart';
import '../tokens/primitives/app_palette.dart';
import '../tokens/radius_tokens.dart';
import '../tokens/size_tokens.dart';
import '../tokens/spacing_tokens.dart';
import '../tokens/typography_tokens.dart';
import 'app_theme.dart';
import 'theme_data_builder.dart';

/// Light semantic colors, mapped onto [AppPalette] primitives.
class LightColorTokens extends ColorTokens {
  const LightColorTokens();

  @override
  Color get surfacePrimary => AppPalette.neutral0;
  @override
  Color get surfaceSecondary => AppPalette.neutral50;
  @override
  Color get surfaceTertiary => AppPalette.neutral100;
  @override
  Color get surfaceElevated => AppPalette.neutral0;
  @override
  Color get surfaceInverse => AppPalette.neutral900;
  @override
  Color get overlayScrim => AppPalette.black.withValues(alpha: 0.4);

  @override
  Color get contentPrimary => AppPalette.neutral900;
  @override
  Color get contentSecondary => AppPalette.neutral600;
  @override
  Color get contentTertiary => AppPalette.neutral500;
  @override
  Color get contentDisabled => AppPalette.neutral300;
  @override
  Color get contentInverse => AppPalette.neutral0;
  @override
  Color get contentOnBrand => AppPalette.neutral0;
  @override
  Color get contentLink => AppPalette.brand600;

  @override
  Color get borderPrimary => AppPalette.neutral300;
  @override
  Color get borderSecondary => AppPalette.neutral200;
  @override
  Color get borderFocus => AppPalette.brand500;

  @override
  Color get interactivePrimary => AppPalette.brand600;
  @override
  Color get interactivePrimaryHover => AppPalette.brand700;
  @override
  Color get interactivePrimaryPressed => AppPalette.brand800;
  @override
  Color get interactiveSecondary => AppPalette.brand50;
  @override
  Color get interactiveDisabled => AppPalette.neutral200;

  @override
  Color get statusSuccess => AppPalette.green600;
  @override
  Color get statusWarning => AppPalette.amber600;
  @override
  Color get statusError => AppPalette.red600;
  @override
  Color get statusInfo => AppPalette.sky600;

  @override
  Color get statusSuccessSubtle => AppPalette.green50;
  @override
  Color get statusWarningSubtle => AppPalette.amber50;
  @override
  Color get statusErrorSubtle => AppPalette.red50;
  @override
  Color get statusInfoSubtle => AppPalette.sky50;
}

class LightTypographyTokens extends TypographyTokens {
  const LightTypographyTokens();

  static const _family = 'Inter'; // swap for your app's brand font

  @override
  TextStyle get displayLarge => const TextStyle(
      fontFamily: _family,
      fontSize: 57,
      fontWeight: FontWeight.w400,
      height: 1.12);
  @override
  TextStyle get displayMedium => const TextStyle(
      fontFamily: _family,
      fontSize: 45,
      fontWeight: FontWeight.w400,
      height: 1.16);

  @override
  TextStyle get headlineLarge => const TextStyle(
      fontFamily: _family,
      fontSize: 32,
      fontWeight: FontWeight.w600,
      height: 1.25);
  @override
  TextStyle get headlineMedium => const TextStyle(
      fontFamily: _family,
      fontSize: 28,
      fontWeight: FontWeight.w600,
      height: 1.29);
  @override
  TextStyle get headlineSmall => const TextStyle(
      fontFamily: _family,
      fontSize: 24,
      fontWeight: FontWeight.w600,
      height: 1.33);

  @override
  TextStyle get titleLarge => const TextStyle(
      fontFamily: _family,
      fontSize: 22,
      fontWeight: FontWeight.w600,
      height: 1.27);
  @override
  TextStyle get titleMedium => const TextStyle(
      fontFamily: _family,
      fontSize: 16,
      fontWeight: FontWeight.w600,
      height: 1.5);
  @override
  TextStyle get titleSmall => const TextStyle(
      fontFamily: _family,
      fontSize: 14,
      fontWeight: FontWeight.w600,
      height: 1.43);

  @override
  TextStyle get bodyLarge => const TextStyle(
      fontFamily: _family,
      fontSize: 16,
      fontWeight: FontWeight.w400,
      height: 1.5);
  @override
  TextStyle get bodyMedium => const TextStyle(
      fontFamily: _family,
      fontSize: 14,
      fontWeight: FontWeight.w400,
      height: 1.43);
  @override
  TextStyle get bodySmall => const TextStyle(
      fontFamily: _family,
      fontSize: 12,
      fontWeight: FontWeight.w400,
      height: 1.33);

  @override
  TextStyle get labelLarge => const TextStyle(
      fontFamily: _family,
      fontSize: 14,
      fontWeight: FontWeight.w500,
      height: 1.43);
  @override
  TextStyle get labelMedium => const TextStyle(
      fontFamily: _family,
      fontSize: 12,
      fontWeight: FontWeight.w500,
      height: 1.33);
  @override
  TextStyle get labelSmall => const TextStyle(
      fontFamily: _family,
      fontSize: 11,
      fontWeight: FontWeight.w500,
      height: 1.45);
}

class LightAppTheme extends AppTheme {
  const LightAppTheme();

  @override
  String get id => 'light';

  @override
  String get label => 'Light';

  @override
  Brightness get brightness => Brightness.light;

  @override
  AppThemeExtension get tokens => const AppThemeExtension(
        colors: LightColorTokens(),
        typography: LightTypographyTokens(),
        spacing: AppSpacingTokens(),
        motion: AppMotionTokens(),
        radius: AppRadiusTokens(),
        elevation: LightElevationTokens(),
        size: AppSizeTokens(),
      );

  @override
  ThemeData get themeData => buildThemeData(tokens, brightness);
}
