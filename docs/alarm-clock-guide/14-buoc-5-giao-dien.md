# 14 — Bước 5: Giao diện màn chính (ViewModel + Compose)

Phần còn lại người dùng nhìn thấy: tab Ngủ ngắn, tab Pomodoro, thẻ cảnh báo quyền, hộp thoại thay phiên.

> Đọc trước: [08](08-compose-va-viewmodel.md) (bắt buộc), [04](04-coroutines-flow.md) mục 6–8.

Gốc đường dẫn: `…/alarmclock/presentation/home/`.

---

## 5.1 Hợp đồng màn hình

### `AlarmClockUiState.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.presentation.home

import com.neuroloop.neuroloop.alarmclock.domain.model.AlarmPermission
import com.neuroloop.neuroloop.alarmclock.domain.model.PomodoroSettings
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerKind
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerSession
import com.neuroloop.neuroloop.alarmclock.domain.model.kindOrNull

enum class AlarmClockTab { NAP, POMODORO }

/** Hành động "bắt đầu" đang chờ người dùng xác nhận thay thế phiên cũ. */
sealed interface PendingStart {
    data class Nap(val minutes: Int) : PendingStart
    data object Pomodoro : PendingStart
}

/**
 * MỌI thứ màn hình cần để vẽ — bất biến. UI chỉ đọc, không tự sửa.
 * (Tương đương class State trong Bloc.)
 */
data class AlarmClockUiState(
    val isLoading: Boolean = true,
    val selectedTab: AlarmClockTab = AlarmClockTab.NAP,
    val session: TimerSession = TimerSession.Idle,
    val nowMillis: Long = 0L,
    val pomodoroSettings: PomodoroSettings = PomodoroSettings(),
    val customNapMinutes: Int = 20,
    val missingPermissions: Set<AlarmPermission> = emptySet(),
    val pendingStart: PendingStart? = null,
) {
    val activeKind: TimerKind? get() = session.kindOrNull

    val isNapActive: Boolean get() = activeKind is TimerKind.Nap
    val isPomodoroActive: Boolean get() = activeKind is TimerKind.Pomodoro

    val remainingMillis: Long
        get() = when (val s = session) {
            is TimerSession.Running -> (s.endAtMillis - nowMillis).coerceAtLeast(0L)
            is TimerSession.Paused -> s.remainingMillis
            else -> 0L
        }

    /** 0f → vừa bắt đầu, 1f → hết giờ. */
    val progress: Float
        get() {
            val total = when (val s = session) {
                is TimerSession.Running -> s.totalMillis
                is TimerSession.Paused -> s.totalMillis
                is TimerSession.Finished -> return 1f
                TimerSession.Idle -> return 0f
            }
            if (total <= 0L) return 1f
            return (1f - remainingMillis.toFloat() / total).coerceIn(0f, 1f)
        }

    companion object {
        val NAP_PRESETS = listOf(10, 15, 20, 25, 30, 45, 60, 90)
    }
}
```

`is TimerSession.Finished -> return 1f` trong getter: `return` thoát getter sớm với giá trị 1 — biểu thức `when` vẫn đúng kiểu vì nhánh đó có kiểu `Nothing`.

### `AlarmClockContract.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.presentation.home

import com.neuroloop.neuroloop.alarmclock.domain.model.AlarmPermission
import com.neuroloop.neuroloop.alarmclock.domain.model.PomodoroSettings

/** Mọi thứ UI có thể "nói" với ViewModel. (Tương đương Event của Bloc.) */
sealed interface AlarmClockEvent {
    data class SelectTab(val tab: AlarmClockTab) : AlarmClockEvent
    data class ChangeCustomNapMinutes(val minutes: Int) : AlarmClockEvent
    data class StartNap(val minutes: Int) : AlarmClockEvent
    data object StartPomodoro : AlarmClockEvent
    data object ConfirmReplace : AlarmClockEvent
    data object DismissReplace : AlarmClockEvent
    data object ExtendFiveMinutes : AlarmClockEvent
    data object Pause : AlarmClockEvent
    data object Resume : AlarmClockEvent
    data object NextPhase : AlarmClockEvent
    data object Snooze : AlarmClockEvent
    data object Stop : AlarmClockEvent
    data class UpdatePomodoroSettings(val settings: PomodoroSettings) : AlarmClockEvent
    data object RefreshPermissions : AlarmClockEvent
}

