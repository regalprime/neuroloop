# 10 — Bước 1: Gradle, nâng Kotlin, bật Hilt

Mục tiêu: thêm thư viện và bật Hilt. **Cuối bước, app chạy y như cũ** — chưa có gì mới trên màn hình, nhưng nền móng đã sẵn sàng.

> Đọc trước: [06 — Hilt](06-dependency-injection-hilt.md) mục 3–5.
> Mọi lệnh chạy từ thư mục `app/` của repo (thư mục chứa `pubspec.yaml`).

## 1.0 Trước khi bắt đầu

- Tạo nhánh git riêng: `git switch -c feature/alarm-clock`. Bước này đổi phiên bản Kotlin của **cả app** — nếu có vấn đề, quay lại dễ dàng.
- Đảm bảo app đang chạy được: `flutter run --flavor dev -t lib/main/main_dev.dart`.

## 1.1 Nâng Kotlin 1.8.22 → 1.9.24 (bắt buộc)

### Vì sao phải nâng?

Hilt sinh code bằng **kapt**. Kapt của Kotlin **dưới 1.9.20** không chạy được trên **JDK 21** — và JDK 21 là JDK duy nhất trên máy bạn (`flutter config` đang trỏ `jdk-dir` tới nó). Lỗi bạn sẽ gặp nếu không nâng:

```
e: java.lang.NoSuchMethodError: 'com.sun.tools.javac.tree.JCTree$JCImport
   org.jetbrains.kotlin.kapt3.javac.KaptTreeMaker.Import(...)'
```

Lỗi này không sửa được bằng cờ cấu hình: JDK 21 đã đổi API nội bộ mà kapt cũ gọi vào. Hai lối ra:
- **Nâng Kotlin lên 1.9.24** — chọn cách này. Thay đổi nhỏ nhất, và Flutter cũng đang cảnh báo *"Flutter support for your project's Kotlin version (1.8.22) will soon be dropped"*.
- Cài thêm JDK 17 và `flutter config --jdk-dir <đường dẫn JDK 17>` — giữ nguyên Kotlin nhưng đổi môi trường cho mọi dự án trên máy.

Kotlin 1.9.24 đã được build thử với **toàn bộ** code Kotlin hiện có của app (PDF, Navigation Mi Band) và 14 test sẵn có của Navigation vẫn đạt.

> Phần thưởng: Kotlin 1.9 có `data object` và `Enum.entries` — code bộ này dùng cả hai (bài 02 nhắc tới).

### Sửa `app/android/settings.gradle`

Trong khối `plugins { }`:

```groovy
plugins {
    id "dev.flutter.flutter-plugin-loader" version "1.0.0"
    id "com.android.application" version "8.2.2" apply false
    id "org.jetbrains.kotlin.android" version "1.9.24" apply false      // ← đổi từ 1.8.22
    id "com.google.dagger.hilt.android" version "2.46.1" apply false    // ← thêm dòng này
}
```

`apply false` = "khai báo phiên bản ở đây, module nào cần thì tự bật". Dòng Hilt chuẩn bị cho 1.2.

### Sửa Compose Compiler trong `app/android/app/build.gradle`

