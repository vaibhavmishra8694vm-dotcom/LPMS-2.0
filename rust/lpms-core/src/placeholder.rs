//! Single-pass draft template placeholder filler (prevents double-substitution)
//! and UTF-16 span finder for editor highlighting.

use std::collections::HashMap;
use crate::byte_range_to_utf16_inclusive;

#[derive(Debug, Default)]
pub struct PlaceholderValues<'a> {
    pub client_name: &'a str,
    pub client_address: &'a str,
    pub opposite_party: &'a str,
    pub case_number: &'a str,
    pub court: &'a str,
    pub advocate_name: &'a str,
    pub enrolment_no: &'a str,
    pub office_address: &'a str,
    pub date: &'a str,
    pub place: &'a str,
}

pub fn extract_place_hint(office_address: &str) -> String {
    let trimmed = office_address.trim();
    if trimmed.is_empty() {
        return String::new();
    }
    let parts: Vec<&str> = trimmed
        .split([',', '\n'])
        .map(str::trim)
        .filter(|s| !s.is_empty())
        .collect();
    if parts.len() < 2 {
        return String::new();
    }
    for seg in parts.iter().rev() {
        // Strip trailing Indian PIN code (e.g., "Lucknow - 226001" -> "Lucknow")
        let stripped = seg
            .trim_end_matches(|c: char| c.is_ascii_digit() || c == '-' || c.is_whitespace())
            .trim();
        if stripped.chars().any(char::is_alphabetic) && (2..=36).contains(&stripped.chars().count()) {
            return stripped.to_string();
        }
    }
    String::new()
}

/// Single-pass `{{key}}` replacement (trimmed, case-insensitive key lookup).
/// Blank/unknown placeholders stay untouched so the editor keeps them highlighted.
pub fn fill(template_text: &str, v: &PlaceholderValues<'_>) -> String {
    let resolved_place = if v.place.trim().is_empty() {
        extract_place_hint(v.office_address)
    } else {
        v.place.trim().to_string()
    };

    let mut map: HashMap<&str, &str> = HashMap::new();
    map.insert("client_name", v.client_name.trim());
    map.insert("client_address", v.client_address.trim());
    map.insert("opposite_party", v.opposite_party.trim());
    map.insert("case_number", v.case_number.trim());
    map.insert("court", v.court.trim());
    map.insert("advocate_name", v.advocate_name.trim());
    map.insert("enrolment_no", v.enrolment_no.trim());
    map.insert("office_address", v.office_address.trim());
    map.insert("date", v.date.trim());
    map.insert("place", resolved_place.as_str());

    let mut out = String::with_capacity(template_text.len());
    let mut i = 0;
    let bytes = template_text.as_bytes();

    while i < bytes.len() {
        if i + 1 < bytes.len() && bytes[i] == b'{' && bytes[i + 1] == b'{' {
            // Find matching "}}" on same line without nested '{' or '}'
            let mut j = i + 2;
            let mut valid = true;
            while j + 1 < bytes.len() {
                if bytes[j] == b'\n' || bytes[j] == b'{' {
                    valid = false;
                    break;
                }
                if bytes[j] == b'}' && bytes[j + 1] == b'}' {
                    break;
                }
                if bytes[j] == b'}' {
                    valid = false;
                    break;
                }
                j += 1;
            }
            if valid && j + 1 < bytes.len() && bytes[j] == b'}' && bytes[j + 1] == b'}' && j > i + 2 {
                let raw_key = &template_text[i + 2..j];
                let norm_key = raw_key.trim().to_lowercase();
                if let Some(val) = map.get(norm_key.as_str()) {
                    if !val.is_empty() {
                        out.push_str(val);
                        i = j + 2;
                        continue;
                    }
                }
                out.push_str(&template_text[i..j + 2]);
                i = j + 2;
                continue;
            }
        }
        let ch = template_text[i..].chars().next().unwrap();
        out.push(ch);
        i += ch.len_utf8();
    }
    out
}

/// Find placeholder spans as inclusive UTF-16 ranges `(start, end_inclusive)`.
pub fn find_placeholders_utf16(text: &str) -> Vec<(usize, usize)> {
    let mut out = Vec::new();
    let bytes = text.as_bytes();
    let mut i = 0;
    while i + 3 < bytes.len() {
        if bytes[i] == b'{' && bytes[i + 1] == b'{' {
            let mut j = i + 2;
            let mut valid = true;
            while j + 1 < bytes.len() {
                if bytes[j] == b'\n' || bytes[j] == b'{' {
                    valid = false;
                    break;
                }
                if bytes[j] == b'}' && bytes[j + 1] == b'}' {
                    break;
                }
                if bytes[j] == b'}' {
                    valid = false;
                    break;
                }
                j += 1;
            }
            if valid && j + 1 < bytes.len() && bytes[j] == b'}' && bytes[j + 1] == b'}' {
                let inner = &text[i + 2..j];
                if !inner.trim().is_empty() {
                    out.push(byte_range_to_utf16_inclusive(text, i, j + 2));
                }
                i = j + 2;
                continue;
            }
        }
        i += 1;
    }
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn single_pass_prevents_double_substitution() {
        let v = PlaceholderValues {
            client_name: "Test {{date}}",
            date: "29 December 2026",
            ..Default::default()
        };
        let filled = fill("Name: {{client_name}}, Date: {{ DATE }}", &v);
        assert_eq!(filled, "Name: Test {{date}}, Date: 29 December 2026");
    }

    #[test]
    fn extracts_city_without_pin_code() {
        assert_eq!(extract_place_hint("Chamber 4, Lucknow - 226001"), "Lucknow");
    }
}