/** Việc chỉ xảy ra MỘT LẦN (mở màn cài đặt…) — không nằm trong state. (Tương đương BlocListener.) */
sealed interface AlarmClockEffect {
    data class OpenPermissionSettings(val permission: AlarmPermission) : AlarmClockEffect
}
```

## 5.2 `AlarmClockViewModel.kt`

```kotlin
package com.neuroloop.neuroloop.alarmclock.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.neuroloop.neuroloop.alarmclock.domain.model.AlarmPermission
import com.neuroloop.neuroloop.alarmclock.domain.model.ScheduleResult
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerKind
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerSession
import com.neuroloop.neuroloop.alarmclock.domain.model.kindOrNull
import com.neuroloop.neuroloop.alarmclock.domain.platform.AlarmPermissionChecker
import com.neuroloop.neuroloop.alarmclock.domain.platform.Clock
import com.neuroloop.neuroloop.alarmclock.domain.repository.TimerRepository
import com.neuroloop.neuroloop.alarmclock.domain.usecase.AdvancePomodoroUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.ExtendTimerUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.PauseTimerUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.ResumeTimerUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.SnoozeAlarmUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.StartNapUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.StartPomodoroUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.StopTimerUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.UpdatePomodoroSettingsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Đọc dữ liệu: trực tiếp từ repository (Flow).  Ghi / hành động: qua use case.
 * UI gửi [AlarmClockEvent] vào [onEvent]; nhận [uiState] để vẽ và [effects] để làm việc một lần.
 */
