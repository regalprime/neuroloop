use axum::http::{StatusCode, header};
use serde_json::json;
use sqlx::PgPool;

use crate::helpers::{TestApp, titles};

#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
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

#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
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

#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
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

#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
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

#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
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

#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
async fn longest_allowed_note_is_accepted_by_database(pool: PgPool) {
    let app = TestApp::new(pool);
    let token = app.sign_up("an@example.com").await;
    app.create_note(&token, &"ộ".repeat(200), &"🦀".repeat(10_000))
        .await;
}
