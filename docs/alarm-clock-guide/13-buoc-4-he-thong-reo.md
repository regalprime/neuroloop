# 13 — Bước 4: Hệ thống reo (system, DI, màn reo, manifest)

Bước lớn nhất: mọi thứ cần để điện thoại **thật sự reo** — hẹn alarm, nhận alarm, foreground service phát chuông, notification full-screen, màn hình reo trên màn khoá, khôi phục sau khởi động lại, và module Hilt nối tất cả.

> Đọc trước: [07](07-he-thong-bao-thuc-android.md) (bắt buộc), [06](06-dependency-injection-hilt.md) mục 3.3–3.8.

Thứ tự tạo file dưới đây được sắp để **mỗi file chỉ dùng thứ đã có**. Gõ đến đâu, Android Studio hết gạch đỏ đến đó.

---

## 4.1 Chuỗi hiển thị: `res/values/strings_alarm_clock.xml`

Tạo file trong `app/android/app/src/main/res/values/`. Chứa chuỗi cho cả bước 4 lẫn bước 5.

```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Chuỗi của tính năng Đồng hồ báo thức. Muốn thêm tiếng Anh: tạo res/values-en/strings_alarm_clock.xml -->
<resources>
    <string name="alarm_clock_title">Đồng hồ</string>
    <string name="alarm_tab_nap">Ngủ ngắn</string>
    <string name="alarm_tab_pomodoro">Pomodoro</string>

    <!-- Ngủ ngắn -->
    <string name="nap_pick_title">Báo thức sau…</string>
    <string name="nap_preset_minutes">%1$d phút</string>
    <string name="nap_custom_title">Tuỳ chỉnh</string>
    <string name="nap_start_custom">Ngủ %1$d phút</string>
    <string name="nap_will_ring_at">Sẽ reo lúc %1$s</string>
    <string name="nap_running_caption">Ngủ ngon nhé</string>

    <!-- Pomodoro -->
    <string name="phase_focus">Tập trung</string>
    <string name="phase_short_break">Nghỉ ngắn</string>
    <string name="phase_long_break">Nghỉ dài</string>
    <string name="pomodoro_session_progress">Phiên %1$d/%2$d</string>
    <string name="pomodoro_start">Bắt đầu Pomodoro</string>
    <string name="pomodoro_settings_title">Cài đặt (phút)</string>
    <string name="pomodoro_settings_hint">Thay đổi áp dụng từ phase kế tiếp</string>
    <string name="pomodoro_settings_focus">Tập trung</string>
    <string name="pomodoro_settings_short_break">Nghỉ ngắn</string>
    <string name="pomodoro_settings_long_break">Nghỉ dài</string>
    <string name="pomodoro_settings_sessions">Số phiên trước nghỉ dài</string>

    <!-- Hành động -->
    <string name="action_pause">Tạm dừng</string>
    <string name="action_resume">Tiếp tục</string>
    <string name="action_skip">Bỏ qua</string>
    <string name="action_stop">Dừng</string>
    <string name="action_cancel">Huỷ</string>
    <string name="action_extend_5">+5 phút</string>
    <string name="action_start_phase">Bắt đầu %1$s</string>
    <string name="alarm_action_dismiss">Tắt</string>
    <string name="alarm_action_snooze">Báo lại 5 phút</string>
    <string name="alarm_action_next_phase">Phase kế tiếp</string>
    <string name="alarm_action_stop_pomodoro">Dừng Pomodoro</string>

    <!-- Đang reo -->
    <string name="ringing_title_nap">Dậy thôi!</string>
    <string name="ringing_title_focus_done">Hết giờ tập trung</string>
    <string name="ringing_title_break_done">Hết giờ nghỉ</string>
    <string name="ringing_title_generic">Hết giờ!</string>
    <string name="ringing_message_nap">Giấc ngủ ngắn đã xong</string>
    <string name="ringing_message_focus_done">Đứng dậy, vươn vai một chút</string>
    <string name="ringing_message_break_done">Quay lại tập trung nào</string>
    <string name="ringing_message_generic">NeuroLoop</string>
    <string name="other_session_running">Đang có phiên khác chạy. Bắt đầu phiên mới sẽ thay thế nó.</string>

    <!-- Thay thế phiên -->
    <string name="replace_dialog_title">Thay phiên đang chạy?</string>
    <string name="replace_dialog_message">Phiên hiện tại sẽ bị huỷ.</string>
    <string name="replace_dialog_confirm">Thay thế</string>

    <!-- Quyền -->
    <string name="permission_fix">Cấp quyền</string>
    <string name="permission_exact_alarm">Cần quyền \"Báo thức &amp; lời nhắc\" để hẹn giờ chính xác.</string>
    <string name="permission_notifications">Cần quyền thông báo để hiện nút Tắt / Báo lại.</string>
    <string name="permission_full_screen">Cần quyền hiện toàn màn hình để báo thức bật lên khi khoá máy.</string>

    <!-- Kênh thông báo -->
    <string name="alarm_channel_name">Báo thức đang reo</string>
    <string name="alarm_channel_description">Chuông báo thức Ngủ ngắn và Pomodoro</string>
</resources>
```