@HiltViewModel
class AlarmClockViewModel @Inject constructor(
    private val repository: TimerRepository,
    private val permissionChecker: AlarmPermissionChecker,
    private val clock: Clock,
    private val startNap: StartNapUseCase,
    private val startPomodoro: StartPomodoroUseCase,
    private val extendTimer: ExtendTimerUseCase,
    private val pauseTimer: PauseTimerUseCase,
    private val resumeTimer: ResumeTimerUseCase,
    private val advancePomodoro: AdvancePomodoroUseCase,
    private val snoozeAlarm: SnoozeAlarmUseCase,
    private val stopTimer: StopTimerUseCase,
    private val updatePomodoroSettings: UpdatePomodoroSettingsUseCase,
) : ViewModel() {

    /** Trạng thái chỉ thuộc về màn hình (không cần lưu xuống đĩa). */
    private data class ScreenState(
        val selectedTab: AlarmClockTab? = null, // null = tự theo phiên đang chạy
        val customNapMinutes: Int? = null,      // null = dùng lần trước
        val missingPermissions: Set<AlarmPermission> = emptySet(),
        val pendingStart: PendingStart? = null,
    )

    private val screenState = MutableStateFlow(
        ScreenState(missingPermissions = permissionChecker.missingPermissions()),
    )

    /** Nhịp 1 giây để đồng hồ đếm ngược nhảy số. Chỉ chạy khi có UI đang nghe. */
    private val ticker: Flow<Long> = flow {
        while (true) {
            emit(clock.nowMillis())
            delay(TICK_MILLIS)
        }
    }

    private val _effects = Channel<AlarmClockEffect>(Channel.BUFFERED)
    val effects: Flow<AlarmClockEffect> = _effects.receiveAsFlow()

    val uiState: StateFlow<AlarmClockUiState> = combine(
        repository.session,
        repository.pomodoroSettings,
        repository.lastNapMinutes,
        screenState,
        ticker,
    ) { session, settings, lastNapMinutes, screen, now ->
        AlarmClockUiState(
            isLoading = false,
            selectedTab = screen.selectedTab ?: defaultTabFor(session),
            session = session,
            nowMillis = now,
            pomodoroSettings = settings,
            customNapMinutes = screen.customNapMinutes ?: lastNapMinutes,
            missingPermissions = screen.missingPermissions,
            pendingStart = screen.pendingStart,
        )
    }.stateIn(
        scope = viewModelScope,
        // Ngừng nghe khi UI biến mất 5s (xoay màn hình không bị khởi động lại luồng).
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AlarmClockUiState(),
    )

    fun onEvent(event: AlarmClockEvent) {
        when (event) {
            is AlarmClockEvent.SelectTab -> screenState.update { it.copy(selectedTab = event.tab) }
            is AlarmClockEvent.ChangeCustomNapMinutes -> screenState.update {
                it.copy(customNapMinutes = event.minutes.coerceIn(StartNapUseCase.NAP_RANGE))
            }
            is AlarmClockEvent.StartNap -> requestStart(PendingStart.Nap(event.minutes))
            AlarmClockEvent.StartPomodoro -> requestStart(PendingStart.Pomodoro)
            AlarmClockEvent.ConfirmReplace -> {
                val pending = screenState.value.pendingStart ?: return
                screenState.update { it.copy(pendingStart = null) }
                start(pending)
            }
            AlarmClockEvent.DismissReplace -> screenState.update { it.copy(pendingStart = null) }
            AlarmClockEvent.ExtendFiveMinutes -> launchScheduling { extendTimer() }
            AlarmClockEvent.Pause -> viewModelScope.launch { pauseTimer() }
            AlarmClockEvent.Resume -> launchScheduling { resumeTimer() }
            AlarmClockEvent.NextPhase -> launchScheduling { advancePomodoro() }
            AlarmClockEvent.Snooze -> launchScheduling { snoozeAlarm() }
            AlarmClockEvent.Stop -> viewModelScope.launch { stopTimer() }
            is AlarmClockEvent.UpdatePomodoroSettings -> viewModelScope.launch { updatePomodoroSettings(event.settings) }
            AlarmClockEvent.RefreshPermissions -> screenState.update {
                it.copy(missingPermissions = permissionChecker.missingPermissions())
            }
        }
    }

    /** Đang có phiên → hỏi xác nhận trước; không có → bắt đầu luôn. */
    private fun requestStart(pending: PendingStart) {
        viewModelScope.launch {
            if (repository.session.first() == TimerSession.Idle) {
                start(pending)
            } else {
                screenState.update { it.copy(pendingStart = pending) }
            }
        }
    }

    private fun start(pending: PendingStart) {
        val tab = when (pending) {
            is PendingStart.Nap -> AlarmClockTab.NAP
            PendingStart.Pomodoro -> AlarmClockTab.POMODORO
        }
        screenState.update { it.copy(selectedTab = tab) }
        launchScheduling {
            when (pending) {
                is PendingStart.Nap -> startNap(pending.minutes)
                PendingStart.Pomodoro -> startPomodoro()
            }
        }
    }

    /** Chạy một hành động có hẹn alarm; thiếu quyền → bắn effect mở cài đặt. */
    private fun launchScheduling(action: suspend () -> ScheduleResult?) {
        viewModelScope.launch {
            if (action() == ScheduleResult.MISSING_EXACT_ALARM_PERMISSION) {
                _effects.send(AlarmClockEffect.OpenPermissionSettings(AlarmPermission.EXACT_ALARM))
            }
        }
    }

    private fun defaultTabFor(session: TimerSession): AlarmClockTab =
        if (session.kindOrNull is TimerKind.Pomodoro) AlarmClockTab.POMODORO else AlarmClockTab.NAP

    private companion object {
        const val TICK_MILLIS = 1_000L
    }
}
```

Đọc ViewModel theo 4 khối:

1. **Constructor** — 12 phụ thuộc, Hilt lo hết. Trong test ta tự truyền Fake (bài 09).
2. **`screenState`** — thứ chỉ màn hình quan tâm, không cần lưu đĩa (tab đang chọn, hộp thoại). `selectedTab = null` nghĩa là "tự theo phiên đang chạy" → mở app khi đang Pomodoro thì tự vào tab Pomodoro.
3. **`uiState`** — `combine` 5 nguồn → một `AlarmClockUiState`. Không có chỗ nào "emit" bằng tay.
4. **`onEvent`** — `when` đủ nhánh; mỗi nhánh một dòng, gọi use case. Logic khó (xác nhận thay phiên) tách ra `requestStart`/`start`.

`requestStart` đọc `repository.session.first()` thay vì `uiState.value`: `uiState` có thể chưa có ai nghe (`WhileSubscribed`) nên `.value` có thể còn là giá trị khởi đầu. Đọc thẳng nguồn sự thật là chắc chắn.

---

## 5.3 Component (`home/components/`)

### `CountdownRing.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.presentation.home.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Vòng tròn tiến độ tự vẽ bằng Canvas (giống CustomPainter của Flutter). */
@Composable
fun CountdownRing(
    progress: Float,
    timeText: String,
    caption: String?,
    modifier: Modifier = Modifier,
    diameter: Dp = 240.dp,
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val progressColor = MaterialTheme.colorScheme.primary

    Box(modifier = modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
            // inset: lùi vào nửa nét vẽ để vòng tròn không bị cắt mép
            inset(stroke.width / 2) {
                drawArc(color = trackColor, startAngle = 0f, sweepAngle = 360f, useCenter = false, style = stroke)
                drawArc(
                    color = progressColor,
                    startAngle = -90f, // bắt đầu từ "12 giờ"
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    style = stroke,
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = timeText, style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
            if (caption != null) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
```

### `NumberStepper.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.presentation.home.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Dòng "nhãn   [−] 25 [+]". Stateless: giá trị do cha giữ (state hoisting). */
@Composable
fun NumberStepper(
    label: String,
    value: Int,
    range: IntRange,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        FilledTonalButton(
            onClick = { onValueChange(value - 1) },
            enabled = value > range.first,
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier.width(44.dp),
        ) { Text("−") }
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(44.dp),
        )
        FilledTonalButton(
            onClick = { onValueChange(value + 1) },
            enabled = value < range.last,
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier.width(44.dp),
        ) { Text("+") }
    }
}
```

Dấu `−` là ký tự "minus sign" (U+2212), rộng bằng dấu `+` — đẹp hơn gạch nối `-`.

### `PermissionBanner.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.presentation.home.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.neuroloop.neuroloop.R
import com.neuroloop.neuroloop.alarmclock.domain.model.AlarmPermission
import com.neuroloop.neuroloop.alarmclock.presentation.common.messageRes

/** Mỗi quyền còn thiếu = một thẻ cảnh báo có nút "Cấp quyền". Đủ quyền → không vẽ gì. */
@Composable
fun PermissionBanner(
    missing: Set<AlarmPermission>,
    onFix: (AlarmPermission) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (missing.isEmpty()) return
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        missing.sortedBy { it.ordinal }.forEach { permission ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                    Text(
                        text = stringResource(permission.messageRes()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    )
                    TextButton(onClick = { onFix(permission) }) { Text(stringResource(R.string.permission_fix)) }
                }
            }
        }
    }
}
```

`if (missing.isEmpty()) return` — composable `return` sớm = không vẽ gì. Gọn hơn bọc `if` quanh chỗ gọi.

### `Dialogs.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.presentation.home.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.neuroloop.neuroloop.R

