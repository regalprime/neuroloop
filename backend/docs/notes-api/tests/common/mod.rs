//! Đồ dùng chung cho test API: gọi thẳng vào router, không cần mở cổng mạng.

use axum::{
    Router,
    body::Body,
    http::{HeaderMap, Request, StatusCode, header},
};
use http_body_util::BodyExt;
use notes_api::bootstrap::build_app;
use serde_json::{Value, json};
use sqlx::PgPool;
use tower::ServiceExt; // cung cấp `oneshot`

pub struct TestApp {
    router: Router,
}

pub struct TestResponse {
    pub status: StatusCode,
    pub headers: HeaderMap,
    pub json: Value,
}

impl TestApp {
    pub fn new(pool: PgPool) -> Self {
        let router = build_app(pool, "secret-chi-dung-cho-test-secret-chi-dung").unwrap();
        Self { router }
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

    /// Đăng ký, đăng nhập rồi trả về token.
    pub async fn sign_up(&self, email: &str) -> String {
        let body = json!({ "email": email, "password": "mat-khau-dai-du" });
        let registered = self
            .send("POST", "/api/v1/auth/register", None, Some(body.clone()))
            .await;
        assert_eq!(registered.status, StatusCode::CREATED);

        let login = self
            .send("POST", "/api/v1/auth/login", None, Some(body))
            .await;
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
