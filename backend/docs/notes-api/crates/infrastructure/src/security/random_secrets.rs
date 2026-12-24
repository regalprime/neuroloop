use std::fmt::Write;

use application::ports::{BoxError, Secret, SecretHash, SecretService};
use sha2::{Digest, Sha256};

/// Mã 256 bit từ bộ sinh số ngẫu nhiên của hệ điều hành.
///
/// Băm bằng SHA-256 là đủ, không cần Argon2: mật khẩu do người đặt nên đoán được,
/// còn mã 256 bit ngẫu nhiên thì không ai thử hết nổi.
pub struct RandomSecrets;

impl SecretService for RandomSecrets {
    fn generate(&self) -> Result<Secret, BoxError> {
        let mut bytes = [0_u8; 32];
        getrandom::fill(&mut bytes).map_err(|e| BoxError::from(e.to_string()))?;

        let mut raw = String::with_capacity(64);
        for byte in bytes {
            write!(raw, "{byte:02x}")?;
        }
        let hash = self.hash(&raw);
        Ok(Secret { raw, hash })
    }

    fn hash(&self, raw: &str) -> SecretHash {
        SecretHash(Sha256::digest(raw.as_bytes()).into())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn secrets_are_unique_and_can_be_looked_up_by_hash() {
        let a = RandomSecrets.generate().unwrap();
        let b = RandomSecrets.generate().unwrap();
        assert_eq!(a.raw.len(), 64);
        assert_ne!(a.raw, b.raw);
        assert!(RandomSecrets.hash(&a.raw) == a.hash);
        assert!(a.hash != b.hash);
    }
}
