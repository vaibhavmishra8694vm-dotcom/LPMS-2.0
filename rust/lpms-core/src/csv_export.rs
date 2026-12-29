//! RFC 4180 compliant CSV exporter with spreadsheet formula-injection neutralization
//! (`=`, `+`, `-`, `@`, tab, CR prefixed with `'`) for Cases, Clients, Hearings, and Fee Ledger.

/// Escape a single CSV cell safely per RFC 4180 and neutralize Excel/Sheets formula injection.
pub fn escape_csv_cell(raw: &str) -> String {
    let sanitized = if let Some(first) = raw.chars().next() {
        if matches!(first, '=' | '+' | '-' | '@' | '\t' | '\r') {
            format!("'{raw}")
        } else {
            raw.to_string()
        }
    } else {
        String::new()
    };

    let needs_quote = sanitized.contains(',')
        || sanitized.contains('"')
        || sanitized.contains('\n')
        || sanitized.contains('\r');
    if !needs_quote {
        return sanitized;
    }
    let doubled = sanitized.replace('"', "\"\"");
    format!("\"{doubled}\"")
}

/// Convert TSV rows (with optional header row as first line) into RFC 4180 safe CSV with UTF-8 BOM
/// so Microsoft Excel opens Devanagari/Hindi characters cleanly.
pub fn tsv_to_safe_csv(tsv: &str) -> String {
    let mut out = String::from("\u{FEFF}");
    for (idx, line) in tsv.lines().enumerate() {
        if idx > 0 {
            out.push_str("\r\n");
        }
        for (col_idx, cell) in line.split('\t').enumerate() {
            if col_idx > 0 {
                out.push(',');
            }
            out.push_str(&escape_csv_cell(cell));
        }
    }
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn neutralizes_formula_injection_and_quotes_commas() {
        assert_eq!(escape_csv_cell("=CMD|'/C calc'!A0"), "'=CMD|'/C calc'!A0");
        assert_eq!(escape_csv_cell("District Court, Lucknow"), "\"District Court, Lucknow\"");
        let csv = tsv_to_safe_csv("Case,No\tCourt\nCS 1/26\t=1+1");
        assert!(csv.starts_with('\u{FEFF}'));
        assert!(csv.contains("'=1+1"));
    }
}
