# 05 — Android cơ bản (cho người làm Flutter)

Flutter che giấu phần lớn Android. Để viết Kotlin bạn cần biết vài khái niệm nền.

## 1. App Android gồm những gì?

| Khái niệm | Là gì | Tương đương Flutter |
|-----------|-------|---------------------|
| **Activity** | Một "cửa sổ" của app, có vòng đời | Toàn app Flutter nằm trong `FlutterActivity` |
| **Context** | "Cánh cửa" vào hệ thống: file, service, resource | — (Flutter tự lo) |
| **Intent** | Thông điệp mở màn hình/gọi component khác | `Navigator.push` + mở app ngoài |
| **BroadcastReceiver** | Nhận sự kiện hệ thống/báo thức | — |
| **Service** | Việc chạy nền | background isolate |
| **View / Composable** | Thành phần UI | Widget |
| **Manifest** | Khai báo app (activity, quyền) | — |
| **Gradle** | Build + dependency | `pubspec.yaml` + build runner |

## 2. Activity & vòng đời

```
onCreate → onStart → onResume  ⇄ (đang hiển thị)
                       ↓ onPause → onStop → onDestroy
```

- `onCreate`: khởi tạo.
- `onResume`/`onPause`: vào/ra foreground.
- `onDestroy`: dọn dẹp.

`MainActivity : FlutterActivity()` — Flutter gắn engine vào đây. Hook quan trọng nhất cho bạn là:

```kotlin
override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
    super.configureFlutterEngine(flutterEngine)
    // ✨ Mọi thứ nối Dart ↔ Kotlin được đăng ký ở đây
}
override fun cleanUpFlutterEngine(flutterEngine: FlutterEngine) {
    // dọn dẹp
    super.cleanUpFlutterEngine(flutterEngine)
}
```

**Xoay màn hình / đổi cấu hình**: Android mặc định hủy và tạo lại Activity. Manifest của bạn đã có `android:configChanges="orientation|..."` để Flutter tự xử lý, nên Activity không bị tạo lại. (Quan trọng khi bạn nhúng Compose: state phải sống sót qua lúc view bị gắn/tháo — xem bài 09.)

## 3. Context

Hầu hết API Android cần `Context`:

```kotlin
val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
```

Có 2 loại hay gặp:

| Loại | Lấy ở đâu | Khi nào dùng |
|------|-----------|--------------|
| Activity context | `this` trong Activity, hoặc `context` trong PlatformViewFactory | Hiện dialog, mở Activity, theme/UI |
| Application context | `applicationContext` | Đối tượng sống lâu (singleton, channel) — tránh rò rỉ Activity |

Dự án dùng đúng: `PdfMethodChannel(context = applicationContext, ...)` vì channel sống lâu.

## 4. AndroidManifest.xml

`app/android/app/src/main/AndroidManifest.xml`:

```xml
<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
<uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM" />

<application ...>
    <activity android:name=".MainActivity" ...>
        <intent-filter>           <!-- đây là Activity khởi động (launcher) -->
            <action android:name="android.intent.action.MAIN" />
            <category android:name="android.intent.category.LAUNCHER" />
        </intent-filter>
    </activity>
</application>
```

- `<uses-permission>`: khai báo quyền. Quyền "nguy hiểm" (như `POST_NOTIFICATIONS` từ Android 13) còn phải **xin lúc chạy** — xem `requestNotificationPermission` trong `MainActivity.kt`.
- Mỗi Activity/Receiver/Service **phải khai báo** ở đây, nếu không app crash khi gọi.

## 5. Gradle

### `settings.gradle` — phiên bản plugin

```groovy
id "com.android.application" version "8.2.2" apply false      // Android Gradle Plugin (AGP)
id "org.jetbrains.kotlin.android" version "1.8.22" apply false // Kotlin
```

### `app/build.gradle` — cấu hình module

```groovy
android {
    namespace = "com.neuroloop.neuroloop"
    compileSdk = flutter.compileSdkVersion
    defaultConfig { minSdk = flutter.minSdkVersion; targetSdk = flutter.targetSdkVersion }
    productFlavors { dev { ... } prod { ... } }
}
dependencies {
    implementation 'com.tom-roush:pdfbox-android:2.0.27.0'
    implementation 'org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1'
}
```

- `implementation 'nhóm:tên:phiên-bản'` ≈ thêm một dòng vào `dependencies:` của `pubspec.yaml`.
- Sau khi sửa Gradle: bấm **Sync Now** trong Android Studio.
- `debugImplementation` = chỉ có ở bản debug (dùng cho công cụ dev).

### Bảng phiên bản bạn phải nhớ (rất hay gây lỗi)

| Kotlin | Compose Compiler tương thích |
|--------|------------------------------|
| 1.8.22 (dự án hiện tại) | 1.4.8 |
| 1.9.20 | 1.5.4 |
| 2.0+ | dùng plugin `org.jetbrains.kotlin.plugin.compose` thay vì số phiên bản |

## 6. Resources (`res/`)

```
res/
├─ drawable/    ← ảnh, icon vector
├─ mipmap-*/    ← icon app
├─ values/      ← strings.xml, colors.xml, styles.xml (theme)
└─ layout/      ← (thế giới XML cũ; với Compose gần như không cần)
```

Chuỗi: `getString(R.string.app_name)`. Trong dự án, `app_name` được tạo theo flavor bằng `resValue`.

## 7. Quyền lúc chạy (runtime permission)

```kotlin
if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {            // Android 13+
    if (ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
        != PackageManager.PERMISSION_GRANTED) {
        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
    }
}
```

`Build.VERSION.SDK_INT >= ...` là cách kiểm tra phiên bản Android — bạn thấy ở khắp nơi trong `AlarmManagerHelper.kt` (`Build.VERSION_CODES.S` = Android 12, `M` = 6, `TIRAMISU` = 13).

## 8. Log & debug

```kotlin
import android.util.Log
Log.d("Dashboard", "scheduled id=$id")   // d=debug, i=info, w=warn, e=error
```

Xem trong **Logcat** (Android Studio) — lọc theo tag `Dashboard`. Hoặc: `adb logcat -s Dashboard`.

## 9. Khi nào Kotlin "đúng chỗ" trong app Flutter?

Dùng Kotlin khi cần:
- API chỉ có ở native (AlarmManager, thông báo, Widget màn hình chính, Foreground Service, Bluetooth…).
- Hiệu năng cao (xử lý PDF, ảnh, âm thanh).
- UI native bắt buộc (Dashboard Compose trong bài này, Map SDK, camera view…).

Chuyển Kotlin → tiếp tục với UI ở [06 — Jetpack Compose](06-jetpack-compose.md).

⬅️ [04](04-coroutines-va-flow.md) · ➡️ [06](06-jetpack-compose.md)