`\"` thoát dấu nháy kép, `&amp;` là ký tự `&` trong XML.

## 4.2 Tiện ích hiển thị dùng chung (`presentation/common/`)

### `Labels.kt` — enum/model → id chuỗi
```kotlin
package com.neuroloop.neuroloop.alarmclock.presentation.common

import androidx.annotation.StringRes
import com.neuroloop.neuroloop.R
import com.neuroloop.neuroloop.alarmclock.domain.model.AlarmPermission
import com.neuroloop.neuroloop.alarmclock.domain.model.PomodoroPhase
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerKind

/** Ánh xạ model → id chuỗi. Dùng chung cho UI Compose và notification. */
@StringRes
fun PomodoroPhase.labelRes(): Int = when (this) {
    PomodoroPhase.FOCUS -> R.string.phase_focus
    PomodoroPhase.SHORT_BREAK -> R.string.phase_short_break
    PomodoroPhase.LONG_BREAK -> R.string.phase_long_break
}

@StringRes
fun AlarmPermission.messageRes(): Int = when (this) {
    AlarmPermission.EXACT_ALARM -> R.string.permission_exact_alarm
    AlarmPermission.NOTIFICATIONS -> R.string.permission_notifications
    AlarmPermission.FULL_SCREEN -> R.string.permission_full_screen
}

@StringRes
fun ringingTitleRes(kind: TimerKind?): Int = when (kind) {
    is TimerKind.Nap -> R.string.ringing_title_nap
    is TimerKind.Pomodoro ->
        if (kind.phase == PomodoroPhase.FOCUS) R.string.ringing_title_focus_done else R.string.ringing_title_break_done
    null -> R.string.ringing_title_generic
}

@StringRes
fun ringingMessageRes(kind: TimerKind?): Int = when (kind) {
    is TimerKind.Nap -> R.string.ringing_message_nap
    is TimerKind.Pomodoro ->
        if (kind.phase == PomodoroPhase.FOCUS) R.string.ringing_message_focus_done else R.string.ringing_message_break_done
    null -> R.string.ringing_message_generic
}
```

`@StringRes` báo cho lint biết `Int` này là id chuỗi — truyền nhầm id màu sẽ bị cảnh báo.

### `TimeFormat.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.presentation.common

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Định dạng thời gian thuần Kotlin — test được trên JVM. */
object TimeFormat {

    /** 1_500_000 → "25:00"; 3_725_000 → "1:02:05". Làm tròn LÊN để không hiện "00:00" khi còn 0,5s. */
    fun remaining(millis: Long): String {
        val totalSeconds = (millis.coerceAtLeast(0L) + 999L) / 1_000L
        val hours = totalSeconds / 3_600
        val minutes = (totalSeconds % 3_600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            "%d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%02d:%02d".format(minutes, seconds)
        }
    }

    /** Mốc thời gian → "14:32" theo giờ máy. */
    fun clock(epochMillis: Long, locale: Locale = Locale.getDefault()): String =
        SimpleDateFormat("HH:mm", locale).format(Date(epochMillis))
}
```

`(millis + 999) / 1000` = chia làm tròn **lên**: còn 0,4 giây vẫn hiện `00:01`, tránh cảnh vòng tròn hiện `00:00` mà chưa reo.

### `PermissionIntents.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.presentation.common

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.neuroloop.neuroloop.alarmclock.domain.model.AlarmPermission

