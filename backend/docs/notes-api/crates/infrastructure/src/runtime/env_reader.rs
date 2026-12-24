use std::{env, str::FromStr};

#[derive(Debug, PartialEq, thiserror::Error)]
pub enum ConfigError {
    #[error("thiếu biến môi trường {0}")]
    Missing(&'static str),
    #[error("biến môi trường {0} có giá trị không hợp lệ")]
    Invalid(&'static str),
}

type Lookup = Box<dyn Fn(&str) -> Option<String>>;

/// Đọc cấu hình từ biến môi trường.
pub struct EnvReader {
    lookup: Lookup,
}

impl EnvReader {
    /// Nạp file `.env` ở thư mục đang đứng (nếu có) rồi đọc biến môi trường.
    ///
    /// Không dùng `dotenvy::dotenv()` vì nó còn tìm lên thư mục cha,
    /// dễ nối nhầm vào database của dự án khác.
    pub fn from_process() -> Self {
        dotenvy::from_path(".env").ok();
        Self {
            lookup: Box::new(|key| env::var(key).ok()),
        }
    }

    /// Dùng trong test, không phải đụng vào biến môi trường thật.
    pub fn from_pairs(pairs: &[(&str, &str)]) -> Self {
        let pairs: Vec<(String, String)> = pairs
            .iter()
            .map(|(k, v)| ((*k).to_owned(), (*v).to_owned()))
            .collect();
        Self {
            lookup: Box::new(move |key| {
                pairs.iter().find(|(k, _)| k == key).map(|(_, v)| v.clone())
            }),
        }
    }

    pub fn required(&self, key: &'static str) -> Result<String, ConfigError> {
        (self.lookup)(key).ok_or(ConfigError::Missing(key))
    }

    pub fn parse_or<T: FromStr>(&self, key: &'static str, default: T) -> Result<T, ConfigError> {
        match (self.lookup)(key) {
            Some(raw) => raw.parse().map_err(|_| ConfigError::Invalid(key)),
            None => Ok(default),
        }
    }
}
