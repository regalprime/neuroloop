# 05 · Clean Architecture

## Ba lớp và quy tắc phụ thuộc

```
┌──────────────────────────────────────────┐
│ presentation   (Flutter: widget, bloc)   │
│        │ phụ thuộc vào                    │
│        ▼                                  │
│ domain         (Dart thuần: entity,      │  ← lõi, không phụ thuộc ai
│                 repository interface,    │
│                 usecase)                 │
│        ▲                                  │
│        │ implements                       │
│ data           (shared_preferences,      │
│                 drift, http, model)      │
└──────────────────────────────────────────┘
```

**Dependency Rule:** mũi tên phụ thuộc **chỉ hướng vào trong**, về phía `domain`. `domain` không biết Flutter, không biết database, không biết HTTP.

Ví dụ trong repo, feature `habit`:

| Lớp | File | Biết về |
|-----|------|---------|
| domain | [habit.dart](../../app/lib/features/habit/domain/entities/habit.dart) | Chỉ `equatable`. Logic streak và completion rate là Dart thuần |
| domain | [habit_repository.dart](../../app/lib/features/habit/domain/repositories/habit_repository.dart) | Interface `getHabits / saveHabit / deleteHabit` |
| data | [habit_local_data_source.dart](../../app/lib/features/habit/data/datasources/habit_local_data_source.dart) | `SharedPreferences`, JSON |
| data | [habit_repository_impl.dart](../../app/lib/features/habit/data/repositories/habit_repository_impl.dart) | Cài đặt interface |
| presentation | [habit_bloc.dart](../../app/lib/features/habit/presentation/bloc/habit_bloc.dart) | Chỉ biết **interface** `HabitRepository` |

## Tại sao doanh nghiệp lớn dùng kiến trúc này?

### 1. Đổi hạ tầng không đụng nghiệp vụ

Hôm nay habit lưu bằng `SharedPreferences`. Ngày mai cần đồng bộ cloud: viết `HabitRemoteRepositoryImpl` rồi đổi **một dòng** đăng ký trong DI. Entity, bloc và UI không đổi.

Ở quy mô lớn điều này xảy ra liên tục: đổi backend, gộp API, chuyển từ REST sang GraphQL, thêm cache offline...

### 2. Test nhanh và rẻ

`domain` là Dart thuần nên test chạy bằng `dart test` trong vài mili-giây, không cần emulator:

```dart
test('streak không bị đứt khi hôm nay chưa tick', () {
  final today = HabitDay.today();
  final habit = Habit(..., completions: {
    HabitDay.key(today.subtract(const Duration(days: 1))),
    HabitDay.key(today.subtract(const Duration(days: 2))),
  });
  expect(habit.currentStreak, 2);
});
```

Bloc test thì dùng một `FakeHabitRepository` thay cho repository thật, không cần ổ đĩa hay mạng.

### 3. Logic nghiệp vụ không bị chôn trong widget

Khi tính streak nằm trong `build()` của widget, nó không thể tái dùng (cho widget màn hình chính, notification, export...) và không thể test riêng. Khi nằm trong entity, mọi nơi đều dùng chung một sự thật.

### 4. Nhiều team làm song song

Team A làm UI theo interface `HabitRepository`, team B làm data layer cùng lúc. Hợp đồng (interface) được thống nhất trước, cài đặt làm song song.

### 5. Code sống lâu hơn framework

Flutter, thư viện state management hay database có thể thay đổi. `domain` không phụ thuộc chúng nên tồn tại qua các lần di chuyển công nghệ.

## Model và Entity: tại sao tách?

| | Entity (`domain`) | Model (`data`) |
|-|-------------------|----------------|
| Mục đích | Biểu diễn khái niệm nghiệp vụ | Biểu diễn hình dạng dữ liệu lưu trữ / API |
| Ví dụ | `Habit` với `currentStreak` | `HabitModel.toJson/fromJson` |
| Thay đổi khi | Nghiệp vụ đổi | Schema DB hoặc API đổi |

Tách ra để API đổi tên trường `createdAt` thành `created_at` thì chỉ sửa model, entity không bị ảnh hưởng.

## UseCase: khi nào cần?

Feature `reader` có usecase (`ImportBookUseCase`, `DeleteBookUsecase`...) vì mỗi thao tác phối hợp nhiều nguồn: file, database, thumbnail.

Feature `habit` gọi thẳng repository vì mỗi thao tác chỉ là CRUD đơn giản. Thêm usecase chỉ để "đủ lớp" là over-engineering.

**Quy tắc thực dụng:** thêm usecase khi một thao tác **phối hợp từ 2 repository trở lên**, hoặc có logic nghiệp vụ không thuộc về entity nào.

## Cái giá phải trả

Clean architecture không miễn phí: nhiều file hơn, nhiều lớp chuyển đổi hơn. Với một màn hình tĩnh hay một prototype, nó là thừa. Nó đáng giá khi:

- App sống nhiều năm
- Có nhiều người hoặc nhiều team
- Có logic nghiệp vụ thực sự (không chỉ hiển thị dữ liệu)
- Hạ tầng có khả năng thay đổi
