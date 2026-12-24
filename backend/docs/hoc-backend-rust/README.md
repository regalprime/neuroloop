# Học Rust và backend dành cho dev Flutter

Bộ tài liệu này viết cho người **đã biết Dart/Flutter** nhưng **chưa biết gì về Rust và backend**. Mọi khái niệm mới đều được so với thứ bạn đã quen: Dart, bloc, get_it, repository, drift.

Đích đến: tự viết được API ghi chú trong [`backend/`](../../) bằng Rust, axum và PostgreSQL, rồi gọi nó từ app Flutter.

## Cách học được áp dụng ở đây

| Cách học | Bắt nguồn từ | Trong bộ này |
|---|---|---|
| Đọc từng khái niệm theo thứ tự | *The Rust Book* | Các bài 01 đến 19 |
| Xem ví dụ chạy được, sửa rồi xem điều gì xảy ra | *Rust by Example* | [`bai-tap/examples/`](bai-tap/examples/) |
| Sửa code cho test từ đỏ thành xanh | *Rustlings* | [`bai-tap/src/`](bai-tap/src/) |
| Tự hỏi, tự trả lời trước khi xem đáp án | Active recall | Mục "Tự kiểm tra" cuối bài |
| Làm một dự án thật | Project-based learning | [Bài 20](20-thuc-hanh-notes-crud.md) |

**Quy trình cho mỗi bài:** đọc → chạy ví dụ → *phá* ví dụ (sửa cho nó lỗi, đọc thông báo) → làm bài tập → trả lời "Tự kiểm tra" mà không nhìn lại bài.

Hãy **tự gõ code**, đừng copy. Với Rust, phần lớn việc học nằm ở lúc đọc lỗi của compiler.

## Mục lục

### Phần 0: Khởi động
- [ ] [00. Chuẩn bị môi trường](00-chuan-bi.md)
- [ ] [01. Backend là gì?](01-backend-la-gi.md)

### Phần 1: Rust
- [ ] [02. Rust cơ bản](02-rust-co-ban.md) · bài tập 01
- [ ] [03. Ownership và borrowing](03-ownership-borrowing.md) · bài tập 02 · **quan trọng nhất**
- [ ] [04. Struct, enum, match](04-struct-enum-match.md) · bài tập 03
- [ ] [05. Option, Result và xử lý lỗi](05-option-result-loi.md) · bài tập 04
- [ ] [06. Collection, closure, iterator](06-collection-iterator.md) · bài tập 05
- [ ] [07. Trait, generic, lifetime](07-trait-generic-lifetime.md) · bài tập 06
- [ ] [08. Module, crate, test](08-module-crate-test.md)
- [ ] [09. Async và Tokio](09-async-tokio.md) · bài tập 07

### Phần 2: Backend
- [ ] [10. HTTP, REST, JSON](10-http-rest-json.md)
- [ ] [11. Viết API bằng axum](11-axum.md)
- [ ] [12. SQL và PostgreSQL](12-sql-postgres.md)
- [ ] [13. Nối Rust với database bằng SQLx](13-sqlx.md)
- [ ] [14. Kiến trúc phân lớp](14-kien-truc-phan-lop.md)
- [ ] [15. Xác thực và bảo mật](15-xac-thuc-bao-mat.md)
- [ ] [16. Cấu hình, log, middleware](16-cau-hinh-log-middleware.md)
- [ ] [17. Kiểm thử backend](17-kiem-thu.md)
- [ ] [18. Đóng gói và triển khai](18-trien-khai.md)
- [ ] [19. Khái niệm nâng cao: đọc để biết tên](19-khai-niem-nang-cao.md)

### Phần 3: Thực hành
- [ ] [20. Dự án: viết tiếp notes-crud của bạn](20-thuc-hanh-notes-crud.md)
- [ ] [21. Gọi API từ Flutter](21-ket-noi-flutter.md)

### Tra cứu
- [22. Lỗi thường gặp](22-loi-thuong-gap.md)
- [23. Từ điển thuật ngữ](23-tu-dien-thuat-ngu.md)

> Tick `[x]` vào từng mục khi học xong để theo dõi tiến độ.

## Nên học theo thứ tự nào?

- **Muốn chắc:** 00 → 21 lần lượt.
- **Muốn thấy kết quả sớm:** 00, 01, 02, 03, 05, 10, 11. Lúc này bạn đã chạy được API trong RAM. Sau đó quay lại các bài bỏ qua.
- **Bí ở ownership:** bình thường, ai cũng vậy. Hiểu khoảng 70% thì đi tiếp, dùng nhiều sẽ thấm. Cứ `.clone()` khi kẹt rồi tối ưu sau.

## Ba bộ code, đừng nhầm

| Thư mục | Là gì | Khi nào dùng |
|---|---|---|
| [`bai-tap/`](bai-tap/) | Ví dụ và bài tập nhỏ | Trong lúc học |
| [`backend/src/`](../../src/) | Dự án của bạn, đang viết dở | Bài 20 |
| [`docs/notes-api/`](../notes-api/) | API mẫu hoàn chỉnh: clean architecture mỗi tầng một crate, tài khoản đầy đủ, gửi email, phân trang, client Dart | Đọc tham khảo từ bài 14 |

## Nguồn đọc thêm

- [The Rust Programming Language](https://doc.rust-lang.org/book/): sách chính thức, miễn phí
- [Rust by Example](https://doc.rust-lang.org/rust-by-example/)
- [Rustlings](https://github.com/rust-lang/rustlings): thêm nhiều bài tập nhỏ
- [Tài liệu axum](https://docs.rs/axum) và [các ví dụ của axum](https://github.com/tokio-rs/axum/tree/main/examples)
- [Tokio tutorial](https://tokio.rs/tokio/tutorial)
- [PostgreSQL tutorial](https://www.postgresql.org/docs/current/tutorial.html)
- [MDN về HTTP](https://developer.mozilla.org/en-US/docs/Web/HTTP)
