# Giai đoạn 1: biên dịch
FROM rust:1-slim-trixie AS build
WORKDIR /app
COPY . .
RUN cargo build --release --locked

# Giai đoạn 2: chỉ giữ file chạy, image nhỏ và ít rủi ro hơn
FROM debian:trixie-slim
RUN useradd --no-create-home app
COPY --from=build /app/target/release/notes-api /usr/local/bin/notes-api
USER app
ENV HOST=0.0.0.0
EXPOSE 3000
CMD ["notes-api"]
