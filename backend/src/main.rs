use axum::{Json, Router, routing::get};
use serde::Serialize;

#[tokio::main]
async fn main() {
     let app = Router::new().route("/", get(hello)).route("/goodBye", get(good_bye));

    let listener = tokio::net::TcpListener::bind("127.0.0.1:3000")
        .await
        .unwrap();
    println!("Server chạy tại http://127.0.0.1:3000");
    axum::serve(listener, app).await.unwrap();
}

async fn hello() -> &'static str {
    "khanh"
}
#[derive(Serialize)]
struct User {
    name: String,
}

async fn good_bye() -> Json<User> {
    Json(User{name: "KOKE".to_string() })
}