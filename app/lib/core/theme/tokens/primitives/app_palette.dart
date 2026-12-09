import 'package:flutter/painting.dart';

/// Tier 1 — **primitive tokens**: the raw color ramps of the brand.
///
/// These values describe *what a color looks like*, never *what it is for*.
/// Feature/UI code must NOT reference [AppPalette] directly; it only feeds
/// the semantic layer ([ColorTokens] implementations in `themes/`). That
/// indirection is what allows a re-brand, dark mode or a high-contrast theme
/// to be shipped by editing one file.
///
/// Scale convention (same as Tailwind / Radix / IBM Carbon): `50` is the
/// lightest step, `950` the darkest. Contrast is guaranteed at the semantic
/// layer (see docs/architecture/10-accessibility.md), not for arbitrary
/// primitive pairs — always verify a new text/background pairing.
abstract final class AppPalette {
  // ── Neutral (cool grey) ────────────────────────────────────────────────
  static const neutral0 = Color(0xFFFFFFFF);
  static const neutral50 = Color(0xFFF7F7F9);
  static const neutral100 = Color(0xFFEFEFF3);
  static const neutral200 = Color(0xFFE2E2E8);
  static const neutral300 = Color(0xFFCDCDD5);
  static const neutral400 = Color(0xFFA1A1AB);
  static const neutral500 = Color(0xFF7B7B86);
  static const neutral600 = Color(0xFF5C5C66);
  static const neutral700 = Color(0xFF41414A);
  static const neutral800 = Color(0xFF2B2B32);
  static const neutral850 = Color(0xFF222228);
  static const neutral900 = Color(0xFF18181D);
  static const neutral950 = Color(0xFF0F0F12);

  // ── Brand (indigo-blue) ────────────────────────────────────────────────
  static const brand50 = Color(0xFFEEF3FF);
  static const brand100 = Color(0xFFDCE6FF);
  static const brand200 = Color(0xFFB9CCFF);
  static const brand300 = Color(0xFF8DABFF);
  static const brand400 = Color(0xFF6088FF);
  static const brand500 = Color(0xFF3D68FF);
  static const brand600 = Color(0xFF2A4FE6);
  static const brand700 = Color(0xFF213DB8);
  static const brand800 = Color(0xFF1D3391);
  static const brand900 = Color(0xFF1B2D70);

  // ── Green (success) ────────────────────────────────────────────────────
  static const green50 = Color(0xFFEAFBF1);
  static const green100 = Color(0xFFCFF5E0);
  static const green400 = Color(0xFF3DD68C);
  static const green500 = Color(0xFF1FB574);
  static const green600 = Color(0xFF16925C);
  static const green700 = Color(0xFF13734A);
  static const green900 = Color(0xFF0B3D28);

  // ── Amber (warning) ────────────────────────────────────────────────────
  static const amber50 = Color(0xFFFFF8E6);
  static const amber100 = Color(0xFFFFEDC2);
  static const amber400 = Color(0xFFFFBE3D);
  static const amber500 = Color(0xFFF5A300);
  static const amber600 = Color(0xFFC77F00);
  static const amber700 = Color(0xFF9A5F00);
  static const amber900 = Color(0xFF4A2E00);

  // ── Red (error / destructive) ──────────────────────────────────────────
  static const red50 = Color(0xFFFFF0F0);
  static const red100 = Color(0xFFFFDCDC);
  static const red400 = Color(0xFFFF6B6B);
  static const red500 = Color(0xFFF04444);
  static const red600 = Color(0xFFD62D2D);
  static const red700 = Color(0xFFAD2020);
  static const red900 = Color(0xFF5C1111);

  // ── Sky (info) ─────────────────────────────────────────────────────────
  static const sky50 = Color(0xFFEBF7FF);
  static const sky100 = Color(0xFFD2EEFF);
  static const sky400 = Color(0xFF4CB8FF);
  static const sky500 = Color(0xFF1A9EF5);
  static const sky600 = Color(0xFF0B7FCC);
  static const sky700 = Color(0xFF0A649F);
  static const sky900 = Color(0xFF07324F);

  // ── Effects ────────────────────────────────────────────────────────────
  static const black = Color(0xFF000000);
  static const transparent = Color(0x00000000);
}
