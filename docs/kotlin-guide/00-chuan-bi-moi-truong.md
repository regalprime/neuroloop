# 00 — Chuẩn bị môi trường

## 1. Cần cài gì?

| Công cụ | Vai trò | Ghi chú |
|---------|---------|---------|
| **Android Studio** (bản mới nhất, Koala trở lên) | IDE chính cho Kotlin/Compose | Có sẵn Kotlin plugin, Preview Compose, Layout Inspector |
| **Android SDK** | Build & chạy app | Cài qua SDK Manager trong Android Studio |
| **JDK 17** | Gradle/AGP cần | Android Studio có sẵn JBR 17 (Settings → Build Tools → Gradle → Gradle JDK) |
| Flutter SDK | Đã có | `flutter doctor` phải xanh phần Android |

> Bạn vẫn có thể dùng VS Code cho Dart, nhưng **viết Kotlin nên dùng Android Studio** vì autocompletion, refactor và Compose Preview tốt hơn nhiều.

## 2. Mở đúng project trong Android Studio

Có **hai cách mở**, mỗi cách để làm một việc khác nhau:

| Mở thư mục | Dùng khi |
|------------|----------|
| `K:\my_project\neuroloop\app\android` | **Chỉ làm Kotlin** — IDE hiểu Gradle/Kotlin/Compose, có Preview. ✅ Khuyên dùng cho bài này |
| `K:\my_project\neuroloop\app` | Làm cả Dart lẫn Kotlin (cần plugin Flutter + Dart) |

Với cách 1, khi mở lần đầu Android Studio sẽ "Gradle sync". File `android/local.properties` đã chứa `flutter.sdk` nên sync chạy được.

## 3. Chạy thử Kotlin trong 2 phút (không cần Android)

Cách nhanh nhất để học cú pháp là **Kotlin Playground**: https://play.kotlinlang.org

```kotlin
fun main() {
    val name = "NeuroLoop"
    println("Xin chào, $name!")
}
```

Bấm Run → thấy `Xin chào, NeuroLoop!`. Mọi ví dụ trong tài liệu 01–04 chạy được ở đây.

Hoặc ngay trong Android Studio: tạo file `Scratch.kt` (File → New → Scratch File → Kotlin) và bấm Run.

## 4. Chạy app Flutter có flavor

Dự án có 2 flavor `dev` và `prod` (xem `app/android/app/build.gradle`), nên lệnh chạy là:

```powershell
cd K:\my_project\neuroloop\app
flutter run --flavor dev -t lib/main/main_dev.dart
```

Entrypoint nằm ở `lib/main/main_dev.dart` (cũng khai báo trong `app/mise.toml`), nên **luôn có `-t`**. Nếu chạy từ Android Studio (mở thư mục `android`) chỉ build được phần native; muốn chạy cả app hãy dùng lệnh trên trong terminal.

## 5. Hot reload có dùng được không?

| Phần | Hot reload |
|------|-----------|
| Dart | ✅ có |
| Kotlin / Compose | ❌ không — phải **build lại app** (Stop → Run). Compose có *Live Edit* nhưng chỉ chạy với app Android thuần, không ổn định trong Flutter host |

Vì vậy mẹo làm việc hiệu quả: **dựng UI Compose bằng `@Preview`** trong Android Studio (xem tài liệu 06) — nhìn UI ngay không cần build cả app.

## 6. Cấu trúc thư mục Android của dự án

```
app/android/
├─ settings.gradle            ← khai báo plugin + phiên bản Kotlin (1.8.22), AGP (8.2.2)
├─ build.gradle               ← cấu hình chung
├─ gradle/wrapper/...         ← phiên bản Gradle (8.7)
└─ app/
   ├─ build.gradle            ← cấu hình module app: flavor, dependencies  ← sẽ sửa
   └─ src/main/
      ├─ AndroidManifest.xml  ← khai báo Activity, permission
      ├─ kotlin/com/neuroloop/neuroloop/
      │   ├─ MainActivity.kt          ← điểm vào, đăng ký MethodChannel
      │   ├─ alarm/                   ← AlarmManagerHelper, AlarmReceiver, ...
      │   └─ pdf/                     ← PdfMethodChannel, PdfTextExtractor
      └─ res/                         ← icon, theme, strings
```

Thư mục mới ta sẽ thêm ở tài liệu 10: `kotlin/com/neuroloop/neuroloop/dashboard/`.

## Checklist trước khi sang bài 01

- [ ] Android Studio mở được `app/android` và Gradle sync xong
- [ ] `flutter doctor` không báo lỗi Android toolchain
- [ ] Chạy được `println("hello")` trên Kotlin Playground
