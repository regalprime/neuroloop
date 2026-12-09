import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../../../domain/extension/app_extension.dart';
import '../../theme/tokens/app_theme_extension.dart';

/// Text input with an external label, helper/error text and an optional
/// password visibility toggle.
///
/// The label sits *above* the field (not floating inside it): it stays
/// readable while typing and is the pattern most enterprise systems
/// (Carbon, Polaris, Atlassian) settled on for forms.
class AppTextField extends StatefulWidget {
  const AppTextField({
    super.key,
    this.controller,
    this.label,
    this.hint,
    this.helperText,
    this.errorText,
    this.prefixIcon,
    this.suffix,
    this.obscureText = false,
    this.enabled = true,
    this.autofocus = false,
    this.maxLines = 1,
    this.maxLength,
    this.keyboardType,
    this.textInputAction,
    this.textCapitalization = TextCapitalization.none,
    this.inputFormatters,
    this.onChanged,
    this.onSubmitted,
    this.focusNode,
  });

  final TextEditingController? controller;
  final String? label;
  final String? hint;
  final String? helperText;

  /// When non-null the field is shown in its error state.
  final String? errorText;
  final IconData? prefixIcon;
  final Widget? suffix;

  /// Password mode: masks input and adds a show/hide toggle.
  final bool obscureText;
  final bool enabled;
  final bool autofocus;
  final int? maxLines;
  final int? maxLength;
  final TextInputType? keyboardType;
  final TextInputAction? textInputAction;
  final TextCapitalization textCapitalization;
  final List<TextInputFormatter>? inputFormatters;
  final ValueChanged<String>? onChanged;
  final ValueChanged<String>? onSubmitted;
  final FocusNode? focusNode;

  @override
  State<AppTextField> createState() => _AppTextFieldState();
}

class _AppTextFieldState extends State<AppTextField> {
  late bool _obscured = widget.obscureText;

  @override
  Widget build(BuildContext context) {
    final t = context.tokens;
    final c = t.colors;

    Widget? suffix = widget.suffix;
    if (widget.obscureText) {
      suffix = IconButton(
        tooltip:
            _obscured ? context.l10n.showPassword : context.l10n.hidePassword,
        onPressed: () => setState(() => _obscured = !_obscured),
        icon: Icon(_obscured
            ? Icons.visibility_outlined
            : Icons.visibility_off_outlined),
        color: c.contentTertiary,
      );
    }

    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      mainAxisSize: MainAxisSize.min,
      children: [
        if (widget.label != null) ...[
          Text(
            widget.label!,
            style: t.typography.labelLarge.copyWith(
              color: widget.enabled ? c.contentPrimary : c.contentDisabled,
            ),
          ),
          SizedBox(height: t.spacing.xs + 2),
        ],
        TextField(
          controller: widget.controller,
          focusNode: widget.focusNode,
          enabled: widget.enabled,
          autofocus: widget.autofocus,
          obscureText: _obscured,
          maxLines: widget.obscureText ? 1 : widget.maxLines,
          maxLength: widget.maxLength,
          keyboardType: widget.keyboardType,
          textInputAction: widget.textInputAction,
          textCapitalization: widget.textCapitalization,
          inputFormatters: widget.inputFormatters,
          onChanged: widget.onChanged,
          onSubmitted: widget.onSubmitted,
          style: t.typography.bodyLarge.copyWith(
            color: widget.enabled ? c.contentPrimary : c.contentDisabled,
          ),
          decoration: InputDecoration(
            hintText: widget.hint,
            helperText: widget.helperText,
            errorText: widget.errorText,
            prefixIcon: widget.prefixIcon == null
                ? null
                : Icon(widget.prefixIcon,
                    size: t.size.iconSm, color: c.contentTertiary),
            suffixIcon: suffix,
          ),
        ),
      ],
    );
  }
}