/** Intent mở ĐÚNG màn cài đặt của từng quyền (máy cũ → màn thông tin ứng dụng). */
fun permissionSettingsIntent(context: Context, permission: AlarmPermission): Intent {
    val packageUri = Uri.parse("package:${context.packageName}")
    val intent = when (permission) {
        AlarmPermission.EXACT_ALARM ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, packageUri)
            } else {
                null
            }
        AlarmPermission.NOTIFICATIONS ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            } else {
                null
            }
        AlarmPermission.FULL_SCREEN ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, packageUri)
            } else {
                null
            }
    }
    return intent ?: Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
}
```

## 4.3 Theme: `presentation/theme/AlarmClockTheme.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Indigo = Color(0xFF5B5FEF)
private val IndigoLight = Color(0xFFB9BBFF)
private val Coral = Color(0xFFFF7A59)

private val LightColors = lightColorScheme(
    primary = Indigo,
    secondary = Coral,
    background = Color(0xFFF7F7FB),
    surface = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = IndigoLight,
    secondary = Coral,
    background = Color(0xFF111218),
    surface = Color(0xFF1B1C24),
)

/** Theme riêng cho màn Compose — tương đương ThemeData của Flutter. */
@Composable
fun AlarmClockTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
```

---

## 4.4 Cài đặt các "cổng" domain (`system/`)

### `WallClock.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.system

import com.neuroloop.neuroloop.alarmclock.domain.platform.Clock
import javax.inject.Inject

/** Đồng hồ thật. (Đặt tên WallClock để không trùng android.os.SystemClock.) */
class WallClock @Inject constructor() : Clock {
    override fun nowMillis(): Long = System.currentTimeMillis()
}
```

### `AndroidAlarmScheduler.kt`
Dòng `AlarmTriggerReceiver` sẽ đỏ cho đến khi tạo file ở 4.6 — cứ gõ tiếp.

```kotlin
package com.neuroloop.neuroloop.alarmclock.system

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.neuroloop.neuroloop.MainActivity
import com.neuroloop.neuroloop.alarmclock.domain.platform.AlarmScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * Hẹn giờ bằng AlarmManager.setAlarmClock():
 * - Chính xác tới giây, đánh thức máy kể cả khi Doze.
 * - Hệ thống coi đây là "đồng hồ báo thức" do người dùng đặt → hiện icon ⏰ trên status bar.
 * - Được phép khởi động foreground service từ nền khi alarm nổ.
 */
class AndroidAlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) : AlarmScheduler {

    private val alarmManager: AlarmManager = context.getSystemService(AlarmManager::class.java)

    override fun canScheduleExactAlarms(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    override fun schedule(triggerAtMillis: Long) {
        // showIntent: chạm vào icon ⏰ ở status bar sẽ mở app.
        val info = AlarmManager.AlarmClockInfo(triggerAtMillis, openAppIntent())
        alarmManager.setAlarmClock(info, fireIntent())
    }

    override fun cancel() {
        alarmManager.cancel(fireIntent())
    }

    /** Cùng requestCode + cùng Intent → hẹn lại sẽ THAY alarm cũ, không tạo thêm. */
    private fun fireIntent(): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_FIRE,
        Intent(context, AlarmTriggerReceiver::class.java).setAction(AlarmTriggerReceiver.ACTION_FIRE),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        context,
        REQUEST_SHOW,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private companion object {
        const val REQUEST_FIRE = 7_001
        const val REQUEST_SHOW = 7_002
    }
}
```

### `AndroidAlarmPermissionChecker.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.system

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import com.neuroloop.neuroloop.alarmclock.domain.model.AlarmPermission
import com.neuroloop.neuroloop.alarmclock.domain.platform.AlarmPermissionChecker
import com.neuroloop.neuroloop.alarmclock.domain.platform.AlarmScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class AndroidAlarmPermissionChecker @Inject constructor(
    @ApplicationContext private val context: Context,
    private val scheduler: AlarmScheduler,
) : AlarmPermissionChecker {

    override fun missingPermissions(): Set<AlarmPermission> = buildSet {
        if (!scheduler.canScheduleExactAlarms()) add(AlarmPermission.EXACT_ALARM)
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) add(AlarmPermission.NOTIFICATIONS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val manager = context.getSystemService(NotificationManager::class.java)
            if (!manager.canUseFullScreenIntent()) add(AlarmPermission.FULL_SCREEN)
        }
    }
}
```

### `ServiceRingingController.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.system

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.neuroloop.neuroloop.alarmclock.domain.platform.RingingController
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Bật/tắt chuông = bật/tắt AlarmRingingService. */
class ServiceRingingController @Inject constructor(
    @ApplicationContext private val context: Context,
) : RingingController {

    override fun startRinging() {
        ContextCompat.startForegroundService(context, Intent(context, AlarmRingingService::class.java))
    }

    override fun stopRinging() {
        context.stopService(Intent(context, AlarmRingingService::class.java))
    }
}
```

`ContextCompat.startForegroundService` tự chọn `startForegroundService` (Android 8+) hoặc `startService` (cũ hơn).

---

## 4.5 Phát chuông & notification

### `RingtonePlayer.kt`
Class thường (không Hilt) — service tự tạo và tự huỷ nó, vì nó giữ tài nguyên phần cứng (MediaPlayer) gắn với vòng đời service.

```kotlin
package com.neuroloop.neuroloop.alarmclock.system

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Phát chuông báo thức lặp vô hạn + rung, theo luồng âm thanh ALARM của máy. */
class RingtonePlayer(private val context: Context) {

