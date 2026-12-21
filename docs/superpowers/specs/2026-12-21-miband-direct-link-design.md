# Kết nối thẳng Mi Band 9 (không cần Mi Fitness SDK, không cần AstroBox) — thiết kế

Ngày: 2026-12-21 · Trạng thái: chờ duyệt

## 1. Mục đích

Người dùng chỉ cài **một APK** (NeuroLoop) và làm vài bước trong app là thấy bản đồ dẫn đường trên Mi Band 9, giống cách BandNav và G Navigation làm:

1. Xuất file log từ Mi Fitness (Hồ sơ → Giới thiệu ứng dụng → chạm logo 10 lần → file zip vào `Download/wearablelog`).
2. Trong tab Navi chọn file zip đó → app tự tìm **auth key** của vòng tay.
3. Tắt Mi Fitness (nút mở thẳng trang "Thông tin ứng dụng" để bấm Buộc dừng).
4. Bấm **Cài app lên vòng tay** → app tự gửi file `.rpk` qua Bluetooth.
5. Từ đó, chia sẻ lộ trình từ Google Maps là bản đồ hiện trên vòng tay.

Bỏ được: file AAR của Xiaomi (không phân phối lại được), AstroBox, máy tính.

## 2. Mục tiêu / không làm / tuyệt đối tránh

**Mục tiêu**
- Tự lấy auth key từ zip log Mi Fitness (nhiều định dạng phiên bản).
- Tự kết nối, xác thực, cài `.rpk`, mở app, nhắn tin hai chiều với app trên vòng tay.
- Dùng lại nguyên app trên vòng tay (`band-app`) và giao thức JSON hiện có (`BandProtocol`).
- Giữ đường Mi Fitness SDK / AstroBox cũ làm phương án phụ.

**Không làm (lần này)**
- Đồng bộ sức khoẻ, thông báo, nhạc… — app không thay Mi Fitness.
- Band 9 Pro / Band 9 Active / Band 10: không chặn, nhưng không nhắm tới; chỉ thử theo Band 9.
- Tự lấy key qua Gỡ lỗi không dây/Shizuku (BandNav làm cho máy Xiaomi) — để sau.

**Tuyệt đối tránh**
- Chép mã Gadgetbridge/AstroBox (AGPL-3.0). Chỉ dùng **thông số giao thức** (số trường, hằng số, bố cục byte) — tự viết lại toàn bộ.
- Gửi auth key ra mạng. Key chỉ lưu trên máy, mã hoá bằng Android Keystore.
- Làm hỏng chế độ thông báo (Mi Fitness) đang chạy được.

## 3. Ràng buộc đã biết

- Mỗi lúc **chỉ một app** giữ được phiên với vòng tay → khi kết nối thẳng, Mi Fitness phải tắt hẳn (Buộc dừng + tắt Tự khởi động). Trên máy Xiaomi/HyperOS, dịch vụ *Xiaomi Interconnectivity* cũng có thể chiếm kết nối (chỉ ghi chú, không tự xử lý).
- Khi Mi Fitness tắt, chế độ thông báo chữ cũng tắt theo → ở chế độ kết nối thẳng, chỉ dẫn hiện bằng khung bản đồ trên app vòng tay (đã có sẵn: mũi tên, khoảng cách, tên đường).
- Không có Band 9 thật để thử trong lúc code → mọi lớp phải có unit test, và có một "vòng tay giả lập" trong test để chạy trọn luồng xác thực + cài đặt.
- Kotlin 1.8.22, minSdk 24. Không thêm thư viện (protobuf, BouncyCastle) — tự viết encoder protobuf tối giản và AES-CCM trên `AES/ECB`.

## 4. Các hướng đã cân nhắc

| Hướng | Đánh đổi | Kết quả |
|---|---|---|
| **Kết nối thẳng (BandNav-style)** | 1 APK, ít bước nhất; phải tắt Mi Fitness; khối lượng code lớn | **Chọn** (người dùng chọn 2026-12-21) |
| Lai: kết nối thẳng chỉ để cài, sau đó nhắn tin qua Mi Fitness SDK | Giữ Mi Fitness nhưng vẫn cần AAR và có thể bị Xiaomi chặn app ngoài | Bỏ |
| Giữ AstroBox + SDK | Không phải code thêm; tải thêm app, cần SDK | Giữ làm phương án phụ |

## 5. Giao thức (tóm tắt thông số, nguồn: Gadgetbridge + AstroBox)

**Truyền tải.** Gadgetbridge dùng Bluetooth Classic SPP (UUID `00001101-…`) cho Band 9; AstroBox dùng BLE dịch vụ `fe95`, đặc tính `…005e` (notify) / `…005f` (write). Cả hai cùng khung V2 bên dưới. → Thử **SPP trước**, lỗi thì **BLE** (thiết bị đã ghép đôi sẵn bởi Mi Fitness, không cần quét).

