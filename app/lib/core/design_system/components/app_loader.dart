import 'package:flutter/material.dart';

import '../../theme/tokens/app_theme_extension.dart';

/// Centered indeterminate spinner, optionally with a message.
class AppLoader extends StatelessWidget {
  const AppLoader({super.key, this.message});

  final String? message;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    return Center(
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          SizedBox.square(
            dimension: t.size.iconLg,
            child: CircularProgressIndicator(
                strokeWidth: 3, color: t.colors.interactivePrimary),
          ),
          if (message != null) ...[
            SizedBox(height: t.spacing.md),
            Text(message!,
                style: t.typography.bodyMedium
                    .copyWith(color: t.colors.contentSecondary)),
          ],
        ],
      ),
    );
  }
}

/// Pulsing placeholder block shown while content loads. Skeletons that
/// mirror the final layout feel faster than a spinner and avoid layout
/// shift when data arrives.
class AppSkeleton extends StatefulWidget {
  const AppSkeleton({super.key, this.width, this.height = 16, this.radius});

  /// Circle skeleton, e.g. for an avatar.
  const AppSkeleton.circle({super.key, required double size})
      : width = size,
        height = size,
        radius = 999;

  final double? width;
  final double height;
  final double? radius;

  @override
  State<AppSkeleton> createState() => _AppSkeletonState();
}

class _AppSkeletonState extends State<AppSkeleton>
    with SingleTickerProviderStateMixin {
  late final AnimationController _controller = AnimationController(
    vsync: this,
    duration: const Duration(milliseconds: 1100),
  )..repeat(reverse: true);

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    // Respect the OS "reduce motion" setting.
    final reduceMotion = MediaQuery.of(context).disableAnimations;
    return ExcludeSemantics(
      child: AnimatedBuilder(
        animation: _controller,
        builder: (context, _) => Container(
          width: widget.width,
          height: widget.height,
          decoration: BoxDecoration(
            color: Color.lerp(
              t.colors.surfaceTertiary,
              t.colors.surfaceSecondary,
              reduceMotion ? 0 : _controller.value,
            ),
            borderRadius: BorderRadius.circular(widget.radius ?? t.radius.sm),
          ),
        ),
      ),
    );
  }
}
