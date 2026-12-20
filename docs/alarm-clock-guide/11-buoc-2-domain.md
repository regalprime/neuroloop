# 11 — Bước 2: Domain (model, interface, use case) + unit test

Bước này viết **trái tim** của tính năng bằng Kotlin thuần. Chưa có giao diện, chưa có Android — nhưng cuối bước bạn đã **chứng minh bằng test** rằng chu kỳ Pomodoro, tạm dừng, báo lại, khôi phục sau khởi động lại đều đúng.

> Đọc trước: [02](02-kotlin-mo-hinh-du-lieu.md) (sealed, data class), [04](04-coroutines-flow.md) (suspend, Flow), [05](05-kien-truc-clean-mvvm.md) (vì sao có domain).
> Quy tắc vàng của thư mục này: **không một dòng `import android.`**.

Gốc đường dẫn trong bài: `app/android/app/src/main/kotlin/com/neuroloop/neuroloop/alarmclock/`.

**Cách tạo file trong Android Studio:** chuột phải thư mục → New → Kotlin Class/File → gõ tên (không cần `.kt`). Android Studio tự điền dòng `package`. Tạo thư mục con: chuột phải → New → Package → gõ `alarmclock.domain.model`.

---

## 2.1 Model

### `domain/model/TimerKind.kt`
"Loại" hẹn giờ: Ngủ ngắn hoặc một phase Pomodoro.

```kotlin
package com.neuroloop.neuroloop.alarmclock.domain.model

/** Ba giai đoạn của một chu kỳ Pomodoro. */
enum class PomodoroPhase { FOCUS, SHORT_BREAK, LONG_BREAK }

/**
 * "Loại" hẹn giờ đang chạy. Sealed interface = tập con đóng: trình biên dịch biết
 * chắc chỉ có Nap hoặc Pomodoro, nên `when` không cần nhánh `else`.
 */
sealed interface TimerKind {

    /** Ngủ ngắn [minutes] phút. */
    data class Nap(val minutes: Int) : TimerKind

    /**
     * Một phase Pomodoro.
     * @param focusCount số thứ tự phiên tập trung trong chu kỳ (1..sessionsBeforeLongBreak).
     *   Với phase nghỉ, đây là số của phiên tập trung vừa xong.
     */
    data class Pomodoro(val phase: PomodoroPhase, val focusCount: Int) : TimerKind
}
```

### `domain/model/TimerSession.kt`
Bốn trạng thái của đồng hồ (xem máy trạng thái ở bài [00](00-tong-quan-tinh-nang.md)). Extension `kindOrNull` giúp các nơi khác không phải viết `when` 4 nhánh mỗi lần.

```kotlin
package com.neuroloop.neuroloop.alarmclock.domain.model

/**
 * Trạng thái DUY NHẤT của đồng hồ (chỉ một phiên tại một thời điểm).
 *
 * Idle ──start──► Running ──hết giờ──► Finished ──tắt──► Idle
 *                  │   ▲                   │
 *             pause│   │resume             └─báo lại / phase kế──► Running
 *                  ▼   │
 *                 Paused
 */
sealed interface TimerSession {

    /** Không có gì đang chạy. `data object` (Kotlin 1.9+) tự có toString() = "Idle". */
    data object Idle : TimerSession

    /** Đang đếm ngược. Chỉ lưu mốc kết thúc — UI tự tính thời gian còn lại. */
    data class Running(
        val kind: TimerKind,
        val endAtMillis: Long,
        val totalMillis: Long,
    ) : TimerSession

    /** Tạm dừng: giữ lại thời gian còn lại, alarm đã bị huỷ. */
    data class Paused(
        val kind: TimerKind,
        val remainingMillis: Long,
        val totalMillis: Long,
    ) : TimerSession

    /** Hết giờ — chuông đang reo (hoặc đã tự tắt sau 10 phút), chờ người dùng xử lý. */
    data class Finished(
        val kind: TimerKind,
        val finishedAtMillis: Long,
    ) : TimerSession
}

/** Extension property: lấy kind nếu phiên đang hoạt động, Idle thì null. */
val TimerSession.kindOrNull: TimerKind?
    get() = when (this) {
        TimerSession.Idle -> null
        is TimerSession.Running -> kind
        is TimerSession.Paused -> kind
        is TimerSession.Finished -> kind
    }
```

> **Dart:** `sealed class TimerSession` + 4 `final class`. `object Idle` ≈ một `const Idle()` duy nhất.

### `domain/model/PomodoroSettings.kt`
`sanitized()` đảm bảo không giá trị xấu nào (0 phút, 500 phút) lọt vào domain, dù đến từ UI hay từ file hỏng.

