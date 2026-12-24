# Giai đoạn 1: biên dịch
FROM rust:1-slim-trixie AS build
WORKDIR /app
COPY . .
RUN cargo build --release --locked --bin api --bin worker

# Giai đoạn 2: chỉ giữ file chạy, image nhỏ và ít rủi ro hơn
FROM debian:trixie-slim
RUN useradd --no-create-home app
COPY --from=build /app/target/release/api /app/target/release/worker /usr/local/bin/
USER app
ENV HOST=0.0.0.0
EXPOSE 3000
# Một image dùng cho cả hai tiến trình. Chạy worker thì đổi lệnh thành "worker".
CMD ["api"]
