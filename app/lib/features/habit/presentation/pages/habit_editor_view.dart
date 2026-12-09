import 'package:flutter/material.dart';
import 'package:flutter_bloc/flutter_bloc.dart';
import 'package:neuroloop/core/theme/tokens/app_theme_extension.dart';
import 'package:neuroloop/domain/extension/app_extension.dart';
import 'package:neuroloop/features/habit/domain/entities/habit.dart';
import 'package:neuroloop/features/habit/presentation/bloc/habit_bloc.dart';
import 'package:neuroloop/features/habit/presentation/widgets/habit_style.dart';

/// Create a habit, or edit [habit] when given.
class HabitEditorView extends StatefulWidget {
  const HabitEditorView({super.key, this.habit});

  final Habit? habit;

  @override
  State<HabitEditorView> createState() => _HabitEditorViewState();
}

class _HabitEditorViewState extends State<HabitEditorView> {
  late final TextEditingController _name =
      TextEditingController(text: widget.habit?.name ?? '');
  late final TextEditingController _description =
      TextEditingController(text: widget.habit?.description ?? '');
  late int _iconIndex = widget.habit?.iconIndex ?? 0;
  late int _colorIndex = widget.habit?.colorIndex ?? 0;
  bool _submitted = false;

  bool get _isEdit => widget.habit != null;

  @override
  void initState() {
    super.initState();
    _name.addListener(() => setState(() {}));
  }

  @override
  void dispose() {
    _name.dispose();
    _description.dispose();
    super.dispose();
  }

  void _save() {
    setState(() => _submitted = true);
    final name = _name.text.trim();
    if (name.isEmpty) return;
    final bloc = context.read<HabitBloc>();
    final existing = widget.habit;
    if (existing == null) {
      bloc.add(HabitCreated(
        name: name,
        description: _description.text,
        iconIndex: _iconIndex,
        colorIndex: _colorIndex,
      ));
    } else {
      bloc.add(HabitUpdated(existing.copyWith(
        name: name,
        description: _description.text.trim(),
        iconIndex: _iconIndex,
        colorIndex: _colorIndex,
      )));
    }
    Navigator.of(context).pop();
  }

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    final l10n = context.l10n;
    final color = HabitPalette.of(_colorIndex);
    final nameError =
        _submitted && _name.text.trim().isEmpty ? l10n.habitNameRequired : null;

    return Scaffold(
      backgroundColor: t.colors.surfacePrimary,
      appBar: AppBar(
        backgroundColor: t.colors.surfacePrimary,
        title: Text(_isEdit ? l10n.habitEdit : l10n.habitNew),
      ),
      body: SafeArea(
        child: ListView(
          padding: EdgeInsets.all(t.spacing.md),
          children: [
            // Live preview.
            Center(
              child: AnimatedContainer(
                duration: t.motion.medium,
                width: 88,
                height: 88,
                decoration: BoxDecoration(
                  color: color.withValues(alpha: 0.18),
                  borderRadius: BorderRadius.circular(28),
                ),
                child: Icon(HabitIcons.of(_iconIndex), color: color, size: 48),
              ),
            ),
            SizedBox(height: t.spacing.lg),
            _Label(l10n.habitName),
            TextField(
              controller: _name,
              autofocus: !_isEdit,
              textCapitalization: TextCapitalization.sentences,
              maxLength: 40,
              decoration: _inputDecoration(context, l10n.habitNameHint)
                  .copyWith(errorText: nameError),
            ),
            SizedBox(height: t.spacing.sm),
            _Label(l10n.habitDescription),
            TextField(
              controller: _description,
              textCapitalization: TextCapitalization.sentences,
              maxLength: 80,
              decoration: _inputDecoration(context, l10n.habitDescriptionHint),
            ),
            SizedBox(height: t.spacing.md),
            _Label(l10n.habitColor),
            Wrap(
              spacing: t.spacing.sm + 4,
              runSpacing: t.spacing.sm + 4,
              children: [
                for (var i = 0; i < HabitPalette.colors.length; i++)
                  GestureDetector(
                    onTap: () => setState(() => _colorIndex = i),
                    child: AnimatedContainer(
                      duration: t.motion.fast,
                      width: 40,
                      height: 40,
                      decoration: BoxDecoration(
                        color: HabitPalette.colors[i],
                        shape: BoxShape.circle,
                        border: Border.all(
                          color: i == _colorIndex
                              ? t.colors.contentPrimary
                              : Colors.transparent,
                          width: 3,
                        ),
                      ),
                      child: i == _colorIndex
                          ? Icon(Icons.check_rounded,
                              color: onColor(HabitPalette.colors[i]), size: 20)
                          : null,
                    ),
                  ),
              ],
            ),
            SizedBox(height: t.spacing.lg),
            _Label(l10n.habitIcon),
            GridView.count(
              crossAxisCount: 6,
              shrinkWrap: true,
              physics: const NeverScrollableScrollPhysics(),
              mainAxisSpacing: t.spacing.sm,
              crossAxisSpacing: t.spacing.sm,
              children: [
                for (var i = 0; i < HabitIcons.icons.length; i++)
                  InkWell(
                    borderRadius: BorderRadius.circular(14),
                    onTap: () => setState(() => _iconIndex = i),
                    child: AnimatedContainer(
                      duration: t.motion.fast,
                      decoration: BoxDecoration(
                        color: i == _iconIndex
                            ? color.withValues(alpha: 0.18)
                            : t.colors.surfaceSecondary,
                        borderRadius: BorderRadius.circular(14),
                        border: Border.all(
                          color: i == _iconIndex ? color : Colors.transparent,
                          width: 2,
                        ),
                      ),
                      child: Icon(
                        HabitIcons.icons[i],
                        color:
                            i == _iconIndex ? color : t.colors.contentSecondary,
                      ),
                    ),
                  ),
              ],
            ),
            SizedBox(height: t.spacing.xl),
            SizedBox(
              height: 52,
              child: FilledButton(
                onPressed: _save,
                style: FilledButton.styleFrom(
                  backgroundColor: t.colors.interactivePrimary,
                  foregroundColor: t.colors.contentOnBrand,
                  shape: RoundedRectangleBorder(
                      borderRadius: BorderRadius.circular(16)),
                ),
                child: Text(l10n.save,
                    style: t.typography.labelLarge
                        .copyWith(fontWeight: FontWeight.w700)),
              ),
            ),
          ],
        ),
      ),
    );
  }

  InputDecoration _inputDecoration(BuildContext context, String hint) {
    final t = context.tokens;
    return InputDecoration(
      hintText: hint,
      filled: true,
      fillColor: t.colors.surfaceSecondary,
      border: OutlineInputBorder(
        borderRadius: BorderRadius.circular(14),
        borderSide: BorderSide.none,
      ),
    );
  }
}

class _Label extends StatelessWidget {
  const _Label(this.text);

  final String text;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    return Padding(
      padding: EdgeInsets.only(bottom: t.spacing.sm),
      child: Text(
        text,
        style:
            t.typography.labelLarge.copyWith(color: t.colors.contentSecondary),
      ),
    );
  }
}
