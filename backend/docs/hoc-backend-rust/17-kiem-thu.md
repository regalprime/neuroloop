# 17. Kiểm thử backend

## 1. Ba mức test

| Mức | Kiểm tra gì | Tốc độ | Giống bên Flutter |
|---|---|---|---|
| Unit | Một hàm, ví dụ `NoteDraft::new` | Rất nhanh | Unit test |
| HTTP với repository giả | Route, JSON, mã trạng thái | Nhanh | Widget test với fake repository |
| Tích hợp với Postgres thật | SQL, ràng buộc | Chậm hơn | Integration test |

## 2. Unit test

```rust
#[test]
fn tieu_de_rong_thi_loi() {
    assert!(NoteDraft::new("   ", "").is_err());
}
```

Domain không dính tới mạng hay database nên test cực đơn giản. Đó là phần thưởng của việc phân lớp.

## 3. Test HTTP không cần mở cổng

Router của axum là một "service": đưa request vào, lấy response ra.

```rust
use tower::ServiceExt;   // cho phép gọi oneshot

let res = app
    .oneshot(Request::get("/health").body(Body::empty()).unwrap())
    .await
    .unwrap();
assert_eq!(res.status(), StatusCode::OK);
```

Ghép với `MemoryNoteRepository`, cả bộ test ở bài 20 chạy trong chưa tới một giây và **không cần Docker**.

## 4. Test với Postgres thật

Bản giả trong RAM không phát hiện được SQL sai. SQLx có sẵn công cụ:

```rust
#[sqlx::test]
async fn tao_ghi_chu(pool: PgPool) {
    // pool trỏ tới một database MỚI TINH, đã chạy migration
}
```

Mỗi test có database riêng nên chạy song song được mà không ảnh hưởng nhau, cũng không đụng dữ liệu thật. Cần `DATABASE_URL` và user có quyền tạo database.

Chạy thử với `notes-api` (Postgres phải đang chạy, thay mật khẩu của bạn). Từ thư mục `backend`:

```powershell
cd docs\notes-api
```

```powershell
$env:DATABASE_URL = 'postgres://postgres:MAT_KHAU@localhost:5432/notes'
```

```powershell
cargo test
```

## 5. Nên test những gì?

- [ ] Đường đúng: tạo → đọc → sửa → xóa
- [ ] Dữ liệu sai → 422
- [ ] Không tồn tại → 404
- [ ] Chưa đăng nhập → 401
- [ ] **Người B không đọc, sửa, xóa được dữ liệu của người A**
- [ ] Trùng → 409
- [ ] Giá trị biên: đúng 200 ký tự và 201 ký tự, tiếng Việt có dấu

Mỗi khi gặp bug: viết test tái hiện bug (đỏ) → sửa (xanh). Bug đó khó quay lại.

## 6. TDD, nếu bạn muốn thử

1. **Đỏ:** viết test cho hành vi chưa có.
2. **Xanh:** viết code ít nhất để test qua.
3. **Dọn:** sửa code cho đẹp, test vẫn xanh.

Bạn đã làm đúng vòng này với các file `bai_XX.rs`.

## Tự kiểm tra

<details><summary>1. Test với repository giả bỏ sót loại lỗi nào?</summary>
Lỗi trong câu SQL, ràng buộc database, khác biệt kiểu dữ liệu.
</details>
<details><summary>2. <code>oneshot</code> khác gì chạy server thật rồi gọi bằng curl?</summary>
Không qua mạng, không cần cổng: nhanh, ổn định, chạy song song được.
</details>

➡️ Tiếp theo: [18. Đóng gói và triển khai](18-trien-khai.md)
