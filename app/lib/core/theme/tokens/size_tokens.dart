import 'package:flutter/widgets.dart';

/// Dimensions shared by components: control heights, icon sizes, touch
/// targets and interaction-state opacities.
///
/// [minTouchTarget] follows the Material / Apple HIG accessibility minimum
/// (48dp / 44pt) — every tappable component must be at least this big.
@immutable
abstract class SizeTokens {
  const SizeTokens();

  // Control heights (buttons, inputs).
  double get controlSm;
  double get controlMd;
  double get controlLg;

  // Icons.
  double get iconXs;
  double get iconSm;
  double get iconMd;
  double get iconLg;
  double get iconXl;

  double get minTouchTarget;

  // Borders.
  double get borderThin;
  double get borderThick;

  // State-layer opacities.
  double get opacityDisabled;
  double get opacityHover;
  double get opacityPressed;
  double get opacitySubtle; // tinted backgrounds, e.g. a 12% brand fill
}

class AppSizeTokens extends SizeTokens {
  const AppSizeTokens();

  @override
  double get controlSm => 36;
  @override
  double get controlMd => 44;
  @override
  double get controlLg => 52;

  @override
  double get iconXs => 14;
  @override
  double get iconSm => 18;
  @override
  double get iconMd => 24;
  @override
  double get iconLg => 32;
  @override
  double get iconXl => 48;

  @override
  double get minTouchTarget => 48;

  @override
  double get borderThin => 1;
  @override
  double get borderThick => 2;

  @override
  double get opacityDisabled => 0.38;
  @override
  double get opacityHover => 0.08;
  @override
  double get opacityPressed => 0.12;
  @override
  double get opacitySubtle => 0.12;
}
