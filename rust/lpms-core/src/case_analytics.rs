//! Chamber-wide case portfolio analytics engine in zero-dependency Rust.
//!
//! Input TSV line format:
//! `caseId\tcaseNumber\tcourt\tcaseType\tstatus\tfilingDateIso\tdisposalDateIso\tnextHearingIso`

use crate::diary_date::{civil_to_days, parse_strict_iso};
use crate::json_escape;
use std::collections::BTreeMap;

fn iso_to_days(iso: &str) -> Option<i64> {
    parse_strict_iso(iso).map(|(y, m0, d)| civil_to_days(y, m0 + 1, d))
}

/// Analyze the advocate's full case portfolio relative to `today_iso`.
/// Computes active/disposed counts, court & case-type breakdowns, average disposal duration,
/// upcoming 7-day & 30-day hearing load, and stale active cases with no upcoming hearing.
pub fn analyze_portfolio_json(cases_tsv: &str, today_iso: &str) -> String {
    let today_days = iso_to_days(today_iso).unwrap_or(0);
    let mut total_cases = 0usize;
    let mut active_cases = 0usize;
    let mut disposed_cases = 0usize;
    let mut upcoming_7 = 0usize;
    let mut upcoming_30 = 0usize;
    let mut stale_active: Vec<(String, String, String)> = Vec::new();
    let mut disposal_durations: Vec<i64> = Vec::new();
    let mut by_court: BTreeMap<String, usize> = BTreeMap::new();
    let mut by_type: BTreeMap<String, usize> = BTreeMap::new();

    for line in cases_tsv.lines() {
        if line.trim().is_empty() {
            continue;
        }
        let cols: Vec<&str> = line.split('\t').collect();
        if cols.len() < 5 {
            continue;
        }
        let id = cols[0].trim();
        let case_no = cols[1].trim();
        let court = cols[2].trim();
        let case_type = cols[3].trim();
        let status = cols[4].trim();
        let filing = cols.get(5).map(|s| s.trim()).unwrap_or("");
        let disposal = cols.get(6).map(|s| s.trim()).unwrap_or("");
        let next_hearing = cols.get(7).map(|s| s.trim()).unwrap_or("");

        total_cases += 1;
        let court_key = if court.is_empty() { "Unspecified Court" } else { court };
        let type_key = if case_type.is_empty() { "Other" } else { case_type };
        *by_court.entry(court_key.to_string()).or_insert(0) += 1;
        *by_type.entry(type_key.to_string()).or_insert(0) += 1;

        if status.eq_ignore_ascii_case("Disposed") {
            disposed_cases += 1;
            if let (Some(fd), Some(dd)) = (iso_to_days(filing), iso_to_days(disposal)) {
                if dd >= fd {
                    disposal_durations.push(dd - fd);
                }
            }
        } else {
            active_cases += 1;
            if let Some(nh) = iso_to_days(next_hearing) {
                let delta = nh - today_days;
                if (0..=7).contains(&delta) {
                    upcoming_7 += 1;
                }
                if (0..=30).contains(&delta) {
                    upcoming_30 += 1;
                }
                if delta < 0 {
                    stale_active.push((
                        id.to_string(),
                        if case_no.is_empty() { format!("Case #{id}") } else { case_no.to_string() },
                        format!("Overdue since {next_hearing}"),
                    ));
                }
            } else {
                stale_active.push((
                    id.to_string(),
                    if case_no.is_empty() { format!("Case #{id}") } else { case_no.to_string() },
                    "No upcoming hearing date".to_string(),
                ));
            }
        }
    }

    let avg_disposal_days = if disposal_durations.is_empty() {
        0i64
    } else {
        let sum: i64 = disposal_durations.iter().sum();
        sum / disposal_durations.len() as i64
    };

    let mut court_vec: Vec<(&String, &usize)> = by_court.iter().collect();
    court_vec.sort_by(|a, b| b.1.cmp(a.1).then_with(|| a.0.cmp(b.0)));
    let mut courts_json = String::from("[");
    for (i, (name, cnt)) in court_vec.iter().take(10).enumerate() {
        if i > 0 {
            courts_json.push(',');
        }
        courts_json.push_str(&format!("{{\"name\":{},\"count\":{}}}", json_escape(name), cnt));
    }
    courts_json.push(']');

    let mut type_vec: Vec<(&String, &usize)> = by_type.iter().collect();
    type_vec.sort_by(|a, b| b.1.cmp(a.1).then_with(|| a.0.cmp(b.0)));
    let mut types_json = String::from("[");
    for (i, (name, cnt)) in type_vec.iter().enumerate() {
        if i > 0 {
            types_json.push(',');
        }
        types_json.push_str(&format!("{{\"name\":{},\"count\":{}}}", json_escape(name), cnt));
    }
    types_json.push(']');

    let mut stale_json = String::from("[");
    for (i, (id, no, reason)) in stale_active.iter().take(20).enumerate() {
        if i > 0 {
            stale_json.push(',');
        }
        stale_json.push_str(&format!(
            "{{\"caseId\":{},\"caseNumber\":{},\"reason\":{}}}",
            json_escape(id),
            json_escape(no),
            json_escape(reason),
        ));
    }
    stale_json.push(']');

    let disposal_rate = if total_cases == 0 {
        0.0
    } else {
        (disposed_cases as f64 / total_cases as f64) * 100.0
    };

    format!(
        "{{\"totalCases\":{},\"activeCases\":{},\"disposedCases\":{},\"disposalRatePct\":{:.1},\"avgDisposalDays\":{},\"upcoming7Days\":{},\"upcoming30Days\":{},\"staleCount\":{},\"byCourt\":{},\"byType\":{},\"staleCases\":{}}}",
        total_cases,
        active_cases,
        disposed_cases,
        disposal_rate,
        avg_disposal_days,
        upcoming_7,
        upcoming_30,
        stale_active.len(),
        courts_json,
        types_json,
        stale_json
    )
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn analyzes_active_disposed_upcoming_and_stale() {
        let tsv = "\
1\tCS 10/2026\tDistrict Court\tCivil\tActive\t2026-01-10\t\t2026-12-31
2\tCR 20/2026\tCJM Court\tCriminal\tActive\t2026-02-01\t\t
3\tWP 30/2025\tHigh Court\tWrit\tDisposed\t2025-01-01\t2025-04-11\t
4\tOS 40/2026\tDistrict Court\tCivil\tActive\t2026-03-01\t\t2026-11-01
";
        let j = analyze_portfolio_json(tsv, "2026-12-29");
        assert!(j.contains("\"totalCases\":4"), "got {j}");
        assert!(j.contains("\"activeCases\":3"), "got {j}");
        assert!(j.contains("\"disposedCases\":1"), "got {j}");
        assert!(j.contains("\"upcoming7Days\":1"), "got {j}");
        assert!(j.contains("\"staleCount\":2"), "got {j}");
        assert!(j.contains("\"avgDisposalDays\":100"), "got {j}");
    }
}
