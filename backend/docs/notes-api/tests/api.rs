use axum::{
    Router,
    body::Body,
    http::{Request, StatusCode, header},
};
use http_body_util::BodyExt;
use notes_api::{AppState, app};
use serde_json::{Value, json};
use sqlx::PgPool;
use tower::ServiceExt; // cung cấp `oneshot`

fn test_app(pool: PgPool) -> Router {
    app(AppState {
        db: pool,
        jwt_secret: "secret-chi-dung-cho-test-secret-chi-dung".into(),
    })
}

async fn call(
    app: &Router,
    method: &str,
    uri: &str,
    token: Option<&str>,
    body: Option<Value>,
) -> (StatusCode, Value) {
    let mut req = Request::builder().method(method).uri(uri);
    if let Some(t) = token {
        req = req.header(header::AUTHORIZATION, format!("Bearer {t}"));
    }
    let body = match body {
        Some(b) => {
            req = req.header(header::CONTENT_TYPE, "application/json");
            Body::from(b.to_string())
        }
        None => Body::empty(),
    };
    let res = app.clone().oneshot(req.body(body).unwrap()).await.unwrap();
    let status = res.status();
    let bytes = res.into_body().collect().await.unwrap().to_bytes();
    let json = if bytes.is_empty() {
        Value::Null
    } else {
        serde_json::from_slice(&bytes).unwrap()
    };
    (status, json)
}

async fn register_and_login(app: &Router, email: &str) -> String {
    let creds = json!({ "email": email, "password": "mat-khau-dai-du" });
    let (status, _) = call(app, "POST", "/auth/register", None, Some(creds.clone())).await;
    assert_eq!(status, StatusCode::CREATED);
    let (status, body) = call(app, "POST", "/auth/login", None, Some(creds)).await;
    assert_eq!(status, StatusCode::OK);
    body["token"].as_str().unwrap().to_string()
}

#[sqlx::test]
async fn full_crud_flow(pool: PgPool) {
    let app = test_app(pool);
    let token = register_and_login(&app, "an@example.com").await;

    let (s, me) = call(&app, "GET", "/me", Some(&token), None).await;
    assert_eq!(s, StatusCode::OK);
    assert_eq!(me["email"], "an@example.com");
    assert!(me.get("password_hash").is_none());

    // Create
    let (s, note) = call(
        &app,
        "POST",
        "/notes",
        Some(&token),
        Some(json!({ "title": "Học Rust", "body": "tuần 1" })),
    )
    .await;
    assert_eq!(s, StatusCode::CREATED);
    let id = note["id"].as_str().unwrap().to_string();

    // Read
    let (s, got) = call(&app, "GET", &format!("/notes/{id}"), Some(&token), None).await;
    assert_eq!(s, StatusCode::OK);
    assert_eq!(got["title"], "Học Rust");

    // List
    let (s, list) = call(&app, "GET", "/notes", Some(&token), None).await;
    assert_eq!(s, StatusCode::OK);
    assert_eq!(list.as_array().unwrap().len(), 1);

    // Update
    let (s, upd) = call(
        &app,
        "PUT",
        &format!("/notes/{id}"),
        Some(&token),
        Some(json!({ "title": "Học Rust backend", "body": "tuần 2" })),
    )
    .await;
    assert_eq!(s, StatusCode::OK);
    assert_eq!(upd["title"], "Học Rust backend");

    // Delete
    let (s, _) = call(&app, "DELETE", &format!("/notes/{id}"), Some(&token), None).await;
    assert_eq!(s, StatusCode::NO_CONTENT);
    let (s, _) = call(&app, "GET", &format!("/notes/{id}"), Some(&token), None).await;
    assert_eq!(s, StatusCode::NOT_FOUND);
}

#[sqlx::test]
async fn auth_rules(pool: PgPool) {
    let app = test_app(pool);

    // Không có token -> 401
    let (s, _) = call(&app, "GET", "/notes", None, None).await;
    assert_eq!(s, StatusCode::UNAUTHORIZED);

    // Token giả -> 401
    let (s, _) = call(&app, "GET", "/notes", Some("khong.phai.jwt"), None).await;
    assert_eq!(s, StatusCode::UNAUTHORIZED);

    let token_a = register_and_login(&app, "a@example.com").await;
    let token_b = register_and_login(&app, "b@example.com").await;

    // Email trùng -> 409
    let dup = json!({ "email": "a@example.com", "password": "mat-khau-dai-du" });
    let (s, _) = call(&app, "POST", "/auth/register", None, Some(dup)).await;
    assert_eq!(s, StatusCode::CONFLICT);

    // Sai mật khẩu -> 401
    let bad = json!({ "email": "a@example.com", "password": "sai-mat-khau-roi" });
    let (s, _) = call(&app, "POST", "/auth/login", None, Some(bad)).await;
    assert_eq!(s, StatusCode::UNAUTHORIZED);

    // Mật khẩu ngắn -> 422
    let short = json!({ "email": "c@example.com", "password": "123" });
    let (s, _) = call(&app, "POST", "/auth/register", None, Some(short)).await;
    assert_eq!(s, StatusCode::UNPROCESSABLE_ENTITY);

    // B không đọc, sửa, xóa được ghi chú của A -> 404
    let (_, note) = call(
        &app,
        "POST",
        "/notes",
        Some(&token_a),
        Some(json!({ "title": "Của A" })),
    )
    .await;
    let uri = format!("/notes/{}", note["id"].as_str().unwrap());
    let (s, _) = call(&app, "GET", &uri, Some(&token_b), None).await;
    assert_eq!(s, StatusCode::NOT_FOUND);
    let (s, _) = call(
        &app,
        "PUT",
        &uri,
        Some(&token_b),
        Some(json!({ "title": "x" })),
    )
    .await;
    assert_eq!(s, StatusCode::NOT_FOUND);
    let (s, _) = call(&app, "DELETE", &uri, Some(&token_b), None).await;
    assert_eq!(s, StatusCode::NOT_FOUND);

    // Danh sách của B trống
    let (_, list) = call(&app, "GET", "/notes", Some(&token_b), None).await;
    assert!(list.as_array().unwrap().is_empty());
}
