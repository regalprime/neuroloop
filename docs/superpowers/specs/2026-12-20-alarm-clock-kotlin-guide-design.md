# Thiết kế: Màn đồng hồ báo thức (Pomodoro + Ngủ ngắn) & bộ tài liệu học Kotlin

Ngày: 2026-12-20 · Trạng thái: đã duyệt, đã thực hiện (xem mục 11 — thay đổi so với bản duyệt)

## 1. Mục đích & lý do

Thay tab **Dashboard** (hiện là `DashboardView` Flutter + `AlarmBloc`, gọi Kotlin qua MethodChannel
`com.neuroloop.neuroloop/alarm`) bằng một **màn đồng hồ báo thức viết hoàn toàn bằng Kotlin/Jetpack Compose**,
có 2 chế độ:

1. **Pomodoro**: tập trung / nghỉ ngắn / nghỉ dài, thời lượng tự chỉnh.
2. **Ngủ ngắn**: chủ nhân hay chợp mắt ngắn → bấm một nút "báo sau N phút" là xong, không phải chọn giờ như app báo thức thường.

Sản phẩm của việc này **là một thư mục tài liệu**, không phải code trong app: chủ nhân dự án là người mới học Kotlin
(đã biết Flutter/Dart) và muốn **tự gõ** theo hướng dẫn. Tài liệu phải:

- hướng dẫn rất chi tiết, từng bước, có code đầy đủ;
- dùng kiến trúc chuẩn doanh nghiệp (cách một senior Android dựng tính năng);
- giải thích Kotlin kỹ, **luôn kèm đối chiếu Dart** cho từng khái niệm.

## 2. Mục tiêu / Không làm / Phản mục tiêu

**Mục tiêu**
- Báo thức reo **như đồng hồ thật**: chuông lặp + rung cho đến khi tắt, hiện toàn màn hình kể cả khi khoá máy, có nút Tắt / Báo lại.
- Hẹn giờ sống sót khi app bị tắt và khi khởi động lại máy.
- Người đọc hiểu *vì sao* mỗi lớp tồn tại, không chỉ chép code.

**Không làm**
- Không nâng Kotlin/AGP/Gradle (giữ Kotlin 1.8.22, AGP 8.2.2, Gradle 8.7).
- Không dùng Room, không thống kê lịch sử phiên (để bài tập mở rộng).
- Không tách module Gradle.
- Không hỗ trợ iOS/web cho màn này (chỉ hiện thông báo "chỉ hỗ trợ Android").
- Không sửa code trong `app/` — chỉ viết tài liệu (giống `docs/kotlin-guide/`).

**Phản mục tiêu** (chạy được nhưng vẫn là thất bại)
- Báo thức không reo / reo trễ khi máy đang Doze hoặc màn hình khoá → người dùng ngủ quên.
- Chuông reo mãi không tắt được, hoặc tắt app là mất hẹn.
- Tài liệu chỉ là "copy đoạn này dán vào đây" mà không giải thích.
- Code trong tài liệu không build được với phiên bản của dự án.

## 3. Ràng buộc

- Kotlin **1.8.22**, Compose Compiler **1.4.8**, Compose BOM **2023.06.01** (đã có trong `app/android/app/build.gradle`).
- `minSdk = flutter.minSdkVersion` (Flutter 3.41 → 24): tránh `java.time` (cần 26) → thời gian lưu bằng `Long` epoch millis.
- `MainActivity` là `FlutterFragmentActivity`; manifest đang dùng `android:name="${applicationName}"` (FlutterApplication).
- Đã có mẫu nhúng Compose vào Flutter: `navigation/NavigationPlatformView.kt` + `lib/features/navigation/presentation/navigation_view.dart`.
- Đã có `docs/kotlin-guide/` (cơ bản Kotlin, Compose, Flutter↔Kotlin). Tài liệu mới **dẫn link** về đó cho phần nền, không chép lại.
- Máy của chủ dự án dùng hệ Xiaomi (Mi Band) → phải hướng dẫn tắt tối ưu pin / bật tự khởi chạy trên MIUI/HyperOS.

## 4. Các hướng đã cân nhắc

| Hướng | Mô tả | Đánh đổi | Kết luận |
|---|---|---|---|
| A | DI thủ công (`AppContainer`) + ViewModel + StateFlow + DataStore | Dễ hiểu, không "phép thuật"; nhưng doanh nghiệp ít dùng | Dùng làm **1 chương minh hoạ** để hiểu DI |
| **B** | Như A nhưng **Hilt** | Chuẩn ngành; thêm kapt, phải chọn Hilt 2.46.1 hợp Kotlin 1.8.22, thêm lớp Application | **Được chọn** |
| C | Tách module Gradle (`:core`, `:feature-alarm`) | Đúng app lớn nhưng thừa cho 1 tính năng trong vỏ Flutter | Loại |

