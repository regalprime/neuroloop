# 04 · Components

## Nguyên tắc thiết kế API component

Đây là những nguyên tắc mà các design system lớn rút ra sau nhiều năm vận hành.

### 1. Biến thể bằng enum, không bằng tham số tự do

```dart
// ✅
AppButton(label: 'Xóa', variant: AppButtonVariant.destructive, onPressed: ...)

// ❌ tự do quá thì mỗi người một kiểu, design system mất ý nghĩa
AppButton(label: 'Xóa', color: Colors.red, textColor: Colors.white, radius: 10, ...)
```

**Tại sao?** Mục tiêu của design system là *giới hạn lựa chọn*. Ít lựa chọn thì UI nhất quán hơn, review nhanh hơn, và có thể đổi toàn cục. Nếu cần biến thể mới, hãy đề xuất qua [governance](09-governance.md), đừng thêm tham số màu.

### 2. Tên theo ý nghĩa, không theo hình thức

`variant: primary / secondary / destructive` thay vì `blue / grey / red`. Khi đổi brand, "primary" vẫn đúng, còn "blue" thì trở nên vô nghĩa.

### 3. Trạng thái được xử lý bên trong

Mọi component tương tác phải tự xử lý: **enabled, disabled, pressed, hovered, focused, loading, error**. Feature code chỉ truyền dữ liệu, ví dụ `onPressed: null` nghĩa là disabled, `isLoading: true` nghĩa là đang tải.

### 4. Accessibility mặc định

- Vùng chạm ≥ `size.minTouchTarget` (48dp).
- `AppIconButton` **bắt buộc** có `tooltip`, vì icon đơn độc không có tên cho screen reader.
- `Semantics` đúng vai trò: `button`, `header`, `selected`, `liveRegion`...

Chi tiết ở [10-accessibility.md](10-accessibility.md).

### 5. Composition hơn configuration

`AppListTile(leading: ..., trailing: ...)` nhận **widget bất kỳ** ở các slot, thay vì có các cờ `hasSwitch`, `hasBadge`, `hasAvatar`... Cách này linh hoạt mà không làm API phình to.

### 6. Không phụ thuộc vào business logic

Component trong `core/design_system` **không được import** bất cứ thứ gì từ `features/`. Hướng phụ thuộc luôn là `features → design_system`, không bao giờ ngược lại.

## Danh mục component

Import duy nhất: `package:neuroloop/core/design_system/design_system.dart`

### Foundation

| Component | Mô tả |
|-----------|-------|
| `AppGap.xs/sm/md/lg/xl/xxl()` | Khoảng trống theo spacing token, tự nhận biết Row hay Column |
| `AppTone` | Ý định ngữ nghĩa: neutral · brand · success · warning · error · info. Dùng chung cho badge, banner, toast, progress, stat |

### Actions

| Component | Biến thể | Ghi chú |
|-----------|----------|---------|
| `AppButton` | primary · secondary · outline · ghost · destructive; size sm/md/lg | `leadingIcon`, `trailingIcon`, `isLoading` (giữ nguyên độ rộng), `expand` |
| `AppIconButton` | standard · filled · tonal · outline | `tooltip` bắt buộc |

**Quy tắc:** mỗi vùng màn hình chỉ có **tối đa một** nút `primary`, tức hành động chính.

### Inputs & selection

| Component | Ghi chú |
|-----------|---------|
| `AppTextField` | Label nằm trên ô, helper/error text, `prefixIcon`, chế độ mật khẩu có nút hiện/ẩn |
| `AppChip` | Lọc, chọn một hoặc nhiều, có `count` |

### Display

| Component | Ghi chú |
|-----------|---------|
| `AppCard` | filled · outlined · elevated; có `onTap` thì có ripple và semantics nút |
| `AppListTile` | title/subtitle, `leadingIcon`, `trailing`, `destructive`, tự thêm chevron khi tap được |
| `AppSectionHeader` | Tiêu đề khối với `action` tùy chọn |
| `AppBadge` | Nhãn trạng thái theo `AppTone`, subtle hoặc solid |
| `AppAvatar` | Ảnh, chữ viết tắt hoặc icon; size sm/md/lg |
| `AppStatTile` | Chỉ số chính: icon, giá trị, nhãn |
| `AppProgressBar` | Tiến độ 0..1 có animate, label, phần trăm |

### Feedback

| Component | Khi nào dùng |
|-----------|--------------|
| `AppBanner` | Thông báo **nằm trong trang**, tồn tại đến khi được xử lý (offline, lỗi tải) |
| `AppToast.show()` | Phản hồi **ngắn, tự biến mất** ("Đã lưu", "Đã xóa · Hoàn tác") |
| `showAppConfirmDialog()` | Xác nhận hành động **quan trọng hoặc không hoàn tác được**. `destructive: true` thì focus mặc định vào nút Hủy |
| `showAppBottomSheet()` | Tác vụ phụ, form ngắn, danh sách lựa chọn |
| `AppLoader` | Đang tải toàn màn hoặc toàn khối |
| `AppSkeleton` | Đang tải nội dung có bố cục biết trước. Cảm giác nhanh hơn spinner, tránh layout bị nhảy |
| `AppEmptyState` | Danh sách rỗng hoặc lỗi. Luôn giải thích lý do và gợi ý bước tiếp theo |

### Chọn đúng loại phản hồi

```
Người dùng cần làm gì đó trước khi tiếp tục?  → Dialog
Thông tin quan trọng, liên quan trạng thái trang? → Banner
Chỉ xác nhận một hành động vừa xong?           → Toast
```

## Ví dụ: một màn hình hoàn chỉnh chỉ dùng design system

```dart
Scaffold(
  appBar: AppBar(title: Text(l10n.habits)),
  body: ListView(
    padding: EdgeInsets.all(t.spacing.md),
    children: [
      if (offline) const AppBanner(tone: AppTone.warning, message: 'Đang offline'),
      const AppGap.md(),
      Row(children: const [
        Expanded(child: AppStatTile(label: 'Chuỗi', value: '12', icon: Icons.local_fire_department_rounded)),
        AppGap.sm(),
        Expanded(child: AppStatTile(label: 'Tỉ lệ', value: '86%', tone: AppTone.success)),
      ]),
      const AppGap.lg(),
      AppSectionHeader(title: 'Hôm nay', action: AppButton(label: 'Xem tất cả', variant: AppButtonVariant.ghost, size: AppButtonSize.sm, onPressed: ...)),
      ...
    ],
  ),
);
```

## Khi nào tạo component mới?

**Quy tắc 3 lần:** một pattern UI xuất hiện ở **3 nơi trở lên** thì đề xuất đưa vào design system. Dưới 3 lần thì để ở `features/<x>/presentation/widgets/`, nhưng vẫn phải dùng token.

## Xem thực tế

*Settings → Design system* mở [design_system_gallery.dart](../../app/lib/core/design_system/gallery/design_system_gallery.dart). Mọi component mới **phải** được thêm vào gallery. Đây là bước review bắt buộc, tương đương Storybook trên web.
