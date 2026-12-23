# 23. Từ điển thuật ngữ

## Rust

| Thuật ngữ | Nghĩa ngắn gọn | Bài |
|---|---|---|
| Arc | Con trỏ cho nhiều chủ, dùng được giữa các thread | 09 |
| Borrow | Mượn giá trị bằng `&` hoặc `&mut` | 03 |
| Box | Con trỏ một chủ, đặt giá trị trên heap | 07 |
| Cargo | Công cụ quản lý project và thư viện | 00 |
| Closure | Hàm vô danh `\|x\| x + 1` | 06 |
| Crate | Một gói code, như package trên pub.dev | 08 |
| Derive | Nhờ compiler viết sẵn code cho trait | 04 |
| dyn Trait | Chọn hàm lúc chạy, giống dùng kiểu abstract class | 07 |
| Future | Việc chưa xong; chỉ chạy khi `.await` | 09 |
| Lifetime | Phạm vi một tham chiếu còn hợp lệ | 07 |
| Macro | Code sinh ra code, gọi bằng `!` | 02 |
| Match | Rẽ nhánh theo mẫu, phải xử lý đủ | 04 |
| Move | Chuyển quyền sở hữu | 03 |
| Mutex | Khóa để mỗi lúc chỉ một nơi dùng dữ liệu | 09 |
| Option | Có (`Some`) hoặc không (`None`) | 05 |
| Ownership | Mỗi giá trị có đúng một chủ | 03 |
| Panic | Lỗi không cứu được, dừng luồng đang chạy | 05 |
| Result | Thành công (`Ok`) hoặc lỗi (`Err`) | 05 |
| Send / Sync | An toàn khi chuyển / chia sẻ giữa các thread | 07 |
| Shadowing | Khai báo lại biến cùng tên | 02 |
| Slice | Mượn một đoạn của mảng hoặc chuỗi: `&[T]`, `&str` | 03 |
| Tokio | Runtime chạy code async | 09 |
| Trait | Hợp đồng hành vi, giống abstract class | 07 |

## Backend

| Thuật ngữ | Nghĩa ngắn gọn | Bài |
|---|---|---|
| ACID | Bốn đảm bảo của transaction | 12 |
| API | Tập các lời gọi mà server cho phép | 01 |
| Authentication | Xác định bạn là ai | 15 |
| Authorization | Xác định bạn được làm gì | 15 |
| CI/CD | Tự động test và deploy | 18 |
| Connection pool | Nhóm kết nối database dùng lại | 13 |
| Container / Image | Chương trình đóng gói đang chạy / bản đóng gói | 18 |
| CORS | Luật của trình duyệt về gọi khác tên miền | 15 |
| CRUD | Tạo, đọc, sửa, xóa | 11 |
| DTO | Kiểu dữ liệu chỉ để gửi/nhận | 14 |
| Endpoint | Một cặp method + đường dẫn | 10 |
| Extractor | Cách axum lấy dữ liệu từ request | 11 |
| Foreign key | Cột trỏ tới dòng ở bảng khác | 12 |
| Handler | Hàm xử lý một endpoint | 11 |
| Hash | Băm một chiều, không giải ngược | 15 |
| Idempotent | Gọi nhiều lần, kết quả như một lần | 10 |
| IDOR | Lỗi cho xem dữ liệu người khác chỉ bằng id | 15 |
| Index | "Mục lục" giúp tìm nhanh trong bảng | 12 |
| JWT | Token có chữ ký, ai cũng đọc được nội dung | 15 |
| Middleware / Layer | Code bọc quanh mọi handler | 16 |
| Migration | File thay đổi cấu trúc database theo thứ tự | 12 |
| N+1 | Một truy vấn kéo theo N truy vấn thừa | 12 |
| ORM | Thư viện đổi bảng thành object, che SQL | 13 |
| Payload | Phần dữ liệu chính được gửi đi | 10 |
| Port | Số giúp phân biệt chương trình mạng trên một máy | 01 |
| Repository | Lớp che cách lưu trữ dữ liệu | 14 |
| Reverse proxy | Server đứng trước, lo HTTPS rồi chuyển tiếp | 18 |
| SQL injection | Chèn SQL độc hại qua dữ liệu nhập | 13 |
| Stateless | Server không giữ dữ liệu riêng giữa các request | 01 |
| Transaction | Nhóm câu lệnh: cùng thành công hoặc cùng hủy | 12 |
| TTL | Thời gian sống của cache hoặc token | 19 |
