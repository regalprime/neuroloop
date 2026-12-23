//! Test từ ngoài vào với Postgres thật. `#[sqlx::test]` tạo cho mỗi test một database mới,
//! chạy migration rồi tự dọn, nên không đụng tới dữ liệu của bạn.

mod common;

use axum::http::{StatusCode, header};
use common::{TestApp, titles};
use serde_json::json;
use sqlx::PgPool;

#[sqlx::test]
async fn note_lifecycle(pool: PgPool) {
    let app = TestApp::new(pool);
    let token = app.sign_up("an@example.com").await;
    let token = Some(token.as_str());

    let created = app
        .send(
            "POST",
            "/api/v1/notes",
            token,
            Some(json!({ "title": "  Học Rust ", "body": "tuần 1" })),
        )
        .await;
    assert_eq!(created.status, StatusCode::CREATED);
    assert_eq!(created.json["title"], "Học Rust");
    let path = created.headers[header::LOCATION].to_str().unwrap();

    let found = app.send("GET", path, token, None).await;
    assert_eq!(found.status, StatusCode::OK);
    assert_eq!(found.json, created.json);

    // Chỉ gửi title thì body phải còn nguyên.
    let updated = app
        .send("PATCH", path, token, Some(json!({ "title": "Học axum" })))
        .await;
    assert_eq!(updated.status, StatusCode::OK);
    assert_eq!(updated.json["title"], "Học axum");
    assert_eq!(updated.json["body"], "tuần 1");
    assert_ne!(updated.json["updated_at"], created.json["updated_at"]);

    let cleared = app
        .send("PATCH", path, token, Some(json!({ "body": "" })))
        .await;
    assert_eq!(cleared.json["title"], "Học axum");
    assert_eq!(cleared.json["body"], "");

    let deleted = app.send("DELETE", path, token, None).await;
    assert_eq!(deleted.status, StatusCode::NO_CONTENT);
    for method in ["GET", "DELETE"] {
        let gone = app.send(method, path, token, None).await;
        assert_eq!(gone.status, StatusCode::NOT_FOUND);
        assert_eq!(gone.json["code"], "note_not_found");
    }
}

#[sqlx::test]
async fn list_pages_through_all_notes(pool: PgPool) {
    let app = TestApp::new(pool.clone());
    let token = app.sign_up("an@example.com").await;
    for i in 1..=5 {
        app.create_note(&token, &format!("n{i}"), "").await;
    }
    // Trường hợp khó: mọi ghi chú có cùng thời điểm tạo, chỉ còn id để phân biệt.
    sqlx::query("UPDATE notes SET created_at = '2026-01-01T00:00:00.123456Z'")
        .execute(&pool)
        .await
        .unwrap();

    let mut seen = Vec::new();
    let mut path = "/api/v1/notes?limit=2".to_owned();
    loop {
        let page = app.send("GET", &path, Some(&token), None).await;
        assert_eq!(page.status, StatusCode::OK);
        seen.extend(titles(&page.json).into_iter().map(str::to_owned));
        assert!(seen.len() <= 5, "trang bị lặp");
        match page.json["next_cursor"].as_str() {
            Some(cursor) => path = format!("/api/v1/notes?limit=2&cursor={cursor}"),
            None => break,
        }
    }
    seen.sort();
    assert_eq!(seen, ["n1", "n2", "n3", "n4", "n5"]);
}

#[sqlx::test]
async fn list_is_newest_first_and_stable_when_notes_are_added(pool: PgPool) {
    let app = TestApp::new(pool);
    let token = app.sign_up("an@example.com").await;
    for title in ["a", "b", "c"] {
        app.create_note(&token, title, "").await;
    }
    let first = app
        .send("GET", "/api/v1/notes?limit=2", Some(&token), None)
        .await;
    assert_eq!(titles(&first.json), ["c", "b"]);

    // Có ghi chú mới giữa hai lần tải: phân trang bằng offset sẽ trả lại "b" lần nữa.
    app.create_note(&token, "d", "").await;
    let cursor = first.json["next_cursor"].as_str().unwrap();
    let second = app
        .send(
            "GET",
            &format!("/api/v1/notes?limit=2&cursor={cursor}"),
            Some(&token),
            None,
        )
        .await;
    assert_eq!(titles(&second.json), ["a"]);
    assert!(second.json["next_cursor"].is_null());
}

