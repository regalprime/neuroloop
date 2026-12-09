import 'package:flutter/material.dart';

import '../design_system.dart';

/// Living catalog of tokens and components — the in-app equivalent of
/// Storybook / Widgetbook. Reviewers and designers use it to check every
/// component in light and dark mode without hunting through features.
///
/// Developer-facing tool: copy is intentionally not localized.
class DesignSystemGallery extends StatefulWidget {
  const DesignSystemGallery({super.key});

  @override
  State<DesignSystemGallery> createState() => _DesignSystemGalleryState();
}

class _DesignSystemGalleryState extends State<DesignSystemGallery> {
  bool _loading = false;
  bool _chipA = true;
  bool _chipB = false;
  bool _switch = true;
  bool _bannerVisible = true;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    final c = t.colors;

    return Scaffold(
      appBar: AppBar(title: const Text('Design System')),
      body: ListView(
        padding:
            EdgeInsets.fromLTRB(t.spacing.md, 0, t.spacing.md, t.spacing.xxl),
        children: [
          // ── Colors ──────────────────────────────────────────────────────
          const _Section('Colors · surface & content'),
          _Swatches({
            'surfacePrimary': c.surfacePrimary,
            'surfaceSecondary': c.surfaceSecondary,
            'surfaceTertiary': c.surfaceTertiary,
            'surfaceElevated': c.surfaceElevated,
            'surfaceInverse': c.surfaceInverse,
            'contentPrimary': c.contentPrimary,
            'contentSecondary': c.contentSecondary,
            'contentTertiary': c.contentTertiary,
            'contentDisabled': c.contentDisabled,
            'borderPrimary': c.borderPrimary,
            'borderSecondary': c.borderSecondary,
            'borderFocus': c.borderFocus,
          }),
          const _Section('Colors · interactive & status'),
          _Swatches({
            'interactivePrimary': c.interactivePrimary,
            'interactivePrimaryPressed': c.interactivePrimaryPressed,
            'interactiveSecondary': c.interactiveSecondary,
            'interactiveDisabled': c.interactiveDisabled,
            'statusSuccess': c.statusSuccess,
            'statusSuccessSubtle': c.statusSuccessSubtle,
            'statusWarning': c.statusWarning,
            'statusWarningSubtle': c.statusWarningSubtle,
            'statusError': c.statusError,
            'statusErrorSubtle': c.statusErrorSubtle,
            'statusInfo': c.statusInfo,
            'statusInfoSubtle': c.statusInfoSubtle,
          }),

          // ── Typography ─────────────────────────────────────────────────
          const _Section('Typography'),
          for (final (name, style) in [
            ('headlineLarge', t.typography.headlineLarge),
            ('headlineMedium', t.typography.headlineMedium),
            ('headlineSmall', t.typography.headlineSmall),
            ('titleLarge', t.typography.titleLarge),
            ('titleMedium', t.typography.titleMedium),
            ('titleSmall', t.typography.titleSmall),
            ('bodyLarge', t.typography.bodyLarge),
            ('bodyMedium', t.typography.bodyMedium),
            ('bodySmall', t.typography.bodySmall),
            ('labelLarge', t.typography.labelLarge),
            ('labelMedium', t.typography.labelMedium),
            ('labelSmall', t.typography.labelSmall),
          ])
            Padding(
              padding: EdgeInsets.only(bottom: t.spacing.xs),
              child: Text(
                '$name · ${style.fontSize?.toStringAsFixed(0)}',
                style: style.copyWith(color: c.contentPrimary),
              ),
            ),

          // ── Spacing / radius / elevation ───────────────────────────────
          const _Section('Spacing'),
          for (final (name, v) in [
            ('xs', t.spacing.xs),
            ('sm', t.spacing.sm),
            ('md', t.spacing.md),
            ('lg', t.spacing.lg),
            ('xl', t.spacing.xl),
            ('xxl', t.spacing.xxl),
          ])
            Padding(
              padding: EdgeInsets.only(bottom: t.spacing.xs),
              child: Row(
                children: [
                  SizedBox(
                      width: 48,
                      child: Text('$name ${v.toInt()}',
                          style: t.typography.labelSmall)),
                  Container(width: v, height: 12, color: c.interactivePrimary),
                ],
              ),
            ),
          const _Section('Radius & elevation'),
          Wrap(
            spacing: t.spacing.md,
            runSpacing: t.spacing.md,
            children: [
              for (final (name, r, shadow) in [
                ('xs', t.radius.xs, t.elevation.level0),
                ('sm', t.radius.sm, t.elevation.level0),
                ('md · e1', t.radius.md, t.elevation.level1),
                ('lg · e2', t.radius.lg, t.elevation.level2),
                ('xl · e3', t.radius.xl, t.elevation.level3),
              ])
                Container(
                  width: 72,
                  height: 72,
                  alignment: Alignment.center,
                  decoration: BoxDecoration(
                    color: c.surfaceElevated,
                    borderRadius: BorderRadius.circular(r),
                    border: Border.all(color: c.borderSecondary),
                    boxShadow: shadow,
                  ),
                  child: Text(name, style: t.typography.labelSmall),
                ),
            ],
          ),

          // ── Buttons ────────────────────────────────────────────────────
          const _Section('AppButton · variants'),
          Wrap(
            spacing: t.spacing.sm,
            runSpacing: t.spacing.sm,
            children: [
              for (final v in AppButtonVariant.values)
                AppButton(label: v.name, variant: v, onPressed: () {}),
            ],
          ),
          const AppGap.sm(),
          const _Section('AppButton · sizes, icons, states'),
          Wrap(
            spacing: t.spacing.sm,
            runSpacing: t.spacing.sm,
            crossAxisAlignment: WrapCrossAlignment.center,
            children: [
              AppButton(
                  label: 'Small', size: AppButtonSize.sm, onPressed: () {}),
              AppButton(
                  label: 'Medium',
                  leadingIcon: Icons.add_rounded,
                  onPressed: () {}),
              AppButton(
                label: 'Large',
                size: AppButtonSize.lg,
                trailingIcon: Icons.arrow_forward_rounded,
                onPressed: () {},
              ),
              const AppButton(label: 'Disabled', onPressed: null),
              AppButton(
                label: 'Tap to load',
                isLoading: _loading,
                onPressed: () async {
                  setState(() => _loading = true);
                  await Future<void>.delayed(const Duration(seconds: 2));
                  if (mounted) setState(() => _loading = false);
                },
              ),
            ],
          ),
          const AppGap.sm(),
          AppButton(label: 'Expanded', expand: true, onPressed: () {}),
          const _Section('AppIconButton'),
          Row(
            children: [
              for (final v in AppIconButtonVariant.values)
                Padding(
                  padding: EdgeInsets.only(right: t.spacing.sm),
                  child: AppIconButton(
                      icon: Icons.favorite_rounded,
                      tooltip: v.name,
                      variant: v,
                      onPressed: () {}),
                ),
            ],
          ),

          // ── Inputs ─────────────────────────────────────────────────────
          const _Section('AppTextField'),
          const AppTextField(
              label: 'Name',
              hint: 'e.g. Drink water',
              helperText: 'Shown on the habit card'),
          const AppGap.md(),
          const AppTextField(
              label: 'Email',
              hint: 'you@example.com',
              prefixIcon: Icons.mail_outline_rounded,
              errorText: 'Invalid email'),
          const AppGap.md(),
          const AppTextField(
              label: 'Password', hint: '••••••••', obscureText: true),
          const AppGap.md(),
          const AppTextField(
              label: 'Disabled', hint: 'Not editable', enabled: false),

          // ── Selection ──────────────────────────────────────────────────
          const _Section('AppChip · AppBadge'),
          Wrap(
            spacing: t.spacing.sm,
            runSpacing: t.spacing.sm,
            children: [
              AppChip(
                  label: 'All',
                  count: 12,
                  selected: _chipA,
                  onSelected: (v) => setState(() => _chipA = v)),
              AppChip(
                  label: 'Pending',
                  icon: Icons.schedule_rounded,
                  selected: _chipB,
                  onSelected: (v) => setState(() => _chipB = v)),
            ],
          ),
          const AppGap.md(),
          Wrap(
            spacing: t.spacing.sm,
            runSpacing: t.spacing.sm,
            children: [
              for (final tone in AppTone.values)
                AppBadge(label: tone.name, tone: tone),
              for (final tone in AppTone.values)
                AppBadge(label: tone.name, tone: tone, solid: true),
            ],
          ),
          const _Section('AppAvatar'),
          const Row(
            children: [
              AppAvatar(name: 'Khanh Nguyen', size: AppAvatarSize.sm),
              AppGap.sm(),
              AppAvatar(name: 'Neuro Loop'),
              AppGap.sm(),
              AppAvatar(size: AppAvatarSize.lg),
            ],
          ),

          // ── Containers ─────────────────────────────────────────────────
          const _Section('AppCard'),
          for (final v in AppCardVariant.values) ...[
            AppCard(
              variant: v,
              onTap: () {},
              child: Text('AppCard.${v.name} (tappable)',
                  style: t.typography.bodyMedium),
            ),
            const AppGap.sm(),
          ],
          const _Section('AppListTile'),
          AppCard(
            padding: EdgeInsets.zero,
            child: Column(
              children: [
                AppListTile(
                    title: 'Notifications',
                    subtitle: 'Reminders and streaks',
                    leadingIcon: Icons.notifications_none_rounded,
                    onTap: () {}),
                AppListTile(
                  title: 'Dark mode',
                  leadingIcon: Icons.dark_mode_outlined,
                  trailing: Switch(
                      value: _switch,
                      onChanged: (v) => setState(() => _switch = v)),
                ),
                AppListTile(
                    title: 'Delete account',
                    leadingIcon: Icons.delete_outline_rounded,
                    destructive: true,
                    onTap: () {}),
              ],
            ),
          ),
          const _Section('AppSectionHeader'),
          AppSectionHeader(
            title: 'Recent sessions',
            subtitle: 'Last 7 days',
            action: AppButton(
                label: 'See all',
                variant: AppButtonVariant.ghost,
                size: AppButtonSize.sm,
                onPressed: () {}),
          ),

          // ── Feedback ───────────────────────────────────────────────────
          const _Section('AppBanner'),
          if (_bannerVisible) ...[
            AppBanner(
              title: 'Heads up',
              message: 'Dismissible info banner with an action.',
              actionLabel: 'Learn more',
              onAction: () {},
              onDismiss: () => setState(() => _bannerVisible = false),
            ),
            const AppGap.sm(),
          ],
          const AppBanner(
              tone: AppTone.success, message: 'Your progress was saved.'),
          const AppGap.sm(),
          const AppBanner(
              tone: AppTone.warning,
              message: 'You are offline. Changes will sync later.'),
          const AppGap.sm(),
          const AppBanner(
              tone: AppTone.error, message: 'Could not load books. Try again.'),
          const _Section('AppProgressBar · AppStatTile'),
          const AppProgressBar(
              value: 0.64, label: 'Weekly goal', showPercent: true),
          const AppGap.md(),
          const AppProgressBar(value: 0.3, tone: AppTone.warning),
          const AppGap.md(),
          const Row(
            children: [
              Expanded(
                  child: AppStatTile(
                      label: 'Current streak',
                      value: '12',
                      icon: Icons.local_fire_department_rounded,
                      tone: AppTone.warning)),
              AppGap.sm(),
              Expanded(
                  child: AppStatTile(
                      label: 'Completed',
                      value: '86%',
                      icon: Icons.check_circle_rounded,
                      tone: AppTone.success)),
            ],
          ),
          const _Section('AppLoader · AppSkeleton'),
          const Row(
            children: [
              AppSkeleton.circle(size: 40),
              AppGap.sm(),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    AppSkeleton(width: 160),
                    AppGap.xs(),
                    AppSkeleton(width: 100, height: 12),
                  ],
                ),
              ),
            ],
          ),
          const AppGap.md(),
          const SizedBox(height: 80, child: AppLoader(message: 'Loading…')),
          const _Section('AppEmptyState'),
          AppCard(
            child: AppEmptyState(
              icon: Icons.inbox_outlined,
              title: 'Nothing here yet',
              message: 'Create your first item to get started.',
              actionLabel: 'Create',
              actionIcon: Icons.add_rounded,
              onAction: () {},
            ),
          ),

