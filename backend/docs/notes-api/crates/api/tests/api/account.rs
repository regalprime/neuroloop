use axum::http::{StatusCode, header};
use serde_json::{Value, json};
use sqlx::PgPool;

use crate::helpers::{PASSWORD, TestApp, TestResponse};

const EMAIL: &str = "an@example.com";

async fn refresh(app: &TestApp, token: &str) -> TestResponse {
    app.post("/api/v1/auth/refresh", json!({ "refresh_token": token }))
        .await
}

fn refresh_token(response: &TestResponse) -> String {
    response.json["refresh_token"].as_str().unwrap().to_owned()
}

async fn count(pool: &PgPool, table: &'static str) -> i64 {
    let sql = match table {
        "sessions" => "SELECT count(*) FROM sessions",
        "refresh_tokens" => "SELECT count(*) FROM refresh_tokens",
        "email_outbox" => "SELECT count(*) FROM email_outbox",
        other => panic!("{other}"),
    };
    sqlx::query_scalar(sql).fetch_one(pool).await.unwrap()
}

// ---------- Đăng ký và xác nhận email ----------

#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
async fn login_requires_a_verified_email(pool: PgPool) {
    let app = TestApp::new(pool);
    app.register("  An@Example.com ", PASSWORD).await;

    let early = app.login(EMAIL, PASSWORD).await;
    assert_eq!(early.status, StatusCode::FORBIDDEN);
    assert_eq!(early.json["code"], "email_not_verified");

    let token = app.token_from_email(EMAIL, "verify-email").await;
    assert_eq!(
        app.verify_email(&token).await.status,
        StatusCode::NO_CONTENT
    );
    // Mã chỉ dùng được một lần.
    let again = app.verify_email(&token).await;
    assert_eq!(again.status, StatusCode::BAD_REQUEST);
    assert_eq!(again.json["code"], "invalid_email_token");

    let login = app.login(EMAIL, PASSWORD).await;
    assert_eq!(login.status, StatusCode::OK);
    let access = login.json["access_token"].as_str().unwrap();
    let me = app.send("GET", "/api/v1/me", Some(access), None).await;
    assert_eq!(me.json["email"], EMAIL);
    assert_eq!(me.json["role"], "user");
    assert!(me.json.get("password_hash").is_none());
}

#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
async fn registering_a_taken_email_looks_the_same_but_changes_nothing(pool: PgPool) {
    let app = TestApp::new(pool.clone());
    app.sign_up(EMAIL).await;

    // `register` trong helpers đã kiểm tra mã trả về giống hệt lần đăng ký đầu.
    app.register(EMAIL, "mat-khau-cua-ke-xau").await;

    let subjects: Vec<String> = sqlx::query_scalar("SELECT subject FROM email_outbox")
        .fetch_all(&pool)
        .await
        .unwrap();
    assert!(subjects.contains(&"Bạn đã có tài khoản".to_owned()));
    assert_eq!(
        app.login(EMAIL, "mat-khau-cua-ke-xau").await.status,
        StatusCode::UNAUTHORIZED
    );
    assert_eq!(app.login(EMAIL, PASSWORD).await.status, StatusCode::OK);
}

/// Kẻ xấu đăng ký trước bằng email của nạn nhân, rồi chờ nạn nhân xác nhận hộ.
#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
async fn registering_again_before_verifying_replaces_password_and_token(pool: PgPool) {
    let app = TestApp::new(pool);
    app.register(EMAIL, "mat-khau-cua-ke-xau").await;
    let old_token = app.token_from_email(EMAIL, "verify-email").await;
    app.register(EMAIL, PASSWORD).await;
    let new_token = app.token_from_email(EMAIL, "verify-email").await;

    assert_eq!(
        app.verify_email(&old_token).await.status,
        StatusCode::BAD_REQUEST
    );
    assert_eq!(
        app.verify_email(&new_token).await.status,
        StatusCode::NO_CONTENT
    );
    assert_eq!(
        app.login(EMAIL, "mat-khau-cua-ke-xau").await.status,
        StatusCode::UNAUTHORIZED
    );
    assert_eq!(app.login(EMAIL, PASSWORD).await.status, StatusCode::OK);
}