```kotlin
package com.neuroloop.neuroloop.alarmclock.domain.model

/** Cài đặt Pomodoro người dùng tự chỉnh. Giá trị mặc định = Pomodoro kinh điển. */
data class PomodoroSettings(
    val focusMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val sessionsBeforeLongBreak: Int = 4,
) {
    fun minutesFor(phase: PomodoroPhase): Int = when (phase) {
        PomodoroPhase.FOCUS -> focusMinutes
        PomodoroPhase.SHORT_BREAK -> shortBreakMinutes
        PomodoroPhase.LONG_BREAK -> longBreakMinutes
    }

    /** Ép mọi giá trị về khoảng hợp lệ — dữ liệu xấu không bao giờ lọt vào domain. */
    fun sanitized(): PomodoroSettings = copy(
        focusMinutes = focusMinutes.coerceIn(FOCUS_RANGE),
        shortBreakMinutes = shortBreakMinutes.coerceIn(SHORT_BREAK_RANGE),
        longBreakMinutes = longBreakMinutes.coerceIn(LONG_BREAK_RANGE),
        sessionsBeforeLongBreak = sessionsBeforeLongBreak.coerceIn(SESSIONS_RANGE),
    )

    companion object {
        val FOCUS_RANGE = 1..90
        val SHORT_BREAK_RANGE = 1..30
        val LONG_BREAK_RANGE = 1..60
        val SESSIONS_RANGE = 2..8
    }
}
```

### `domain/model/PomodoroCycle.kt`
Luật chuyển phase — hàm thuần, không trạng thái → `object`.

```kotlin
package com.neuroloop.neuroloop.alarmclock.domain.model

/** Luật chuyển phase Pomodoro — hàm thuần, không phụ thuộc Android, dễ test. */
object PomodoroCycle {

    fun first(): TimerKind.Pomodoro = TimerKind.Pomodoro(PomodoroPhase.FOCUS, focusCount = 1)

    fun next(current: TimerKind.Pomodoro, settings: PomodoroSettings): TimerKind.Pomodoro =
        when (current.phase) {
            PomodoroPhase.FOCUS ->
                if (current.focusCount >= settings.sessionsBeforeLongBreak) {
                    current.copy(phase = PomodoroPhase.LONG_BREAK)
                } else {
                    current.copy(phase = PomodoroPhase.SHORT_BREAK)
                }
            PomodoroPhase.SHORT_BREAK ->
                TimerKind.Pomodoro(PomodoroPhase.FOCUS, focusCount = current.focusCount + 1)
            PomodoroPhase.LONG_BREAK -> first()
        }
}
```

### `domain/model/AlarmPermission.kt`

```kotlin
package com.neuroloop.neuroloop.alarmclock.domain.model

/** Các quyền hệ thống mà báo thức cần để reo "như đồng hồ thật". */
enum class AlarmPermission {
    /** Hẹn giờ chính xác (Android 12+). Thiếu → không hẹn được. */
    EXACT_ALARM,

    /** Hiện thông báo (Android 13+). Thiếu → không thấy nút Tắt trên thông báo. */
    NOTIFICATIONS,

    /** Hiện toàn màn hình khi khoá máy (Android 14+). Thiếu → chỉ hiện thông báo nổi. */
    FULL_SCREEN,
}

/** Kết quả khi cố hẹn một alarm. */
enum class ScheduleResult { SCHEDULED, MISSING_EXACT_ALARM_PERMISSION }
```

### `domain/model/TimeExtensions.kt`

```kotlin
package com.neuroloop.neuroloop.alarmclock.domain.model

private const val MILLIS_PER_MINUTE = 60_000L

/** `25.minutesInMillis` == 1_500_000L. Extension property trên Int. */
val Int.minutesInMillis: Long
    get() = this * MILLIS_PER_MINUTE
```

`private const val` ở top-level: hằng chỉ file này thấy (Dart: `const _millisPerMinute = 60000;`).

---

## 2.2 Các "cổng" ra thế giới bên ngoài (`domain/platform/`)

Domain **định nghĩa** thứ nó cần; lớp `system/` (bước 4) **cài đặt**. Đây là đảo ngược phụ thuộc (bài 05).

### `domain/platform/Clock.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.domain.platform

/**
 * Nguồn thời gian. Không gọi thẳng System.currentTimeMillis() trong domain
 * để test có thể "tua" thời gian bằng FakeClock.
 */
fun interface Clock {
    fun nowMillis(): Long
}
```

### `domain/platform/AlarmScheduler.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.domain.platform

/** Hẹn / huỷ MỘT alarm hệ thống. Cài đặt thật: data/platform/AndroidAlarmScheduler. */
interface AlarmScheduler {
    fun canScheduleExactAlarms(): Boolean
    fun schedule(triggerAtMillis: Long)
    fun cancel()
}
```

### `domain/platform/RingingController.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.domain.platform

/** Điều khiển chuông đang reo. Cài đặt thật: system/ServiceRingingController. */
interface RingingController {
    fun startRinging()
    fun stopRinging()
}
```

### `domain/platform/AlarmPermissionChecker.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.domain.platform

import com.neuroloop.neuroloop.alarmclock.domain.model.AlarmPermission

/** Hỏi hệ điều hành xem còn thiếu quyền nào. */
interface AlarmPermissionChecker {
    fun missingPermissions(): Set<AlarmPermission>
}
```

### `domain/repository/TimerRepository.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.domain.repository

