package com.neuroloop.neuroloop.navigation

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

/**
 * Đăng thông báo ngắn để app Mi Fitness chuyển lên Mi Band 9.
 *
 * Định dạng trên vòng tay:
 *   tiêu đề:  "→ 200 m"
 *   nội dung: "Rẽ phải vào Lê Lợi"
 *
 * Thông báo KHÔNG đặt ongoing: nhiều app đồng hồ (kể cả Mi Fitness) bỏ qua thông báo ongoing.
 */
object BandNotifier {

    const val CHANNEL_ID = "neuroloop_band_navigation"
    private const val NOTIFICATION_ID = 77_001
    private const val MAX_TEXT = 90

    /** @return chuỗi đã gửi, hoặc null nếu không gửi được (thiếu quyền). */
    fun showInstruction(
        context: Context,
        instruction: NavInstruction,
        includeEta: Boolean,
        icon: Bitmap?,
    ): String? {
        val title = listOfNotNull(instruction.maneuver.arrow, instruction.distanceText)
            .joinToString(" ")
        val textParts = mutableListOf(
            instruction.instruction.ifBlank { instruction.maneuver.label },
        )
        if (includeEta && !instruction.eta.isNullOrBlank()) textParts += instruction.eta
        val text = textParts.filter { it.isNotBlank() }.joinToString(" · ").take(MAX_TEXT)

        return if (post(context, title, text, icon, timeoutMs = null)) "$title  $text" else null
    }

    fun showEnded(context: Context) {
        post(context, "${Maneuver.ARRIVE.arrow} Kết thúc", "Đã kết thúc dẫn đường", null, timeoutMs = 15_000)
    }

    /** @return chuỗi đã gửi hoặc null nếu chưa có quyền gửi thông báo. */
    fun showTest(context: Context): String? {
        val title = "${Maneuver.RIGHT.arrow} 200 m"
        val text = "Rẽ phải vào Lê Lợi (thử)"
        return if (post(context, title, text, null, timeoutMs = 30_000)) "$title  $text" else null
    }

    fun cancel(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    fun canPost(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()

    @SuppressLint("MissingPermission")
    private fun post(
        context: Context,
        title: String,
        text: String,
        icon: Bitmap?,
        timeoutMs: Long?,
    ): Boolean {
        ensureChannel(context)
        if (!canPost(context)) return false

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_map)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVibrate(VIBRATION)
            .setOnlyAlertOnce(false)
            .setAutoCancel(true)
            .setShowWhen(true)
            .setWhen(System.currentTimeMillis())
            .setContentIntent(openAppIntent(context))

        if (icon != null) builder.setLargeIcon(icon)
        if (timeoutMs != null) builder.setTimeoutAfter(timeoutMs)

        return try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private fun openAppIntent(context: Context): PendingIntent? {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: return null
        launch.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        var flags = PendingIntent.FLAG_UPDATE_CURRENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags = flags or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(context, NOTIFICATION_ID, launch, flags)
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Dẫn đường Mi Band",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Chỉ dẫn rẽ từ Google Maps gửi lên Mi Band"
            setSound(null, null) // không kêu trên điện thoại, chỉ rung
            enableVibration(true)
            vibrationPattern = VIBRATION
        }
        manager.createNotificationChannel(channel)
    }

    private val VIBRATION = longArrayOf(0, 200, 120, 200)
}
