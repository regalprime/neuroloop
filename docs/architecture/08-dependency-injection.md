# 08 · Dependency Injection

## Vấn đề

```dart
class HabitBloc {
  final repo = HabitRepositoryImpl(HabitLocalDataSource(SharedPreferences...)); // ❌
}
```

Bloc tự tạo dependency của nó, dẫn đến:

- **Không test được:** không thể thay repo thật bằng repo giả.
- **Phụ thuộc cụ thể:** muốn đổi sang cloud phải sửa bloc.
- **Khởi tạo phân tán:** mỗi nơi tự `new`, không ai biết đồ thị phụ thuộc đầy đủ trông như thế nào.

## Giải pháp: Inversion of Control

Lớp **nhận** dependency qua constructor (constructor injection). Một nơi duy nhất, là **composition root**, quyết định ghép nối.

```dart
// Bloc chỉ biết interface
class HabitBloc {
  HabitBloc({required HabitRepository repository, required IdGenerator idGenerator});
}

// Composition root: core/di/injection.dart
void configureHabitModule() {
  getIt.registerLazySingleton<HabitLocalDataSource>(
    () => HabitLocalDataSource(preferences: getIt<SharedPreferences>()),
  );
  getIt.registerLazySingleton<HabitRepository>(
    () => HabitRepositoryImpl(dataSource: getIt<HabitLocalDataSource>()),
  );
  getIt.registerFactory<HabitBloc>(
    () => HabitBloc(repository: getIt<HabitRepository>(), idGenerator: getIt<IdGenerator>()),
  );
}
```

## Tại sao doanh nghiệp lớn dùng DI?

| Lợi ích | Ví dụ cụ thể |
|---------|--------------|
| **Thay thế cài đặt** | Đổi `HabitRepositoryImpl` sang `HabitCloudRepository` chỉ cần sửa một dòng |
| **Test** | Đăng ký `FakeHabitRepository` trong test setup |
| **Theo môi trường** | Flavor dev dùng API staging hoặc mock, flavor prod dùng API thật |
| **Feature flag** | `registerLazySingleton<Payment>(() => flag ? NewPayment() : LegacyPayment())` |
| **Vòng đời rõ ràng** | Singleton, lazy hay factory được khai báo tường minh |

## Chọn vòng đời

| Đăng ký | Khi nào | Ví dụ trong repo |
|---------|---------|------------------|
| `registerSingleton` | Đã khởi tạo xong, dùng chung | `SharedPreferences` |
| `registerLazySingleton` | Dùng chung, tạo khi cần lần đầu | Repository, DataSource, `AppDatabase` |
| `registerFactory` | Mỗi lần lấy là một instance mới | **Bloc**: mỗi màn có bloc riêng và đóng khi màn đóng |

⚠️ **Đừng đăng ký Bloc là singleton.** Bloc bị `close()` khi `BlocProvider` dispose. Lần mở màn sau sẽ nhận một bloc đã đóng và crash khi `add` event.

## Tổ chức theo module

`injection.dart` chia theo hàm `configure<Feature>Module()`. Mỗi feature tự đăng ký phần của nó, nên khi gỡ feature thì gỡ nguyên hàm.

## Tại sao `get_it` mà không phải `injectable` / `riverpod`?

- `get_it` đơn giản, không cần code generation, dễ đọc với người mới.
- `injectable` (sinh code đăng ký từ annotation) đáng cân nhắc khi số dependency lên tới hàng trăm.
- Riverpod gộp DI và state management, nhưng repo đã chọn BLoC nên giữ `get_it` để mỗi công cụ làm một việc.

## Quy tắc

- Chỉ gọi `getIt<T>()` ở **composition root** (`injection.dart`) và ở **scope** (`*_scope.dart`). Không gọi trong widget hay bloc, nếu không sẽ quay lại vấn đề ban đầu.
- Đăng ký theo **interface** (`registerLazySingleton<HabitRepository>`), không theo class cụ thể.
