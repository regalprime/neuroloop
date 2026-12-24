//! Đồ dùng chung cho test API: gọi thẳng vào router, không cần mở cổng mạng.

use api::build_app;
use axum::{
    Router,
    body::Body,
    http::{HeaderMap, Request, StatusCode, header},
};
use http_body_util::BodyExt;
use serde_json::{Value, json};
use sqlx::PgPool;
use tower::ServiceExt; // cung cấp `oneshot`

pub const PASSWORD: &str = "mat-khau-dai-du";

pub struct TestApp {
    router: Router,
    pub pool: PgPool,
}

pub struct TestResponse {
    pub status: StatusCode,
    pub headers: HeaderMap,
    pub json: Value,
}

impl TestApp {
    pub fn new(pool: PgPool) -> Self {
        let router = build_app(
            pool.clone(),
            "secret-chi-dung-cho-test-secret-chi-dung",
            "https://app.test",
        )
        .unwrap();
        Self { router, pool }
    }

    pub async fn send(
        &self,
        method: &str,
        path: &str,
        token: Option<&str>,
        body: Option<Value>,
    ) -> TestResponse {
        self.send_raw(method, path, token, body.map(|b| b.to_string()))
            .await
    }

    pub async fn send_raw(
        &self,
        method: &str,
        path: &str,
        token: Option<&str>,
        body: Option<String>,
    ) -> TestResponse {
        let mut request = Request::builder().method(method).uri(path);
        if let Some(token) = token {
            request = request.header(header::AUTHORIZATION, format!("Bearer {token}"));
        }
        if body.is_some() {
            request = request.header(header::CONTENT_TYPE, "application/json");
        }
        let request = request
            .body(body.map_or(Body::empty(), Body::from))
            .unwrap();
        let response = self.router.clone().oneshot(request).await.unwrap();

        let (parts, body) = response.into_parts();
        let bytes = body.collect().await.unwrap().to_bytes();
        let json = if bytes.is_empty() {
            Value::Null
        } else {
            // Mọi response có nội dung, kể cả lỗi, đều phải là JSON.
            serde_json::from_slice(&bytes).expect("response phải là JSON")
        };
        TestResponse {
            status: parts.status,
            headers: parts.headers,
            json,
        }
    }

    pub async fn post(&self, path: &str, body: Value) -> TestResponse {
        self.send("POST", path, None, Some(body)).await
    }

    pub async fn register(&self, email: &str, password: &str) {
        let body = json!({ "email": email, "password": password });
        let response = self.post("/api/v1/auth/register", body).await;
        assert_eq!(response.status, StatusCode::ACCEPTED);
    }

    pub async fn login(&self, email: &str, password: &str) -> TestResponse {
        let body = json!({ "email": email, "password": password });
        self.post("/api/v1/auth/login", body).await
    }

    /// Đọc mã trong email mới nhất gửi tới địa chỉ này, như người dùng mở hộp thư.
    pub async fn token_from_email(&self, email: &str, link: &str) -> String {
        let bodies: Vec<String> =
            sqlx::query_scalar("SELECT body FROM email_outbox WHERE recipient = $1 AND body LIKE $2 ORDER BY next_attempt_at DESC")
                .bind(email)
                .bind(format!("%/{link}?token=%"))
                .fetch_all(&self.pool)
                .await
                .unwrap();
        let (_, rest) = bodies[0].split_once("?token=").unwrap();
        rest.split_whitespace().next().unwrap().to_owned()
    }

    pub async fn verify_email(&self, token: &str) -> TestResponse {
        self.post("/api/v1/auth/verify-email", json!({ "token": token }))
            .await
    }

    /// Đăng ký, xác nhận email, đăng nhập rồi trả về access token.
    pub async fn sign_up(&self, email: &str) -> String {
        self.register(email, PASSWORD).await;
        let token = self.token_from_email(email, "verify-email").await;
        assert_eq!(
            self.verify_email(&token).await.status,
            StatusCode::NO_CONTENT
        );
        let login = self.login(email, PASSWORD).await;
        assert_eq!(login.status, StatusCode::OK);
        login.json["access_token"].as_str().unwrap().to_owned()
    }

    /// Tạo ghi chú rồi trả về đường dẫn của nó.
    pub async fn create_note(&self, token: &str, title: &str, body: &str) -> String {
        let created = self
            .send(
                "POST",
                "/api/v1/notes",
                Some(token),
                Some(json!({ "title": title, "body": body })),
            )
            .await;
        assert_eq!(created.status, StatusCode::CREATED);
        format!("/api/v1/notes/{}", created.json["id"].as_str().unwrap())
    }
}

pub fn titles(page: &Value) -> Vec<&str> {
    page["items"]
        .as_array()
        .unwrap()
        .iter()
        .map(|note| note["title"].as_str().unwrap())
        .collect()
}
