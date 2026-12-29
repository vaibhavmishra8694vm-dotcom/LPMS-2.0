//! Backup JSON validation and metadata summary helper ported from `BackupManager.kt`.

use crate::gemini_codec::{extract_json_int_field, extract_json_string_field};
use crate::json_escape;

/// Validate an LPMS JSON backup header (`app`, `backupVersion`) and guard against unsafe paths.
pub fn validate_backup_json(json: &str) -> String {
    let trimmed = json.trim();
    if !trimmed.starts_with('{') || !trimmed.ends_with('}') {
        return "{\"valid\":false,\"error\":\"File is not a valid JSON object.\"}".to_string();
    }
    let app = extract_json_string_field(trimmed, "app").unwrap_or_default();
    if !app.is_empty() && !app.eq_ignore_ascii_case("LPMS") {
        return format!(
            "{{\"valid\":false,\"error\":{}}}",
            json_escape(&format!("Unexpected backup app marker: {app}"))
        );
    }
    let version = extract_json_int_field(trimmed, "backupVersion").unwrap_or(1);
    if !(1..=3).contains(&version) {
        return format!(
            "{{\"valid\":false,\"error\":{}}}",
            json_escape(&format!("Unsupported backup version: {version}"))
        );
    }
    if trimmed.contains("\"../") || trimmed.contains("..\\") {
        return "{\"valid\":false,\"error\":\"Blocked path traversal sequence inside backup JSON.\"}".to_string();
    }
    format!("{{\"valid\":true,\"version\":{version},\"error\":\"\"}}")
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn validates_version_and_blocks_traversal() {
        assert!(validate_backup_json(r#"{"app":"LPMS","backupVersion":2,"cases":[]}"#).contains("\"valid\":true"));
        assert!(validate_backup_json(r#"{"app":"OTHER","backupVersion":2}"#).contains("\"valid\":false"));
        assert!(validate_backup_json(r#"{"app":"LPMS","backupVersion":99}"#).contains("\"valid\":false"));
        assert!(validate_backup_json(r#"{"app":"LPMS","backupVersion":2,"path":"../secret"}"#).contains("\"valid\":false"));
    }
}
