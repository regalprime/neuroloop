import 'package:flutter/material.dart';

/// User-selectable habit colors. These are user content (like a label
/// color), not UI chrome, so they live here rather than in the theme tokens.
/// Order matters: habits persist the index.
abstract final class HabitPalette {
  static const colors = <Color>[
    Color(0xFF4F7CFF), // blue
    Color(0xFF22B07D), // green
    Color(0xFFFF8A3D), // orange
    Color(0xFFE5484D), // red
    Color(0xFF9B5DE5), // purple
    Color(0xFFF5B800), // yellow
    Color(0xFF14B8C4), // teal
    Color(0xFFFF5DA2), // pink
    Color(0xFF7C8C3A), // olive
    Color(0xFF8D6E63), // brown
    Color(0xFF5C6BC0), // indigo
    Color(0xFF607D8B), // slate
  ];

  static Color of(int index) => colors[index.clamp(0, colors.length - 1)];
}

/// Order matters: habits persist the index. Must stay `const` so the icon
/// font can be tree-shaken in release builds.
abstract final class HabitIcons {
  static const icons = <IconData>[
    Icons.check_rounded,
    Icons.fitness_center_rounded,
    Icons.directions_run_rounded,
    Icons.directions_walk_rounded,
    Icons.self_improvement_rounded,
    Icons.local_drink_rounded,
    Icons.bedtime_rounded,
    Icons.menu_book_rounded,
    Icons.edit_note_rounded,
    Icons.school_rounded,
    Icons.code_rounded,
    Icons.music_note_rounded,
    Icons.brush_rounded,
    Icons.restaurant_rounded,
    Icons.eco_rounded,
    Icons.no_food_rounded,
    Icons.smoke_free_rounded,
    Icons.phone_disabled_rounded,
    Icons.savings_rounded,
    Icons.cleaning_services_rounded,
    Icons.pets_rounded,
    Icons.favorite_rounded,
    Icons.wb_sunny_rounded,
    Icons.pool_rounded,
    Icons.pedal_bike_rounded,
    Icons.sports_martial_arts_rounded,
    Icons.language_rounded,
    Icons.medication_rounded,
    Icons.spa_rounded,
    Icons.star_rounded,
  ];

  static IconData of(int index) => icons[index.clamp(0, icons.length - 1)];
}

/// Text/icon color that stays legible on top of [background].
Color onColor(Color background) =>
    ThemeData.estimateBrightnessForColor(background) == Brightness.dark
        ? Colors.white
        : const Color(0xFF1A1A1A);
