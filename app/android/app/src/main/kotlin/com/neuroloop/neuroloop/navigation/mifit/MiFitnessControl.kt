package com.neuroloop.neuroloop.navigation.mifit

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings

/**
 * Nhường vòng tay khi cài app: vòng tay chỉ nhận MỘT app kết nối mỗi lúc (OpenMemeBand, BandNav cũng vậy).
 * Không có root thì app không buộc dừng được app khác — chỉ thử dọn tiến trình nền của Mi Fitness, nếu không được
 * thì mở trang "Thông tin ứng dụng" để người dùng bấm Buộc dừng một lần; cài xong mở lại Mi Fitness.
 */
object MiFitnessControl {

    fun installedPackage(context: Context): String? = XmsBinderApi.PACKAGES.firstOrNull { pkg ->
        try {
            context.packageManager.getPackageInfo(pkg, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    /** Thử đóng tiến trình nền của Mi Fitness (không có tác dụng nếu nó đang chạy dịch vụ tiền cảnh). */
    fun tryStopBackground(context: Context) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
        XmsBinderApi.PACKAGES.forEach { pkg ->
            try {
                am.killBackgroundProcesses(pkg)
            } catch (_: SecurityException) {
            }
        }
    }

    /** Mở trang Thông tin ứng dụng của Mi Fitness (có nút Buộc dừng). */
    fun openAppDetails(activity: Activity): Boolean {
        val pkg = installedPackage(activity) ?: return false
        return try {
            activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null)))
            true
        } catch (_: Exception) {
            false
        }
    }

    /** Mở lại Mi Fitness để nó nối lại vòng tay. */
    fun launch(activity: Activity): Boolean {
        val pkg = installedPackage(activity) ?: return false
        val intent = activity.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        return try {
            activity.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
