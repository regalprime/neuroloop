import 'package:flutter/widgets.dart';

/// Elevation expressed as ready-made shadow lists. Dark themes convey depth
/// mostly through lighter surfaces, so they get much softer shadows — that's
/// why elevation is a per-theme token and not a constant.
@immutable
abstract class ElevationTokens {
  const ElevationTokens();

  List<BoxShadow> get level0; // flat
  List<BoxShadow> get level1; // cards, raised tiles
  List<BoxShadow> get level2; // menus, floating buttons
  List<BoxShadow> get level3; // dialogs, sheets
}

class LightElevationTokens extends ElevationTokens {
  const LightElevationTokens();

  @override
  List<BoxShadow> get level0 => const [];
  @override
  List<BoxShadow> get level1 => const [
        BoxShadow(
            color: Color(0x0F000000), blurRadius: 2, offset: Offset(0, 1)),
        BoxShadow(
            color: Color(0x0A000000), blurRadius: 8, offset: Offset(0, 2)),
      ];
  @override
  List<BoxShadow> get level2 => const [
        BoxShadow(
            color: Color(0x14000000), blurRadius: 6, offset: Offset(0, 2)),
        BoxShadow(
            color: Color(0x0F000000), blurRadius: 16, offset: Offset(0, 6)),
      ];
  @override
  List<BoxShadow> get level3 => const [
        BoxShadow(
            color: Color(0x1A000000), blurRadius: 12, offset: Offset(0, 4)),
        BoxShadow(
            color: Color(0x14000000), blurRadius: 32, offset: Offset(0, 12)),
      ];
}

class DarkElevationTokens extends ElevationTokens {
  const DarkElevationTokens();

  @override
  List<BoxShadow> get level0 => const [];
  @override
  List<BoxShadow> get level1 => const [
        BoxShadow(
            color: Color(0x33000000), blurRadius: 4, offset: Offset(0, 1)),
      ];
  @override
  List<BoxShadow> get level2 => const [
        BoxShadow(
            color: Color(0x4D000000), blurRadius: 12, offset: Offset(0, 4)),
      ];
  @override
  List<BoxShadow> get level3 => const [
        BoxShadow(
            color: Color(0x66000000), blurRadius: 24, offset: Offset(0, 8)),
      ];
}
