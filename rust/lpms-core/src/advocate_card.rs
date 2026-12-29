//! Complete RFC 2426 vCard 3.0 builder & advocate card formatter ported from `QrCodeGenerator.kt`.

use crate::phone_vcard::truncate_utf8_bytes;
use crate::vcard::escape_vcard;

/// Build a complete RFC 2426 vCard 3.0 payload for an advocate profile,
/// strictly capped to `max_bytes` along valid UTF-8 boundaries.
#[allow(clippy::too_many_arguments)]
pub fn build_advocate_vcard(
    full_name: &str,
    designation: &str,
    mobile: &str,
    alt_mobile: &str,
    email: &str,
    website: &str,
    office_address: &str,
    bar_no: &str,
    max_bytes: usize,
) -> String {
    let mut lines = vec![
        "BEGIN:VCARD".to_string(),
        "VERSION:3.0".to_string(),
    ];
    let fn_clean = if full_name.trim().is_empty() { "Advocate" } else { full_name.trim() };
    lines.push(format!("FN:{}", escape_vcard(fn_clean)));
    if !designation.trim().is_empty() {
        lines.push(format!("TITLE:{}", escape_vcard(designation.trim())));
    }
    if !mobile.trim().is_empty() {
        lines.push(format!("TEL;TYPE=CELL:{}", escape_vcard(&mobile.replace(' ', ""))));
    }
    if !alt_mobile.trim().is_empty() {
        lines.push(format!("TEL;TYPE=WORK:{}", escape_vcard(&alt_mobile.replace(' ', ""))));
    }
    if !email.trim().is_empty() {
        lines.push(format!("EMAIL:{}", escape_vcard(email.trim())));
    }
    if !website.trim().is_empty() {
        lines.push(format!("URL:{}", escape_vcard(website.trim())));
    }
    if !office_address.trim().is_empty() {
        lines.push(format!("ADR;TYPE=WORK:;;{};;;;", escape_vcard(office_address.trim())));
    }
    if !bar_no.trim().is_empty() {
        lines.push(format!("NOTE:Bar Council No. {}", escape_vcard(bar_no.trim())));
    }
    let footer = "END:VCARD";
    let body = lines.join("\n");
    let full = format!("{body}\n{footer}");
    if max_bytes == 0 || full.len() <= max_bytes {
        return full;
    }
    let avail = max_bytes.saturating_sub(footer.len() + 1);
    let truncated = truncate_utf8_bytes(&body, avail);
    let safe_body = truncated.rsplit_once('\n').map(|(a, _)| a).unwrap_or(&truncated);
    format!("{safe_body}\n{footer}")
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn builds_valid_escaped_vcard_within_byte_limit() {
        let vc = build_advocate_vcard(
            "Adv. व. मिश्रा; Sr.", "High Court", "+91 9876543210", "",
            "a@b.in", "https://example.in", "Chamber 4, Lucknow", "UP/1234", 1200,
        );
        assert!(vc.starts_with("BEGIN:VCARD\nVERSION:3.0\n"));
        assert!(vc.contains("\\; Sr."));
        assert!(vc.ends_with("END:VCARD"));
        let tiny = build_advocate_vcard(
            "Adv. मिश्रा", "Advocate", "+919876543210", "", "a@b.in", "", "बहुत लंबा पता लखनऊ उत्तर प्रदेश", "UP1", 90,
        );
        assert!(tiny.len() <= 90, "len={}", tiny.len());
        assert!(tiny.ends_with("END:VCARD"));
    }
}