import com.neuroloop.neuroloop.alarmclock.domain.model.PomodoroSettings
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerSession
import kotlinx.coroutines.flow.Flow

/**
 * Nơi lưu trạng thái đồng hồ. Domain chỉ biết interface này,
 * không biết bên dưới là DataStore, Room hay bộ nhớ RAM.
 */
interface TimerRepository {
    val session: Flow<TimerSession>
    val pomodoroSettings: Flow<PomodoroSettings>
    val lastNapMinutes: Flow<Int>

    suspend fun saveSession(session: TimerSession)
    suspend fun savePomodoroSettings(settings: PomodoroSettings)
    suspend fun saveLastNapMinutes(minutes: Int)
}
```

Thuộc tính kiểu `Flow` (nghe liên tục) cho dữ liệu, hàm `suspend` (làm một lần) cho việc ghi. Dart: `Stream<TimerSession> get session;` + `Future<void> saveSession(...)`.

---

## 2.3 Use case (`domain/usecase/`)

Mỗi file một hành động. `@Inject constructor` để bước 1 (Hilt) tự tạo được chúng — `javax.inject` là chuẩn Java, không phải Android, nên domain vẫn sạch.

### `StartTimerUseCase.kt` — viên gạch chung
Thứ tự **lưu trước, hẹn sau** là có chủ đích: nếu alarm nổ ngay (ví dụ báo lại 0 giây), receiver chắc chắn đọc được `Running`.

```kotlin
package com.neuroloop.neuroloop.alarmclock.domain.usecase

import com.neuroloop.neuroloop.alarmclock.domain.model.ScheduleResult
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerKind
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerSession
import com.neuroloop.neuroloop.alarmclock.domain.platform.AlarmScheduler
import com.neuroloop.neuroloop.alarmclock.domain.platform.Clock
import com.neuroloop.neuroloop.alarmclock.domain.platform.RingingController
import com.neuroloop.neuroloop.alarmclock.domain.repository.TimerRepository
import javax.inject.Inject

/**
 * Viên gạch chung: bắt đầu đếm ngược [durationMillis] cho [kind].
 * Các use case khác (ngủ ngắn, pomodoro, báo lại…) đều gọi qua đây.
 */
class StartTimerUseCase @Inject constructor(
    private val repository: TimerRepository,
    private val scheduler: AlarmScheduler,
    private val ringing: RingingController,
    private val clock: Clock,
) {
    suspend operator fun invoke(kind: TimerKind, durationMillis: Long): ScheduleResult {
        if (!scheduler.canScheduleExactAlarms()) {
            return ScheduleResult.MISSING_EXACT_ALARM_PERMISSION
        }
        ringing.stopRinging() // nếu đang reo thì tắt trước
        val endAt = clock.nowMillis() + durationMillis
        // Lưu TRƯỚC rồi mới hẹn: khi alarm nổ, receiver chắc chắn đọc được Running.
        repository.saveSession(TimerSession.Running(kind, endAt, durationMillis))
        scheduler.schedule(endAt)
        return ScheduleResult.SCHEDULED
    }
}
```

### `StartNapUseCase.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.domain.usecase

import com.neuroloop.neuroloop.alarmclock.domain.model.ScheduleResult
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerKind
import com.neuroloop.neuroloop.alarmclock.domain.model.minutesInMillis
import com.neuroloop.neuroloop.alarmclock.domain.repository.TimerRepository
import javax.inject.Inject

/** "Báo thức sau N phút" — tính năng chính của chế độ Ngủ ngắn. */
class StartNapUseCase @Inject constructor(
    private val startTimer: StartTimerUseCase,
    private val repository: TimerRepository,
) {
    suspend operator fun invoke(minutes: Int): ScheduleResult {
        require(minutes in NAP_RANGE) { "minutes phải trong $NAP_RANGE, nhận $minutes" }
        repository.saveLastNapMinutes(minutes)
        return startTimer(TimerKind.Nap(minutes), minutes.minutesInMillis)
    }

    companion object {
        val NAP_RANGE = 1..180
    }
}
```

### `StartPomodoroUseCase.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.domain.usecase

import com.neuroloop.neuroloop.alarmclock.domain.model.PomodoroCycle
import com.neuroloop.neuroloop.alarmclock.domain.model.ScheduleResult
import com.neuroloop.neuroloop.alarmclock.domain.model.minutesInMillis
import com.neuroloop.neuroloop.alarmclock.domain.repository.TimerRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Bắt đầu chu kỳ Pomodoro mới từ phiên tập trung số 1. */
class StartPomodoroUseCase @Inject constructor(
    private val startTimer: StartTimerUseCase,
    private val repository: TimerRepository,
) {
    suspend operator fun invoke(): ScheduleResult {
        val settings = repository.pomodoroSettings.first()
        val kind = PomodoroCycle.first()
        return startTimer(kind, settings.minutesFor(kind.phase).minutesInMillis)
    }
}
```

### `AdvancePomodoroUseCase.kt`
`as? TimerKind.Pomodoro ?: return null` — "không phải Pomodoro thì thôi". Đọc lại bài 01 mục 3 nếu dòng này lạ.

```kotlin
package com.neuroloop.neuroloop.alarmclock.domain.usecase

