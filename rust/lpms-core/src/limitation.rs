//! Offline Indian Limitation Act & statutory filing deadline calculator.
//! Pure deterministic calendar math built on `diary_date` (zero LLM hallucination).

use crate::diary_date::{add_days, days_between, format_full_date, shift_month, days_in_month, parse_parts_clamped, format_iso};

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct LimitationPreset {
    pub id: &'static str,
    pub title: &'static str,
    pub statute: &'static str,
    pub days: Option<i64>,
    pub years: Option<i32>,
    pub notes: &'static str,
}

pub const PRESETS: &[LimitationPreset] = &[
    LimitationPreset {
        id: "ni138_notice",
        title: "NI Act Sec. 138 — Demand Notice",
        statute: "NI Act s.138(b)",
        days: Some(30),
        years: None,
        notes: "From receipt of bank cheque-return memo.",
    },
    LimitationPreset {
        id: "ni138_payment",
        title: "NI Act Sec. 138 — Drawer Payment Window",
        statute: "NI Act s.138(c)",
        days: Some(15),
        years: None,
        notes: "From date of service/receipt of legal demand notice.",
    },
    LimitationPreset {
        id: "ni138_complaint",
        title: "NI Act Sec. 138 — Complaint Filing",
        statute: "NI Act s.142(1)(b)",
        days: Some(30),
        years: None,
        notes: "From expiry of 15-day notice payment window (cause of action).",
    },
    LimitationPreset {
        id: "appeal_district",
        title: "Civil First Appeal (District Court)",
        statute: "Limitation Act Art. 116(b)",
        days: Some(30),
        years: None,
        notes: "From date of decree or order (exclude certified-copy time).",
    },
    LimitationPreset {
        id: "appeal_hc",
        title: "Civil / Regular Appeal (High Court)",
        statute: "Limitation Act Art. 116(a)",
        days: Some(90),
        years: None,
        notes: "From date of decree or order (exclude certified-copy time).",
    },
    LimitationPreset {
        id: "slp_civil",
        title: "Special Leave Petition (SLP — SC)",
        statute: "Limitation Act Art. 133(c)",
        days: Some(90),
        years: None,
        notes: "From date of judgment/order (60 days where leave to appeal was refused).",
    },
    LimitationPreset {
        id: "revision",
        title: "Civil / Criminal Revision",
        statute: "Limitation Act Art. 131",
        days: Some(90),
        years: None,
        notes: "From date of decree, order, or sentence sought to be revised.",
    },
    LimitationPreset {
        id: "review",
        title: "Review of Judgment / Order",
        statute: "Limitation Act Art. 124",
        days: Some(30),
        years: None,
        notes: "From date of decree or order (other than Supreme Court).",
    },
    LimitationPreset {
        id: "crl_appeal_hc",
        title: "Criminal Appeal (High Court)",
        statute: "Limitation Act Art. 115(b)(i)",
        days: Some(60),
        years: None,
        notes: "From date of sentence or order (30 days to any other court).",
    },
    LimitationPreset {
        id: "money_suit",
        title: "Money Recovery / Contract Suit",
        statute: "Limitation Act Art. 19–55",
        days: None,
        years: Some(3),
        notes: "3 years from breach, loan date, or last written acknowledgment.",
    },
    LimitationPreset {
        id: "consumer",
        title: "Consumer Complaint (CPA 2019)",
        statute: "CPA 2019 s.69",
        days: None,
        years: Some(2),
        notes: "2 years from date on which cause of action arose.",
    },
    LimitationPreset {
        id: "possession",
        title: "Immovable Property Possession Suit",
        statute: "Limitation Act Art. 65",
        days: None,
        years: Some(12),
        notes: "12 years from when defendant's possession becomes adverse.",
    },
    LimitationPreset {
        id: "execution",
        title: "Execution of Civil Decree",
        statute: "Limitation Act Art. 136",
        days: None,
        years: Some(12),
        notes: "12 years from when decree/order becomes enforceable.",
    },
];

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct LimitationResult {
    pub preset_id: String,
    pub title: String,
    pub statute: String,
    pub start_iso: String,
    pub deadline_iso: String,
    pub deadline_display: String,
    pub days_remaining: i64,
    pub is_overdue: bool,
    pub excluded_days: i64,
    pub notes: String,
}

fn add_years_clamped(iso_date: &str, years: i32, fallback_year: i32) -> String {
    let (y, m0, d) = parse_parts_clamped(iso_date, fallback_year);
    let (ny, nm0) = shift_month(y, m0, years * 12);
    let max_d = days_in_month(ny, nm0 + 1);
    format_iso(ny, nm0, d.min(max_d))
}

pub fn calculate(
    preset_id: &str,
    start_iso: &str,
    today_iso: &str,
    excluded_days: i64,
    fallback_year: i32,
) -> Option<LimitationResult> {
    let preset = PRESETS.iter().find(|p| p.id == preset_id)?;
    let safe_excluded = excluded_days.max(0);
    let base_deadline = if let Some(d) = preset.days {
        add_days(start_iso, d, fallback_year)
    } else if let Some(yrs) = preset.years {
        add_years_clamped(start_iso, yrs, fallback_year)
    } else {
        start_iso.trim().to_string()
    };
    let final_deadline = if safe_excluded > 0 {
        add_days(&base_deadline, safe_excluded, fallback_year)
    } else {
        base_deadline
    };
    let remaining = days_between(today_iso, &final_deadline, fallback_year);
    Some(LimitationResult {
        preset_id: preset.id.to_string(),
        title: preset.title.to_string(),
        statute: preset.statute.to_string(),
        start_iso: start_iso.trim().to_string(),
        deadline_display: format_full_date(&final_deadline, fallback_year),
        deadline_iso: final_deadline,
        days_remaining: remaining,
        is_overdue: remaining < 0,
        excluded_days: safe_excluded,
        notes: preset.notes.to_string(),
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn calculates_ni138_and_certified_copy_exclusion() {
        let r = calculate("ni138_notice", "2026-01-01", "2026-01-20", 5, 2026).unwrap();
        assert_eq!(r.deadline_iso, "2026-02-05");
        assert_eq!(r.days_remaining, 16);
        assert!(!r.is_overdue);
    }

    #[test]
    fn calculates_leap_day_money_suit_safely() {
        let r = calculate("money_suit", "2024-02-29", "2027-03-01", 0, 2026).unwrap();
        assert_eq!(r.deadline_iso, "2027-02-28");
        assert!(r.is_overdue);
    }
}
