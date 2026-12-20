# 09 — Kiểm thử: chứng minh đồng hồ đúng mà không cần ngồi chờ 25 phút

Một lý do lớn để chia lớp (bài 05) là **test được**. Bài này chỉ cách viết unit test cho domain, data mapper và ViewModel — chạy trên máy tính trong vài giây, không cần điện thoại.

## 1. Kim tự tháp test

```
          ▲  ít, chậm, đắt
         ╱ ╲     Thủ công trên máy thật (bài 16): khoá máy, Doze, reboot, MIUI
        ╱───╲
       ╱     ╲   (UI test Compose — bài tập mở rộng)
      ╱───────╲
     ╱         ╲ Unit test JVM: use case, PomodoroCycle, mapper, ViewModel, TimeFormat
    ╱───────────╲ nhiều, nhanh, rẻ
```

Bộ đồng hồ có **27 unit test** ở tầng dưới cùng, chạy trong vài giây.

| Flutter | Android |
|---|---|
| `test/` + `flutter test` | `app/src/test/kotlin/` + `gradlew :app:testDevDebugUnitTest` |
| `package:test` / `flutter_test` | JUnit 4 (`org.junit.Test`) |
| `expect(a, b)` | `assertEquals(b, a)` (chú ý: **mong đợi trước**, thực tế sau) |
| `bloc_test` | `kotlinx-coroutines-test` + collect StateFlow |
| `mocktail` | **Fake** viết tay (dự án này) hoặc MockK |

## 2. Fake thay vì Mock

Mỗi interface domain có một bản **Fake**: cài đặt đơn giản, có trạng thái, test đọc được.

```kotlin
class FakeClock(var now: Long = 1_000_000L) : Clock {
    override fun nowMillis(): Long = now
    fun advanceMinutes(minutes: Int) { now += minutes * 60_000L }   // "tua" thời gian
}

class FakeAlarmScheduler : AlarmScheduler {
    var canSchedule = true
    var scheduledAt: Long? = null
        private set                     // test đọc được, chỉ Fake được ghi
    override fun canScheduleExactAlarms() = canSchedule
    override fun schedule(triggerAtMillis: Long) { scheduledAt = triggerAtMillis }
    override fun cancel() { scheduledAt = null }
}

class FakeTimerRepository(...) : TimerRepository {
    override val session = MutableStateFlow(initialSession)
    override suspend fun saveSession(session: TimerSession) { this.session.value = session }
    ...
}
```

Vì sao Fake hơn Mock ở đây?
- Test viết theo **kết quả** ("alarm được hẹn lúc X") chứ không theo **cách gọi** ("hàm schedule được gọi 1 lần với X"). Đổi cách cài đặt bên trong, test không gãy.
- Không cần thư viện mock, không có "phép thuật".
- `FakeClock` là thứ quý nhất: test "tạm dừng 10 phút, chờ 1 tiếng, tiếp tục" chạy trong 1 mili-giây.

Đây là lý do `Clock` là một interface thay vì gọi thẳng `System.currentTimeMillis()`.

## 3. Test hàm thuần: `PomodoroCycle`

```kotlin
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
```

- Tên test trong dấu backtick `` `…` `` được có dấu cách — đọc như một câu. (Tránh ký tự có dấu tiếng Việt trong tên để không vướng lỗi tên file trên một số hệ thống.)
- So sánh cả list một lần nhờ `data class` có `equals`.

## 4. Test use case với `runTest`

```kotlin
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
```

- `runTest { }` (từ `kotlinx-coroutines-test`) cho phép gọi hàm `suspend` trong test. Dart: `test('...', () async { ... })`.
- Cấu trúc **Arrange – Act – Assert**, cách nhau bằng dòng trống.
- `PauseTimerUseCase(...)()` — cặp `()` thứ hai là gọi `invoke`.

Các test use case trong dự án bao phủ đúng những tình huống "dễ cắn" nhất:

| Test | Chứng minh |
|---|---|
| `startNap hen alarm dung now cong N phut…` | bấm 20 phút → hẹn đúng mốc |
| `startNap thieu quyen exact alarm…` | thiếu quyền → không lưu trạng thái "ma" |
| `pause roi resume giu nguyen…` | tạm dừng không "ăn" mất thời gian |
| `alarm no som thi hen lai khong reo` | đổi giờ hệ thống không làm reo sớm |
| `alarm mo coi khi Idle thi bo qua` | huỷ rồi mà alarm cũ vẫn nổ → không reo |
| `snooze tat chuong va hen sau 5 phut` | báo lại đúng |
| `het phien tap trung thu 4 thi sang nghi dai…` | chu kỳ + thời lượng đúng |
| `restore … neu da qua gio` | khởi động lại máy sau giờ hẹn → vẫn reo |

## 5. Test mapper DataStore (round trip)

```kotlin
private fun roundTrip(session: TimerSession): TimerSession {
    val prefs = mutablePreferencesOf()
    TimerPreferences.writeSession(prefs, session)
    return TimerPreferences.readSession(prefs)
}

@Test
fun `moi trang thai deu doc lai dung`() {
    listOf(Idle, Running(...), Paused(...), Finished(...)).forEach { assertEquals(it, roundTrip(it)) }
}
```

`mutablePreferencesOf()` là Kotlin thuần (gói `datastore-preferences-core`) nên chạy được trên JVM. Test "ghi rồi đọc lại phải ra như cũ" bắt được lỗi gõ nhầm key — loại lỗi chỉ lộ ra sau khi khởi động lại máy.

