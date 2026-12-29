//! Zero-dependency Gemini REST API request JSON builder, response extractor,
//! and HTTP error classifier ported from `GeminiService.kt`.

use crate::json_escape;

/// Build a safe Gemini `generateContent` JSON request body with strict system prompt,
/// grounded context, sanitized user question, and bounded `maxOutputTokens`.
pub fn build_generate_request_json(
    system_instruction: &str,
    user_prompt: &str,
    max_output_tokens: i32,
    temperature: f32,
) -> String {
    let clamped_tokens = max_output_tokens.clamp(64, 8192);
    let clamped_temp = temperature.clamp(0.0, 1.5);
    format!(
        "{{\"system_instruction\":{{\"parts\":[{{\"text\":{}}}]}},\"contents\":[{{\"role\":\"user\",\"parts\":[{{\"text\":{}}}]}}],\"generationConfig\":{{\"temperature\":{:.2},\"maxOutputTokens\":{}}}}}",
        json_escape(system_instruction),
        json_escape(user_prompt),
        clamped_temp,
        clamped_tokens
    )
}

/// Extract a JSON string value by key using a lightweight zero-dependency scanner
/// that properly unescapes `\n`, `\r`, `\t`, `\"`, `\\`, and `\uXXXX`.
pub fn extract_json_string_field(json: &str, key: &str) -> Option<String> {
    let needle = format!("\"{key}\"");
    let mut search_from = 0usize;
    while let Some(rel) = json[search_from..].find(&needle) {
        let after_key = search_from + rel + needle.len();
        let rest = json[after_key..].trim_start();
        if let Some(after_colon) = rest.strip_prefix(':') {
            let val_start = after_colon.trim_start();
            if let Some(inner) = val_start.strip_prefix('"') {
                return Some(parse_json_quoted(inner));
            }
        }
        search_from = after_key;
    }
    None
}

fn parse_json_quoted(s: &str) -> String {
    let mut out = String::new();
    let mut chars = s.chars();
    while let Some(ch) = chars.next() {
        match ch {
            '"' => break,
            '\\' => match chars.next() {
                Some('n') => out.push('\n'),
                Some('r') => out.push('\r'),
                Some('t') => out.push('\t'),
                Some('"') => out.push('"'),
                Some('\\') => out.push('\\'),
                Some('/') => out.push('/'),
                Some('b') => out.push('\u{0008}'),
                Some('f') => out.push('\u{000C}'),
                Some('u') => {
                    let mut hex = String::with_capacity(4);
                    for _ in 0..4 {
                        if let Some(h) = chars.next() {
                            hex.push(h);
                        }
                    }
                    if let Ok(code) = u32::from_str_radix(&hex, 16) {
                        if let Some(c) = char::from_u32(code) {
                            out.push(c);
                        }
                    }
                }
                Some(other) => out.push(other),
                None => break,
            },
            c => out.push(c),
        }
    }
    out
}

/// Extract an integer token count field (`promptTokenCount`, `candidatesTokenCount`, `totalTokenCount`).
pub fn extract_json_int_field(json: &str, key: &str) -> Option<i64> {
    let needle = format!("\"{key}\"");
    let idx = json.find(&needle)?;
    let rest = json[idx + needle.len()..].trim_start().strip_prefix(':')?.trim_start();
    let num: String = rest
        .chars()
        .take_while(|c| c.is_ascii_digit() || *c == '-')
        .collect();
    num.parse().ok()
}

/// Classify a Gemini HTTP status + error body into a stable error kind and user-friendly message.
pub fn classify_http_error_json(status_code: i32, body: &str) -> String {
    let lower = body.to_lowercase();
    let (kind, message) = match status_code {
        400 if lower.contains("api key") || lower.contains("api_key_invalid") => (
            "INVALID_KEY",
            "Your Gemini API key appears invalid. Please re-check it in Settings.",
        ),
        400 => (
            "BAD_REQUEST",
            "The request could not be processed by Gemini. Try shortening the question.",
        ),
        401 | 403 => (
            "INVALID_KEY",
            "Authentication failed. Verify your Gemini API key and permissions.",
        ),
        404 => (
            "INVALID_MODEL",
            "The selected Gemini model is unavailable. Please pick another model in Settings.",
        ),
        429 => (
            "RATE_LIMIT",
            "Rate limit reached on Gemini API. Please wait a moment and try again.",
        ),
        500..=599 => (
            "SERVER_ERROR",
            "Gemini servers are temporarily busy. Please try again shortly.",
        ),
        _ => (
            "UNKNOWN",
            "Gemini returned an unexpected error. Please retry or switch to offline mode.",
        ),
    };
    format!("{{\"kind\":{},\"message\":{}}}", json_escape(kind), json_escape(message))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn builds_request_and_extracts_response_fields() {
        let req = build_generate_request_json("Be concise.", "What is BNS 103?", 99_999, 2.5);
        assert!(req.contains("\"maxOutputTokens\":8192"));
        assert!(req.contains("\"temperature\":1.50"));

        let resp = r#"{"candidates":[{"content":{"parts":[{"text":"BNS 103 covers murder.\nIPC 302."}]}}],"usageMetadata":{"totalTokenCount":42}}"#;
        assert_eq!(
            extract_json_string_field(resp, "text").as_deref(),
            Some("BNS 103 covers murder.\nIPC 302.")
        );
        assert_eq!(extract_json_int_field(resp, "totalTokenCount"), Some(42));
        assert!(classify_http_error_json(404, "not found").contains("INVALID_MODEL"));
    }
}
