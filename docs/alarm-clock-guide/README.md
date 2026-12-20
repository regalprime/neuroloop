# Đồng hồ báo thức bằng Kotlin — từ người mới đến kiến trúc doanh nghiệp

Bộ tài liệu này hướng dẫn bạn **tự tay** biến tab **Dashboard** của NeuroLoop thành một màn **đồng hồ báo thức** viết hoàn toàn bằng Kotlin, có hai chế độ:

| Chế độ | Dùng khi | Thao tác |
|---|---|---|
| **Ngủ ngắn** | Chợp mắt 10–90 phút | Bấm **một nút** "20 phút" là xong — không phải chọn giờ |
| **Pomodoro** | Học / làm việc tập trung | Tập trung 25' → nghỉ 5' → … → nghỉ dài 15', thời lượng tự chỉnh |

Khi hết giờ, điện thoại **reo như đồng hồ thật**: chuông lặp + rung đến khi bạn tắt, màn hình bật lên **kể cả khi đang khoá máy**, có nút **Tắt / Báo lại 5 phút**.

> Bạn đã biết Flutter/Dart. Mọi khái niệm Kotlin trong bộ này đều có **khối đối chiếu Dart** bên cạnh, để bạn "dịch" từ cái đã biết sang cái mới.

---

## Mục lục

### Phần 0 — Bức tranh
| # | Bài | Bạn sẽ hiểu |
|---|---|---|
| 00 | [Tổng quan tính năng](00-tong-quan-tinh-nang.md) | Màn hình, luồng người dùng, máy trạng thái, các mảnh ghép |

### Phần I — Kotlin cho người biết Dart
| # | Bài | Bạn sẽ hiểu |
|---|---|---|
| 01 | [Kotlin nền tảng](01-kotlin-nen-tang.md) | `val/var`, null-safety, hàm, `when`, mọi thứ là biểu thức |
| 02 | [Mô hình dữ liệu](02-kotlin-mo-hinh-du-lieu.md) | `data class`, `sealed interface`, `enum`, `object`, `companion`, extension |
| 03 | [Hàm bậc cao & Collection](03-kotlin-ham-bac-cao-collection.md) | Lambda, `let/apply/also`, `map/filter/chunked`, `runCatching` |
| 04 | [Coroutines & Flow](04-coroutines-flow.md) | `suspend`, scope, `Flow/StateFlow/Channel`, `combine`, `stateIn` |

### Phần II — Kiến trúc & nền tảng Android
| # | Bài | Bạn sẽ hiểu |
|---|---|---|
| 05 | [Clean Architecture + MVVM](05-kien-truc-clean-mvvm.md) | Vì sao chia lớp, quy tắc phụ thuộc, luồng dữ liệu một chiều |
| 06 | [Dependency Injection với Hilt](06-dependency-injection-hilt.md) | DI tự viết tay → Hilt làm hộ bạn những gì |
| 07 | [Hệ thống báo thức Android](07-he-thong-bao-thuc-android.md) | AlarmManager, Receiver, Foreground Service, full-screen, Doze, quyền |
| 08 | [Compose + ViewModel](08-compose-va-viewmodel.md) | UiState, Event, Effect, Route/Screen, side-effect |
| 09 | [Kiểm thử](09-kiem-thu.md) | Fake, `runTest`, test use case & ViewModel |

### Phần III — Thực hành từng bước
| # | Bước | Kết quả kiểm tra được |
|---|---|---|
| 10 | [Gradle + Hilt](10-buoc-1-gradle-hilt.md) | App vẫn chạy như cũ, Hilt đã bật |
| 11 | [Domain](11-buoc-2-domain.md) | 17 unit test domain xanh |
| 12 | [Data](12-buoc-3-data.md) | Test lưu/đọc DataStore xanh |
| 13 | [Hệ thống reo](13-buoc-4-he-thong-reo.md) | Build xanh, manifest đủ khai báo |
| 14 | [Giao diện](14-buoc-5-giao-dien.md) | Preview hiện trong Android Studio, test ViewModel xanh |
| 15 | [Nhúng vào Flutter](15-buoc-6-nhung-vao-flutter.md) | Tab Dashboard hiện màn Đồng hồ |
| 16 | [Chạy thử & checklist](16-chay-thu-va-checklist.md) | Báo thức reo khi khoá máy, sau khi khởi động lại… |

