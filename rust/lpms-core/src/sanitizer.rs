//! Local PII sanitizer for Gemini AI queries.
//! Redacts email addresses and phone numbers (ASCII & Devanagari digits) without crossing newlines,
//! while preserving legal references like "Section 482", years ("2024"), and case numbers ("12345/2024").

const EMAIL_PLACEHOLDER: &str = "[email removed]";
const PHONE_PLACEHOLDER: &str = "[phone removed]";

pub fn sanitize(text: &str, enabled: bool) -> String {
    if !enabled || text.trim().is_empty() {
        return text.to_string();
    }
    let no_emails = redact_emails(text);
    redact_phones(&no_emails)
}

fn is_email_local_char(ch: char) -> bool {
    ch.is_ascii_alphanumeric() || matches!(ch, '.' | '_' | '%' | '+' | '-')
}

fn is_email_domain_char(ch: char) -> bool {
    ch.is_ascii_alphanumeric() || ch == '.' || ch == '-'
}

fn redact_emails(input: &str) -> String {
    let bytes = input.as_bytes();
    let mut out = String::with_capacity(input.len());
    let mut i = 0;

    while i < bytes.len() {
        if bytes[i] == b'@' {
            // Find start of local part inside already-written `out`
            let mut local_start = out.len();
            while local_start > 0 {
                let prev_ch = out[..local_start].chars().next_back().unwrap();
                if is_email_local_char(prev_ch) {
                    local_start -= prev_ch.len_utf8();
                } else {
                    break;
                }
            }
            let local_part = &out[local_start..];
            // Scan domain right after '@'
            let mut d_end = i + 1;
            while d_end < bytes.len() && is_email_domain_char(bytes[d_end] as char) {
                d_end += 1;
            }
            let domain = &input[i + 1..d_end];
            if !local_part.is_empty() && is_valid_domain(domain) {
                out.truncate(local_start);
                out.push_str(EMAIL_PLACEHOLDER);
                i = d_end;
                continue;
            }
        }
        let ch = input[i..].chars().next().unwrap();
        out.push(ch);
        i += ch.len_utf8();
    }
    out
}

fn is_valid_domain(domain: &str) -> bool {
    if domain.contains("..") || domain.starts_with('.') || domain.ends_with('.') {
        return false;
    }
    if let Some(dot) = domain.rfind('.') {
        let tld = &domain[dot + 1..];
        let host = &domain[..dot];
        !host.is_empty() && tld.len() >= 2 && tld.chars().all(|c| c.is_ascii_alphabetic())
    } else {
        false
    }
}

fn is_any_digit(ch: char) -> bool {
    ch.is_ascii_digit() || ('\u{0966}'..='\u{096F}').contains(&ch)
}

fn is_horizontal_phone_sep(ch: char) -> bool {
    matches!(ch, ' ' | '\t' | '\u{00A0}' | '.' | '-')
}

fn is_word_or_slash(ch: char) -> bool {
    ch.is_alphanumeric() || ch == '_' || ch == '/'
}

fn redact_phones(input: &str) -> String {
    let chars: Vec<(usize, char)> = input.char_indices().collect();
    let n = chars.len();
    let mut out = String::with_capacity(input.len());
    let mut i = 0;

    while i < n {
        let (byte_pos, ch) = chars[i];
        let prev_ok = i == 0 || !is_word_or_slash(chars[i - 1].1);
        let can_start = prev_ok && (ch == '+' || ch == '(' || is_any_digit(ch));

        if can_start {
            let mut j = i;
            let has_plus = ch == '+';
            let mut digit_count = 0usize;
            let mut last_digit_end_idx = i;
            let mut saw_slash = false;
            let mut open_parens = 0i32;

            if has_plus {
                j += 1;
            }
            while j < n {
                let c = chars[j].1;
                if is_any_digit(c) {
                    digit_count += 1;
                    last_digit_end_idx = j + 1;
                    j += 1;
                } else if c == '(' && open_parens == 0 && digit_count <= 3 {
                    open_parens += 1;
                    j += 1;
                } else if c == ')' && open_parens == 1 && digit_count >= 2 && digit_count <= 6 {
                    open_parens = 0;
                    j += 1;
                } else if is_horizontal_phone_sep(c) && digit_count > 0 {
                    // Reject crossing newline implicitly since '\n' is not in is_horizontal_phone_sep
                    if j + 1 < n && (is_any_digit(chars[j + 1].1) || chars[j + 1].1 == '(') {
                        j += 1;
                    } else {
                        break;
                    }
                } else {
                    if c == '/' {
                        saw_slash = true;
                    }
                    break;
                }
            }

            let next_ok = last_digit_end_idx >= n || !is_word_or_slash(chars[last_digit_end_idx].1);
            let is_phone = !saw_slash
                && next_ok
                && open_parens == 0
                && ((10..=15).contains(&digit_count) || (has_plus && (8..=15).contains(&digit_count)));

            if is_phone {
                out.push_str(PHONE_PLACEHOLDER);
                i = last_digit_end_idx;
                continue;
            }
        }

        out.push(ch);
        i += 1;
        let _ = byte_pos;
    }

    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn redacts_emails_and_phones_without_crossing_newlines() {
        let s = "Call +91 98 76 54 32 10 or email counsel@example.com about case 12345/2024";
        let cleaned = sanitize(s, true);
        assert!(cleaned.contains("[phone removed]"));
        assert!(cleaned.contains("[email removed]"));
        assert!(cleaned.contains("12345/2024"));

        let multiline = "Para 12345\n67890 continued";
        assert_eq!(sanitize(multiline, true), multiline);
    }

    #[test]
    fn redacts_devanagari_phone() {
        assert_eq!(sanitize("फ़ोन ९८७६५४३२१० है", true), "फ़ोन [phone removed] है");
    }

    #[test]
    fn rejects_double_dot_email() {
        assert_eq!(sanitize("bad..mail@example..com", true), "bad..mail@example..com");
    }
}