**SPP thăm dò phiên bản** (chỉ SPP): gửi `BA DC FE 00 C0 03 00 00 00 00 EF`, chờ ≤5 s; không phụ thuộc kết quả.

**Khung L1** (8 byte đầu, little-endian): `A5 A5 | type(4 bit thấp) | seq | len u16 | crc16 u16 | payload`. CRC-16/ARC trên payload. Loại: NAK 0, ACK 1, SESSION_CONFIG 2, DATA 3. Nhận DATA thì trả ACK cùng seq. Gửi lại sau 10 s, tối đa 3 lần.

**Session config** (trước xác thực), payload 22 byte: `01 | 01 03 00 01 00 00 | 02 02 00 00 FC | 03 02 00 20 00 | 04 02 00 10 27`; vòng tay trả opcode 2.

**Lớp L2** (trong DATA): `kênh | opcode | thân`. Kênh 1 = protobuf, 2 = mass. Opcode 1 = rõ, 2 = mã hoá. Lệnh xác thực (type 1) gửi rõ; lệnh protobuf khác gửi mã hoá sau khi xác thực; khúc mass luôn gửi rõ.

**Xác thực** (WearPacket type 1):
- id 26: `account(3).auth_app_verify(30) { app_random(1)=16 byte ngẫu nhiên }` → vòng tay trả `auth_device_verify(31) { device_random(1), device_sign(2) }`.
- KDF: `k = HMAC(phone‖device, authKey)`; `okm = T1‖T2‖T3`, `Ti = HMAC(k, Ti-1‖"miwear-auth"‖i)`; `dec=okm[0:16] enc=okm[16:32] decNonce=okm[32:36] encNonce=okm[36:40]`.
- Kiểm `device_sign == HMAC(dec, device‖phone)` (sai = key sai).
- id 27: `auth_app_confirm(32) { app_sign(1)=HMAC(enc, phone‖device), encrypt_companion_device(2)=AES-CCM(enc, encNonce‖0u32‖0u32, tag 4 byte, CompanionDevice) }` → `auth_device_confirm(33){confirm_result(1)}`.
- CompanionDevice: device_type(1)=0 Android, system_version(2, float), device_name(3), app_capability(4), region(5).
- Sau đó: mã hoá = AES-128-CTR, khoá = IV = `enc` (giải mã: `dec`), khởi tạo lại mỗi gói.

**WearPacket**: `type(1) id(2)`, `thirdparty_app(22)`, `mass(24)`, `error_code(100)`.

**App bên thứ ba** (type 20): 0 danh sách app (`app_item_list(1)` → `AppItem{package_name 1, fingerprint 2, version_code 3}`), 1 chuẩn bị cài (`install_request(2){package_name, version_code, package_size}` → `install_response(3){prepare_status, expected_slice_length}`), 2 kết quả cài (`install_result(4){code 0=OK}`), 4 mở app (`launch_info(6){basic_info{package,fingerprint}, uri}`), 6 vòng tay hỏi trạng thái điện thoại, 7 trả trạng thái (`app_status(8){basic_info, status 1=CONNECTED}`), 8 gửi tin (`message_content(9){basic_info, content bytes}`), 9 tin từ vòng tay.

**Mass** (type 22, id 0): `prepare_request(1){data_type=64 (app), data_id=MD5 16 byte, data_length}` → `prepare_response(2){prepare_status, remained_data_length, expected_slice_length}`. Gói tin: `00 | 40 | md5(16) | len u32 | file | crc32 u32` (CRC-32 zlib trên mọi byte trước). Cắt khúc: mỗi khúc `tổng u16 | thứ tự u16 (từ 1) | dữ liệu`, cỡ khúc = slice − 6, gửi trên kênh 2 opcode 1. Kết thúc khi nhận type 20 id 2.

## 6. Thành phần (gói `navigation/direct/`)

