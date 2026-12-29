//! RFC 2426 vCard escaping and UTF-8 codepoint-boundary truncation.

/// Escape a vCard 3.0 property value per RFC 2426 (`\`, `;`, `,`, CRLF/LF -> `\n`).
pub fn escape_vcard(value: &str) -> String {
    let mut out = String::with_capacity(value.len());
    let mut chars = value.chars().peekable();
    while let Some(ch) = chars.next() {
        match ch {
            '\\' => out.push_str("\\\\"),
            '\r' => {
                if chars.peek() == Some(&'\n') {
                    chars.next();
                }
                out.push_str("\\n");
            }
            '\n' => out.push_str("\\n"),
            ';' => out.push_str("\\;"),
            ',' => out.push_str("\\,"),
            other => out.push(other),
        }
    }
    out
}

/// Truncate UTF-8 bytes to at most `max_bytes` without ever splitting a multi-byte character.
pub fn truncate_utf8_bytes(bytes: &[u8], max_bytes: usize) -> &[u8] {
    if bytes.len() <= max_bytes {
        return bytes;
    }
    let mut end = max_bytes;
    while end > 0 && (bytes[end] & 0xC0) == 0x80 {
        end -= 1;
    }
    &bytes[..end]
}

#[derive(Debug, Default)]
pub struct VCardProfile<'a> {
    pub full_name: &'a str,
    pub designation: &'a str,
    pub mobile: &'a str,
    pub alternate_mobile: &'a str,
    pub email: &'a str,
    pub website: &'a str,
    pub office_address: &'a str,
    pub bar_council_no: &'a str,
}

pub fn build_vcard(p: &VCardProfile<'_>) -> String {
    let mut out = String::from("BEGIN:VCARD\nVERSION:3.0\n");
    let fn_val = if p.full_name.trim().is_empty() { "Advocate" } else { p.full_name.trim() };
    out.push_str("FN:");
    out.push_str(&escape_vcard(fn_val));
    out.push('\n');

    if !p.designation.trim().is_empty() {
        out.push_str("TITLE:");
        out.push_str(&escape_vcard(p.designation.trim()));
        out.push('\n');
    }
    if !p.mobile.trim().is_empty() {
        out.push_str("TEL;TYPE=CELL:");
        out.push_str(&escape_vcard(&p.mobile.replace(' ', "")));
        out.push('\n');
    }
    if !p.alternate_mobile.trim().is_empty() {
        out.push_str("TEL;TYPE=WORK:");
        out.push_str(&escape_vcard(&p.alternate_mobile.replace(' ', "")));
        out.push('\n');
    }
    if !p.email.trim().is_empty() {
        out.push_str("EMAIL:");
        out.push_str(&escape_vcard(p.email.trim()));
        out.push('\n');
    }
    if !p.website.trim().is_empty() {
        let w = p.website.trim();
        let lower = w.to_ascii_lowercase();
        let url = if lower.starts_with("http://") || lower.starts_with("https://") {
            w.to_string()
        } else {
            format!("https://{}", w)
        };
        out.push_str("URL:");
        out.push_str(&escape_vcard(&url));
        out.push('\n');
    }
    if !p.office_address.trim().is_empty() {
        let clean = p.office_address.trim().replace("\r\n", ", ").replace('\r', ", ").replace('\n', ", ");
        out.push_str("ADR:;;");
        out.push_str(&escape_vcard(&clean));
        out.push_str(";;;;\n");
    }
    if !p.bar_council_no.trim().is_empty() {
        out.push_str("NOTE:Bar Council No. ");
        out.push_str(&escape_vcard(p.bar_council_no.trim()));
        out.push('\n');
    }
    out.push_str("END:VCARD");
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn prevents_vcard_injection() {
        let p = VCardProfile {
            full_name: "Adv. A\r\nTEL:9999999999",
            office_address: "Chamber 12; High Court, Lucknow",
            ..Default::default()
        };
        let v = build_vcard(&p);
        assert!(v.contains("FN:Adv. A\\nTEL:9999999999\n"));
        assert!(v.contains("ADR:;;Chamber 12\\; High Court\\, Lucknow;;;;\n"));
    }

    #[test]
    fn utf8_truncation_keeps_devanagari_valid() {
        let s = "अधिवक्ता".repeat(20);
        let cut = truncate_utf8_bytes(s.as_bytes(), 10);
        assert!(std::str::from_utf8(cut).is_ok());
        assert!(cut.len() <= 10);
    }
}
