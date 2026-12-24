use axum::http::StatusCode;
use serde_json::json;
use sqlx::PgPool;

use crate::helpers::TestApp;

async fn make_admin(pool: &PgPool, email: &str) {
    sqlx::query("UPDATE users SET role = 'admin' WHERE email = $1")
        .bind(email)
        .execute(pool)
        .await
        .unwrap();
}

#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
async fn only_admins_see_and_change_users(pool: PgPool) {
    let app = TestApp::new(pool.clone());
    let member = app.sign_up("an@example.com").await;
    let boss = app.sign_up("boss@example.com").await;

    let users = "/api/v1/admin/users";
    let denied = app.send("GET", users, Some(&boss), None).await;
    assert_eq!(denied.status, StatusCode::FORBIDDEN);
    assert_eq!(denied.json["code"], "forbidden");

    // Quyền có hiệu lực ngay, không cần đăng nhập lại.
    make_admin(&pool, "boss@example.com").await;
    let first = app
        .send("GET", &format!("{users}?limit=1"), Some(&boss), None)
        .await;
    assert_eq!(first.status, StatusCode::OK);
    assert_eq!(first.json["items"][0]["email"], "boss@example.com");
    assert!(first.json["items"][0].get("password_hash").is_none());
    let cursor = first.json["next_cursor"].as_str().unwrap();
    let second = app
        .send(
            "GET",
            &format!("{users}?limit=1&cursor={cursor}"),
            Some(&boss),
            None,
        )
        .await;
    assert_eq!(second.json["items"][0]["email"], "an@example.com");
    assert!(second.json["next_cursor"].is_null());

    let member_role = format!(
        "{users}/{}/role",
        second.json["items"][0]["id"].as_str().unwrap()
    );
    let promote = Some(json!({ "role": "admin" }));
    let denied = app
        .send("PATCH", &member_role, Some(&member), promote.clone())
        .await;
    assert_eq!(denied.status, StatusCode::FORBIDDEN);
    let promoted = app.send("PATCH", &member_role, Some(&boss), promote).await;
    assert_eq!(promoted.json["role"], "admin");
    let bad = app
        .send(
            "PATCH",
            &member_role,
            Some(&boss),
            Some(json!({ "role": "vua" })),
        )
        .await;
    assert_eq!(bad.status, StatusCode::UNPROCESSABLE_ENTITY);
}