    private var mediaPlayer: MediaPlayer? = null

    private val vibrator: Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }

    private val alarmAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM) // âm lượng "Báo thức", kêu cả khi máy để im lặng
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    fun start() {
        if (mediaPlayer != null) return // đang reo rồi
        mediaPlayer = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(alarmAttributes)
                setDataSource(context, alarmUri())
                isLooping = true
                prepare()
                start()
            }
        }.getOrNull() // không phát được nhạc thì vẫn còn rung
        vibrate()
    }

    fun stop() {
        mediaPlayer?.let { player ->
            runCatching { player.stop() }
            player.release()
        }
        mediaPlayer = null
        vibrator?.cancel()
    }

    private fun alarmUri(): Uri =
        RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)

    private fun vibrate() {
        val pattern = longArrayOf(0, 800, 600) // nghỉ 0ms, rung 800ms, nghỉ 600ms, lặp
        val vibrator = vibrator ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0), alarmAttributes)
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(pattern, 0)
        }
    }
}
```

### `AlarmNotifications.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.neuroloop.neuroloop.R
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerKind
import com.neuroloop.neuroloop.alarmclock.presentation.common.ringingMessageRes
import com.neuroloop.neuroloop.alarmclock.presentation.common.ringingTitleRes
import com.neuroloop.neuroloop.alarmclock.presentation.ringing.AlarmRingingActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Tạo kênh + notification "đang reo" (có full-screen intent và các nút hành động). */
@Singleton
class AlarmNotifications @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    fun buildRinging(kind: TimerKind?): Notification {
        ensureChannel()
        val fullScreen = PendingIntent.getActivity(
            context,
            REQUEST_FULL_SCREEN,
            Intent(context, AlarmRingingActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(context.getString(ringingTitleRes(kind)))
            .setContentText(context.getString(ringingMessageRes(kind)))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setContentIntent(fullScreen)
            .setFullScreenIntent(fullScreen, true) // khoá máy → mở thẳng AlarmRingingActivity

        when (kind) {
            is TimerKind.Pomodoro -> {
                builder.addAction(0, context.getString(R.string.alarm_action_next_phase), actionIntent(AlarmActionReceiver.ACTION_NEXT_PHASE))
                builder.addAction(0, context.getString(R.string.alarm_action_stop_pomodoro), actionIntent(AlarmActionReceiver.ACTION_DISMISS))
            }
            else -> {
                builder.addAction(0, context.getString(R.string.alarm_action_snooze), actionIntent(AlarmActionReceiver.ACTION_SNOOZE))
                builder.addAction(0, context.getString(R.string.alarm_action_dismiss), actionIntent(AlarmActionReceiver.ACTION_DISMISS))
            }
        }
        return builder.build()
    }

    /** Cập nhật nội dung notification đang hiện (khi đã đọc được loại phiên). */
    @Suppress("MissingPermission") // đã kiểm tra areNotificationsEnabled()
    fun update(kind: TimerKind?) {
        val manager = NotificationManagerCompat.from(context)
        if (manager.areNotificationsEnabled()) manager.notify(NOTIFICATION_ID, buildRinging(kind))
    }

    private fun actionIntent(action: String): PendingIntent = PendingIntent.getBroadcast(
        context,
        action.hashCode(), // mỗi nút một requestCode riêng
        Intent(context, AlarmActionReceiver::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.alarm_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.alarm_channel_description)
            setSound(null, null) // âm thanh do RingtonePlayer phát, không để notification kêu chồng
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    companion object {
        const val NOTIFICATION_ID = 7_100
        private const val CHANNEL_ID = "alarm_clock_ringing"
        private const val REQUEST_FULL_SCREEN = 7_101
    }
}
```

- `action.hashCode()` làm requestCode: mỗi nút một PendingIntent riêng (bài 07 mục 3).
- `@Suppress("MissingPermission")`: lint không biết ta đã kiểm tra `areNotificationsEnabled()` nên cảnh báo — ta tắt cảnh báo **có lý do**, ghi rõ trong comment.

### `AlarmRingingService.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.system

import android.app.Notification
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.neuroloop.neuroloop.alarmclock.domain.model.kindOrNull
import com.neuroloop.neuroloop.alarmclock.domain.repository.TimerRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Foreground service giữ chuông reo. "Foreground" = có notification thường trực, nên hệ thống
 * không giết nó khi app ở nền. Tự dừng sau [AUTO_STOP_MILLIS] nếu không ai bấm.
 */
@AndroidEntryPoint
class AlarmRingingService : Service() {

    @Inject lateinit var repository: TimerRepository
    @Inject lateinit var notifications: AlarmNotifications

    private lateinit var player: RingtonePlayer
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var autoStopJob: Job? = null

    override fun onCreate() {
        super.onCreate() // Hilt tiêm dependency tại đây
        player = RingtonePlayer(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Phải gọi startForeground() thật nhanh (vài giây) sau startForegroundService().
        startInForeground(notifications.buildRinging(kind = null))
        player.start()

        scope.launch {
            val kind = repository.session.first().kindOrNull
            notifications.update(kind) // đổi nội dung + nút theo Ngủ ngắn / Pomodoro
        }

        autoStopJob?.cancel()
        autoStopJob = scope.launch {
            delay(AUTO_STOP_MILLIS)
            stopSelf()
        }
        // Bị hệ thống giết thì KHÔNG tự khởi động lại (tránh reo lại vô cớ).
        return START_NOT_STICKY
    }

    private fun startInForeground(notification: Notification) {
        val id = AlarmNotifications.NOTIFICATION_ID
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            try {
                // Loại dành cho app báo thức có quyền exact alarm (Android 14+).
                startForeground(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED)
            } catch (e: RuntimeException) {
                // Phòng hờ ROM không cho → dùng loại phát media.
                startForeground(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            }
        } else {
            startForeground(id, notification)
        }
    }

    override fun onDestroy() {
        player.stop()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null // không cho bind, chỉ start/stop

    private companion object {
        const val AUTO_STOP_MILLIS = 10 * 60_000L
    }
}
```

- `Dispatchers.Main.immediate`: chạy coroutine trên main thread, và nếu đang ở main thì chạy **ngay** không xếp hàng.
- `onDestroy` gọi `player.stop()` **trước** `super.onDestroy()`: dọn tài nguyên của mình trước khi lớp cha dọn phần của nó.
- `stopService()` từ bất kỳ đâu (nút Tắt) → `onDestroy` → chuông dừng. Một đường tắt duy nhất.

---

## 4.6 Nhận sự kiện hệ thống (BroadcastReceiver)

### `AlarmTriggerReceiver.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.neuroloop.neuroloop.alarmclock.di.ApplicationScope
import com.neuroloop.neuroloop.alarmclock.domain.usecase.OnAlarmFiredUseCase
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

/** AlarmManager gọi vào đây đúng giờ hẹn. */
@AndroidEntryPoint
class AlarmTriggerReceiver : BroadcastReceiver() {

    @Inject lateinit var onAlarmFired: OnAlarmFiredUseCase
    @Inject @ApplicationScope lateinit var appScope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE) return
        // onReceive phải xong trong ~10s; goAsync() cho phép làm việc bất đồng bộ ngắn.
        val pending = goAsync()
        appScope.launch {
            try {
                onAlarmFired()
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_FIRE = "com.neuroloop.neuroloop.alarmclock.FIRE"
    }
}
```

### `AlarmActionReceiver.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.neuroloop.neuroloop.alarmclock.di.ApplicationScope
import com.neuroloop.neuroloop.alarmclock.domain.usecase.AdvancePomodoroUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.SnoozeAlarmUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.StopTimerUseCase
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Nhận bấm nút trên notification: Tắt / Báo lại / Phase kế. */
@AndroidEntryPoint
class AlarmActionReceiver : BroadcastReceiver() {

    @Inject lateinit var stopTimer: StopTimerUseCase
    @Inject lateinit var snoozeAlarm: SnoozeAlarmUseCase
    @Inject lateinit var advancePomodoro: AdvancePomodoroUseCase
    @Inject @ApplicationScope lateinit var appScope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        appScope.launch {
            try {
                when (intent.action) {
                    ACTION_DISMISS -> stopTimer()
                    ACTION_SNOOZE -> snoozeAlarm()
                    ACTION_NEXT_PHASE -> advancePomodoro()
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_DISMISS = "com.neuroloop.neuroloop.alarmclock.DISMISS"
        const val ACTION_SNOOZE = "com.neuroloop.neuroloop.alarmclock.SNOOZE"
        const val ACTION_NEXT_PHASE = "com.neuroloop.neuroloop.alarmclock.NEXT_PHASE"
    }
}
```

### `BootReceiver.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.neuroloop.neuroloop.alarmclock.di.ApplicationScope
import com.neuroloop.neuroloop.alarmclock.domain.usecase.RestoreAlarmUseCase
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Khởi động lại máy / cập nhật app xoá mọi alarm → hẹn lại từ DataStore. */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    @Inject lateinit var restoreAlarm: RestoreAlarmUseCase
    @Inject @ApplicationScope lateinit var appScope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in HANDLED_ACTIONS) return
        val pending = goAsync()
        appScope.launch {
            try {
                restoreAlarm()
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val HANDLED_ACTIONS = setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED)
    }
}
```

`intent.action !in HANDLED_ACTIONS`: receiver `exported="true"` thì app khác **cũng gửi được** — luôn kiểm tra action trước khi làm gì.

> Cả ba receiver dùng `@AndroidEntryPoint` mà **không** gọi `super.onReceive()`: Hilt Gradle plugin tự chèn lời gọi tiêm vào bytecode. (`BroadcastReceiver.onReceive` là abstract nên Kotlin không cho gọi `super`.)

---

## 4.7 Màn hình reo (`presentation/ringing/`)

### `RingingViewModel.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.presentation.ringing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neuroloop.neuroloop.alarmclock.domain.model.PomodoroCycle
import com.neuroloop.neuroloop.alarmclock.domain.model.PomodoroPhase
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerKind
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerSession
import com.neuroloop.neuroloop.alarmclock.domain.repository.TimerRepository
import com.neuroloop.neuroloop.alarmclock.domain.usecase.AdvancePomodoroUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.SnoozeAlarmUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.StopTimerUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface RingingUiState {
    data object Loading : RingingUiState

    /** Không còn reo (đã tắt ở nơi khác: notification, màn chính) → đóng màn hình. */
    data object Closed : RingingUiState

    data class Ringing(val kind: TimerKind, val nextPomodoroPhase: PomodoroPhase?) : RingingUiState
}

/** ViewModel nhỏ cho màn reo. Kiểu "hàm public" thay vì sealed Event — cả hai kiểu đều phổ biến. */
@HiltViewModel
class RingingViewModel @Inject constructor(
    repository: TimerRepository,
    private val stopTimer: StopTimerUseCase,
    private val snoozeAlarm: SnoozeAlarmUseCase,
    private val advancePomodoro: AdvancePomodoroUseCase,
) : ViewModel() {

    val uiState: StateFlow<RingingUiState> = combine(
        repository.session,
        repository.pomodoroSettings,
    ) { session, settings ->
        if (session !is TimerSession.Finished) {
            RingingUiState.Closed
        } else {
            val next = (session.kind as? TimerKind.Pomodoro)?.let { PomodoroCycle.next(it, settings).phase }
            RingingUiState.Ringing(session.kind, next)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RingingUiState.Loading)

    fun onDismiss() {
        viewModelScope.launch { stopTimer() }
    }

    fun onSnooze() {
        viewModelScope.launch { snoozeAlarm() }
    }

    fun onNextPhase() {
        viewModelScope.launch { advancePomodoro() }
    }
}
```

Trạng thái `Closed` là mấu chốt: bấm "Tắt" ở **bất kỳ đâu** (notification, màn chính) → session thành `Idle` → ViewModel phát `Closed` → Activity tự `finish()`.

### `RingingScreen.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.presentation.ringing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.neuroloop.neuroloop.R
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerKind
import com.neuroloop.neuroloop.alarmclock.presentation.common.TimeFormat
import com.neuroloop.neuroloop.alarmclock.presentation.common.labelRes
import com.neuroloop.neuroloop.alarmclock.presentation.common.ringingMessageRes
import com.neuroloop.neuroloop.alarmclock.presentation.common.ringingTitleRes
import kotlinx.coroutines.delay

@Composable
fun RingingRoute(onClosed: () -> Unit, viewModel: RingingViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state) {
        if (state is RingingUiState.Closed) onClosed()
    }

    val ringing = state as? RingingUiState.Ringing ?: return
    RingingScreen(
        state = ringing,
        onDismiss = viewModel::onDismiss,
        onSnooze = viewModel::onSnooze,
        onNextPhase = viewModel::onNextPhase,
    )
}

@Composable
fun RingingScreen(
    state: RingingUiState.Ringing,
    onDismiss: () -> Unit,
    onSnooze: () -> Unit,
    onNextPhase: () -> Unit,
) {
    // produceState: biến một vòng lặp coroutine thành State<T> để Compose đọc.
    val now by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1_000)
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(TimeFormat.clock(now), fontSize = 72.sp, fontWeight = FontWeight.Light)
            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(ringingTitleRes(state.kind)),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                stringResource(ringingMessageRes(state.kind)),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(48.dp))

            val big = Modifier.fillMaxWidth().height(64.dp)
            when (state.kind) {
                is TimerKind.Nap -> {
                    Button(onClick = onDismiss, modifier = big) { Text(stringResource(R.string.alarm_action_dismiss), fontSize = 20.sp) }
                    Spacer(Modifier.height(16.dp))
                    OutlinedButton(onClick = onSnooze, modifier = big) { Text(stringResource(R.string.alarm_action_snooze)) }
                }
                is TimerKind.Pomodoro -> {
                    val next = state.nextPomodoroPhase
                    if (next != null) {
                        Button(onClick = onNextPhase, modifier = big, contentPadding = PaddingValues(8.dp)) {
                            Text(stringResource(R.string.action_start_phase, stringResource(next.labelRes())), fontSize = 20.sp)
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                    OutlinedButton(onClick = onDismiss, modifier = big) { Text(stringResource(R.string.alarm_action_stop_pomodoro)) }
                }
            }
        }
    }
}
```

`val ringing = state as? RingingUiState.Ringing ?: return` — trong composable, `return` sớm nghĩa là "không vẽ gì" (Loading/Closed).

### `AlarmRingingActivity.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.presentation.ringing

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.neuroloop.neuroloop.alarmclock.presentation.theme.AlarmClockTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * Màn hình bật lên khi chuông reo — hiện CẢ KHI ĐANG KHOÁ MÁY.
 * Được mở bởi full-screen intent của notification (xem AlarmNotifications).
 */
@AndroidEntryPoint
class AlarmRingingActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showOverLockScreen()
        setContent {
            AlarmClockTheme(darkTheme = true) {
                RingingRoute(onClosed = ::finish)
            }
        }
    }