Chủ dự án chọn **B**.

## 5. Hành vi tính năng

### 5.1 Quy tắc chung
- Tại một thời điểm chỉ có **một phiên đang chạy** (Pomodoro *hoặc* Ngủ ngắn). Bắt đầu phiên mới khi đang có phiên → hỏi xác nhận thay thế. *(quyết định của Claude)*
- Đếm ngược **không** chạy service nền: lưu `endAtMillis`; UI tự tính `còn lại = endAt − now` mỗi giây.
- Hẹn bằng `AlarmManager.setAlarmClock()` (ưu tiên cao nhất, miễn Doze, hiện icon báo thức trên status bar).
- Khởi động lại máy → `BootReceiver` đọc DataStore và hẹn lại; nếu giờ đã qua → reo ngay.

### 5.2 Ngủ ngắn
- Lưới nút preset: **10 · 15 · 20 · 25 · 30 · 45 · 60 · 90** phút → **bấm 1 lần là bắt đầu**.
- Thêm ô tuỳ chỉnh (1–180 phút, nút −/+ và kéo) + nút Bắt đầu.
- Khi chạy: vòng tròn đếm ngược, dòng "Sẽ reo lúc 14:32", nút **Huỷ** và **+5 phút**.
- Khi reo: **Tắt** / **Báo lại 5 phút**.
- Nhớ lựa chọn tuỳ chỉnh lần trước.

### 5.3 Pomodoro
- Cài đặt (lưu DataStore): Tập trung 25 (1–90), Nghỉ ngắn 5 (1–30), Nghỉ dài 15 (1–60), Số phiên trước nghỉ dài 4 (2–8).
- Chu kỳ: Tập trung → Nghỉ ngắn → … → sau phiên tập trung thứ N là Nghỉ dài → về 1.
- Có **Tạm dừng / Tiếp tục** (tạm dừng = huỷ alarm, lưu `remainingMillis`), **Bỏ qua phase**, **Dừng**.
- Hết phase → reo. Màn reo có: **Bắt đầu [phase kế tiếp]** / **Dừng Pomodoro**. Không tự chuyển phase (đã chốt).
- UI hiển thị phase hiện tại + chấm tiến độ "phiên 2/4".

### 5.4 Khi reo (dùng chung 2 chế độ)
- `AlarmTriggerReceiver` (nhận broadcast từ AlarmManager) → khởi động `AlarmRingingService` (foreground service).
- Service: phát chuông báo thức mặc định của máy (`AudioAttributes.USAGE_ALARM`, lặp) + rung; hiện notification có **full-screen intent** → `AlarmRingingActivity` (Compose, `setShowWhenLocked`, `setTurnScreenOn`).
- Tự dừng sau **10 phút** reo nếu không ai bấm *(quyết định của Claude — an toàn pin/âm lượng)*.
- Quyền cần hướng dẫn: `SCHEDULE_EXACT_ALARM` (đã có), `POST_NOTIFICATIONS` (đã có), `USE_FULL_SCREEN_INTENT` (Android 14 có thể phải bật tay), `FOREGROUND_SERVICE` + loại FGS phù hợp cho báo thức (xác minh trên tài liệu Android khi viết), `RECEIVE_BOOT_COMPLETED`, `VIBRATE`, `WAKE_LOCK`.
- Màn chính hiện **thẻ cảnh báo** khi thiếu quyền nào đó, bấm để mở đúng màn cài đặt.

## 6. Kiến trúc kỹ thuật

Clean Architecture + MVVM + Unidirectional Data Flow, DI bằng Hilt.

