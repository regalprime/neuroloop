package com.neuroloop.neuroloop.navigation

import android.app.Notification
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Icon
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Đọc thông báo dẫn đường của Google Maps và chuyển cho [NavigationRepository].
 * Người dùng phải bật "Truy cập thông báo" cho NeuroLoop trong Cài đặt.
 */
class MapsNotificationListener : NotificationListenerService() {

    private var activeKey: String? = null

    override fun onCreate() {
        super.onCreate()
        NavigationRepository.init(applicationContext)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        NavigationRepository.setListenerConnected(true)
        // Maps có thể đang dẫn đường sẵn trước khi listener kết nối
        try {
            activeNotifications
                ?.filter { it.packageName == GoogleMapsLauncher.MAPS_PACKAGE }
                ?.forEach { handle(it) }
        } catch (_: SecurityException) {
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        NavigationRepository.setListenerConnected(false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            requestRebind(ComponentName(this, MapsNotificationListener::class.java))
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName != GoogleMapsLauncher.MAPS_PACKAGE) return
        handle(sbn)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.packageName != GoogleMapsLauncher.MAPS_PACKAGE) return
        if (sbn.key == activeKey) {
            activeKey = null
            NavigationRepository.onNavigationEnded(applicationContext)
        }
    }

    private fun handle(sbn: StatusBarNotification) {
        val n = sbn.notification ?: return
        val isNavCategory = n.category == Notification.CATEGORY_NAVIGATION
        val isOngoing = n.flags and Notification.FLAG_ONGOING_EVENT != 0
        if (!isNavCategory && !isOngoing) return

        val extras = n.extras ?: return
        val parsed = MapsNotificationParser.parse(
            title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
            text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
            subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString(),
            bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString(),
        ) ?: return

        // Thông báo ongoing khác của Maps (chia sẻ vị trí, ...) không có khoảng cách / hướng rẽ
        if (!isNavCategory && parsed.distanceMeters == null && parsed.maneuver == Maneuver.UNKNOWN) return

        val icon = largeIcon(n)
        val instruction = if (parsed.maneuver == Maneuver.UNKNOWN) {
            parsed.copy(maneuver = IconDirectionGuesser.guess(icon))
        } else parsed

        activeKey = sbn.key
        NavigationRepository.onMapsInstruction(applicationContext, instruction, icon)
    }

    private fun largeIcon(n: Notification): Bitmap? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            n.getLargeIcon()?.let { iconToBitmap(it) }
        } else {
            @Suppress("DEPRECATION")
            n.largeIcon
        }
    } catch (_: Exception) {
        null
    }

    private fun iconToBitmap(icon: Icon): Bitmap? {
        val drawable = icon.loadDrawable(this) ?: return null
        if (drawable is BitmapDrawable && drawable.bitmap != null) return drawable.bitmap
        val w = drawable.intrinsicWidth.takeIf { it > 0 } ?: 96
        val h = drawable.intrinsicHeight.takeIf { it > 0 } ?: 96
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, w, h)
        drawable.draw(canvas)
        return bmp
    }
}
