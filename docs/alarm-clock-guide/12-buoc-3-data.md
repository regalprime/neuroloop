# 12 — Bước 3: Data — lưu trạng thái bằng DataStore

Domain đã có `interface TimerRepository`. Bước này viết cài đặt thật: lưu xuống file bằng **Jetpack DataStore (Preferences)** để trạng thái sống qua tắt app và khởi động lại máy.

> Đọc trước: [04](04-coroutines-flow.md) mục 5 (Flow, `catch`, `distinctUntilChanged`), [05](05-kien-truc-clean-mvvm.md) mục 4 (nguồn sự thật duy nhất).

## Vì sao DataStore, không phải SharedPreferences?

| | SharedPreferences (code Navigation cũ dùng) | DataStore Preferences |
|---|---|---|
| API | đồng bộ — đọc trên main thread có thể giật | `suspend` + `Flow` |
| Theo dõi thay đổi | listener rườm rà | `data: Flow<Preferences>` sẵn |
| Ghi | `apply()` "bắn rồi quên", lỗi im lặng | `edit { }` suspend, an toàn giao dịch |
| Google khuyên | cũ | **dùng cái này** |

Flutter tương đương: `shared_preferences` (cũ) vs nghe thay đổi bằng Stream (tự làm).

Dữ liệu ở đây nhỏ (vài con số) → Preferences là đủ. Dữ liệu dạng danh sách/quan hệ → Room (bài tập 18).

---

## 3.1 Mapper: `data/local/TimerPreferences.kt`

DataStore Preferences chỉ lưu cặp **key → giá trị nguyên thuỷ** (Int, Long, String…). `TimerSession` là cây sealed lồng nhau → cần "dàn phẳng" khi ghi và "dựng lại" khi đọc.

```kotlin
package com.neuroloop.neuroloop.alarmclock.data.local

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.neuroloop.neuroloop.alarmclock.domain.model.PomodoroPhase
import com.neuroloop.neuroloop.alarmclock.domain.model.PomodoroSettings
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerKind
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerSession

/**
 * Chuyển đổi qua lại giữa model domain và các cặp key/value phẳng của DataStore.
 * Đây là "mapper" — domain không bao giờ thấy Preferences.
 */
internal object TimerPreferences {

    // ----- Khoá phiên -----
    private val STATE = stringPreferencesKey("session_state")
    private val KIND = stringPreferencesKey("session_kind")
    private val NAP_MINUTES = intPreferencesKey("nap_minutes")
    private val PHASE = stringPreferencesKey("pomodoro_phase")
    private val FOCUS_COUNT = intPreferencesKey("pomodoro_focus_count")
    private val END_AT = longPreferencesKey("end_at_millis")
    private val REMAINING = longPreferencesKey("remaining_millis")
    private val TOTAL = longPreferencesKey("total_millis")
    private val FINISHED_AT = longPreferencesKey("finished_at_millis")
    private val SESSION_KEYS = listOf(STATE, KIND, NAP_MINUTES, PHASE, FOCUS_COUNT, END_AT, REMAINING, TOTAL, FINISHED_AT)

    // ----- Khoá cài đặt -----
    private val FOCUS_MIN = intPreferencesKey("settings_focus_minutes")
    private val SHORT_MIN = intPreferencesKey("settings_short_break_minutes")
    private val LONG_MIN = intPreferencesKey("settings_long_break_minutes")
    private val SESSIONS = intPreferencesKey("settings_sessions_before_long_break")
    val LAST_NAP_MINUTES = intPreferencesKey("last_nap_minutes")

    private const val STATE_RUNNING = "running"
    private const val STATE_PAUSED = "paused"
    private const val STATE_FINISHED = "finished"
    private const val KIND_NAP = "nap"
    private const val KIND_POMODORO = "pomodoro"

    // ---------------- Đọc ----------------

    /** Dữ liệu hỏng/thiếu → Idle (an toàn hơn là crash). */
    fun readSession(prefs: Preferences): TimerSession = runCatching {
        val kind = readKind(prefs) ?: return TimerSession.Idle
        when (prefs[STATE]) {
            STATE_RUNNING -> TimerSession.Running(kind, prefs[END_AT]!!, prefs[TOTAL]!!)
            STATE_PAUSED -> TimerSession.Paused(kind, prefs[REMAINING]!!, prefs[TOTAL]!!)
            STATE_FINISHED -> TimerSession.Finished(kind, prefs[FINISHED_AT]!!)
            else -> TimerSession.Idle
        }
    }.getOrDefault(TimerSession.Idle)

    private fun readKind(prefs: Preferences): TimerKind? = when (prefs[KIND]) {
        KIND_NAP -> prefs[NAP_MINUTES]?.let { TimerKind.Nap(it) }
        KIND_POMODORO -> {
            val phase = prefs[PHASE]?.let { name -> PomodoroPhase.entries.firstOrNull { it.name == name } }
            val count = prefs[FOCUS_COUNT]
            if (phase != null && count != null) TimerKind.Pomodoro(phase, count) else null
        }
        else -> null
    }

    fun readSettings(prefs: Preferences): PomodoroSettings {
        val defaults = PomodoroSettings()
        return PomodoroSettings(
            focusMinutes = prefs[FOCUS_MIN] ?: defaults.focusMinutes,
            shortBreakMinutes = prefs[SHORT_MIN] ?: defaults.shortBreakMinutes,
            longBreakMinutes = prefs[LONG_MIN] ?: defaults.longBreakMinutes,
            sessionsBeforeLongBreak = prefs[SESSIONS] ?: defaults.sessionsBeforeLongBreak,
        ).sanitized()
    }

    // ---------------- Ghi ----------------

    fun writeSession(prefs: MutablePreferences, session: TimerSession) {
        SESSION_KEYS.forEach { prefs.remove(it) } // xoá sạch phiên cũ trước
        when (session) {
            TimerSession.Idle -> Unit
            is TimerSession.Running -> {
                prefs[STATE] = STATE_RUNNING
                prefs[END_AT] = session.endAtMillis
                prefs[TOTAL] = session.totalMillis
                writeKind(prefs, session.kind)
            }
            is TimerSession.Paused -> {
                prefs[STATE] = STATE_PAUSED
                prefs[REMAINING] = session.remainingMillis
                prefs[TOTAL] = session.totalMillis
                writeKind(prefs, session.kind)
            }
            is TimerSession.Finished -> {
                prefs[STATE] = STATE_FINISHED
                prefs[FINISHED_AT] = session.finishedAtMillis
                writeKind(prefs, session.kind)
            }
        }
    }

    private fun writeKind(prefs: MutablePreferences, kind: TimerKind) {
        when (kind) {
            is TimerKind.Nap -> {
                prefs[KIND] = KIND_NAP
                prefs[NAP_MINUTES] = kind.minutes
            }
            is TimerKind.Pomodoro -> {
                prefs[KIND] = KIND_POMODORO
                prefs[PHASE] = kind.phase.name
                prefs[FOCUS_COUNT] = kind.focusCount
            }
        }
    }

    fun writeSettings(prefs: MutablePreferences, settings: PomodoroSettings) {
        prefs[FOCUS_MIN] = settings.focusMinutes
        prefs[SHORT_MIN] = settings.shortBreakMinutes
        prefs[LONG_MIN] = settings.longBreakMinutes
        prefs[SESSIONS] = settings.sessionsBeforeLongBreak
    }
}
```