#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
async fn resend_only_emails_accounts_waiting_for_verification(pool: PgPool) {
    let app = TestApp::new(pool.clone());
    let resend = async |email: &str| {
        let response = app
            .post(
                "/api/v1/auth/resend-verification",
                json!({ "email": email }),
            )
            .await;
        assert_eq!(response.status, StatusCode::ACCEPTED);
        count(&pool, "email_outbox").await
    };
    assert_eq!(resend("la@example.com").await, 0);

    app.register(EMAIL, PASSWORD).await;
    let first = app.token_from_email(EMAIL, "verify-email").await;
    assert_eq!(resend(EMAIL).await, 2);
    let second = app.token_from_email(EMAIL, "verify-email").await;
    assert_ne!(first, second);
    assert_eq!(
        app.verify_email(&second).await.status,
        StatusCode::NO_CONTENT
    );
    assert_eq!(resend(EMAIL).await, 2);
}

#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
async fn expired_email_token_is_rejected(pool: PgPool) {
    let app = TestApp::new(pool.clone());
    app.register(EMAIL, PASSWORD).await;
    let token = app.token_from_email(EMAIL, "verify-email").await;
    sqlx::query("UPDATE email_tokens SET expires_at = now() - interval '1 second'")
        .execute(&pool)
        .await
        .unwrap();
    assert_eq!(
        app.verify_email(&token).await.status,
        StatusCode::BAD_REQUEST
    );
}

#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
async fn invalid_registration_points_at_the_field(pool: PgPool) {
    let app = TestApp::new(pool);
    for (email, password, field) in [
        ("khong-phai-email", PASSWORD, "email"),
        (EMAIL, "ngan", "password"),
    ] {
        let body = json!({ "email": email, "password": password });
        let response = app.post("/api/v1/auth/register", body).await;
        assert_eq!(response.status, StatusCode::UNPROCESSABLE_ENTITY);
        assert_eq!(response.json["field"], field);
    }
}

// ---------- Đăng nhập ----------

#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
async fn wrong_password_and_unknown_email_look_the_same(pool: PgPool) {
    let app = TestApp::new(pool);
    app.sign_up(EMAIL).await;
    let wrong = app.login(EMAIL, "sai-mat-khau").await;
    let unknown = app.login("la@example.com", "sai-mat-khau").await;
    assert_eq!(wrong.status, StatusCode::UNAUTHORIZED);
    assert_eq!(unknown.status, StatusCode::UNAUTHORIZED);
    assert_eq!(wrong.json, unknown.json);
}

/// Gửi cùng lúc cũng không lọt quá 5 lần, và email lạ cũng bị chặn y như vậy.
#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
async fn parallel_guesses_are_limited(pool: PgPool) {
    let app = TestApp::new(pool);
    app.sign_up(EMAIL).await;

    for email in [EMAIL, "la@example.com"] {
        let guess = || app.login(email, "sai-mat-khau");
        let (a, b, c, d, e, f, g, h) = tokio::join!(
            guess(),
            guess(),
            guess(),
            guess(),
            guess(),
            guess(),
            guess(),
            guess()
        );
        let responses = [a, b, c, d, e, f, g, h];
        let blocked: Vec<_> = responses
            .iter()
            .filter(|r| r.status == StatusCode::TOO_MANY_REQUESTS)
            .collect();
        assert_eq!(blocked.len(), 3, "{email}");
        assert_eq!(blocked[0].json["code"], "too_many_requests");
        let wait: i64 = blocked[0].headers[header::RETRY_AFTER]
            .to_str()
            .unwrap()
            .parse()
            .unwrap();
        assert!((1..=900).contains(&wait), "{wait}");
    }
    assert_eq!(
        app.login(EMAIL, PASSWORD).await.status,
        StatusCode::TOO_MANY_REQUESTS
    );
}

