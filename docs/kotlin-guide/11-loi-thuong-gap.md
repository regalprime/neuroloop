# 11 — Lỗi thường gặp & cách xử lý

Tra theo thông báo lỗi. Mỗi mục: **triệu chứng → nguyên nhân → cách sửa**.

## A. Lỗi build (Gradle / Kotlin)

### A1. `This version (1.4.x) of the Compose Compiler requires Kotlin version 1.8.xx but you appear to be using Kotlin version 1.8.22`

- **Nguyên nhân:** `kotlinCompilerExtensionVersion` không khớp phiên bản Kotlin.
- **Sửa:** Kotlin 1.8.22 ↔ Compose Compiler **1.4.8**. (Xem bảng ở bài 05.) Có thể tạm bỏ qua kiểm tra bằng `-P plugin:androidx.compose.compiler.plugins.kotlin:suppressKotlinVersionCompatibilityCheck=true` nhưng **không nên** làm lâu dài.

### A2. `Unresolved reference: compose` / `Unresolved reference: Composable`

- **Nguyên nhân:** chưa thêm dependency hoặc chưa bật `buildFeatures { compose true }`, hoặc chưa Sync Gradle.
- **Sửa:** làm lại Bước 1 bài 10, bấm **Sync Now**.

### A3. `@Composable invocations can only happen from the context of a @Composable function`

- **Nguyên nhân:** gọi composable từ hàm thường hoặc từ callback (`onClick`).
- **Sửa:** composable chỉ gọi được trong composable khác. Từ callback chỉ được đổi state, không gọi `Text(...)`.

### A4. `Duplicate class kotlin.collections.jdk8...` / xung đột kotlin-stdlib

- **Nguyên nhân:** hai thư viện kéo hai phiên bản Kotlin stdlib khác nhau.
- **Sửa:** chạy `./gradlew :app:dependencies` xem xung đột; ép phiên bản bằng `implementation(platform("org.jetbrains.kotlin:kotlin-bom:1.8.22"))`.

### A5. `Execution failed for task ':app:checkDevDebugAarMetadata'` — "requires libraries to depend on compileSdk 34/35/36"

- **Nguyên nhân:** thư viện mới yêu cầu `compileSdk` cao hơn AGP 8.2.2 hỗ trợ chính thức, hoặc yêu cầu AGP mới hơn.
- **Sửa:** dùng đúng bộ phiên bản ở bài 10 (BOM 2023.06.01). Đừng nâng thư viện lẻ tẻ. Nếu vẫn muốn nâng, nâng đồng bộ: AGP + Gradle + Kotlin + Compose.

### A6. `Unsupported class file major version` / lỗi JDK

- **Nguyên nhân:** JDK của Gradle quá mới/cũ.
- **Sửa:** Android Studio → Settings → Build Tools → Gradle → **Gradle JDK = 17** (jbr-17). Trong terminal: `flutter config --jdk-dir "<đường dẫn JDK 17>"`.

### A7. `Could not find androidx.compose...:xxx` (tải thư viện thất bại)

- **Nguyên nhân:** mạng/proxy, hoặc thiếu `google()` repository.
- **Sửa:** `android/build.gradle` (`allprojects.repositories`) đã có `google()` + `mavenCentral()` — kiểm tra mạng; chạy lại `flutter run`.

### A8. `Namespace not specified` ở một plugin cũ

- **Nguyên nhân:** AGP 8 bắt buộc `namespace`. Không liên quan trực tiếp tới Compose.
- **Sửa:** cập nhật plugin Flutter gây lỗi, hoặc thêm `namespace` thủ công trong thư viện đó.

## B. Lỗi lúc chạy (Runtime)

### B1. `IllegalStateException: ViewTreeLifecycleOwner not found from android.widget.FrameLayout` hoặc `... from androidx.compose.ui.platform.ComposeView`

- **Nguyên nhân:** `MainActivity` vẫn là `FlutterActivity` (không phải `ComponentActivity`).
- **Sửa:** đổi sang `FlutterFragmentActivity` (Bước 2 bài 10). **Stop → Run lại** (không hot restart).

### B2. Màn Dashboard trắng/trống, không lỗi

