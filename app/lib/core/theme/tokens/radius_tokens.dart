import 'package:flutter/widgets.dart';

/// Corner-radius scale. Components pick a *role* (`md` for cards, `full`
/// for pills) instead of a number, so the whole app can be made sharper or
/// softer from one place.
@immutable
abstract class RadiusTokens {
  const RadiusTokens();

  double get none;
  double get xs; // tags, small badges
  double get sm; // inputs, chips
  double get md; // buttons, list tiles
  double get lg; // cards
  double get xl; // sheets, dialogs
  double get full; // pills, avatars

  BorderRadius all(double r) => BorderRadius.circular(r);
}

class AppRadiusTokens extends RadiusTokens {
  const AppRadiusTokens();

  @override
  double get none => 0;
  @override
  double get xs => 4;
  @override
  double get sm => 8;
  @override
  double get md => 12;
  @override
  double get lg => 16;
  @override
  double get xl => 24;
  @override
  double get full => 999;
}
