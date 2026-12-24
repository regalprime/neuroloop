use application::ports::{AccessToken, AccessTokenService, BoxError};
use chrono::Utc;
use domain::user::UserId;
use jsonwebtoken::{
    Algorithm, DecodingKey, EncodingKey, Header, Validation, decode, encode, errors::Error,
};
use serde::{Deserialize, Serialize};
use uuid::Uuid;

#[derive(Serialize, Deserialize)]
struct Claims {
    /// Id người dùng.
    sub: Uuid,
    /// Thời điểm hết hạn, tính bằng giây từ 1970.
    exp: i64,
}

/// Access token dạng JWT, ký bằng HS256. Sống ngắn vì không thu hồi được.
pub struct JwtAccessTokens {
    encoding_key: EncodingKey,
    decoding_key: DecodingKey,
    ttl_secs: u32,
}

impl JwtAccessTokens {
    pub fn new(secret: &str, ttl_secs: u32) -> Result<Self, Error> {
        Ok(Self {
            encoding_key: EncodingKey::from_secret(secret.as_bytes())?,
            decoding_key: DecodingKey::from_secret(secret.as_bytes())?,
            ttl_secs,
        })
    }

    fn sign(&self, user_id: UserId, expires_at: i64) -> Result<String, Error> {
        let claims = Claims {
            sub: user_id.0,
            exp: expires_at,
        };
        encode(&Header::new(Algorithm::HS256), &claims, &self.encoding_key)
    }
}

impl AccessTokenService for JwtAccessTokens {
    fn issue(&self, user_id: UserId) -> Result<AccessToken, BoxError> {
        let expires_at = Utc::now().timestamp() + i64::from(self.ttl_secs);
        Ok(AccessToken {
            value: self.sign(user_id, expires_at)?,
            expires_in_secs: self.ttl_secs.into(),
        })
    }

    fn verify(&self, token: &str) -> Option<UserId> {
        // Chỉ chấp nhận HS256. `exp` được thư viện tự kiểm tra (cho phép lệch giờ 60 giây).
        decode::<Claims>(
            token,
            &self.decoding_key,
            &Validation::new(Algorithm::HS256),
        )
        .ok()
        .map(|data| UserId(data.claims.sub))
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn service(secret: &str) -> JwtAccessTokens {
        JwtAccessTokens::new(secret, 3600).unwrap()
    }

    #[test]
    fn issued_token_identifies_the_user() {
        let jwt = service("secret-a-secret-a-secret-a-secret-a");
        let user = UserId(Uuid::new_v4());
        assert_eq!(jwt.verify(&jwt.issue(user).unwrap().value), Some(user));
    }

    #[test]
    fn expired_or_foreign_token_is_rejected() {
        let jwt = service("secret-a-secret-a-secret-a-secret-a");
        let other = service("secret-b-secret-b-secret-b-secret-b");
        let user = UserId(Uuid::new_v4());

        let expired = jwt.sign(user, Utc::now().timestamp() - 3600).unwrap();
        assert_eq!(jwt.verify(&expired), None);
        assert_eq!(jwt.verify(&other.issue(user).unwrap().value), None);
        assert_eq!(jwt.verify("khong.phai.jwt"), None);
    }
}
