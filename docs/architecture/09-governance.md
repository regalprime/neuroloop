# 09 · Governance & đóng góp

Design system mà ai cũng sửa tùy ý sẽ nhanh chóng trở lại tình trạng hỗn loạn. Doanh nghiệp lớn coi design system là **sản phẩm**, có người sở hữu, quy trình và lộ trình.

## Mô hình sở hữu

| Mô hình | Mô tả | Phù hợp |
|---------|-------|---------|
| Centralized | Một team DS duy nhất được sửa | Công ty rất lớn, cần kiểm soát chặt |
| **Federated** ✅ | Team DS review, mọi team được đóng góp | Phổ biến nhất, cân bằng tốc độ và chất lượng |
| Solitary | Mỗi team tự làm | Không phải design system |

NeuroLoop dùng mô hình **federated**: ai cũng mở PR được, nhưng thay đổi trong `core/theme/**` và `core/design_system/**` cần người phụ trách design system duyệt. Khi repo có nhiều người, ép điều này bằng `CODEOWNERS`:

```
# .github/CODEOWNERS
/app/lib/core/theme/          @design-system-owners
/app/lib/core/design_system/  @design-system-owners
```

## Quy trình thêm hoặc sửa component

```
1. Đề xuất   → Issue: vấn đề gì, xuất hiện ở đâu (≥ 3 nơi), ảnh chụp màn hình
2. Thiết kế  → Thống nhất API: tên, variant, trạng thái, a11y
3. Code      → core/design_system/components/app_<tên>.dart + export trong design_system.dart
4. Gallery   → Thêm vào design_system_gallery.dart, đủ mọi variant và trạng thái
5. Docs      → Cập nhật 04-components.md
6. Review    → Checklist bên dưới
7. Migrate   → Thay các bản tự viết trong feature bằng component mới
```

## Checklist review

**Token**
- [ ] Không có `Color(0x...)`, `Colors.xxx` (trừ `Colors.transparent`) hay số pixel lẻ trong component
- [ ] Mọi giá trị lấy từ `context.tokens`

**API**
- [ ] Biến thể dùng enum, không dùng tham số màu hay kích thước tự do
- [ ] Tên theo ý nghĩa (`destructive`), không theo hình thức (`red`)
- [ ] Có giá trị mặc định hợp lý: trường hợp phổ biến nhất chỉ cần ít tham số nhất

**Trạng thái**
- [ ] disabled, pressed, focused, loading, error (nếu áp dụng)
- [ ] Kiểm tra cả light và dark trong gallery

**Accessibility**
- [ ] Vùng chạm ≥ 48dp
- [ ] `Semantics` hoặc `tooltip` đúng vai trò
- [ ] Không truyền đạt thông tin chỉ bằng màu sắc
- [ ] Không vỡ bố cục với cỡ chữ hệ thống 200%

**Độc lập**
- [ ] Không import từ `features/`
- [ ] Chuỗi hiển thị lấy từ l10n hoặc nhận qua tham số, không hard-code

## Versioning & deprecation

Đổi API component là **breaking change** với mọi nơi đang dùng. Quy trình:

1. **Đánh dấu deprecated**, giữ API cũ chạy tiếp:
   ```dart
   @Deprecated('Dùng AppButton(variant: AppButtonVariant.outline). Sẽ xóa sau 2 release.')
   const AppButton.bordered(...)
   ```
2. Analyzer sẽ cảnh báo ở mọi chỗ dùng, các team chủ động migrate.
3. **Xóa** sau thời gian thông báo đã cam kết.

Khi tách design system thành package riêng, áp dụng **Semantic Versioning**:
- `PATCH` (1.2.**3**): sửa bug, không đổi API
- `MINOR` (1.**3**.0): thêm component hoặc variant, không phá vỡ API cũ
- `MAJOR` (**2**.0.0): xóa hoặc đổi API

## Đo lường độ phủ

Đếm số lần dùng màu hoặc kích thước hard-code để theo dõi mức độ áp dụng design system:

```powershell
rg -n "Color\(0x|Colors\.(?!transparent)" app/lib/features --pcre2
```

Mục tiêu là con số này giảm dần qua các sprint. Các ngoại lệ có chủ đích (như `HabitPalette`) được ghi rõ trong comment.

## Lint đề xuất

Thêm vào `analysis_options.yaml` để máy tự kiểm tra thay cho reviewer:

```yaml
linter:
  rules:
    - prefer_const_constructors
    - prefer_const_literals_to_create_immutables
    - use_named_constants
```

Dart linter **không có sẵn** rule cấm màu hard-code. Muốn chặn tự động thì viết rule riêng bằng package `custom_lint`, ví dụ cấm `Color(0x...)` / `Colors.*` và cấm import `AppPalette` trong `features/`.
