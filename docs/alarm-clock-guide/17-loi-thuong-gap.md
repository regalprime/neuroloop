# 17 — Lỗi thường gặp

Các lỗi đánh dấu 🔁 là lỗi **đã thật sự xảy ra** khi build thử code của bộ tài liệu trên máy Windows + JDK 21 — gần như chắc chắn bạn cũng gặp nếu bỏ qua một bước.

Mẹo chung: lỗi Gradle rất dài. Tìm dòng bắt đầu bằng `e:` (lỗi Kotlin), `* What went wrong:`, hoặc `[Dagger/…]` (lỗi Hilt). Phần stack trace phía dưới thường bỏ qua được.

---

## A. Gradle / build

### 🔁 `lib/main.dart: Error when reading 'lib/main.dart'`
Chạy `gradlew` trực tiếp (để chạy test) thì Gradle build cả phần Flutter với entrypoint mặc định `lib/main.dart` — dự án không có file đó. Thêm target:
```powershell
.\gradlew.bat :app:testDevDebugUnitTest "-Ptarget=lib/main/main_dev.dart"
```

### 🔁 `Task '.dart' not found in root project`
PowerShell cắt tham số ở dấu chấm. Đặt **cả** tham số trong ngoặc kép: `"-Ptarget=lib/main/main_dev.dart"`.

### 🔁 `Unknown Kotlin JVM target: 21` · `IllegalAccessError … jdk.compiler does not export com.sun.tools.javac.main` · `NoSuchMethodError … JCTree$JCImport`
Ba khuôn mặt của cùng một vấn đề: **kapt của Kotlin < 1.9.20 không chạy được trên JDK 21**. Lần lượt "vá" (chỉ định jvmTarget, thêm `--add-opens`) chỉ đẩy lỗi sang chỗ khác; lỗi `JCImport` cuối cùng không vá được.
→ Nâng Kotlin lên **1.9.24** (bài 10, mục 1.1), hoặc chạy Gradle bằng JDK 17.

Kiểm tra JDK Flutter dùng: `flutter doctor -v` (dòng "Java binary at").

