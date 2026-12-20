# 16 — Chạy thử & checklist trên máy thật

Unit test (bài 09) chứng minh **logic** đúng. Bài này chứng minh **điện thoại thật** reo đúng — thứ không test tự động nào làm thay được. Làm hết checklist trước khi tin vào báo thức của mình cho một giấc ngủ thật.

## 1. Chạy app

```powershell
cd app
flutter run --flavor dev -t lib/main/main_dev.dart
```

Sửa Kotlin xong phải **dừng hẳn (q) và chạy lại** — hot reload/hot restart chỉ nạp lại Dart.

## 2. Cấp quyền lần đầu

Mở tab Dashboard. Nếu thấy thẻ đỏ:

| Thẻ | Bấm "Cấp quyền" sẽ | Bạn làm |
|---|---|---|
| Báo thức & lời nhắc | mở trang "Alarms & reminders" | bật cho NeuroLoop Dev |
| Thông báo | hiện hộp thoại hệ thống (Android 13+) | Cho phép |
| Hiện toàn màn hình | mở trang "Full screen notifications" (Android 14+) | bật |

Quay lại app → thẻ tự biến mất (nhờ `ON_RESUME` → `RefreshPermissions`).

**Xiaomi (MIUI/HyperOS)** — làm thêm (bài 07, mục 11):
- [ ] Tiết kiệm pin → **Không hạn chế**
- [ ] Tự khởi chạy → **Bật**
- [ ] Thông báo → Màn hình khoá & Thông báo nổi → **Bật**
- [ ] Khoá app trong đa nhiệm

## 3. Checklist chức năng

Đánh dấu từng dòng. Mẹo: dùng **1 phút** (ô tuỳ chỉnh, bấm − về 1) để không phải chờ lâu.

### Ngủ ngắn
- [ ] Bấm "10 phút" → vòng tròn hiện `10:00` và bắt đầu đếm; dòng "Sẽ reo lúc …" đúng giờ.
- [ ] Status bar có icon ⏰ (nhờ `setAlarmClock`). Kéo thanh thông báo xuống / mở Đồng hồ hệ thống thấy giờ báo thức kế tiếp.
- [ ] Bấm "+5 phút" → giờ reo lùi 5 phút.
- [ ] Bấm "Huỷ" → về lưới nút, icon ⏰ biến mất.
- [ ] Ô tuỳ chỉnh: kéo thanh trượt, bấm −/+; giới hạn 1 và 180.
- [ ] Tắt app hẳn, mở lại → ô tuỳ chỉnh nhớ số phút lần trước.

### Reo — các tình huống quan trọng nhất
Đặt 1 phút rồi:
- [ ] **A. Đang mở app:** hết giờ → chuông + rung, thông báo nổi có nút "Báo lại 5 phút" / "Tắt"; màn chính chuyển sang "Dậy thôi!".
- [ ] **B. App ở nền (về màn hình chính):** vẫn reo, thông báo nổi.
- [ ] **C. Khoá máy, màn hình tắt:** màn hình **tự bật**, hiện màn reo đen có giờ lớn, nút Tắt / Báo lại. *(Nếu chỉ thấy thông báo trên màn khoá → thiếu quyền full-screen.)*
- [ ] **D. Vuốt app khỏi đa nhiệm** rồi khoá máy: vẫn reo như C.
- [ ] **E. Máy để chế độ Im lặng / Rung:** vẫn có tiếng (theo âm lượng **Báo thức**).
- [ ] **F. Bấm "Tắt" trên notification:** chuông dừng, màn reo (nếu đang mở) tự đóng, màn chính về Idle.
- [ ] **G. Bấm "Báo lại 5 phút":** chuông dừng, 5 phút sau reo lại.
- [ ] **H. Không bấm gì:** sau 10 phút chuông tự dừng; màn chính vẫn hiện "Dậy thôi!" chờ bạn bấm Tắt.

### Pomodoro
- [ ] Tab Pomodoro, Idle: vòng tròn hiện thời lượng Tập trung theo cài đặt; đổi cài đặt → con số đổi theo.
- [ ] Đặt Tập trung = 1, Nghỉ ngắn = 1, Số phiên = 2 để thử nhanh.
- [ ] Bắt đầu → "Tập trung · Phiên 1/2", chấm ○○.
- [ ] Tạm dừng → số đứng yên, icon ⏰ biến mất; chờ 30 giây → Tiếp tục → thời gian còn lại **không** bị trừ 30 giây.
- [ ] Hết giờ → reo; màn reo có nút "Bắt đầu Nghỉ ngắn". Bấm → đếm Nghỉ ngắn.
- [ ] Hết Nghỉ ngắn → "Bắt đầu Tập trung" → "Phiên 2/2", chấm ●○.
- [ ] Hết phiên 2 → nút là "Bắt đầu **Nghỉ dài**". Sau Nghỉ dài → quay về Phiên 1.
- [ ] "Bỏ qua" khi đang chạy → nhảy phase kế tiếp ngay.
- [ ] Đang Pomodoro, sang tab Ngủ ngắn bấm "20 phút" → hộp thoại "Thay phiên đang chạy?" → Huỷ giữ nguyên; Thay thế → bắt đầu ngủ.

### Bền vững
- [ ] **Khởi động lại máy** khi đang hẹn 5 phút → mở khoá → vẫn reo đúng giờ (BootReceiver).
- [ ] Khởi động lại khi đang hẹn 2 phút, **đợi 3 phút rồi mới mở khoá** → reo gần như ngay sau khi mở khoá.
- [ ] Đổi theme Flutter sáng/tối (Settings) → quay lại tab Dashboard thấy màn đồng hồ đổi theme theo.
- [ ] Chuyển qua các tab Flutter khác rồi quay lại → phiên đang chạy vẫn hiện đúng.

### Doze (tuỳ chọn, cho người kỹ tính)
Ép máy vào Doze bằng adb khi đang hẹn 2 phút:
```powershell
adb shell dumpsys deviceidle force-idle
```
- [ ] Vẫn reo đúng giờ. Xong thì: `adb shell dumpsys deviceidle unforce`

## 4. Xem log khi có gì sai

```powershell
adb logcat -s AndroidRuntime:E ActivityManager:W AlarmManager:*
```

Kiểm tra alarm đã được hẹn chưa:
```powershell
adb shell dumpsys alarm | Select-String -Pattern "neuroloop" -Context 0,3
```
Tìm dòng có `ALARM_CLOCK` hoặc `RTC_WAKEUP` với tên gói `com.neuroloop.neuroloop.dev`.

## 5. Kết quả kiểm chứng của bộ tài liệu

Code trong Phần III đã được chạy trên một bản sao của dự án, môi trường Windows + JDK 21 + Flutter 3.41 + Kotlin 1.9.24:

| Kiểm tra | Kết quả |
|---|---|
| `gradlew :app:testDevDebugUnitTest` | ✅ 41/41 test đạt — 27 test mới của đồng hồ + 14 test có sẵn của Navigation |
| `flutter build apk --debug --flavor dev -t lib/main/main_dev.dart` | ✅ tạo được `app-dev-debug.apk` |
| Hilt tiêm vào BroadcastReceiver (kiểm tra bytecode bằng `javap`) | ✅ `AlarmTriggerReceiver.onReceive` gọi `Hilt_AlarmTriggerReceiver.onReceive` ngay đầu hàm |
| Chạy trên điện thoại thật | **chưa** — làm theo checklist trên |

Nếu một mục trên checklist không đạt, xem [17 — Lỗi thường gặp](17-loi-thuong-gap.md).