@Composable
fun ReplaceSessionDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.replace_dialog_title)) },
        text = { Text(stringResource(R.string.replace_dialog_message)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.replace_dialog_confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Báo cho người dùng biết đang có phiên ở tab kia. */
@Composable
fun OtherSessionNotice(modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = stringResource(R.string.other_session_running),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(16.dp),
        )
    }
}
```

### `NapPanel.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.presentation.home.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.neuroloop.neuroloop.R
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerSession
import com.neuroloop.neuroloop.alarmclock.domain.usecase.StartNapUseCase
import com.neuroloop.neuroloop.alarmclock.presentation.common.TimeFormat
import com.neuroloop.neuroloop.alarmclock.presentation.common.ringingMessageRes
import com.neuroloop.neuroloop.alarmclock.presentation.common.ringingTitleRes
import com.neuroloop.neuroloop.alarmclock.presentation.home.AlarmClockEvent
import com.neuroloop.neuroloop.alarmclock.presentation.home.AlarmClockUiState

@Composable
fun NapPanel(state: AlarmClockUiState, onEvent: (AlarmClockEvent) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (state.isNapActive) {
            ActiveNap(state, onEvent)
        } else {
            if (state.isPomodoroActive) {
                OtherSessionNotice()
                Spacer(Modifier.height(16.dp))
            }
            NapPicker(state, onEvent)
        }
    }
}

/** Chưa ngủ: lưới nút "bấm 1 lần là bắt đầu" + ô tuỳ chỉnh. */
@Composable
private fun NapPicker(state: AlarmClockUiState, onEvent: (AlarmClockEvent) -> Unit) {
    Text(
        text = stringResource(R.string.nap_pick_title),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(12.dp))

    // chunked(4): chia list 8 phần tử thành 2 hàng, mỗi hàng 4 nút
    AlarmClockUiState.NAP_PRESETS.chunked(4).forEach { row ->
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        ) {
            row.forEach { minutes ->
                FilledTonalButton(
                    onClick = { onEvent(AlarmClockEvent.StartNap(minutes)) },
                    contentPadding = PaddingValues(vertical = 16.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.nap_preset_minutes, minutes))
                }
            }
        }
    }

    Spacer(Modifier.height(16.dp))
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            NumberStepper(
                label = stringResource(R.string.nap_custom_title),
                value = state.customNapMinutes,
                range = StartNapUseCase.NAP_RANGE,
                onValueChange = { onEvent(AlarmClockEvent.ChangeCustomNapMinutes(it)) },
            )
            Slider(
                value = state.customNapMinutes.toFloat(),
                onValueChange = { onEvent(AlarmClockEvent.ChangeCustomNapMinutes(it.toInt())) },
                valueRange = StartNapUseCase.NAP_RANGE.first.toFloat()..StartNapUseCase.NAP_RANGE.last.toFloat(),
            )
            Button(
                onClick = { onEvent(AlarmClockEvent.StartNap(state.customNapMinutes)) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.nap_start_custom, state.customNapMinutes))
            }
        }
    }
}

/** Đang ngủ / đang reo. */
@Composable
private fun ActiveNap(state: AlarmClockUiState, onEvent: (AlarmClockEvent) -> Unit) {
    when (val session = state.session) {
        is TimerSession.Finished -> {
            CountdownRing(
                progress = 1f,
                timeText = stringResource(ringingTitleRes(session.kind)),
                caption = stringResource(ringingMessageRes(session.kind)),
            )
            Spacer(Modifier.height(24.dp))
            ActionRow(
                secondaryText = stringResource(R.string.alarm_action_snooze),
                onSecondary = { onEvent(AlarmClockEvent.Snooze) },
                primaryText = stringResource(R.string.alarm_action_dismiss),
                onPrimary = { onEvent(AlarmClockEvent.Stop) },
            )
        }
        is TimerSession.Running -> {
            CountdownRing(
                progress = state.progress,
                timeText = TimeFormat.remaining(state.remainingMillis),
                caption = stringResource(R.string.nap_will_ring_at, TimeFormat.clock(session.endAtMillis)),
            )
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.nap_running_caption), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(24.dp))
            ActionRow(
                secondaryText = stringResource(R.string.action_extend_5),
                onSecondary = { onEvent(AlarmClockEvent.ExtendFiveMinutes) },
                primaryText = stringResource(R.string.action_cancel),
                onPrimary = { onEvent(AlarmClockEvent.Stop) },
            )
        }
        is TimerSession.Paused -> {
            CountdownRing(progress = state.progress, timeText = TimeFormat.remaining(state.remainingMillis), caption = null)
            Spacer(Modifier.height(24.dp))
            ActionRow(
                secondaryText = stringResource(R.string.action_cancel),
                onSecondary = { onEvent(AlarmClockEvent.Stop) },
                primaryText = stringResource(R.string.action_resume),
                onPrimary = { onEvent(AlarmClockEvent.Resume) },
            )
        }
        TimerSession.Idle -> Unit
    }
}