          // ── Overlays ───────────────────────────────────────────────────
          const _Section('Overlays'),
          Wrap(
            spacing: t.spacing.sm,
            runSpacing: t.spacing.sm,
            children: [
              AppButton(
                label: 'Confirm dialog',
                variant: AppButtonVariant.outline,
                onPressed: () => showAppConfirmDialog(
                  context,
                  title: 'Delete habit?',
                  message:
                      'All history will be removed. This cannot be undone.',
                  confirmLabel: 'Delete',
                  destructive: true,
                  icon: Icons.delete_outline_rounded,
                ),
              ),
              AppButton(
                label: 'Bottom sheet',
                variant: AppButtonVariant.outline,
                onPressed: () => showAppBottomSheet<void>(
                  context,
                  title: 'Quick add',
                  builder: (ctx) => Column(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      const AppTextField(label: 'Title', autofocus: true),
                      const AppGap.md(),
                      AppButton(
                          label: 'Save',
                          expand: true,
                          onPressed: () => Navigator.pop(ctx)),
                    ],
                  ),
                ),
              ),
              for (final tone in [
                AppTone.neutral,
                AppTone.success,
                AppTone.error
              ])
                AppButton(
                  label: 'Toast · ${tone.name}',
                  variant: AppButtonVariant.outline,
                  onPressed: () => AppToast.show(
                    context,
                    message: 'This is a ${tone.name} toast',
                    tone: tone,
                    actionLabel: 'Undo',
                    onAction: () {},
                  ),
                ),
            ],
          ),
        ],
      ),
    );
  }
}

