//! Nội dung các email tài khoản.

use domain::user::Email;

use crate::ports::{OutgoingEmail, Secret};

/// Tạo liên kết mở app. `base_url` là universal link hoặc deep link của app,
/// ví dụ `https://neuroloop.example.com`.
///
/// Liên kết chỉ MỞ app, rồi app gọi `POST`. Không để `GET` tự xác nhận, vì nhiều hộp mail
/// tự mở mọi liên kết để quét virus và sẽ dùng mất mã.
#[derive(Clone)]
pub struct AppLinks {
    base_url: String,
}

impl AppLinks {
    pub fn new(base_url: &str) -> Self {
        Self {
            base_url: base_url.trim_end_matches('/').to_owned(),
        }
    }

    pub(super) fn verify_email(&self, to: &Email, secret: &Secret) -> OutgoingEmail {
        email(
            to,
            "Xác nhận email",
            format!(
                "Chào bạn,\n\nBấm vào liên kết sau để xác nhận email, có hiệu lực trong 24 giờ:\n\n\
                 {}/verify-email?token={}\n\n\
                 Nếu bạn không đăng ký, hãy bỏ qua thư này.\n",
                self.base_url, secret.raw
            ),
        )
    }

    pub(super) fn reset_password(&self, to: &Email, secret: &Secret) -> OutgoingEmail {
        email(
            to,
            "Đặt lại mật khẩu",
            format!(
                "Chào bạn,\n\nBấm vào liên kết sau để đặt mật khẩu mới, có hiệu lực trong 30 phút:\n\n\
                 {}/reset-password?token={}\n\n\
                 Nếu bạn không yêu cầu, hãy bỏ qua thư này. Mật khẩu của bạn không thay đổi.\n",
                self.base_url, secret.raw
            ),
        )
    }
}

pub(super) fn already_registered(to: &Email) -> OutgoingEmail {
    email(
        to,
        "Bạn đã có tài khoản",
        "Chào bạn,\n\nVừa có người đăng ký bằng email này, nhưng bạn đã có tài khoản rồi.\n\
         Nếu là bạn, hãy đăng nhập hoặc chọn \"Quên mật khẩu\" trong app.\n\
         Nếu không phải bạn, hãy bỏ qua thư này.\n"
            .to_owned(),
    )
}

fn email(to: &Email, subject: &str, body: String) -> OutgoingEmail {
    OutgoingEmail {
        to: to.clone(),
        subject: subject.to_owned(),
        body,
    }
}
