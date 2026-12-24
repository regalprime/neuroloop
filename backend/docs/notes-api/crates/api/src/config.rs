use std::net::{IpAddr, SocketAddr};

use infrastructure::runtime::{ConfigError, EnvReader};

const MIN_JWT_SECRET_LEN: usize = 32;

// Không derive Debug: struct này chứa mật khẩu database và JWT secret.
pub struct Config {
    pub address: SocketAddr,
    pub database_url: String,
    pub database_max_connections: u32,
    pub jwt_secret: String,
    /// Địa chỉ đứng đầu các liên kết trong email, mở vào app.
    pub app_url: String,
}

impl Config {
    pub fn load(env: &EnvReader) -> Result<Self, ConfigError> {
        let jwt_secret = env.required("JWT_SECRET")?;
        if jwt_secret.len() < MIN_JWT_SECRET_LEN {
            return Err(ConfigError::Invalid(
                "JWT_SECRET (phải dài ít nhất 32 ký tự)",
            ));
        }
        // Mặc định chỉ nghe trên máy này. Trong Docker thì đặt HOST=0.0.0.0.
        let host = env.parse_or("HOST", IpAddr::from([127, 0, 0, 1]))?;
        let port = env.parse_or("PORT", 3000)?;

        Ok(Self {
            address: SocketAddr::new(host, port),
            database_url: env.required("DATABASE_URL")?,
            database_max_connections: env.parse_or("DATABASE_MAX_CONNECTIONS", 10)?,
            jwt_secret,
            app_url: env.required("APP_URL")?,
        })
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    const SECRET: (&str, &str) = ("JWT_SECRET", "0123456789012345678901234567890123456789");
    const DB: (&str, &str) = ("DATABASE_URL", "postgres://localhost/notes");
    const APP: (&str, &str) = ("APP_URL", "https://app.example.com");

    fn load(pairs: &[(&str, &str)]) -> Result<Config, ConfigError> {
        Config::load(&EnvReader::from_pairs(pairs))
    }

    #[test]
    fn defaults_are_applied() {
        let config = load(&[SECRET, DB, APP]).ok().unwrap();
        assert_eq!(config.address.to_string(), "127.0.0.1:3000");
    }

    #[test]
    fn bad_values_are_reported_by_name() {
        assert_eq!(
            load(&[SECRET, APP]).err(),
            Some(ConfigError::Missing("DATABASE_URL"))
        );
        assert_eq!(
            load(&[SECRET, DB, APP, ("PORT", "abc")]).err(),
            Some(ConfigError::Invalid("PORT"))
        );
        assert!(load(&[DB, APP, ("JWT_SECRET", "ngan")]).is_err());
    }
}
