# 09 — Nhúng Jetpack Compose vào Flutter

Mục tiêu: **tab Dashboard hiển thị UI do Compose vẽ**, các tab khác vẫn là Flutter.

## 1. Có những cách nào?

| Cách | Mô tả | Hợp với tab Dashboard? |
|------|-------|------------------------|
| **A. PlatformView + ComposeView** | Compose nằm *bên trong* cây widget Flutter, ngay trong tab | ✅ **Chọn cách này** — giữ nguyên bottom bar/go_router |
| B. Mở Activity Compose riêng | Bấm nút → chuyển sang Activity khác toàn màn hình | ❌ Mất tab bar, khác trải nghiệm "một màn Dashboard" |
| C. Thay Flutter bằng app Android thuần + nhúng Flutter module | Đảo ngược: native là vỏ | ❌ Quá lớn, đập lại cả app |

Bài này làm **cách A**.

## 2. Nó hoạt động thế nào?

```
Dart:  AndroidView(viewType: 'neuroloop/dashboard')
          │  Flutter gửi yêu cầu "tạo view" qua engine
          ▼
Kotlin: PlatformViewRegistry  ── tra viewType ──►  DashboardViewFactory.create(context, viewId, args)
                                                       │
                                                       ▼
                                          DashboardPlatformView  (implements PlatformView)
                                             getView() = ComposeView { DashboardRoot(...) }
```

Flutter dành một "ô" trong layout cho `AndroidView`, rồi đặt view Android thật vào đúng vị trí đó (hoặc render vào texture).

## 3. Ba thứ BẮT BUỘC phải làm

### (1) Đổi `FlutterActivity` → `FlutterFragmentActivity`

`ComposeView` cần tìm `LifecycleOwner` & `SavedStateRegistryOwner` ở cây view cha. `FlutterActivity` **không** phải `ComponentActivity` nên không có → crash:

```
IllegalStateException: ViewTreeLifecycleOwner not found from ...
```

`FlutterFragmentActivity` kế thừa `FragmentActivity` → `ComponentActivity`, nên cung cấp đủ. Chỉ cần đổi một dòng:

```kotlin
class MainActivity : FlutterFragmentActivity() { ... }   // thay vì FlutterActivity()
```

Các API khác trong `MainActivity` (`configureFlutterEngine`, `cleanUpFlutterEngine`) giữ nguyên.

### (2) Bật Compose trong Gradle

```groovy
android {
    buildFeatures { compose true }
    composeOptions { kotlinCompilerExtensionVersion "1.4.8" }   // khớp Kotlin 1.8.22
}
dependencies { /* các thư viện compose */ }
```

### (3) Đăng ký factory

```kotlin
flutterEngine.platformViewsController.registry
    .registerViewFactory("neuroloop/dashboard", DashboardViewFactory())
```

`viewType` ở Dart và Kotlin phải **trùng chữ**.

## 4. Các lớp phải viết

```kotlin
// 1. Factory — Flutter gọi mỗi khi cần tạo view
class DashboardViewFactory : PlatformViewFactory(StandardMessageCodec.INSTANCE) {
    override fun create(context: Context, viewId: Int, args: Any?): PlatformView =
        DashboardPlatformView(context, viewId, args as? Map<*, *>)
}

// 2. PlatformView — giữ ComposeView
class DashboardPlatformView(context: Context, viewId: Int, params: Map<*, *>?) : PlatformView {
    private val composeView = ComposeView(context).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        setContent { NeuroLoopTheme { DashboardRoot(...) } }
    }
    override fun getView(): View = composeView
    override fun dispose() { composeView.disposeComposition() }
}
```

Chi tiết đầy đủ nằm ở bài 10.

## 5. Hybrid composition vs Texture (đọc để hiểu, không cần chọn)

`AndroidView` của Flutter tự chọn chế độ phù hợp (Texture Layer Hybrid Composition từ Flutter 3.x, rơi về Hybrid Composition khi cần). Khác biệt bạn cảm nhận được:

| | Ưu | Nhược |
|---|----|-------|
| Hybrid Composition | View thật, bàn phím/cuộn/accessibility chuẩn | Có thể chậm hơn chút khi cuộn Flutter cùng lúc |
| Texture (virtual display, cũ) | Mượt khi animate Flutter | Bàn phím/nhập liệu hay lỗi |

Nếu muốn chắc chắn dùng Hybrid Composition (khuyên dùng khi view có **nhập văn bản/bàn phím**), dùng `PlatformViewLink`:

```dart
PlatformViewLink(
  viewType: viewType,
  surfaceFactory: (context, controller) => AndroidViewSurface(
    controller: controller as AndroidViewController,
    gestureRecognizers: const <Factory<OneSequenceGestureRecognizer>>{},
    hitTestBehavior: PlatformViewHitTestBehavior.opaque,
  ),
  onCreatePlatformView: (params) {
    return PlatformViewsService.initSurfaceAndroidView(
      id: params.id,
      viewType: viewType,
      layoutDirection: TextDirection.ltr,
      creationParams: const <String, dynamic>{},
      creationParamsCodec: const StandardMessageCodec(),
      onFocus: () => params.onFocusChanged(true),
    )
      ..addOnPlatformViewCreatedListener(params.onPlatformViewCreated)
      ..create();
  },
)
```

Dashboard của bạn không có ô nhập văn bản (chỉ chip, slider, nút), nên `AndroidView` đơn giản là đủ.

## 6. Cử chỉ (gesture): ai nhận chạm?

Mặc định Flutter có thể "nuốt" cuộn dọc nếu `AndroidView` nằm trong một widget cuộn. Với Dashboard:

- Đặt `AndroidView` **làm body chính**, không bọc trong `SingleChildScrollView`.
- Phần cuộn do **Compose** lo (`Modifier.verticalScroll`).
- Nếu cuộn không mượt, thêm `gestureRecognizers: {Factory<VerticalDragGestureRecognizer>(() => VerticalDragGestureRecognizer())}` vào `AndroidView`.

## 7. Safe area & kích thước

`AndroidView` chiếm đúng không gian Flutter cấp. Hãy để **Flutter** lo status bar/bottom bar (`Scaffold` + `SafeArea`), còn Compose chỉ vẽ trong ô đó, không tự xử lý window insets.

## 8. Truyền dữ liệu Flutter → Compose

| Nhu cầu | Cách |
|---------|------|
| Dữ liệu lúc khởi tạo (dark mode, ngôn ngữ) | `creationParams` (xem `args` trong `create`) |
| Cập nhật sau khi tạo (đổi theme) | MethodChannel **riêng cho từng view** `neuroloop/dashboard_$viewId`, hoặc dựng lại view với `key` mới |
| Compose → Flutter (báo "đã đặt báo thức") | Cùng channel riêng đó, hoặc EventChannel |

Mẫu channel riêng cho từng view (đặt trong `DashboardPlatformView`):

```kotlin
private val channel = MethodChannel(messenger, "neuroloop/dashboard_$viewId").apply {
    setMethodCallHandler { call, result ->
        when (call.method) {
            "setDarkMode" -> { holder.setDark(call.argument<Boolean>("dark") ?: false); result.success(null) }
            else -> result.notImplemented()
        }
    }
}
```

Cần `messenger` → truyền `flutterEngine.dartExecutor.binaryMessenger` vào factory: `DashboardViewFactory(messenger)`.

Bài 10 bản chuẩn **chỉ dùng `creationParams`** (đơn giản nhất); phần channel riêng để dành làm bài tập mở rộng.

## 9. Vòng đời & dọn dẹp

- Flutter có thể **tạo lại** PlatformView khi bạn chuyển tab (tuỳ cách giữ trạng thái tab của go_router; dự án dùng `StatefulShellBranch` nên widget thường được giữ sống).
- Mỗi lần view bị hủy: `dispose()` được gọi → **hủy coroutine scope, hủy composition**, hủy channel riêng nếu có.
- State của form (đang chọn 25 phút…) nằm trong `StateHolder` gắn với PlatformView → mất khi view bị hủy. Nếu muốn giữ, cho holder sống ở cấp `Application`/singleton hoặc lưu `SharedPreferences`.

## 10. Đánh đổi cần biết trước

| Được | Mất |
|------|-----|
| UI native thật, Material 3 chuẩn Android | Chỉ Android; iOS/web cần widget Flutter thay thế |
| Truy cập thẳng API Android, không qua channel | Hai bộ theme (Flutter vs Compose) phải đồng bộ thủ công |
| Học được Compose | Không có hot reload cho phần Kotlin |
| | Có chi phí PlatformView (bộ nhớ, đồng bộ cuộn) |
| | Test widget (flutter test) không phủ được phần Compose |

Quyết định hiện tại: **Dashboard = Compose trên Android; giữ lại `DashboardView` Flutter làm fallback** cho nền tảng khác. Rất ít code phải xóa, dễ quay lui.

⬅️ [08](08-tich-hop-flutter-kotlin.md) · ➡️ [10 — Thực hành Dashboard](10-thuc-hanh-dashboard-compose.md)