import com.neuroloop.neuroloop.alarmclock.domain.model.PomodoroCycle
import com.neuroloop.neuroloop.alarmclock.domain.model.ScheduleResult
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerKind
import com.neuroloop.neuroloop.alarmclock.domain.model.kindOrNull
import com.neuroloop.neuroloop.alarmclock.domain.model.minutesInMillis
import com.neuroloop.neuroloop.alarmclock.domain.repository.TimerRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Sang phase Pomodoro kế tiếp. Dùng cho cả "Bắt đầu nghỉ" (khi đang reo)
 * lẫn "Bỏ qua" (khi đang chạy / tạm dừng).
 * @return null nếu phiên hiện tại không phải Pomodoro.
 */
class AdvancePomodoroUseCase @Inject constructor(
    private val startTimer: StartTimerUseCase,
    private val repository: TimerRepository,
) {
    suspend operator fun invoke(): ScheduleResult? {
        val current = repository.session.first().kindOrNull as? TimerKind.Pomodoro ?: return null
        val settings = repository.pomodoroSettings.first()
        val next = PomodoroCycle.next(current, settings)
        return startTimer(next, settings.minutesFor(next.phase).minutesInMillis)
    }
}
```

### `PauseTimerUseCase.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.domain.usecase

import com.neuroloop.neuroloop.alarmclock.domain.model.TimerSession
import com.neuroloop.neuroloop.alarmclock.domain.platform.AlarmScheduler
import com.neuroloop.neuroloop.alarmclock.domain.platform.Clock
import com.neuroloop.neuroloop.alarmclock.domain.repository.TimerRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Tạm dừng: huỷ alarm, nhớ thời gian còn lại. */
class PauseTimerUseCase @Inject constructor(
    private val repository: TimerRepository,
    private val scheduler: AlarmScheduler,
    private val clock: Clock,
) {
    suspend operator fun invoke() {
        val running = repository.session.first() as? TimerSession.Running ?: return
        scheduler.cancel()
        val remaining = (running.endAtMillis - clock.nowMillis()).coerceAtLeast(0L)
        repository.saveSession(TimerSession.Paused(running.kind, remaining, running.totalMillis))
    }
}
```

### `ResumeTimerUseCase.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.domain.usecase

import com.neuroloop.neuroloop.alarmclock.domain.model.ScheduleResult
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerSession
import com.neuroloop.neuroloop.alarmclock.domain.platform.AlarmScheduler
import com.neuroloop.neuroloop.alarmclock.domain.platform.Clock
import com.neuroloop.neuroloop.alarmclock.domain.repository.TimerRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Tiếp tục sau tạm dừng: mốc kết thúc mới = bây giờ + thời gian còn lại. */
class ResumeTimerUseCase @Inject constructor(
    private val repository: TimerRepository,
    private val scheduler: AlarmScheduler,
    private val clock: Clock,
) {
    suspend operator fun invoke(): ScheduleResult {
        val paused = repository.session.first() as? TimerSession.Paused
            ?: return ScheduleResult.SCHEDULED // không có gì để tiếp tục
        if (!scheduler.canScheduleExactAlarms()) {
            return ScheduleResult.MISSING_EXACT_ALARM_PERMISSION
        }
        val endAt = clock.nowMillis() + paused.remainingMillis
        repository.saveSession(TimerSession.Running(paused.kind, endAt, paused.totalMillis))
        scheduler.schedule(endAt)
        return ScheduleResult.SCHEDULED
    }
}
```

### `ExtendTimerUseCase.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.domain.usecase

import com.neuroloop.neuroloop.alarmclock.domain.model.ScheduleResult
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerSession
import com.neuroloop.neuroloop.alarmclock.domain.model.minutesInMillis
import com.neuroloop.neuroloop.alarmclock.domain.platform.AlarmScheduler
import com.neuroloop.neuroloop.alarmclock.domain.repository.TimerRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Nút "+5 phút" khi đang đếm ngược. */
class ExtendTimerUseCase @Inject constructor(
    private val repository: TimerRepository,
    private val scheduler: AlarmScheduler,
) {
    suspend operator fun invoke(minutes: Int = DEFAULT_EXTRA_MINUTES): ScheduleResult {
        val running = repository.session.first() as? TimerSession.Running
            ?: return ScheduleResult.SCHEDULED
        if (!scheduler.canScheduleExactAlarms()) {
            return ScheduleResult.MISSING_EXACT_ALARM_PERMISSION
        }
        val extra = minutes.minutesInMillis
        val updated = running.copy(
            endAtMillis = running.endAtMillis + extra,
            totalMillis = running.totalMillis + extra,
        )
        repository.saveSession(updated)
        scheduler.schedule(updated.endAtMillis) // cùng PendingIntent → thay thế alarm cũ
        return ScheduleResult.SCHEDULED
    }

    companion object {
        const val DEFAULT_EXTRA_MINUTES = 5
    }
}
```

### `SnoozeAlarmUseCase.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.domain.usecase

