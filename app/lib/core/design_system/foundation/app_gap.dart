import 'package:flutter/widgets.dart';

import '../../theme/tokens/app_theme_extension.dart';

enum _GapSize { xs, sm, md, lg, xl, xxl }

/// Token-based spacer. Works in both Row and Column: it reads the nearest
/// [Flex] direction, so `AppGap.md()` is a 16dp gap along the main axis.
///
/// Prefer this over `SizedBox(height: 16)` so spacing always comes from the
/// scale and can be retuned globally.
class AppGap extends StatelessWidget {
  const AppGap.xs({super.key}) : _size = _GapSize.xs;
  const AppGap.sm({super.key}) : _size = _GapSize.sm;
  const AppGap.md({super.key}) : _size = _GapSize.md;
  const AppGap.lg({super.key}) : _size = _GapSize.lg;
  const AppGap.xl({super.key}) : _size = _GapSize.xl;
  const AppGap.xxl({super.key}) : _size = _GapSize.xxl;

  final _GapSize _size;

  @override
  Widget build(BuildContext context) {
    final s = context.tokens.spacing;
    final value = switch (_size) {
      _GapSize.xs => s.xs,
      _GapSize.sm => s.sm,
      _GapSize.md => s.md,
      _GapSize.lg => s.lg,
      _GapSize.xl => s.xl,
      _GapSize.xxl => s.xxl,
    };
    // Row/Column are subclasses of Flex, so walk up to the nearest one.
    Axis? axis;
    context.visitAncestorElements((element) {
      final widget = element.widget;
      if (widget is Flex) {
        axis = widget.direction;
        return false;
      }
      return true;
    });
    final horizontal = axis == Axis.horizontal;
    return SizedBox(
        width: horizontal ? value : 0, height: horizontal ? 0 : value);
  }
}
