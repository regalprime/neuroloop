import 'dart:async';
import 'dart:math' as math;

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_fortune_wheel/flutter_fortune_wheel.dart';
import 'package:neuroloop/core/theme/tokens/app_theme_extension.dart';
import 'package:neuroloop/domain/extension/app_extension.dart';
import 'package:shared_preferences/shared_preferences.dart';

/// A single finished spin. Stores the item *index* (not the text) so the
/// history stays correct when the app language changes.
class _SpinRecord {
  const _SpinRecord(
      {required this.id, required this.index, required this.done});

  /// Unique, stable id so a record can be toggled/removed regardless of the
  /// active filter or its position in the list.
  final int id;
  final int index;
  final bool done;

  _SpinRecord copyWith({bool? done}) =>
      _SpinRecord(id: id, index: index, done: done ?? this.done);

  String encode() => '$index,${done ? 1 : 0},$id';

  /// Accepts the legacy `index,done` format (no id) as well.
  static _SpinRecord? decode(String raw, int fallbackId) {
    final parts = raw.split(',');
    if (parts.length < 2) return null;
    final index = int.tryParse(parts[0]);
    if (index == null) return null;
    final id = parts.length > 2 ? int.tryParse(parts[2]) : null;
    return _SpinRecord(
        id: id ?? fallbackId, index: index, done: parts[1] == '1');
  }
}

enum _HistoryFilter { all, pending, done }

class WheelView extends StatefulWidget {
  const WheelView({super.key});

  @override
  State<WheelView> createState() => _WheelViewState();
}

class _WheelViewState extends State<WheelView> {
  static const _prefsKey = 'wheel_history_v1';
  static const _maxHistory = 100;

  final StreamController<int> _selected = StreamController<int>.broadcast();
  final math.Random _random = math.Random();

  List<_SpinRecord> _history = [];
  _HistoryFilter _filter = _HistoryFilter.all;
  bool _spinning = false;
  int? _target;

  /// Id of the record created by the most recent spin in this session; drives
  /// the result card.
  int? _lastId;

  @override
  void initState() {
    super.initState();
    _loadHistory();
  }

  @override
  void dispose() {
    _selected.close();
    super.dispose();
  }

  Future<void> _loadHistory() async {
    final prefs = await SharedPreferences.getInstance();
    final raw = prefs.getStringList(_prefsKey) ?? const <String>[];
    final records = <_SpinRecord>[];
    for (var i = 0; i < raw.length; i++) {
      final record = _SpinRecord.decode(raw[i], -(i + 1));
      if (record != null) records.add(record);
    }
    if (!mounted) return;
    setState(() => _history = records);
  }

  Future<void> _saveHistory() async {
    final prefs = await SharedPreferences.getInstance();
    await prefs.setStringList(
      _prefsKey,
      _history.map((e) => e.encode()).toList(),
    );
  }

  void _spin(int itemCount) {
    if (_spinning) return;
    HapticFeedback.mediumImpact();
    final target = _random.nextInt(itemCount);
    setState(() {
      _spinning = true;
      _target = target;
    });
    _selected.add(target);
  }

  void _onSpinEnd() {
    final target = _target;
    if (!mounted || target == null) return;
    HapticFeedback.heavyImpact();
    final record = _SpinRecord(
      id: DateTime.now().microsecondsSinceEpoch,
      index: target,
      done: false,
    );
    setState(() {
      _spinning = false;
      _lastId = record.id;
      // When full, drop the oldest *finished* entry first so unfinished
      // challenges are never silently lost.
      final next = [record, ..._history];
      while (next.length > _maxHistory) {
        final victim = next.lastIndexWhere((e) => e.done);
        next.removeAt(victim == -1 ? next.length - 1 : victim);
      }
      _history = next;
    });
    _saveHistory();
  }

  void _toggleDone(int id) {
    final i = _history.indexWhere((e) => e.id == id);
    if (i == -1) return;
    HapticFeedback.selectionClick();
    setState(() {
      final next = [..._history];
      next[i] = next[i].copyWith(done: !next[i].done);
      _history = next;
    });
    _saveHistory();
  }