import com.neuroloop.neuroloop.alarmclock.domain.model.ScheduleResult
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerSession
import com.neuroloop.neuroloop.alarmclock.domain.model.minutesInMillis
import com.neuroloop.neuroloop.alarmclock.domain.repository.TimerRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** "Báo lại 5 phút" khi chuông đang reo. */
class SnoozeAlarmUseCase @Inject constructor(
    private val startTimer: StartTimerUseCase,
    private val repository: TimerRepository,
) {
    suspend operator fun invoke(): ScheduleResult? {
        val finished = repository.session.first() as? TimerSession.Finished ?: return null
        return startTimer(finished.kind, SNOOZE_MINUTES.minutesInMillis)
    }

    companion object {
        const val SNOOZE_MINUTES = 5
    }
}
```

### `StopTimerUseCase.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.domain.usecase

import com.neuroloop.neuroloop.alarmclock.domain.model.TimerSession
import com.neuroloop.neuroloop.alarmclock.domain.platform.AlarmScheduler
import com.neuroloop.neuroloop.alarmclock.domain.platform.RingingController
import com.neuroloop.neuroloop.alarmclock.domain.repository.TimerRepository
import javax.inject.Inject

/** Tắt hẳn: huỷ alarm, tắt chuông, về Idle. Dùng cho "Huỷ", "Tắt", "Dừng Pomodoro". */
class StopTimerUseCase @Inject constructor(
    private val repository: TimerRepository,
    private val scheduler: AlarmScheduler,
    private val ringing: RingingController,
) {
    suspend operator fun invoke() {
        scheduler.cancel()
        ringing.stopRinging()
        repository.saveSession(TimerSession.Idle)
    }
}
```

### `OnAlarmFiredUseCase.kt`
Được gọi khi AlarmManager đánh thức app. Hai lớp phòng thủ: alarm "mồ côi" (phiên đã huỷ) và alarm nổ sớm (giờ hệ thống bị chỉnh).

```kotlin
package com.neuroloop.neuroloop.alarmclock.domain.usecase

import com.neuroloop.neuroloop.alarmclock.domain.model.TimerSession
import com.neuroloop.neuroloop.alarmclock.domain.platform.AlarmScheduler
import com.neuroloop.neuroloop.alarmclock.domain.platform.Clock
import com.neuroloop.neuroloop.alarmclock.domain.platform.RingingController
import com.neuroloop.neuroloop.alarmclock.domain.repository.TimerRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * AlarmManager vừa đánh thức app. Quyết định có reo hay không.
 * @return true nếu bắt đầu reo.
 */
class OnAlarmFiredUseCase @Inject constructor(
    private val repository: TimerRepository,
    private val scheduler: AlarmScheduler,
    private val ringing: RingingController,
    private val clock: Clock,
) {
    suspend operator fun invoke(): Boolean {
        // Alarm "mồ côi" (phiên đã bị huỷ/tạm dừng) → bỏ qua.
        val running = repository.session.first() as? TimerSession.Running ?: return false
        val now = clock.nowMillis()
        if (running.endAtMillis - now > EARLY_TOLERANCE_MILLIS) {
            // Nổ quá sớm (vd. giờ hệ thống bị chỉnh) → hẹn lại đúng mốc.
            scheduler.schedule(running.endAtMillis)
            return false
        }
        repository.saveSession(TimerSession.Finished(running.kind, now))
        ringing.startRinging()
        return true
    }

    companion object {
        const val EARLY_TOLERANCE_MILLIS = 2_000L
    }
}
```

### `RestoreAlarmUseCase.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.domain.usecase

import com.neuroloop.neuroloop.alarmclock.domain.model.TimerSession
import com.neuroloop.neuroloop.alarmclock.domain.platform.AlarmScheduler
import com.neuroloop.neuroloop.alarmclock.domain.platform.Clock
import com.neuroloop.neuroloop.alarmclock.domain.repository.TimerRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Gọi sau khi khởi động lại máy / cập nhật app (alarm hệ thống bị xoá sạch).
 * - Running, chưa tới giờ → hẹn lại đúng mốc.
 * - Running, đã quá giờ  → hẹn sau [RING_SOON_DELAY_MILLIS] để reo gần như ngay.
 * - Finished            → người dùng đã cầm máy khởi động lại, coi như đã dậy → Idle.
 */
