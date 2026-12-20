# Tab Navigation cho Mi Band 9 — thiết kế ngắn

## Mục đích
Đi đường (xe máy/ô tô/đi bộ) mà không cần nhìn điện thoại: chỉ dẫn từng bước của
Google Maps hiện thành thông báo ngắn kèm mũi tên trên Mi Band 9, giống app G Navigation.

## Mục tiêu / Không làm
- Có: nhận lộ trình chia sẻ từ Google Maps, mở Google Maps dẫn đường, đọc thông báo
  dẫn đường của Google Maps, rút gọn và gửi lại thành thông báo để Mi Fitness chuyển lên vòng tay.
- Có: tab mới trong app, giao diện viết bằng Kotlin (Jetpack Compose).
- Không: vẽ bản đồ trên vòng tay (Mi Band 9 không có SDK công khai), tự tính đường, iOS.
- Thất bại nếu: vòng tay bị rung liên tục (spam) hoặc thông báo quá dài, đọc không kịp.

## Ràng buộc
- Mi Band chỉ nhận **thông báo Android** qua app Mi Fitness; người dùng phải bật NeuroLoop
  trong Mi Fitness → Thông báo ứng dụng.
- Cần quyền "Truy cập thông báo" (NotificationListenerService) và POST_NOTIFICATIONS.
- Dự án: Flutter + Kotlin 1.8.22, Compose compiler 1.4.8, BOM 2023.06.01 (đã có sẵn).

## Các cách đã xét
- **A (đã chọn):** đọc thông báo dẫn đường của Google Maps → gửi lại bản rút gọn. Miễn phí,
  chính xác, tự cập nhật khi Maps đổi tuyến.
- B: tự tính đường (OSRM/Directions API) + GPS. Nặng, có thể tốn phí, kém chính xác hơn.

## Thiết kế
- **Tab:** nhánh thứ 6 `/navigation` trong go_router; trang Dart chỉ nhúng `AndroidView`
  (`neuroloop/navigation_view`), bên trong là `ComposeView` Kotlin.
- **Nhận chia sẻ:** `ShareToNavigationActivity` (intent `SEND` text/plain) tách tên điểm đến
  + link, lưu vào lịch sử, mở Google Maps dẫn đường (`google.navigation:q=…&mode=…`).
- **Đọc Google Maps:** `MapsNotificationListener` lọc gói `com.google.android.apps.maps`,
  lấy tiêu đề/nội dung/ETA, nhận diện hướng rẽ (tiếng Việt + tiếng Anh) → mũi tên.
- **Gửi lên vòng tay:** `BandNotifier` đăng thông báo ngắn kiểu `↱ 200 m · Rẽ phải vào Lê Lợi`
  (không ongoing, ưu tiên cao). Chống spam: chỉ đăng lại khi đổi hướng rẽ hoặc khi khoảng cách
  vượt mốc 500/200/100/50 m. Khi kết thúc dẫn đường → báo "Đã đến nơi / Kết thúc".
- **Giao diện tab:** thẻ quyền (truy cập thông báo, gửi thông báo, hướng dẫn Mi Fitness),
  thẻ chỉ dẫn hiện tại (mũi tên lớn, khoảng cách, ETA), điểm đến + chọn phương tiện
  (xe máy/ô tô/đi bộ/xe đạp) + nút bắt đầu, công tắc bật/tắt gửi, nút "Gửi thử lên Mi Band",
  lịch sử lộ trình đã chia sẻ.
- **Trạng thái:** `NavigationRepository` (StateFlow + SharedPreferences).

## Phần do người code tự quyết
Tên lớp, bố cục chi tiết, từ khóa nhận diện hướng rẽ, mặc định xe máy (mode `l`).