#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
async fn mailbox_cannot_be_flooded(pool: PgPool) {
    let app = TestApp::new(pool);
    let body = json!({ "email": EMAIL });
    for _ in 0..5 {
        let response = app.post("/api/v1/auth/forgot-password", body.clone()).await;
        assert_eq!(response.status, StatusCode::ACCEPTED);
    }
    let blocked = app.post("/api/v1/auth/forgot-password", body).await;
    assert_eq!(blocked.status, StatusCode::TOO_MANY_REQUESTS);
}

// ---------- Phiên và refresh token ----------

#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
async fn refresh_gives_a_working_new_pair(pool: PgPool) {
    let app = TestApp::new(pool);
    app.sign_up(EMAIL).await;
    let first = refresh_token(&app.login(EMAIL, PASSWORD).await);

    let second = refresh(&app, &first).await;
    assert_eq!(second.status, StatusCode::OK);
    assert_ne!(refresh_token(&second), first);
    let access = second.json["access_token"].as_str().unwrap();
    let me = app.send("GET", "/api/v1/me", Some(access), None).await;
    assert_eq!(me.status, StatusCode::OK);

    assert_eq!(
        refresh(&app, &refresh_token(&second)).await.status,
        StatusCode::OK
    );
}

/// Mạng rớt lúc nhận response: app gửi lại token cũ ngay sau đó thì vẫn được.
#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
async fn retrying_a_refresh_right_away_is_allowed(pool: PgPool) {
    let app = TestApp::new(pool);
    app.sign_up(EMAIL).await;
    let token = refresh_token(&app.login(EMAIL, PASSWORD).await);

    let (a, b) = tokio::join!(refresh(&app, &token), refresh(&app, &token));
    assert_eq!((a.status, b.status), (StatusCode::OK, StatusCode::OK));
}

/// Token cũ xuất hiện lại sau đó: có người đã chép được nó, cả phiên phải bị hủy.
#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
async fn reusing_an_old_refresh_token_kills_the_session(pool: PgPool) {
    let app = TestApp::new(pool.clone());
    app.sign_up(EMAIL).await;
    let stolen = refresh_token(&app.login(EMAIL, PASSWORD).await);
    let current = refresh_token(&refresh(&app, &stolen).await);
    sqlx::query("UPDATE refresh_tokens SET used_at = used_at - interval '31 seconds'")
        .execute(&pool)
        .await
        .unwrap();

    let reuse = refresh(&app, &stolen).await;
    assert_eq!(reuse.status, StatusCode::UNAUTHORIZED);
    assert_eq!(reuse.json["code"], "invalid_refresh_token");
    assert_eq!(
        refresh(&app, &current).await.status,
        StatusCode::UNAUTHORIZED
    );
}

#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
async fn expired_or_unknown_refresh_token_is_rejected(pool: PgPool) {
    let app = TestApp::new(pool.clone());
    app.sign_up(EMAIL).await;
    let token = refresh_token(&app.login(EMAIL, PASSWORD).await);
    sqlx::query("UPDATE refresh_tokens SET expires_at = now() - interval '1 second'")
        .execute(&pool)
        .await
        .unwrap();
    for token in [token.as_str(), "linh-tinh", ""] {
        assert_eq!(refresh(&app, token).await.status, StatusCode::UNAUTHORIZED);
    }
}

#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
async fn logout_ends_only_this_device(pool: PgPool) {
    let app = TestApp::new(pool);
    app.sign_up(EMAIL).await;
    let phone = refresh_token(&app.login(EMAIL, PASSWORD).await);
    let tablet = refresh_token(&app.login(EMAIL, PASSWORD).await);

    // Gọi hai lần vẫn thành công: app cứ gọi, không phải lo đã đăng xuất chưa.
    for _ in 0..2 {
        let response = app
            .post("/api/v1/auth/logout", json!({ "refresh_token": phone }))
            .await;
        assert_eq!(response.status, StatusCode::NO_CONTENT);
    }
    assert_eq!(refresh(&app, &phone).await.status, StatusCode::UNAUTHORIZED);
    assert_eq!(refresh(&app, &tablet).await.status, StatusCode::OK);
}

