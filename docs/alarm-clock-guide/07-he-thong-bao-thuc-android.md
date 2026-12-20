# 07 — Hệ thống báo thức Android: làm sao để "reo như đồng hồ thật"

Flutter giấu gần hết Android khỏi bạn. Báo thức thì không giấu được: nó phụ thuộc trực tiếp vào cách hệ điều hành quản lý pin, tiến trình, màn hình khoá. Bài này giải thích **từng mảnh** và **vì sao** chọn nó.

Nguồn chính thức (nên đọc kèm):
- [Schedule alarms](https://developer.android.com/develop/background-work/services/alarms)
- [Foreground service types](https://developer.android.com/develop/background-work/services/fgs/service-types)
- [Exact alarms denied by default (Android 14)](https://developer.android.com/about/versions/14/changes/schedule-exact-alarms)
- [Full-screen intent limits](https://source.android.com/docs/core/permissions/fsi-limits)

## 1. Vì sao khó?

Android **chủ động giết và đóng băng** app để tiết kiệm pin:
- App ở nền vài phút → bị đưa vào trạng thái hạn chế; vòng lặp, `Timer`, `delay` đều dừng.
- Màn hình tắt lâu → **Doze**: CPU ngủ, mạng tắt, alarm thường bị gom lại và hoãn.
- Hết RAM → process bị kill, biến trong bộ nhớ mất sạch.
- ROM Trung Quốc (MIUI/HyperOS của Xiaomi) còn mạnh tay hơn nữa.

Kết luận đã nêu ở bài [00](00-tong-quan-tinh-nang.md): **không đếm ngược trong app**. Nhờ hệ điều hành đánh thức đúng giờ, và chuẩn bị sẵn mọi thứ để reo được kể cả khi process đã chết.

## 2. Bức tranh khi alarm nổ

```
  [AlarmManager]  14:32:00 (kể cả Doze, kể cả process đã chết)
        │  gửi broadcast qua PendingIntent
        ▼
  Android khởi động process app (nếu cần) → Application.onCreate → Hilt
        │
        ▼
  AlarmTriggerReceiver.onReceive  ──goAsync──► OnAlarmFiredUseCase
        │                                        ├─ lưu Finished
        │                                        └─ RingingController.startRinging()
        ▼
  startForegroundService(AlarmRingingService)   (được phép vì vừa nhận exact alarm)
        │
        ▼
  AlarmRingingService.onStartCommand
        ├─ startForeground(notification có fullScreenIntent)   ← phải trong vài giây
        ├─ RingtonePlayer.start()  (USAGE_ALARM, lặp + rung)
        └─ hẹn tự tắt sau 10 phút
                 │
                 ▼  (máy đang khoá + có quyền full-screen)
        AlarmRingingActivity bật lên trên màn khoá
```

## 3. AlarmManager: chọn đúng hàm

| Hàm | Chính xác? | Chạy trong Doze? | Ghi chú |
|---|---|---|---|
| `set()` | ❌ có thể trễ nhiều phút | ❌ | nhắc nhở không gấp |
| `setExact()` | ✅ | ❌ bị hoãn | |
| `setExactAndAllowWhileIdle()` | ✅ | ✅ nhưng bị giới hạn tần suất | code `alarm/AlarmManagerHelper.kt` cũ dùng cái này |
| **`setAlarmClock()`** | ✅ | ✅ **ưu tiên cao nhất**, đánh thức máy khỏi Doze sớm | hiện icon ⏰ trên status bar |

Ta chọn **`setAlarmClock()`** vì đây đúng là "đồng hồ báo thức do người dùng đặt":

```kotlin
override fun schedule(triggerAtMillis: Long) {
    val info = AlarmManager.AlarmClockInfo(triggerAtMillis, openAppIntent())  // chạm icon ⏰ → mở app
    alarmManager.setAlarmClock(info, fireIntent())                           // đến giờ → gửi broadcast
}
```

`triggerAtMillis` là **giờ đồng hồ thật** (epoch millis, `System.currentTimeMillis()`), không phải "sau bao lâu".

### PendingIntent — "phiếu uỷ quyền"

AlarmManager chạy trong tiến trình **hệ thống**, không phải app bạn. `PendingIntent` là phiếu cho phép hệ thống "thay mặt app gửi Intent này sau":

```kotlin
private fun fireIntent(): PendingIntent = PendingIntent.getBroadcast(
    context,
    REQUEST_FIRE,                                                             // requestCode
    Intent(context, AlarmTriggerReceiver::class.java).setAction(AlarmTriggerReceiver.ACTION_FIRE),
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
)
```

- Hai PendingIntent được coi là **cùng một cái** nếu cùng `requestCode` + cùng Intent (action, component — extras **không** tính). Vì vậy gọi `schedule()` lần hai sẽ **thay** alarm cũ, và `cancel(fireIntent())` huỷ đúng alarm đó. Chỉ có một phiên → một requestCode là đủ.
- `FLAG_IMMUTABLE`: bắt buộc từ Android 12 (chọn IMMUTABLE trừ khi hệ thống cần sửa Intent).
- `or` trong Kotlin là phép OR bit (Dart: `|`).

## 4. Quyền exact alarm — thay đổi qua từng phiên bản

| Android | API | Hành vi |
|---|---|---|
| ≤ 11 | ≤ 30 | không cần quyền |
| 12–12L | 31–32 | `SCHEDULE_EXACT_ALARM`, mặc định **được cấp**, người dùng có thể thu hồi |
| 13+ | 33+ | thêm `USE_EXACT_ALARM`: dành cho **app đồng hồ/lịch**, cấp ngay khi cài, không thu hồi được |
| 14+ | 34+ | `SCHEDULE_EXACT_ALARM` **mặc định bị từ chối** với app mới cài |

Manifest khai báo cả hai:

```xml
<uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM" />  <!-- đã có sẵn trong dự án -->
<uses-permission android:name="android.permission.USE_EXACT_ALARM" />
```

Đồng hồ báo thức đúng là trường hợp `USE_EXACT_ALARM` được thiết kế cho. Lưu ý: nếu sau này đưa lên **Google Play**, Play chỉ cho dùng `USE_EXACT_ALARM` khi chức năng chính của app là báo thức/lịch — cần khai báo trong Play Console.

Code vẫn luôn kiểm tra trước khi hẹn (gọi `setAlarmClock` khi thiếu quyền sẽ ném `SecurityException`):

```kotlin
override fun canScheduleExactAlarms(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
```

`Build.VERSION_CODES.S` = Android 12 (API 31). Kiểu `if (SDK_INT >= X)` bạn sẽ thấy rất nhiều — Android phải chạy trên máy cũ lẫn mới.

## 5. BroadcastReceiver

```kotlin
@AndroidEntryPoint
class AlarmTriggerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) { ... }
}
```

```xml
<receiver android:name=".alarmclock.system.AlarmTriggerReceiver" android:exported="false" />
```

- Receiver = "điểm nhận tin nhắn hệ thống". Sống rất ngắn: `onReceive` phải xong trong ~10 giây, chạy trên main thread.
- `exported="false"`: app khác không gửi vào được (chỉ PendingIntent của chính app).
- Làm việc bất đồng bộ → `goAsync()` + coroutine (bài [04](04-coroutines-flow.md), mục 4).

Dự án có 3 receiver:

| Receiver | Nhận | Làm |
|---|---|---|
| `AlarmTriggerReceiver` | alarm nổ | `OnAlarmFiredUseCase` |
| `AlarmActionReceiver` | bấm nút trên notification | `StopTimer` / `Snooze` / `AdvancePomodoro` |
| `BootReceiver` | `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED` | `RestoreAlarmUseCase` |

### Vì sao cần BootReceiver

**Khởi động lại máy xoá sạch mọi alarm.** Cập nhật app (cài đè APK) cũng có thể xoá. Vì ta đã lưu `Running(endAt=…)` trong DataStore, chỉ cần hẹn lại:

```kotlin
is TimerSession.Running -> {
    val soon = clock.nowMillis() + RING_SOON_DELAY_MILLIS
    scheduler.schedule(maxOf(session.endAtMillis, soon))   // đã quá giờ → reo sau 1 giây
}
```

`BootReceiver` phải `exported="true"` (tin nhắn đến từ hệ thống) và cần quyền `RECEIVE_BOOT_COMPLETED`.

⚠ Trên máy có mã hoá, `BOOT_COMPLETED` chỉ đến **sau khi người dùng mở khoá lần đầu** (DataStore nằm ở vùng mã hoá, trước đó không đọc được). Hệ quả: khởi động lại máy rồi **không mở khoá**, báo thức đã quá giờ sẽ không reo cho tới khi mở khoá. Đồng hồ hệ thống xử lý bằng "direct boot" — vượt phạm vi bài này (xem bài 18).

## 6. Foreground Service — giữ chuông reo

Muốn phát nhạc liên tục khi app ở nền, cần **foreground service**: một service kèm **notification không tắt được**, báo cho người dùng "app này đang làm việc". Đổi lại, hệ thống gần như không giết nó.

```kotlin
override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    startInForeground(notifications.buildRinging(kind = null))   // ① ngay lập tức
    player.start()                                              // ② phát chuông
    ...
    return START_NOT_STICKY                                     // ③ bị giết thì thôi, đừng tự chạy lại
}
```

① Sau `startForegroundService()`, service **phải** gọi `startForeground()` trong vài giây, nếu không app crash với `ForegroundServiceDidNotStartInTimeException`. Vì vậy ta dựng notification "chung chung" ngay, đọc DataStore xong mới cập nhật nội dung.

### Loại foreground service (Android 14+)

Android 14 bắt buộc khai báo **loại** (type). Với báo thức:

```xml
<service
    android:name=".alarmclock.system.AlarmRingingService"
    android:exported="false"
    android:foregroundServiceType="systemExempted|mediaPlayback" />

<uses-permission android:name="android.permission.FOREGROUND_SERVICE_SYSTEM_EXEMPTED" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK" />
```

- **`systemExempted`**: theo tài liệu Android, dành cho (trong số khác) *app giữ quyền `SCHEDULE_EXACT_ALARM` hoặc `USE_EXACT_ALARM` và dùng foreground service để tiếp tục báo thức ở nền*. Đúng trường hợp của ta.
- **`mediaPlayback`**: phương án dự phòng nếu ROM nào đó từ chối loại trên (code bắt exception rồi thử lại).

```kotlin
if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {   // Android 14
    try {
        startForeground(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED)
    } catch (e: RuntimeException) {
        startForeground(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
    }
} else {
    startForeground(id, notification)
}
```

### Khởi động service từ nền

Từ Android 12, app ở nền **không được** khởi động foreground service — trừ một số ngoại lệ. Một ngoại lệ là: *app vừa nhận callback của exact alarm*. Đó là lý do receiver được gọi bởi `setAlarmClock` khởi động được `AlarmRingingService`.

Hệ quả thiết kế: `BootReceiver` **không** khởi động service trực tiếp, mà hẹn một alarm sau 1 giây — để đi đúng con đường được phép.

## 7. Phát chuông: `USAGE_ALARM`

```kotlin
private val alarmAttributes = AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_ALARM)                 // dùng luồng âm lượng "Báo thức"
    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
    .build()

MediaPlayer().apply {
    setAudioAttributes(alarmAttributes)
    setDataSource(context, alarmUri())   // chuông báo thức mặc định của máy
    isLooping = true
    prepare(); start()
}
```

`USAGE_ALARM` quan trọng: máy để **im lặng / rung** vẫn kêu (theo âm lượng báo thức), và "Không làm phiền" mặc định cho phép báo thức. Rung cũng dùng cùng `AudioAttributes` để được đối xử như rung báo thức.

## 8. Notification & full-screen intent

### Kênh thông báo (Android 8+)

```kotlin
NotificationChannel(CHANNEL_ID, "Báo thức đang reo", NotificationManager.IMPORTANCE_HIGH).apply {
    setSound(null, null)       // âm thanh do RingtonePlayer phát — tránh kêu chồng
    enableVibration(false)
    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
}
```

Mức độ quan trọng của kênh **chỉ đặt được lần đầu**; sau đó người dùng toàn quyền. Muốn đổi khi đang phát triển: gỡ app hoặc đổi `CHANNEL_ID`.

### Full-screen intent — màn hình bật lên khi khoá máy

```kotlin
NotificationCompat.Builder(context, CHANNEL_ID)
    .setCategory(NotificationCompat.CATEGORY_ALARM)
    .setPriority(NotificationCompat.PRIORITY_MAX)
    .setOngoing(true)
    .setFullScreenIntent(fullScreenPendingIntent, true)
```

- **Máy đang khoá / màn hình tắt:** hệ thống mở thẳng `AlarmRingingActivity`.
- **Đang dùng máy:** chỉ hiện thông báo nổi (heads-up) có nút — không chiếm màn hình đang dùng. Vì vậy nút Tắt/Báo lại trên notification (`AlarmActionReceiver`) là bắt buộc, không phải trang trí.

Quyền `USE_FULL_SCREEN_INTENT`:
- Từ **Android 14**, chỉ được cấp mặc định cho app gọi điện / báo thức (Google Play xét theo khai báo). App cài ngoài Play (như khi bạn `flutter run`) có thể **không** được cấp.
- Kiểm tra: `NotificationManager.canUseFullScreenIntent()` (API 34).
- Thiếu quyền: notification hiện dạng heads-up mở rộng trên màn khoá — vẫn reo, vẫn tắt được, chỉ không chiếm toàn màn hình.
- Xin quyền: mở `Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT` — màn chính có thẻ "Cấp quyền" làm việc này.

### Activity trên màn khoá

```kotlin
if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
    setShowWhenLocked(true)     // hiện trên màn khoá mà không cần mở khoá
    setTurnScreenOn(true)       // bật màn hình
}
window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
```

Manifest thêm `showWhenLocked`, `turnScreenOn`, `excludeFromRecents`, `launchMode="singleInstance"`, `taskAffinity=""` để màn reo là một "cửa sổ riêng", không kéo theo cả app Flutter và không hiện trong đa nhiệm.

## 9. Quyền thông báo (Android 13+)

`POST_NOTIFICATIONS` là quyền **runtime** — phải hỏi bằng hộp thoại. Thiếu nó, foreground service vẫn chạy (chuông vẫn kêu) nhưng notification bị ẩn → không thấy nút Tắt nếu đang dùng máy. Màn chính xin bằng `rememberLauncherForActivityResult(RequestPermission())` (bài 14).

## 10. Bảng tổng hợp quyền

| Quyền | Loại | Cần từ | Thiếu thì |
|---|---|---|---|
| `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM` | đặc biệt / tự cấp | 12 / 13 | không hẹn được — **chặn** |
| `POST_NOTIFICATIONS` | runtime | 13 | không thấy notification + nút |
| `USE_FULL_SCREEN_INTENT` | đặc biệt | 14 (siết) | không bật toàn màn hình khi khoá |
| `FOREGROUND_SERVICE` + `_SYSTEM_EXEMPTED` / `_MEDIA_PLAYBACK` | thường (tự cấp) | 9 / 14 | crash khi startForeground |
| `RECEIVE_BOOT_COMPLETED` | thường | — | mất hẹn sau khởi động lại |
| `VIBRATE`, `WAKE_LOCK` | thường | — | đã có sẵn trong dự án |

## 11. Xiaomi / MIUI / HyperOS — phải làm thêm

Máy Xiaomi có cơ chế tiết kiệm pin riêng, **ngoài** Android chuẩn. Để chắc chắn reo:
1. **Cài đặt → Ứng dụng → NeuroLoop → Tiết kiệm pin → Không hạn chế.**
2. **Tự khởi chạy (Autostart): Bật** — nếu tắt, `BootReceiver` không chạy và vuốt app khỏi đa nhiệm có thể huỷ alarm.
3. **Thông báo → Hiện trên màn hình khoá / Thông báo nổi: Bật.**
4. Mở app → ứng dụng gần đây → **khoá** NeuroLoop (biểu tượng ổ khoá) để không bị dọn khi "dọn RAM".

Không có API nào bật các mục này thay người dùng. Bài [16](16-chay-thu-va-checklist.md) có checklist kiểm tra.

## 12. Code cũ trong dự án

`alarm/AlarmManagerHelper.kt` + `AlarmReceiver.kt` (dùng bởi Flutter qua MethodChannel) có vài vấn đề — đáng đọc để học:
- `AlarmReceiver` **không được khai báo trong AndroidManifest** → alarm nổ nhưng không ai nhận.
- Chỉ bắn một notification thường, kêu một tiếng.
- `object` singleton gọi thẳng Android → không test được.

Tính năng mới không dùng lại chúng. Bài [15](15-buoc-6-nhung-vao-flutter.md) hướng dẫn gỡ bỏ ở bước dọn dẹp.

## Bài tập

1. Tra trên developer.android.com: `setAlarmClock` khác `setExactAndAllowWhileIdle` thế nào về giới hạn tần suất trong Doze?
2. Vì sao `AlarmRingingService` trả `START_NOT_STICKY` mà không phải `START_STICKY`? Điều gì xảy ra nếu chọn sai?
3. Liệt kê các bước người dùng Xiaomi phải làm trên chính máy của bạn và ghi lại tên mục cài đặt chính xác (mỗi phiên bản MIUI đặt tên hơi khác).

Đi tiếp: [08 — Compose + ViewModel](08-compose-va-viewmodel.md)
