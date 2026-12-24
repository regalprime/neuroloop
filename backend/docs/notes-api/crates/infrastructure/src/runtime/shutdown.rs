/// Chờ tín hiệu tắt: Ctrl+C trên máy dev, SIGTERM khi chạy trong Docker hay Kubernetes.
pub async fn shutdown_signal() {
    let ctrl_c = async {
        tokio::signal::ctrl_c()
            .await
            .expect("không đăng ký được Ctrl+C");
    };

    // Docker và Kubernetes tắt container bằng SIGTERM. Windows không có tín hiệu này.
    #[cfg(unix)]
    let terminate = async {
        tokio::signal::unix::signal(tokio::signal::unix::SignalKind::terminate())
            .expect("không đăng ký được SIGTERM")
            .recv()
            .await;
    };
    #[cfg(not(unix))]
    let terminate = std::future::pending::<()>();

    tokio::select! {
        () = ctrl_c => {}
        () = terminate => {}
    }
    tracing::info!("đang tắt, làm nốt việc dở dang");
}