| File | Việc |
|---|---|
| `AuthKeyExtractor.kt` | Đọc zip (Uri SAF), duyệt đệ quy zip lồng / `.gz` / văn bản; regex `(encryptKey|authKey|token|huamiAuthKey)["'=: ]+([0-9a-fA-F]{32})`; gom ứng viên kèm MAC / tên thiết bị gần đó. Lõi thuần Kotlin để test. |
| `DirectBandConfig.kt` | Lưu key (mã hoá AES-GCM bằng Android Keystore), MAC, tên vòng tay. |
| `Proto.kt` | Encoder/decoder protobuf tối giản (varint, bytes, fixed32 float). |
| `WearPackets.kt` | Dựng/đọc đúng các gói ở mục 5. |
| `WearCrypto.kt` | HMAC KDF, AES-CTR, AES-CCM tự viết (tag 4 byte). |
| `WearFraming.kt` | L1/L2, CRC16/ARC, session config, thăm dò SPP, tách khung từ luồng byte. |
| `WearTransport.kt` | `SppTransport` (RFCOMM UUID 1101, dự phòng kênh 5 rồi 1), `BleTransport` (fe95/5e/5f, MTU 512). |
| `WearSession.kt` | Kết nối → config → xác thực → sẵn sàng; hàng đợi gửi có seq/ACK/gửi lại; chờ phản hồi theo (type,id). |
| `RpkInstaller.kt` | Đọc `manifest.json` trong `.rpk` (package, versionCode), chạy luồng cài, báo tiến độ. |
| `DirectBandLink.kt` | Cài đặt `BandLink`: lấy fingerprint từ danh sách app, trả lời 20/6 bằng 20/7, gửi 20/8, nhận 20/9. |
| `BandLinks.kt` (map/) | Chọn link: có key → `DirectBandLink`; không → SDK/stub như cũ. `MapNavigationService` và `BandLinkMonitor` gọi qua đây. |

`BandLinkState` thêm: `NEED_KEY` ("Chưa có auth key"), `BAND_BUSY` ("Vòng tay đang bận — tắt Mi Fitness"), `AUTH_FAILED` ("Key sai hoặc đã đổi").

## 7. Giao diện

Thẻ **"Kết nối vòng tay"** thay cho thẻ AstroBox ở tab Navi (AstroBox chuyển xuống mục "Cách khác"):

```
Kết nối vòng tay                                   [Đã sẵn sàng ✓]
1 Xuất log Mi Fitness      [Mở Mi Fitness]   (hướng dẫn chạm logo 10 lần)
2 Chọn file log            [Chọn file zip]  → "Xiaomi Smart Band 9 A1B2 · key ••••3F2A"
3 Tắt Mi Fitness           [Mở cài đặt Mi Fitness]  (Buộc dừng, tắt Tự khởi động)
4 Cài app lên vòng tay     [Cài đặt]  ▓▓▓▓░░ 62 %
5 Thử                      [Mở app trên vòng tay]
   Xoá file log sau khi xong (có chứa khoá).          [Quên vòng tay]
```

Có thể dán key 32 ký tự bằng tay (ô nhập ẩn trong mục "Nhập key thủ công").

Quyền mới: `BLUETOOTH_CONNECT` (Android 12+), `BLUETOOTH`/`BLUETOOTH_ADMIN` (≤ Android 11). Không cần quét vì dùng thiết bị đã ghép đôi.

## 8. Kiểm thử

- Unit: CRC16/ARC (giá trị kiểm `0xBB3D`), AES-CCM theo vector NIST SP 800-38C, KDF, protobuf vào/ra, khung L1/L2 + session config, gói mass + cắt khúc, trích key từ zip mẫu (nhiều định dạng), đọc manifest từ `.rpk` thật trong `band-app/dist`.
- **Vòng tay giả lập** (test): transport trong bộ nhớ, phía "vòng tay" tự làm xác thực bằng cùng key, nhận cài đặt, trả 20/2, trả lời danh sách app, gửi 20/6 và 20/9 → chạy trọn `DirectBandLink`.
- Trên máy thật: **chưa kiểm chứng được** (không có Band 9). Tài liệu ghi rõ.

## 9. Rủi ro

- Band 9 có thể chỉ nhận một trong hai đường SPP/BLE → làm cả hai.
- Định dạng log Mi Fitness đổi theo phiên bản → regex rộng + nhập tay.
- `fingerprint` lấy từ danh sách app trên vòng tay (không tự tính).
- Band 9 có lỗi đã biết: tin gửi tới app đang mở trước khi có 20/6 bị bỏ → chỉ gửi sau 20/6 + "hi" (luồng hiện tại đã chờ "hi").
- Vòng tay có thể từ chối `.rpk` ký debug → nếu vậy cần ký release; ghi trong tài liệu.

## 10. Phần để người code tự quyết

Tên lớp chi tiết, cách chia coroutine, thời gian chờ cụ thể (đề xuất: phản hồi lệnh 10 s, kết quả cài 60 s), giữ hay nâng cỡ khúc JSON 2400 ký tự (giữ, để app vòng tay không đổi).

## Nguồn

- Gadgetbridge: `XiaomiSppPacketV2`, `XiaomiSppProtocolV2`, `XiaomiAuthService`, `XiaomiDataUploadService`, `MiBand9Coordinator`; PR #7204, #7250; issue #7218, #2991.
- AstroBox-NG (AstralSightStudios): `wear*.proto`, `components/install.rs`, `mass_source.rs`, `auth.rs`, `thirdparty_app.rs`.
- BandNav (minhngoc2512.github.io/bandnav): quy trình người dùng.
