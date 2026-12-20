import 'package:flutter/foundation.dart';
import 'package:flutter/gestures.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

/// Tab "Navi": giao diện viết bằng Kotlin/Compose phía Android
/// (`navigation/ui/NavigationScreen.kt`), nhúng vào đây qua platform view.
class NavigationView extends StatelessWidget {
  const NavigationView({super.key});

  static const viewType = 'neuroloop/navigation_view';

  @override
  Widget build(BuildContext context) {
    if (defaultTargetPlatform != TargetPlatform.android) {
      return const Scaffold(
        body: Center(
          child: Text('Dẫn đường Mi Band chỉ hỗ trợ Android'),
        ),
      );
    }

    return Scaffold(
      body: SafeArea(
        bottom: false,
        child: AndroidView(
          viewType: viewType,
          creationParamsCodec: const StandardMessageCodec(),
          // Giao toàn bộ thao tác chạm/cuộn cho màn hình Compose
          gestureRecognizers: <Factory<OneSequenceGestureRecognizer>>{
            Factory<OneSequenceGestureRecognizer>(
              () => EagerGestureRecognizer(),
            ),
          },
        ),
      ),
    );
  }
}
