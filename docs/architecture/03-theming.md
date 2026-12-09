# 03 · Theming

## Bài toán

Doanh nghiệp lớn thường phải hỗ trợ cùng lúc:

- Light / Dark
- High-contrast (accessibility)
- White-label: cùng một app, mỗi khách hàng B2B một bộ màu và logo
- Theme theo mùa hoặc chiến dịch (Tết, Black Friday)

Nếu mỗi biến thể đòi sửa code feature thì chi phí tăng theo cấp số nhân: *số theme × số màn hình*.

## Giải pháp: Open/Closed Principle

> *Mở để mở rộng, đóng để sửa đổi.*

Thêm theme mới = **viết thêm một class**, không sửa class nào đang có.

```
AppTheme (abstract)                  ← hợp đồng
 ├── LightAppTheme                   ← map token → primitive
 ├── DarkAppTheme
 └── (HighContrastAppTheme, BrandXAppTheme...)   ← thêm sau, không đụng code cũ

ThemeRegistry.all = [Light, Dark, ...]   ← danh mục
ThemeBloc / ThemeRepository               ← chỉ biết AppTheme, không biết theme cụ thể
```

| File | Vai trò |
|------|---------|
| [app_theme.dart](../../app/lib/core/theme/themes/app_theme.dart) | Hợp đồng: `id`, `label`, `brightness`, `tokens`, `themeData` |
| [light_theme.dart](../../app/lib/core/theme/themes/light_theme.dart) / [dark_theme.dart](../../app/lib/core/theme/themes/dark_theme.dart) | Map semantic token → primitive |
| [theme_data_builder.dart](../../app/lib/core/theme/themes/theme_data_builder.dart) | Biến token thành `ThemeData` đầy đủ |
| [theme_registry.dart](../../app/lib/core/theme/theme_registry.dart) | Danh sách theme có trong app |
| [app_theme_extension.dart](../../app/lib/core/theme/tokens/app_theme_extension.dart) | Gắn token vào `ThemeData.extensions` |

## Tại sao dùng `ThemeExtension`?

Flutter có sẵn 3 cách truyền dữ liệu theme xuống cây widget:

| Cách | Nhược điểm |
|------|-----------|
| Biến global / singleton | Không phản ứng khi đổi theme, khó test, không hỗ trợ theme khác nhau cho từng nhánh cây |
| Provider / InheritedWidget riêng | Thêm một hệ thống song song với `Theme`, dễ lệch pha |
| **`ThemeData.extensions`** ✅ | Cơ chế chính thức của Flutter. Đi cùng `Theme`, tự rebuild khi đổi theme, hỗ trợ `Theme(data: ...)` lồng nhau, hỗ trợ `lerp` khi animate |

Truy cập: `context.tokens`, tức `Theme.of(context).extension<AppThemeExtension>()!`.

## Tại sao có `theme_data_builder.dart`?

Không phải widget nào cũng là component của mình: `TextField`, `AlertDialog`, `Checkbox`, `showDatePicker`, widget từ package bên thứ ba... đều đọc `Theme.of(context)`.

`buildThemeData(tokens, brightness)` **map token vào toàn bộ Material component themes** (button, input, dialog, sheet, snackbar, chip, switch...). Kết quả:

- Kể cả khi dev lỡ dùng `FilledButton` thay vì `AppButton`, nút vẫn đúng màu và đúng bo góc.
- Light và dark dùng **cùng một hàm builder**, nên không thể lệch nhau về cấu trúc. Chỉ token khác nhau.

## Thêm một theme mới: ví dụ High Contrast

```dart
// 1. core/theme/themes/high_contrast_theme.dart
class HighContrastColorTokens extends ColorTokens {
  const HighContrastColorTokens();
  @override Color get surfacePrimary => AppPalette.neutral0;
  @override Color get contentPrimary => AppPalette.black;
  @override Color get interactivePrimary => AppPalette.brand800;
  // ... các token còn lại
}

class HighContrastAppTheme extends AppTheme {
  const HighContrastAppTheme();
  @override String get id => 'high_contrast';   // KHÔNG BAO GIỜ đổi sau khi phát hành
  @override String get label => 'High contrast';
  @override Brightness get brightness => Brightness.light;
  @override AppThemeExtension get tokens => const AppThemeExtension(
        colors: HighContrastColorTokens(),
        typography: LightTypographyTokens(),
        spacing: AppSpacingTokens(),
        motion: AppMotionTokens(),
      );
  @override ThemeData get themeData => buildThemeData(tokens, brightness);
}

// 2. theme_registry.dart
static const List<AppTheme> all = [LightAppTheme(), DarkAppTheme(), HighContrastAppTheme()];
```

Xong. Bloc, repository, màn chọn theme và mọi feature **không đổi một dòng nào**.

## Re-brand toàn bộ app

Đổi màu thương hiệu = sửa dải `brand50…brand900` trong `AppPalette`. Mọi nút, link, chip, focus ring, progress bar ở cả light và dark sẽ đổi theo.

## `id` của theme là hợp đồng với dữ liệu người dùng

`id` được lưu xuống bộ nhớ máy. Nếu đổi `'dark'` thành `'dark_v2'`, người dùng đang chọn dark sẽ bị đưa về theme mặc định mà không có thông báo nào. Vì vậy: **thêm id mới thì được, đổi id cũ thì không**.