  void _removeRecord(int id) {
    final i = _history.indexWhere((e) => e.id == id);
    if (i == -1) return;
    final removed = _history[i];
    HapticFeedback.selectionClick();
    setState(() {
      _history = [..._history]..removeAt(i);
      if (_lastId == id) _lastId = null;
    });
    _saveHistory();

    final l10n = context.l10n;
    ScaffoldMessenger.of(context)
      ..hideCurrentSnackBar()
      ..showSnackBar(
        SnackBar(
          content: Text(l10n.wheelRemoved),
          action: SnackBarAction(
            label: l10n.wheelUndo,
            onPressed: () {
              if (!mounted) return;
              setState(() {
                final next = [..._history];
                next.insert(math.min(i, next.length), removed);
                _history = next;
              });
              _saveHistory();
            },
          ),
        ),
      );
  }

  Future<void> _confirmClear({required bool onlyCompleted}) async {
    final l10n = context.l10n;
    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title:
            Text(onlyCompleted ? l10n.wheelClearCompleted : l10n.wheelClearAll),
        content: Text(onlyCompleted
            ? l10n.wheelClearCompletedBody
            : l10n.wheelClearAllBody),
        actions: [
          TextButton(
              onPressed: () => Navigator.pop(ctx, false),
              child: Text(l10n.cancel)),
          TextButton(
              onPressed: () => Navigator.pop(ctx, true),
              child: Text(l10n.delete)),
        ],
      ),
    );
    if (ok != true || !mounted) return;
    setState(() {
      _history = onlyCompleted ? _history.where((e) => !e.done).toList() : [];
      if (!_history.any((e) => e.id == _lastId)) _lastId = null;
    });
    _saveHistory();
  }

  List<String> _items(BuildContext context) {
    final l10n = context.l10n;
    return <String>[
      l10n.pushUps10,
      l10n.walk15Min,
      l10n.boxingPractice,
      l10n.buyCandy,
      l10n.cleanRoomCorner,
      l10n.cleanLaptop,
      l10n.cleanPhone,
      l10n.readBook,
      l10n.snack,
      l10n.softDrink,
      l10n.takeOutTrash,
      l10n.sweepFloor,
      l10n.cleanKitchen,
      l10n.sleep,
      l10n.plantCare,
      l10n.playChess,
      l10n.playGuitar,
      l10n.draw,
      l10n.makeYoutubeVideo,
      l10n.editPhotos,
      l10n.scrollInstagram5Min,
      l10n.scrollFacebook5Min
    ];
  }

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    final l10n = context.l10n;
    final items = _items(context);
    final sliceColors = <Color>[
      t.colors.interactivePrimary,
      t.colors.statusInfo,
      t.colors.statusSuccess,
      t.colors.statusWarning,
      t.colors.statusError,
    ];
    final lastResult =
        _spinning ? null : _history.where((e) => e.id == _lastId).firstOrNull;
    final completed = _history.where((e) => e.done).length;
    final pending = _history.length - completed;
    final visible = switch (_filter) {
      _HistoryFilter.all => _history,
      _HistoryFilter.pending => _history.where((e) => !e.done).toList(),
      _HistoryFilter.done => _history.where((e) => e.done).toList(),
    };

    return Scaffold(
      backgroundColor: t.colors.surfacePrimary,
      body: SafeArea(
        child: ListView(
          padding: EdgeInsets.fromLTRB(
              t.spacing.md, t.spacing.md, t.spacing.md, t.spacing.xl),
          children: [
            // ── Header ─────────────────────────────────────────────
            Text(
              l10n.wheelTitle,
              style: t.typography.headlineMedium.copyWith(
                color: t.colors.contentPrimary,
              ),
            ),
            SizedBox(height: t.spacing.xs),
            Text(
              l10n.wheelSubtitle,
              style: t.typography.bodyMedium.copyWith(
                color: t.colors.contentSecondary,
              ),
            ),
            SizedBox(height: t.spacing.md),

            // ── Stats ──────────────────────────────────────────────
            Row(
              children: [
                Expanded(
                  child: _StatTile(
                    icon: Icons.casino_outlined,
                    label: l10n.wheelSpins,
                    value: '${_history.length}',
                  ),
                ),
                SizedBox(width: t.spacing.sm),
                Expanded(
                  child: _StatTile(
                    icon: Icons.pending_actions_outlined,
                    label: l10n.wheelPending,
                    value: '$pending',
                  ),
                ),
                SizedBox(width: t.spacing.sm),
                Expanded(
                  child: _StatTile(
                    icon: Icons.check_circle_outline,
                    label: l10n.wheelCompleted,
                    value: '$completed',
                  ),
                ),
              ],
            ),
            SizedBox(height: t.spacing.lg),

            // ── Wheel ──────────────────────────────────────────────
            Center(
              child: ConstrainedBox(
                constraints: const BoxConstraints(maxWidth: 380),
                child: AspectRatio(
                  aspectRatio: 1,
                  child: DecoratedBox(
                    decoration: BoxDecoration(
                      shape: BoxShape.circle,
                      color: t.colors.surfaceSecondary,
                      border: Border.all(
                        color: t.colors.borderPrimary,
                        width: 6,
                      ),
                      boxShadow: [
                        BoxShadow(
                          color: t.colors.interactivePrimary
                              .withValues(alpha: 0.18),
                          blurRadius: 24,
                          spreadRadius: 2,
                        ),
                      ],
                    ),
                    child: Padding(
                      padding: const EdgeInsets.all(6),
                      child: Stack(
                        alignment: Alignment.center,
                        children: [
                          FortuneWheel(
                            selected: _selected.stream,
                            animateFirst: false,
                            physics: NoPanPhysics(),
                            duration: const Duration(seconds: 5),
                            rotationCount: 6,
                            hapticImpact: HapticImpact.light,
                            onAnimationEnd: _onSpinEnd,
                            indicators: [
                              FortuneIndicator(
                                alignment: Alignment.topCenter,
                                child: TriangleIndicator(
                                  color: t.colors.contentPrimary,
                                  width: 28,
                                  height: 32,
                                ),
                              ),
                            ],
                            styleStrategy: const UniformStyleStrategy(),
                            items: [
                              for (var i = 0; i < items.length; i++)
                                FortuneItem(
                                  style: _sliceStyle(
                                    sliceColors[i % sliceColors.length],
                                    t.colors.surfacePrimary,
                                    t.typography.labelMedium,
                                  ),
                                  child: ConstrainedBox(
                                    constraints:
                                        const BoxConstraints(maxWidth: 96),
                                    child: Text(
                                      items[i],
                                      maxLines: 2,
                                      overflow: TextOverflow.ellipsis,
                                    ),
                                  ),
                                ),
                            ],
                          ),
                          // Center hub.
                          Container(
                            width: 56,
                            height: 56,
                            decoration: BoxDecoration(
                              shape: BoxShape.circle,
                              color: t.colors.surfacePrimary,
                              border: Border.all(
                                color: t.colors.borderPrimary,
                                width: 4,
                              ),
                            ),
                            child: Icon(
                              Icons.bolt_rounded,
                              color: t.colors.interactivePrimary,
                            ),
                          ),
                        ],
                      ),
                    ),
                  ),
                ),
              ),
            ),
            SizedBox(height: t.spacing.lg),

            // ── Result ─────────────────────────────────────────────
            AnimatedSize(
              duration: t.motion.medium,
              curve: t.motion.easeOut,
              alignment: Alignment.topCenter,
              child: AnimatedSwitcher(
                duration: t.motion.medium,
                child: lastResult == null
                    ? const SizedBox(width: double.infinity)
                    : _ResultCard(
                        key: ValueKey(lastResult.id),
                        title: items[lastResult.index % items.length],
                        done: lastResult.done,
                        onToggle: () => _toggleDone(lastResult.id),
                        onRemove: () => _removeRecord(lastResult.id),
                      ),
              ),
            ),
            if (lastResult != null) SizedBox(height: t.spacing.md),

            // ── Spin button ────────────────────────────────────────
            SizedBox(
              height: 56,
              child: FilledButton.icon(
                onPressed: _spinning ? null : () => _spin(items.length),
                style: FilledButton.styleFrom(
                  backgroundColor: t.colors.interactivePrimary,
                  foregroundColor: t.colors.contentOnBrand,
                  disabledBackgroundColor: t.colors.interactiveDisabled,
                  shape: RoundedRectangleBorder(
                    borderRadius: BorderRadius.circular(16),
                  ),
                ),
                icon: Icon(
                  _spinning
                      ? Icons.hourglass_top_rounded
                      : Icons.casino_rounded,
                ),
                label: Text(
                  _spinning
                      ? l10n.spinning
                      : (lastResult == null ? l10n.spin : l10n.wheelSpinAgain),
                  style: t.typography.labelLarge.copyWith(
                    fontWeight: FontWeight.w700,
                    letterSpacing: 1.2,
                  ),
                ),
              ),
            ),
            SizedBox(height: t.spacing.xl),

            // ── History ────────────────────────────────────────────
            Row(
              children: [
                Expanded(
                  child: Text(
                    l10n.wheelHistory,
                    style: t.typography.titleMedium.copyWith(
                      color: t.colors.contentPrimary,
                    ),
                  ),
                ),
                if (_history.isNotEmpty)
                  PopupMenuButton<bool>(
                    icon: Icon(Icons.more_horiz,
                        color: t.colors.contentSecondary),
                    onSelected: (onlyCompleted) =>
                        _confirmClear(onlyCompleted: onlyCompleted),
                    itemBuilder: (_) => [
                      if (completed > 0)
                        PopupMenuItem(
                            value: true, child: Text(l10n.wheelClearCompleted)),
                      PopupMenuItem(
                          value: false, child: Text(l10n.wheelClearAll)),
                    ],
                  ),
              ],
            ),
            SizedBox(height: t.spacing.sm),
            if (_history.isNotEmpty) ...[
              Wrap(
                spacing: t.spacing.sm,
                children: [
                  for (final (f, label, count) in [
                    (_HistoryFilter.all, l10n.wheelFilterAll, _history.length),
                    (_HistoryFilter.pending, l10n.wheelPending, pending),
                    (_HistoryFilter.done, l10n.wheelCompleted, completed),
                  ])
                    ChoiceChip(
                      label: Text('$label ($count)'),
                      selected: _filter == f,
                      onSelected: (_) => setState(() => _filter = f),
                    ),
                ],
              ),
              SizedBox(height: t.spacing.md),
            ],
            if (visible.isEmpty)
              Padding(
                padding: EdgeInsets.symmetric(vertical: t.spacing.lg),
                child: Text(
                  _history.isEmpty ? l10n.wheelNoHistory : l10n.wheelNoMatches,
                  textAlign: TextAlign.center,
                  style: t.typography.bodyMedium.copyWith(
                    color: t.colors.contentTertiary,
                  ),
                ),
              )
            else
              for (final record in visible)
                _HistoryTile(
                  key: ValueKey(record.id),
                  title: items[record.index % items.length],
                  done: record.done,
                  color: sliceColors[record.index % sliceColors.length],
                  onToggle: () => _toggleDone(record.id),
                  onRemove: () => _removeRecord(record.id),
                ),
          ],
        ),
      ),
    );
  }

  FortuneItemStyle _sliceStyle(Color color, Color border, TextStyle base) {
    final onSlice =
        ThemeData.estimateBrightnessForColor(color) == Brightness.dark
            ? Colors.white
            : const Color(0xFF1A1A1A);
    return FortuneItemStyle(
      color: color,
      borderColor: border,
      borderWidth: 2,
      textAlign: TextAlign.end,
      textStyle: base.copyWith(color: onSlice, fontWeight: FontWeight.w600),
    );
  }
}

