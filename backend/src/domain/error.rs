#[derive(Debug, Clone, PartialEq, Eq, thiserror::Error)]
pub enum DomainError {

    #[error("{field}: {message}")]
    Validation {
        field: &'static str, 
        message: String,
    }
}