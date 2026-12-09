import 'package:flutter/material.dart';

/// Tier 2 — **semantic color contract**.
///
/// Concrete themes implement this by mapping roles onto [AppPalette]
/// primitives. UI code references these roles (`contentPrimary`,
/// `surfaceSecondary`, ...), never `Colors.xxx` or a palette value — the
/// same principle behind Material 3 color roles, IBM Carbon, Atlassian ADS
/// and Shopify Polaris: name *what a color means*, not what it looks like,
/// so swapping a theme or adding a brand variant never touches feature code.
///
/// Naming: `<category><Role>[<State>]`, e.g. `interactivePrimaryPressed`.
@immutable
abstract class ColorTokens {
  const ColorTokens();

  // ── Surfaces (backgrounds) ─────────────────────────────────────────────
  /// Page / scaffold background.
  Color get surfacePrimary;

  /// Grouped content: cards, list sections, input fills.
  Color get surfaceSecondary;

  /// Nested content inside a secondary surface; pressed tiles.
  Color get surfaceTertiary;

  /// Floating layers: dialogs, sheets, menus.
  Color get surfaceElevated;

  /// High-emphasis inverted surface: tooltips, toasts.
  Color get surfaceInverse;

  /// Dimming layer behind modals.
  Color get overlayScrim;

  // ── Content (text / icons) ─────────────────────────────────────────────
  Color get contentPrimary;
  Color get contentSecondary;
  Color get contentTertiary;
  Color get contentDisabled;

  /// Content on [surfaceInverse].
  Color get contentInverse;

  /// Content on [interactivePrimary] and solid status fills.
  Color get contentOnBrand;
  Color get contentLink;

  // ── Borders / dividers ─────────────────────────────────────────────────
  Color get borderPrimary;
  Color get borderSecondary;
  Color get borderFocus;

  // ── Interactive (buttons, links, selection) ────────────────────────────
  Color get interactivePrimary;
  Color get interactivePrimaryHover;
  Color get interactivePrimaryPressed;

  /// Low-emphasis brand fill: secondary buttons, selected chips.
  Color get interactiveSecondary;
  Color get interactiveDisabled;

  // ── Feedback / status ──────────────────────────────────────────────────
  Color get statusSuccess;
  Color get statusWarning;
  Color get statusError;
  Color get statusInfo;

  /// Tinted backgrounds paired with the solid status colors above
  /// (banners, badges, toasts).
  Color get statusSuccessSubtle;
  Color get statusWarningSubtle;
  Color get statusErrorSubtle;
  Color get statusInfoSubtle;
}