### `This version (1.5.14) of the Compose Compiler requires Kotlin version 1.9.24 but you appear to be using …`
Phiên bản Kotlin trong `settings.gradle` và `kotlinCompilerExtensionVersion` không khớp cặp. Xem [bảng tương thích](https://developer.android.com/jetpack/androidx/releases/compose-kotlin).

### 🔁 `e: Daemon compilation failed: null` rồi `Using fallback strategy: Compile without Kotlin daemon`
Thường xuất hiện ngay sau khi đổi phiên bản Kotlin (daemon cũ còn chạy). Build vẫn tiếp tục và thành công. Muốn sạch: `.\gradlew.bat --stop` rồi build lại.

### `Warning: Flutter support for your project's Android Gradle Plugin version (8.2.2) will soon be dropped` / `… Kotlin version …`
Chỉ là **cảnh báo**, không phải lỗi. Nâng AGP ≥ 8.6 và Kotlin 2.x là một việc riêng (bài 18, bài tập 9).

### `Could not find com.google.dagger:hilt-android-gradle-plugin`
Thiếu dòng plugin Hilt trong `settings.gradle` (mục 1.1) hoặc gõ sai phiên bản.

---

## B. Hilt

### `[Dagger/MissingBinding] com.….AlarmScheduler cannot be provided without an @Provides-annotated method`
Interface chưa được nối với cài đặt. Kiểm tra `@Binds` tương ứng trong `di/AlarmClockModule.kt`, và class cài đặt có `@Inject constructor`.

### `Hilt Activity must be attached to an @HiltAndroidApp Application`
Manifest chưa đổi `android:name=".NeuroLoopApplication"` (bài 10, mục 1.3).

### `… does not implement GeneratedComponentManager` hoặc crash khi mở tab Dashboard với `hiltViewModel`
`MainActivity` thiếu `@AndroidEntryPoint` (bài 15, mục 6.2b). ViewModel Hilt chỉ tạo được khi Activity chủ cũng là entry point.

### `UninitializedPropertyAccessException: lateinit property repository has not been initialized`
Dùng thuộc tính `@Inject lateinit var` **trước** `super.onCreate()` trong Service/Activity. Di chuyển code xuống sau `super.onCreate()`.

### `IllegalStateException: There are multiple DataStores active for the same file`
DataStore được tạo hai lần. `provideTimerDataStore` phải có `@Singleton`; không tạo DataStore ở bất kỳ chỗ nào khác.

---

## C. Compose nhúng trong Flutter

### `ViewTreeLifecycleOwner not found from ComposeView`
`AlarmClockPlatformView` thiếu `setViewTreeLifecycleOwner(activity)` (và hai dòng owner còn lại).

### Tab Dashboard trắng / không nhận chạm
- `viewType` bên Dart (`'neuroloop/alarm_clock'`) phải **trùng từng ký tự** với `AlarmClockViewFactory.VIEW_TYPE`.
- Quên `registerViewFactory` trong `MainActivity`.
- Thiếu `gestureRecognizers: { EagerGestureRecognizer }` → thanh trượt không kéo được.

### Sửa Kotlin mà app không đổi
Hot reload/hot restart **chỉ** nạp lại Dart. Dừng hẳn (`q`) rồi `flutter run` lại.

---

## D. Báo thức không reo / reo không đúng

Đi từ trên xuống, dừng ở dòng đầu tiên không đạt:

| Kiểm tra | Cách | Nếu sai |
|---|---|---|
| Alarm đã được hẹn? | icon ⏰ trên status bar; `adb shell dumpsys alarm` | thiếu quyền exact alarm (thẻ đỏ trên màn hình) |
| Receiver nhận được? | `adb logcat` lúc đến giờ | quên khai báo `AlarmTriggerReceiver` trong manifest |
| Session có phải `Running`? | màn chính hiện đếm ngược? | phiên đã bị huỷ — alarm "mồ côi" bị bỏ qua (đúng thiết kế) |
| Service khởi động? | notification "Dậy thôi!" có xuất hiện? | xem mục E |
| Có tiếng? | âm lượng **Báo thức** (không phải nhạc/chuông) | tăng âm lượng báo thức trong cài đặt âm thanh |
| Xiaomi? | bài 07 mục 11 | bật Autostart, tắt tiết kiệm pin |

### Reo nhưng không bật toàn màn hình khi khoá máy
- Android 14+: thiếu quyền full-screen → thẻ "Cần quyền hiện toàn màn hình" → Cấp quyền.
- Kênh thông báo bị người dùng hạ mức quan trọng. Kiểm tra trong Cài đặt → Thông báo → NeuroLoop Dev → "Báo thức đang reo". Khi đang phát triển, đổi `CHANNEL_ID` hoặc gỡ app để tạo lại kênh.

### Không thấy nút Tắt khi đang dùng máy
Thiếu quyền thông báo (Android 13+). Chuông vẫn kêu vì service vẫn chạy — mở app tắt từ màn chính, rồi cấp quyền.

### Khởi động lại máy thì mất hẹn
- Thiếu `RECEIVE_BOOT_COMPLETED` hoặc khai báo `BootReceiver`.
- Xiaomi: Autostart đang tắt.
- Chưa mở khoá máy lần nào sau khi khởi động — `BOOT_COMPLETED` chỉ đến sau lần mở khoá đầu tiên (bài 07 mục 5).

---

## E. Foreground service

### `ForegroundServiceDidNotStartInTimeException`
Service không gọi `startForeground()` đủ nhanh. Đừng đặt việc chậm (đọc DataStore, mạng) **trước** `startInForeground(...)` trong `onStartCommand`.

### `ForegroundServiceStartNotAllowedException`
Khởi động foreground service từ nền mà không thuộc trường hợp được phép. Chỉ `AlarmTriggerReceiver` (vừa nhận exact alarm) mới nên khởi động `AlarmRingingService`. Đừng gọi `startRinging()` từ `BootReceiver` — hẹn một alarm thay vào đó (đã làm sẵn trong `RestoreAlarmUseCase`).

### `MissingForegroundServiceTypeException` / `SecurityException: Starting FGS with type systemExempted … requires permissions`
Thiếu `android:foregroundServiceType` trên thẻ `<service>` hoặc thiếu `FOREGROUND_SERVICE_SYSTEM_EXEMPTED` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` trong manifest.

### `SecurityException` khi gọi `setAlarmClock`
Gọi khi chưa có quyền exact alarm. Luôn kiểm tra `canScheduleExactAlarms()` trước (use case đã làm — đừng gọi `AlarmScheduler.schedule` trực tiếp từ UI).

---

## F. Unit test

### `Module with the Main dispatcher had failed to initialize`
Test ViewModel thiếu `@get:Rule val mainDispatcherRule = MainDispatcherRule()`.

### 🔁 Test ViewModel đọc `uiState.value` luôn ra giá trị khởi đầu
`uiState` dùng `WhileSubscribed` nên phải có người nghe. Và người nghe phải chạy **ngay**:
```kotlin
backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
```
Thiếu `UnconfinedTestDispatcher(testScheduler)` thì coroutine nghe nằm chờ trong hàng đợi của `runTest` và chưa chạy lúc bạn `assert`.

### Test treo mãi không xong
Gọi `advanceUntilIdle()` trong test có `ticker` (vòng lặp `while(true) { delay(1000) }`) → thời gian ảo tua mãi không hết việc. Dùng `runCurrent()` hoặc `advanceTimeBy(...)` thay thế.

### `assertEquals` báo ngược mong đợi / thực tế
JUnit: `assertEquals(expected, actual)` — **mong đợi trước**. Đảo lại thì thông báo lỗi gây hiểu nhầm.

---

Không thấy lỗi của bạn ở đây? Chép **dòng lỗi đầu tiên** (không phải stack trace) và tìm kiếm nguyên văn — hầu hết lỗi Android/Gradle đều đã có người gặp.
