# 01 · Tại sao cần Design System

## Design system là gì?

Design system **không chỉ là bộ màu hay một file Figma**. Đó là một *sản phẩm nội bộ* gồm:

1. **Design tokens:** các quyết định thiết kế nhỏ nhất (màu, cỡ chữ, khoảng cách, bo góc, đổ bóng, tốc độ animation) được đặt tên.
2. **Components:** widget dùng lại được, đã đóng gói sẵn hành vi, trạng thái và accessibility.
3. **Guidelines:** quy tắc dùng khi nào và không dùng khi nào.
4. **Governance:** quy trình thay đổi, review, versioning và deprecate.

## Vấn đề khi KHÔNG có design system

Hãy nhìn một codebase lớn lên tự nhiên mà không có design system:

```dart
// Màn A
Container(color: Color(0xFF0A66FF), padding: EdgeInsets.all(15), ...)
// Màn B
Container(color: Colors.blue[600], padding: EdgeInsets.all(16), ...)
// Màn C
ElevatedButton(style: ElevatedButton.styleFrom(backgroundColor: Color(0xFF0A65FE)), ...)
```

Ba màu xanh gần giống nhau, ba khoảng cách gần giống nhau, ba kiểu nút khác nhau. Hậu quả:

| Vấn đề | Chi phí thực tế |
|--------|-----------------|
| **Không nhất quán** | Người dùng cảm thấy app "rẻ tiền", thiếu tin cậy |
| **Đổi thương hiệu tốn kém** | Đổi màu chủ đạo = tìm và sửa hàng trăm chỗ, dễ sót |
| **Dark mode gần như không thể** | Màu hard-code không biết theme hiện tại là gì |
| **Lặp lại công sức** | Mỗi dev tự viết nút loading, dialog xác nhận, empty state... |
| **Bug accessibility lặp lại** | Mỗi nút tự làm thì mỗi nút có thể thiếu tooltip, thiếu vùng chạm 48dp |
| **Review chậm** | Reviewer phải soi từng con số pixel |

## Tại sao các doanh nghiệp lớn đầu tư mạnh vào design system

Hầu như mọi công ty công nghệ lớn đều công khai design system của mình:

| Công ty | Design system |
|---------|---------------|
| Google | Material Design |
| IBM | Carbon |
| Shopify | Polaris |
| Atlassian | Atlassian Design System (ADS) |
| Microsoft | Fluent |
| Adobe | Spectrum |
| Salesforce | Lightning |
| Uber | Base |

Lý do họ đầu tư cả một đội ngũ chuyên trách:

### 1. Tốc độ phát triển tăng theo quy mô

Khi có 5 dev, mỗi người tự viết nút cũng không sao. Khi có 500 dev ở 50 team, **mỗi lần viết lại là lãng phí nhân lên 50 lần**. Design system biến "viết một màn hình" thành "lắp ghép component có sẵn". Đội feature tập trung vào nghiệp vụ, không phải pixel.

### 2. Một nguồn sự thật duy nhất (single source of truth)

Designer và developer dùng **cùng tên gọi**: `interactivePrimary`, `spacing.md`, `AppButton.secondary`. Bàn giao thiết kế không còn là "màu xanh hơi đậm một chút", mà là tên token cụ thể.

### 3. Thay đổi toàn cục với chi phí thấp

Re-brand, dark mode, high-contrast, white-label cho khách hàng B2B: tất cả trở thành việc **sửa một file token** thay vì sửa toàn bộ codebase. Xem [03-theming.md](03-theming.md).

### 4. Chất lượng được "nướng sẵn"

Accessibility (vùng chạm tối thiểu, semantics, tương phản màu), trạng thái loading/disabled và hỗ trợ RTL được giải quyết **một lần, trong component**. Mọi màn hình dùng component đó được hưởng lợi miễn phí.

### 5. Tuân thủ pháp lý

Nhiều thị trường có quy định về accessibility (ví dụ ADA ở Mỹ, European Accessibility Act ở EU). Có design system thì việc tuân thủ được kiểm soát tập trung, thay vì phải audit từng màn hình.

### 6. Onboarding nhanh

Dev mới chỉ cần học khoảng 15 component và một bộ token, thay vì học 15 cách khác nhau mà 15 người trước đã viết.

## Design system của NeuroLoop gồm gì

| Lớp | Vị trí | Nội dung |
|-----|--------|----------|
| Primitives | `core/theme/tokens/primitives/app_palette.dart` | Dải màu thô: neutral, brand, green, amber, red, sky |
| Semantic tokens | `core/theme/tokens/*.dart` | colors, typography, spacing, radius, elevation, size, motion |
| Theme bridge | `core/theme/themes/theme_data_builder.dart` | Map token vào Material component themes |
| Components | `core/design_system/components/` | 17 component dùng chung |
| Catalog | `core/design_system/gallery/` | Gallery sống trong app |
| Docs | `docs/architecture/` | Các file bạn đang đọc |

## Khi nào KHÔNG nên dùng design system?

Design system là **mặc định**, không phải nhà tù. Được phép thoát ra khi:

- UI thật sự đặc thù và chỉ xuất hiện một lần (ví dụ vòng quay may mắn, heatmap thói quen). Ngay cả khi đó, vẫn **dùng token** (màu, spacing), chỉ không dùng component.
- Đang prototype để thử nghiệm. Nếu thử nghiệm thành công thì đưa vào design system.

Nếu cùng một pattern "đặc thù" xuất hiện lần thứ 3, đó là tín hiệu cần **nâng nó lên thành component**. Quy trình nằm ở [09-governance.md](09-governance.md).
