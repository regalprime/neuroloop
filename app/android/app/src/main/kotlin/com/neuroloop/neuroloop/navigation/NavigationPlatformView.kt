package com.neuroloop.neuroloop.navigation

import android.content.Context
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.neuroloop.neuroloop.navigation.ui.NavigationScreen
import com.neuroloop.neuroloop.navigation.ui.NavigationTheme
import io.flutter.plugin.common.StandardMessageCodec
import io.flutter.plugin.platform.PlatformView
import io.flutter.plugin.platform.PlatformViewFactory

/**
 * Nhúng màn hình Compose vào tab Flutter qua `AndroidView(viewType: VIEW_TYPE)`.
 */
class NavigationPlatformViewFactory(
    private val activity: ComponentActivity,
) : PlatformViewFactory(StandardMessageCodec.INSTANCE) {

    override fun create(context: Context?, viewId: Int, args: Any?): PlatformView =
        NavigationPlatformView(activity)

    companion object {
        const val VIEW_TYPE = "neuroloop/navigation_view"
    }
}

private class NavigationPlatformView(activity: ComponentActivity) : PlatformView {

    private val composeView = ComposeView(activity).apply {
        // Flutter đặt view trong wrapper riêng → gắn owner trực tiếp cho chắc
        setViewTreeLifecycleOwner(activity)
        setViewTreeViewModelStoreOwner(activity)
        setViewTreeSavedStateRegistryOwner(activity)
        // Giữ composition khi Flutter tạm tháo view (đổi tab), chỉ huỷ khi activity huỷ / dispose()
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnLifecycleDestroyed(activity))
        setContent {
            NavigationTheme {
                NavigationScreen(activity = activity)
            }
        }
    }

    override fun getView(): View = composeView

    override fun dispose() {
        composeView.disposeComposition()
    }
}