class _StatTile extends StatelessWidget {
  const _StatTile({
    required this.icon,
    required this.label,
    required this.value,
  });

  final IconData icon;
  final String label;
  final String value;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    return Container(
      padding: EdgeInsets.all(t.spacing.md),
      decoration: BoxDecoration(
        color: t.colors.surfaceSecondary,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: t.colors.borderSecondary),
      ),
      child: Row(
        children: [
          Icon(icon, color: t.colors.interactivePrimary),
          SizedBox(width: t.spacing.sm),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  value,
                  style: t.typography.titleLarge.copyWith(
                    color: t.colors.contentPrimary,
                  ),
                ),
                Text(
                  label,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: t.typography.labelSmall.copyWith(
                    color: t.colors.contentSecondary,
                  ),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

class _ResultCard extends StatelessWidget {
  const _ResultCard({
    super.key,
    required this.title,
    required this.done,
    required this.onToggle,
    required this.onRemove,
  });

  final String title;
  final bool done;
  final VoidCallback onToggle;
  final VoidCallback onRemove;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    final l10n = context.l10n;
    final accent = done ? t.colors.statusSuccess : t.colors.interactivePrimary;
    return Container(
      width: double.infinity,
      padding: EdgeInsets.all(t.spacing.md),
      decoration: BoxDecoration(
        color: accent.withValues(alpha: 0.10),
        borderRadius: BorderRadius.circular(20),
        border: Border.all(color: accent.withValues(alpha: 0.5), width: 1.5),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Icon(Icons.emoji_events_rounded, size: 18, color: accent),
              SizedBox(width: t.spacing.xs),
              Text(
                l10n.wheelYourChallenge.toUpperCase(),
                style: t.typography.labelSmall.copyWith(
                  color: accent,
                  letterSpacing: 1,
                  fontWeight: FontWeight.w700,
                ),
              ),
            ],
          ),
          SizedBox(height: t.spacing.sm),
          Text(
            title,
            style: t.typography.titleLarge.copyWith(
              color: t.colors.contentPrimary,
              decoration: done ? TextDecoration.lineThrough : null,
            ),
          ),
          SizedBox(height: t.spacing.md),
          Row(
            children: [
              Expanded(
                child: done
                    ? OutlinedButton.icon(
                        onPressed: onToggle,
                        style: OutlinedButton.styleFrom(
                          foregroundColor: accent,
                          side: BorderSide(color: accent),
                          shape: RoundedRectangleBorder(
                              borderRadius: BorderRadius.circular(12)),
                        ),
                        icon: const Icon(Icons.undo_rounded),
                        label: Text(l10n.wheelMarkNotDone),
                      )
                    : FilledButton.icon(
                        onPressed: onToggle,
                        style: FilledButton.styleFrom(
                          backgroundColor: accent,
                          foregroundColor: t.colors.contentOnBrand,
                          shape: RoundedRectangleBorder(
                              borderRadius: BorderRadius.circular(12)),
                        ),
                        icon: const Icon(Icons.check_circle_outline),
                        label: Text(l10n.wheelMarkDone),
                      ),
              ),
              SizedBox(width: t.spacing.sm),
              IconButton.outlined(
                onPressed: onRemove,
                tooltip: l10n.delete,
                color: t.colors.statusError,
                icon: const Icon(Icons.delete_outline),
              ),
            ],
          ),
        ],
      ),
    );
  }
}

