# NeuroLoop

## Build app

Chạy các lệnh trong thư mục `app/`.

### Dev

```bash
flutter build apk --flavor dev -t lib/main/main_dev.dart
```

### Prod

```bash
flutter build apk --flavor prod -t lib/main/main_prod.dart --release
```

> Muốn build App Bundle (đưa lên Google Play) thì thay `apk` bằng `appbundle`.
