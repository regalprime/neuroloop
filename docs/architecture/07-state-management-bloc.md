# 07 · State management với BLoC

## Mô hình

```
   UI ──add(Event)──▶  Bloc  ──gọi──▶ Repository
    ▲                   │
    └──── emit(State) ──┘
```

- **Event:** điều đã xảy ra (`HabitDayToggled`, `HabitDeleted`).
- **State:** ảnh chụp bất biến của màn hình (`HabitState(status, habits)`).
- **Bloc:** hàm thuần túy về mặt ý niệm, `(State hiện tại, Event) → State mới`.

Luồng dữ liệu **một chiều**. UI không bao giờ tự sửa dữ liệu, nó chỉ *báo* sự kiện.

## Tại sao doanh nghiệp lớn chọn BLoC hoặc các kiến trúc một chiều tương tự (Redux, MVI, TCA)?

### 1. Dự đoán được

Mọi thay đổi state đều đi qua một chỗ. Khi có bug "danh sách hiển thị sai", chỉ cần hỏi: *event nào đã dẫn đến state này?*

`BlocObserver` có thể log toàn bộ chuỗi event và state. Đây là công cụ debug cực mạnh ở production.

### 2. Tách UI khỏi logic

Widget chỉ còn hai việc: vẽ `state` và gửi `event`. Nhờ vậy:

- Designer đổi giao diện không làm hỏng logic.
- Logic test được mà không cần render widget.

### 3. Test như hàm thuần

```dart
blocTest<HabitBloc, HabitState>(
  'tick hôm nay thêm completion',
  build: () => HabitBloc(repository: FakeHabitRepository([habit]), idGenerator: FakeId()),
  seed: () => HabitState(status: HabitStatus.success, habits: [habit]),
  act: (b) => b.add(HabitDayToggled(habitId: habit.id, day: HabitDay.today())),
  expect: () => [isA<HabitState>().having((s) => s.habits.first.isDoneToday, 'done', true)],
);
```

### 4. Kiểm soát đồng thời (concurrency)

`bloc_concurrency` cho phép chọn chiến lược xử lý event một cách khai báo:

| Transformer | Dùng ở | Lý do |
|-------------|--------|-------|
| `sequential()` | `HabitBloc` | Mỗi thao tác đọc rồi ghi toàn bộ danh sách. Chạy song song sẽ làm mất dữ liệu |
| `droppable()` | `BooksBloc` import/delete | Bấm "Import" hai lần thì bỏ qua lần thứ hai |
| `restartable()` | Ô tìm kiếm | Gõ ký tự mới thì hủy request cũ |

Nếu không có công cụ này, race condition kiểu "bấm nhanh hai lần" là nguồn bug kinh điển.

### 5. Chuẩn hóa giữa các team

Mọi feature có cùng cấu trúc `bloc / event / state`. Review một bloc lạ cũng nhanh như review bloc của chính mình.

## Pattern trong repo

### Optimistic update có rollback ([habit_bloc.dart](../../app/lib/features/habit/presentation/bloc/habit_bloc.dart))

```dart
final previous = state.habits;
emit(state.copyWith(habits: next));         // UI phản hồi ngay
try {
  await persist();
} catch (e) {
  emit(state.copyWith(habits: previous));   // lưu lỗi thì khôi phục
}
```

Người dùng thấy phản hồi tức thì, nhưng dữ liệu không bao giờ bị lệch nếu lưu thất bại.

### Scope cung cấp Bloc ([habit_scope.dart](../../app/lib/features/habit/presentation/providers/habit_scope.dart))

Bloc được tạo tại route, lấy từ DI (`getIt<HabitBloc>()`) và tự đóng khi route bị hủy. Màn con nhận lại cùng instance qua `BlocProvider.value`.

## Khi nào KHÔNG cần Bloc?

State **chỉ thuộc về UI và chỉ sống trong một widget**: animation, tab đang chọn, ô mật khẩu đang hiện hay ẩn. Những thứ này dùng `StatefulWidget` + `setState` là đúng. Ví dụ: `_showArchived` trong `HabitsView`, hay vòng quay trong `WheelView`.

**Quy tắc:** state có cần sống sót qua việc đóng và mở lại màn hình, hoặc được chia sẻ giữa nhiều widget, hoặc chạm tới dữ liệu? Có thì dùng Bloc. Không thì dùng `setState`.
