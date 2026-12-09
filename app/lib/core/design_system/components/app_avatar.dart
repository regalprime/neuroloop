import 'package:flutter/material.dart';

import '../../theme/tokens/app_theme_extension.dart';

enum AppAvatarSize { sm, md, lg }

/// Circular avatar: shows [image] when given, otherwise the initials of
/// [name], otherwise [icon].
class AppAvatar extends StatelessWidget {
  const AppAvatar({
    super.key,
    this.name,
    this.image,
    this.icon = Icons.person_rounded,
    this.size = AppAvatarSize.md,
  });

  final String? name;
  final ImageProvider? image;
  final IconData icon;
  final AppAvatarSize size;

  static String initialsOf(String name) {
    final parts =
        name.trim().split(RegExp(r'\s+')).where((p) => p.isNotEmpty).toList();
    if (parts.isEmpty) return '';
    if (parts.length == 1) return parts.first.characters.first.toUpperCase();
    return (parts.first.characters.first + parts.last.characters.first)
        .toUpperCase();
  }

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    final c = t.colors;
    final diameter = switch (size) {
      AppAvatarSize.sm => 32.0,
      AppAvatarSize.md => 40.0,
      AppAvatarSize.lg => 56.0,
    };
    final initials = name == null ? '' : initialsOf(name!);
    final textStyle = switch (size) {
      AppAvatarSize.sm => t.typography.labelMedium,
      AppAvatarSize.md => t.typography.labelLarge,
      AppAvatarSize.lg => t.typography.titleMedium,
    };

    return Semantics(
      image: true,
      label: name,
      child: Container(
        width: diameter,
        height: diameter,
        clipBehavior: Clip.antiAlias,
        decoration: BoxDecoration(
          shape: BoxShape.circle,
          color: c.interactiveSecondary,
          image: image == null
              ? null
              : DecorationImage(image: image!, fit: BoxFit.cover),
        ),
        alignment: Alignment.center,
        child: image != null
            ? null
            : initials.isNotEmpty
                ? Text(initials,
                    style: textStyle.copyWith(
                        color: c.interactivePrimary,
                        fontWeight: FontWeight.w700))
                : Icon(icon,
                    size: diameter * 0.55, color: c.interactivePrimary),
      ),
    );
  }
}
