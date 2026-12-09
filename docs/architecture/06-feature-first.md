# 06 · Feature-first

## Hai cách tổ chức thư mục

**Layer-first** (theo loại file):

```
lib/
├── blocs/       habit_bloc, books_bloc, alarm_bloc, ...
├── models/      habit_model, book_model, ...
├── repositories/
├── screens/
└── widgets/
```

**Feature-first** (theo tính năng), cách NeuroLoop đang dùng:

```
lib/
├── core/                 ← dùng chung: theme, design system, DI, router
└── features/
    ├── habit/            ← mọi thứ về habit
    │   ├── domain/
    │   ├── data/
    │   └── presentation/
    ├── reader/
    ├── dashboard/
    ├── mini_game/
    └── settings/
```

## Tại sao doanh nghiệp lớn chọn feature-first?

### 1. Ownership rõ ràng

Ở công ty lớn, mỗi team sở hữu một tính năng. Với feature-first, team Habit sở hữu `features/habit/**`. Có thể gắn `CODEOWNERS` theo thư mục để PR tự động yêu cầu đúng người review.

Với layer-first, team Habit phải sửa ở 5 thư mục khác nhau, trộn lẫn với code của 10 team khác.

### 2. Thay đổi cục bộ

Một tính năng mới chạm vào **một thư mục**. PR nhỏ gọn, ít conflict, dễ review, dễ revert.

### 3. Xóa tính năng dễ dàng

Tắt hoặc gỡ một tính năng = xóa một thư mục và vài dòng đăng ký trong router và DI. Với layer-first, bạn phải đi săn file ở khắp nơi và dễ để lại code chết.

### 4. Mở đường cho modularization

Khi app đủ lớn, mỗi `features/x` có thể tách thành **package Dart riêng** (`packages/feature_habit`). Khi đó build song song được, ranh giới phụ thuộc được ép bằng `pubspec`, và mỗi team có thể có nhịp release riêng.

Feature-first là bước đệm tự nhiên. Layer-first gần như phải viết lại từ đầu để làm được điều này.

### 5. Dễ điều hướng cho người mới

"Code của màn Habit ở đâu?" Câu trả lời là `features/habit`, không cần thêm giải thích.

## Quy tắc ranh giới

| Được phép | Không được phép |
|-----------|-----------------|
| `features/x → core/*` | `core/* → features/x` (ngoại lệ duy nhất là `core/di` và `core/router`, vì đây là nơi lắp ráp các feature) |
| `features/x` dùng design system | `features/a` import trực tiếp `features/b/data/...` |

Nếu hai feature cần chia sẻ thứ gì đó, đưa thứ đó **xuống `core/`** hoặc giao tiếp qua interface trong `domain`.

## Bên trong một feature

```
features/habit/
├── domain/
│   ├── entities/habit.dart
│   └── repositories/habit_repository.dart     (interface)
├── data/
│   ├── datasources/habit_local_data_source.dart
│   ├── models/habit_model.dart
│   └── repositories/habit_repository_impl.dart
└── presentation/
    ├── bloc/            habit_bloc / event / state
    ├── providers/       habit_scope.dart (BlocProvider)
    ├── pages/           habits_view, habit_detail_view, habit_editor_view
    └── widgets/         habit_card, habit_heatmap, habit_style
```

Mỗi feature có cùng hình dạng, nên khi đã đọc một feature thì đọc được mọi feature.

## Kiểm tra trước khi tạo feature mới

- [ ] Tạo `features/<tên>/{domain,data,presentation}`
- [ ] Đăng ký dependency trong `core/di/injection.dart` bằng một hàm `configure<Tên>Module()`
- [ ] Thêm route trong `core/router/app_router.dart` và `app_routes.dart`
- [ ] Chuỗi hiển thị nằm trong `l10n/app_en.arb` và `app_vi.arb`
- [ ] UI chỉ dùng design system và token
