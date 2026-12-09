/// NeuroLoop Design System — the single import for UI code.
///
/// ```dart
/// import 'package:neuroloop/core/design_system/design_system.dart';
/// ```
///
/// Layers (see `docs/architecture/02-design-tokens.md`):
/// 1. Primitives   — `AppPalette` (raw values, never used by features)
/// 2. Semantic     — `context.tokens.colors / typography / spacing / radius / elevation / size / motion`
/// 3. Components   — `AppButton`, `AppCard`, ... (this file's exports)
library;

// Tokens & theme access.
export '../theme/tokens/app_theme_extension.dart';
export '../theme/tokens/color_tokens.dart';
export '../theme/tokens/elevation_tokens.dart';
export '../theme/tokens/motion_tokens.dart';
export '../theme/tokens/radius_tokens.dart';
export '../theme/tokens/size_tokens.dart';
export '../theme/tokens/spacing_tokens.dart';
export '../theme/tokens/typography_tokens.dart';

// Foundation.
export 'foundation/app_gap.dart';
export 'foundation/app_tone.dart';

// Components.
export 'components/app_avatar.dart';
export 'components/app_badge.dart';
export 'components/app_banner.dart';
export 'components/app_bottom_sheet.dart';
export 'components/app_button.dart';
export 'components/app_card.dart';
export 'components/app_chip.dart';
export 'components/app_dialog.dart';
export 'components/app_empty_state.dart';
export 'components/app_icon_button.dart';
export 'components/app_list_tile.dart';
export 'components/app_loader.dart';
export 'components/app_progress_bar.dart';
export 'components/app_section_header.dart';
export 'components/app_stat_tile.dart';
export 'components/app_text_field.dart';
export 'components/app_toast.dart';
