//! Indian court case-number parser and court abbreviation expander/normalizer.
//! Handles formats like `WP(C) 1234/2025`, `CRL.A. 45/2024`, `CS (COMM) 89 of 2026`, `OS 12/2023`.

use crate::json_escape;

struct CourtAbbr {
    abbr: &'static str,
    full: &'static str,
    tier: &'static str,
}

const COURT_ABBRS: &[CourtAbbr] = &[
    CourtAbbr { abbr: "SC", full: "Supreme Court of India", tier: "Apex" },
    CourtAbbr { abbr: "HC", full: "High Court", tier: "Constitutional" },
    CourtAbbr { abbr: "DJ", full: "District & Sessions Judge", tier: "District" },
    CourtAbbr { abbr: "ADJ", full: "Additional District & Sessions Judge", tier: "District" },
    CourtAbbr { abbr: "PDJ", full: "Principal District Judge", tier: "District" },
    CourtAbbr { abbr: "ASJ", full: "Additional Sessions Judge", tier: "Sessions" },
    CourtAbbr { abbr: "CJM", full: "Chief Judicial Magistrate", tier: "Magistrate" },
    CourtAbbr { abbr: "ACJM", full: "Additional Chief Judicial Magistrate", tier: "Magistrate" },
    CourtAbbr { abbr: "CMM", full: "Chief Metropolitan Magistrate", tier: "Magistrate" },
    CourtAbbr { abbr: "ACMM", full: "Additional Chief Metropolitan Magistrate", tier: "Magistrate" },
    CourtAbbr { abbr: "JMFC", full: "Judicial Magistrate First Class", tier: "Magistrate" },
    CourtAbbr { abbr: "MM", full: "Metropolitan Magistrate", tier: "Magistrate" },
    CourtAbbr { abbr: "CJ(SD)", full: "Civil Judge (Senior Division)", tier: "Civil" },
    CourtAbbr { abbr: "CJ(JD)", full: "Civil Judge (Junior Division)", tier: "Civil" },
    CourtAbbr { abbr: "FC", full: "Family Court", tier: "Specialized" },
    CourtAbbr { abbr: "MACT", full: "Motor Accident Claims Tribunal", tier: "Tribunal" },
    CourtAbbr { abbr: "NCLT", full: "National Company Law Tribunal", tier: "Tribunal" },
    CourtAbbr { abbr: "NCLAT", full: "National Company Law Appellate Tribunal", tier: "Tribunal" },
    CourtAbbr { abbr: "DRT", full: "Debt Recovery Tribunal", tier: "Tribunal" },
    CourtAbbr { abbr: "DRAT", full: "Debt Recovery Appellate Tribunal", tier: "Tribunal" },
    CourtAbbr { abbr: "CAT", full: "Central Administrative Tribunal", tier: "Tribunal" },
    CourtAbbr { abbr: "NGT", full: "National Green Tribunal", tier: "Tribunal" },
    CourtAbbr { abbr: "DCDRC", full: "District Consumer Disputes Redressal Commission", tier: "Consumer" },
    CourtAbbr { abbr: "SCDRC", full: "State Consumer Disputes Redressal Commission", tier: "Consumer" },
    CourtAbbr { abbr: "NCDRC", full: "National Consumer Disputes Redressal Commission", tier: "Consumer" },
    CourtAbbr { abbr: "SDM", full: "Sub-Divisional Magistrate", tier: "Executive" },
    CourtAbbr { abbr: "DM", full: "District Magistrate", tier: "Executive" },
    CourtAbbr { abbr: "RERA", full: "Real Estate Regulatory Authority", tier: "Tribunal" },
];

struct CasePrefixMeta {
    prefix: &'static str,
    full_name: &'static str,
    category: &'static str,
}

const CASE_PREFIXES: &[CasePrefixMeta] = &[
    CasePrefixMeta { prefix: "WP(C)", full_name: "Writ Petition (Civil)", category: "Writ" },
    CasePrefixMeta { prefix: "WPC", full_name: "Writ Petition (Civil)", category: "Writ" },
    CasePrefixMeta { prefix: "WP(CRL)", full_name: "Writ Petition (Criminal)", category: "Writ" },
    CasePrefixMeta { prefix: "SLP(C)", full_name: "Special Leave Petition (Civil)", category: "Apex" },
    CasePrefixMeta { prefix: "SLP(CRL)", full_name: "Special Leave Petition (Criminal)", category: "Apex" },
    CasePrefixMeta { prefix: "CRL.A", full_name: "Criminal Appeal", category: "Criminal" },
    CasePrefixMeta { prefix: "CRLA", full_name: "Criminal Appeal", category: "Criminal" },
    CasePrefixMeta { prefix: "CRL.REV", full_name: "Criminal Revision", category: "Criminal" },
    CasePrefixMeta { prefix: "BAIL APPLN", full_name: "Bail Application", category: "Criminal" },
    CasePrefixMeta { prefix: "ABAIL", full_name: "Anticipatory Bail Application", category: "Criminal" },
    CasePrefixMeta { prefix: "CS(COMM)", full_name: "Commercial Civil Suit", category: "Commercial" },
    CasePrefixMeta { prefix: "CS(OS)", full_name: "Original Civil Suit", category: "Civil" },
    CasePrefixMeta { prefix: "CS", full_name: "Civil Suit", category: "Civil" },
    CasePrefixMeta { prefix: "OS", full_name: "Original Suit", category: "Civil" },
    CasePrefixMeta { prefix: "RCA", full_name: "Regular Civil Appeal", category: "Civil" },
    CasePrefixMeta { prefix: "RSA", full_name: "Regular Second Appeal", category: "Civil" },
    CasePrefixMeta { prefix: "FA", full_name: "First Appeal", category: "Civil" },
    CasePrefixMeta { prefix: "EX", full_name: "Execution Petition", category: "Execution" },
    CasePrefixMeta { prefix: "MACT", full_name: "Motor Accident Claim Petition", category: "Tribunal" },
    CasePrefixMeta { prefix: "HMA", full_name: "Hindu Marriage Act Petition", category: "Family" },
    CasePrefixMeta { prefix: "ARB.P", full_name: "Arbitration Petition", category: "Arbitration" },
    CasePrefixMeta { prefix: "OMP", full_name: "Original Misc. Petition (Arbitration)", category: "Arbitration" },
    CasePrefixMeta { prefix: "CC", full_name: "Complaint Case / Criminal Case", category: "Criminal" },
    CasePrefixMeta { prefix: "NI", full_name: "Negotiable Instruments Act Case", category: "Criminal" },
    CasePrefixMeta { prefix: "ST", full_name: "Sessions Trial", category: "Criminal" },
    CasePrefixMeta { prefix: "GT", full_name: "G.R. / Warrant Trial", category: "Criminal" },
    CasePrefixMeta { prefix: "MAT.APP", full_name: "Matrimonial Appeal", category: "Family" },
];

