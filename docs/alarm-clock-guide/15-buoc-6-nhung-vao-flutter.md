# 15 — Bước 6: Nhúng vào tab Dashboard của Flutter

Màn Compose đã xong. Bước cuối: cho Flutter hiển thị nó trong tab Dashboard, đúng cách tab **Navi** (Mi Band) đang làm.

> Đọc trước: [kotlin-guide/09 — Nhúng Compose vào Flutter](../kotlin-guide/09-nhung-compose-vao-flutter.md) (PlatformView là gì, đánh đổi hiệu năng).

```
Flutter                                     Kotlin
AlarmClockView (Dart)                       AlarmClockViewFactory.create()
  AndroidView(                                └─ AlarmClockPlatformView
    viewType: 'neuroloop/alarm_clock', ─────►       └─ ComposeView
    creationParams: {'isDark': true})                    └─ AlarmClockTheme { AlarmClockRoute() }
```

---

## 6.1 Kotlin: `alarmclock/bridge/AlarmClockPlatformView.kt`

```kotlin
package com.neuroloop.neuroloop.alarmclock.bridge

import android.content.Context
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.neuroloop.neuroloop.alarmclock.presentation.home.AlarmClockRoute
import com.neuroloop.neuroloop.alarmclock.presentation.theme.AlarmClockTheme
import io.flutter.plugin.common.StandardMessageCodec
import io.flutter.plugin.platform.PlatformView
import io.flutter.plugin.platform.PlatformViewFactory

/**
 * Flutter gọi `AndroidView(viewType: VIEW_TYPE, creationParams: {'isDark': bool})`
 * → factory này tạo một ComposeView chứa màn Đồng hồ.
 */
class AlarmClockViewFactory(
    private val activity: ComponentActivity,
) : PlatformViewFactory(StandardMessageCodec.INSTANCE) {

    override fun create(context: Context?, viewId: Int, args: Any?): PlatformView {
        val params = args as? Map<*, *>
        val isDark = params?.get("isDark") as? Boolean ?: false
        return AlarmClockPlatformView(activity, isDark)
    }

    companion object {
        const val VIEW_TYPE = "neuroloop/alarm_clock"
    }
}

private class AlarmClockPlatformView(
    activity: ComponentActivity,
    isDark: Boolean,
) : PlatformView {

    private val composeView = ComposeView(activity).apply {
        // Gắn "chủ" vòng đời/ViewModel/SavedState = MainActivity → hiltViewModel() hoạt động.
        setViewTreeLifecycleOwner(activity)
        setViewTreeViewModelStoreOwner(activity)
        setViewTreeSavedStateRegistryOwner(activity)
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnLifecycleDestroyed(activity))
        setContent {
            AlarmClockTheme(darkTheme = isDark) {
                AlarmClockRoute()
            }
        }
    }

    override fun getView(): View = composeView

    override fun dispose() {
        composeView.disposeComposition()
    }
}
```

- `args as? Map<*, *>`: Flutter gửi `creationParams` qua `StandardMessageCodec` → đến Kotlin là `Map`. `Map<*, *>` = "map với kiểu khoá/giá trị không biết trước" (Dart: `Map<dynamic, dynamic>`).
- `setViewTree…Owner(activity)`: không có 3 dòng này, `hiltViewModel()` và `collectAsStateWithLifecycle()` không tìm được chủ → crash `ViewTreeLifecycleOwner not found`.
- `DisposeOnLifecycleDestroyed(activity)`: Flutter tạm tháo view khi đổi tab; giữ composition đến khi Activity huỷ để không mất trạng thái.

## 6.2 Kotlin: sửa `MainActivity.kt`

Ba thay đổi (giữ nguyên mọi thứ khác: MethodChannel alarm cũ, PDF, Navigation):

**(a)** Thêm import:
```kotlin
import com.neuroloop.neuroloop.alarmclock.bridge.AlarmClockViewFactory
import dagger.hilt.android.AndroidEntryPoint
```

**(b)** Gắn annotation lên class — bắt buộc để `hiltViewModel()` trong ComposeView hoạt động (bài 06 mục 3.8):
```kotlin
@AndroidEntryPoint
class MainActivity : FlutterFragmentActivity() {
```

**(c)** Cuối hàm `configureFlutterEngine`, ngay sau khối đăng ký `NavigationPlatformViewFactory`:
```kotlin
        // -------------------------
        // Đồng hồ báo thức (Compose + Hilt)
        // -------------------------
        flutterEngine
            .platformViewsController
            .registry
            .registerViewFactory(
                AlarmClockViewFactory.VIEW_TYPE,
                AlarmClockViewFactory(this),
            )
```

## 6.3 Dart: `lib/features/dashboard/presentation/alarm_clock_view.dart` (file mới)

