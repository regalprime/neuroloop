# 05 — Kiến trúc: Clean Architecture + MVVM + luồng dữ liệu một chiều

Phần Flutter của NeuroLoop đã theo Clean Architecture ([docs/architecture/05](../architecture/05-clean-architecture.md)). Bài này áp dụng **cùng tư duy** cho Kotlin, theo cách các team Android chuyên nghiệp đang làm (dựa trên [Guide to app architecture](https://developer.android.com/topic/architecture) của Google).

## 1. Vì sao không viết hết vào một file?

Thử tưởng tượng phiên bản "nhanh gọn":

```kotlin
@Composable
fun AlarmScreen() {
    val context = LocalContext.current
    var endAt by remember { mutableStateOf(0L) }
    Button(onClick = {
        endAt = System.currentTimeMillis() + 20 * 60_000
        val am = context.getSystemService(AlarmManager::class.java)
        am.setAlarmClock(...)
        context.getSharedPreferences("x", 0).edit().putLong("end", endAt).apply()
    }) { Text("20 phút") }
}
```

Chạy được. Rồi:
- Nút "Báo lại" trên **notification** cũng cần logic hẹn giờ → copy-paste.
- Màn **reo** cũng cần → copy-paste lần ba. Sửa một chỗ quên hai chỗ.
- Muốn test "tạm dừng 10 phút rồi tiếp tục còn đúng 15 phút"? Phải chạy app, ngồi chờ 25 phút.
- Muốn đổi SharedPreferences sang DataStore → sửa UI?!

Kiến trúc tồn tại để trả lời: **mỗi quy tắc nghiệp vụ nằm đúng một chỗ, test được không cần thiết bị, đổi hạ tầng không chạm UI.**

## 2. Các lớp

```
┌──────────────────────────────────────────────────────────────┐
│ presentation   Compose UI + ViewModel                        │  "hiển thị & nhận thao tác"
│  (home/, ringing/, theme/, common/)                          │
├──────────────────────────────────────────────────────────────┤
│ domain         model + use case + interface                  │  "luật chơi" — Kotlin thuần
│  (model/, usecase/, repository/, platform/)                  │
├──────────────────────────────────────────────────────────────┤
│ data           TimerRepositoryImpl + DataStore               │  "lưu ở đâu"
│ system         AlarmManager, Service, Receiver, Notification │  "nói chuyện với Android"
└──────────────────────────────────────────────────────────────┘
        di/ (Hilt) nối các lớp lại     bridge/ nối sang Flutter
```

### Quy tắc phụ thuộc (Dependency Rule)

```
presentation ──► domain ◄── data
                   ▲
                 system
```

**Mũi tên chỉ vào `domain`. `domain` không import gì của các lớp khác — kể cả `android.*`.**

Kiểm tra nhanh: mở bất kỳ file trong `domain/`, các dòng `import` chỉ được có `kotlinx.coroutines…`, `javax.inject…` và chính `domain`. Thấy `import android.` là vi phạm.

### Làm sao domain "hẹn alarm" mà không biết AlarmManager? — Đảo ngược phụ thuộc

```kotlin
// domain/platform/AlarmScheduler.kt — domain ĐỊNH NGHĨA thứ nó cần
interface AlarmScheduler {
    fun canScheduleExactAlarms(): Boolean
    fun schedule(triggerAtMillis: Long)
    fun cancel()
}

// system/AndroidAlarmScheduler.kt — lớp ngoài CÀI ĐẶT
class AndroidAlarmScheduler @Inject constructor(@ApplicationContext context: Context) : AlarmScheduler { ... }

// di/AlarmClockModule.kt — Hilt NỐI
@Binds abstract fun bindAlarmScheduler(impl: AndroidAlarmScheduler): AlarmScheduler
```

Đây là chữ **D** trong SOLID (Dependency Inversion). Lợi ích cụ thể trong dự án này:
- Test dùng `FakeAlarmScheduler` (vài dòng) thay cho AlarmManager thật.
- Muốn chuyển sang WorkManager / thư viện khác → viết `XyzAlarmScheduler`, đổi 1 dòng `@Binds`. Domain, ViewModel, UI không đổi một chữ.

Bốn "cổng" (port) domain cần từ thế giới bên ngoài:

| Interface (domain) | Cài đặt thật | Cài đặt test |
|---|---|---|
| `TimerRepository` | `TimerRepositoryImpl` (DataStore) | `FakeTimerRepository` (MutableStateFlow) |
| `AlarmScheduler` | `AndroidAlarmScheduler` | `FakeAlarmScheduler` |
| `RingingController` | `ServiceRingingController` | `FakeRingingController` |
| `AlarmPermissionChecker` | `AndroidAlarmPermissionChecker` | `FakePermissionChecker` |
| `Clock` | `WallClock` | `FakeClock` (tua được thời gian!) |

> **Flutter của bạn:** `HabitRepository` (domain) ↔ `HabitRepositoryImpl` (data), đăng ký trong `injection.dart`. Giống hệt.

## 3. Domain: model + use case

### Model
Đã học ở bài [02](02-kotlin-mo-hinh-du-lieu.md): `TimerSession`, `TimerKind`, `PomodoroSettings`, `PomodoroCycle`. Không phụ thuộc gì.

### Use case — mỗi class một hành động nghiệp vụ

```kotlin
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

- **Tên = động từ + danh từ + UseCase.** Đọc danh sách file `usecase/` là biết app làm được gì.
- **Một hàm public** (`invoke`). Không phình to.
- **Tái sử dụng ở mọi nơi**: `StopTimerUseCase` được gọi từ nút "Huỷ" trên màn chính, nút "Tắt" trên màn reo, nút "Tắt" trên notification. Một quy tắc, ba lối vào.
- **Ghép use case**: `StartNapUseCase`, `StartPomodoroUseCase`, `SnoozeAlarmUseCase`, `AdvancePomodoroUseCase` đều dùng chung `StartTimerUseCase` — viên gạch "lưu Running + hẹn alarm + tắt chuông cũ".

### Khi nào KHÔNG cần use case?

Google coi domain layer là **tuỳ chọn**. Quy ước dự án này (và nhiều team):
- **Đọc** dữ liệu: ViewModel đọc thẳng `repository.session` (Flow). Viết `ObserveSessionUseCase` chỉ để gọi lại `repository.session` là thừa.
- **Ghi / hành động** có quy tắc: luôn qua use case.

Đây là "Clean Architecture thực dụng". Đừng tạo lớp chỉ để có lớp.

## 4. Data: repository là "nguồn sự thật duy nhất"

```kotlin
@Singleton
class TimerRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : TimerRepository {
    override val session: Flow<TimerSession> =
        preferences.map(TimerPreferences::readSession).distinctUntilChanged()

    override suspend fun saveSession(session: TimerSession) {
        dataStore.edit { TimerPreferences.writeSession(it, session) }
    }
}
```

**Single Source of Truth (SSOT):** trạng thái đồng hồ chỉ nằm ở **một** nơi — file DataStore. Màn chính, màn reo, service, receiver đều đọc từ đó. Không ai giữ bản sao riêng → không bao giờ lệch nhau.

Ví dụ: đang reo, bạn bấm "Tắt" trên notification (receiver chạy `StopTimerUseCase` → lưu `Idle`). Ngay lập tức:
- `AlarmRingingActivity` thấy session không còn `Finished` → tự đóng.
- Màn chính thấy `Idle` → hiện lại lưới nút.

Không có dòng code nào "báo" cho hai màn đó. Chúng chỉ **nghe** nguồn sự thật.

`TimerPreferences` là **mapper**: domain model ↔ cặp key/value phẳng. Domain không bao giờ thấy chữ `Preferences`.

## 5. System: lớp "chạm vào Android"

Nhiều tài liệu gộp phần này vào `data`. Ở đây tách riêng `system/` vì nó không phải "dữ liệu" mà là **khả năng của hệ điều hành**: hẹn giờ, phát chuông, foreground service, nhận broadcast. Tách ra giúp:
- `data/` chỉ còn chuyện lưu trữ, dễ hiểu.
- Mọi code phụ thuộc phiên bản Android (`Build.VERSION.SDK_INT >= ...`) gom về một chỗ.

## 6. Presentation: MVVM + Unidirectional Data Flow (UDF)

```
          ┌──────────── uiState (StateFlow) ─────────────┐
          │                                              ▼
 ┌─────────────────┐                           ┌───────────────────┐
 │ AlarmClockView- │                           │ AlarmClockScreen  │
 │ Model           │ ◄── onEvent(Event) ────── │ (Compose)         │
 └─────────────────┘                           └───────────────────┘
          │ effects (Channel) ──► AlarmClockRoute (mở cài đặt…)
          ▼
     use case / repository
```

- **State đi xuống, event đi lên.** UI không bao giờ tự sửa state; nó báo "người dùng bấm X" và chờ state mới.
- **ViewModel** sống qua xoay màn hình, giữ `viewModelScope`.
- **UiState** là một `data class` bất biến — ảnh chụp mọi thứ màn hình cần.
- **Event** là `sealed interface` — danh sách đầy đủ mọi thao tác người dùng.
- **Effect** là `sealed interface` — việc một lần (mở màn cài đặt).

### Đối chiếu với Bloc của dự án

| Bloc (Flutter) | MVVM (Kotlin) trong bộ này |
|---|---|
| `AlarmBloc` | `AlarmClockViewModel` |
| `AlarmState` | `AlarmClockUiState` |
| `AlarmEvent` + `bloc.add(e)` | `AlarmClockEvent` + `viewModel.onEvent(e)` |
| `on<Event>((e, emit) => emit(...))` | `when (event) { ... }` gọi use case; state **tự suy ra** từ Flow |
| `BlocBuilder` | `collectAsStateWithLifecycle()` |
| `BlocListener` | `LaunchedEffect { effects.collect { } }` |
| `BlocProvider` | `hiltViewModel()` |

Khác biệt tư duy lớn nhất: trong Bloc, handler **emit** state mới. Ở đây ViewModel **không emit** sau khi gọi use case — use case ghi vào repository, repository phát Flow mới, `combine` tạo `uiState` mới. Dữ liệu chỉ chảy **một vòng**.

### Route vs Screen

```kotlin
@Composable fun AlarmClockRoute(viewModel: AlarmClockViewModel = hiltViewModel()) { ... }  // biết ViewModel
@Composable fun AlarmClockScreen(state: AlarmClockUiState, onEvent: (AlarmClockEvent) -> Unit, ...)  // không biết
```

`Screen` "ngốc" (stateless) → xem trước bằng `@Preview` với state giả, test UI dễ. `Route` lo phần dơ: ViewModel, quyền, vòng đời. Tương đương tách `DashboardScope` (provider) và `DashboardView` (UI) trong Flutter của bạn.

## 7. Quy tắc đặt tên & tổ chức (convention)

| Loại | Mẫu tên | Ví dụ |
|---|---|---|
| Use case | `ĐộngTừDanhTừUseCase` | `StartNapUseCase` |
| Interface domain | danh từ | `AlarmScheduler` |
| Cài đặt Android | `Android` + tên interface | `AndroidAlarmScheduler` |
| Cài đặt repository | tên interface + `Impl` | `TimerRepositoryImpl` |
| Fake test | `Fake` + tên interface | `FakeAlarmScheduler` |
| State / Event / Effect | `TênMànUiState/Event/Effect` | `AlarmClockUiState` |
| Composable có ViewModel | `TênMànRoute` | `AlarmClockRoute` |
| Composable thuần | `TênMànScreen` / tên thành phần | `AlarmClockScreen`, `CountdownRing` |

Tổ chức **theo tính năng trước** (`alarmclock/`), **theo lớp sau** (`domain/data/…`) — giống `lib/features/<feature>/` của Flutter ([docs/architecture/06](../architecture/06-feature-first.md)).

## 8. Cái giá phải trả

Nói thật: kiến trúc này có **nhiều file** (~45 file cho một màn hình). Với một demo 1 ngày, nó là quá tay. Nó đáng khi:
- Tính năng có nhiều lối vào (màn chính, màn reo, notification, boot) — **đúng trường hợp này**.
- Có logic nghiệp vụ cần test (chu kỳ Pomodoro, tạm dừng, khôi phục sau reboot).
- Code sẽ sống lâu, nhiều người sửa.

Kỹ năng senior không phải "luôn dùng Clean Architecture" mà là **biết khi nào cần bao nhiêu**.

## Bài tập

1. Mở từng file trong `domain/` (sau khi làm bài 11) và kiểm tra: có dòng `import android.` nào không?
2. Liệt kê mọi nơi gọi `StopTimerUseCase`. Nếu muốn "khi tắt báo thức thì ghi log thống kê", bạn sửa mấy file?
3. Vẽ lại sơ đồ UDF cho thao tác "bấm Tạm dừng" — từ ngón tay đến lúc chữ "Tiếp tục" hiện ra.

Đi tiếp: [06 — Dependency Injection với Hilt](06-dependency-injection-hilt.md)
