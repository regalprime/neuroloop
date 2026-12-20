package com.neuroloop.neuroloop.navigation

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import com.neuroloop.neuroloop.navigation.map.MapNavigationService
import com.neuroloop.neuroloop.navigation.map.MapSessionRepository

/**
 * Nhận "Chia sẻ" từ Google Maps (text/plain), lưu vào lịch sử rồi mở Google Maps dẫn đường.
 * Activity trong suốt, không có giao diện, tự đóng ngay.
 */
class ShareToNavigationActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NavigationRepository.init(applicationContext)
        handle(intent)
        finish()
    }

    private fun handle(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return

        val route = MapsShareParser.parse(
            text = intent.getStringExtra(Intent.EXTRA_TEXT),
            subject = intent.getStringExtra(Intent.EXTRA_SUBJECT),
        )
        if (route == null) {
            toast("Không đọc được lộ trình từ nội dung chia sẻ")
            return
        }

        NavigationRepository.addSharedRoute(route)

        if (!NavigationPermissions.isListenerEnabled(this)) {
            toast("Mở tab Navi trong NeuroLoop để cấp quyền đọc thông báo, nếu không Mi Band sẽ không nhận được chỉ dẫn")
        }

        val mode = NavigationRepository.state.value.travelMode

        // Bản đồ trên Mi Band theo đúng lộ trình vừa chia sẻ
        MapSessionRepository.init(applicationContext)
        if (MapSessionRepository.state.value.autoStartOnShare) {
            if (MapNavigationService.hasLocationPermission(this)) {
                MapNavigationService.start(this, route, mode)
            } else {
                toast("Bật quyền vị trí trong tab Navi để hiện bản đồ trên Mi Band")
            }
        }

        when (GoogleMapsLauncher.startNavigation(this, route, mode)) {
            GoogleMapsLauncher.Result.NAVIGATING -> toast("Bắt đầu dẫn đường tới ${route.title}")
            GoogleMapsLauncher.Result.ROUTE_PREVIEW -> toast("Bấm \"Bắt đầu\" trong Google Maps để gửi chỉ dẫn lên Mi Band")
            GoogleMapsLauncher.Result.FAILED -> toast("Không mở được Google Maps")
        }
    }

    private fun toast(message: String) {
        Toast.makeText(applicationContext, message, Toast.LENGTH_LONG).show()
    }
}
