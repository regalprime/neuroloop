# 06 — Dependency Injection: từ tự viết tay đến Hilt

Phần Flutter của dự án dùng `get_it` ([docs/architecture/08](../architecture/08-dependency-injection.md), `lib/core/di/injection.dart`). Bên Android, chuẩn ngành là **Hilt** (xây trên Dagger của Google). Bài này đi từ "không DI" → "DI tự viết" → "Hilt" để bạn hiểu Hilt **làm gì hộ bạn**, chứ không chỉ học thuộc annotation.

## 1. Vấn đề

`AlarmClockViewModel` cần 12 thứ. `StartNapUseCase` cần `StartTimerUseCase`, mà cái đó lại cần repository, scheduler, ringing, clock. Repository cần DataStore, DataStore cần Context…

Nếu mỗi class **tự tạo** thứ nó cần:

```kotlin
class StartTimerUseCase {
    private val repository = TimerRepositoryImpl(PreferenceDataStoreFactory.create { ... })  // ❌
    private val scheduler = AndroidAlarmScheduler(???)   // Context lấy đâu ra?
}
```

- Mỗi class tạo một DataStore riêng → **crash** (DataStore cấm hai instance cùng file).
- Không thay được bằng Fake khi test.
- Đổi constructor của `TimerRepositoryImpl` → sửa mọi nơi tạo nó.

**DI (Dependency Injection)** = class **khai báo** thứ nó cần qua constructor; **ai đó bên ngoài** tạo và đưa vào.

```kotlin
class StartTimerUseCase(
    private val repository: TimerRepository,   // "tôi cần một TimerRepository — bất kỳ cái nào"
    private val scheduler: AlarmScheduler,
    ...
)
```

## 2. DI tự viết tay (để hiểu bản chất)

"Ai đó bên ngoài" có thể là một class bạn tự viết — gọi là **container**:

```kotlin
// KHÔNG nằm trong dự án — chỉ để minh hoạ
class AppContainer(context: Context) {
    // Singleton: tạo một lần, dùng chung
    private val dataStore = PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("alarm_clock") }
    val repository: TimerRepository = TimerRepositoryImpl(dataStore)
    val scheduler: AlarmScheduler = AndroidAlarmScheduler(context)
    val ringing: RingingController = ServiceRingingController(context)
    val clock: Clock = WallClock()

    // Factory: mỗi lần gọi tạo mới
    fun startTimer() = StartTimerUseCase(repository, scheduler, ringing, clock)
    fun startNap() = StartNapUseCase(startTimer(), repository)
    fun stopTimer() = StopTimerUseCase(repository, scheduler, ringing)
    // … 10 use case nữa …
    fun alarmClockViewModelFactory() = object : ViewModelProvider.Factory { /* tạo ViewModel với 12 tham số */ }
}

class NeuroLoopApplication : Application() {
    lateinit var container: AppContainer
    override fun onCreate() { super.onCreate(); container = AppContainer(this) }
}

// Ở BroadcastReceiver:
val container = (context.applicationContext as NeuroLoopApplication).container
container.stopTimer()()
```

Đây **chính xác** là những gì `injection.dart` của bạn làm với `get_it`:

```dart
getIt.registerLazySingleton<HabitRepository>(() => HabitRepositoryImpl(dataSource: getIt()));
getIt.registerFactory<HabitBloc>(() => HabitBloc(repository: getIt(), idGenerator: getIt()));
```

Nó chạy tốt. Vấn đề khi app lớn:
- Container phình hàng trăm dòng, **toàn code lặp** "gọi constructor, truyền tham số".
- Thêm một tham số vào `StartTimerUseCase` → sửa container bằng tay.
- Quên đăng ký → lỗi **lúc chạy** (get_it: `Object/factory with type X is not registered`).
- ViewModel cần `ViewModelProvider.Factory` viết tay, Activity/Service/Receiver phải tự "móc" container.

## 3. Hilt: container được **sinh tự động** lúc biên dịch

Hilt đọc các annotation và **sinh ra code container** cho bạn (qua `kapt`). Bạn chỉ khai báo 3 điều:

1. **Cách tạo** một class → `@Inject constructor`.
2. **Interface nào dùng cài đặt nào** → `@Binds` trong `@Module`.
3. **Nơi nào cần được tiêm** → `@AndroidEntryPoint`, `@HiltViewModel`.

Thiếu gì, Hilt báo **lỗi biên dịch** (không phải crash lúc chạy). Đây là lợi thế lớn nhất so với get_it.

### 3.1 `@HiltAndroidApp` — gốc của mọi thứ

```kotlin
@HiltAndroidApp
class NeuroLoopApplication : Application()
```