class _HistoryTile extends StatelessWidget {
  const _HistoryTile({
    super.key,
    required this.title,
    required this.done,
    required this.color,
    required this.onToggle,
    required this.onRemove,
  });

  final String title;
  final bool done;
  final Color color;
  final VoidCallback onToggle;
  final VoidCallback onRemove;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    return Dismissible(
      key: ValueKey('dismiss_$key'),
      direction: DismissDirection.endToStart,
      onDismissed: (_) => onRemove(),
      background: Container(
        margin: EdgeInsets.only(bottom: t.spacing.sm),
        padding: EdgeInsets.only(right: t.spacing.md),
        alignment: Alignment.centerRight,
        decoration: BoxDecoration(
          color: t.colors.statusError,
          borderRadius: BorderRadius.circular(14),
        ),
        child: Icon(Icons.delete_outline, color: t.colors.contentOnBrand),
      ),
      child: Container(
        margin: EdgeInsets.only(bottom: t.spacing.sm),
        padding: EdgeInsets.only(left: t.spacing.xs, right: t.spacing.xs),
        decoration: BoxDecoration(
          color: t.colors.surfaceSecondary,
          borderRadius: BorderRadius.circular(14),
        ),
        child: Row(
          children: [
            Checkbox(
              value: done,
              onChanged: (_) => onToggle(),
              activeColor: t.colors.statusSuccess,
              shape: RoundedRectangleBorder(
                  borderRadius: BorderRadius.circular(6)),
            ),
            Container(
              width: 10,
              height: 10,
              decoration: BoxDecoration(color: color, shape: BoxShape.circle),
            ),
            SizedBox(width: t.spacing.sm),
            Expanded(
              child: InkWell(
                onTap: onToggle,
                child: Padding(
                  padding: EdgeInsets.symmetric(vertical: t.spacing.sm + 2),
                  child: Text(
                    title,
                    maxLines: 2,
                    overflow: TextOverflow.ellipsis,
                    style: t.typography.bodyMedium.copyWith(
                      color: done
                          ? t.colors.contentTertiary
                          : t.colors.contentPrimary,
                      decoration: done ? TextDecoration.lineThrough : null,
                    ),
                  ),
                ),
              ),
            ),
            IconButton(
              onPressed: onRemove,
              visualDensity: VisualDensity.compact,
              icon: Icon(Icons.close_rounded,
                  size: 20, color: t.colors.contentTertiary),
            ),
          ],
        ),
      ),
    );
  }
}