Giải thích những dòng đáng chú ý:

- `stringPreferencesKey("session_state")` tạo một **key có kiểu** — `prefs[STATE]` trả `String?`, không thể lỡ đọc thành `Int`.
- `runCatching { … prefs[END_AT]!! … }.getOrDefault(TimerSession.Idle)`: nếu file thiếu key (phiên bản cũ, ghi dở), `!!` ném lỗi → `runCatching` bắt → trả `Idle`. Thà quên một hẹn giờ còn hơn crash mỗi lần mở app.
- `return TimerSession.Idle` **bên trong** lambda `runCatching`: `runCatching` là hàm `inline` nên `return` thoát luôn `readSession` (bài 03 mục 1).
- `writeSession` **xoá sạch** các key phiên trước khi ghi — nếu không, chuyển từ `Paused` sang `Running` sẽ còn sót `remaining_millis` cũ trong file.
- `PomodoroPhase.values().firstOrNull { it.name == name }` thay cho `valueOf(name)`: `valueOf` ném lỗi khi tên lạ (ví dụ đổi tên enum ở bản sau), `firstOrNull` trả null.
- `internal object`: chỉ module app thấy — UI không thể vô tình dùng mapper.

---

## 3.2 Repository: `data/repository/TimerRepositoryImpl.kt`

```kotlin
package com.neuroloop.neuroloop.alarmclock.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import com.neuroloop.neuroloop.alarmclock.data.local.TimerPreferences
import com.neuroloop.neuroloop.alarmclock.domain.model.PomodoroSettings
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerSession
import com.neuroloop.neuroloop.alarmclock.domain.repository.TimerRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Cài đặt TimerRepository bằng DataStore Preferences (lưu file, sống qua khởi động lại). */
@Singleton
class TimerRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : TimerRepository {

    /** Lỗi đọc file (hiếm) → coi như rỗng thay vì làm sập luồng dữ liệu. */
    private val preferences: Flow<Preferences> = dataStore.data.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }

    override val session: Flow<TimerSession> =
        preferences.map(TimerPreferences::readSession).distinctUntilChanged()

    override val pomodoroSettings: Flow<PomodoroSettings> =
        preferences.map(TimerPreferences::readSettings).distinctUntilChanged()

    override val lastNapMinutes: Flow<Int> =
        preferences.map { it[TimerPreferences.LAST_NAP_MINUTES] ?: DEFAULT_NAP_MINUTES }.distinctUntilChanged()

    override suspend fun saveSession(session: TimerSession) {
        dataStore.edit { TimerPreferences.writeSession(it, session) }
    }

    override suspend fun savePomodoroSettings(settings: PomodoroSettings) {
        dataStore.edit { TimerPreferences.writeSettings(it, settings) }
    }

    override suspend fun saveLastNapMinutes(minutes: Int) {
        dataStore.edit { it[TimerPreferences.LAST_NAP_MINUTES] = minutes }
    }

    private companion object {
        const val DEFAULT_NAP_MINUTES = 20
    }
}
```

