# Dẫn đường trên Mi Band 9 — NeuroLoop (tab **Navi**)

> Chia sẻ lộ trình từ Google Maps sang NeuroLoop. Vòng tay Xiaomi Smart Band 9 sẽ hiện **bản đồ** theo đúng lộ trình đó
> (bản đồ xoay theo hướng đi, có tuyến, mũi tên rẽ, khoảng cách) và **rung** trước mỗi chỗ rẽ. Mọi dịch vụ dùng đều miễn phí.

**Mục lục**

- [Tổng quan](#tổng-quan)
- **Phần I — Cài đặt (người dùng)**
  [1. Chuẩn bị](#1-chuẩn-bị) ·
  [2. Cài APK](#2-cài-apk) ·
  [3. Cấp quyền](#3-cấp-quyền-trong-tab-navi) ·
  [4. Mi Fitness](#4-thiết-lập-mi-fitness) ·
  [5. Cài app bản đồ lên vòng tay](#5-cài-app-bản-đồ-lên-vòng-tay-một-lần) ·
  [6. Chạy thử](#6-chạy-thử)
- **Phần II — Sử dụng**
  [7. Chia sẻ từ Google Maps](#7-dùng-hằng-ngày-chia-sẻ-từ-google-maps) ·
  [8. Dùng trong tab Navi](#8-dùng-trong-tab-navi) ·
  [9. Màn hình vòng tay](#9-màn-hình-trên-vòng-tay) ·
  [10. Tuỳ chọn](#10-các-tuỳ-chọn) ·
  [11. Xử lý sự cố](#11-xử-lý-sự-cố)
- **Phần III — Nhà phát triển**
  [12. Môi trường](#12-môi-trường) ·
  [13. SDK Xiaomi](#13-sdk-xiaomi-xms-wearable) ·
  [14. Build app vòng tay](#14-build-app-vòng-tay-rpk) ·
  [15. Build APK](#15-build-apk) ·
  [16. Kiểm thử](#16-kiểm-thử) ·
  [17. Bản prod](#17-phát-hành-bản-prod)
- **Phần IV — Luồng dự án**
  [18. Kiến trúc](#18-kiến-trúc-tổng-quan) ·
  [19. Chia sẻ → bắt đầu](#19-luồng-chia-sẻ--bắt-đầu-phiên-bản-đồ) ·
  [20. Đọc lộ trình Google](#20-luồng-đọc-lộ-trình-google-maps) ·
  [21. Vòng lặp khung](#21-luồng-vòng-lặp-khung-ảnh) ·
  [22. Chế độ thông báo](#22-luồng-chế-độ-thông-báo-chỉ-dẫn) ·
  [23. Kiểm tra cài đặt](#23-luồng-kiểm-tra-cài-đặt--kết-nối) ·
  [24. Giao thức](#24-giao-thức-tin-nhắn) ·
  [25. Mã nguồn](#25-cấu-trúc-mã-nguồn) ·
  [26. Quyết định thiết kế](#26-quyết-định-thiết-kế) ·
  [27. Dịch vụ miễn phí](#27-dịch-vụ-miễn-phí-đang-dùng) ·
  [28. Giới hạn](#28-giới-hạn-và-trạng-thái-kiểm-chứng)

---

## Tổng quan

Chức năng có hai chế độ. Có thể dùng một trong hai hoặc cả hai:

| Chế độ | Trên vòng tay | Cần cài lên vòng tay? |
|---|---|---|
| **Thông báo chỉ dẫn** | Thông báo chữ `→ 200 m · Rẽ phải vào Lê Lợi`, rung khi sắp rẽ | Không |
| **Bản đồ trên Mi Band** | Ảnh toàn màn hình: mũi tên rẽ, khoảng cách, bản đồ xoay theo hướng đi, tuyến, điểm dừng, điểm đến, giờ đến | Có: app **NeuroLoop Map** (`.rpk`), cài **một lần** bằng AstroBox |

Vì sao chế độ bản đồ cần cài app lên vòng tay: nếu chỉ có Mi Fitness, Mi Band 9 hiện được thông báo **dạng chữ**
(không hiện ảnh) và mặt đồng hồ là **ảnh tĩnh**. Muốn có bản đồ cập nhật theo vị trí thì vòng tay phải chạy một quick app.
Xiaomi không cung cấp cách nào để APK tự cài app lên vòng tay, nên cộng đồng Mi Band 9 thường cài một lần bằng **AstroBox**.

---

# Phần I — Cài đặt (người dùng)

## 1. Chuẩn bị

- Điện thoại Android 7.0 trở lên đã cài **Google Maps** và **Mi Fitness**. Mi Band 9 đã ghép đôi với Mi Fitness.
- Tài khoản Xiaomi đang dùng trong Mi Fitness. Bạn cần nó để lấy *auth key* lúc cài app lên vòng tay.
- **AstroBox**: công cụ mã nguồn mở của AstralSightStudios cho thiết bị Xiaomi Vela, chạy trên Android, Windows và macOS.
  Chỉ cần dùng một lần để cài app lên vòng tay.
- File APK NeuroLoop. Bản dev có tên gói `com.neuroloop.neuroloop.dev`, bản prod là `com.neuroloop.neuroloop`.
  File `.rpk` cho vòng tay đã **đóng gói sẵn trong APK**.

## 2. Cài APK

Cách 1: chép APK sang điện thoại rồi mở để cài. Cách 2: cắm cáp, bật *Gỡ lỗi USB*, rồi chạy:

```powershell
flutter install --flavor dev -t lib/main/main_dev.dart
```

Trên điện thoại Xiaomi (HyperOS/MIUI), làm thêm hai việc cho cả **NeuroLoop** và **Mi Fitness**:
- bật **Tự khởi động**;
- đặt **Tiết kiệm pin → Không giới hạn**.

Nếu không, hệ thống có thể tắt app khi màn hình khoá.

## 3. Cấp quyền trong tab Navi

Mở NeuroLoop, chọn tab **Navi**. Thẻ **Thiết lập** phải có dấu ✓ ở cả ba dòng:

| Quyền | Để làm gì | Cách cấp |
|---|---|---|
| Truy cập thông báo | Đọc chỉ dẫn rẽ của Google Maps | Bấm **Cấp quyền**, bật NeuroLoop |
| Gửi thông báo | Chế độ thông báo chỉ dẫn, thông báo khi đang chạy bản đồ | Bấm **Cho phép** |
| Google Maps | Mở dẫn đường | Cài Google Maps |

Quyền **Vị trí** được hỏi ở lần đầu bạn bật bản đồ trên Mi Band. Hãy chọn *Khi dùng ứng dụng* và *Vị trí chính xác*.

## 4. Thiết lập Mi Fitness

1. Vào **Mi Fitness → Thiết bị → Thông báo ứng dụng**, bật **NeuroLoop**.
2. Nên **tắt Google Maps** trong danh sách đó, nếu không vòng tay sẽ rung hai lần ở mỗi chỗ rẽ.
3. Nếu có tuỳ chọn *chỉ nhận thông báo khi màn hình khoá*, hãy tắt nó.
4. Trong tab Navi, bấm **Gửi thử lên Mi Band**. Vòng tay rung và hiện `→ 200 m · Rẽ phải vào Lê Lợi (thử)` là được.

Đến đây **chế độ thông báo chỉ dẫn** đã dùng được.

## 5. Cài app bản đồ lên vòng tay (một lần)

Làm theo thẻ **App bản đồ trên Mi Band** trong tab Navi:

1. **Cài AstroBox** trên điện thoại này hoặc trên máy tính.
2. **Lấy auth key và kết nối vòng tay trong AstroBox.**
   - Đăng nhập **đúng tài khoản Xiaomi** đang dùng ở Mi Fitness. AstroBox sẽ tự lấy auth key.
   - Kết nối Mi Band 9. Nếu AstroBox không thấy vòng tay, hãy **đóng Mi Fitness**, rồi cấp cho AstroBox quyền
     *Vị trí chính xác* và *Thiết bị lân cận*.
   - Một số tài khoản ngoài Trung Quốc bị lỗi ở bước lấy key. Khi đó cộng đồng thường lấy key bằng công cụ riêng
     (`huami-token`, *KlikBand Auth Key*, hoặc app *Notify for Mi Band*) rồi nhập tay vào AstroBox.
3. **Đưa file `.rpk` cho AstroBox.** Trong thẻ, bấm:
   - **Lưu file**: lưu vào `Download/NeuroLoop/<tên gói>.neuroloop-map.rpk`, để AstroBox trên điện thoại chọn được; hoặc
   - **Chia sẻ**: gửi thẳng sang AstroBox, hoặc qua Drive/Telegram sang máy tính.

   Sau đó cài file này trong AstroBox.
4. **Mở lại Mi Fitness** cho vòng tay kết nối lại, quay về tab Navi và bấm **Kiểm tra**.
   Khi thẻ hiện **"Đã cài và đã kết nối vòng tay"** là xong.

> Auth key chỉ dùng khi cài hoặc cập nhật app trên vòng tay. Bản đồ hằng ngày được gửi qua Mi Fitness.
> Nếu bạn **huỷ ghép đôi rồi ghép lại** vòng tay trong Mi Fitness, key sẽ đổi: lấy lại trong AstroBox khi cần cài lại.

## 6. Chạy thử

1. Trong tab Navi, gõ một điểm đến gần, ví dụ một quán cà phê, rồi bấm **Bản đồ trên Mi Band**.
2. Thẻ **Bản đồ trên Mi Band** lần lượt hiện *Đang đọc lộ trình…*, *Đang chờ GPS…*, rồi *Đang dẫn đường*.
   Thẻ có ảnh xem trước giống hệt màn hình vòng tay.
3. App **NeuroLoop Map** trên vòng tay tự mở và hiện bản đồ. Số "Khung đã gửi" trong thẻ tăng dần.

---

# Phần II — Sử dụng

## 7. Dùng hằng ngày: chia sẻ từ Google Maps

1. Trong Google Maps, tạo lộ trình như bình thường. Có thể **thêm điểm dừng**, **kéo tuyến**, chọn **phương tiện**.
2. Bấm **Chia sẻ → "Dẫn đường Mi Band"**.
3. NeuroLoop tự làm ba việc:
   - lưu lộ trình vào lịch sử;
   - bật **bản đồ trên Mi Band theo đúng lộ trình đó**;
   - mở Google Maps để dẫn đường.
4. Cứ đi theo Google Maps. Vòng tay hiện bản đồ và chữ chỉ dẫn lấy từ Google Maps, rung trước mỗi chỗ rẽ.
5. Đến nơi thì vòng tay rung dài, phiên tự dừng sau khoảng 25 giây. Muốn dừng sớm, bấm **Dừng** trong tab
   hoặc trên thông báo "Bản đồ trên Mi Band".

Bản đồ đi theo lộ trình Google Maps như thế nào: app đọc **mọi điểm** trong link chia sẻ (điểm xuất phát, các điểm dừng,
các chỗ bạn kéo tuyến, điểm đến) và **phương tiện**, rồi vẽ tuyến đi qua đúng các điểm đó theo thứ tự.
Thẻ bản đồ ghi rõ nguồn: *"Theo lộ trình Google Maps · N điểm"*. Chi tiết ở [mục 20](#20-luồng-đọc-lộ-trình-google-maps).

## 8. Dùng trong tab Navi

| Thẻ | Dùng để |
|---|---|
| **Thiết lập** | Xem và cấp quyền, mở Mi Fitness |
| **Đang dẫn đường** | Chỉ dẫn hiện tại đọc từ Google Maps, số lần đã gửi lên vòng tay |
| **Bắt đầu dẫn đường** | Gõ điểm đến, chọn phương tiện (xe máy / ô tô / đi bộ / xe đạp), rồi bấm **Dẫn đường** (chỉ mở Google Maps) hoặc **Bản đồ trên Mi Band** |
| **App bản đồ trên Mi Band** | Cài một lần bằng AstroBox (Lưu file / Chia sẻ / Kiểm tra), mở app trên vòng tay |
| **Bản đồ trên Mi Band** | Trạng thái phiên, ảnh xem trước, nguồn tuyến, số khung và kích thước, nút **Dừng**, các tuỳ chọn |
| **Mi Band** | Chế độ thông báo chỉ dẫn: bật/tắt, kèm giờ đến, gửi thử |
| **Lộ trình đã chia sẻ** | 📍 mở bản đồ trên Mi Band · ▶ chỉ mở Google Maps · 🗑 xoá |

## 9. Màn hình trên vòng tay

```
┌──────────────────┐  192 × 490
│ ↱  200 m          │  mũi tên rẽ (vẽ bằng hình) + khoảng cách tới chỗ rẽ
│ Rẽ phải vào       │  chỉ dẫn, tối đa 2 dòng, tiếng Việt có dấu
│ Lê Lợi            │
├──────────────────┤
│   ░░ bản đồ ░░    │  nền tối, xoay theo hướng đi (hướng đi luôn hướng lên trên)
│   ━━ tuyến xanh   │  2 km tuyến phía trước
│   ● ● ●           │  vàng = điểm dừng · đỏ = điểm đến · trắng = chỗ rẽ kế tiếp
│        ▲          │  vị trí của bạn (mũi tên cam)
├──────────────────┤
│ 3,4 km · 10:35    │  quãng đường còn lại · giờ đến dự kiến
└──────────────────┘
```

- **Rung:** rung ngắn khi sang bước mới và khi còn 500, 200, 100 m; rung dài khi còn 50 m và khi đến nơi.
- **Zoom tự động:** mức 17 khi đi bộ, 16 khi đi trong phố, 15 khi chạy nhanh hơn khoảng 58 km/h.
- Màn hình vòng tay được **giữ sáng** khi app bản đồ đang mở.
- Khi bản đồ đang chạy, app **tạm dừng chế độ thông báo chỉ dẫn** để vòng tay không rung hai lần.

## 10. Các tuỳ chọn

| Tuỳ chọn | Mặc định | Ý nghĩa |
|---|---|---|
| Nền bản đồ đường phố | Bật | Tắt thì chỉ còn tuyến trên nền đen. Khung nhẹ hơn (khoảng 2–4 KB) và gửi nhanh hơn |
| Tự bật khi chia sẻ từ Google Maps | Bật | Chia sẻ lộ trình là tự bật bản đồ trên Mi Band |
| Mở kèm Google Maps | Bật | Mở Google Maps để lấy chữ chỉ dẫn chính xác hơn |
| Gửi chỉ dẫn lên Mi Band | Bật | Chế độ thông báo chỉ dẫn |
| Kèm thời gian đến (ETA) | Tắt | Thêm giờ đến vào thông báo chỉ dẫn |
| Phương tiện | Xe máy | Phương tiện khi link không ghi rõ. Xe máy tính tuyến như ô tô |

## 11. Xử lý sự cố

| Triệu chứng | Cách xử lý |
|---|---|
| Thẻ báo **"Thiếu SDK Xiaomi"** | APK được build khi chưa có SDK. Nhà phát triển cần build lại (mục 13) |
| Thẻ báo **"APK này chưa kèm file .rpk"** | Nhà phát triển cần build app vòng tay trước khi build APK (mục 14–15) |
| **"Chưa cài app NeuroLoop trên vòng tay"** | Cài lại bằng AstroBox (mục 5). File phải đúng bản dev hoặc prod với APK |
| **"Chưa được Mi Fitness cấp quyền"** | Mở Mi Fitness, đồng ý hộp thoại cấp quyền cho NeuroLoop |
| **"Không thấy vòng tay"** | Mở Mi Fitness, chờ vòng tay kết nối, rồi bấm **Kiểm tra** |
| Vòng tay chỉ hiện "Đang chờ điện thoại…" | Chữ ký `.rpk` khác APK. Cài lại đúng file lấy từ chính APK đang dùng (nút **Lưu file**) |
| AstroBox không thấy vòng tay | Đóng Mi Fitness, cấp quyền *Vị trí chính xác* và *Thiết bị lân cận* cho AstroBox |
| AstroBox không lấy được auth key | Lấy key bằng `huami-token`, KlikBand Auth Key hoặc *Notify for Mi Band*, rồi nhập tay |
| Bản đồ dừng khi khoá màn hình | Bật *Tự khởi động* và đặt pin *Không giới hạn* cho NeuroLoop và Mi Fitness |
| Khung cập nhật chậm | Tắt *Nền bản đồ đường phố*, để điện thoại gần vòng tay hơn |
| **"Không tìm được toạ độ"** | Chia sẻ lại thẳng từ Google Maps (địa điểm hoặc lộ trình), đừng gõ tên quá chung chung |
| Vòng tay rung hai lần mỗi chỗ rẽ | Tắt Google Maps trong *Mi Fitness → Thông báo ứng dụng* |
| Không bắt được GPS | Ra chỗ thoáng, bật Vị trí chính xác, thử lại (app chờ tối đa 90 giây) |

---

# Phần III — Nhà phát triển

## 12. Môi trường

| Công cụ | Ghi chú |
|---|---|
| Flutter SDK | Dự án Flutter + Kotlin. Không có `lib/main.dart`, entry là `lib/main/main_dev.dart` / `main_prod.dart` |
| JDK + Android SDK | Kotlin 1.8.22, AGP 8.2.2, Compose compiler 1.4.8, BOM 2023.06.01, minSdk 24, target/compile 36 |
| Node.js ≥ 20 | Build app vòng tay bằng `aiot-toolkit` 2.0.5 |
| `keytool` + `openssl` | Xuất chứng chỉ ký sang PEM. `openssl` có sẵn trong Git for Windows |

## 13. SDK Xiaomi (xms-wearable)

SDK `xms-wearable-lib_1.4_release.aar` của Xiaomi **không được phân phối lại**, nên repo không chứa file này.

1. Tải gói demo interconnect chính thức của Xiaomi Vela:
   `https://cdn.cnbj3-fusion.fds.api.mi-img.com/quickapp-vela/interconnect_dev_test_demo.zip` (khoảng 7 MB).
   Theo dự án MiNavigateRing, SHA256 của zip là `8e3d74ee…a95ca7`, của aar là `9c40fd1c…6bc195`.
2. Lấy `interconnect_dev_test_demo/libs/xms-wearable-lib_1.4_release.aar` trong zip, đặt vào
   **`app/android/app/libs/`**. Thư mục này đã được gitignore.
3. Build lại APK. Gradle tự chọn mã nguồn:
   - có file aar thì dùng `src/xms/kotlin/.../BandLinkFactory.kt` (kết nối thật);
   - không có thì dùng `src/noxms/kotlin/.../BandLinkFactory.kt` (giả lập). App vẫn chạy, vẫn có ảnh xem trước,
     nhưng báo "Thiếu SDK Xiaomi".

## 14. Build app vòng tay (`.rpk`)

```powershell
cd app/band-app
npm install
npm run build                                        # gói dev:  com.neuroloop.neuroloop.dev
npm run build -- --package com.neuroloop.neuroloop   # gói prod: com.neuroloop.neuroloop
```

Script `scripts/build.js` làm bốn việc:
1. Ghi tên gói vào `src/manifest.json`.
2. Nếu chưa có chứng chỉ, **xuất từ keystore đang ký APK** sang `sign/debug` và `sign/release` theo định dạng PEM.
   Thư mục `sign/` đã được gitignore. Lệnh dùng: `keytool -importkeystore` → `openssl pkcs12 -nodes` → `openssl x509`.
   Mặc định lấy `~/.android/debug.keystore` (alias `androiddebugkey`, mật khẩu `android`).
3. Tạo icon `src/logo.png`.
4. Chạy `aiot build`. Kết quả nằm ở `dist/<gói>.debug.1.0.0.rpk`.

**Quy tắc bắt buộc:** app vòng tay và APK phải **cùng tên gói** và **cùng chứng chỉ ký**. Nếu sai một trong hai,
Mi Fitness không chuyển tin nhắn giữa chúng.

## 15. Build APK

```powershell
cd app
flutter build apk --flavor dev --debug -t lib/main/main_dev.dart
```

Trước mỗi lần build, Gradle chạy task `copyBandRpkDev` / `copyBandRpkProd`. Task này chép `.rpk` có đúng tên gói
từ `band-app/dist/` vào thư mục build của module (`app/build/app/generated/bandRpk/<flavor>/band/neuroloop-map.rpk`),
nên file nằm trong APK ở
`assets/band/neuroloop-map.rpk`. Thứ tự build: **build `.rpk` trước, APK sau.**

Khi gọi Gradle trực tiếp, luôn truyền entry point:
`./gradlew ... -Ptarget=lib/main/main_dev.dart`.

## 16. Kiểm thử

```powershell
cd app/android
./gradlew :app:testDevDebugUnitTest -Ptarget=lib/main/main_dev.dart
```

| Bộ test | Nội dung |
|---|---|
| `MapsNotificationParserTest` (6) | Đọc thông báo Google Maps tiếng Việt và tiếng Anh: khoảng cách, hướng rẽ, ETA, "15 min" không bị hiểu là mét |
| `MapLogicTest` (8) | Kết quả OSRM (kể cả nhiều chặng); bám tuyến và lệch tuyến; toạ độ, điểm dừng và phương tiện trong link Google Maps; PNG 4-bit hợp lệ và < 4 KB; định dạng khoảng cách |

Các phần **phải thử trên thiết bị thật**: kết nối Mi Fitness, hiển thị ảnh trên vòng tay, tốc độ gửi khung,
thông báo Google Maps trên từng phiên bản.

## 17. Phát hành bản prod

1. Tạo keystore release riêng. Hiện cả `debug` lẫn `release` đều ký bằng `signingConfigs.debug`.
2. Build `.rpk` prod bằng **đúng keystore đó**:
   ```powershell
   npm run build -- --package com.neuroloop.neuroloop --keystore <đường dẫn> --alias <alias> --storepass <mật khẩu> --resign
   ```
3. Build APK prod. Người dùng cài lại `.rpk` mới lấy từ APK prod.

> Đổi keystore nghĩa là đổi chữ ký. App cũ trên vòng tay sẽ không nói chuyện được với APK mới, phải cài lại `.rpk`.

---

# Phần IV — Luồng dự án

## 18. Kiến trúc tổng quan

```mermaid
flowchart LR
  subgraph Phone["Điện thoại (APK NeuroLoop)"]
    TAB["Tab Navi (Flutter)<br/>AndroidView → ComposeView"]
    SA[ShareToNavigationActivity]
    NL[MapsNotificationListener]
    REPO[NavigationRepository]
    SVC["MapNavigationService<br/>(foreground, location)"]
    DR[DestinationResolver]
    RT[RouteTracker]
    RENDER["BandFrameRenderer<br/>+ IndexedPng"]
    TC[TileCache]
    LINK["BandLink<br/>(SDK xms-wearable)"]
    BN[BandNotifier]
  end
  GM[Google Maps] -- "Chia sẻ (link)" --> SA
  GM -- "thông báo dẫn đường" --> NL
  NL --> REPO
  REPO -- "chế độ thông báo" --> BN
  REPO -- "chữ chỉ dẫn" --> SVC
  SA --> SVC
  TAB --> SVC
  SVC --> DR
  DR -- "redirect / Nominatim" --> NET1[(Internet)]
  SVC -- "các điểm" --> OSRM[(OSRM FOSSGIS)]
  GPS[GPS] --> SVC
  SVC --> RT
  SVC --> RENDER
  TC -- "ô nền" --> RENDER
  TC --> CARTO[(CARTO tiles)]
  RENDER -- "PNG chia khúc" --> LINK
  BN -- "thông báo" --> MF
  LINK <--> MF[Mi Fitness]
  MF <-- Bluetooth --> BAND["Mi Band 9<br/>NeuroLoop Map (.rpk)"]
```

Bố trí ba tầng:
- **Flutter** chỉ giữ thanh tab. Tab Navi là `AndroidView` có `viewType` là `neuroloop/navigation_view`.
  `MainActivity` đăng ký `NavigationPlatformViewFactory`, factory này trả về một `ComposeView`.
- **Kotlin** làm hết phần còn lại: giao diện Compose, đọc thông báo, dịch vụ nền, vẽ ảnh, kết nối Mi Fitness.
- **Quick app Vela** trên vòng tay chỉ ghép các khúc ảnh, ghi file, hiển thị, rung và gửi xác nhận.

## 19. Luồng: chia sẻ → bắt đầu phiên bản đồ

```mermaid
sequenceDiagram
  actor U as Người dùng
  participant GM as Google Maps
  participant SA as ShareToNavigationActivity
  participant SVC as MapNavigationService
  participant LINK as BandLink (Mi Fitness)
  participant B as Mi Band (NeuroLoop Map)
  U->>GM: Chia sẻ lộ trình → "Dẫn đường Mi Band"
  GM->>SA: Intent SEND (text/plain: tên, địa chỉ, link)
  SA->>SA: MapsShareParser.parse → SharedRoute, lưu lịch sử
  SA->>SVC: start (nếu bật "Tự bật khi chia sẻ" và có quyền vị trí)
  SA->>GM: google.navigation:q=… hoặc mở lại link lộ trình
  SVC->>LINK: connect → tìm vòng tay → quyền → isWearAppInstalled
  LINK-->>SVC: READY
  SVC->>LINK: launchWearApp("pages/index")
  LINK->>B: mở app
  B-->>SVC: {"t":"hi"}
  SVC->>SVC: đọc lộ trình (mục 20) → chờ GPS → OSRM
  loop mỗi 0,4 s
    SVC->>SVC: tick (mục 21)
  end
```

Khi bắt đầu từ trong tab Navi (nút 📍 hoặc **Bản đồ trên Mi Band**), luồng giống hệt trên. Chỉ khác là nút gọi thẳng
`MapNavigationService.start(...)`, sau đó mở Google Maps nếu bật "Mở kèm Google Maps".

## 20. Luồng: đọc lộ trình Google Maps

`DestinationResolver.resolveRoute(sharedRoute)` chạy trên luồng IO:

1. **Link rút gọn** `maps.app.goo.gl/...`: đọc header `Location` qua tối đa 6 lần redirect, không tự động
   đi theo redirect, để lấy link đầy đủ. Gặp trang đồng ý cookie thì đọc tham số `continue=`.
2. **Link lộ trình** `/maps/dir/.../data=...`:
   - Lấy mọi cặp `!1d<kinh độ>!2d<vĩ độ>` theo thứ tự. Đó là điểm xuất phát (nếu cố định), các điểm dừng,
     các chỗ kéo tuyến và điểm đến (luôn là điểm cuối). "Vị trí của bạn" không có toạ độ, nên app dùng GPS thay.
   - Phương tiện `!3eN`: `1` là xe đạp, `2` là đi bộ. Mã khác dùng lựa chọn trong app.
3. **Link địa điểm**: lấy `!3d<vĩ độ>!4d<kinh độ>`, sau đó thử `q=`/`daddr=` dạng `lat,lng`, cuối cùng là `@lat,lng`.
4. **Không có toạ độ** (ví dụ người dùng gõ tên): tìm bằng Nominatim, `accept-language=vi`.

Sau đó dịch vụ dùng các điểm này như sau:
- `stops` là mọi điểm trừ điểm cuối, `destination` là điểm cuối.
- Lúc bắt đầu, bỏ các điểm cách vị trí hiện tại dưới **150 m** (thường là điểm xuất phát).
- Gọi OSRM với danh sách `[GPS, ...stops, destination]`. Với các chặng giữa, bước `arrive` đổi thành
  "Qua điểm dừng N", và bước `depart` thừa bị bỏ.
- Trong lúc đi, điểm dừng nào cách bạn dưới **60 m** được coi là đã qua và bị bỏ.
  Khi tính lại tuyến, app chỉ đi qua các điểm còn lại.

> **Giới hạn:** Google không cho lấy miễn phí đường vẽ (polyline) của tuyến. Đường xanh trên vòng tay do OSRM vẽ,
> **đi qua đúng các điểm của lộ trình Google**. Giữa hai điểm, OSRM có thể chọn đường hơi khác Google.
> Thêm điểm dừng hoặc kéo tuyến trong Google Maps sẽ giúp hai tuyến khớp hơn.

## 21. Luồng: vòng lặp khung ảnh

`MapNavigationService.tick()` chạy mỗi 0,4 giây:

```mermaid
flowchart TD
  A["Vị trí GPS mới nhất"] --> B["Bỏ điểm dừng đã qua (dưới 60 m)"]
  B --> C["RouteTracker.update: chiếu lên tuyến"]
  C --> D{"Lệch quá max(40 m, 1,5 × độ chính xác)<br/>3 lần liên tiếp?"}
  D -- "có, và ≥ 15 s từ lần tính trước" --> E["Gọi OSRM tính lại từ vị trí hiện tại"] --> Z["Hết lượt"]
  D -- "không" --> F["Hướng bản đồ: hướng GPS nếu nhanh hơn 1,5 m/s,<br/>không thì hướng của tuyến"]
  F --> G{"Google Maps có chỉ dẫn<br/>trong 8 s gần nhất?"}
  G -- "có" --> H["Mũi tên, khoảng cách, chữ của Google"]
  G -- "không" --> I["Bước kế tiếp của OSRM"]
  H --> J["Có cần rung? Bước mới hoặc qua mốc 500/200/100/50 m"]
  I --> J
  J --> K{"Cần khung mới?<br/>có thay đổi hoặc quá 10 s,<br/>≥ 1,5 s từ khung trước,<br/>không còn chờ ack (tối đa 8 s)"}
  K -- "không" --> Z
  K -- "có" --> L["Tải ô nền còn thiếu (luồng IO)"]
  L --> M["Vẽ khung 192×490 → PNG 4-bit 16 màu"]
  M --> N["Ảnh xem trước trong tab"]
  N --> O["Base64 → khúc 2400 ký tự → gửi lần lượt"]
  O --> P["Chờ ack của vòng tay"]
```

Chi tiết:
- **Ảnh**:
  - Phần tuyến vẽ là 2 km phía trước.
  - Bản đồ xoay ngược hướng đi, vị trí cố định ở toạ độ (96, 400).
  - Nền là ô CARTO `dark_nolabels`, tăng sáng 2,6 lần.
  - Ảnh được lượng tử hoá về 16 màu (12 mức xám và 4 màu nhấn), nén zlib mức cao nhất.
- **Kích thước**: có nền bản đồ thì vài KB đến khoảng 15 KB, tức 2–8 khúc. Không có nền thì khoảng 2–4 KB, tức 1–2 khúc.
- **Đến nơi** (còn dưới 25 m): khung "Đến nơi" và rung dài. Sau 25 giây dịch vụ tự dừng và gửi `{"t":"end"}`.
- **Phía vòng tay**:
  - Ghép đủ `n` khúc, giải mã base64, ghi `internal://files/nl_map_<id>.png`. Mỗi khung một tên mới để tránh cache.
  - Hiển thị ảnh, gửi ack, rồi xoá file cũ.
  - Nếu ghi file lỗi thì hiển thị bằng data URI.

## 22. Luồng: chế độ thông báo chỉ dẫn

```mermaid
sequenceDiagram
  participant GM as Google Maps
  participant NL as MapsNotificationListener
  participant P as MapsNotificationParser
  participant R as NavigationRepository
  participant BN as BandNotifier
  participant MF as Mi Fitness → Mi Band
  GM->>NL: onNotificationPosted (category navigation / ongoing)
  NL->>P: title, text, subText, bigText
  P-->>NL: NavInstruction (hướng, khoảng cách, chữ, ETA)
  NL->>NL: chữ không nói hướng → IconDirectionGuesser (icon)
  NL->>R: onMapsInstruction
  R->>R: đang chạy bản đồ? → bỏ qua (tránh rung đôi)
  R->>R: chống spam: bước mới hoặc qua mốc 500/200/100/50 m
  R->>BN: showInstruction → thông báo "→ 200 m" / "Rẽ phải vào …"
  BN->>MF: Mi Fitness chuyển thông báo lên vòng tay
  GM->>NL: onNotificationRemoved → "Kết thúc"
```

Chỉ dẫn mới nhất cũng được `MapNavigationService` dùng làm chữ trên ảnh bản đồ.

## 23. Luồng: kiểm tra cài đặt / kết nối

`BandLinkMonitor.check()` chạy mỗi lần tab Navi được mở lại, hoặc khi bạn bấm **Kiểm tra**. Hàm này bỏ qua khi
dịch vụ bản đồ đang giữ kết nối.

```
connect → getConnectedNodes ──(không có)──► NO_DEVICE
            │
            ▼
        checkPermission(DEVICE_MANAGER) ──(chưa)──► requestPermission ──(từ chối)──► NEED_PERMISSION
            │
            ▼
        isWearAppInstalled ──(false)──► APP_NOT_INSTALLED
            │
            ▼
        addListener → READY  ("Đã cài và đã kết nối vòng tay")
```

Không có SDK thì trạng thái là `SDK_MISSING`.

## 24. Giao thức tin nhắn

Tin nhắn là JSON dạng chuỗi UTF-8. Mỗi tin không quá khoảng 2,5 KB, dưới giới hạn khoảng 4 KB của Mi Fitness.

| Chiều | Tin | Ý nghĩa |
|---|---|---|
| ĐT → VT | `{"t":"f","id":7,"n":4,"i":0,"b":"<base64>"}` | Khúc `i` trên `n` của ảnh PNG, khung số `id` |
| ĐT → VT | `{"t":"buzz","m":"short"\|"long"}` | Rung |
| ĐT → VT | `{"t":"msg","s":"Đang chờ GPS…"}` | Chữ trạng thái khi chưa có ảnh |
| ĐT → VT | `{"t":"end"}` | Kết thúc phiên |
| VT → ĐT | `{"t":"hi"}` | App vòng tay vừa mở hoặc hiện lại, điện thoại gửi lại khung đầy đủ |
| VT → ĐT | `{"t":"ack","id":7,"ok":true}` | Đã hiển thị khung, điện thoại được gửi khung tiếp theo |

Phía điện thoại xử lý ở `BandProtocol.kt`, phía vòng tay ở `band-app/src/pages/index/index.ux`.

## 25. Cấu trúc mã nguồn

```
app/
├─ lib/
│  ├─ core/router/app_router.dart, app_routes.dart    nhánh /navigation (tab thứ 5)
│  ├─ main/app/app_shell.dart                         nút tab "Navi"
│  └─ features/navigation/presentation/navigation_view.dart   AndroidView "neuroloop/navigation_view"
├─ android/app/
│  ├─ build.gradle             Compose, chọn src/xms hoặc src/noxms, chép .rpk vào assets
│  ├─ libs/                    (tự đặt) xms-wearable-lib_1.4_release.aar
│  └─ src/
│     ├─ main/AndroidManifest.xml    quyền, Share activity, NotificationListener,
│     │                              MapNavigationService (location), BandFileProvider, <queries>
│     ├─ main/res/xml/navigation_file_paths.xml
│     ├─ main/kotlin/com/neuroloop/neuroloop/
│     │  ├─ MainActivity.kt          đăng ký platform view
│     │  └─ navigation/
│     │     ├─ NavModels.kt                    Maneuver, TravelMode, NavInstruction, SharedRoute
│     │     ├─ MapsNotificationListener.kt     đọc thông báo Google Maps
│     │     ├─ MapsNotificationParser.kt       tách chỉ dẫn (VI + EN)
│     │     ├─ IconDirectionGuesser.kt         đoán hướng từ icon
│     │     ├─ NavigationRepository.kt         trạng thái + cài đặt + lịch sử, chế độ thông báo
│     │     ├─ BandNotifier.kt                 thông báo gửi lên vòng tay
│     │     ├─ ShareToNavigationActivity.kt    nhận "Chia sẻ"
│     │     ├─ MapsShareParser.kt              tách tên / địa chỉ / link
│     │     ├─ GoogleMapsLauncher.kt           mở Google Maps
│     │     ├─ NavigationPermissions.kt        quyền, mở Mi Fitness
│     │     ├─ NavigationPlatformView.kt       ComposeView ↔ Flutter
│     │     ├─ ui/NavigationScreen.kt          màn hình chính
│     │     ├─ ui/BandAppSetupCard.kt          cài app vòng tay bằng AstroBox
│     │     ├─ ui/BandMapCard.kt               phiên bản đồ + xem trước
│     │     ├─ ui/NavigationTheme.kt
│     │     └─ map/
│     │        ├─ MapNavigationService.kt      dịch vụ nền: GPS → tuyến → khung → gửi
│     │        ├─ MapSessionRepository.kt      trạng thái phiên cho giao diện
│     │        ├─ DestinationResolver.kt       link Google Maps → các điểm + phương tiện
│     │        ├─ Route.kt                     OsrmClient + Route/RouteStep
│     │        ├─ RouteTracker.kt              bám tuyến, bước kế tiếp, lệch tuyến
│     │        ├─ Geo.kt                       khoảng cách, hướng, Web Mercator
│     │        ├─ TileCache.kt                 ô CARTO + cache đĩa
│     │        ├─ BandFrameRenderer.kt         vẽ khung 192×490
│     │        ├─ IndexedPng.kt                PNG 4-bit 16 màu
│     │        ├─ BandProtocol.kt              giao thức JSON
│     │        ├─ BandLink.kt                  interface + BandLinkState
│     │        └─ BandAppPackage.kt            .rpk trong assets: lưu / chia sẻ; BandLinkMonitor
│     ├─ xms/kotlin/…/map/BandLinkFactory.kt   kết nối thật (SDK Xiaomi)
│     ├─ noxms/kotlin/…/map/BandLinkFactory.kt giả lập khi thiếu SDK
│     └─ test/kotlin/…                         MapsNotificationParserTest, MapLogicTest
└─ band-app/                                   quick app Vela cho Mi Band 9
   ├─ package.json                             aiot-toolkit 2.0.5
   ├─ scripts/build.js                         tên gói, xuất chứng chỉ, icon, aiot build
   └─ src/
      ├─ manifest.json                         interconnect, file, vibrator, brightness; designWidth 192
      ├─ app.ux
      ├─ common/base64.js
      └─ pages/index/index.ux                  ghép khúc → file → <image>, rung, ack
```

## 26. Quyết định thiết kế

| Quyết định | Lý do |
|---|---|
| Điện thoại vẽ ảnh, vòng tay chỉ hiển thị | Runtime Vela không có `<canvas>` và không có CSS `transform`, nên vòng tay không tự vẽ hay xoay được |
| PNG 4-bit 16 màu | Ảnh 192×490 chỉ còn vài KB, gửi nhanh qua Mi Fitness, màn AMOLED vẫn rõ |
| Chữ tiếng Việt vẽ trên điện thoại | Luôn đúng dấu, không phụ thuộc font của vòng tay |
| Mũi tên rẽ vẽ bằng Path | Không phụ thuộc font hay emoji |
| Gửi theo ack, không theo nhịp cố định | Không dồn tin khi Bluetooth chậm, vòng tay luôn hiện khung mới nhất |
| Tuyến OSRM đi qua các điểm của link Google | Bám lộ trình Google mà không cần API trả phí |
| Ưu tiên chữ chỉ dẫn của Google Maps | Tên đường và chỉ dẫn chính xác hơn OSRM |
| Tắt chế độ thông báo khi bản đồ đang chạy | Tránh rung đôi |
| `src/xms` và `src/noxms` | Repo build được khi không có SDK độc quyền, có SDK thì tự dùng bản thật |
| Đóng gói `.rpk` trong APK, cài bằng AstroBox | SDK Xiaomi không có lệnh cài app. AstroBox là cách cộng đồng dùng phổ biến nhất |
| Kotlin + Compose trong tab Flutter | Theo yêu cầu viết bằng Kotlin, vẫn giữ thanh tab Flutter sẵn có |

## 27. Dịch vụ miễn phí đang dùng

| Dịch vụ | Dùng cho | Lưu ý |
|---|---|---|
| OSRM của FOSSGIS (`routing.openstreetmap.de`) | Tính tuyến (car/bike/foot) | Dùng hợp lý: chỉ gọi lúc bắt đầu và khi lệch tuyến, cách nhau ≥ 15 giây |
| Nominatim (`nominatim.openstreetmap.org`) | Tìm toạ độ theo tên (dự phòng) | ≤ 1 yêu cầu/giây, có User-Agent riêng |
| CARTO `dark_nolabels` | Nền bản đồ | Miễn phí cho dùng cá nhân, phi thương mại. Cache 14 ngày, ≤ 60 MB. Ghi công © OpenStreetMap © CARTO trên ảnh |
| Google Maps | Link chia sẻ, chữ chỉ dẫn | Chỉ đọc link và thông báo trên máy, không gọi API của Google |
| SDK xms-wearable 1.4 (Xiaomi) | Kênh điện thoại ↔ vòng tay qua Mi Fitness | Không phân phối lại. Mỗi nhà phát triển tự tải |

Nếu phát hành thương mại: cần xem lại điều khoản của CARTO và FOSSGIS, hoặc tự dựng máy chủ OSRM và ô bản đồ.

## 28. Giới hạn và trạng thái kiểm chứng

**Đã kiểm chứng trên máy tính:**
- 14/14 unit test qua;
- build APK dev, trong đó có `assets/band/neuroloop-map.rpk`;
- build `.rpk` bằng aiot-toolkit 2.0.5, ký bằng chứng chỉ keystore debug.

**Chưa kiểm chứng trên thiết bị thật:**
- Kết nối qua Mi Fitness. Kênh interconnect có thể cần Xiaomi cấp phép, tuỳ phiên bản Mi Fitness.
- Hiển thị ảnh từ `internal://files` trên Mi Band 9, giữ sáng màn hình, tốc độ gửi khung thực tế.
- Định dạng thông báo Google Maps trên từng phiên bản.
- Đoạn gọi SDK Xiaomi viết theo đúng chữ ký hàm trong dự án MiNavigateRing (MIT). Nó chỉ được biên dịch khi đã
  có file `.aar`.

**Giới hạn đã biết:**
- Tuyến trên vòng tay do OSRM vẽ qua các điểm của lộ trình Google, không phải polyline gốc của Google.
- Xe máy tính tuyến như ô tô, vì OSRM không có hồ sơ xe máy.
- Cài app lên vòng tay cần làm một lần bằng công cụ cộng đồng (AstroBox). Không có cách chính thức nào để APK tự cài.
- Auth key đổi khi ghép đôi lại vòng tay.

---

## Tham khảo

- Xiaomi Vela JS: [component](https://iot.mi.com/vela/quickapp/zh/components/) ·
  [interconnect](https://iot.mi.com/vela/quickapp/zh/features/network/interconnect.html) ·
  [file](https://iot.mi.com/vela/quickapp/zh/features/data/file.html) ·
  [vibrator](https://iot.mi.com/vela/quickapp/zh/features/system/vibrator.html) ·
  [brightness](https://iot.mi.com/vela/quickapp/zh/features/system/brightness.html)
- [MiNavigateRing](https://github.com/XYkadicloud/MiNavigateRing) (MIT): cách dùng SDK xms-wearable, build và ký `.rpk`
- [band-map](https://github.com/tranvanhung2609/band-map): ý tưởng gửi ảnh bản đồ lên vòng tay
- [maps4miband #2](https://github.com/ninhhaidang/maps4miband/issues/2): lấy AuthKey, cài `.rpk` bằng AstroBox (tiếng Việt)
- [band9-quickapps](https://github.com/tdangeti9/band9-quickapps): cài `.rpk` qua AstroBox
- [huami-token](https://github.com/argrento/huami-token) · [KlikBand Auth Key](https://github.com/ashafizullah/klikband/releases/tag/auth-key):
  lấy auth key
- [Gadgetbridge: thiết bị Xiaomi](https://gadgetbridge.org/gadgets/wearables/xiaomi/)