    private fun showOverLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}
```

`::finish` — tham chiếu hàm `finish()` của chính Activity, truyền làm callback.

---

## 4.8 Hilt module: `di/AlarmClockModule.kt`

Nối mọi interface domain với cài đặt `system/` + `data/`, cung cấp DataStore và scope ứng dụng.

```kotlin
package com.neuroloop.neuroloop.alarmclock.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.neuroloop.neuroloop.alarmclock.data.repository.TimerRepositoryImpl
import com.neuroloop.neuroloop.alarmclock.domain.platform.AlarmPermissionChecker
import com.neuroloop.neuroloop.alarmclock.domain.platform.AlarmScheduler
import com.neuroloop.neuroloop.alarmclock.domain.platform.Clock
import com.neuroloop.neuroloop.alarmclock.domain.platform.RingingController
import com.neuroloop.neuroloop.alarmclock.domain.repository.TimerRepository
import com.neuroloop.neuroloop.alarmclock.system.AndroidAlarmPermissionChecker
import com.neuroloop.neuroloop.alarmclock.system.AndroidAlarmScheduler
import com.neuroloop.neuroloop.alarmclock.system.ServiceRingingController
import com.neuroloop.neuroloop.alarmclock.system.WallClock
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import javax.inject.Singleton

/** Qualifier: phân biệt CoroutineScope "sống cả đời app" với các scope khác. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

/** @Binds: "khi ai cần Interface, đưa cho họ Impl này". Dùng abstract class. */
@Module
@InstallIn(SingletonComponent::class)
abstract class AlarmClockBindsModule {

