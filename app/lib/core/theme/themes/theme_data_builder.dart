import 'package:flutter/material.dart';

import '../tokens/app_theme_extension.dart';

/// Tier 3 bridge — maps our semantic tokens onto Flutter's built-in
/// [ThemeData] component themes.
///
/// Why: even a raw `FilledButton`, `TextField` or `AlertDialog` (or a
/// third-party widget that reads `Theme.of`) then looks on-brand. Every
/// concrete [AppTheme] calls this instead of hand-building ThemeData, so
/// light/dark/brand themes can never drift apart structurally.
ThemeData buildThemeData(AppThemeExtension tokens, Brightness brightness) {
  final c = tokens.colors;
  final ty = tokens.typography;
  final r = tokens.radius;
  final s = tokens.spacing;
  final sz = tokens.size;

  final scheme = ColorScheme.fromSeed(
    seedColor: c.interactivePrimary,
    brightness: brightness,
  ).copyWith(
    primary: c.interactivePrimary,
    onPrimary: c.contentOnBrand,
    primaryContainer: c.interactiveSecondary,
    onPrimaryContainer: c.interactivePrimary,
    secondary: c.interactivePrimary,
    onSecondary: c.contentOnBrand,
    error: c.statusError,
    onError: c.contentOnBrand,
    errorContainer: c.statusErrorSubtle,
    onErrorContainer: c.statusError,
    surface: c.surfacePrimary,
    onSurface: c.contentPrimary,
    onSurfaceVariant: c.contentSecondary,
    surfaceContainerLowest: c.surfacePrimary,
    surfaceContainerLow: c.surfaceSecondary,
    surfaceContainer: c.surfaceSecondary,
    surfaceContainerHigh: c.surfaceElevated,
    surfaceContainerHighest: c.surfaceTertiary,
    inverseSurface: c.surfaceInverse,
    onInverseSurface: c.contentInverse,
    outline: c.borderPrimary,
    outlineVariant: c.borderSecondary,
    scrim: c.overlayScrim,
  );

  final textTheme = TextTheme(
    displayLarge: ty.displayLarge,
    displayMedium: ty.displayMedium,
    headlineLarge: ty.headlineLarge,
    headlineMedium: ty.headlineMedium,
    headlineSmall: ty.headlineSmall,
    titleLarge: ty.titleLarge,
    titleMedium: ty.titleMedium,
    titleSmall: ty.titleSmall,
    bodyLarge: ty.bodyLarge,
    bodyMedium: ty.bodyMedium,
    bodySmall: ty.bodySmall,
    labelLarge: ty.labelLarge,
    labelMedium: ty.labelMedium,
    labelSmall: ty.labelSmall,
  ).apply(bodyColor: c.contentPrimary, displayColor: c.contentPrimary);

  RoundedRectangleBorder rounded(double radius) =>
      RoundedRectangleBorder(borderRadius: BorderRadius.circular(radius));

  final buttonMinSize = Size(sz.minTouchTarget, sz.controlMd);
  final buttonPadding = EdgeInsets.symmetric(horizontal: s.md);

  OutlineInputBorder inputBorder(Color color, [double width = 1]) =>
      OutlineInputBorder(
        borderRadius: BorderRadius.circular(r.md),
        borderSide: BorderSide(color: color, width: width),
      );

  return ThemeData(
    useMaterial3: true,
    brightness: brightness,
    colorScheme: scheme,
    textTheme: textTheme,
    scaffoldBackgroundColor: c.surfacePrimary,
    canvasColor: c.surfacePrimary,
    dividerColor: c.borderSecondary,
    splashFactory: InkSparkle.splashFactory,
    visualDensity: VisualDensity.standard,
    materialTapTargetSize: MaterialTapTargetSize.padded,
    extensions: [tokens],
    appBarTheme: AppBarTheme(
      backgroundColor: c.surfacePrimary,
      foregroundColor: c.contentPrimary,
      surfaceTintColor: Colors.transparent,
      elevation: 0,
      scrolledUnderElevation: 0,
      centerTitle: false,
      titleTextStyle: ty.titleLarge.copyWith(color: c.contentPrimary),
    ),
    bottomNavigationBarTheme: BottomNavigationBarThemeData(
      backgroundColor: c.surfacePrimary,
      selectedItemColor: c.interactivePrimary,
      unselectedItemColor: c.contentTertiary,
      selectedLabelStyle: ty.labelSmall,
      unselectedLabelStyle: ty.labelSmall,
      elevation: 0,
    ),
    navigationBarTheme: NavigationBarThemeData(
      backgroundColor: c.surfacePrimary,
      indicatorColor: c.interactiveSecondary,
      surfaceTintColor: Colors.transparent,
      labelTextStyle: WidgetStatePropertyAll(ty.labelSmall),
    ),
    filledButtonTheme: FilledButtonThemeData(
      style: FilledButton.styleFrom(
        backgroundColor: c.interactivePrimary,
        foregroundColor: c.contentOnBrand,
        disabledBackgroundColor: c.interactiveDisabled,
        disabledForegroundColor: c.contentDisabled,
        minimumSize: buttonMinSize,
        padding: buttonPadding,
        textStyle: ty.labelLarge,
        shape: rounded(r.md),
      ),
    ),
    elevatedButtonTheme: ElevatedButtonThemeData(
      style: ElevatedButton.styleFrom(
        backgroundColor: c.surfaceElevated,
        foregroundColor: c.interactivePrimary,
        minimumSize: buttonMinSize,
        padding: buttonPadding,
        textStyle: ty.labelLarge,
        shape: rounded(r.md),
      ),
    ),
    outlinedButtonTheme: OutlinedButtonThemeData(
      style: OutlinedButton.styleFrom(
        foregroundColor: c.contentPrimary,
        side: BorderSide(color: c.borderPrimary),
        minimumSize: buttonMinSize,
        padding: buttonPadding,
        textStyle: ty.labelLarge,
        shape: rounded(r.md),
      ),
    ),
    textButtonTheme: TextButtonThemeData(
      style: TextButton.styleFrom(
        foregroundColor: c.interactivePrimary,
        minimumSize: Size(sz.minTouchTarget, sz.controlSm),
        textStyle: ty.labelLarge,
        shape: rounded(r.md),
      ),
    ),
    iconButtonTheme: IconButtonThemeData(
      style: IconButton.styleFrom(foregroundColor: c.contentSecondary),
    ),
    floatingActionButtonTheme: FloatingActionButtonThemeData(
      backgroundColor: c.interactivePrimary,
      foregroundColor: c.contentOnBrand,
      elevation: 2,
      shape: rounded(r.lg),
    ),
    inputDecorationTheme: InputDecorationTheme(
      filled: true,
      fillColor: c.surfaceSecondary,
      hintStyle: ty.bodyMedium.copyWith(color: c.contentTertiary),
      labelStyle: ty.bodyMedium.copyWith(color: c.contentSecondary),
      helperStyle: ty.bodySmall.copyWith(color: c.contentSecondary),
      errorStyle: ty.bodySmall.copyWith(color: c.statusError),
      contentPadding:
          EdgeInsets.symmetric(horizontal: s.md, vertical: s.sm + 4),
      border: inputBorder(Colors.transparent),
      enabledBorder: inputBorder(Colors.transparent),
      focusedBorder: inputBorder(c.borderFocus, sz.borderThick),
      errorBorder: inputBorder(c.statusError),
      focusedErrorBorder: inputBorder(c.statusError, sz.borderThick),
      disabledBorder: inputBorder(Colors.transparent),
    ),
    textSelectionTheme: TextSelectionThemeData(
      cursorColor: c.interactivePrimary,
      selectionColor: c.interactivePrimary.withValues(alpha: 0.25),
      selectionHandleColor: c.interactivePrimary,
    ),
    cardTheme: CardThemeData(
      color: c.surfaceSecondary,
      surfaceTintColor: Colors.transparent,
      elevation: 0,
      margin: EdgeInsets.zero,
      shape: rounded(r.lg),
    ),
    chipTheme: ChipThemeData(
      backgroundColor: c.surfaceSecondary,
      selectedColor: c.interactiveSecondary,
      disabledColor: c.surfaceTertiary,
      labelStyle: ty.labelMedium.copyWith(color: c.contentPrimary),
      secondaryLabelStyle: ty.labelMedium.copyWith(color: c.interactivePrimary),
      side: BorderSide(color: c.borderSecondary),
      shape: rounded(r.full),
      checkmarkColor: c.interactivePrimary,
    ),
    dialogTheme: DialogThemeData(
      backgroundColor: c.surfaceElevated,
      surfaceTintColor: Colors.transparent,
      shape: rounded(r.xl),
      titleTextStyle: ty.titleLarge.copyWith(color: c.contentPrimary),
      contentTextStyle: ty.bodyMedium.copyWith(color: c.contentSecondary),
    ),
    bottomSheetTheme: BottomSheetThemeData(
      backgroundColor: c.surfaceElevated,
      surfaceTintColor: Colors.transparent,
      modalBackgroundColor: c.surfaceElevated,
      showDragHandle: true,
      dragHandleColor: c.borderPrimary,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(r.xl)),
      ),
    ),
    popupMenuTheme: PopupMenuThemeData(
      color: c.surfaceElevated,
      surfaceTintColor: Colors.transparent,
      shape: rounded(r.md),
      textStyle: ty.bodyMedium.copyWith(color: c.contentPrimary),
    ),
    snackBarTheme: SnackBarThemeData(
      backgroundColor: c.surfaceInverse,
      contentTextStyle: ty.bodyMedium.copyWith(color: c.contentInverse),
      actionTextColor: c.interactivePrimary,
      behavior: SnackBarBehavior.floating,
      shape: rounded(r.md),
    ),
    tooltipTheme: TooltipThemeData(
      decoration: BoxDecoration(
        color: c.surfaceInverse,
        borderRadius: BorderRadius.circular(r.sm),
      ),
      textStyle: ty.labelMedium.copyWith(color: c.contentInverse),
    ),
    dividerTheme:
        DividerThemeData(color: c.borderSecondary, thickness: 1, space: 1),
    listTileTheme: ListTileThemeData(
      iconColor: c.contentSecondary,
      textColor: c.contentPrimary,
      titleTextStyle: ty.bodyLarge.copyWith(color: c.contentPrimary),
      subtitleTextStyle: ty.bodySmall.copyWith(color: c.contentSecondary),
      shape: rounded(r.md),
    ),
    switchTheme: SwitchThemeData(
      thumbColor: WidgetStateProperty.resolveWith(
        (states) => states.contains(WidgetState.selected)
            ? c.contentOnBrand
            : c.contentTertiary,
      ),
      trackColor: WidgetStateProperty.resolveWith(
        (states) => states.contains(WidgetState.selected)
            ? c.interactivePrimary
            : c.surfaceTertiary,
      ),
      trackOutlineColor: const WidgetStatePropertyAll(Colors.transparent),
    ),
    checkboxTheme: CheckboxThemeData(
      fillColor: WidgetStateProperty.resolveWith(
        (states) => states.contains(WidgetState.selected)
            ? c.interactivePrimary
            : Colors.transparent,
      ),
      checkColor: WidgetStatePropertyAll(c.contentOnBrand),
      side: BorderSide(color: c.borderPrimary, width: sz.borderThick),
      shape: rounded(r.xs + 2),
    ),
    radioTheme: RadioThemeData(
      fillColor: WidgetStateProperty.resolveWith(
        (states) => states.contains(WidgetState.selected)
            ? c.interactivePrimary
            : c.borderPrimary,
      ),
    ),
    progressIndicatorTheme: ProgressIndicatorThemeData(
      color: c.interactivePrimary,
      linearTrackColor: c.surfaceTertiary,
      circularTrackColor: c.surfaceTertiary,
    ),
    sliderTheme: SliderThemeData(
      activeTrackColor: c.interactivePrimary,
      inactiveTrackColor: c.surfaceTertiary,
      thumbColor: c.interactivePrimary,
    ),
  );
}
