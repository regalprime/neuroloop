# 18. Đóng gói và triển khai

> Đọc để hiểu bức tranh chung. Làm thật sau khi xong bài 20.

## 1. Bản release

```powershell
cargo build --release
```

File chạy nằm ở `target/release/notes-crud.exe`. Bản release nhanh hơn debug rất nhiều, nên đừng đo tốc độ bằng bản debug.

## 2. Docker

**Image** là gói chứa chương trình và mọi thứ nó cần. **Container** là một image đang chạy. Lợi ích: chạy trên máy bạn thế nào thì trên server y như vậy.

Bạn đã dùng Docker để chạy Postgres. Giờ đóng gói chính server của mình. Tạo `backend/Dockerfile`:

```dockerfile
# Giai đoạn 1: biên dịch (image to, có đủ công cụ Rust)
FROM rust:1-slim-trixie AS build
WORKDIR /app
COPY . .
RUN cargo build --release --locked

# Giai đoạn 2: chỉ giữ lại file chạy (image nhỏ)
FROM debian:trixie-slim
RUN useradd --no-create-home app
COPY --from=build /app/target/release/notes-crud /usr/local/bin/notes-crud
USER app
ENV HOST=0.0.0.0
EXPOSE 3000
CMD ["notes-crud"]
```

và `backend/.dockerignore`:

```text
target
.env
.git
docs
```

Hai giai đoạn (multi-stage): giai đoạn đầu có trình biên dịch, giai đoạn sau chỉ chép file chạy, nên image cuối nhỏ hơn nhiều.

```powershell
docker build -t notes-crud .
```

Chạy, thay mật khẩu của bạn:

```powershell
docker run --rm -p 3000:3000 -e DATABASE_URL=postgres://postgres:MAT_KHAU@host.docker.internal:5432/notes notes-crud
```

Hai lỗi kinh điển:

- **`localhost` bên trong container là chính container đó.** Muốn gọi Postgres trên máy bạn thì dùng `host.docker.internal`.
- **Phải lắng nghe `0.0.0.0`**, không phải `127.0.0.1`. Vì vậy Dockerfile đặt `HOST=0.0.0.0`.

## 3. Đưa lên internet

| Lựa chọn | Ưu | Nhược |
|---|---|---|
| Nền tảng quản lý sẵn (Fly.io, Render, Railway...) | Đẩy Docker image lên là chạy, có HTTPS | Tốn phí theo mức dùng |
| Thuê VPS | Rẻ, toàn quyền | Tự lo cập nhật, bảo mật, sao lưu |

Người mới nên bắt đầu với nền tảng quản lý sẵn cùng một dịch vụ Postgres được quản lý.

> Nhiều dịch vụ Postgres bắt buộc kết nối TLS. `Cargo.toml` hiện chưa bật TLS cho SQLx, khi đó hãy thêm feature `tls-rustls` vào `sqlx`.

## 4. HTTPS và reverse proxy

Server Rust thường nằm **sau** một reverse proxy (Caddy, Nginx, hoặc proxy của nền tảng). Proxy lo chứng chỉ HTTPS rồi chuyển request vào trong. Nhờ vậy code Rust chỉ cần nói HTTP.

## 5. CI/CD

- **CI:** mỗi lần push, máy chủ tự chạy `cargo fmt --check`, `cargo clippy`, `cargo test`.
- **CD:** test xanh thì tự build image và deploy.

## 6. Danh sách kiểm tra trước khi chạy thật

- [ ] `JWT_SECRET` và mật khẩu database là giá trị ngẫu nhiên, khác bản dev
- [ ] Cổng 5432 của Postgres **không** mở ra internet
- [ ] Có HTTPS
- [ ] Có `/health` để nền tảng biết server còn sống
- [ ] Database có sao lưu tự động, và **đã thử khôi phục**
- [ ] Xem được log
- [ ] Migration tương thích với bản server cũ đang chạy

## Tự kiểm tra

<details><summary>1. Server trong container không gọi được từ ngoài, dù đã <code>-p 3000:3000</code>. Nghi gì đầu tiên?</summary>
Server đang bind <code>127.0.0.1</code>. Đổi thành <code>0.0.0.0</code>.
</details>
<details><summary>2. Vì sao Dockerfile có hai <code>FROM</code>?</summary>
Để image cuối không chứa trình biên dịch và mã nguồn: nhỏ hơn và ít rủi ro hơn.
</details>

➡️ Tiếp theo: [19. Khái niệm nâng cao](19-khai-niem-nang-cao.md)
