# 00 — Tổng quan tính năng

Trước khi gõ dòng code nào, hãy hiểu **mình sẽ làm cái gì** và **nó chạy ra sao**. Senior dành nhiều thời gian ở bước này hơn người mới nghĩ: hiểu sai yêu cầu thì code đẹp đến mấy cũng phải đập đi.

## 1. Yêu cầu

### Ngủ ngắn
- Lưới nút: **10 · 15 · 20 · 25 · 30 · 45 · 60 · 90** phút → **chạm 1 lần là bắt đầu**.
- Ô tuỳ chỉnh 1–180 phút (nút −/+ và thanh kéo) → nút "Ngủ N phút". App nhớ số phút lần trước.
- Đang ngủ: vòng tròn đếm ngược, dòng "Sẽ reo lúc 14:32", nút **+5 phút** và **Huỷ**.
- Hết giờ: **Tắt** hoặc **Báo lại 5 phút**.

### Pomodoro
- Cài đặt (lưu lại): Tập trung 25 (1–90), Nghỉ ngắn 5 (1–30), Nghỉ dài 15 (1–60), Số phiên trước nghỉ dài 4 (2–8).
- Chu kỳ: Tập trung → Nghỉ ngắn → Tập trung → … → sau phiên tập trung thứ 4 là Nghỉ dài → quay về phiên 1.
- Đang chạy: **Tạm dừng / Tiếp tục**, **Bỏ qua** phase, **Dừng**.
- Hết phase: chuông reo, bạn bấm **"Bắt đầu Nghỉ ngắn"** (hoặc phase kế tiếp) — app **không tự chạy tiếp**, để bạn không lỡ lúc chuyển.

### Chung
- Mỗi lúc chỉ **một phiên** chạy. Bắt đầu phiên mới khi đang có phiên → hỏi "Thay phiên đang chạy?".
- Reo như đồng hồ thật: chuông báo thức của máy, lặp + rung, màn hình bật lên khi khoá máy. Tự ngừng sau 10 phút nếu không ai bấm.
- Tắt app, vuốt app khỏi đa nhiệm, **khởi động lại máy** → hẹn giờ vẫn còn.
- Thiếu quyền → màn hình hiện thẻ cảnh báo, bấm "Cấp quyền" mở đúng trang cài đặt.

## 2. Phác thảo màn hình

```
┌──────────────────────────────┐   ┌──────────────────────────────┐
│ Đồng hồ                      │   │ Đồng hồ                      │
│ ⚠ Cần quyền hiện toàn màn …  │   │ [ Ngủ ngắn ] [ Pomodoro ]    │
│        [Cấp quyền]           │   │                              │
│ [ Ngủ ngắn ] [ Pomodoro ]    │   │          ╭──────╮            │
│                              │   │        ╱  12:47   ╲          │
│ Báo thức sau…                │   │       │ Sẽ reo lúc │         │
│ [10 phút][15 phút][20][25]   │   │        ╲  14:32   ╱          │
│ [30 phút][45 phút][60][90]   │   │          ╰──────╯            │
│                              │   │       Ngủ ngon nhé           │
│ ┌ Tuỳ chỉnh    [−] 20 [+] ┐  │   │                              │
│ │ ───────●──────────────  │  │   │  ( +5 phút )   [  Huỷ  ]     │
│ │ [     Ngủ 20 phút     ] │  │   │                              │
│ └─────────────────────────┘  │   │                              │
└──────────────────────────────┘   └──────────────────────────────┘
      Ngủ ngắn — chưa chạy                Ngủ ngắn — đang chạy

┌──────────────────────────────┐   ┌──────────────────────────────┐
│ [ Ngủ ngắn ] [ Pomodoro ]    │   │                              │
│          Tập trung           │   │            14:32             │
│          Phiên 2/4           │   │                              │
│          ● ○ ○ ○             │   │          Dậy thôi!           │
│          ╭──────╮            │   │    Giấc ngủ ngắn đã xong     │
│        ╱  18:05  ╲           │   │                              │
│         ╲        ╱           │   │  [          Tắt          ]   │
│          ╰──────╯            │   │  (    Báo lại 5 phút     )   │
│  ( Dừng )   [ Tạm dừng ]     │   │                              │
│          Bỏ qua              │   │   (hiện cả khi khoá máy)     │
│ ┌ Cài đặt (phút) ────────┐   │   │                              │
│ │ Tập trung   [−] 25 [+] │   │   │                              │
│ │ Nghỉ ngắn   [−]  5 [+] │   │   │                              │
│ └────────────────────────┘   │   │                              │
└──────────────────────────────┘   └──────────────────────────────┘
       Pomodoro — đang chạy              Màn hình reo (Activity riêng)
```

## 3. Máy trạng thái (state machine)

Toàn bộ đồng hồ chỉ có **4 trạng thái**. Đây là trái tim của thiết kế: mọi nút bấm chỉ là "chuyển từ trạng thái này sang trạng thái kia".

```
                start (ngủ ngắn / pomodoro)
        ┌───────────────────────────────────────────┐
        │                                           ▼
   ┌────────┐   dừng/huỷ   ┌──────────┐  hết giờ  ┌──────────┐
   │  Idle  │ ◄─────────── │ Running  │ ────────► │ Finished │  (chuông reo)
   └────────┘              └──────────┘           └──────────┘
        ▲                   │      ▲                │   │
        │             pause │      │ resume         │   │ báo lại 5' /
        │                   ▼      │                │   │ bắt đầu phase kế
        │              ┌──────────┐                 │   │
        └───────────── │  Paused  │                 │   └──────► Running
             dừng      └──────────┘                 │
        ◄───────────────────────────────────────────┘
                          tắt
```