Sinh ra container cấp ứng dụng (`SingletonComponent`). Phải khai báo trong manifest: `android:name=".NeuroLoopApplication"`.

> Tương đương: `void main() { configureDependencies(); runApp(...); }`.

### 3.2 `@Inject constructor` — "Hilt ơi, tạo tôi thế này"

```kotlin
class StopTimerUseCase @Inject constructor(
    private val repository: TimerRepository,
    private val scheduler: AlarmScheduler,
    private val ringing: RingingController,
)
```

Hilt thấy cần `StopTimerUseCase` → nhìn constructor → tự tạo 3 tham số (đệ quy) → gọi constructor. Bạn **không viết** dòng nào trong container.

Vì sao `@Inject` (từ `javax.inject`) được phép nằm trong **domain**? Vì `javax.inject` là chuẩn Java thuần (JSR-330), không phải Android, không phải Hilt. Domain vẫn sạch.

### 3.3 `@Binds` — interface → cài đặt

Hilt không thể tự đoán `TimerRepository` (interface) dùng class nào. Bạn chỉ:

```kotlin
@Module
@InstallIn(SingletonComponent::class)
abstract class AlarmClockBindsModule {

    @Binds
    abstract fun bindTimerRepository(impl: TimerRepositoryImpl): TimerRepository

    @Binds
    abstract fun bindAlarmScheduler(impl: AndroidAlarmScheduler): AlarmScheduler
    // ...
}
```

Đọc: "khi ai cần `TimerRepository`, đưa `TimerRepositoryImpl`". Hàm `abstract`, không có thân — Hilt sinh phần còn lại.

```dart
getIt.registerLazySingleton<TimerRepository>(() => TimerRepositoryImpl(...));
```

### 3.4 `@Provides` — tự tay tạo thứ không có `@Inject constructor`

DataStore là class của thư viện, bạn không gắn `@Inject` vào nó được:

```kotlin
@Module
@InstallIn(SingletonComponent::class)
object AlarmClockProvidesModule {

    @Provides
    @Singleton
    fun provideTimerDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(produceFile = { context.preferencesDataStoreFile("alarm_clock") })
}
```

| Dùng | Khi |
|---|---|
| `@Inject constructor` | class của bạn |
| `@Binds` (abstract class) | nối interface ↔ class của bạn — **ưu tiên**, sinh ít code hơn |
| `@Provides` (object) | class thư viện / cần logic tạo |

### 3.5 Scope: `@Singleton` và vòng đời

Mặc định Hilt tạo **mới mỗi lần** (= `registerFactory`). Gắn `@Singleton` → một instance suốt đời app (= `registerLazySingleton`).

| Hilt | get_it | Trong đồng hồ |
|---|---|---|
| không annotation | `registerFactory` | các use case (rẻ, không trạng thái) |
| `@Singleton` | `registerLazySingleton` | `TimerRepositoryImpl`, DataStore, `AlarmNotifications`, app scope |
| `@ActivityScoped`, `@ViewModelScoped` | — | không dùng |

**Bắt buộc `@Singleton` cho DataStore**: hai instance cùng một file → `IllegalStateException: There are multiple DataStores active for the same file`.

### 3.6 `@ApplicationContext` — Context nào?

```kotlin
class AndroidAlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
)
```

Android có nhiều loại `Context`. Singleton giữ **Activity** context → rò rỉ bộ nhớ (Activity không được giải phóng). Hilt có sẵn `@ApplicationContext` — luôn dùng nó cho singleton.

### 3.7 Qualifier — phân biệt hai thứ cùng kiểu

App có thể có nhiều `CoroutineScope`. Muốn chỉ đúng "scope sống cả đời app":

```kotlin
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

@Provides @Singleton @ApplicationScope
fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

// dùng:
@Inject @ApplicationScope lateinit var appScope: CoroutineScope
```

get_it tương đương: `registerSingleton<CoroutineScope>(..., instanceName: 'app')`.

### 3.8 `@AndroidEntryPoint` — tiêm vào class Android

Activity, Service, BroadcastReceiver do **hệ điều hành** tạo, không phải bạn → không có constructor để tiêm. Hilt tiêm vào **thuộc tính**:

```kotlin
@AndroidEntryPoint
class AlarmRingingService : Service() {
    @Inject lateinit var repository: TimerRepository
    @Inject lateinit var notifications: AlarmNotifications

    override fun onCreate() {
        super.onCreate()      // ← Hilt tiêm ở đây. Dùng thuộc tính @Inject TRƯỚC dòng này → crash.
        ...
    }
}
```

| Class | Tiêm lúc |
|---|---|
| Activity | `super.onCreate()` |
| Service | `super.onCreate()` |
| BroadcastReceiver | `super.onReceive()` — Hilt Gradle plugin tự chèn, bạn không cần gọi |

