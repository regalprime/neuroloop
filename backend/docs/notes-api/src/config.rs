use std::{
    env,
    net::{IpAddr, SocketAddr},
    str::FromStr,
};

const MIN_JWT_SECRET_LEN: usize = 32;

// Không derive Debug: struct này chứa mật khẩu database và JWT secret.
pub struct Config {
    pub address: SocketAddr,
    pub database_url: String,
    pub database_max_connections: u32,
    pub jwt_secret: String,
}

#[derive(Debug, PartialEq, thiserror::Error)]
pub enum ConfigError {
    #[error("thiếu biến môi trường {0}")]
    Missing(&'static str),
    #[error("biến môi trường {0} có giá trị không hợp lệ")]
    Invalid(&'static str),
    #[error("JWT_SECRET phải dài ít nhất {MIN_JWT_SECRET_LEN} ký tự")]
    WeakJwtSecret,
}

impl Config {
    pub fn from_env() -> Result<Self, ConfigError> {
        Self::from_lookup(|key| env::var(key).ok())
    }

    /// Nhận hàm tra cứu để test được mà không phải đụng vào biến môi trường thật.
    fn from_lookup(get: impl Fn(&str) -> Option<String>) -> Result<Self, ConfigError> {
        let required = |key| get(key).ok_or(ConfigError::Missing(key));

        let jwt_secret = required("JWT_SECRET")?;
        if jwt_secret.len() < MIN_JWT_SECRET_LEN {
            return Err(ConfigError::WeakJwtSecret);
        }
        // Mặc định chỉ nghe trên máy này. Trong Docker thì đặt HOST=0.0.0.0.
        let host: IpAddr = parse_or(&get, "HOST", IpAddr::from([127, 0, 0, 1]))?;
        let port: u16 = parse_or(&get, "PORT", 3000)?;

        Ok(Self {
            address: SocketAddr::new(host, port),
            database_url: required("DATABASE_URL")?,
            database_max_connections: parse_or(&get, "DATABASE_MAX_CONNECTIONS", 10)?,
            jwt_secret,
        })
    }
}

fn parse_or<T: FromStr>(
    get: impl Fn(&str) -> Option<String>,
    key: &'static str,
    default: T,
) -> Result<T, ConfigError> {
    match get(key) {
        Some(raw) => raw.parse().map_err(|_| ConfigError::Invalid(key)),
        None => Ok(default),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn load(vars: &[(&str, &str)]) -> Result<Config, ConfigError> {
        Config::from_lookup(|key| {
            vars.iter()
                .find(|(k, _)| *k == key)
                .map(|(_, v)| (*v).to_owned())
        })
    }

    const SECRET: (&str, &str) = ("JWT_SECRET", "0123456789012345678901234567890123456789");
    const DB: (&str, &str) = ("DATABASE_URL", "postgres://localhost/notes");

    #[test]
    fn defaults_are_applied() {
        let config = load(&[SECRET, DB]).ok().unwrap();
        assert_eq!(config.address.to_string(), "127.0.0.1:3000");
    }

    #[test]
    fn bad_values_are_reported_by_name() {
        assert_eq!(
            load(&[SECRET]).err(),
            Some(ConfigError::Missing("DATABASE_URL"))
        );
        assert_eq!(
            load(&[SECRET, DB, ("PORT", "abc")]).err(),
            Some(ConfigError::Invalid("PORT"))
        );
        assert_eq!(
            load(&[DB, ("JWT_SECRET", "ngan")]).err(),
            Some(ConfigError::WeakJwtSecret)
        );
    }
}
