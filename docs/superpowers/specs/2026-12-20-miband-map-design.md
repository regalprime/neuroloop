# Bản đồ trên Mi Band 9 — thiết kế ngắn (miễn phí)

Người dùng giao toàn quyền quyết định. Các lựa chọn dưới đây là quyết định của Claude.

## Mục đích
Nhìn vòng tay là thấy bản đồ quanh vị trí, tuyến đường phía trước và hướng rẽ kế tiếp.

## Ràng buộc đã kiểm chứng (docs Vela + mã nguồn mở)
- Thông báo không hiển thị được ảnh → cần **quick app Vela (.rpk)** chạy trên vòng tay.
- Điện thoại ↔ vòng tay: SDK `xms-wearable-lib_1.4_release.aar` của Xiaomi qua Mi Fitness
  (`MessageApi.sendMessage(nodeId, ByteArray)`); vòng tay dùng `@system.interconnect`.
  APK và RPK phải **cùng package + cùng chứng chỉ ký**.
- Vela **không có `<canvas>`** và không có CSS `transform` → điện thoại vẽ sẵn ảnh, vòng tay chỉ hiển thị
  `<image>` (png/jpg) từ `internal://files/…` (ghi bằng `file.writeArrayBuffer`), đổi tên file mỗi khung
  để tránh cache.
- Tin nhắn nên ≤ ~4 KB → ảnh base64 chia khúc 2400 ký tự.
- Màn hình Band 9: 192×490.

## Các cách đã xét
- **A (chọn):** điện thoại vẽ toàn bộ màn hình (bảng chỉ dẫn + bản đồ xoay theo hướng đi + tuyến + vị trí)
  thành PNG 4‑bit 16 màu, gửi theo khúc, vòng tay chỉ hiển thị. Chữ tiếng Việt do Android vẽ nên luôn đúng dấu.
- B: vòng tay tự vẽ vector — không khả thi (không có canvas).
- C: chỉ chữ + mũi tên — đã có (thông báo), không phải bản đồ.

## Nguồn dữ liệu miễn phí
- Tuyến: OSRM `routing.openstreetmap.de` (car/bike/foot; xe máy dùng car).
- Toạ độ điểm đến: mở link chia sẻ Google Maps (theo redirect) lấy `!3d…!4d…`/`@lat,lng`;
  không có thì Nominatim (1 yêu cầu/giây).
- Nền bản đồ: ô OSM `tile.openstreetmap.org`, cache đĩa, có ghi công © OpenStreetMap; tắt được.
- Vị trí: GPS của điện thoại (LocationManager), dịch vụ foreground kiểu `location`.
- Chỉ dẫn rẽ: ưu tiên chữ từ Google Maps nếu Maps đang dẫn đường, không thì từ các bước OSRM.

## Luồng
Tab Navi → chọn điểm đến → "Bản đồ trên Mi Band" → dịch vụ tính tuyến, theo GPS, mỗi khi vòng tay xác nhận
khung trước (hoặc quá 8 s) thì vẽ khung mới → gửi. Lệch tuyến > 40 m liên tục → tính lại tuyến.
Rung vòng tay khi sang bước mới / qua mốc 500‑200‑100‑50 m. Khi chế độ bản đồ chạy, tắt chuyển thông báo
để không rung đôi. Tab hiện ảnh xem trước đúng như khung gửi lên vòng tay.

## Thiếu SDK
`xms-wearable-lib` không được phân phối lại → đặt ở `android/app/libs/`. Không có file thì app vẫn build
(bản giả lập), tab báo "Thiếu SDK Xiaomi" và vẫn có ảnh xem trước.