    @Binds
    abstract fun bindTimerRepository(impl: TimerRepositoryImpl): TimerRepository

    @Binds
    abstract fun bindAlarmScheduler(impl: AndroidAlarmScheduler): AlarmScheduler

    @Binds
    abstract fun bindRingingController(impl: ServiceRingingController): RingingController

    @Binds
    abstract fun bindPermissionChecker(impl: AndroidAlarmPermissionChecker): AlarmPermissionChecker

    @Binds
    abstract fun bindClock(impl: WallClock): Clock
}

/** @Provides: tự tay tạo những thứ không có @Inject constructor (thư viện ngoài). */
@Module
@InstallIn(SingletonComponent::class)
object AlarmClockProvidesModule {

    @Provides
    @Singleton // DataStore: mỗi file CHỈ được có một instance trong process
    fun provideTimerDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(produceFile = { context.preferencesDataStoreFile("alarm_clock") })

    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}
```

---

## 4.9 AndroidManifest

Mở `app/android/app/src/main/AndroidManifest.xml`.

**(a)** Ngay dưới dòng `SCHEDULE_EXACT_ALARM` có sẵn, thêm:

```xml
    <!-- Đồng hồ báo thức (Ngủ ngắn + Pomodoro) -->
    <uses-permission android:name="android.permission.USE_EXACT_ALARM" />
    <uses-permission android:name="android.permission.USE_FULL_SCREEN_INTENT" />
    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_SYSTEM_EXEMPTED" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK" />