/// Parse an Indian court case number into structured prefix, serial number, year, and category.
pub fn parse_case_number_json(raw: &str) -> String {
    let cleaned = crate::normalize_digits(raw).trim().to_uppercase();
    if cleaned.is_empty() {
        return "{\"valid\":false,\"prefix\":\"\",\"number\":\"\",\"year\":\"\",\"category\":\"Other\",\"fullName\":\"\"}".to_string();
    }

    // Find trailing year (4 digits, 1947..=2099) separated by '/' or 'OF' or '-'
    let normalized = cleaned.replace(" OF ", "/").replace("NO.", " ").replace("NO ", " ");
    let prefix: String;
    let mut number = String::new();
    let mut year = String::new();

    if let Some((left, right)) = normalized.rsplit_once('/') {
        let yr_digits: String = right.trim().chars().take_while(|c| c.is_ascii_digit()).collect();
        if yr_digits.len() == 4 {
            year = yr_digits;
        } else if yr_digits.len() == 2 {
            if let Ok(yy) = yr_digits.parse::<u32>() {
                year = if yy >= 47 { format!("19{yy:02}") } else { format!("20{yy:02}") };
            }
        }
        // Extract last numeric token from left as serial number
        let trimmed_left = left.trim();
        let rev_digits: String = trimmed_left
            .chars()
            .rev()
            .take_while(|c| c.is_ascii_digit())
            .collect();
        if !rev_digits.is_empty() {
            number = rev_digits.chars().rev().collect();
            let cut = trimmed_left.len() - number.len();
            prefix = trimmed_left[..cut].trim().trim_end_matches(&['.', '-', ' '][..]).to_string();
        } else {
            prefix = trimmed_left.to_string();
        }
    } else {
        prefix = normalized.trim().to_string();
    }

    let compact_prefix = prefix.replace(' ', "").replace('.', "");
    let matched = CASE_PREFIXES.iter().find(|m| {
        let mp = m.prefix.replace(' ', "").replace('.', "");
        compact_prefix == mp || compact_prefix.starts_with(&mp)
    });
    let (full_name, category) = matched
        .map(|m| (m.full_name, m.category))
        .unwrap_or(("Court Case", "Other"));

    let valid = !number.is_empty() && !year.is_empty();
    format!(
        "{{\"valid\":{},\"prefix\":{},\"number\":{},\"year\":{},\"category\":{},\"fullName\":{},\"canonical\":{}}}",
        valid,
        json_escape(&prefix),
        json_escape(&number),
        json_escape(&year),
        json_escape(category),
        json_escape(full_name),
        json_escape(&if valid {
            if prefix.is_empty() { format!("{number}/{year}") } else { format!("{prefix} {number}/{year}") }
        } else {
            cleaned
        }),
    )
}

/// Expand a court abbreviation (e.g. `"ACJM"`, `"NCLT"`, `"DRT"`) into its full official name.
pub fn expand_court_abbr_json(input: &str) -> String {
    let q = input.trim().to_uppercase();
    let mut out = String::from("[");
    let mut first = true;
    for c in COURT_ABBRS {
        if !q.is_empty() && !c.abbr.to_uppercase().contains(&q) && !c.full.to_uppercase().contains(&q) {
            continue;
        }
        if !first {
            out.push(',');
        }
        first = false;
        out.push_str(&format!(
            "{{\"abbr\":{},\"full\":{},\"tier\":{}}}",
            json_escape(c.abbr),
            json_escape(c.full),
            json_escape(c.tier)
        ));
    }
    out.push(']');
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_writ_and_commercial_case_numbers() {
        let wp = parse_case_number_json("WP(C) 1234/2025");
        assert!(wp.contains("\"valid\":true"));
        assert!(wp.contains("\"number\":\"1234\""));
        assert!(wp.contains("\"year\":\"2025\""));
        assert!(wp.contains("Writ Petition (Civil)"));

        let cs = parse_case_number_json("CS (COMM) 89 of 26");
        assert!(cs.contains("\"year\":\"2026\""));
        assert!(cs.contains("\"number\":\"89\""));
        assert!(cs.contains("Commercial Civil Suit"));
    }

    #[test]
    fn expands_court_abbreviations() {
        assert!(expand_court_abbr_json("NCLT").contains("National Company Law Tribunal"));
        assert!(expand_court_abbr_json("JMFC").contains("Judicial Magistrate First Class"));
    }
}
