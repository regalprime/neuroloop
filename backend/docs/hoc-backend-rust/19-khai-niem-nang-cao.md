# 19. Khái niệm nâng cao: đọc để biết tên

> Bạn **chưa cần làm** những thứ này. Mục tiêu là khi nghe tới thì hiểu nó giải quyết vấn đề gì. Thêm quá sớm chỉ làm dự án phức tạp.

## 1. Cache
**Vấn đề:** một truy vấn nặng bị gọi đi gọi lại.
**Giải pháp:** lưu tạm kết quả trong RAM hoặc Redis, kèm thời hạn (TTL).
**Cái giá:** dữ liệu có thể cũ. Khó nhất là biết khi nào phải xóa cache.
**Trước khi dùng:** kiểm tra xem đã có index chưa.

## 2. Hàng đợi (message queue)
**Vấn đề:** gửi email mất 3 giây, người dùng phải chờ.
**Giải pháp:** ghi việc vào hàng đợi, trả lời ngay, một *worker* làm sau.
**Công cụ:** RabbitMQ, Kafka, Redis, hoặc đơn giản là một bảng trong Postgres.
**Lưu ý:** việc có thể bị chạy hai lần, nên cần idempotent.

## 3. Rate limiting
Giới hạn số request theo user hoặc IP, vượt thì trả `429`. Chống dò mật khẩu và lạm dụng.

## 4. Idempotency key
App gửi kèm một ID duy nhất với mỗi `POST`. Server thấy ID đã xử lý thì trả lại kết quả cũ thay vì tạo thêm. Rất cần cho thanh toán và app mobile mạng yếu.

## 5. Mở rộng (scaling)
- **Dọc:** máy mạnh hơn. Đơn giản, có giới hạn.
- **Ngang:** nhiều máy, có *load balancer* chia request. Đòi hỏi server stateless (bài 01).

Một server Rust và một Postgres phục vụ được rất nhiều người dùng. Đa số ứng dụng không cần gì hơn trong thời gian dài.

## 6. Monolith và microservices
**Monolith:** một chương trình làm tất cả. **Microservices:** nhiều chương trình nhỏ gọi nhau qua mạng. Microservices giải quyết vấn đề của **nhiều đội**, đổi lại độ phức tạp tăng mạnh. Làm một mình thì chọn monolith.

## 7. Realtime
| Cách | Hướng | Dùng khi |
|---|---|---|
| Polling | App hỏi định kỳ | Đơn giản, không cần nhanh |
| SSE | Server → app | Thông báo, tiến độ |
| WebSocket | Hai chiều | Chat, cộng tác |
| Push (FCM/APNs) | Server → máy | App đang đóng |

axum có sẵn SSE và WebSocket.

## 8. Đồng bộ offline
App của bạn đang lưu cục bộ bằng drift, nên đây là chủ đề sẽ gặp. Các ý chính:
- ID do **client** sinh bằng UUID để tạo được khi mất mạng.
- Mỗi dòng có `updated_at`; xóa bằng cách đánh dấu `deleted_at` (soft delete) để máy khác biết mà xóa theo.
- App hỏi "có gì thay đổi từ mốc X".
- Xung đột: đơn giản nhất là bản ghi sau cùng thắng (*last write wins*), chấp nhận mất một bên.

## 9. Observability
- **Log:** chuyện gì đã xảy ra.
- **Metrics:** con số theo thời gian (request/giây, tỉ lệ lỗi). Công cụ: Prometheus, Grafana.
- **Trace:** một request đi qua những đâu, chậm ở đâu. Công cụ: OpenTelemetry.

## 10. Các kiểu API khác
| Kiểu | Đặc điểm |
|---|---|
| REST | Phổ biến, dễ gọi thử. Bộ này dùng nó |
| GraphQL | Client tự chọn field cần lấy |
| gRPC | Nhị phân, nhanh, có schema chặt; hay dùng giữa các server |

**OpenAPI** (Swagger) là file mô tả REST API, từ đó sinh được tài liệu và code client Dart.

## 11. Loại database khác
- **Postgres:** mặc định tốt cho gần như mọi thứ.
- **Redis:** RAM, cực nhanh, cho cache và bộ đếm.
- **MongoDB:** lưu tài liệu dạng JSON. Postgres cũng có kiểu `JSONB` cho nhu cầu này.
- **Object storage (S3):** ảnh, video, PDF. **Đừng** lưu file lớn trong database.

## Khi nào mới thêm?

Khi bạn **đo được** vấn đề, không phải khi đoán là sẽ có. Thứ tự nên thử: thêm index → sửa câu truy vấn → tăng máy → cache → những thứ còn lại.

➡️ Tiếp theo: [20. Dự án thực hành](20-thuc-hanh-notes-crud.md)