class RestoreAlarmUseCase @Inject constructor(
    private val repository: TimerRepository,
    private val scheduler: AlarmScheduler,
    private val clock: Clock,
) {
    suspend operator fun invoke() {
        when (val session = repository.session.first()) {
            is TimerSession.Running -> {
                if (!scheduler.canScheduleExactAlarms()) return
                val soon = clock.nowMillis() + RING_SOON_DELAY_MILLIS
                scheduler.schedule(maxOf(session.endAtMillis, soon))
            }
            is TimerSession.Finished -> repository.saveSession(TimerSession.Idle)
            TimerSession.Idle, is TimerSession.Paused -> Unit // không có gì để hẹn
        }
    }

    companion object {
        const val RING_SOON_DELAY_MILLIS = 1_000L
    }
}
```

`TimerSession.Idle, is TimerSession.Paused -> Unit`: một nhánh xử lý hai trường hợp; `Unit` = "không làm gì" (Dart: `{}`).

### `UpdatePomodoroSettingsUseCase.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.domain.usecase

import com.neuroloop.neuroloop.alarmclock.domain.model.PomodoroSettings
import com.neuroloop.neuroloop.alarmclock.domain.repository.TimerRepository
import javax.inject.Inject

/** Lưu cài đặt Pomodoro (đã ép về khoảng hợp lệ). Áp dụng từ phase kế tiếp. */
class UpdatePomodoroSettingsUseCase @Inject constructor(
    private val repository: TimerRepository,
) {
    suspend operator fun invoke(settings: PomodoroSettings) {
        repository.savePomodoroSettings(settings.sanitized())
    }
}
```

---

## 2.4 Unit test

Gốc test: `app/android/app/src/test/kotlin/com/neuroloop/neuroloop/alarmclock/`. Thư mục `src/test` đã có sẵn (test của tính năng Navigation).

### `fakes/Fakes.kt`
Một file gom mọi Fake — chúng nhỏ và luôn dùng cùng nhau. (Bài [09](09-kiem-thu.md) giải thích Fake vs Mock.)

```kotlin
package com.neuroloop.neuroloop.alarmclock.fakes

import com.neuroloop.neuroloop.alarmclock.domain.model.AlarmPermission
import com.neuroloop.neuroloop.alarmclock.domain.model.PomodoroSettings
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerSession
import com.neuroloop.neuroloop.alarmclock.domain.platform.AlarmPermissionChecker
import com.neuroloop.neuroloop.alarmclock.domain.platform.AlarmScheduler
import com.neuroloop.neuroloop.alarmclock.domain.platform.Clock
import com.neuroloop.neuroloop.alarmclock.domain.platform.RingingController
import com.neuroloop.neuroloop.alarmclock.domain.repository.TimerRepository
import kotlinx.coroutines.flow.MutableStateFlow

/** Đồng hồ giả: test tự "tua" thời gian bằng advanceMinutes(). */
class FakeClock(var now: Long = 1_000_000L) : Clock {
    override fun nowMillis(): Long = now
    fun advanceMinutes(minutes: Int) {
        now += minutes * 60_000L
    }
}

class FakeAlarmScheduler : AlarmScheduler {
    var canSchedule = true
    var scheduledAt: Long? = null
        private set

    override fun canScheduleExactAlarms() = canSchedule
    override fun schedule(triggerAtMillis: Long) {
        scheduledAt = triggerAtMillis
    }
    override fun cancel() {
        scheduledAt = null
    }
}

class FakeRingingController : RingingController {
    var isRinging = false
        private set

    override fun startRinging() {
        isRinging = true
    }
    override fun stopRinging() {
        isRinging = false
    }
}

class FakePermissionChecker(var missing: Set<AlarmPermission> = emptySet()) : AlarmPermissionChecker {
    override fun missingPermissions() = missing
}

/** Repository trong RAM — đủ hành vi để test, không cần Android. */
class FakeTimerRepository(
    initialSession: TimerSession = TimerSession.Idle,
    initialSettings: PomodoroSettings = PomodoroSettings(),
) : TimerRepository {
    override val session = MutableStateFlow(initialSession)
    override val pomodoroSettings = MutableStateFlow(initialSettings)
    override val lastNapMinutes = MutableStateFlow(20)

    override suspend fun saveSession(session: TimerSession) {
        this.session.value = session
    }
    override suspend fun savePomodoroSettings(settings: PomodoroSettings) {
        pomodoroSettings.value = settings
    }
    override suspend fun saveLastNapMinutes(minutes: Int) {
        lastNapMinutes.value = minutes
    }
}
```

### `domain/PomodoroCycleTest.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.domain

import com.neuroloop.neuroloop.alarmclock.domain.model.PomodoroCycle
import com.neuroloop.neuroloop.alarmclock.domain.model.PomodoroPhase.FOCUS
import com.neuroloop.neuroloop.alarmclock.domain.model.PomodoroPhase.LONG_BREAK
import com.neuroloop.neuroloop.alarmclock.domain.model.PomodoroPhase.SHORT_BREAK
import com.neuroloop.neuroloop.alarmclock.domain.model.PomodoroSettings
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerKind.Pomodoro
import org.junit.Assert.assertEquals
import org.junit.Test

class PomodoroCycleTest {

    private val settings = PomodoroSettings(sessionsBeforeLongBreak = 4)