### Phụ lục
| # | Bài |
|---|---|
| 17 | [Lỗi thường gặp](17-loi-thuong-gap.md) |
| 18 | [Bài tập mở rộng](18-bai-tap-mo-rong.md) |

---

## Lộ trình đọc

```
Mới hoàn toàn với Kotlin:   00 → 01 → 02 → 03 → 04 → 05 → 06 → 07 → 08 → 09 → 10 … 16
Đã đọc docs/kotlin-guide/:  00 → 02 → 04 → 05 → 06 → 07 → 08 → 09 → 10 … 16
Chỉ muốn làm cho chạy:      00 → 10 … 16   (gặp chữ lạ thì tra lại Phần I/II)
```

Mỗi bài Phần I/II mất khoảng 45–90 phút nếu bạn **gõ lại ví dụ** (khuyên làm vậy). Phần III mất 1–2 buổi mỗi bước.

## Bức tranh tổng thể

```
┌────────────────────────────── App NeuroLoop ──────────────────────────────┐
│ Flutter (Dart)                                                            │
│   Tab Dashboard ─► AlarmClockView ─► AndroidView('neuroloop/alarm_clock') │
│ ─────────────────────────────────────┬─────────────────────────────────── │
│ Kotlin                               ▼                                    │
│   bridge/       AlarmClockViewFactory → ComposeView                       │
│   presentation/ AlarmClockRoute ⇄ AlarmClockViewModel (Hilt)              │
│                        │ gọi use case            ▲ đọc Flow               │
│   domain/       StartNapUseCase, PomodoroCycle…  │ (Kotlin thuần)         │
│                        │ qua interface           │                        │
│   data/         TimerRepositoryImpl ──► DataStore (file trên máy)         │
│   system/       AndroidAlarmScheduler ──► AlarmManager.setAlarmClock()    │
│                                                                           │
│   … đến giờ …   AlarmTriggerReceiver → AlarmRingingService (chuông+rung)  │
│                                      → AlarmRingingActivity (khoá máy)    │
└───────────────────────────────────────────────────────────────────────────┘
```

## Quan hệ với tài liệu cũ

- [`docs/kotlin-guide/`](../kotlin-guide/README.md): Kotlin cơ bản, Compose, MethodChannel, PlatformView. Bộ này **dẫn link** sang đó cho phần nền, không chép lại.
- [`docs/kotlin-guide/10-thuc-hanh-dashboard-compose.md`](../kotlin-guide/10-thuc-hanh-dashboard-compose.md) làm một Dashboard **đơn giản** (object + StateHolder). Bộ này **thay thế** hướng đó bằng kiến trúc đầy đủ. Nếu bạn đã tạo file `dashboard/DashboardUiState.kt` (đang rỗng), có thể xoá nó.
- [`docs/architecture/`](../architecture/README.md): kiến trúc Flutter của dự án (Clean Architecture, Bloc, get_it). Bài 05, 06, 08 đối chiếu trực tiếp với các bài đó.

## Phiên bản & trạng thái kiểm chứng

| Thành phần | Phiên bản |
|---|---|
| Flutter | 3.41 (compileSdk 36, minSdk 24) |
| Kotlin / AGP / Gradle | **1.9.24** (nâng từ 1.8.22 ở bước 10) / 8.2.2 / 8.7 |
| Compose Compiler / BOM | 1.5.14 / 2023.06.01 |
| Hilt (kapt) | 2.46.1 |
| Lifecycle / DataStore | 2.6.2 / 1.0.0 |

- Toàn bộ code Phần III đã được gõ vào **một bản sao của dự án** và chạy `gradlew :app:testDevDebugUnitTest` (unit test) cùng `flutter build apk --debug --flavor dev` — xem kết quả cụ thể ở [16](16-chay-thu-va-checklist.md).
- Code **chưa được chạy trên điện thoại thật**: hành vi reo khi khoá máy, Doze, MIUI phải kiểm theo checklist ở bài 16.
- Code trong `app/` của repo **chưa bị sửa gì** — bạn tự gõ để học.
- Lệnh chạy app luôn cần entrypoint: `flutter run --flavor dev -t lib/main/main_dev.dart`.
