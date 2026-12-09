# NeuroLoop — Tài liệu kiến trúc

Thư mục này giải thích **cách** NeuroLoop được tổ chức và **tại sao** các doanh nghiệp lớn chọn những kiến trúc tương tự. Mỗi file trả lời một câu hỏi "vì sao", kèm đường dẫn tới code thật trong repo.

## Mục lục

| # | Tài liệu | Trả lời câu hỏi |
|---|----------|-----------------|
| 01 | [Tại sao cần Design System](01-why-design-system.md) | Vì sao công ty lớn đầu tư cả đội ngũ cho một thư viện UI? |
| 02 | [Design Tokens](02-design-tokens.md) | Vì sao tách màu thành 3 tầng thay vì dùng `Colors.blue`? |
| 03 | [Theming](03-theming.md) | Làm sao thêm dark mode / thương hiệu mới mà không sửa feature? |
| 04 | [Components](04-components.md) | Nguyên tắc thiết kế API component, danh mục component |
| 05 | [Clean Architecture](05-clean-architecture.md) | Vì sao chia `domain / data / presentation`? |
| 06 | [Feature-first](06-feature-first.md) | Vì sao gom code theo tính năng thay vì theo loại file? |
| 07 | [State management với BLoC](07-state-management-bloc.md) | Vì sao dùng BLoC thay vì `setState` ở mọi nơi? |
| 08 | [Dependency Injection](08-dependency-injection.md) | Vì sao dùng `get_it` thay vì `new` trực tiếp? |
| 09 | [Governance & đóng góp](09-governance.md) | Ai được sửa design system, review thế nào, deprecate ra sao? |
| 10 | [Accessibility](10-accessibility.md) | Vì sao a11y là yêu cầu bắt buộc chứ không phải "nice to have"? |

## Bắt đầu nhanh

```dart
import 'package:neuroloop/core/design_system/design_system.dart';

final t = context.tokens;           // toàn bộ token của theme hiện tại

AppCard(
  child: Column(children: [
    Text('Hello', style: t.typography.titleMedium),
    const AppGap.md(),
    AppButton(label: 'Bắt đầu', onPressed: start),
  ]),
);
```

**Xem trực quan:** mở app → *Settings* → *Design system*. Màn gallery ([design_system_gallery.dart](../../app/lib/core/design_system/gallery/design_system_gallery.dart)) hiển thị mọi token và component, chuyển light/dark để kiểm tra.

## Bản đồ thư mục

```
app/lib/
├── core/
│   ├── theme/
│   │   ├── tokens/
│   │   │   ├── primitives/app_palette.dart   ← Tầng 1: màu thô
│   │   │   ├── color_tokens.dart             ← Tầng 2: vai trò ngữ nghĩa
│   │   │   ├── typography / spacing / radius / elevation / size / motion
│   │   │   └── app_theme_extension.dart      ← gói tất cả vào ThemeData
│   │   ├── themes/
│   │   │   ├── light_theme.dart, dark_theme.dart
│   │   │   └── theme_data_builder.dart       ← token → Material component themes
│   │   └── theme_registry.dart               ← danh mục theme
│   ├── design_system/
│   │   ├── design_system.dart                ← import duy nhất cho UI
│   │   ├── foundation/ (AppGap, AppTone)
│   │   ├── components/ (AppButton, AppCard, ...)
│   │   └── gallery/                          ← catalog sống
│   ├── di/injection.dart                     ← Dependency Injection
│   └── router/                               ← go_router
└── features/<feature>/
    ├── domain/        ← entity, repository interface, usecase (Dart thuần)
    ├── data/          ← datasource, model, repository impl
    └── presentation/  ← bloc, pages, widgets
```