- Kiểm tra `viewType` Dart (`'neuroloop/dashboard'`) trùng Kotlin (`DashboardViewFactory.VIEW_TYPE`).
- Kiểm tra đã gọi `registerViewFactory` trong `configureFlutterEngine`.
- Thử `ComposeView` hiển thị `Text("hi")` đơn giản để loại trừ lỗi UI.
- Xem Logcat lọc `AndroidRuntime` và `flutter`.

### B3. `PlatformException(error, Trying to create a platform view of unregistered type: neuroloop/dashboard)`

- **Nguyên nhân:** chưa đăng ký factory, hoặc sai chính tả, hoặc dùng bản build cũ.
- **Sửa:** kiểm tra mục B2; **dừng hẳn app rồi chạy lại** để nạp Kotlin mới.

### B4. `MissingPluginException(No implementation found for method ... on channel ...)`

- Xem bài 08, mục 5. Thường do chưa rebuild native hoặc sai tên channel.

### B5. Compose không cập nhật khi đổi state

- Dùng biến thường thay vì `mutableStateOf`/`StateFlow`; hoặc sửa `MutableList` tại chỗ. Xem bài 07, mục 6.

### B6. Snackbar hiện đi hiện lại

- Chưa xóa `message` sau khi hiển thị. Gọi `holder.onMessageShown()` sau `showSnackbar` (đã có trong bài 10).

### B7. Báo thức không kêu / `permission_required`

- Android 12+ cần quyền "Báo thức & lời nhắc" (Settings → Apps → NeuroLoop → Alarms & reminders).
- Android 13+ cần cấp quyền thông báo (`POST_NOTIFICATIONS`).
- Pin tiết kiệm/Doze có thể trì hoãn. Thử máy thật hoặc emulator API 33+.
- `AndroidManifest.xml` hiện **chưa có `<receiver>` cho `AlarmReceiver`** — đây là nghi phạm đầu tiên. Thêm `<receiver android:name=".alarm.AlarmReceiver" android:exported="false" />` trong `<application>` (xem ghi chú ở bài 10, Bước 3).

### B8. Cuộn trong Compose bị giật / Flutter "ăn" cử chỉ

- Xem bài 09, mục 6 (`gestureRecognizers`). Đừng bọc `AndroidView` trong widget cuộn khác.

### B9. Compose chậm ở bản debug

- Bình thường: bản debug Compose chậm hơn nhiều so với release. Đánh giá hiệu năng bằng `flutter run --release --flavor dev -t lib/main/main_dev.dart`.

### B10. `ClassCastException: java.lang.Integer cannot be cast to java.lang.Long`

- Dart gửi số nhỏ → Kotlin nhận `Int`. Dùng `call.argument<Number>("x")?.toLong()`.

## C. Lỗi Android Studio / công cụ

| Triệu chứng | Cách xử lý |
|-------------|-----------|
| Preview Compose không hiện | Build lại module (`Build → Make Project`), kiểm tra có `ui-tooling-preview` + `debugImplementation ui-tooling` |
| Import đỏ dù đã thêm dependency | `File → Sync Project with Gradle Files`, rồi `File → Invalidate Caches / Restart` |
| `flutter run` không thấy thay đổi Kotlin | Dừng app (Stop) rồi chạy lại; hot reload/restart chỉ nạp Dart |
| Build rất chậm lần đầu | Bình thường (tải thư viện + biên dịch Compose). Lần sau nhanh hơn nhờ cache |
| Gradle daemon treo | `cd android; ./gradlew --stop` rồi chạy lại |

## D. Quy trình gỡ lỗi chung

1. **Đọc lỗi từ trên xuống** — nguyên nhân thật nằm ở dòng `Caused by:` cuối cùng.
2. **Thu nhỏ bài toán**: thay UI bằng `Text("hi")`; nếu chạy được, UI cũ có lỗi; nếu không, lỗi nằm ở hạ tầng (Gradle/factory/Activity).
3. **Logcat**: lọc `AndroidRuntime` (crash), `flutter` (log Dart), tag riêng của bạn.
4. **Một thay đổi một lần**, build sau mỗi thay đổi.
5. Còn bí: `flutter clean`, xóa `android/.gradle`, chạy lại.

⬅️ [10](10-thuc-hanh-dashboard-compose.md) · ➡️ [12 — Lộ trình & bài tập](12-lo-trinh-va-bai-tap.md)
