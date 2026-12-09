# 10 · Accessibility (a11y)

## Tại sao là bắt buộc?

1. **Người dùng thật:** người khiếm thị, người nhìn kém màu, người lớn tuổi, người dùng một tay, người bị chấn thương tạm thời... là một phần lớn người dùng chứ không phải số ít.
2. **Pháp lý:** nhiều thị trường bắt buộc sản phẩm số phải truy cập được (ADA ở Mỹ, European Accessibility Act ở EU). Doanh nghiệp lớn có thể bị kiện hoặc bị loại khỏi các hợp đồng.
3. **Chất lượng chung:** chữ đủ tương phản dễ đọc hơn dưới nắng, nút to dễ bấm hơn khi đang đi bộ. Accessibility tốt làm trải nghiệm tốt hơn cho *mọi người*.
4. **Rẻ nhất khi làm trong design system:** sửa một lần trong `AppButton` là mọi nút đều đạt chuẩn.

Chuẩn tham chiếu: **WCAG 2.2 mức AA**.

## Các quy tắc design system đã "nướng sẵn"

| Quy tắc | WCAG | Cài đặt |
|---------|------|---------|
| Tương phản chữ ≥ 4.5:1 | 1.4.3 | `contentPrimary` và `contentSecondary` trên `surfacePrimary` đạt AA ở cả light và dark. `contentTertiary` (light ≈ 4.2:1) chỉ dùng cho chữ phụ hoặc meta, **không** dùng cho nội dung bắt buộc phải đọc. Dark theme dùng bước màu sáng hơn cho brand và status |
| Vùng chạm ≥ 48×48dp | 2.5.8 | `size.minTouchTarget`; `AppButton`, `AppChip`, `AppListTile` đều tôn trọng |
| Mọi control có tên | 4.1.2 | `AppIconButton.tooltip` bắt buộc; `Semantics(button/header/selected)` |
| Không chỉ dùng màu | 1.4.1 | Chip được chọn có thêm ✓; banner và toast có icon theo tone; mục đã xong có gạch ngang |
| Thông báo động | 4.1.3 | `AppBanner` lỗi và cảnh báo là `liveRegion`, screen reader đọc ngay |
| Tôn trọng giảm chuyển động | 2.3.3 | `AppSkeleton` đọc `MediaQuery.disableAnimations` |
| Focus an toàn | 3.3.4 | `showAppConfirmDialog(destructive: true)` focus mặc định vào **Hủy** |
| Label hiển thị cố định | 3.3.2 | `AppTextField` đặt label phía trên, không dùng placeholder thay label |

## Việc của feature developer

Design system lo phần lớn, nhưng feature vẫn phải:

- [ ] Dùng component của design system thay vì tự vẽ `GestureDetector` + `Container`
- [ ] Ảnh có ý nghĩa thì có `semanticLabel`; ảnh trang trí thì bọc `ExcludeSemantics`
- [ ] Không hard-code chiều cao cho khối chứa chữ. Để chữ co giãn theo cỡ chữ hệ thống
- [ ] Thứ tự đọc hợp lý (dùng `MergeSemantics` hoặc `excludeSemantics` khi cần, như `AppStatTile`)
- [ ] Thông báo trạng thái bằng toast hoặc banner thay vì chỉ đổi màu

## Kiểm tra

**Thủ công:**
- Bật TalkBack (Android) hoặc VoiceOver (iOS) rồi đi hết luồng chính bằng cử chỉ vuốt
- Đặt cỡ chữ hệ thống lên lớn nhất và kiểm tra bố cục không bị vỡ hay cắt chữ
- Bật "Remove animations" hoặc "Reduce motion"

**Tự động trong widget test:**

```dart
testWidgets('habits screen meets a11y guidelines', (tester) async {
  final handle = tester.ensureSemantics();
  await tester.pumpWidget(app);
  await expectLater(tester, meetsGuideline(androidTapTargetGuideline));
  await expectLater(tester, meetsGuideline(iOSTapTargetGuideline));
  await expectLater(tester, meetsGuideline(labeledTapTargetGuideline));
  await expectLater(tester, meetsGuideline(textContrastGuideline));
  handle.dispose();
});
```

Đưa test này vào CI để lỗi accessibility bị chặn ngay từ PR, như mọi lỗi khác.