⚠ **Quy tắc dây chuyền:** Activity chứa ViewModel/Fragment dùng Hilt thì **Activity đó cũng phải** `@AndroidEntryPoint`. Vì vậy `MainActivity` (Flutter) phải gắn annotation dù nó không có `@Inject` nào — `hiltViewModel()` trong ComposeView nhúng ở Flutter cần nó.

### 3.9 `@HiltViewModel` + `hiltViewModel()`

```kotlin
@HiltViewModel
class AlarmClockViewModel @Inject constructor(
    private val repository: TimerRepository,
    private val startNap: StartNapUseCase,
    // ... 10 tham số nữa
) : ViewModel()

@Composable
fun AlarmClockRoute(viewModel: AlarmClockViewModel = hiltViewModel()) { ... }
```

Không viết `ViewModelProvider.Factory`. `hiltViewModel()` lấy ViewModel gắn với chủ (`ViewModelStoreOwner`) gần nhất — ở đây là `MainActivity` (do `AlarmClockPlatformView` gắn) hoặc `AlarmRingingActivity`.

```dart
// Flutter tương đương
BlocProvider(create: (_) => getIt<AlarmBloc>(), child: ...)
```

## 4. Hilt "nhìn" dự án thế nào — đồ thị phụ thuộc

```
SingletonComponent (NeuroLoopApplication)
 ├─ DataStore<Preferences>        @Provides @Singleton
 ├─ TimerRepositoryImpl           @Singleton  ◄── @Binds TimerRepository
 ├─ AndroidAlarmScheduler                     ◄── @Binds AlarmScheduler
 ├─ ServiceRingingController                  ◄── @Binds RingingController
 ├─ AndroidAlarmPermissionChecker             ◄── @Binds AlarmPermissionChecker
 ├─ WallClock                                 ◄── @Binds Clock
 ├─ AlarmNotifications            @Singleton
 ├─ CoroutineScope                @Singleton @ApplicationScope
 └─ *UseCase                      (tạo mới mỗi lần)
      │
      ├─► ViewModelComponent:  AlarmClockViewModel, RingingViewModel
      ├─► ActivityComponent:   MainActivity, AlarmRingingActivity
      ├─► ServiceComponent:    AlarmRingingService
      └─► (Receiver):          AlarmTriggerReceiver, AlarmActionReceiver, BootReceiver
```

Lúc biên dịch, Hilt kiểm tra cả đồ thị: thiếu một mắt xích → lỗi đỏ kiểu
`[Dagger/MissingBinding] AlarmScheduler cannot be provided without an @Provides-annotated method`.
Đọc lỗi Hilt: tìm dòng `MissingBinding` và tên kiểu bị thiếu, bỏ qua phần stack dài phía dưới.

## 5. `kapt` là gì, vì sao chậm hơn

Hilt sinh code bằng **kapt** (Kotlin Annotation Processing Tool): biên dịch Kotlin → tạo stub Java → chạy annotation processor → sinh file `Hilt_*.java`, `*_Factory.java` vào `build/generated/`. Thêm vài giây mỗi lần build. Bản mới hơn dùng **KSP** (nhanh hơn ~2 lần) nhưng cần Kotlin ≥ 1.9.x với Hilt mới — xem bài [18](18-bai-tap-mo-rong.md).

Muốn xem code Hilt sinh ra: `app/android/app/build/generated/source/kapt/devDebug/`.

## 6. Hilt vs get_it — tóm tắt

| | get_it (Flutter) | Hilt (Android) |
|---|---|---|
| Đăng ký | viết tay từng dòng | `@Inject constructor` tự động |
| Interface → impl | `registerLazySingleton<I>(() => Impl())` | `@Binds` |
| Kiểm tra thiếu | **lúc chạy** | **lúc biên dịch** |
| Vòng đời | singleton / factory | + gắn Activity/ViewModel/Service |
| Tốc độ build | không ảnh hưởng | chậm hơn (kapt) |
| Đường cong học | thấp | cao hơn — chính là lý do có bài này |

## Bài tập

1. Xoá dòng `@Binds abstract fun bindClock(...)` rồi build. Đọc lỗi Hilt và tìm dòng nói thiếu gì. Trả lại.
2. Bỏ `@Singleton` ở `provideTimerDataStore`. Build có lỗi không? Chạy app, bấm "20 phút" rồi mở màn reo… điều gì có thể xảy ra? (Gợi ý: đọc lại 3.5.)
3. Viết lại `AppContainer` ở mục 2 cho đủ 12 use case. Đếm số dòng — đó là số dòng Hilt viết hộ bạn.

Đi tiếp: [07 — Hệ thống báo thức Android](07-he-thong-bao-thuc-android.md)