```dart
import 'package:flutter/foundation.dart';
import 'package:flutter/gestures.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

/// Tab Dashboard: màn Đồng hồ (Ngủ ngắn + Pomodoro) viết bằng Kotlin/Compose
/// (`android/.../alarmclock/`), nhúng vào đây qua platform view.
class AlarmClockView extends StatelessWidget {
  const AlarmClockView({super.key});

  /// Phải trùng với `AlarmClockViewFactory.VIEW_TYPE` bên Kotlin.
  static const viewType = 'neuroloop/alarm_clock';

  @override
  Widget build(BuildContext context) {
    if (defaultTargetPlatform != TargetPlatform.android) {
      return const Scaffold(
        body: Center(child: Text('Đồng hồ báo thức chỉ hỗ trợ Android')),
      );
    }

    final isDark = Theme.of(context).brightness == Brightness.dark;

    return Scaffold(
      body: SafeArea(
        bottom: false,
        child: AndroidView(
          // Đổi theme sáng/tối → key đổi → Flutter tạo lại view với creationParams mới.
          key: ValueKey(isDark),
          viewType: viewType,
          creationParams: <String, dynamic>{'isDark': isDark},
          creationParamsCodec: const StandardMessageCodec(),
          gestureRecognizers: <Factory<OneSequenceGestureRecognizer>>{
            Factory<OneSequenceGestureRecognizer>(() => EagerGestureRecognizer()),
          },
        ),
      ),
    );
  }
}
```

- `key: ValueKey(isDark)`: `creationParams` chỉ được gửi **lúc tạo** view. Đổi theme → key đổi → Flutter huỷ view cũ, tạo view mới với `isDark` mới. ViewModel vẫn giữ nguyên (nó gắn với Activity, không gắn với view).
- `EagerGestureRecognizer`: giao mọi thao tác chạm cho Compose — nếu không, Flutter có thể "giành" thao tác kéo thanh trượt.

## 6.4 Dart: sửa `lib/core/router/app_router.dart`

**(a)** Import: thay
```dart
import 'package:neuroloop/features/dashboard/presentation/dashboard_scope.dart';
import 'package:neuroloop/features/dashboard/presentation/dashboard_view.dart';
```
bằng
```dart
import 'package:neuroloop/features/dashboard/presentation/alarm_clock_view.dart';
```

**(b)** Trong `_dashboardBranch()`, thay
```dart
            return const DashboardScope(
              child: DashboardView(),
            );
```
bằng
```dart
            return const AlarmClockView();
```

---

## ✅ Kiểm tra bước 6

```powershell
cd app
flutter run --flavor dev -t lib/main/main_dev.dart
```

Tab Dashboard hiện màn **Đồng hồ** với hai tab Ngủ ngắn / Pomodoro. Giờ làm **toàn bộ** checklist ở [16](16-chay-thu-va-checklist.md).

Commit gợi ý: `feat(alarm-clock): nhúng màn đồng hồ vào tab Dashboard`

---

## 6.5 Dọn dẹp (tuỳ chọn — làm sau khi checklist 16 đã đạt)

Dashboard Flutter cũ giờ không còn được dùng. Gỡ dần, mỗi bước build lại:

1. **Flutter:**
   - Xoá `lib/features/dashboard/presentation/dashboard_view.dart`, `dashboard_scope.dart`, thư mục `presentation/bloc/`.
   - Xoá `domain/usecases/*`, `domain/repositories/alarm_repository.dart`, `domain/entities/alarm.dart`, `domain/enums/`, `data/repositories_impl/`.
   - Trong `lib/core/di/injection.dart`: xoá các dòng đăng ký `AlarmRepository`, 4 use case alarm, `AlarmBloc`, `AlarmPlatformService`; xoá `lib/core/platform/alarm_platform_service.dart` nếu không còn ai dùng.
   - `flutter analyze` → sửa mọi import còn sót.
2. **Kotlin:**
   - Trong `MainActivity.kt`: xoá khối `MethodChannel(... channelName ...)` (các case `scheduleAlarm`, `cancelAlarm`, `openExactAlarmSettings`, `requestNotificationPermission`) và biến `channelName`.
   - Xoá thư mục `alarm/` (`AlarmManagerHelper`, `AlarmNotificationManager`, `AlarmReceiver`).
   - Xoá `dashboard/DashboardUiState.kt` (file rỗng từ bài cũ).
3. Chạy lại unit test + checklist 16.

Dùng tìm kiếm toàn dự án (Ctrl+Shift+F) với `AlarmBloc`, `AlarmManagerHelper`, `com.neuroloop.neuroloop/alarm` để chắc chắn không còn chỗ nào tham chiếu.

Commit gợi ý: `refactor(dashboard): gỡ màn báo thức Flutter cũ`