#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
async fn raw_tokens_are_never_stored(pool: PgPool) {
    let app = TestApp::new(pool.clone());
    app.sign_up(EMAIL).await;
    let token = refresh_token(&app.login(EMAIL, PASSWORD).await);
    let hashes: Vec<Vec<u8>> = sqlx::query_scalar("SELECT token_hash FROM refresh_tokens")
        .fetch_all(&pool)
        .await
        .unwrap();
    assert!(
        hashes
            .iter()
            .all(|h| h.len() == 32 && h != token.as_bytes())
    );
}

// ---------- Quên mật khẩu ----------

#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
async fn reset_password_changes_it_and_signs_out_everywhere(pool: PgPool) {
    let app = TestApp::new(pool);
    app.sign_up(EMAIL).await;
    let session = refresh_token(&app.login(EMAIL, PASSWORD).await);
    // Đang bị chặn vì gõ sai nhiều lần.
    for _ in 0..6 {
        app.login(EMAIL, "sai-mat-khau").await;
    }

    app.post("/api/v1/auth/forgot-password", json!({ "email": EMAIL }))
        .await;
    let token = app.token_from_email(EMAIL, "reset-password").await;
    // Mã đặt lại mật khẩu không dùng để xác nhận email được.
    assert_eq!(
        app.verify_email(&token).await.status,
        StatusCode::BAD_REQUEST
    );

    let body = |password: &str| -> Value { json!({ "token": token, "password": password }) };
    let reset = "/api/v1/auth/reset-password";
    let short = app.post(reset, body("ngan")).await;
    assert_eq!(short.status, StatusCode::UNPROCESSABLE_ENTITY);
    let done = app.post(reset, body("mat-khau-moi")).await;
    assert_eq!(done.status, StatusCode::NO_CONTENT);
    let again = app.post(reset, body("mat-khau-khac")).await;
    assert_eq!(again.status, StatusCode::BAD_REQUEST);

    assert_eq!(
        refresh(&app, &session).await.status,
        StatusCode::UNAUTHORIZED
    );
    assert_eq!(
        app.login(EMAIL, PASSWORD).await.status,
        StatusCode::UNAUTHORIZED
    );
    assert_eq!(
        app.login(EMAIL, "mat-khau-moi").await.status,
        StatusCode::OK
    );
}

#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
async fn forgot_password_does_not_reveal_unknown_emails(pool: PgPool) {
    let app = TestApp::new(pool.clone());
    let response = app
        .post(
            "/api/v1/auth/forgot-password",
            json!({ "email": "la@example.com" }),
        )
        .await;
    assert_eq!(response.status, StatusCode::ACCEPTED);
    assert_eq!(count(&pool, "email_outbox").await, 0);
}

// ---------- Dọn dữ liệu ----------

#[sqlx::test(migrator = "infrastructure::postgres::MIGRATOR")]
async fn housekeeping_removes_only_what_expired(pool: PgPool) {
    use application::ports::Housekeeping;
    use infrastructure::postgres::PgHousekeeping;

    let app = TestApp::new(pool.clone());
    app.sign_up(EMAIL).await;
    let housekeeping = PgHousekeeping::new(pool.clone());

    let now = chrono::Utc::now();
    housekeeping.delete_expired(now).await.unwrap();
    assert_eq!(count(&pool, "sessions").await, 1);

    let later = now + chrono::TimeDelta::days(31);
    housekeeping.delete_expired(later).await.unwrap();
    assert_eq!(count(&pool, "sessions").await, 0);
    assert_eq!(count(&pool, "refresh_tokens").await, 0);
    assert_eq!(app.login(EMAIL, PASSWORD).await.status, StatusCode::OK);
}