```

(`POST_NOTIFICATIONS`, `VIBRATE`, `WAKE_LOCK`, `FOREGROUND_SERVICE` đã có sẵn.)

**(b)** Ngay **trước** khối `<meta-data android:name="flutterEmbedding" … />`, thêm:

```xml
        <!-- Đồng hồ báo thức: màn hình reo (hiện cả khi khoá máy) -->
        <activity
            android:name=".alarmclock.presentation.ringing.AlarmRingingActivity"
            android:exported="false"
            android:excludeFromRecents="true"
            android:launchMode="singleInstance"
            android:showWhenLocked="true"
            android:taskAffinity=""
            android:theme="@android:style/Theme.Material.NoActionBar"
            android:turnScreenOn="true" />

        <!-- Đồng hồ báo thức: AlarmManager gọi vào đúng giờ -->
        <receiver
            android:name=".alarmclock.system.AlarmTriggerReceiver"
            android:exported="false" />

        <!-- Đồng hồ báo thức: nút Tắt / Báo lại trên thông báo -->
        <receiver
            android:name=".alarmclock.system.AlarmActionReceiver"
            android:exported="false" />

        <!-- Đồng hồ báo thức: hẹn lại sau khi khởi động máy / cập nhật app -->
        <receiver
            android:name=".alarmclock.system.BootReceiver"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.BOOT_COMPLETED" />
                <action android:name="android.intent.action.MY_PACKAGE_REPLACED" />
            </intent-filter>
        </receiver>

        <!-- Đồng hồ báo thức: giữ chuông reo -->
        <service
            android:name=".alarmclock.system.AlarmRingingService"
            android:exported="false"
            android:foregroundServiceType="systemExempted|mediaPlayback" />