/** Hai nút ngang nhau: nút viền (phụ) + nút đặc (chính). Dùng lại ở PomodoroPanel. */
@Composable
internal fun ActionRow(
    secondaryText: String,
    onSecondary: () -> Unit,
    primaryText: String,
    onPrimary: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = onSecondary, modifier = Modifier.weight(1f)) { Text(secondaryText) }
        Button(onClick = onPrimary, modifier = Modifier.weight(1f)) { Text(primaryText) }
    }
}
```

- `private fun NapPicker`, `private fun ActiveNap`: chia nhỏ composable lớn, chỉ file này thấy.
- `internal fun ActionRow`: `PomodoroPanel.kt` dùng lại nên không để `private`.
- `when (val session = state.session)` — smart cast `session` thành `Running` để đọc `endAtMillis`.

### `PomodoroPanel.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.presentation.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.neuroloop.neuroloop.R
import com.neuroloop.neuroloop.alarmclock.domain.model.PomodoroCycle
import com.neuroloop.neuroloop.alarmclock.domain.model.PomodoroPhase
import com.neuroloop.neuroloop.alarmclock.domain.model.PomodoroSettings
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerKind
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerSession
import com.neuroloop.neuroloop.alarmclock.domain.model.minutesInMillis
import com.neuroloop.neuroloop.alarmclock.presentation.common.TimeFormat
import com.neuroloop.neuroloop.alarmclock.presentation.common.labelRes
import com.neuroloop.neuroloop.alarmclock.presentation.common.ringingTitleRes
import com.neuroloop.neuroloop.alarmclock.presentation.home.AlarmClockEvent
import com.neuroloop.neuroloop.alarmclock.presentation.home.AlarmClockUiState

@Composable
fun PomodoroPanel(state: AlarmClockUiState, onEvent: (AlarmClockEvent) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        val kind = state.activeKind
        if (kind is TimerKind.Pomodoro) { // smart cast: từ đây kind có kiểu TimerKind.Pomodoro
            ActivePomodoro(state, kind, onEvent)
        } else {
            if (state.isNapActive) {
                OtherSessionNotice()
                Spacer(Modifier.height(16.dp))
            }
            CountdownRing(
                progress = 0f,
                timeText = TimeFormat.remaining(state.pomodoroSettings.focusMinutes.minutesInMillis),
                caption = stringResource(R.string.phase_focus),
            )
            Spacer(Modifier.height(24.dp))
            Button(onClick = { onEvent(AlarmClockEvent.StartPomodoro) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.pomodoro_start))
            }
        }
        Spacer(Modifier.height(24.dp))
        PomodoroSettingsCard(
            settings = state.pomodoroSettings,
            onChange = { onEvent(AlarmClockEvent.UpdatePomodoroSettings(it)) },
        )
    }
}

@Composable
private fun ActivePomodoro(state: AlarmClockUiState, kind: TimerKind.Pomodoro, onEvent: (AlarmClockEvent) -> Unit) {
    val settings = state.pomodoroSettings
    Text(
        text = stringResource(kind.phase.labelRes()),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.SemiBold,
    )
    Text(
        text = stringResource(R.string.pomodoro_session_progress, kind.focusCount, settings.sessionsBeforeLongBreak),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(8.dp))
    SessionDots(
        completed = if (kind.phase == PomodoroPhase.FOCUS) kind.focusCount - 1 else kind.focusCount,
        total = settings.sessionsBeforeLongBreak,
    )
    Spacer(Modifier.height(16.dp))

    when (val session = state.session) {
        is TimerSession.Finished -> {
            val next = PomodoroCycle.next(kind, settings)
            CountdownRing(progress = 1f, timeText = stringResource(ringingTitleRes(session.kind)), caption = null)
            Spacer(Modifier.height(24.dp))
            ActionRow(
                secondaryText = stringResource(R.string.action_stop),
                onSecondary = { onEvent(AlarmClockEvent.Stop) },
                primaryText = stringResource(R.string.action_start_phase, stringResource(next.phase.labelRes())),
                onPrimary = { onEvent(AlarmClockEvent.NextPhase) },
            )
        }
        is TimerSession.Running, is TimerSession.Paused -> {
            val isRunning = session is TimerSession.Running
            CountdownRing(progress = state.progress, timeText = TimeFormat.remaining(state.remainingMillis), caption = null)
            Spacer(Modifier.height(24.dp))
            ActionRow(
                secondaryText = stringResource(R.string.action_stop),
                onSecondary = { onEvent(AlarmClockEvent.Stop) },
                primaryText = stringResource(if (isRunning) R.string.action_pause else R.string.action_resume),
                onPrimary = { onEvent(if (isRunning) AlarmClockEvent.Pause else AlarmClockEvent.Resume) },
            )
            TextButton(onClick = { onEvent(AlarmClockEvent.NextPhase) }) { Text(stringResource(R.string.action_skip)) }
        }
        TimerSession.Idle -> Unit
    }
}

