use infrastructure::runtime::{ConfigError, EnvReader};

// Không derive Debug: các URL chứa mật khẩu.
pub struct Config {
    pub database_url: String,
    pub smtp_url: String,
    pub email_from: String,
}

impl Config {
    pub fn load(env: &EnvReader) -> Result<Self, ConfigError> {
        Ok(Self {
            database_url: env.required("DATABASE_URL")?,
            smtp_url: env.required("SMTP_URL")?,
            email_from: env.required("EMAIL_FROM")?,
        })
    }
}
