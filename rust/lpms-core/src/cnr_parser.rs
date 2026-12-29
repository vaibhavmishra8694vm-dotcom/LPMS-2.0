//! Offline e-Courts / CNR / Court Order text parser.
//! Extracts CNR number, Case No., Court, Petitioner/Respondent, Next Hearing Date, and Stage.

use crate::{normalize_digits, split_parties_text, timeline};

#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct ParsedCourtOrder {
    pub cnr: String,
    pub case_number: String,
    pub court: String,
    pub petitioner: String,
    pub respondent: String,
    pub next_hearing_iso: String,
    pub stage: String,
}

fn find_cnr(norm_text: &str) -> String {
    // Indian e-Courts CNR format: 4 letters + 2 letters/digits + 6 digits + 4 year digits = 16 chars
    for tok in norm_text.split(|c: char| !c.is_ascii_alphanumeric()) {
        if tok.len() == 16 {
            let b = tok.as_bytes();
            let prefix_ok = b[..4].iter().all(|c| c.is_ascii_alphabetic());
            let tail_ok = b[6..].iter().all(|c| c.is_ascii_digit());
            if prefix_ok && tail_ok {
                return tok.to_ascii_uppercase();
            }
        }
    }
    String::new()
}

fn value_after_label<'a>(line: &'a str, labels: &[&str]) -> Option<&'a str> {
    let lower = line.to_lowercase();
    for lbl in labels {
        if let Some(pos) = lower.find(lbl) {
            let after = &line[pos + lbl.len()..];
            let trimmed = after.trim_start_matches(|c: char| c == ':' || c == '-' || c.is_whitespace()).trim();
            if !trimmed.is_empty() {
                return Some(trimmed);
            }
        }
    }
    None
}

pub fn parse_order_text(raw: &str) -> ParsedCourtOrder {
    let norm = normalize_digits(raw);
    let mut out = ParsedCourtOrder::default();
    out.cnr = find_cnr(&norm);

    for raw_line in norm.lines() {
        let line = raw_line.trim();
        if line.is_empty() {
            continue;
        }

        if out.case_number.is_empty() {
            if let Some(v) = value_after_label(
                line,
                &["case no.", "case no", "case number", "registration no.", "filing no.", "प्रकरण क्रमांक", "वाद संख्या"],
            ) {
                out.case_number = v.split("  ").next().unwrap_or(v).trim().to_string();
            }
        }

        if out.court.is_empty() {
            if let Some(v) = value_after_label(line, &["court name", "court", "before", "in the court of", "न्यायालय"]) {
                out.court = v.trim().to_string();
            }
        }

        if out.stage.is_empty() {
            if let Some(v) = value_after_label(line, &["purpose of hearing", "case stage", "stage", "purpose", "स्थिति", "अग्रिम कार्यवाही"]) {
                out.stage = v.trim().to_string();
            }
        }

        if out.next_hearing_iso.is_empty() {
            if let Some(v) = value_after_label(
                line,
                &["next hearing date", "next date of hearing", "next date", "hearing date", "listed on", "अगली तारीख", "अग्रिम तिथि"],
            ) {
                if let Some(hit) = timeline::extract_dates(v).first() {
                    out.next_hearing_iso = hit.iso_date.clone();
                }
            }
        }

        if out.petitioner.is_empty() && out.respondent.is_empty() {
            let candidate = value_after_label(line, &["parties", "case title", "title", "पक्षकार"]).unwrap_or(line);
            let lower = candidate.to_lowercase();
            if lower.contains(" vs ") || lower.contains(" vs. ") || lower.contains(" v/s ") || candidate.contains("बनाम") {
                let (p, r) = if let Some(pos) = candidate.find("बनाम") {
                    (
                        candidate[..pos].trim().to_string(),
                        candidate[pos + "बनाम".len()..].trim().to_string(),
                    )
                } else {
                    split_parties_text(candidate)
                };
                if !p.is_empty() {
                    out.petitioner = p;
                    out.respondent = r;
                }
            }
        }
    }

    // Fallback: pick latest date in text if no labeled next-hearing line existed
    if out.next_hearing_iso.is_empty() {
        if let Some(last) = timeline::extract_dates(&norm).last() {
            out.next_hearing_iso = last.iso_date.clone();
        }
    }

    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_ecourts_status_snippet() {
        let sample = "\
CNR Number: UPHC010123452024
Case No.: WPIL 456/2024
Court Name: Allahabad High Court
Parties: Ramesh Kumar vs. State of UP
Stage: Final Arguments
Next Hearing Date: 15-01-2027";
        let p = parse_order_text(sample);
        assert_eq!(p.cnr, "UPHC010123452024");
        assert_eq!(p.case_number, "WPIL 456/2024");
        assert_eq!(p.court, "Allahabad High Court");
        assert_eq!(p.petitioner, "Ramesh Kumar");
        assert_eq!(p.respondent, "State of UP");
        assert_eq!(p.stage, "Final Arguments");
        assert_eq!(p.next_hearing_iso, "2027-01-15");
    }
}