/** ● ● ○ ○ — số phiên tập trung đã xong trong chu kỳ. */
@Composable
private fun SessionDots(completed: Int, total: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(total) { index ->
            val color = if (index < completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
            Box(Modifier.size(12.dp).clip(CircleShape).background(color))
        }
    }
}

@Composable
private fun PomodoroSettingsCard(settings: PomodoroSettings, onChange: (PomodoroSettings) -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.pomodoro_settings_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.pomodoro_settings_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            NumberStepper(
                label = stringResource(R.string.pomodoro_settings_focus),
                value = settings.focusMinutes,
                range = PomodoroSettings.FOCUS_RANGE,
                onValueChange = { onChange(settings.copy(focusMinutes = it)) },
            )
            NumberStepper(
                label = stringResource(R.string.pomodoro_settings_short_break),
                value = settings.shortBreakMinutes,
                range = PomodoroSettings.SHORT_BREAK_RANGE,
                onValueChange = { onChange(settings.copy(shortBreakMinutes = it)) },
            )
            NumberStepper(
                label = stringResource(R.string.pomodoro_settings_long_break),
                value = settings.longBreakMinutes,
                range = PomodoroSettings.LONG_BREAK_RANGE,
                onValueChange = { onChange(settings.copy(longBreakMinutes = it)) },
            )
            NumberStepper(
                label = stringResource(R.string.pomodoro_settings_sessions),
                value = settings.sessionsBeforeLongBreak,
                range = PomodoroSettings.SESSIONS_RANGE,
                onValueChange = { onChange(settings.copy(sessionsBeforeLongBreak = it)) },
            )
        }
    }
}
```

`is TimerSession.Running, is TimerSession.Paused ->` — một nhánh cho hai kiểu; bên trong `session` có kiểu chung `TimerSession` nên ta tự kiểm tra `isRunning`.

---

## 5.4 Route + Screen: `AlarmClockScreen.kt`

```kotlin
package com.neuroloop.neuroloop.alarmclock.presentation.home

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.neuroloop.neuroloop.R
import com.neuroloop.neuroloop.alarmclock.domain.model.AlarmPermission
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerKind
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerSession
import com.neuroloop.neuroloop.alarmclock.presentation.common.permissionSettingsIntent
import com.neuroloop.neuroloop.alarmclock.presentation.home.components.NapPanel
import com.neuroloop.neuroloop.alarmclock.presentation.home.components.PermissionBanner
import com.neuroloop.neuroloop.alarmclock.presentation.home.components.PomodoroPanel
import com.neuroloop.neuroloop.alarmclock.presentation.home.components.ReplaceSessionDialog
import com.neuroloop.neuroloop.alarmclock.presentation.theme.AlarmClockTheme

/**
 * "Route" = lớp mỏng nối ViewModel với UI: lấy state, xử lý effect, quyền, vòng đời.
 * (Tương đương BlocProvider + BlocConsumer.)
 */
@Composable
fun AlarmClockRoute(viewModel: AlarmClockViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Android 13+: xin quyền thông báo bằng hộp thoại hệ thống; bị từ chối → mở cài đặt.
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) context.startActivity(permissionSettingsIntent(context, AlarmPermission.NOTIFICATIONS))
        viewModel.onEvent(AlarmClockEvent.RefreshPermissions)
    }

    val fixPermission: (AlarmPermission) -> Unit = { permission ->
        if (permission == AlarmPermission.NOTIFICATIONS && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            context.startActivity(permissionSettingsIntent(context, permission))
        }
    }

    // LaunchedEffect chạy 1 lần; rememberUpdatedState để luôn gọi bản fixPermission mới nhất.
    val currentFixPermission by rememberUpdatedState(fixPermission)
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is AlarmClockEffect.OpenPermissionSettings -> currentFixPermission(effect.permission)
            }
        }
    }

    // Quay lại từ màn cài đặt (ON_RESUME) → kiểm tra quyền lại.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.onEvent(AlarmClockEvent.RefreshPermissions)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    AlarmClockScreen(state = state, onEvent = viewModel::onEvent, onFixPermission = fixPermission)
}

