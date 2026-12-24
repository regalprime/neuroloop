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
  [5b. AstroBox (cách cũ)](#5b-cách-khác-astrobox--mi-fitness-sdk) ·
  [6. Chạy thử](#6-chạy-thử)
- **Phần II — Sử dụng**
  [7. Chia sẻ từ Google Maps](#7-dùng-hằng-ngày-chia-sẻ-từ-google-maps) ·
  [8. Dùng trong tab Navi](#8-dùng-trong-tab-navi) ·
  [9. Màn hình vòng tay](#9-màn-hình-trên-vòng-tay) ·
  [9b. Tùy chỉnh giao diện](#9b-tùy-chỉnh-giao-diện-vòng-tay-chữ--bản-đồ--hud) ·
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
  [24b. Kết nối thẳng](#24b-kết-nối-thẳng-giao-thức-với-vòng-tay) ·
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
| **Bản đồ trên Mi Band** | Ảnh toàn màn hình: mũi tên rẽ, khoảng cách, bản đồ xoay theo hướng đi, tuyến, điểm dừng, điểm đến, giờ đến | Có: app **NeuroLoop Map** (`.rpk`). **Chính APK tự cài** qua Bluetooth |

Vì sao chế độ bản đồ cần app trên vòng tay: qua Mi Fitness, Mi Band 9 chỉ hiện thông báo **dạng chữ**
(không hiện ảnh), còn mặt đồng hồ là **ảnh tĩnh**. Muốn bản đồ cập nhật theo vị trí thì vòng tay phải chạy một quick app.

Có hai việc khác nhau: **cài** app lên vòng tay (một lần) và **gửi** bản đồ mỗi lần dẫn đường.

| Việc | Cách làm | Mi Fitness |
|---|---|---|
| **Gửi bản đồ** (thử trước) | Qua dịch vụ `XMS_WEARABLE_SERVICE` của Mi Fitness (kênh interconnect chính thức), tự gọi qua Binder nên **không cần file AAR**. **Chỉ chạy với app được Xiaomi duyệt**: đã kiểm chứng trên Mi Fitness 3.60.0i, với NeuroLoop nó trả danh sách vòng tay rỗng | Vẫn chạy bình thường |
| **Cài app lên vòng tay** (một lần) | APK lấy auth key từ log Mi Fitness, tự nối Bluetooth rồi gửi file `.rpk` | Tạm **buộc dừng ~1 phút** trong lúc cài, xong mở lại |
| Gửi bản đồ bằng nối thẳng (**tự bật** khi Mi Fitness không cho) | Đã có auth key mà kênh Mi Fitness báo không thấy vòng tay / từ chối → app nhớ lại và tự chuyển sang nối thẳng | Phải buộc dừng trong lúc dẫn đường |
| Cài bằng AstroBox (cách khác) | Mục 5b | AstroBox cũng cần đóng Mi Fitness |

Vì sao việc cài vẫn phải tạm tắt Mi Fitness: dịch vụ của Mi Fitness không có lệnh cài app cho bên ngoài. Menu Debug
*"Install third app"* chỉ có trong bản Mi Fitness dành cho đối tác của Xiaomi, hoặc khi dùng module Xposed (cần root).
Các app như G Navigation không phải tắt vì app trên đồng hồ của họ được cài từ kho ứng dụng chính thức của Xiaomi.

---

# Phần I — Cài đặt (người dùng)

## 1. Chuẩn bị

- Điện thoại Android 7.0 trở lên đã cài **Google Maps** và **Mi Fitness**. Mi Band 9 đã ghép đôi với Mi Fitness.
  App dùng lại phần ghép đôi Bluetooth này và lấy auth key từ log của Mi Fitness.
- File APK NeuroLoop. Bản dev có tên gói `com.neuroloop.neuroloop.dev`, bản prod là `com.neuroloop.neuroloop`.
  File `.rpk` cho vòng tay đã **đóng gói sẵn trong APK**.
- Không cần AstroBox, máy tính hay SDK nào khác. Chỉ cách cũ ở mục 5b mới cần AstroBox.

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

Mở NeuroLoop, chọn tab **Navi**. Thẻ **Thiết lập lần đầu** liệt kê các bước còn thiếu, mỗi bước có nút làm ngay; xong hết thì thẻ tự ẩn. Xem lại trạng thái quyền ở **⚙ Cài đặt → Quyền & Mi Fitness**:

| Quyền | Để làm gì | Cách cấp |
|---|---|---|
| Truy cập thông báo | Đọc chỉ dẫn rẽ của Google Maps | Bấm **Cấp quyền**, bật NeuroLoop |
| Gửi thông báo | Chế độ thông báo chỉ dẫn, thông báo khi đang chạy bản đồ | Bấm **Cho phép** |
| Google Maps | Mở dẫn đường | Cài Google Maps |

Quyền **Vị trí** là bước 1 của thẻ thiết lập (hoặc được hỏi ở lần đầu bạn bắt đầu). Hãy chọn *Khi dùng ứng dụng* và *Vị trí chính xác*.

## 4. Thiết lập Mi Fitness

1. Vào **Mi Fitness → Thiết bị → Thông báo ứng dụng**, bật **NeuroLoop**.
2. Nên **tắt Google Maps** trong danh sách đó, nếu không vòng tay sẽ rung hai lần ở mỗi chỗ rẽ.
3. Nếu có tuỳ chọn *chỉ nhận thông báo khi màn hình khoá*, hãy tắt nó.
4. Trong tab Navi, vào **⚙ Cài đặt → Thông báo rẽ**, bấm **Gửi thử lên Mi Band**. Vòng tay rung và hiện `→ 200 m · Rẽ phải vào Lê Lợi (thử)` là được.

Đến đây **chế độ thông báo chỉ dẫn** đã dùng được.

## 5. Cài app bản đồ lên vòng tay (một lần)

Dùng nút trên **thẻ Mi Band** ở đầu tab Navi (hoặc bước 5 của thẻ thiết lập). Luồng giống OpenMemeBand và BandNav:
**xuất log → chọn file zip → app có trên Mi Band**.

1. **Xuất log Mi Fitness.** Trong Mi Fitness vào *Hồ sơ → Giới thiệu ứng dụng này*, chạm vào logo **10 lần** rồi bấm OK.
   Mi Fitness lưu một file zip vào `Download/wearablelog`. (Hướng dẫn theo Mi Fitness 3.60; bản khác có thể đặt menu
   chỗ khác.)
2. **Bấm "Chọn file log Mi Fitness"** và chọn file zip mới nhất. Lần đầu, Android hỏi quyền **Thiết bị ở gần**: hãy
   cho phép. App tự làm tiếp các việc sau:
   - tìm auth key trong log (`encryptKey`, `token`, `authKey`… tuỳ phiên bản) và khớp với Mi Band đã ghép đôi;
   - thử đóng tiến trình nền của Mi Fitness, nối thẳng tới vòng tay và cài app *NeuroLoop Map*, mất vài giây;
   - **mở lại Mi Fitness** để vòng tay nối lại. Lần đầu, Mi Fitness hỏi cấp quyền cho NeuroLoop: bấm **Đồng ý**.
3. **Chỉ khi Mi Fitness vẫn giữ vòng tay**, thẻ mới hiện nút **Buộc dừng Mi Fitness**. Bấm nút đó, bấm *Buộc dừng*, rồi
   quay lại NeuroLoop: app **tự cài tiếp**. Lý do: vòng tay chỉ nhận một app kết nối mỗi lúc, và app thường không có
   quyền buộc dừng app khác. OpenMemeBand và BandNav cũng yêu cầu bước này.

Khi thẻ Mi Band chuyển sang chấm xanh **"Đã kết nối"** là xong. Từ đó dẫn đường đi qua Mi Fitness, không cần tắt nó nữa.
Bấm **Mở trên vòng tay** để thử: hình vòng tay trên điện thoại đổi sang màn chờ giống hệt vòng tay.

Trong **⚙ Cài đặt → Kết nối & cài app (nâng cao) → Tuỳ chọn khác**: chọn file zip khác, dán auth key 32 ký tự bằng tay (lấy từ Gadgetbridge, huami-token…),
**Kiểm tra**, bật **Nối thẳng khi dẫn đường**, **Quên vòng tay này**. Nếu app đã có trên vòng tay (ví dụ cài bằng AstroBox)
thì không cần chọn file zip.

> **Xoá file zip trong `Download/wearablelog`** sau khi xong, vì trong đó có khoá của vòng tay. NeuroLoop chỉ lưu key
> trên điện thoại, đã mã hoá bằng Android Keystore, và không gửi key đi đâu.
> Nếu **huỷ ghép đôi rồi ghép lại** vòng tay trong Mi Fitness, key sẽ đổi: xuất log lại rồi chọn lại file.

**Mi Fitness không chuyển tin cho NeuroLoop** (đã kiểm chứng trên Mi Fitness 3.60.0i quốc tế): Mi Fitness chỉ chuyển tin
cho app được Xiaomi duyệt ("bond"); với app khác nó trả danh sách vòng tay rỗng, kể cả khi tên gói và chữ ký khớp. Vì vậy
**đã có auth key thì app tự chuyển sang nối thẳng** (công tắc **Nối thẳng khi dẫn đường** tự bật, kèm dòng *"Đang tự
bật…"*; tắt đi để thử lại qua Mi Fitness). Bước 4 đổi thành **Buộc dừng Mi Fitness**: Buộc dừng → quay lại, app tự nối.
Trong lúc nối thẳng, Mi Fitness không đồng bộ bước chân, giấc ngủ hay thông báo; xong thì bấm **Mở Mi Fitness** trên thẻ
Mi Band để nó nối lại. NeuroLoop tự nhả kết
nối khi bạn rời tab Navi và khi phiên bản đồ kết thúc.

### 5b. Cách khác: cài bằng AstroBox

Trong tab Navi, vào **⚙ Cài đặt**, kéo xuống bấm **Cách khác: cài bằng AstroBox**. Cài xong, việc gửi bản đồ vẫn đi qua Mi Fitness như mục 5.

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

> Với cách này, auth key chỉ dùng lúc cài app. Bản đồ hằng ngày được gửi qua Mi Fitness.

## 6. Chạy thử

1. Trong tab Navi, gõ một điểm đến gần vào ô **Bạn muốn đi đâu?**, ví dụ một quán cà phê, rồi bấm →.
2. Thẻ Mi Band lần lượt hiện *Đang đọc lộ trình…*, *Đang chờ GPS…*, rồi *Đang dẫn đường*.
   Hình vòng tay trong thẻ hiện giống hệt màn hình vòng tay; bên dưới là bản đồ lớn trên điện thoại.
3. App **NeuroLoop Map** trên vòng tay tự mở và hiện bản đồ. Dòng "Đã gửi N khung lên vòng tay" dưới bản đồ tăng dần.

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
5. Đến nơi thì vòng tay rung dài, phiên tự dừng sau khoảng 25 giây. Muốn dừng sớm, bấm **Dừng dẫn đường** trên thẻ Mi Band
   hoặc trên thông báo "Bản đồ trên Mi Band".

Bản đồ đi theo lộ trình Google Maps như thế nào: app đọc **mọi điểm** trong link chia sẻ (điểm xuất phát, các điểm dừng,
các chỗ bạn kéo tuyến, điểm đến) và **phương tiện**, rồi vẽ tuyến đi qua đúng các điểm đó theo thứ tự.
Thẻ bản đồ ghi rõ nguồn: *"Theo lộ trình Google Maps · N điểm"*. Chi tiết ở [mục 20](#20-luồng-đọc-lộ-trình-google-maps).

## 8. Dùng trong tab Navi

Bố cục theo trang thiết bị của Mi Fitness / Zepp và trang chủ Google Maps: việc hằng ngày nằm ở trang chính, việc làm một
lần nằm trong danh sách thiết lập (tự ẩn khi xong), các tuỳ chọn nằm ở màn **Cài đặt** (bánh răng ⚙ góc trên).

```
 Dẫn đường Mi Band                         ⚙
┌──────────────────────────────────────────┐
│ ┌──────┐  Xiaomi Smart Band 9            │
│ │ màn  │  ● Đã kết nối                   │
│ │ hình │  Qua Mi Fitness · Band 9        │
│ │ vòng │  [ Mở trên vòng tay ]           │
│ │ tay  │  Tùy chỉnh màn hình vòng tay    │
│ └──────┘                                 │
└──────────────────────────────────────────┘
 Thiết lập lần đầu 3/5   (ẩn khi xong)
┌ 🔍 Bạn muốn đi đâu?                     ┐
  Xe máy  Ô tô  Đi bộ  Xe đạp
 Gần đây
  📍 Hồ Gươm · 2 giờ trước               ▶
```

**Thẻ Mi Band (luôn ở đầu tab).** Hình vòng tay vẽ lại đúng thứ đang hiện trên mặt vòng tay. Chạm vào hình để mở
**Tùy chỉnh giao diện** (mục 9b).

| Tình trạng | Hình vòng tay | Chấm trạng thái | Nút chính |
|---|---|---|---|
| Đang kiểm tra | vòng xoay | cam · Đang kết nối… | — |
| Không thấy vòng tay / chưa cấp quyền Mi Fitness | màn tối, viền nhạt | đỏ · Chưa kết nối | **Mở Mi Fitness** · Kiểm tra lại |
| Đã kết nối, chưa có app bản đồ | biểu tượng ⊕ | cam | **Cài app lên vòng tay** (đã có key) hoặc **Chọn file log Mi Fitness** |
| Đang cài | vòng xoay + thanh % | cam · Đang cài app bản đồ | — |
| Mi Fitness giữ vòng tay lúc cài | màn tối | đỏ | **Buộc dừng Mi Fitness** · Thử cài lại |
| Đã kết nối, app vòng tay đang đóng | mặt đồng hồ (giờ hiện tại) | xanh · Đã kết nối | **Mở trên vòng tay** |
| Đã kết nối, app vòng tay đang mở | màn chờ "Chưa dẫn đường…" giống hệt vòng tay | xanh | — |
| Đang dẫn đường | khung bản đồ thật vừa gửi lên vòng tay | xanh · Đang hiện trên Mi Band | **Dừng dẫn đường** |
| Đang dẫn đường, bạn đã thoát app vòng tay | mặt đồng hồ | cam | **Dừng dẫn đường** · Mở trên vòng tay |
| Đang dẫn đường, mất kết nối | màn tối | đỏ · Mất kết nối vòng tay | **Dừng dẫn đường** |

Điện thoại biết app vòng tay đang mở hay đóng nhờ tin `hi` / `bye` của app vòng tay, kể cả khi chưa dẫn đường.

**Thiết lập lần đầu** (chỉ hiện khi còn bước chưa xong): Vị trí · Đọc chỉ dẫn Google Maps · Gửi thông báo ·
Kết nối Mi Band · Cài app bản đồ lên vòng tay. Mỗi bước có nút làm ngay; bước kế tiếp là nút đặc. Bước chưa xong hiện
**lý do bằng chữ đỏ** (lấy từ kết nối). Bước 4 có thêm **Kiểm tra lại ngay**. Bước 5 bị khoá (*"Làm xong bước 4 trước"*)
tới khi Mi Fitness thấy vòng tay, vì không cài được khi chưa nối. **Bước 4 không có màn cấp quyền nào**: Mi Fitness tự
cấp quyền cho NeuroLoop ở lần xin đầu tiên, chỉ cần Mi Fitness đang kết nối vòng tay.

**Chi tiết kết nối** (hiện khi chưa kết nối được): từng bước app đã kiểm tra với Mi Fitness, đánh dấu ✓ / ✗ (mở dịch vụ →
thấy vòng tay → quyền → app bản đồ → sẵn sàng). Nút **Sao chép để gửi hỗ trợ** gom thêm phiên bản Android, Mi Fitness, tên
gói và chữ ký APK (không có auth key). Log cùng nội dung ghi ở logcat với tag `NeuroLoopBand`.

**Bạn muốn đi đâu?** Gõ điểm đến rồi bấm → (hoặc phím Đi), hay chạm một lộ trình **Gần đây**: app **vừa gửi bản đồ lên
Mi Band, vừa mở Google Maps** (tắt được ở Cài đặt → *Mở kèm Google Maps*). Chỉ còn một nút bắt đầu. **Xem tất cả** để
xoá từng lộ trình hoặc **Xoá tất cả**.

**Khi đang dẫn đường**, ô điểm đến ẩn đi; thay vào đó là bản đồ kiểu Google Maps cỡ lớn trên điện thoại và chỉ dẫn hiện
tại của Google Maps (nếu Google Maps đang dẫn đường).

**Màn Cài đặt (⚙):**

| Phần | Gồm |
|---|---|
| Bản đồ & màn hình vòng tay | Kiểu màn hình (Chữ / Bản đồ / HUD) + **Tùy chỉnh**; nền Tự động / Sáng / Tối; hiện đường phố; tự bắt đầu khi chia sẻ từ Google Maps; mở kèm Google Maps |
| Thông báo rẽ | Chế độ thông báo chỉ dẫn: bật/tắt, kèm giờ đến, **Gửi thử lên Mi Band** |
| Quyền & Mi Fitness | Trạng thái quyền, hướng dẫn bật NeuroLoop trong Mi Fitness |
| Kết nối & cài app (nâng cao) | Chọn file log khác, dán auth key, **Cập nhật app trên Mi Band**, nối thẳng khi dẫn đường, quên vòng tay; *Cách khác: cài bằng AstroBox* |

## 9. Màn hình trên vòng tay

```
┌──────────────────┐  192 × 490 — giao diện kiểu Google Maps
│▓ ↱  200 m        ▓│  thanh XANH LÁ: mũi tên rẽ trắng + khoảng cách tới chỗ rẽ
│▓ Rẽ phải vào     ▓│  chỉ dẫn, tối đa 2 dòng, tiếng Việt có dấu
│▓ Lê Lợi          ▓│
│▒ Sau đó ↰ ▒       │  dải "Sau đó" khi lần rẽ tiếp theo cách < 250 m
│   ░░ bản đồ ░░    │  nền SÁNG nhiều màu (đêm: nền tối), xoay theo hướng đi
│   ━━ tuyến xanh   │  3 km tuyến phía trước, xanh dương viền đậm
│   ● 📍            │  vàng = điểm dừng · ghim đỏ = điểm đến · chấm trắng = chỗ rẽ
│ (32)    ▲         │  ô tốc độ km/h · vị trí của bạn (mũi tên xanh viền trắng)
│╭────────────────╮│
││    12 phút      ││  tấm TRẮNG: thời gian còn lại (xanh lá)
││ 3,4 km · 10:35  ││  quãng đường còn lại · giờ đến dự kiến
└──────────────────┘
```

- **Thoát app trên vòng tay** (Mi Band 9 không có nút bấm):
  - **vuốt sang phải**, hoặc
  - **chạm vào màn hình** → menu: **Thoát** (điện thoại vẫn dẫn đường, vẫn hiện bản đồ trên điện thoại) · **Dừng dẫn đường** (dừng cả phiên) · **Tiếp tục xem**. Menu tự ẩn sau 6 giây.
  - Đã thoát thì điện thoại **không tự mở lại** app. Muốn xem lại: nút **Mở trên vòng tay** trong tab Navi, hoặc mở *NeuroLoop Map* từ danh sách app trên vòng tay.
  - Khi phiên kết thúc, app vòng tay tự thoát sau 5 giây.

- **Rung** (mặc định *Mọi mốc*, đổi ở mục 9b): rung ngắn khi sang bước mới và khi còn 500, 200, 100 m; rung dài khi còn 50 m và khi đến nơi.
- **Zoom tự động:** mức 17 khi đi bộ, 16 khi đi trong phố, 15 khi chạy nhanh hơn khoảng 58 km/h.
- Màn hình vòng tay được **giữ sáng** khi app bản đồ đang mở (tắt được ở mục 9b).
- Khi bản đồ đang chạy, app **tạm dừng chế độ thông báo chỉ dẫn** để vòng tay không rung hai lần.

## 9b. Tùy chỉnh giao diện vòng tay (Chữ / Bản đồ / HUD)

Mở: tab Navi → thẻ **Bản đồ trên Mi Band** → **Tùy chỉnh**, hoặc thẻ bản đồ đầu tab → **Xem màn hình vòng tay** → **Tùy chỉnh giao diện**.

```
┌ ←  Tùy chỉnh giao diện ─────────────────┐
│        ( ⌚ Xiaomi Smart Band 9 )         │
│  [  Chữ  |  Bản đồ  |  HUD  ]            │
│  ┌──────┐   (Aa) Cỡ chữ      Vừa    ›    │
│  │ hình │   (i)  Thông tin   Giờ·Giờ đến │
│  │ Mi   │   (◔)  Tốc độ      Hiện km/h   │
│  │ Band │   (☀)  Màn hình    Giữ sáng·…  │
│  └──────┘   (🔔) Rung        Mọi mốc     │
│        [ Khôi phục mặc định ]            │
└──────────────────────────────────────────┘
```

- **Hình Mi Band bên trái hiện đúng màn hình vòng tay.** Khi đang dẫn đường: đó là khung thật vừa gửi lên vòng tay. Khi chưa dẫn đường: một tình huống mẫu (rẽ trái sau 120 m), vẽ bằng **cùng bộ vẽ và cùng ảnh 16 màu** với khung thật. Đổi tuỳ chọn là hình đổi ngay; khi đang dẫn đường, vòng tay đổi theo trong khoảng 1–2 giây.
- **Ba kiểu màn hình:**

| Kiểu | Trông thế nào | Hợp khi |
|---|---|---|
| **Chữ** | Nền đen. Giờ ở trên, mũi tên rẽ trắng rất lớn, khoảng cách to (`120 m`), tên đường, "Sau đó ↱", tốc độ km/h, thanh tiến độ tới chỗ rẽ, dòng `7 phút · 2,1 km · 14:45` | Đang chạy xe, chỉ liếc nhanh. Khung nhẹ nhất, gửi nhanh nhất |
| **Bản đồ** | Giống Google Maps (mục 9): thanh xanh lá, bản đồ xoay theo hướng đi, tuyến xanh, ô tốc độ, chip giờ, tấm thời gian còn lại | Đi trong phố nhiều ngã rẽ, cần thấy hình đường |
| **HUD** | Kiểu kính lái: nền đen, mũi tên và khoảng cách **xanh neon** có lớp phát sáng, thanh tiến độ, **tốc độ rất lớn** ở giữa, giờ đến xanh lá | Muốn nhìn tốc độ, ban đêm, tiết kiệm pin AMOLED |

- **Các dòng cài đặt:**

| Dòng | Lựa chọn |
|---|---|
| Cỡ chữ | Vừa / Lớn (to hơn khoảng 20 %) |
| Thông tin | Giờ hiện tại; Thời gian còn lại · quãng đường · giờ đến |
| Tốc độ | Hiện / ẩn tốc độ km/h (theo GPS điện thoại) |
| Màn hình | Giữ màn hình vòng tay sáng; nền bản đồ Tự động / Sáng / Tối (chỉ kiểu Bản đồ — Chữ và HUD luôn nền đen) |
| Rung | Tắt / Khi sắp rẽ / Mọi mốc |

- Bản đồ lớn trên **điện thoại** luôn là kiểu Bản đồ, không phụ thuộc kiểu đã chọn cho vòng tay.
- Chưa có: giới hạn tốc độ và cảnh báo camera (cần dữ liệu đường có biển tốc độ; OSRM công cộng không trả về).

## 10. Các tuỳ chọn

| Tuỳ chọn | Mặc định | Ý nghĩa |
|---|---|---|
| Nền bản đồ đường phố | Bật | Tắt thì chỉ còn tuyến trên nền trơn. Khung nhẹ hơn (khoảng 2–4 KB) và gửi nhanh hơn |
| Giao diện bản đồ | Tự động | **Tự động**: sáng từ 6:00, tối từ 18:00. **Sáng**: nền Voyager như Google Maps ban ngày. **Tối**: nền tối như chế độ đêm của Google Maps. Áp dụng cho cả điện thoại và vòng tay |
| Kiểu màn hình vòng tay | Bản đồ | **Chữ** / **Bản đồ** / **HUD**, và cỡ chữ, giờ, giờ đến, tốc độ, giữ sáng, rung. Chỉnh ở màn **Tùy chỉnh giao diện** (mục 9b) |
| Rung | Mọi mốc | **Tắt** · **Khi sắp rẽ** (ngắn còn 200 m, dài còn 50 m) · **Mọi mốc** (bước mới, 500 / 200 / 100 / 50 m) |
| Tự bật khi chia sẻ từ Google Maps | Bật | Chia sẻ lộ trình là tự bật bản đồ trên Mi Band |
| Mở kèm Google Maps | Bật | Mở Google Maps để lấy chữ chỉ dẫn chính xác hơn |
| Gửi chỉ dẫn lên Mi Band | Bật | Chế độ thông báo chỉ dẫn |
| Kèm thời gian đến (ETA) | Tắt | Thêm giờ đến vào thông báo chỉ dẫn |
| Phương tiện | Xe máy | Phương tiện khi link không ghi rõ. Xe máy tính tuyến như ô tô |

## 11. Xử lý sự cố

| Triệu chứng | Cách xử lý |
|---|---|
| **"Không thấy auth key trong file này"** | Mở Mi Fitness, chờ vòng tay đồng bộ, xuất log lại. Hoặc **Nhập key** tay |
| **"Không thấy Mi Band trong danh sách Bluetooth đã ghép đôi"** | Ghép đôi vòng tay bằng Mi Fitness trước, và cho NeuroLoop quyền *Thiết bị ở gần* |
| **"Vòng tay đang bận — tắt Mi Fitness"** (khi cài, hoặc khi bật nối thẳng) | Bấm nút **Buộc dừng Mi Fitness** trên thẻ → Buộc dừng → quay lại, app tự cài tiếp. Để vòng tay gần điện thoại. Trên máy Xiaomi, nếu vẫn không được thì dịch vụ *Xiaomi Interconnectivity* có thể đang giữ Bluetooth |
| **"Auth key không đúng với vòng tay"** | Key đã đổi vì ghép đôi lại. Xuất log mới rồi chọn lại file |
| Cài báo **"từ chối chữ ký"** | Vòng tay không nhận `.rpk` ký debug. Cần build `.rpk` ký release (mục 17) |
| **Chia sẻ lúc đang dẫn đường: Maps hỏi "thoát chế độ chỉ dẫn", bấm Có thì nhảy sang chỗ khác, bấm Không thì "Không tìm được toạ độ"** | Khi đang dẫn đường, nút Chia sẻ của Maps chỉ gửi *tiến độ chuyến đi* ("Tôi đang trên đường tới… xem tiến độ trên Maps: link") — link này không có toạ độ điểm đến. Bản trước 25/12 coi cả câu là điểm đến rồi mở lại Maps. Nay app nhận ra loại chia sẻ này, **không mở lại Maps**, và chạy chế độ *theo Google Maps*: vòng tay hiện bản đồ quanh vị trí hiện tại + mũi tên, khoảng cách, tên đường, giờ đến đọc từ thông báo của Maps (cần bật "Đọc chỉ dẫn Google Maps"). Không có đường tuyến vẽ trên bản đồ; muốn có, chia sẻ *chỉ đường* ở màn xem tuyến trước khi bấm Bắt đầu. Maps dừng dẫn đường quá 45 giây thì phiên tự dừng |
| **Luôn "Chưa kết nối", kẹt ở 3/5** dù đã chọn file log và vòng tay đã có app | *Cài mới / máy khác*: auth key nằm trong máy (Keystore), cài APK sạch hoặc đổi điện thoại thì phải chọn lại file log — khi chưa có key mà Mi Fitness không đưa vòng tay, bước 4 và thẻ Mi Band đổi nút thành **Chọn file log Mi Fitness** (trước đây bước 4 bắt chờ Mi Fitness mãi còn bước 5 bị khoá, nên kẹt vòng tròn). Mở **Chi tiết kết nối** để xem kẹt ở bước nào. *Không mở được dịch vụ*: Mi Fitness chưa cài hoặc bị chặn chạy nền (cho Mi Fitness chạy nền / tắt tối ưu pin). *Chưa thấy vòng tay* kèm `Dữ liệu vòng tay thô: 4B 00000000`: Mi Fitness không cho NeuroLoop dùng kênh này (cần Xiaomi duyệt) — có auth key thì app tự chuyển sang nối thẳng, làm theo bước 4 **Buộc dừng Mi Fitness**. *Chưa cấp quyền*: Mi Fitness không hiện hộp thoại; bản trước 25/12 bỏ qua bước xin quyền khi Mi Fitness báo lỗi lúc kiểm tra, đã sửa. Nếu vẫn kẹt, bấm **Sao chép để gửi hỗ trợ** |
| Thẻ báo **"Thiếu SDK Xiaomi"** | Chỉ gặp ở cách cũ (5b), khi APK build lúc chưa có SDK. Dùng kết nối thẳng, hoặc build lại (mục 13) |
| Thẻ báo **"APK này chưa kèm file .rpk"** | Nhà phát triển cần build app vòng tay trước khi build APK (mục 14–15) |
| **"Chưa cài app NeuroLoop trên vòng tay"** | Chọn lại file zip log, hoặc bấm **Hiện trên Mi Band**. Cách cũ: cài bằng AstroBox (mục 5b), file phải đúng bản dev hoặc prod với APK |
| **"Chưa được Mi Fitness cấp quyền"** | Mở Mi Fitness, đồng ý hộp thoại cấp quyền cho NeuroLoop |
| **"Không thấy vòng tay"** | Mở Mi Fitness, chờ vòng tay kết nối, rồi bấm **Kiểm tra** |
| Mở app vòng tay và app điện thoại nhưng vòng tay không hiện bản đồ | Bản đồ chỉ có khi đang dẫn đường. Từ bản 1.2.1, vòng tay hiện *"Chưa dẫn đường"*: trong Google Maps chọn lộ trình → **Chia sẻ** → **Dẫn đường Mi Band** (hoặc gõ điểm đến trong tab Navi → **Bản đồ trên Mi Band**). Mở app nào trước cũng được (vòng tay chào lại mỗi 4 giây tới khi điện thoại trả lời) |
| Vòng tay chỉ hiện "Đang chờ điện thoại…" | Chữ ký `.rpk` khác APK. Cài lại đúng file lấy từ chính APK đang dùng (nút **Lưu file**) |
| AstroBox không thấy vòng tay | Đóng Mi Fitness, cấp quyền *Vị trí chính xác* và *Thiết bị lân cận* cho AstroBox |
| AstroBox không lấy được auth key | Lấy key bằng `huami-token`, KlikBand Auth Key hoặc *Notify for Mi Band*, rồi nhập tay |
| Bản đồ dừng khi khoá màn hình | Bật *Tự khởi động* và đặt pin *Không giới hạn* cho NeuroLoop và Mi Fitness |
| Khung cập nhật chậm | Tắt *Nền bản đồ đường phố*, để điện thoại gần vòng tay hơn |
| **Không thoát được app bản đồ trên vòng tay** | App vòng tay bản cũ (1.0.0) chưa có nút thoát, và điện thoại bản cũ tự mở lại app mỗi lần kết nối lại. Cập nhật APK, rồi bấm **Cập nhật app trên Mi Band** (thẻ cài app). Sau đó: **vuốt sang phải**, hoặc **chạm màn hình → Thoát** |
| Thoát rồi muốn xem lại bản đồ trên vòng tay | Bấm **Mở trên vòng tay** ở thẻ bản đồ đầu tab, hoặc mở *NeuroLoop Map* từ danh sách app trên vòng tay |
| Bản đồ trên vòng tay vẫn màu xám, không giống Google Maps | Vòng tay đang hiện ảnh của APK cũ. Cập nhật APK. Nếu chọn giao diện **Tối** thì nền tối là đúng; chọn **Sáng** hoặc **Tự động** |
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

> **Không bắt buộc.** Kết nối thẳng (mục 5 và 24b) không dùng SDK. SDK chỉ cần cho cách cũ (mục 5b).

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
| `ProtoTest` (3) | Protobuf tối giản: varint, các kiểu trường, message lồng, dữ liệu bị cắt |
| `WearCryptoTest` (5) | AES-CCM đúng vector NIST SP 800-38C; AES-CTR; tách khoá KDF "miwear-auth"; đọc auth key |
| `WearFramingTest` (4) | CRC-16/ARC (`0xBB3D`); gói hỏi phiên bản SPP; cấu hình phiên 22 byte; tách khung bị cắt, có rác hoặc sai CRC |
| `WearPacketsTest` (4) | Số trường của gói xác thực, quick app (type 20), truyền khối (type 22); gói khối + CRC-32; cắt khúc |
| `AuthKeyExtractorTest` (6) | Key trong log JSON, kiểu `token=`, zip lồng, `.gz`, nhiều key, luồng trả từng byte |
| `DirectFlowTest` (6) | Chạy trọn luồng với **vòng tay giả lập**: xác thực, key sai, cài `.rpk`, vòng tay từ chối, đã cài sẵn, mở app → 20/6 → 20/7, nhắn tin hai chiều, khung trùng seq; đọc manifest `.rpk` thật |
| `MiFitnessBandLinkTest` (7) | Kênh qua Mi Fitness với dịch vụ XMS giả lập: sẵn sàng, gửi/nhận, mở app, không có Mi Fitness, vòng tay chưa nối, xin quyền / bị từ chối, chưa cài app, sai chữ ký, mã lỗi → trạng thái |

Các phần **phải thử trên thiết bị thật**: kết nối thẳng với Mi Band 9 thật (SPP hoặc BLE), cài `.rpk`, kết nối
Mi Fitness (cách cũ), hiển thị ảnh trên vòng tay, tốc độ gửi khung, thông báo Google Maps trên từng phiên bản.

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
    RENDER["NavMapRenderer<br/>+ PaletteBuilder + IndexedPng"]
    TC[TileCache]
    LINK["BandLinks.create()<br/>DirectBandLink | SDK xms-wearable"]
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
  LINK <-- "cách cũ" --> MF[Mi Fitness]
  MF <-- Bluetooth --> BAND["Mi Band 9<br/>NeuroLoop Map (.rpk)"]
  LINK <-- "kết nối thẳng: SPP / BLE<br/>khung V2 + AES" --> BAND
```

Bố trí ba tầng:
- **Flutter** chỉ giữ thanh tab. Tab Navi là `AndroidView` có `viewType` là `neuroloop/navigation_view`.
  `MainActivity` đăng ký `NavigationPlatformViewFactory`, factory này trả về một `ComposeView`.
- **Kotlin** làm hết phần còn lại: giao diện Compose, đọc thông báo, dịch vụ nền, vẽ ảnh, kết nối vòng tay
  (thẳng qua Bluetooth hoặc qua Mi Fitness).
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
  N --> Q{"Người dùng đã thoát<br/>app trên vòng tay?"}
  Q -- "có" --> Z
  Q -- "không" --> O["Base64 → khúc 2400 ký tự → gửi lần lượt"]
  O --> P["Chờ ack của vòng tay"]
```

Chi tiết:
- **Ảnh**:
  - Giao diện kiểu Google Maps: thanh xanh lá phía trên, tấm trắng phía dưới, tuyến xanh dương, mũi tên vị trí xanh viền trắng, ghim đỏ ở điểm đến.
  - Phần tuyến vẽ là 3 km phía trước.
  - Bản đồ xoay ngược hướng đi, vị trí cố định ở toạ độ (96, 358).
  - Nền ban ngày là ô CARTO `rastertiles/voyager_nolabels` (sáng, nhiều màu như Google Maps); ban đêm là `dark_nolabels` tăng sáng, ngả xanh.
  - Ảnh được lượng tử hoá về 16 màu (`PaletteBuilder`): khoảng 10 màu giao diện cố định, các màu còn lại chọn bằng median cut từ chính nền bản đồ, nên đất, đường, công viên, sông giữ đúng màu. Nén zlib mức cao nhất.
- **Bản đồ trên điện thoại** (thẻ đầu tab khi đang chạy): cùng bộ vẽ `NavMapRenderer`, khổ 360×420 phóng theo độ rộng màn hình, đủ màu, ô `@2x` **có tên đường** (`rastertiles/voyager` / `dark_all`). Vẽ lại khoảng 1 lần mỗi giây, không chờ vòng tay. Ô nền điện thoại tải ở luồng riêng nên không làm chậm khung vòng tay.
- **App trên vòng tay đã thoát** (`{"t":"bye"}`): điện thoại vẫn tính tuyến và vẽ bản đồ trên điện thoại, nhưng không gửi khung, không rung, và **không tự mở lại app**. App chỉ tự mở một lần mỗi phiên (`BandAppPresence`). Mở lại bằng nút **Mở trên vòng tay**, hoặc mở app từ danh sách app trên vòng tay (gửi `hi`).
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
connect → getConnectedNodes ──(không có)──► NO_DEVICE, tự thử lại sau 5 giây (không báo "Đang kết nối")
            │
            ▼
        checkPermission(DEVICE_MANAGER) ──(chưa, HOẶC lỗi)──► requestPermission ──(từ chối)──► NEED_PERMISSION
            │
            ▼
        isWearAppInstalled ──(false)──► APP_NOT_INSTALLED
            │
            ▼
        addListener → READY  ("Đã cài và đã kết nối vòng tay")
```

Không có SDK thì trạng thái là `SDK_MISSING`.

`BandLinks.create()` chọn kênh như sau:

- **Mặc định:** dùng `BandLinkFactory`. Có file AAR thì dùng SDK chính thức. Không có thì dùng `MiFitnessBandLink`, tự
  gọi dịch vụ XMS của Mi Fitness bằng Binder, theo đúng các bước trong sơ đồ trên.
- **Nối thẳng** (`DirectBandConfig.effectiveDirect`): có auth key VÀ (người dùng bật "Nối thẳng khi dẫn đường" HOẶC cờ
  `mifit_blocked`). Cờ này được đặt khi kênh Mi Fitness báo `NO_DEVICE` / `NEED_PERMISSION` / `ERROR` mà đã có key
  (`LinkRoute.shouldFallBackToDirect`), ở cả `BandLinkMonitor` lẫn `MapNavigationService`; kết nối được tạo lại ngay bằng
  `DirectBandLink`. Tắt công tắc xoá cờ (thử lại qua Mi Fitness).

Kênh Mi Fitness tự viết (`navigation/mifit/`):

| Mục | Giá trị |
|---|---|
| Bind | `Intent("com.xiaomi.wearable.XMS_WEARABLE_SERVICE")`, gói `com.mi.health` (bản Trung Quốc) rồi `com.xiaomi.wearable` |
| Descriptor | `com.xiaomi.xms.wearable.IWearableInterface`; mã giao dịch = 1 + thứ tự hàm: checkPermission 2, requestPermission 4, getConnectedNodes 5, isWearAppInstalled 6, launchWearApp 7, sendMessage 11, addListener 12, removeListener 13, setServiceConnectedListener 14 |
| Quyền | `Permission` gửi dưới dạng chuỗi `data_manager`, `notify` |
| Callback | Binder viết tay (INodeCallback, IPermission*Callback, IWearApp*Callback, IMessageCallback, IMessageListener) |
| Mã trạng thái | 0 OK · −4 mất kết nối · −6 sai chữ ký · −7 chưa được cấp quyền · −8 chưa cài app trên vòng tay |

Mi Fitness xác định app gọi qua UID của Binder, rồi so tên gói và chữ ký với app trên vòng tay.

**Cài app** (`BandLinkMonitor.installBandApp`) luôn mở một `DirectBandLink` **tạm thời**, cài xong thì đóng ngay.
Phiên nối thẳng đó kiểm tra như sau:

```
chưa có key ─► NEED_KEY          thiếu quyền Thiết bị ở gần ─► NEED_PERMISSION      Bluetooth tắt ─► NO_DEVICE
      │
      ▼
thử SPP (UUID 1101, kênh 5, kênh 1) ─lỗi─► thử BLE (FE95: 5E/5F) ─lỗi─► thử lại 1 lần ─► BAND_BUSY
      │ (nhớ cách đã thành công để lần sau thử trước)
      ▼
cấu hình phiên → xác thực ─sai key─► AUTH_FAILED
      │
      ▼
danh sách app (20/0) ─không có gói NeuroLoop─► APP_NOT_INSTALLED   (bấm Cài đặt)
      │
      ▼
READY ("Nối thẳng qua Bluetooth Classic")
```

Kết nối thẳng **giữ vòng tay độc quyền**, nên tab Navi nhả kết nối khi rời tab (`ON_PAUSE`) và nối lại khi quay về.
`MapNavigationService` cũng nhả kết nối của tab trước khi mở kết nối riêng. Nếu mất kết nối giữa chừng, link tự nối
lại sau 3 giây.

## 24. Giao thức tin nhắn

Tin nhắn là JSON dạng chuỗi UTF-8. Mỗi tin không quá khoảng 2,5 KB, dưới giới hạn khoảng 4 KB của Mi Fitness.

| Chiều | Tin | Ý nghĩa |
|---|---|---|
| ĐT → VT | `{"t":"f","id":7,"n":4,"i":0,"b":"<base64>"}` | Khúc `i` trên `n` của ảnh PNG, khung số `id` |
| ĐT → VT | `{"t":"buzz","m":"short"\|"long"}` | Rung |
| ĐT → VT | `{"t":"msg","s":"Đang chờ GPS…"}` | Chữ trạng thái khi chưa có ảnh |
| ĐT → VT | `{"t":"end"}` | Kết thúc phiên |
| ĐT → VT | `{"t":"cfg","keep":true}` | Cài đặt màn hình: giữ sáng hay không. Gửi khi app vòng tay mở (`hi`) và khi người dùng đổi |
| VT → ĐT | `{"t":"hi"}` | App vòng tay vừa mở hoặc hiện lại, điện thoại gửi lại khung đầy đủ. Vòng tay gửi lại mỗi 4 giây cho tới khi nhận được tin đầu tiên từ điện thoại. Chưa dẫn đường thì điện thoại (đang mở tab Navi) trả lời bằng `msg` hướng dẫn |
| VT → ĐT | `{"t":"ack","id":7,"ok":true}` | Đã hiển thị khung, điện thoại được gửi khung tiếp theo |
| VT → ĐT | `{"t":"bye"}` | Người dùng thoát app (hoặc app bị ẩn). Điện thoại ngừng gửi khung và không tự mở lại app |
| VT → ĐT | `{"t":"stop"}` | Người dùng bấm **Dừng dẫn đường** trên vòng tay. Điện thoại dừng phiên |

Phía điện thoại xử lý ở `BandProtocol.kt`, phía vòng tay ở `band-app/src/pages/index/index.ux`.
Hai cách nối (thẳng hoặc qua Mi Fitness) chở **cùng** các tin JSON này. App trên vòng tay nhận qua `@system.interconnect`
và không cần biết đang dùng cách nào.

## 24b. Kết nối thẳng: giao thức với vòng tay

Thông số dưới đây lấy từ những gì cộng đồng đã giải mã (Gadgetbridge, AstroBox). Mã nguồn NeuroLoop **tự viết**,
không chép mã AGPL của các dự án đó. Mã nằm trong gói `navigation/direct/`.

```mermaid
sequenceDiagram
  participant P as NeuroLoop (DirectBandLink)
  participant B as Mi Band 9
  Note over P: key từ log Mi Fitness (AuthKeyExtractor), lưu bằng Keystore
  P->>B: SPP RFCOMM 00001101-… (dự phòng: BLE FE95 5E/5F)
  P->>B: BA DC FE 00 C0 03 00 00 00 00 EF (hỏi phiên bản, chỉ SPP)
  P->>B: khung cấu hình phiên (A5 A5 02 …)
  B-->>P: trả lời cấu hình (opcode 2)
  P->>B: type 1 / id 26: nonce điện thoại (16 byte)
  B-->>P: nonce vòng tay + HMAC
  Note over P: KDF HMAC-SHA256 "miwear-auth" → khoá giải/mã + nonce
  P->>B: type 1 / id 27: HMAC + thông tin máy (AES-CCM)
  B-->>P: confirm_result = true
  Note over P,B: từ đây lệnh protobuf được mã hoá AES-CTR
  P->>B: 20/0 danh sách app
  B-->>P: AppItem{gói, fingerprint, version}
  opt chưa cài
    P->>B: 20/1 chuẩn bị cài {gói, versionCode, cỡ}
    P->>B: 22/0 chuẩn bị truyền {loại 64, MD5, cỡ}
    P->>B: các khúc trên kênh 2
    B-->>P: 20/2 kết quả cài (0 = OK)
  end
  P->>B: 20/4 mở app
  B-->>P: 20/6 app hỏi trạng thái điện thoại
  P->>B: 20/7 CONNECTED
  B-->>P: 20/9 {"t":"hi"}
  P->>B: 20/8 {"t":"f",…} các khúc ảnh
  B-->>P: 20/9 {"t":"ack",…}
```

**Khung V2** (dùng chung cho SPP và BLE), little-endian:

| Byte | Nội dung |
|---|---|
| 0–1 | `A5 A5` |
| 2 | loại ở 4 bit thấp: 0 NAK, 1 ACK, 2 cấu hình phiên, 3 DATA |
| 3 | seq (u8) |
| 4–5 | độ dài payload |
| 6–7 | CRC-16/ARC của payload |
| 8… | payload. Với DATA, payload là `kênh │ opcode │ thân`: kênh 1 protobuf, 2 dữ liệu khối; opcode 1 rõ, 2 mã hoá |

- Mỗi khung DATA nhận được đều phải ACK. Khung trùng seq (khi vòng tay gửi lại) chỉ ACK, không xử lý lại.
  Khung gửi đi chờ ACK 5 giây, gửi lại tối đa 3 lần.
- Cấu hình phiên: `01 │ 01 0300 010000 │ 02 0200 00FC │ 03 0200 2000 │ 04 0200 1027`
  (phiên bản 1.0.0, khung tối đa 0xFC00, cửa sổ 32, chờ 10 000 ms).
- Mã hoá sau xác thực: AES-128-CTR với IV bằng chính khoá, khởi tạo lại cho mỗi gói. Gửi dùng khoá `enc`,
  nhận dùng khoá `dec`.
- Gói khối (cài app): `00 │ 40 │ MD5(16) │ cỡ u32 │ file │ CRC-32 u32`. Gói được cắt thành khúc
  `tổng u16 │ thứ tự u16 (từ 1) │ dữ liệu`, mỗi khúc dài tối đa `slice − 6` byte.

**Số trường protobuf dùng tới** (`WearPacket`: type = 1, id = 2):

| Trường | Gói | Nội dung |
|---|---|---|
| 3 `account` | 30 / 31 / 32 / 33 | AppVerify{nonce} / DeviceVerify{nonce, sign} / AppConfirm{sign, thông tin máy mã hoá} / DeviceConfirm{result} |
| 22 `thirdparty_app` | 1 / 2 / 3 / 4 | danh sách app / yêu cầu cài / phản hồi chuẩn bị / kết quả cài |
| 22 `thirdparty_app` | 5 / 6 / 8 / 9 | BasicInfo{gói, fingerprint} / LaunchInfo / AppStatus / MessageContent{BasicInfo, nội dung} |
| 24 `mass` | 1 / 2 | PrepareRequest{loại, MD5, cỡ} / PrepareResponse{trạng thái, cỡ khúc} |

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
│     │     ├─ ui/NavigationScreen.kt          tab Navi: trang chính, màn Cài đặt (⚙), chuyển trang
│     │     ├─ ui/BandHeroCard.kt              thẻ Mi Band: hình vòng tay hiện đúng màn vòng tay + trạng thái + nút chính
│     │     ├─ ui/SetupChecklistCard.kt        "Thiết lập lần đầu" (tự ẩn khi xong)
│     │     ├─ ui/DestinationCard.kt           "Bạn muốn đi đâu?", phương tiện, lộ trình gần đây
│     │     ├─ ui/DirectBandCard.kt            Cài đặt → Kết nối & cài app (nâng cao)
│     │     ├─ ui/BandAppSetupCard.kt          cách cũ: cài app vòng tay bằng AstroBox
│     │     ├─ ui/LiveMapCard.kt               bản đồ dẫn đường cỡ lớn trên điện thoại
│     │     ├─ ui/BandMapCard.kt               Cài đặt → Bản đồ & màn hình vòng tay
│     │     ├─ ui/BandDisplayScreen.kt         màn "Tùy chỉnh giao diện": Chữ / Bản đồ / HUD + các dòng cài đặt
│     │     ├─ ui/BandMockup.kt                hình Mi Band chứa ảnh màn hình vòng tay
│     │     ├─ ui/NavigationTheme.kt
│     │     ├─ mifit/                          kênh qua Mi Fitness, không cần AAR, không cần tắt Mi Fitness
│     │     │  ├─ XmsApi.kt                    lệnh dịch vụ XMS + mã trạng thái
│     │     │  ├─ XmsBinderApi.kt              bind + Binder/Parcel viết tay (IWearableInterface)
│     │     │  └─ MiFitnessBandLink.kt         BandLink mặc định: nút → quyền → app đã cài → nghe tin
│     │     ├─ direct/                         kết nối thẳng (không qua Mi Fitness)
│     │     │  ├─ AuthKeyExtractor.kt          tìm key trong zip / gz / log Mi Fitness
│     │     │  ├─ DirectBandConfig.kt          MAC + key (mã hoá bằng Android Keystore)
│     │     │  ├─ Proto.kt                     protobuf tối giản
│     │     │  ├─ WearCrypto.kt                KDF, AES-CCM (tự viết), AES-CTR
│     │     │  ├─ WearFraming.kt               khung V2, CRC-16/ARC, tách khung
│     │     │  ├─ WearPackets.kt               gói xác thực / quick app / truyền khối, gói Mass
│     │     │  ├─ WearSession.kt               phiên: cấu hình, xác thực, ACK / gửi lại, chờ phản hồi
│     │     │  ├─ WearTransports.kt            SppTransport, BleTransport
│     │     │  ├─ RpkInstaller.kt              cài .rpk + DirectBandClient (danh sách, mở, nhắn tin)
│     │     │  └─ DirectBandLink.kt            BandLink thật: chọn đường, nối lại, trạng thái
│     │     └─ map/
│     │        ├─ MapNavigationService.kt      dịch vụ nền: GPS → tuyến → khung → gửi
│     │        ├─ MapSessionRepository.kt      trạng thái phiên cho giao diện
│     │        ├─ DestinationResolver.kt       link Google Maps → các điểm + phương tiện
│     │        ├─ Route.kt                     OsrmClient + Route/RouteStep
│     │        ├─ RouteTracker.kt              bám tuyến, bước kế tiếp, lệch tuyến
│     │        ├─ Geo.kt                       khoảng cách, hướng, Web Mercator
│     │        ├─ TileCache.kt                 ô CARTO + cache đĩa
│     │        ├─ NavMapRenderer.kt            vẽ màn hình kiểu Google Maps (vòng tay 192×490 + điện thoại)
│     │        ├─ MapTheme.kt                  màu sáng/tối, kiểu ô CARTO, NavText, BandAppPresence
│     │        ├─ BandDisplay.kt               kiểu màn hình, BandDisplaySettings, VibrationMode, TurnAlerter, bảng màu theo kiểu
│     │        ├─ BandPreview.kt               ảnh xem trước mẫu khi chưa dẫn đường
│     │        ├─ BandStatus.kt                trạng thái thẻ Mi Band (màn vòng tay, chấm màu, nút chính) + danh sách thiết lập
│     │        ├─ PaletteBuilder.kt            bảng 16 màu: màu giao diện + median cut màu nền
│     │        ├─ IndexedPng.kt                PNG 4-bit 16 màu
│     │        ├─ BandProtocol.kt              giao thức JSON
│     │        ├─ BandLink.kt                  interface + BandLinkState
│     │        └─ BandAppPackage.kt            .rpk trong assets; BandLinkMonitor; BandLinks (chọn link)
│     ├─ xms/kotlin/…/map/BandLinkFactory.kt   kết nối thật (SDK Xiaomi)
│     ├─ noxms/kotlin/…/map/BandLinkFactory.kt khi thiếu AAR: dùng MiFitnessBandLink
│     └─ test/kotlin/…                         MapsNotificationParserTest, MapLogicTest, direct/* (vòng tay giả lập)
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
| PNG 4-bit 16 màu, bảng màu thích ứng | Ảnh 192×490 chỉ còn vài KB, gửi nhanh qua Mi Fitness. Bảng màu lấy theo từng khung (màu giao diện cố định + median cut màu nền) nên vẫn giống Google Maps thay vì thang xám |
| Giao diện kiểu Google Maps | Người dùng đã quen: thanh xanh lá, tuyến xanh dương, tấm thời gian còn lại. Ban đêm dùng nền tối cho đỡ chói và đỡ tốn pin AMOLED |
| Chỉ tự mở app vòng tay một lần mỗi phiên | Trước đây mỗi lần kết nối lại là mở app, nên người dùng không thoát được. Giờ app vòng tay báo `bye`, điện thoại tôn trọng lựa chọn đó |
| Ba kiểu màn hình (Chữ / Bản đồ / HUD), xem trước trên hình Mi Band | Mỗi người hợp một kiểu: Chữ dễ đọc khi chạy xe, Bản đồ quen như Google Maps, HUD số lớn và tốn ít pin. Ảnh xem trước dùng đúng bộ vẽ và PNG 16 màu của khung thật, nên trên điện thoại thấy gì thì vòng tay hiện đúng như thế |
| Chữ tiếng Việt vẽ trên điện thoại | Luôn đúng dấu, không phụ thuộc font của vòng tay |
| Mũi tên rẽ vẽ bằng Path | Không phụ thuộc font hay emoji |
| Gửi theo ack, không theo nhịp cố định | Không dồn tin khi Bluetooth chậm, vòng tay luôn hiện khung mới nhất |
| Tuyến OSRM đi qua các điểm của link Google | Bám lộ trình Google mà không cần API trả phí |
| Ưu tiên chữ chỉ dẫn của Google Maps | Tên đường và chỉ dẫn chính xác hơn OSRM |
| Tắt chế độ thông báo khi bản đồ đang chạy | Tránh rung đôi |
| `src/xms` và `src/noxms` | Repo build được khi không có SDK độc quyền, có SDK thì tự dùng bản thật |
| Kết nối thẳng làm đường chính | Chỉ cần một APK, giống BandNav / G Navigation. Đổi lại Mi Fitness phải tắt trong lúc dùng |
| Lấy key từ log Mi Fitness | Người dùng không phải đăng nhập tài khoản Xiaomi vào app khác. Key không rời máy |
| Tự viết protobuf và AES-CCM | Không thêm thư viện. Android không có sẵn CCM. Không chép mã AGPL |
| SPP trước, BLE dự phòng | Gadgetbridge nối Band 9 bằng SPP, AstroBox bằng BLE FE95. Cả hai cùng khung V2. App nhớ cách đã chạy được |
| Lấy fingerprint từ danh sách app của vòng tay | Không phải tự tính chữ ký `.rpk` |
| Nhả kết nối khi rời tab | Kết nối thẳng giữ vòng tay độc quyền. Dịch vụ bản đồ và Mi Fitness cần dùng lại |
| Giữ cách AstroBox + SDK làm phụ | Cho ai muốn giữ Mi Fitness chạy song song |
| Kotlin + Compose trong tab Flutter | Theo yêu cầu viết bằng Kotlin, vẫn giữ thanh tab Flutter sẵn có |
| Thẻ Mi Band luôn ở đầu tab, hình vòng tay vẽ lại đúng màn vòng tay | Giống trang thiết bị của Mi Fitness / Zepp: nhìn là biết đã kết nối chưa, vòng tay đang hiện gì, cần bấm gì |
| Một nút chính theo tình huống, logic tách ở `BandStatus` | Người dùng không phải đọc nhiều thẻ để biết bước tiếp theo; kiểm thử được bằng unit test |
| Gộp "Dẫn đường" và "Bản đồ trên Mi Band" thành một nút bắt đầu | Người dùng không cần phân biệt hai chế độ; tắt mở Google Maps ở Cài đặt nếu muốn |
| Việc một lần → danh sách thiết lập tự ẩn; tuỳ chọn → màn Cài đặt riêng | Trang chính chỉ còn việc hằng ngày, kiểu Pixel Watch / Google Maps |

## 27. Dịch vụ miễn phí đang dùng

| Dịch vụ | Dùng cho | Lưu ý |
|---|---|---|
| OSRM của FOSSGIS (`routing.openstreetmap.de`) | Tính tuyến (car/bike/foot) | Dùng hợp lý: chỉ gọi lúc bắt đầu và khi lệch tuyến, cách nhau ≥ 15 giây |
| Nominatim (`nominatim.openstreetmap.org`) | Tìm toạ độ theo tên (dự phòng) | ≤ 1 yêu cầu/giây, có User-Agent riêng |
| CARTO Voyager / Dark Matter | Nền bản đồ (sáng / tối; không nhãn cho vòng tay, có tên đường `@2x` cho điện thoại) | Miễn phí cho dùng cá nhân, phi thương mại. Cache 14 ngày, ≤ 80 MB. Ghi công © OpenStreetMap © CARTO trên ảnh |
| Google Maps | Link chia sẻ, chữ chỉ dẫn | Chỉ đọc link và thông báo trên máy, không gọi API của Google |
| SDK xms-wearable 1.4 (Xiaomi) | Kênh điện thoại ↔ vòng tay qua Mi Fitness (chỉ cách cũ) | Không phân phối lại. Mỗi nhà phát triển tự tải |
| Kết nối thẳng | Kênh điện thoại ↔ vòng tay | Không gọi dịch vụ mạng nào. Auth key chỉ ở trên máy |

Nếu phát hành thương mại: cần xem lại điều khoản của CARTO và FOSSGIS, hoặc tự dựng máy chủ OSRM và ô bản đồ.

## 28. Giới hạn và trạng thái kiểm chứng

**Đã kiểm chứng trên máy tính:**
- 106/106 unit test qua (gồm nhận ra chia sẻ "tiến độ chuyến đi" và chế độ theo Google Maps, chưa có key thì bước 4 chọn file log, trạng thái thẻ Mi Band, danh sách thiết lập, xin quyền khi kiểm tra quyền lỗi, tự thử lại khi chưa thấy vòng tay, tự chuyển sang nối thẳng): luồng kết nối thẳng với vòng tay giả lập, kênh Mi Fitness với dịch vụ giả lập,
  bảng màu 16 màu, chủ đề sáng/tối, cài đặt màn hình (lưu/đọc JSON), luật rung Tắt / Khi sắp rẽ / Mọi mốc,
  logic "chỉ tự mở app vòng tay một lần" và các tin `bye` / `stop` / `cfg`;
- build APK dev, trong đó có `assets/band/neuroloop-map.rpk` và các quyền Bluetooth;
- giao diện tab Navi mới chạy trên máy ảo Pixel 8 Pro (chưa có Mi Fitness, nên chỉ xem được trạng thái "Chưa kết nối"): thẻ Mi Band, thiết lập lần đầu, ô điểm đến, màn Cài đặt, nút Back, chạm hình vòng tay mở Tùy chỉnh;
- build `.rpk` bằng aiot-toolkit 2.0.5, ký bằng chứng chỉ keystore debug.

**Chưa kiểm chứng trên thiết bị thật:**
- **Kết nối thẳng với Mi Band 9 thật.** Vòng tay giả lập làm theo thông số cộng đồng, nhưng một số chi tiết chưa
  được xác nhận trên máy thật:
  - Band 9 nhận SPP hay chỉ nhận BLE;
  - seq của khung DATA đầu tiên;
  - vòng tay có nhận `.rpk` ký debug không;
  - định dạng log của từng phiên bản Mi Fitness.
- Theo Gadgetbridge, Band 9 bỏ tin gửi tới app đang mở trước khi có 20/6. App đã chờ `{"t":"hi"}` rồi mới gửi khung.
- Kết nối qua Mi Fitness. Kênh interconnect có thể cần Xiaomi cấp phép, tuỳ phiên bản Mi Fitness.
- Hiển thị ảnh từ `internal://files` trên Mi Band 9, giữ sáng màn hình, tốc độ gửi khung thực tế.
- Định dạng thông báo Google Maps trên từng phiên bản.
- Đoạn gọi SDK Xiaomi viết theo đúng chữ ký hàm trong dự án MiNavigateRing (MIT). Nó chỉ được biên dịch khi đã
  có file `.aar`.

**Giới hạn đã biết:**
- Tuyến trên vòng tay do OSRM vẽ qua các điểm của lộ trình Google, không phải polyline gốc của Google.
- Xe máy tính tuyến như ô tô, vì OSRM không có hồ sơ xe máy.
- Mi Fitness quốc tế (3.60.0i) không chuyển tin cho NeuroLoop vì app chưa được Xiaomi duyệt, nên thực tế dẫn đường đi
  bằng nối thẳng: Mi Fitness phải buộc dừng trong suốt lúc dẫn đường. Vượt được giới hạn này chỉ có cách root + LSPosed
  (MiWearBridge), không dùng cho người dùng thường.
- **Kênh Mi Fitness tự viết chưa thử trên máy thật.** Mã giao dịch và cách đóng gói Parcel suy ra từ thứ tự hàm AIDL mà
  WatchSDK dựng lại. Nếu Mi Fitness đổi giao diện thì kênh này hỏng. Khi đó đặt file AAR chính thức (mục 13) hoặc bật nối
  thẳng. MiWearBridge cho rằng Mi Fitness quốc tế có thể chặn app chưa được Xiaomi duyệt (bond); điều này chưa kiểm chứng.
  Trên HyperOS, dịch vụ *Xiaomi Interconnectivity* có thể giữ Bluetooth; app không tự xử lý trường hợp này.
- Auth key đổi khi ghép đôi lại vòng tay: phải xuất log và chọn lại file.
- Đây không phải cách chính thức của Xiaomi. Bản cập nhật firmware có thể đổi giao thức.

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
- [Gadgetbridge: thiết bị Xiaomi](https://gadgetbridge.org/gadgets/wearables/xiaomi/) ·
  [#2991 key trong log Mi Fitness](https://codeberg.org/Freeyourgadget/Gadgetbridge/issues/2991) ·
  [#7218](https://codeberg.org/Freeyourgadget/Gadgetbridge/issues/7218) /
  [PR #7204](https://codeberg.org/Freeyourgadget/Gadgetbridge/pulls/7204) /
  [PR #7250](https://codeberg.org/Freeyourgadget/Gadgetbridge/pulls/7250): nhắn tin với app trên vòng tay
- [AstroBox-NG](https://github.com/AstralSightStudios): định nghĩa proto `wear*.proto`, luồng cài quick app (AGPL, chỉ tham khảo thông số)
- [BandNav](https://minhngoc2512.github.io/bandnav/): quy trình người dùng "xuất log Mi Fitness → nối thẳng"
- [OpenMemeBand](https://github.com/TouchTechClub/openmemeband) (MIT): companion mã nguồn mở cho Band 9/10, lấy key từ zip
  log Mi Fitness, cài quick app qua SPP (20/1 → 22/0 loại 64 → 20/2); xác nhận vòng tay nhận `.rpk` ký chứng chỉ tự tạo
- [WatchSDK](https://github.com/A5245/WatchSDK): dựng lại giao diện AIDL của dịch vụ `XMS_WEARABLE_SERVICE` (bind qua Mi Fitness)
- [MiWearBridge](https://github.com/batareya16/MiWearBridge) · [Wearable-Debug](https://github.com/A5245/Wearable-Debug):
  menu Debug ẩn của Mi Fitness, cơ chế "bond" (module Xposed, cần root; chỉ tham khảo)
- Các app gửi qua Mi Fitness: [MiNavigateRing](https://github.com/1474282816/MiNavigateRing) ·
  [mi-band9-gaodenav](https://github.com/1roundtrip/mi-band9-gaodenav) · [VelaWatchNav](https://github.com/liliuli808/VelaWatchNav) ·
  [band-remote](https://github.com/Re-fanren/band-remote)
- [Vela FAQ](https://iot.mi.com/vela/quickapp/zh/guide/other/faq.html): chữ ký app điện thoại phải trùng chữ ký `.rpk`; menu Debug "Install third app"
- Thiết kế và kế hoạch: `docs/superpowers/specs/2026-12-21-miband-direct-link-design.md`,
  `docs/superpowers/plans/2026-12-21-miband-direct-link.md`
