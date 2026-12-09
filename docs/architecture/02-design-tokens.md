# 02 · Design Tokens

## Kiến trúc 3 tầng

```
┌───────────────────────────────────────────────────────────────┐
│ Tầng 3 · Component tokens / Components                        │
│   AppButton dùng interactivePrimary, radius.md, size.controlMd │
├───────────────────────────────────────────────────────────────┤
│ Tầng 2 · Semantic tokens  (ColorTokens, SpacingTokens, ...)   │
│   interactivePrimary = brand600 (light) / brand500 (dark)      │
├───────────────────────────────────────────────────────────────┤
│ Tầng 1 · Primitive tokens  (AppPalette)                       │
│   brand600 = #2A4FE6                                           │
└───────────────────────────────────────────────────────────────┘
```

Đây là mô hình mà Salesforce (đơn vị đưa khái niệm "design tokens" ra phổ biến), Adobe Spectrum, Atlassian và nhóm W3C Design Tokens Community Group đều dùng.

### Tầng 1: Primitives ([app_palette.dart](../../app/lib/core/theme/tokens/primitives/app_palette.dart))

- Mô tả **màu trông như thế nào**: `neutral900`, `brand600`, `red400`.
- Dải màu đánh số theo thang 50 → 950 (giống Tailwind, Radix, Carbon). Số càng lớn màu càng đậm.
- **Feature code KHÔNG BAO GIỜ được import file này.** Chỉ file theme được dùng.

### Tầng 2: Semantic ([color_tokens.dart](../../app/lib/core/theme/tokens/color_tokens.dart))

- Mô tả **màu dùng để làm gì**: `surfacePrimary`, `contentSecondary`, `statusError`.
- Mỗi theme (light, dark...) map vai trò vào primitive khác nhau.
- **Đây là tầng duy nhất UI code được phép dùng**, thông qua `context.tokens.colors`.

### Tầng 3: Component

- Component quyết định dùng token nào cho phần nào. Ví dụ nền `AppButton.primary` là `interactivePrimary`, chữ là `contentOnBrand`.
- Feature code dùng component, không cần biết token bên trong.

## Tại sao không dùng thẳng `Color(0xFF2A4FE6)`?

**Câu hỏi:** "Nút primary có màu gì?"

| Cách | Light | Dark | Đổi brand |
|------|-------|------|-----------|
| `Color(0xFF2A4FE6)` hard-code | ✅ | ❌ quá tối trên nền đen | ❌ sửa N chỗ |
| `AppPalette.brand600` | ✅ | ❌ vẫn cố định | ⚠️ sửa 1 chỗ nhưng ảnh hưởng mọi nơi dùng brand600, kể cả chỗ không phải nút |
| `colors.interactivePrimary` | ✅ | ✅ theme dark tự map sang brand500 | ✅ sửa 1 dòng trong theme |

Tên ngữ nghĩa **tách ý định khỏi giá trị**. Đó là cốt lõi của mọi design system enterprise.

## Danh mục token

### Colors: quy ước đặt tên `<category><Role>[<State>]`

| Nhóm | Token | Dùng cho |
|------|-------|----------|
| surface | `surfacePrimary` | Nền trang (scaffold) |
| | `surfaceSecondary` | Card, nhóm nội dung, nền input |
| | `surfaceTertiary` | Lồng trong secondary, track progress |
| | `surfaceElevated` | Dialog, sheet, menu |
| | `surfaceInverse` | Toast, tooltip |
| | `overlayScrim` | Lớp tối sau modal |
| content | `contentPrimary/Secondary/Tertiary/Disabled` | Chữ & icon theo mức nhấn mạnh |
| | `contentInverse` | Chữ trên `surfaceInverse` |
| | `contentOnBrand` | Chữ trên nền `interactivePrimary` hoặc nền status đậm |
| | `contentLink` | Liên kết |
| border | `borderPrimary/Secondary/Focus` | Viền, divider, focus ring |
| interactive | `interactivePrimary(+Hover/Pressed)` | Hành động chính |
| | `interactiveSecondary` | Nền nhạt của brand: nút secondary, chip được chọn |
| status | `statusSuccess/Warning/Error/Info` | Màu đậm: icon, chữ |
| | `status*Subtle` | Nền nhạt đi kèm: banner, badge |

### Các nhóm token khác

| Nhóm | File | Thang |
|------|------|-------|
| Spacing | `spacing_tokens.dart` | xs 4 · sm 8 · md 16 · lg 24 · xl 32 · xxl 48 (lưới 4/8pt) |
| Radius | `radius_tokens.dart` | xs 4 · sm 8 · md 12 · lg 16 · xl 24 · full |
| Elevation | `elevation_tokens.dart` | level0 → level3 (khác nhau giữa light và dark) |
| Size | `size_tokens.dart` | control sm/md/lg 36/44/52 · icon 14 → 48 · minTouchTarget 48 · opacity state |
| Typography | `typography_tokens.dart` | Theo thang Material 3: display / headline / title / body / label |
| Motion | `motion_tokens.dart` | fast 150ms · medium 300ms · slow 500ms + curves |

### Tại sao dùng lưới 4/8pt cho spacing?

- Mật độ màn hình phổ biến (1x, 1.5x, 2x, 3x) đều chia hết cho 4, nên không bị nửa pixel gây mờ.
- Số lượng lựa chọn ít giúp quyết định nhanh. Không ai phải phân vân giữa 14 và 15.
- Material, Apple HIG, Carbon và Atlassian đều dùng lưới 4 hoặc 8.

### Tại sao elevation là token theo theme?

Ở dark mode, bóng đổ gần như vô hình trên nền đen. Chiều sâu được thể hiện bằng **bề mặt sáng dần** (`surfaceElevated` sáng hơn `surfacePrimary`). Vì vậy `DarkElevationTokens` có bóng mềm hơn hẳn `LightElevationTokens`.

## Cách dùng

```dart
final t = context.tokens;

Container(
  padding: EdgeInsets.all(t.spacing.md),
  decoration: BoxDecoration(
    color: t.colors.surfaceSecondary,
    borderRadius: BorderRadius.circular(t.radius.lg),
    boxShadow: t.elevation.level1,
  ),
  child: Text('Hi', style: t.typography.bodyMedium.copyWith(color: t.colors.contentPrimary)),
);
```

### ✅ Nên / ❌ Không nên

| ✅ Nên | ❌ Không nên |
|-------|-------------|
| `t.colors.statusError` | `Colors.red` |
| `t.spacing.md` / `AppGap.md()` | `SizedBox(height: 15)` |
| `t.radius.lg` | `BorderRadius.circular(17)` |
| `t.typography.titleMedium` | `TextStyle(fontSize: 16.5)` |
| Thêm token mới qua review nếu thiếu | Import `AppPalette` trong feature |

## Ngoại lệ có chủ đích

`HabitPalette` ([habit_style.dart](../../app/lib/features/habit/presentation/widgets/habit_style.dart)) chứa màu **do người dùng chọn** cho từng thói quen. Đây là *dữ liệu*, giống màu nhãn trong Gmail, không phải UI chrome, nên được phép nằm ngoài hệ thống token.

## Lưu ý về font chữ

Typography đang khai báo `fontFamily: 'Inter'` nhưng font này **chưa được bundle** trong `pubspec.yaml`, nên Flutter đang dùng font mặc định của hệ điều hành. Để dùng đúng Inter, thêm file `.ttf` vào `assets/fonts/` và khai báo mục `fonts:` trong `pubspec.yaml`.
