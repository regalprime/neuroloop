# 18 — Bài tập mở rộng

Làm xong bài 16 là bạn có một tính năng chạy được. Các bài dưới đây đưa bạn từ "làm theo" sang "tự thiết kế". Mỗi bài ghi rõ **lớp nào phải sửa** — nếu bạn phải sửa lớp không nằm trong danh sách, hãy dừng lại và nghĩ xem kiến trúc có đang bị phá không.

Độ khó: ★ dễ · ★★ vừa · ★★★ khó

## ★ 1. Tiếng Anh
Tạo `res/values-en/strings_alarm_clock.xml` dịch toàn bộ chuỗi. Đổi ngôn ngữ máy sang English để kiểm tra.
- Sửa: chỉ `res/`.

## ★ 2. Preset tuỳ chỉnh được
Cho phép người dùng giữ (long-press) một nút preset để đổi số phút. Lưu danh sách preset trong DataStore.
- Sửa: `domain` (thêm `napPresets: Flow<List<Int>>` vào `TimerRepository` + use case lưu), `data` (mapper — gợi ý: lưu chuỗi `"10,15,20"`), `presentation` (UiState, Event, `NapPanel` dùng `Modifier.combinedClickable`).
- Test: round-trip mapper; use case từ chối số ngoài 1..180.

## ★★ 3. Chọn nhạc chuông
Thêm mục "Âm báo" mở bộ chọn nhạc hệ thống (`RingtoneManager.ACTION_RINGTONE_PICKER`), lưu URI, `RingtonePlayer` dùng URI đó.
- Sửa: `domain` (cài đặt mới), `data`, `system/RingtonePlayer`, `presentation` (launcher `StartActivityForResult`).
- Suy nghĩ: URI hỏng (người dùng xoá file nhạc) thì sao? (`RingtonePlayer` đã có `runCatching` — kiểm tra lại nó rơi về đâu.)

## ★★ 4. Tăng dần âm lượng
Chuông bắt đầu nhỏ, to dần trong 30 giây (dễ chịu hơn khi ngủ trưa). Gợi ý: `mediaPlayer.setVolume(v, v)` trong một coroutine của service.
- Sửa: chỉ `system/`.

## ★★ 5. Thống kê Pomodoro bằng Room
Ghi lại mỗi phiên tập trung hoàn thành (thời điểm, số phút). Hiện "Hôm nay: 6 phiên · 2 giờ 30 phút" trên tab Pomodoro.
- Thêm thư viện: Room **2.6.1** (hợp Kotlin 1.9.24, dùng `kapt` như Hilt).
- Sửa: `domain` (model `FocusRecord`, interface `FocusHistoryRepository`, sửa `OnAlarmFiredUseCase` ghi nhận khi phase FOCUS xong), `data` (Entity, Dao, Database, Impl), `di`, `presentation`.
- Test: `OnAlarmFiredUseCase` ghi đúng 1 bản ghi khi hết FOCUS, 0 khi hết BREAK (dùng `FakeFocusHistoryRepository`).

## ★★ 6. Hiện đếm ngược trên notification khi đang chạy
Khi đang Running, hiện một notification thường trực (mức LOW) với đồng hồ đếm ngược của hệ thống: `NotificationCompat.Builder.setUsesChronometer(true).setChronometerCountDown(true).setWhen(endAt)`. Hệ thống tự đếm — không cần service.
- Sửa: `domain/platform` (interface mới `OngoingTimerNotifier`), `system`, các use case start/stop/pause.

## ★★ 7. Widget màn hình chính "Ngủ 20 phút"
Một nút trên màn hình chính, chạm là bắt đầu ngủ 20 phút — không cần mở app. Gợi ý: `AppWidgetProvider` gửi broadcast tới một receiver gọi `StartNapUseCase`. (Hoặc Jetpack Glance — cần Kotlin mới hơn.)

## ★★★ 8. Direct boot
Hiện tại: khởi động lại máy mà **chưa mở khoá**, báo thức đã quá giờ không reo (bài 07, mục 5). Sửa bằng cách:
- Đánh dấu receiver `android:directBootAware="true"`, nhận thêm `LOCKED_BOOT_COMPLETED`.
- Lưu bản sao mốc giờ vào **device-protected storage** (`context.createDeviceProtectedStorageContext()`).
- Suy nghĩ: lớp nào nên biết chuyện "có hai nơi lưu"? (Gợi ý: không phải domain.)

## ★★★ 9. Nâng cấp lên Kotlin 2.x + KSP
Sau bước 10 dự án ở Kotlin 1.9.24 + kapt. Flutter khuyên Kotlin ≥ 2.1 và AGP ≥ 8.6; kapt cũng đang được thay bằng KSP (nhanh gấp đôi). Nâng cấp:
1. Kotlin 2.0+ trong `settings.gradle`, AGP ≥ 8.6 (Flutter đã cảnh báo), Gradle tương ứng.
2. Thay `composeOptions { kotlinCompilerExtensionVersion }` bằng plugin `org.jetbrains.kotlin.plugin.compose`.
3. Thay `kapt` bằng **KSP** cho Hilt (Hilt ≥ 2.48): plugin `com.google.devtools.ksp`, đổi `kapt "...hilt-compiler"` thành `ksp "..."`, xoá khối `kapt { }`.
4. Nâng Compose BOM → dùng được `HorizontalDivider`, `SegmentedButton`, `LifecycleResumeEffect` (thay cho `DisposableEffect` + observer ở bài 14).
5. Chạy lại **toàn bộ** unit test + checklist bài 16.

Đây là một việc riêng, nên làm trên một nhánh git riêng, và kiểm tra **mọi** tính năng Kotlin khác của app (PDF, Navigation Mi Band) — chúng cũng bị ảnh hưởng.

## ★★★ 10. UI test Compose
Viết test bấm nút "20 phút" và kiểm tra vòng tròn hiện "20:00", dùng `createComposeRule()` với `AlarmClockScreen` + state giả (không cần Hilt vì Screen là stateless). Chạy trên emulator (`androidTest/`).

---

Quay lại [mục lục](README.md).