#[sqlx::test]
async fn search_matches_title_and_body(pool: PgPool) {
    let app = TestApp::new(pool);
    let token = app.sign_up("an@example.com").await;
    app.create_note(&token, "Học RUST", "").await;
    app.create_note(&token, "Đi chợ", "mua 100% cà phê").await;

    for (query, expected) in [
        ("rust", vec!["Học RUST"]),
        ("c%C3%A0%20ph%C3%AA", vec!["Đi chợ"]), // "cà phê"
        ("%25", vec!["Đi chợ"]),                // dấu % chỉ là ký tự thường
        ("_", vec![]),
        ("", vec!["Đi chợ", "Học RUST"]),
    ] {
        let page = app
            .send(
                "GET",
                &format!("/api/v1/notes?q={query}"),
                Some(&token),
                None,
            )
            .await;
        assert_eq!(titles(&page.json), expected, "q={query}");
    }
}

#[sqlx::test]
async fn users_cannot_touch_each_others_notes(pool: PgPool) {
    let app = TestApp::new(pool);
    let alice = app.sign_up("a@example.com").await;
    let bob = app.sign_up("b@example.com").await;
    let path = app.create_note(&alice, "Của A", "").await;

    // 404 chứ không phải 403, để B không biết ghi chú này có tồn tại.
    let hack = Some(json!({ "title": "hack" }));
    for (method, body) in [("GET", None), ("PATCH", hack), ("DELETE", None)] {
        let response = app.send(method, &path, Some(&bob), body).await;
        assert_eq!(response.status, StatusCode::NOT_FOUND, "{method}");
    }
    let list = app.send("GET", "/api/v1/notes", Some(&bob), None).await;
    assert!(titles(&list.json).is_empty());

    let intact = app.send("GET", &path, Some(&alice), None).await;
    assert_eq!(intact.json["title"], "Của A");
}

#[sqlx::test]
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
    ] {
        for token in [None, Some("khong.phai.jwt")] {
            let response = app.send(method, path, token, None).await;
            assert_eq!(response.status, StatusCode::UNAUTHORIZED, "{method} {path}");
            assert_eq!(response.json["code"], "unauthorized");
            assert_eq!(response.headers[header::WWW_AUTHENTICATE], "Bearer");
        }
    }
}

#[sqlx::test]
async fn register_and_login_rules(pool: PgPool) {
    let app = TestApp::new(pool);
    let token = app.sign_up("an@example.com").await;

    let me = app.send("GET", "/api/v1/me", Some(&token), None).await;
    assert_eq!(me.json["email"], "an@example.com");
    assert!(me.json.get("password_hash").is_none());

    // Khác chữ hoa vẫn là cùng một email.
    let duplicate = json!({ "email": "AN@example.com", "password": "mat-khau-dai-du" });
    let response = app
        .send("POST", "/api/v1/auth/register", None, Some(duplicate))
        .await;
    assert_eq!(response.status, StatusCode::CONFLICT);
    assert_eq!(response.json["code"], "email_taken");

    for (email, password, field) in [
        ("khong-phai-email", "mat-khau-dai-du", "email"),
        ("b@example.com", "ngan", "password"),
    ] {
        let body = json!({ "email": email, "password": password });
        let response = app
            .send("POST", "/api/v1/auth/register", None, Some(body))
            .await;
        assert_eq!(response.status, StatusCode::UNPROCESSABLE_ENTITY);
        assert_eq!(response.json["field"], field);
    }

    // Sai mật khẩu và sai email phải trả về y hệt nhau.
    let mut answers = Vec::new();
    for email in ["an@example.com", "khong-ton-tai@example.com"] {
        let body = json!({ "email": email, "password": "sai-mat-khau" });
        let response = app
            .send("POST", "/api/v1/auth/login", None, Some(body))
            .await;
        assert_eq!(response.status, StatusCode::UNAUTHORIZED);
        answers.push(response.json);
    }
    assert_eq!(answers[0], answers[1]);
    assert_eq!(answers[0]["code"], "invalid_credentials");
}

#[sqlx::test]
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

/// Domain và ràng buộc trong database phải cho phép cùng một giới hạn.
#[sqlx::test]
async fn longest_allowed_note_is_accepted_by_database(pool: PgPool) {
    let app = TestApp::new(pool);
    let token = app.sign_up("an@example.com").await;
    app.create_note(&token, &"ộ".repeat(200), &"🦀".repeat(10_000))
        .await;
}

#[sqlx::test]
async fn health_reports_database_state(pool: PgPool) {
    let app = TestApp::new(pool.clone());
    let ready = app.send("GET", "/health/ready", None, None).await;
    assert_eq!(ready.status, StatusCode::OK);
    assert!(ready.headers.contains_key("x-request-id"));

    pool.close().await;
    let ready = app.send("GET", "/health/ready", None, None).await;
    assert_eq!(ready.status, StatusCode::SERVICE_UNAVAILABLE);
    let live = app.send("GET", "/health/live", None, None).await;
    assert_eq!(live.status, StatusCode::OK);
}

/// Lỗi bên trong không được lộ chi tiết ra ngoài.
#[sqlx::test]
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