class _Section extends StatelessWidget {
  const _Section(this.title);

  final String title;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    return Padding(
      padding: EdgeInsets.only(top: t.spacing.lg, bottom: t.spacing.sm + 4),
      child: Text(
        title.toUpperCase(),
        style: t.typography.labelMedium.copyWith(
          color: t.colors.contentTertiary,
          letterSpacing: 1.1,
          fontWeight: FontWeight.w700,
        ),
      ),
    );
  }
}

class _Swatches extends StatelessWidget {
  const _Swatches(this.colors);

  final Map<String, Color> colors;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    return GridView.count(
      crossAxisCount: 3,
      shrinkWrap: true,
      physics: const NeverScrollableScrollPhysics(),
      mainAxisSpacing: t.spacing.sm,
      crossAxisSpacing: t.spacing.sm,
      childAspectRatio: 1.15,
      children: [
        for (final MapEntry(key: name, value: color) in colors.entries)
          Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Expanded(
                child: Container(
                  decoration: BoxDecoration(
                    color: color,
                    borderRadius: BorderRadius.circular(t.radius.md),
                    border: Border.all(color: t.colors.borderSecondary),
                  ),
                ),
              ),
              const AppGap.xs(),
              Text(
                name,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: t.typography.labelSmall
                    .copyWith(color: t.colors.contentPrimary),
              ),
              Text(
                '#${color.toARGB32().toRadixString(16).padLeft(8, '0').substring(2).toUpperCase()}',
                style: t.typography.labelSmall
                    .copyWith(color: t.colors.contentTertiary),
              ),
            ],
          ),
      ],
    );
  }
}
