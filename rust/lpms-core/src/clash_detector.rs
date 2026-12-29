//! Same-day court clash / overlap detector for Indian advocate diaries.
//!
//! Accepts TSV lines: `caseId\tcaseNumber\tcourt\tstage\tparties`
//! Normalizes court names (case, whitespace, punctuation) and reports:
//! - `HIGH` clash when hearings are listed across 2+ distinct courts on the same day.
//! - `MEDIUM` load alert when 4+ hearings are listed inside the same court.

use crate::json_escape;
use std::collections::BTreeMap;

fn normalize_court_key(raw: &str) -> String {
    let mut out = String::with_capacity(raw.len());
    let mut prev_space = true;
    for ch in raw.chars() {
        if ch.is_alphanumeric() {
            for lc in ch.to_lowercase() {
                out.push(lc);
            }
            prev_space = false;
        } else if !prev_space {
            out.push(' ');
            prev_space = true;
        }
    }
    out.trim().to_string()
}

pub fn detect_clashes_json(hearings_tsv: &str) -> String {
    let mut courts: BTreeMap<String, (String, Vec<String>)> = BTreeMap::new();
    let mut total_hearings: usize = 0;

    for line in hearings_tsv.lines() {
        let trimmed = line.trim();
        if trimmed.is_empty() {
            continue;
        }
        let cols: Vec<&str> = line.split('\t').collect();
        if cols.len() < 3 {
            continue;
        }
        let case_no = cols[1].trim();
        let court_raw = cols[2].trim();
        let parties = cols.get(4).map(|s| s.trim()).unwrap_or("");
        total_hearings += 1;

        let display_court = if court_raw.is_empty() {
            "Court Not Specified"
        } else {
            court_raw
        };
        let key = if court_raw.is_empty() {
            "__unspecified__".to_string()
        } else {
            normalize_court_key(court_raw)
        };
        let label = if !case_no.is_empty() {
            case_no.to_string()
        } else if !parties.is_empty() {
            parties.to_string()
        } else {
            format!("Case #{}", cols[0].trim())
        };
        let entry = courts
            .entry(key)
            .or_insert_with(|| (display_court.to_string(), Vec::new()));
        entry.1.push(label);
    }

    let named_court_count = courts.keys().filter(|k| *k != "__unspecified__").count();
    let (severity, summary) = if named_court_count >= 2 {
        (
            "HIGH",
            format!(
                "Clash alert: {total_hearings} hearings across {named_court_count} different courts. Consider assigning a junior/proxy counsel or requesting pass-over."
            ),
        )
    } else if total_hearings >= 4 {
        (
            "MEDIUM",
            format!(
                "Heavy board: {total_hearings} hearings listed in the same court today."
            ),
        )
    } else {
        ("NONE", String::new())
    };

    let mut groups_json = String::from("[");
    for (i, (_, (name, cases))) in courts.iter().enumerate() {
        if i > 0 {
            groups_json.push(',');
        }
        let mut cases_arr = String::from("[");
        for (j, c) in cases.iter().enumerate() {
            if j > 0 {
                cases_arr.push(',');
            }
            cases_arr.push_str(&json_escape(c));
        }
        cases_arr.push(']');
        groups_json.push_str(&format!(
            "{{\"court\":{},\"count\":{},\"cases\":{}}}",
            json_escape(name),
            cases.len(),
            cases_arr
        ));
    }
    groups_json.push(']');

    format!(
        "{{\"severity\":{},\"totalHearings\":{},\"distinctCourts\":{},\"summary\":{},\"groups\":{}}}",
        json_escape(severity),
        total_hearings,
        named_court_count,
        json_escape(&summary),
        groups_json
    )
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn detects_multi_court_clash() {
        let tsv = "1\tCS 12/2026\tDistrict Court, Lucknow\tArguments\tA vs B\n2\tCR 99/2025\tACJM-II, Lucknow\tEvidence\tState vs C\n";
        let j = detect_clashes_json(tsv);
        assert!(j.contains("\"severity\":\"HIGH\""), "got {j}");
        assert!(j.contains("\"distinctCourts\":2"), "got {j}");
    }

    #[test]
    fn groups_same_court_case_insensitively() {
        let tsv = "1\tCS 12/2026\tCivil Judge (SD)\tArgs\tA vs B\n2\tCS 14/2026\tcivil judge sd\tNotice\tC vs D\n";
        let j = detect_clashes_json(tsv);
        assert!(j.contains("\"severity\":\"NONE\""), "got {j}");
        assert!(j.contains("\"distinctCourts\":1"), "got {j}");
    }
}