- `@Singleton` + `@Inject constructor`: Hilt tạo **một** instance, tự đưa `DataStore` vào (DataStore được cung cấp ở bước 4, file `di/`).
- `.catch { }` chỉ nuốt `IOException` (lỗi đọc file); lỗi khác ném tiếp — đừng giấu bug.
- `preferences.map(TimerPreferences::readSession)` — tham chiếu hàm (bài 03 mục 3).
- `distinctUntilChanged()` trên **từng** Flow: lưu cài đặt Pomodoro không làm `session` phát lại vô ích.

> **Flutter của bạn:** giống `HabitRepositoryImpl` nhận `HabitLocalDataSource`. Ở đây gộp data source vào repository vì chỉ có một nguồn — tách ra khi có thêm nguồn (mạng, Room).

---

## 3.3 Test mapper: `TEST/alarmclock/data/TimerPreferencesTest.kt`

```kotlin
package com.neuroloop.neuroloop.alarmclock.data

import androidx.datastore.preferences.core.mutablePreferencesOf
import com.neuroloop.neuroloop.alarmclock.data.local.TimerPreferences
import com.neuroloop.neuroloop.alarmclock.domain.model.PomodoroPhase
import com.neuroloop.neuroloop.alarmclock.domain.model.PomodoroSettings
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerKind
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerSession
import org.junit.Assert.assertEquals
import org.junit.Test

/** Ghi rồi đọc lại phải ra đúng giá trị ban đầu ("round trip"). */
class TimerPreferencesTest {

    private fun roundTrip(session: TimerSession): TimerSession {
        val prefs = mutablePreferencesOf()
        TimerPreferences.writeSession(prefs, session)
        return TimerPreferences.readSession(prefs)
    }

    @Test
    fun `moi trang thai deu doc lai dung`() {
        val sessions = listOf(
            TimerSession.Idle,
            TimerSession.Running(TimerKind.Nap(20), endAtMillis = 123L, totalMillis = 1_200_000L),
            TimerSession.Paused(TimerKind.Pomodoro(PomodoroPhase.SHORT_BREAK, 2), remainingMillis = 99L, totalMillis = 300_000L),
            TimerSession.Finished(TimerKind.Pomodoro(PomodoroPhase.LONG_BREAK, 4), finishedAtMillis = 456L),
        )
        sessions.forEach { assertEquals(it, roundTrip(it)) }
    }

    @Test
    fun `ghi Idle de len phien cu`() {
        val prefs = mutablePreferencesOf()
        TimerPreferences.writeSession(prefs, TimerSession.Running(TimerKind.Nap(20), 1L, 2L))
        TimerPreferences.writeSession(prefs, TimerSession.Idle)
        assertEquals(TimerSession.Idle, TimerPreferences.readSession(prefs))
    }

    @Test
    fun `du lieu hong thi tra ve Idle`() {
        val prefs = mutablePreferencesOf()
        TimerPreferences.writeSession(prefs, TimerSession.Running(TimerKind.Nap(20), 1L, 2L))
        prefs.remove(androidx.datastore.preferences.core.longPreferencesKey("end_at_millis"))
        assertEquals(TimerSession.Idle, TimerPreferences.readSession(prefs))
    }

    @Test
    fun `cai dat trong thi dung mac dinh`() {
        assertEquals(PomodoroSettings(), TimerPreferences.readSettings(mutablePreferencesOf()))
    }
}
```

## ✅ Kiểm tra bước 3

Lớp `TimerRepositoryImpl` chưa được Hilt dùng (chưa có module) — bình thường. Chạy test:

```powershell
cd app/android
.\gradlew.bat :app:testDevDebugUnitTest "-Ptarget=lib/main/main_dev.dart" --tests "*alarmclock.data*"
```

Kỳ vọng: 4 test đạt.

Commit gợi ý: `feat(alarm-clock): lưu trạng thái bằng DataStore`

Đi tiếp: [13 — Bước 4: Hệ thống reo](13-buoc-4-he-thong-reo.md)