```

Tên bắt đầu bằng `.` = tương đối so với `namespace` (`com.neuroloop.neuroloop`).

⚠ Quên khai báo một receiver/service = **không lỗi biên dịch**, chỉ im lặng không chạy (đúng như `alarm/AlarmReceiver` cũ). Đếm lại: 1 activity + 3 receiver + 1 service.

---

## ✅ Kiểm tra bước 4

```powershell
cd app
flutter build apk --debug --flavor dev -t lib/main/main_dev.dart
```

Kỳ vọng: build thành công. Màn chính chưa có (bước 5) nên chưa bấm thử được — nhưng Hilt đã kiểm tra **toàn bộ** đồ thị phụ thuộc của Service/Receiver/Activity lúc biên dịch. Thiếu một `@Binds` là build đỏ ngay ở đây.

Thử nhanh không cần UI (tuỳ chọn, máy đã cài app):
```powershell
adb shell am start -n com.neuroloop.neuroloop.dev/com.neuroloop.neuroloop.alarmclock.presentation.ringing.AlarmRingingActivity
```
→ Báo lỗi vì activity `exported="false"` — đúng như mong muốn: app khác không mở được màn reo.

Commit gợi ý: `feat(alarm-clock): hệ thống reo, màn reo, Hilt module, manifest`

Đi tiếp: [14 — Bước 5: Giao diện](14-buoc-5-giao-dien.md)
