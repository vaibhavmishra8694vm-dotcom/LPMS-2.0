//! Existing Kotlin phone formatting, WhatsApp E.164 normalization, and UTF-8 truncation ported to Rust.

/// Normalize a phone number + country code into a clean WhatsApp wa.me digit string.
pub fn build_whatsapp_number(phone: &str, country_code: &str) -> String {
    let cc_digits: String = country_code.chars().filter(|c| c.is_ascii_digit()).collect();
    let cc = if cc_digits.is_empty() { "91" } else { cc_digits.as_str() };
    let local_all: String = phone.chars().filter(|c| c.is_ascii_digit()).collect();
    let local = local_all.trim_start_matches('0');
    if local.is_empty() {
        return String::new();
    }
    if phone.trim().starts_with('+') {
        local_all
    } else if local.len() == 10 && cc == "91" {
        format!("91{local}")
    } else if local.starts_with(cc) && local.len() > 10 {
        local.to_string()
    } else {
        format!("{cc}{local}")
    }
}

/// Format a dialable phone number with its country code prefix (ports `formatPhoneWithCountryCode`).
pub fn format_phone_with_code(country_code: &str, phone: &str) -> String {
    let trimmed = phone.trim();
    if trimmed.is_empty() {
        return String::new();
    }
    if trimmed.starts_with('+') {
        return trimmed.to_string();
    }
    let cc_digits: String = country_code.chars().filter(|c| c.is_ascii_digit()).collect();
    let cc = if cc_digits.is_empty() { "91" } else { cc_digits.as_str() };
    let local: String = trimmed.chars().filter(|c| c.is_ascii_digit()).collect();
    if local.is_empty() {
        return String::new();
    }
    format!("+{cc} {local}")
}

/// Truncate a string strictly along UTF-8 character boundaries so its UTF-8 byte length <= `max_bytes`.
/// Ported from `QrCodeGenerator.kt` to ensure QR payloads never split multi-byte Devanagari chars.
pub fn truncate_utf8_bytes(input: &str, max_bytes: usize) -> String {
    if input.len() <= max_bytes {
        return input.to_string();
    }
    let mut end = 0usize;
    for (idx, ch) in input.char_indices() {
        let next = idx + ch.len_utf8();
        if next > max_bytes {
            break;
        }
        end = next;
    }
    input[..end].to_string()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn normalizes_whatsapp_and_truncates_devanagari() {
        assert_eq!(build_whatsapp_number("9876543210", "+91"), "919876543210");
        assert_eq!(build_whatsapp_number("09876543210", "+91"), "919876543210");
        assert_eq!(build_whatsapp_number("+44 7700 900077", "+91"), "447700900077");
        assert_eq!(format_phone_with_code("+91", "98765-43210"), "+91 9876543210");
        let s = "नमस्ते";
        let t = truncate_utf8_bytes(s, 7);
        assert!(t.len() <= 7);
        assert_eq!(t, "नम");
    }
}
