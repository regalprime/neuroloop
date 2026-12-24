use axum::http::{StatusCode, header};
use serde_json::json;
use sqlx::PgPool;

use crate::helpers::TestApp;

#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
async fn every_private_route_requires_login(pool: PgPool) {
    let app = TestApp::new(pool);
    let id = "/api/v1/notes/00000000-0000-0000-0000-000000000000";
    for (method, path) in [
        ("GET", "/api/v1/me"),
        ("GET", "/api/v1/notes"),
        ("POST", "/api/v1/notes"),
        ("GET", id),
        ("PATCH", id),
        ("DELETE", id),
        ("GET", "/api/v1/admin/users"),
        (
            "PATCH",
            "/api/v1/admin/users/00000000-0000-0000-0000-000000000000/role",
        ),
    ] {
        for token in [None, Some("khong.phai.jwt")] {
            let response = app.send(method, path, token, None).await;
            assert_eq!(response.status, StatusCode::UNAUTHORIZED, "{method} {path}");
            assert_eq!(response.json["code"], "unauthenticated");
            assert_eq!(response.headers[header::WWW_AUTHENTICATE], "Bearer");
        }
    }
}

#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
async fn invalid_input_returns_a_json_error(pool: PgPool) {
    let app = TestApp::new(pool);
    let token = app.sign_up("an@example.com").await;
    let note = app.create_note(&token, "a", "").await;
    let notes = "/api/v1/notes";
    let too_large = format!(r#"{{"title":"a","body":"{}"}}"#, "a".repeat(300 * 1024));

    for (method, path, body, status, code) in [
        (
            "POST",
            notes,
            Some(r#"{"title":"  "}"#),
            422,
            "validation_failed",
        ),
        ("POST", notes, Some("{hong"), 400, "invalid_request"),
        ("POST", notes, Some("{}"), 422, "invalid_request"),
        ("POST", notes, None, 415, "invalid_request"),
        (
            "POST",
            notes,
            Some(too_large.as_str()),
            413,
            "invalid_request",
        ),
        ("PATCH", note.as_str(), Some("{}"), 422, "validation_failed"),
        ("GET", "/api/v1/notes/abc", None, 400, "invalid_request"),
        (
            "GET",
            "/api/v1/notes?limit=0",
            None,
            422,
            "validation_failed",
        ),
        (
            "GET",
            "/api/v1/notes?limit=abc",
            None,
            400,
            "invalid_request",
        ),
        (
            "GET",
            "/api/v1/notes?cursor=x",
            None,
            422,
            "validation_failed",
        ),
        ("PUT", notes, None, 405, "method_not_allowed"),
        ("GET", "/khong-co", None, 404, "route_not_found"),
        ("GET", "/api/v1/khong-co", None, 404, "route_not_found"),
    ] {
        let response = app
            .send_raw(method, path, Some(&token), body.map(str::to_owned))
            .await;
        assert_eq!(response.status.as_u16(), status, "{method} {path}");
        assert_eq!(response.json["code"], code, "{method} {path}");
        assert!(response.json["message"].is_string());
    }
}

#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
async fn database_failure_is_hidden_from_client(pool: PgPool) {
    let app = TestApp::new(pool.clone());
    let token = app.sign_up("an@example.com").await;
    pool.close().await;

    let response = app.send("GET", "/api/v1/notes", Some(&token), None).await;
    assert_eq!(response.status, StatusCode::INTERNAL_SERVER_ERROR);
    assert_eq!(
        response.json,
        json!({ "code": "internal", "message": "lỗi hệ thống" })
    );
}