## 6. Test ViewModel

### `Dispatchers.Main` không tồn tại trên JVM

`viewModelScope` chạy trên `Dispatchers.Main` (UI thread của Android). Unit test chạy trên JVM thường → không có Main → crash. Giải pháp: thay Main bằng dispatcher test trước mỗi test:

```kotlin
class MainDispatcherRule(
    val dispatcher: TestDispatcher = UnconfinedTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)
    override fun finished(description: Description) = Dispatchers.resetMain()
}

class AlarmClockViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()
}
```

`@get:Rule` là cú pháp JUnit 4 (Kotlin cần `get:` để annotation gắn vào getter). Flutter không cần vì không có khái niệm main dispatcher.

`UnconfinedTestDispatcher`: coroutine chạy **ngay lập tức** khi `launch` → sau `viewModel.onEvent(...)` kết quả đã có, không cần chờ.

### Giữ `stateIn` hoạt động

`uiState` dùng `WhileSubscribed` → **không ai nghe thì không chạy**. Test phải "nghe" giùm:

```kotlin
@Test
fun `bat dau khi dang co phien thi hoi xac nhan roi moi thay the`() = runTest {
    repository.saveSession(TimerSession.Running(TimerKind.Pomodoro(FOCUS, 1), clock.now + 60_000, 60_000))
    val viewModel = createViewModel()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }   // ← giữ stateIn sống

    viewModel.onEvent(AlarmClockEvent.StartNap(20))
    assertEquals(PendingStart.Nap(20), viewModel.uiState.value.pendingStart)

    viewModel.onEvent(AlarmClockEvent.ConfirmReplace)
    assertNull(viewModel.uiState.value.pendingStart)
    assertEquals(TimerKind.Nap(20), (repository.session.value as TimerSession.Running).kind)
}
```

- `backgroundScope` (của `runTest`) tự huỷ khi test xong — không treo test.
- `UnconfinedTestDispatcher(testScheduler)` bắt coroutine nghe chạy **ngay**. Thiếu nó, coroutine nằm chờ trong hàng đợi của `runTest` và chưa chạy lúc bạn `assert` → `uiState.value` vẫn là giá trị khởi đầu, test đỏ khó hiểu. (Lỗi này đã thật sự xảy ra khi viết bộ tài liệu.)

### Test effect

```kotlin
@Test
fun `thieu quyen exact alarm thi phat effect mo cai dat`() = runTest {
    scheduler.canSchedule = false
    val viewModel = createViewModel()

    viewModel.onEvent(AlarmClockEvent.StartNap(20))

    assertEquals(AlarmClockEffect.OpenPermissionSettings(AlarmPermission.EXACT_ALARM), viewModel.effects.first())
}
```

`Channel` giữ effect lại cho đến khi có người nhận → `first()` lấy được dù gửi trước khi nghe.

So với `bloc_test`:

```dart
blocTest<AlarmBloc, AlarmState>('...',
  build: () => AlarmBloc(...),
  act: (bloc) => bloc.add(StartNap(20)),
  expect: () => [isA<AlarmState>().having((s) => s.pendingStart, 'pending', ...)],
);
```

### Tạo ViewModel trong test — không cần Hilt

```kotlin
private fun createViewModel(): AlarmClockViewModel {
    val startTimer = StartTimerUseCase(repository, scheduler, ringing, clock)
    return AlarmClockViewModel(
        repository = repository,
        startNap = StartNapUseCase(startTimer, repository),
        ...
    )
}
```

Vì mọi phụ thuộc đi qua constructor (bài 06), test chỉ việc `new` với Fake. Đây là phần thưởng thứ hai của DI.

## 7. Chạy test

```powershell
cd app/android
.\gradlew.bat :app:testDevDebugUnitTest "-Ptarget=lib/main/main_dev.dart"
```

- `testDevDebugUnitTest`: dự án có flavor `dev`/`prod` → tên task có flavor.
- `-Ptarget=...`: Gradle build cả phần Flutter, mà dự án không có `lib/main.dart`. **Trên PowerShell phải để trong ngoặc kép**, nếu không PowerShell cắt ở dấu `.`.
- Báo cáo HTML: `app/android/app/build/reports/tests/testDevDebugUnitTest/index.html`.
- Trong Android Studio: bấm biểu tượng ▶ xanh cạnh tên class/hàm test (nhanh hơn).

Chạy một class: thêm `--tests "*TimerUseCasesTest"`.

## 8. Những gì unit test KHÔNG chứng minh được

- AlarmManager có thật sự đánh thức máy trong Doze không.
- Chuông có kêu khi máy để im lặng không.
- Màn reo có bật lên trên màn khoá không, MIUI có giết app không.

→ Những thứ đó kiểm bằng tay theo [bài 16](16-chay-thu-va-checklist.md). Nói rõ phạm vi test là một thói quen senior: test xanh ≠ tính năng chạy đúng trên máy thật.

## Bài tập

1. Viết test: `ExtendTimerUseCase` khi đang `Paused` không làm gì.
2. Viết test: `UpdatePomodoroSettingsUseCase` với `focusMinutes = 500` lưu ra `90`.
3. Viết test ViewModel: chọn tab Pomodoro khi đang Idle → `uiState.selectedTab == POMODORO`.

Đi tiếp: [10 — Bước 1: Gradle + Hilt](10-buoc-1-gradle-hilt.md)
