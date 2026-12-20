# Alarm Clock Kotlin Guide — Implementation Plan

> Thực thi: native (Claude tự làm trong phiên, chủ dự án đã bảo "viết đi").

**Goal:** Viết bộ tài liệu `docs/alarm-clock-guide/` hướng dẫn tự code màn đồng hồ báo thức (Pomodoro + Ngủ ngắn) bằng Kotlin/Compose/Hilt, với code đã build thử.

**Architecture:** Code tham chiếu được viết và build trong bản sao dự án (scratchpad), sau đó chép nguyên văn vào Phần III của tài liệu. Phần I/II giải thích khái niệm, lấy ví dụ từ chính code đó.

**Spec:** `docs/superpowers/specs/2026-12-20-alarm-clock-kotlin-guide-design.md`

## Global Constraints
- Kotlin 1.8.22, Compose Compiler 1.4.8, BOM 2023.06.01, AGP 8.2.2, Gradle 8.7; minSdk 24 → không dùng `java.time`.
- Hilt 2.46.1 (kapt), hilt-navigation-compose 1.0.0, lifecycle 2.6.2, datastore-preferences 1.0.0.
- Không sửa code trong `app/` của repo.
- Tiếng Việt, mọi khái niệm Kotlin có đối chiếu Dart.

## Review Focus
1. Máy khởi động lại khi đang có hẹn → BootReceiver hẹn lại; nếu đã quá giờ → reo ngay (test `RescheduleOnBoot`).
2. Tạm dừng rồi tiếp tục Pomodoro → thời gian còn lại giữ nguyên, không bị trừ thời gian đã dừng (test ViewModel/use case với FakeClock).
3. Bấm +5 phút / Báo lại khi đang reo → dừng chuông và hẹn lại đúng `now + 5 phút`.
4. Chu kỳ Pomodoro: phiên tập trung thứ N → nghỉ dài, sau nghỉ dài quay về phiên 1 (test `PomodoroCycleTest`).
5. Thiếu quyền exact alarm / full-screen / thông báo → màn hình chỉ rõ và mở đúng trang cài đặt, không crash.

## Tasks
1. **Gradle + Hilt + Application** trên bản sao → build xanh.
2. **Domain** (model, interface, use case, PomodoroCycle) + unit test → `testDevDebugUnitTest` xanh.
3. **Data** (DataStore, repository, AndroidAlarmScheduler, Hilt module) → build xanh.
4. **System** (receiver, service, ringtone, notification, activity reo, boot, manifest) → build xanh.
5. **Presentation** (ViewModel + test, UI Compose) → build + test xanh.
6. **Bridge + Flutter** (PlatformView, MainActivity, tab Dashboard) → `flutter build apk --debug --flavor dev` xanh.
7. **Tài liệu**: README, 00, Phần I (01–04), Phần II (05–09), Phần III (10–15, code chép từ bản sao), 16–18.
8. **Soát lại**: link chéo, code trong tài liệu khớp bản đã build, tiếng Việt.
