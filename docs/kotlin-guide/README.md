# Học Kotlin từ con số 0 → Dashboard Jetpack Compose trong NeuroLoop

Bộ tài liệu này dành cho người **đã biết Flutter/Dart** và muốn:

1. Học Kotlin từ đầu (có so sánh với Dart cho dễ nhớ).
2. Hiểu Kotlin được tích hợp vào Flutter như thế nào (MethodChannel, PlatformView).
3. **Viết màn Dashboard bằng Kotlin thuần (Jetpack Compose)** và nhúng vào app Flutter hiện tại.

Mọi ví dụ bám sát code thật trong repo (đường dẫn dạng `app/android/...`).

## Mục lục

| # | Tài liệu | Bạn sẽ học được |
|---|----------|-----------------|
| 00 | [Chuẩn bị môi trường](00-chuan-bi-moi-truong.md) | Cài Android Studio, chạy thử Kotlin, mở đúng project |
| 01 | [Kotlin cơ bản](01-kotlin-co-ban.md) | Biến, kiểu, null-safety, if/when, vòng lặp, hàm |
| 02 | [Class & OOP](02-class-va-oop.md) | class, data class, object, interface, sealed, enum, extension |
| 03 | [Collections & Lambda](03-collections-va-lambda.md) | List/Map, map/filter, lambda, scope functions |
| 04 | [Coroutines & Flow](04-coroutines-va-flow.md) | Bất đồng bộ (tương đương Future/Stream của Dart) |
| 05 | [Android cơ bản](05-android-co-ban.md) | Activity, Context, Manifest, Gradle, vòng đời |
| 06 | [Jetpack Compose](06-jetpack-compose.md) | UI khai báo — "Flutter widget" của Android |
| 07 | [State trong Compose](07-state-trong-compose.md) | remember, mutableStateOf, state hoisting, ViewModel |
| 08 | [Tích hợp Flutter ↔ Kotlin](08-tich-hop-flutter-kotlin.md) | MethodChannel, EventChannel, đọc code sẵn có của bạn |
| 09 | [Nhúng Compose vào Flutter](09-nhung-compose-vao-flutter.md) | PlatformView + ComposeView, kiến trúc, đánh đổi |
| 10 | [**Thực hành: Dashboard bằng Compose**](10-thuc-hanh-dashboard-compose.md) | Làm từng bước, có code đầy đủ |
| 11 | [Lỗi thường gặp](11-loi-thuong-gap.md) | Cách xử lý khi build/runtime lỗi |
| 12 | [Lộ trình & bài tập](12-lo-trinh-va-bai-tap.md) | Học theo tuần, bài tập có đáp án gợi ý |

## Lộ trình đọc đề xuất

```
Chưa biết Kotlin gì:   00 → 01 → 02 → 03 → 04 → 05 → 06 → 07 → 08 → 09 → 10
Đã biết Kotlin:        05 → 06 → 07 → 08 → 09 → 10
Chỉ cần làm Dashboard: 08 (đọc lướt) → 09 → 10   (gặp chỗ lạ thì quay lại 06–07)
```

## Bức tranh tổng thể

```
┌───────────────────────── App NeuroLoop (1 Activity) ─────────────────────────┐
│  Flutter (Dart)                                                              │
│  ├─ Books / PDF / Habits / Settings ........ giữ nguyên bằng Flutter         │
│  └─ Tab Dashboard                                                            │
│        └─ AndroidView(viewType: 'neuroloop/dashboard')   ← cầu nối (Dart)    │
│              │  PlatformView                                                 │
│  ────────────┼────────────────────────────────────────────────────────────── │
│  Kotlin      ▼                                                               │
│        DashboardPlatformView  ──► ComposeView                                │
│                                     └─ DashboardScreen()  ← 100% Kotlin UI   │
│                                           └─ AlarmManagerHelper (Kotlin)     │
└──────────────────────────────────────────────────────────────────────────────┘
```

Điểm mấu chốt: Flutter vẫn là "vỏ" (điều hướng, tab bar, các màn khác). **Bên trong tab Dashboard** là một vùng UI Android thật do Jetpack Compose vẽ, logic đặt báo thức gọi thẳng `AlarmManagerHelper` (Kotlin), không đi vòng qua Dart/Bloc.

## Lưu ý quan trọng

- Compose **chỉ chạy trên Android**. Trên iOS/web/desktop tab Dashboard cần fallback về widget Flutter cũ (tài liệu 10 hướng dẫn cách giữ lại).
- Tài liệu viết theo phiên bản dự án hiện tại: Flutter 3.41, Kotlin **1.8.22**, AGP 8.2.2, Gradle 8.7. Các phiên bản thư viện Compose được chọn tương thích với Kotlin 1.8.22 (xem 10, mục "Phiên bản").
- Code Kotlin + Gradle trong tài liệu 10 đã được build thử trên một bản sao của dự án (`flutter build apk --debug --flavor dev -t lib/main/main_dev.dart` thành công). Chưa chạy thử trên thiết bị, nên hãy làm theo checklist ở Bước 9.
- Repo `app/` **chưa bị sửa gì**: đây là tài liệu để bạn tự gõ vào dự án và học.
- Lệnh chạy app luôn cần entrypoint: `flutter run --flavor dev -t lib/main/main_dev.dart`.
