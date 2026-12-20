package com.neuroloop.neuroloop.navigation

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

object NavigationPermissions {

    private const val REQUEST_POST_NOTIFICATIONS = 7702

    /** Mi Fitness (bản quốc tế + Trung Quốc) và Zepp Life cho các đời Mi Band cũ. */
    private val wearablePackages = listOf("com.xiaomi.wearable", "com.mi.health", "com.xiaomi.hm.health")

    private var askedPostNotifications = false

    fun isListenerEnabled(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    fun canPostNotifications(context: Context): Boolean = BandNotifier.canPost(context)

    fun isMapsInstalled(context: Context): Boolean = isInstalled(context, GoogleMapsLauncher.MAPS_PACKAGE)

    fun installedWearableApp(context: Context): String? =
        wearablePackages.firstOrNull { isInstalled(context, it) }

    fun openListenerSettings(context: Context) {
        val detail = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
                Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                ComponentName(context, MapsNotificationListener::class.java).flattenToString(),
            )
        } else null
        if (detail != null && start(context, detail)) return
        start(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    /** Lần đầu: hỏi quyền POST_NOTIFICATIONS (Android 13+). Sau đó: mở cài đặt thông báo của app. */
    fun requestPostNotifications(activity: Activity) {
        val needsRuntime = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsRuntime && !askedPostNotifications) {
            askedPostNotifications = true
            ActivityCompat.requestPermissions(
                activity,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                REQUEST_POST_NOTIFICATIONS,
            )
            return
        }
        openAppNotificationSettings(activity)
    }

    fun openAppNotificationSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
        }
        start(context, intent)
    }

    /** Mở Mi Fitness; chưa cài thì mở trang Play Store. */
    fun openWearableApp(context: Context): Boolean {
        installedWearableApp(context)?.let { pkg ->
            context.packageManager.getLaunchIntentForPackage(pkg)?.let { return start(context, it) }
        }
        return start(context, Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.xiaomi.wearable"))) ||
            start(
                context,
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://play.google.com/store/apps/details?id=com.xiaomi.wearable"),
                ),
            )
    }

    private fun isInstalled(context: Context, pkg: String): Boolean = try {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(pkg, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    private fun start(context: Context, intent: Intent): Boolean {
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