```
com.neuroloop.neuroloop/
├─ NeuroLoopApplication.kt          @HiltAndroidApp, extends FlutterApplication
└─ alarmclock/
   ├─ domain/                       Kotlin thuần, không import android.*
   │  ├─ model/      TimerSession (sealed), NapSession, PomodoroSession, PomodoroPhase, PomodoroSettings
   │  ├─ repository/ TimerRepository (interface)
   │  ├─ scheduler/  AlarmScheduler (interface)
   │  ├─ time/       Clock (interface) — để test được
   │  └─ usecase/    StartNap, ExtendNap, StartPomodoro, PauseTimer, ResumeTimer, SkipPhase,
   │                 StopTimer, SnoozeAlarm, AdvancePomodoro, PomodoroCycle (logic thuần)
   ├─ data/
   │  ├─ local/      TimerPreferencesDataSource (DataStore Preferences)
   │  ├─ repository/ TimerRepositoryImpl
   │  └─ scheduler/  AndroidAlarmScheduler (AlarmManager.setAlarmClock)
   ├─ system/        AlarmTriggerReceiver, BootReceiver, AlarmRingingService, RingtonePlayer, AlarmNotifications
   ├─ presentation/
   │  ├─ home/       AlarmClockViewModel, AlarmClockUiState, AlarmClockEvent, AlarmClockScreen, components/
   │  ├─ ringing/    AlarmRingingActivity, RingingViewModel, RingingScreen
   │  └─ theme/      AlarmClockTheme
   ├─ di/            AlarmClockModule (@Binds/@Provides)
   └─ bridge/        AlarmClockPlatformView + Factory (viewType "neuroloop/alarm_clock")
```

- Quy tắc phụ thuộc: `presentation → domain ← data`; `system` dùng use case qua Hilt (`@AndroidEntryPoint` cho Receiver/Service/Activity).
- ViewModel lộ `StateFlow<UiState>`; UI gửi `Event`; hiệu ứng một lần (snackbar, mở cài đặt) qua `Channel`/`SharedFlow`.
- Phía Flutter: tab Dashboard → `AndroidView(viewType: 'neuroloop/alarm_clock')` trên Android. Gỡ MethodChannel/AlarmBloc cũ ở **bước dọn dẹp cuối** (tuỳ chọn, có hướng dẫn).

### Phiên bản thư viện (mục tiêu — phải build thử để xác nhận)
| Thư viện | Phiên bản dự kiến |
|---|---|
| Hilt (`com.google.dagger.hilt.android`, kapt) | 2.46.1 |
| `androidx.hilt:hilt-navigation-compose` (`hiltViewModel()`) | 1.0.0 |
| `androidx.lifecycle` (viewmodel-compose, runtime-compose) | 2.6.2 |
| `androidx.datastore:datastore-preferences` | 1.0.0 |
| `kotlinx-coroutines-test` (test) | 1.8.1 |

## 7. Cấu trúc bộ tài liệu

Thư mục mới: `docs/alarm-clock-guide/` (tiếng Việt, mỗi khái niệm Kotlin có bảng/khối code đối chiếu Dart).

| # | File | Nội dung |
|---|---|---|
| — | `README.md` | Mục lục, lộ trình đọc, sơ đồ tổng thể, cách dùng tài liệu |
| 00 | `00-tong-quan-tinh-nang.md` | Yêu cầu, phác thảo màn hình (ASCII), luồng người dùng, máy trạng thái |
| **Phần I — Kotlin cho dân Dart** |||
| 01 | `01-kotlin-nen-tang.md` | val/var, kiểu, null-safety, hàm, tham số mặc định/đặt tên, `when`, biểu thức — đối chiếu Dart |
| 02 | `02-kotlin-mo-hinh-du-lieu.md` | class, data class, sealed interface, enum, object/companion, interface, generics, value class, extension |
| 03 | `03-kotlin-ham-bac-cao-collection.md` | lambda, higher-order, scope functions, collections, `Result`/`runCatching` |
| 04 | `04-coroutines-flow.md` | suspend, scope, dispatcher, Flow/StateFlow/SharedFlow, `combine`, `stateIn` ↔ Future/Stream/Bloc |
| **Phần II — Kiến trúc & nền tảng Android** |||
| 05 | `05-kien-truc-clean-mvvm.md` | Các lớp, quy tắc phụ thuộc, UDF, cấu trúc package; đối chiếu với kiến trúc Flutter của dự án (`docs/architecture/`) |
| 06 | `06-dependency-injection-hilt.md` | DI là gì → DI thủ công → Hilt (module, scope, `@Binds`, entry point) ↔ get_it/injectable |
| 07 | `07-he-thong-bao-thuc-android.md` | AlarmManager, BroadcastReceiver, Foreground Service, full-screen intent, Doze, quyền theo từng Android, MIUI |
| 08 | `08-compose-va-viewmodel.md` | Compose state, collect StateFlow theo lifecycle, state hoisting, event một lần ↔ BlocBuilder/BlocListener |
| 09 | `09-kiem-thu.md` | Unit test domain + ViewModel với fake Clock/Repository, `runTest` ↔ `bloc_test` |
| **Phần III — Thực hành từng bước** (mỗi bước có "Kiểm tra" trước khi đi tiếp) |||
| 10 | `10-buoc-1-gradle-hilt.md` | Thêm thư viện, kapt, Application, `@AndroidEntryPoint` |
| 11 | `11-buoc-2-domain.md` | Model, interface, use case, `PomodoroCycle` + test |
| 12 | `12-buoc-3-data.md` | DataStore, repository, `AndroidAlarmScheduler` |
| 13 | `13-buoc-4-he-thong-reo.md` | Receiver, Service, RingtonePlayer, notification, Activity reo, BootReceiver, manifest |
| 14 | `14-buoc-5-giao-dien.md` | ViewModel, UiState, màn Ngủ ngắn, màn Pomodoro, thẻ quyền |
| 15 | `15-buoc-6-nhung-vao-flutter.md` | PlatformView, đăng ký factory, sửa tab Dashboard, dọn code cũ |
| 16 | `16-chay-thu-va-checklist.md` | Kịch bản kiểm thử thủ công (khoá máy, Doze, reboot, MIUI) |
| 17 | `17-loi-thuong-gap.md` | Lỗi build Hilt/kapt, quyền, chuông không kêu… |
| 18 | `18-bai-tap-mo-rong.md` | Thống kê bằng Room, chọn nhạc chuông, widget, nâng Kotlin 2.x |

