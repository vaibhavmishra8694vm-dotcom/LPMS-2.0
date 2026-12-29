//! Existing Kotlin utilities ported to Rust:
//! - `compute_next_paragraph_number` (from `DraftEditorScreen.kt`)
//! - `build_safe_pdf_file_name` (from `CaseExporter.kt`)
//! - `days_between_iso` & `format_table_date` (from `DiaryDate.kt`)

use crate::diary_date::{civil_to_days, parse_strict_iso};

/// Scan draft text for leading numbered paragraphs (`1. `, `2) `, etc.) and return next number.
pub fn compute_next_paragraph_number(body: &str) -> i32 {
    let mut max_num = 0i32;
    for line in body.lines() {
        let trimmed = line.trim_start();
        let digits_len = trimmed.bytes().take_while(|b| b.is_ascii_digit()).count();
        if digits_len == 0 || digits_len > 4 {
            continue;
        }
        let rest = &trimmed[digits_len..];
        let mut chars = rest.chars();
        if let Some(delim) = chars.next() {
            if delim == '.' || delim == ')' {
                let next_ok = chars.next().map(|c| c == ' ' || c == '\t').unwrap_or(true);
                if next_ok {
                    if let Ok(n) = trimmed[..digits_len].parse::<i32>() {
                        max_num = max_num.max(n);
                    }
                }
            }
        }
    }
    max_num + 1
}

/// Build a safe filesystem PDF filename for a case (`LPMS_<safe>.pdf`).
pub fn build_safe_pdf_file_name(case_number: &str, case_id: i64) -> String {
    let base = if case_number.trim().is_empty() {
        format!("case_{case_id}")
    } else {
        case_number.to_string()
    };
    let safe: String = base
        .chars()
        .map(|c| if c.is_ascii_alphanumeric() || c == '_' || c == '-' { c } else { '_' })
        .take(48)
        .collect();
    format!("LPMS_{safe}.pdf")
}

/// Exact UTC day difference (`end_iso - start_iso`), returning 0 if either input is invalid.
pub fn days_between_iso(start_iso: &str, end_iso: &str) -> i64 {
    match (parse_strict_iso(start_iso), parse_strict_iso(end_iso)) {
        (Some((y1, m1, d1)), Some((y2, m2, d2))) => {
            civil_to_days(y2, m2 + 1, d2) - civil_to_days(y1, m1 + 1, d1)
        }
        _ => 0,
    }
}

/// Format an ISO date `YYYY-MM-DD` as compact diary table date `dd/MM/yy`.
pub fn format_table_date(iso_date: &str) -> String {
    match parse_strict_iso(iso_date) {
        Some((y, m, d)) => format!("{d:02}/{:02}/{:02}", m + 1, y.rem_euclid(100)),
        None => iso_date.trim().to_string(),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn computes_paragraph_number_and_safe_filename() {
        assert_eq!(compute_next_paragraph_number("Intro\n1. First\n2) Second\nText"), 3);
        assert_eq!(compute_next_paragraph_number("No numbered paras"), 1);
        assert_eq!(build_safe_pdf_file_name("CS/12 2026?", 7), "LPMS_CS_12_2026_.pdf");
        assert_eq!(build_safe_pdf_file_name("", 99), "LPMS_case_99.pdf");
    }

    #[test]
    fn computes_days_between_and_table_date() {
        assert_eq!(days_between_iso("2024-02-28", "2024-03-01"), 2);
        assert_eq!(format_table_date("2026-12-29"), "29/12/26");
    }
}