/** Màn hình "ngốc": chỉ nhận state + callback. Không biết ViewModel → preview & test dễ. */
@Composable
fun AlarmClockScreen(
    state: AlarmClockUiState,
    onEvent: (AlarmClockEvent) -> Unit,
    onFixPermission: (AlarmPermission) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        if (state.isLoading) {
            Box(contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Surface
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Text(
                text = stringResource(R.string.alarm_clock_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(12.dp))
            PermissionBanner(missing = state.missingPermissions, onFix = onFixPermission)
            Spacer(Modifier.height(12.dp))
            ModeTabs(selected = state.selectedTab, onSelect = { onEvent(AlarmClockEvent.SelectTab(it)) })
            Spacer(Modifier.height(24.dp))
            when (state.selectedTab) {
                AlarmClockTab.NAP -> NapPanel(state, onEvent)
                AlarmClockTab.POMODORO -> PomodoroPanel(state, onEvent)
            }
        }
    }

    if (state.pendingStart != null) {
        ReplaceSessionDialog(
            onConfirm = { onEvent(AlarmClockEvent.ConfirmReplace) },
            onDismiss = { onEvent(AlarmClockEvent.DismissReplace) },
        )
    }
}

@Composable
private fun ModeTabs(selected: AlarmClockTab, onSelect: (AlarmClockTab) -> Unit) {
    TabRow(selectedTabIndex = selected.ordinal) {
        AlarmClockTab.entries.forEach { tab ->
            Tab(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                text = {
                    Text(
                        stringResource(
                            when (tab) {
                                AlarmClockTab.NAP -> R.string.alarm_tab_nap
                                AlarmClockTab.POMODORO -> R.string.alarm_tab_pomodoro
                            },
                        ),
                    )
                },
            )
        }
    }
}

// ---------------- Preview: xem UI ngay trong Android Studio, không cần chạy app ----------------

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun NapIdlePreview() {
    AlarmClockTheme(darkTheme = false) {
        AlarmClockScreen(
            state = AlarmClockUiState(isLoading = false, missingPermissions = setOf(AlarmPermission.FULL_SCREEN)),
            onEvent = {},
            onFixPermission = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 800)
@Composable
private fun NapRunningPreview() {
    AlarmClockTheme(darkTheme = true) {
        AlarmClockScreen(
            state = AlarmClockUiState(
                isLoading = false,
                session = TimerSession.Running(TimerKind.Nap(20), endAtMillis = 1_200_000L, totalMillis = 1_200_000L),
                nowMillis = 450_000L,
            ),
            onEvent = {},
            onFixPermission = {},
        )
    }
}
```

Mở file này trong Android Studio → chế độ **Split** → thấy 2 preview (Ngủ ngắn rảnh có thẻ quyền; Ngủ ngắn đang chạy, nền tối). Sửa màu/khoảng cách, preview cập nhật ngay.

---

## 5.5 Test ViewModel

Gốc: `TEST/alarmclock/presentation/`.

### `MainDispatcherRule.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.presentation

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/**
 * viewModelScope chạy trên Dispatchers.Main — thứ KHÔNG tồn tại trong unit test JVM.
 * Rule này thay Main bằng dispatcher test trước mỗi test và trả lại sau đó.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    val dispatcher: TestDispatcher = UnconfinedTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)
    override fun finished(description: Description) = Dispatchers.resetMain()
}
```

### `AlarmClockViewModelTest.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.presentation

import com.neuroloop.neuroloop.alarmclock.domain.model.AlarmPermission
import com.neuroloop.neuroloop.alarmclock.domain.model.PomodoroPhase
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerKind
import com.neuroloop.neuroloop.alarmclock.domain.model.TimerSession
import com.neuroloop.neuroloop.alarmclock.domain.model.minutesInMillis
import com.neuroloop.neuroloop.alarmclock.domain.usecase.AdvancePomodoroUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.ExtendTimerUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.PauseTimerUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.ResumeTimerUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.SnoozeAlarmUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.StartNapUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.StartPomodoroUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.StartTimerUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.StopTimerUseCase
import com.neuroloop.neuroloop.alarmclock.domain.usecase.UpdatePomodoroSettingsUseCase
import com.neuroloop.neuroloop.alarmclock.fakes.FakeAlarmScheduler
import com.neuroloop.neuroloop.alarmclock.fakes.FakeClock
import com.neuroloop.neuroloop.alarmclock.fakes.FakePermissionChecker
import com.neuroloop.neuroloop.alarmclock.fakes.FakeRingingController
import com.neuroloop.neuroloop.alarmclock.fakes.FakeTimerRepository
import com.neuroloop.neuroloop.alarmclock.presentation.home.AlarmClockEffect
import com.neuroloop.neuroloop.alarmclock.presentation.home.AlarmClockEvent
import com.neuroloop.neuroloop.alarmclock.presentation.home.AlarmClockTab
import com.neuroloop.neuroloop.alarmclock.presentation.home.AlarmClockViewModel
import com.neuroloop.neuroloop.alarmclock.presentation.home.PendingStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AlarmClockViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val clock = FakeClock()
    private val scheduler = FakeAlarmScheduler()
    private val ringing = FakeRingingController()
    private val repository = FakeTimerRepository()
    private val permissions = FakePermissionChecker()

    private fun createViewModel(): AlarmClockViewModel {
        val startTimer = StartTimerUseCase(repository, scheduler, ringing, clock)
        return AlarmClockViewModel(
            repository = repository,
            permissionChecker = permissions,
            clock = clock,
            startNap = StartNapUseCase(startTimer, repository),
            startPomodoro = StartPomodoroUseCase(startTimer, repository),
            extendTimer = ExtendTimerUseCase(repository, scheduler),
            pauseTimer = PauseTimerUseCase(repository, scheduler, clock),
            resumeTimer = ResumeTimerUseCase(repository, scheduler, clock),
            advancePomodoro = AdvancePomodoroUseCase(startTimer, repository),
            snoozeAlarm = SnoozeAlarmUseCase(startTimer, repository),
            stopTimer = StopTimerUseCase(repository, scheduler, ringing),
            updatePomodoroSettings = UpdatePomodoroSettingsUseCase(repository),
        )
    }

    @Test
    fun `bam preset khi dang ranh thi bat dau ngu ngay`() = runTest {
        val viewModel = createViewModel()

        viewModel.onEvent(AlarmClockEvent.StartNap(15))

        assertEquals(clock.now + 15.minutesInMillis, scheduler.scheduledAt)
    }

    @Test
    fun `bat dau khi dang co phien thi hoi xac nhan roi moi thay the`() = runTest {
        repository.saveSession(TimerSession.Running(TimerKind.Pomodoro(PomodoroPhase.FOCUS, 1), clock.now + 60_000, 60_000))
        val viewModel = createViewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} } // giữ stateIn hoạt động

        viewModel.onEvent(AlarmClockEvent.StartNap(20))
        assertEquals(PendingStart.Nap(20), viewModel.uiState.value.pendingStart)

        viewModel.onEvent(AlarmClockEvent.ConfirmReplace)
        assertNull(viewModel.uiState.value.pendingStart)
        assertEquals(TimerKind.Nap(20), (repository.session.value as TimerSession.Running).kind)
        assertEquals(AlarmClockTab.NAP, viewModel.uiState.value.selectedTab)
    }

    @Test
    fun `thieu quyen exact alarm thi phat effect mo cai dat`() = runTest {
        scheduler.canSchedule = false
        val viewModel = createViewModel()

        viewModel.onEvent(AlarmClockEvent.StartNap(20))

        assertEquals(
            AlarmClockEffect.OpenPermissionSettings(AlarmPermission.EXACT_ALARM),
            viewModel.effects.first(),
        )
    }

    @Test
    fun `tab mac dinh theo phien dang chay va thoi gian con lai dung`() = runTest {
        repository.saveSession(
            TimerSession.Running(TimerKind.Pomodoro(PomodoroPhase.FOCUS, 1), clock.now + 25.minutesInMillis, 25.minutesInMillis),
        )
        val viewModel = createViewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

        val state = viewModel.uiState.value
        assertEquals(AlarmClockTab.POMODORO, state.selectedTab)
        assertEquals(25.minutesInMillis, state.remainingMillis)
    }

    @Test
    fun `quyen duoc kiem tra lai khi refresh`() = runTest {
        permissions.missing = setOf(AlarmPermission.FULL_SCREEN)
        val viewModel = createViewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        assertEquals(setOf(AlarmPermission.FULL_SCREEN), viewModel.uiState.value.missingPermissions)

        permissions.missing = emptySet()
        viewModel.onEvent(AlarmClockEvent.RefreshPermissions)

        assertEquals(emptySet<AlarmPermission>(), viewModel.uiState.value.missingPermissions)
    }
}
```

### `TimeFormatTest.kt`
```kotlin
package com.neuroloop.neuroloop.alarmclock.presentation

import com.neuroloop.neuroloop.alarmclock.presentation.common.TimeFormat
import org.junit.Assert.assertEquals
import org.junit.Test

class TimeFormatTest {
    @Test
    fun `dinh dang thoi gian con lai`() {
        assertEquals("25:00", TimeFormat.remaining(1_500_000))
        assertEquals("00:01", TimeFormat.remaining(500)) // làm tròn lên
        assertEquals("00:00", TimeFormat.remaining(0))
        assertEquals("1:02:05", TimeFormat.remaining(3_725_000))
        assertEquals("00:00", TimeFormat.remaining(-10))
    }
}
```

## ✅ Kiểm tra bước 5

```powershell
cd app/android
.\gradlew.bat :app:testDevDebugUnitTest "-Ptarget=lib/main/main_dev.dart"
```

Kỳ vọng: **toàn bộ** test alarm clock đạt (17 domain + 4 data + 6 presentation), cùng các test có sẵn của Navigation.

Và trong Android Studio, preview của `AlarmClockScreen.kt` hiển thị.

Màn hình **chưa** xuất hiện trong app — Flutter chưa biết nó tồn tại. Đó là bước 6.

Commit gợi ý: `feat(alarm-clock): màn chính Ngủ ngắn + Pomodoro`

Đi tiếp: [15 — Bước 6: Nhúng vào Flutter](15-buoc-6-nhung-vao-flutter.md)