## 8. Cách đảm bảo chất lượng tài liệu

- Toàn bộ code trong Phần III được **gõ vào một bản sao của dự án** (ngoài repo), build bằng
  `flutter build apk --debug --flavor dev -t lib/main/main_dev.dart` và chạy `./gradlew testDevDebugUnitTest`.
  Tài liệu ghi rõ đã build/test ở đâu và **chưa chạy trên thiết bị thật** (chủ dự án làm theo checklist 16).
- Các khẳng định về hành vi Android (loại FGS, full-screen intent Android 14, miễn trừ khởi động FGS từ nền) được
  đối chiếu tài liệu chính thức developer.android.com khi viết.

## 9. Để lại cho người làm

- Tên chuỗi, màu, bố cục chi tiết của Compose (theo Material3, đồng bộ dark mode với Flutter qua `creationParams`).
- Cách chia nhỏ ví dụ trong Phần I (miễn là bám đúng code sẽ viết ở Phần III).
- Âm lượng/rung cụ thể (dùng mặc định hệ thống).

## 10. Quyết định Claude tự đưa ra (cần chủ dự án soát)

1. Chỉ một phiên chạy tại một thời điểm.
2. Preset Ngủ ngắn: 10/15/20/25/30/45/60/90; tuỳ chỉnh 1–180 phút; báo lại 5 phút.
3. Pomodoro có Tạm dừng / Bỏ qua phase.
4. Tự ngừng reo sau 10 phút.
5. Thư mục mới `docs/alarm-clock-guide/`, không sửa `docs/kotlin-guide/`.
6. Không đụng code `app/`; code chỉ được build thử trên bản sao.

## 11. Thay đổi so với bản duyệt (phát sinh khi build thử)

1. **Phải nâng Kotlin 1.8.22 → 1.9.24** (Compose Compiler 1.4.8 → 1.5.14). Lý do: kapt (Hilt) của Kotlin < 1.9.20
   không chạy trên JDK 21 — JDK duy nhất trên máy, cũng là `jdk-dir` của Flutter. Đã thử vá bằng jvmTarget và
   `--add-opens`, cuối cùng gặp `NoSuchMethodError JCTree$JCImport` không vá được. Phương án thay thế (cài JDK 17)
   được ghi trong bài 10 và 17. Toàn bộ code Kotlin cũ của app vẫn build, 14 test sẵn có vẫn đạt.
   Nhờ vậy code dùng `data object` và `Enum.entries`. Mục "Không nâng Kotlin" ở phần 2 không còn đúng.
2. `NeuroLoopApplication` kế thừa `android.app.Application` (Flutter mặc định dùng lớp này), không phải `FlutterApplication`.
3. Các cài đặt Android của interface domain (`AndroidAlarmScheduler`, `AndroidAlarmPermissionChecker`, `WallClock`)
   nằm trong `system/` thay vì `data/` — `data/` chỉ còn lưu trữ.
4. Màn reo (`presentation/ringing/`), chuỗi, theme, `presentation/common/` được đưa vào **bước 4** (bài 13) vì
   notification phụ thuộc chúng; nhờ vậy mỗi bước build được độc lập.
5. Kết quả kiểm chứng: 41/41 unit test đạt (27 mới + 14 sẵn có), `flutter build apk --debug --flavor dev` thành công,
   bytecode xác nhận Hilt tiêm vào BroadcastReceiver. Chưa chạy trên thiết bị thật.
