import 'dart:convert';

import 'package:shared_preferences/shared_preferences.dart';

/// Stores all habits as one JSON array. Habit data is small (a few hundred
/// day keys per habit per year), so a single key keeps reads/writes atomic.
class HabitLocalDataSource {
  HabitLocalDataSource({required SharedPreferences preferences})
      : _prefs = preferences;

  static const _key = 'habits_v1';

  final SharedPreferences _prefs;

  List<Map<String, dynamic>> read() {
    final raw = _prefs.getString(_key);
    if (raw == null || raw.isEmpty) return [];
    try {
      return (jsonDecode(raw) as List)
          .whereType<Map<String, dynamic>>()
          .toList();
    } catch (_) {
      return [];
    }
  }

  Future<void> write(List<Map<String, dynamic>> habits) =>
      _prefs.setString(_key, jsonEncode(habits));
}