Mỗi phiên bản Kotlin đi với **đúng một** phiên bản Compose Compiler ([bảng tương thích](https://developer.android.com/jetpack/androidx/releases/compose-kotlin)):

```groovy
    composeOptions {
        // Kotlin 1.9.24 <-> Compose Compiler 1.5.14
        kotlinCompilerExtensionVersion = '1.5.14'      // ← đổi từ '1.4.8'
    }
```

Sai cặp này → lỗi *"This version of the Compose Compiler requires Kotlin version X"*. Compose BOM `2023.06.01` (thư viện UI) giữ nguyên.

## 1.2 Bật Hilt + kapt trong `app/android/app/build.gradle`

### Khối `plugins` đầu file

```groovy
plugins {
    id "com.android.application"
    id "kotlin-android"
    id "kotlin-kapt"                          // ← thêm: chạy annotation processor
    id "com.google.dagger.hilt.android"       // ← thêm: plugin Hilt (sau kotlin, trước flutter)
    // The Flutter Gradle Plugin must be applied after the Android and Kotlin Gradle plugins.
    id "dev.flutter.flutter-gradle-plugin"
}
```

### Khối `dependencies`

Ngay sau dòng `implementation 'androidx.activity:activity-compose:1.7.2'`, thêm:

```groovy
        // ---- Đồng hồ báo thức: Hilt + ViewModel + DataStore ----
        implementation 'com.google.dagger:hilt-android:2.46.1'
        kapt 'com.google.dagger:hilt-compiler:2.46.1'
        implementation 'androidx.hilt:hilt-navigation-compose:1.0.0'
        implementation 'androidx.lifecycle:lifecycle-viewmodel-compose:2.6.2'
        implementation 'androidx.lifecycle:lifecycle-runtime-compose:2.6.2'
        implementation 'androidx.datastore:datastore-preferences:1.0.0'
```

Và cạnh các dòng `testImplementation` có sẵn:

```groovy
        testImplementation 'org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1'
```

| Thư viện | Để làm gì | Bài |
|---|---|---|
| `hilt-android` + `kapt hilt-compiler` | DI; `kapt` = chỉ dùng lúc biên dịch để sinh code | 06 |
| `hilt-navigation-compose` | hàm `hiltViewModel()` trong Compose | 08 |
| `lifecycle-viewmodel-compose` | ViewModel + Compose | 08 |
| `lifecycle-runtime-compose` | `collectAsStateWithLifecycle()` | 08 |
| `datastore-preferences` | lưu trạng thái | 12 |
| `kotlinx-coroutines-test` | `runTest`, dispatcher test | 09 |

Phiên bản được chọn để hợp với AGP 8.2.2 / compileSdk 36 của dự án; đừng tự nâng lên bản mới nhất (nhiều bản mới đòi AGP ≥ 8.6).

### Cuối file, sau khối `flutter { … }`

```groovy
// Hilt sinh code qua kapt: báo lỗi kiểu dữ liệu rõ ràng hơn
kapt {
    correctErrorTypes = true
}
```

## 1.3 Lớp Application

### Tạo `app/android/app/src/main/kotlin/com/neuroloop/neuroloop/NeuroLoopApplication.kt`

```kotlin
package com.neuroloop.neuroloop

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/**
 * Điểm gốc của Hilt: annotation này sinh ra "container" chứa mọi dependency
 * sống suốt vòng đời app (SingletonComponent).
 * Nhớ khai báo trong AndroidManifest: android:name=".NeuroLoopApplication".
 */
@HiltAndroidApp
class NeuroLoopApplication : Application()
```

Flutter mặc định dùng `android.app.Application` (manifest ghi `${applicationName}`). Ta kế thừa đúng lớp đó — không mất gì của Flutter.

### Sửa `AndroidManifest.xml`

Trong thẻ `<application`, đổi:

```xml
        android:name="${applicationName}"
```
thành
```xml
        android:name=".NeuroLoopApplication"
```

## ✅ Kiểm tra bước 1

```powershell
cd app
flutter run --flavor dev -t lib/main/main_dev.dart
```

- Build lần đầu lâu hơn bình thường (tải Hilt, kapt chạy lần đầu, Kotlin mới biên dịch lại toàn bộ).
- App chạy **như cũ**: Books, PDF, Habits, Navi, Dashboard cũ đều hoạt động. Thử mở một file PDF và tab Navi để chắc phần Kotlin cũ không bị ảnh hưởng bởi Kotlin 1.9.
- Xem code Hilt đã sinh: thư mục `app/build/app/generated/source/kapt/devDebug/com/neuroloop/neuroloop/` có `NeuroLoopApplication_GeneratedInjector.java` (sau bước 6 có thêm `Hilt_MainActivity.java`).

Gặp lỗi → [17 — Lỗi thường gặp](17-loi-thuong-gap.md), mục Gradle/Hilt.

Commit gợi ý: `build: nâng Kotlin 1.9.24, bật Hilt + DataStore`

Đi tiếp: [11 — Bước 2: Domain](11-buoc-2-domain.md)