Trong code, đó là một `sealed interface TimerSession` với 4 cài đặt: `Idle`, `Running`, `Paused`, `Finished` (bài [02](02-kotlin-mo-hinh-du-lieu.md) giải thích `sealed`).

> **Dart:** bạn sẽ viết `sealed class TimerSession {}` + `final class Idle extends TimerSession {}`… và dùng `switch` có kiểm tra đủ nhánh. Ý tưởng y hệt.

## 4. Ý tưởng then chốt: **không đếm ngược trong nền**

Người mới hay làm: chạy một vòng lặp đếm `25:00 → 24:59 → …` suốt 25 phút. Sai, vì:
- App ở nền bị Android "đóng băng" → vòng lặp dừng → không reo.
- Giữ app chạy nền 25 phút = tốn pin, và hệ thống vẫn có thể giết.

Cách đúng (cách mọi app đồng hồ thật làm):

```
Bấm "20 phút" lúc 14:12:00
  1. Tính mốc: endAt = 14:32:00  (một con số Long, mili-giây)
  2. Lưu endAt xuống đĩa (DataStore)
  3. Nhờ HỆ ĐIỀU HÀNH đánh thức app lúc 14:32:00 (AlarmManager.setAlarmClock)
  4. App có thể bị tắt hoàn toàn — không sao cả.

Khi màn hình đang mở: mỗi giây UI tính  còn lại = endAt − bây giờ  để vẽ.
14:32:00: Android đánh thức app → bật chuông.
```

## 5. Các mảnh ghép & ai gọi ai

```
 Người dùng bấm "20 phút"
        │
        ▼
 AlarmClockScreen ──onEvent(StartNap(20))──► AlarmClockViewModel
                                                   │
                                                   ▼
                                           StartNapUseCase
                                                   │
                         ┌─────────────────────────┼──────────────────────┐
                         ▼                         ▼                      ▼
                TimerRepository.save()    AlarmScheduler.schedule()   (Clock.now)
                (DataStore: lưu Running)  (AlarmManager: hẹn 14:32)
                         │
                         │ Flow phát giá trị mới
                         ▼
                 ViewModel.uiState ──► Screen vẽ vòng tròn đếm ngược

 ─── 14:32 ─── Android đánh thức app ───
 AlarmTriggerReceiver ─► OnAlarmFiredUseCase ─► lưu Finished + RingingController.start
                                                          │
                                                          ▼
                                             AlarmRingingService (foreground)
                                              ├─ RingtonePlayer: chuông + rung
                                              └─ Notification full-screen
                                                   └─► AlarmRingingActivity (khoá máy)
 Bấm "Tắt" ─► StopTimerUseCase ─► huỷ alarm, tắt service, lưu Idle ─► mọi màn tự cập nhật
```

Điểm đẹp của kiến trúc này: **màn chính, màn reo, nút trên notification** đều chỉ gọi use case và cùng nghe một nguồn dữ liệu (`TimerRepository.session`). Tắt ở đâu thì mọi nơi khác tự đổi theo — không ai phải "báo" cho ai.

## 6. Cây thư mục bạn sẽ tạo

```
app/android/app/src/main/kotlin/com/neuroloop/neuroloop/
├─ NeuroLoopApplication.kt              @HiltAndroidApp
├─ MainActivity.kt                      (sửa) @AndroidEntryPoint + đăng ký view
└─ alarmclock/
   ├─ domain/                           ◄ Kotlin THUẦN — không import android.*
   │  ├─ model/       TimerKind, TimerSession, PomodoroSettings, PomodoroCycle,
   │  │               AlarmPermission, TimeExtensions
   │  ├─ platform/    Clock, AlarmScheduler, RingingController, AlarmPermissionChecker
   │  ├─ repository/  TimerRepository
   │  └─ usecase/     StartTimer, StartNap, StartPomodoro, AdvancePomodoro, Pause, Resume,
   │                  Extend, Snooze, Stop, OnAlarmFired, RestoreAlarm, UpdatePomodoroSettings
   ├─ data/
   │  ├─ local/       TimerPreferences (đọc/ghi DataStore)
   │  └─ repository/  TimerRepositoryImpl
   ├─ system/                           ◄ mọi thứ "chạm" vào Android
   │  ├─ AndroidAlarmScheduler, AndroidAlarmPermissionChecker, WallClock
   │  ├─ ServiceRingingController, AlarmRingingService, RingtonePlayer, AlarmNotifications
   │  └─ AlarmTriggerReceiver, AlarmActionReceiver, BootReceiver
   ├─ presentation/
   │  ├─ common/      Labels, TimeFormat, PermissionIntents
   │  ├─ theme/       AlarmClockTheme
   │  ├─ home/        AlarmClockUiState, AlarmClockContract, AlarmClockViewModel,
   │  │               AlarmClockScreen, components/…
   │  └─ ringing/     RingingViewModel, RingingScreen, AlarmRingingActivity
   ├─ di/             AlarmClockModule
   └─ bridge/         AlarmClockPlatformView (nhúng vào Flutter)

app/android/app/src/main/res/values/strings_alarm_clock.xml
app/android/app/src/test/kotlin/com/neuroloop/neuroloop/alarmclock/   (unit test)
app/lib/features/dashboard/presentation/alarm_clock_view.dart          (Flutter)
```

> **So với Flutter của dự án:** `lib/features/habit/` cũng chia `data / domain / presentation`. Bên Kotlin có thêm `system/` (cài đặt các interface chạm vào Android) và `di/` (thay `lib/core/di/injection.dart`), `bridge/` (cửa nối sang Flutter).

Đi tiếp: [01 — Kotlin nền tảng](01-kotlin-nen-tang.md)