    @Test
    fun `chu ky day du 4 phien roi nghi dai roi quay ve phien 1`() {
        val phases = generateSequence(PomodoroCycle.first()) { PomodoroCycle.next(it, settings) }
            .take(9)
            .toList()

        assertEquals(
            listOf(
                Pomodoro(FOCUS, 1), Pomodoro(SHORT_BREAK, 1),
                Pomodoro(FOCUS, 2), Pomodoro(SHORT_BREAK, 2),
                Pomodoro(FOCUS, 3), Pomodoro(SHORT_BREAK, 3),
                Pomodoro(FOCUS, 4), Pomodoro(LONG_BREAK, 4),
                Pomodoro(FOCUS, 1),
            ),
            phases,
        )
    }

    @Test
    fun `sanitized ep gia tri ve khoang hop le`() {
        val bad = PomodoroSettings(focusMinutes = 0, shortBreakMinutes = 99, longBreakMinutes = -5, sessionsBeforeLongBreak = 100)
        assertEquals(PomodoroSettings(1, 30, 1, 8), bad.sanitized())
    }
}
```

### `domain/TimerUseCasesTest.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.domain

import com.neuroloop.neuroloop.alarmclock.domain.model.PomodoroPhase
import com.neuroloop.neuroloop.alarmclock.domain.model.PomodoroSettings
import com.neuroloop.neuroloop.alarmclock.domain.model.ScheduleResult
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerKind
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerSession
import com.neuroloop.neuroloop.alarmclock.domain.model.minutesInMillis
import com.neuroloop.neuroloop.alarmclock.domain.usecase.AdvancePomodoroUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.ExtendTimerUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.OnAlarmFiredUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.PauseTimerUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.RestoreAlarmUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.ResumeTimerUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.SnoozeAlarmUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.StartNapUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.StartTimerUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.StopTimerUseCase
import com.neuroloop.neuroloop.alarmclock.fakes.FakeAlarmScheduler
import com.neuroloop.neuroloop.alarmclock.fakes.FakeClock
import com.neuroloop.neuroloop.alarmclock.fakes.FakeRingingController
import com.neuroloop.neuroloop.alarmclock.fakes.FakeTimerRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerUseCasesTest {

    private val clock = FakeClock()
    private val scheduler = FakeAlarmScheduler()
    private val ringing = FakeRingingController()
    private val repository = FakeTimerRepository()
    private val startTimer = StartTimerUseCase(repository, scheduler, ringing, clock)

    // ---------- Ngủ ngắn ----------

    @Test
    fun `startNap hen alarm dung now cong N phut va luu Running`() = runTest {
        val result = StartNapUseCase(startTimer, repository)(minutes = 20)

        val expectedEnd = clock.now + 20.minutesInMillis
        assertEquals(ScheduleResult.SCHEDULED, result)
        assertEquals(expectedEnd, scheduler.scheduledAt)
        assertEquals(TimerSession.Running(TimerKind.Nap(20), expectedEnd, 20.minutesInMillis), repository.session.value)
        assertEquals(20, repository.lastNapMinutes.value)
    }

    @Test
    fun `startNap thieu quyen exact alarm thi khong luu gi`() = runTest {
        scheduler.canSchedule = false

        val result = StartNapUseCase(startTimer, repository)(minutes = 20)

        assertEquals(ScheduleResult.MISSING_EXACT_ALARM_PERMISSION, result)
        assertNull(scheduler.scheduledAt)
        assertEquals(TimerSession.Idle, repository.session.value)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `startNap tu choi so phut ngoai khoang`() = runTest {
        StartNapUseCase(startTimer, repository)(minutes = 0)
    }

    @Test
    fun `extend cong them 5 phut vao moc ket thuc`() = runTest {
        StartNapUseCase(startTimer, repository)(minutes = 10)
        val oldEnd = scheduler.scheduledAt!!

        ExtendTimerUseCase(repository, scheduler)()

        assertEquals(oldEnd + 5.minutesInMillis, scheduler.scheduledAt)
    }

    // ---------- Tạm dừng / tiếp tục ----------

    @Test
    fun `pause roi resume giu nguyen thoi gian con lai`() = runTest {
        startTimer(TimerKind.Nap(25), 25.minutesInMillis)
        clock.advanceMinutes(10)

        PauseTimerUseCase(repository, scheduler, clock)()
        assertNull("pause phải huỷ alarm", scheduler.scheduledAt)
        assertEquals(15.minutesInMillis, (repository.session.value as TimerSession.Paused).remainingMillis)

        clock.advanceMinutes(60) // dừng 1 tiếng
        ResumeTimerUseCase(repository, scheduler, clock)()

        assertEquals(clock.now + 15.minutesInMillis, scheduler.scheduledAt)
    }

    // ---------- Khi alarm nổ ----------

    @Test
    fun `alarm no dung gio thi chuyen Finished va reo`() = runTest {
        startTimer(TimerKind.Nap(20), 20.minutesInMillis)
        clock.advanceMinutes(20)

        val rang = OnAlarmFiredUseCase(repository, scheduler, ringing, clock)()

        assertTrue(rang)
        assertTrue(ringing.isRinging)
        assertEquals(TimerSession.Finished(TimerKind.Nap(20), clock.now), repository.session.value)
    }

    @Test
    fun `alarm no som thi hen lai khong reo`() = runTest {
        startTimer(TimerKind.Nap(20), 20.minutesInMillis)
        val end = scheduler.scheduledAt
        clock.advanceMinutes(5)

        val rang = OnAlarmFiredUseCase(repository, scheduler, ringing, clock)()

        assertFalse(rang)
        assertFalse(ringing.isRinging)
        assertEquals(end, scheduler.scheduledAt)
    }

    @Test
    fun `alarm mo coi khi Idle thi bo qua`() = runTest {
        assertFalse(OnAlarmFiredUseCase(repository, scheduler, ringing, clock)())
        assertFalse(ringing.isRinging)
    }

    @Test
    fun `snooze tat chuong va hen sau 5 phut`() = runTest {
        repository.saveSession(TimerSession.Finished(TimerKind.Nap(20), clock.now))
        ringing.startRinging()

        SnoozeAlarmUseCase(startTimer, repository)()

        assertFalse(ringing.isRinging)
        assertEquals(clock.now + 5.minutesInMillis, scheduler.scheduledAt)
    }

    @Test
    fun `stop tat chuong huy alarm ve Idle`() = runTest {
        startTimer(TimerKind.Nap(20), 20.minutesInMillis)
        ringing.startRinging()

        StopTimerUseCase(repository, scheduler, ringing)()

        assertFalse(ringing.isRinging)
        assertNull(scheduler.scheduledAt)
        assertEquals(TimerSession.Idle, repository.session.value)
    }

    // ---------- Pomodoro ----------

    @Test
    fun `het phien tap trung thu 4 thi sang nghi dai 15 phut`() = runTest {
        repository.savePomodoroSettings(PomodoroSettings(longBreakMinutes = 15, sessionsBeforeLongBreak = 4))
        repository.saveSession(
            TimerSession.Finished(TimerKind.Pomodoro(PomodoroPhase.FOCUS, focusCount = 4), clock.now),
        )

        AdvancePomodoroUseCase(startTimer, repository)()

        val running = repository.session.value as TimerSession.Running
        assertEquals(TimerKind.Pomodoro(PomodoroPhase.LONG_BREAK, 4), running.kind)
        assertEquals(clock.now + 15.minutesInMillis, scheduler.scheduledAt)
    }

    @Test
    fun `advance khi dang ngu ngan thi khong lam gi`() = runTest {
        startTimer(TimerKind.Nap(20), 20.minutesInMillis)
        assertNull(AdvancePomodoroUseCase(startTimer, repository)())
    }

    // ---------- Khởi động lại máy ----------

    @Test
    fun `restore hen lai dung moc neu chua toi gio`() = runTest {
        startTimer(TimerKind.Nap(30), 30.minutesInMillis)
        val end = scheduler.scheduledAt
        scheduler.cancel() // reboot xoá alarm
        clock.advanceMinutes(10)

        RestoreAlarmUseCase(repository, scheduler, clock)()

        assertEquals(end, scheduler.scheduledAt)
    }

    @Test
    fun `restore reo gan nhu ngay neu da qua gio`() = runTest {
        startTimer(TimerKind.Nap(30), 30.minutesInMillis)
        scheduler.cancel()
        clock.advanceMinutes(45)

        RestoreAlarmUseCase(repository, scheduler, clock)()

        assertEquals(clock.now + RestoreAlarmUseCase.RING_SOON_DELAY_MILLIS, scheduler.scheduledAt)
    }

    @Test
    fun `restore khi dang Finished thi ve Idle`() = runTest {
        repository.saveSession(TimerSession.Finished(TimerKind.Nap(20), clock.now))

        RestoreAlarmUseCase(repository, scheduler, clock)()

        assertEquals(TimerSession.Idle, repository.session.value)
    }
}
```

`@Test(expected = IllegalArgumentException::class)`: test **đạt** khi hàm ném đúng lỗi đó. `IllegalArgumentException::class` là "tham chiếu class" (Dart: `throwsArgumentError`).

---

## ✅ Kiểm tra bước 2

```powershell
cd app/android
.\gradlew.bat :app:testDevDebugUnitTest "-Ptarget=lib/main/main_dev.dart" --tests "*alarmclock.domain*"
```

Kỳ vọng: `BUILD SUCCESSFUL`, **17 test** đạt (2 của `PomodoroCycleTest` + 15 của `TimerUseCasesTest`). Báo cáo: `app/build/reports/tests/testDevDebugUnitTest/index.html`.

Thử phá để thấy test có giá trị: trong `PomodoroCycle.next`, đổi `>=` thành `>` → chạy lại → test chu kỳ đỏ, báo rõ phần tử thứ 8 sai. Trả lại.

Commit gợi ý: `feat(alarm-clock): domain model, use cases và unit test`

Đi tiếp: [12 — Bước 3: Data](12-buoc-3-data.md)
