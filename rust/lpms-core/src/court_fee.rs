//! Offline Indian court fee, decree interest (CPC s.34 / NI Act), and maintenance arrear calculator.
//! All estimates are indicative and note that exact state court fee schedules should be checked at filing.

use crate::diary_date::{civil_to_days, parse_strict_iso};
use crate::json_escape;

#[derive(Debug, Clone)]
pub struct CourtFeeEstimate {
    pub state_code: String,
    pub state_label: String,
    pub suit_value: f64,
    pub estimated_fee: f64,
    pub basis: String,
    pub note: String,
}

/// Supported Indian state court fee schedule identifiers.
pub fn state_options_json() -> String {
    let states = [
        ("DEFAULT", "Central / Generic Ad-Valorem (Estimate)"),
        ("UP", "Uttar Pradesh (Court Fees Act, UP)"),
        ("DL", "Delhi (Court Fees Act, Delhi)"),
        ("MH", "Maharashtra (Maharashtra Court Fees Act)"),
        ("KA", "Karnataka (KCFSV Act)"),
        ("MP", "Madhya Pradesh (MP Court Fees)"),
        ("RJ", "Rajasthan (Rajasthan Court Fees)"),
        ("WB", "West Bengal (WB Court Fees)"),
        ("TN", "Tamil Nadu (TNCFSV Act)"),
    ];
    let mut out = String::from("[");
    for (i, (code, label)) in states.iter().enumerate() {
        if i > 0 {
            out.push(',');
        }
        out.push_str(&format!(
            "{{\"code\":{},\"label\":{}}}",
            json_escape(code),
            json_escape(label)
        ));
    }
    out.push(']');
    out
}

/// Estimate ad-valorem civil suit court fee using indicative slab rules per state.
pub fn calculate_court_fee_json(state_code: &str, suit_value_raw: f64) -> String {
    let code = state_code.trim().to_ascii_uppercase();
    let v = if suit_value_raw.is_finite() && suit_value_raw > 0.0 {
        suit_value_raw
    } else {
        0.0
    };

    let (label, fee, basis, note) = match code.as_str() {
        "UP" => {
            let f = up_ad_valorem(v);
            (
                "Uttar Pradesh",
                f,
                "Indicative UP ad-valorem schedule (7.5% above Rs. 1,000 slab taper)",
                "Verify exact slab table and fixed fees (e.g. injunction/declaration) at e-Filing / Stamp Reporter.",
            )
        }
        "DL" => {
            let f = dl_ad_valorem(v);
            (
                "Delhi",
                f,
                "Indicative Delhi ad-valorem slab (~7.5% on first Rs. 1L, tapered above)",
                "Confirm exact schedule under Court Fees (Delhi Amendment) Act before purchase of e-Court fee.",
            )
        }
        "MH" => {
            let f = mh_ad_valorem(v).min(300_000.0);
            (
                "Maharashtra",
                f,
                "Indicative Maharashtra ad-valorem schedule (capped at Rs. 3,00,000)",
                "Check Article 1 Schedule I exemptions and maximum cap under Maharashtra Court Fees Act.",
            )
        }
        "KA" => {
            let f = tiered_percent(v, &[(15_000.0, 0.025), (100_000.0, 0.075), (f64::INFINITY, 0.05)]);
            (
                "Karnataka",
                f,
                "Indicative KCFSV Act tiered estimate (2.5% / 7.5% / 5%)",
                "Verify valuation under specific section of KCFSV Act 1958.",
            )
        }
        "MP" => {
            let f = tiered_percent(v, &[(100_000.0, 0.12), (500_000.0, 0.06), (f64::INFINITY, 0.04)]).min(150_000.0);
            (
                "Madhya Pradesh",
                f,
                "Indicative MP ad-valorem estimate (12% / 6% / 4%, capped at Rs. 1,50,000)",
                "Verify latest MP Court Fees amendment ceiling before filing.",
            )
        }
        "RJ" => {
            let f = tiered_percent(v, &[(50_000.0, 0.05), (500_000.0, 0.04), (f64::INFINITY, 0.02)]);
            (
                "Rajasthan",
                f,
                "Indicative Rajasthan ad-valorem estimate (5% / 4% / 2%)",
                "Verify latest Rajasthan Court Fees and Suits Valuation Act schedule.",
            )
        }
        "WB" => {
            let f = tiered_percent(v, &[(50_000.0, 0.06), (500_000.0, 0.045), (f64::INFINITY, 0.03)]).min(50_000.0);
            (
                "West Bengal",
                f,
                "Indicative WB ad-valorem estimate (6% / 4.5% / 3%, capped at Rs. 50,000)",
                "Check WB Court Fees Act Schedule I for exact statutory cap.",
            )
        }
        "TN" => {
            let f = (v * 0.03).round();
            (
                "Tamil Nadu",
                f,
                "Indicative TN uniform 3% ad-valorem estimate",
                "Confirm TNCFSV Act (Amendment 2017) 3% rate and category-specific fixed fees.",
            )
        }
        _ => {
            let f = tiered_percent(v, &[(50_000.0, 0.075), (500_000.0, 0.05), (f64::INFINITY, 0.03)]);
            (
                "Generic / Central Estimate",
                f,
                "Indicative generic ad-valorem slab (7.5% / 5% / 3%)",
                "Select your state and verify exact court fee with the Filing Section / Stamp Reporter.",
            )
        }
    };

    let rounded = fee.round().max(0.0);
    format!(
        "{{\"stateCode\":{},\"stateLabel\":{},\"suitValue\":{:.2},\"estimatedFee\":{:.0},\"basis\":{},\"note\":{}}}",
        json_escape(if code.is_empty() { "DEFAULT" } else { &code }),
        json_escape(label),
        v,
        rounded,
        json_escape(basis),
        json_escape(note),
    )
}

fn tiered_percent(value: f64, slabs: &[(f64, f64)]) -> f64 {
    let mut remaining = value;
    let mut prev_cap = 0.0;
    let mut total = 0.0;
    for &(cap, rate) in slabs {
        if remaining <= 0.0 {
            break;
        }
        let span = if cap.is_finite() { cap - prev_cap } else { remaining };
        let portion = remaining.min(span);
        total += portion * rate;
        remaining -= portion;
        prev_cap = cap;
    }
    total
}

fn up_ad_valorem(v: f64) -> f64 {
    tiered_percent(
        v,
        &[(1_000.0, 0.075), (50_000.0, 0.075), (500_000.0, 0.055), (f64::INFINITY, 0.035)],
    )
}

fn dl_ad_valorem(v: f64) -> f64 {
    tiered_percent(
        v,
        &[(100_000.0, 0.075), (500_000.0, 0.05), (f64::INFINITY, 0.025)],
    )
}

fn mh_ad_valorem(v: f64) -> f64 {
    tiered_percent(
        v,
        &[(10_000.0, 0.05), (100_000.0, 0.04), (1_000_000.0, 0.025), (f64::INFINITY, 0.01)],
    )
}

/// Calculate simple or annual-compounded decree interest (e.g., CPC s.34 / NI Act s.80/117).
pub fn calculate_interest_json(
    principal_raw: f64,
    annual_rate_pct_raw: f64,
    start_iso: &str,
    end_iso: &str,
    compound: bool,
) -> String {
    let p = if principal_raw.is_finite() && principal_raw > 0.0 { principal_raw } else { 0.0 };
    let r = if annual_rate_pct_raw.is_finite() && annual_rate_pct_raw > 0.0 {
        annual_rate_pct_raw
    } else {
        0.0
    };
    let (Some((y1, m1, d1)), Some((y2, m2, d2))) = (parse_strict_iso(start_iso), parse_strict_iso(end_iso)) else {
        return "{}".to_string();
    };
    let days = (civil_to_days(y2, m2 + 1, d2) - civil_to_days(y1, m1 + 1, d1)).max(0);
    let years = days as f64 / 365.0;
    let interest = if compound {
        p * ((1.0 + r / 100.0).powf(years) - 1.0)
    } else {
        p * (r / 100.0) * years
    };
    let total = p + interest;
    let mode = if compound { "Compound (Annual)" } else { "Simple (CPC s.34)" };
    format!(
        "{{\"principal\":{:.2},\"ratePercent\":{:.2},\"days\":{},\"years\":{:.4},\"mode\":{},\"interest\":{:.2},\"total\":{:.2}}}",
        p,
        r,
        days,
        years,
        json_escape(mode),
        interest,
        total,
    )
}

/// Calculate maintenance / rent arrears across months with optional already-paid deduction.
pub fn calculate_arrears_json(monthly_amount_raw: f64, months: i64, paid_raw: f64) -> String {
    let monthly = if monthly_amount_raw.is_finite() && monthly_amount_raw > 0.0 {
        monthly_amount_raw
    } else {
        0.0
    };
    let m = months.max(0);
    let paid = if paid_raw.is_finite() && paid_raw > 0.0 { paid_raw } else { 0.0 };
    let gross = monthly * m as f64;
    let balance = (gross - paid).max(0.0);
    format!(
        "{{\"monthlyAmount\":{:.2},\"months\":{},\"grossDue\":{:.2},\"alreadyPaid\":{:.2},\"netArrears\":{:.2}}}",
        monthly, m, gross, paid, balance
    )
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn court_fee_calculates_maharashtra_cap() {
        let j = calculate_court_fee_json("MH", 100_000_000.0);
        assert!(j.contains("\"estimatedFee\":300000"), "got {j}");
    }

    #[test]
    fn court_fee_tn_is_three_percent() {
        let j = calculate_court_fee_json("TN", 200_000.0);
        assert!(j.contains("\"estimatedFee\":6000"), "got {j}");
    }

    #[test]
    fn simple_interest_exact_one_year() {
        let j = calculate_interest_json(100_000.0, 12.0, "2025-01-01", "2026-01-01", false);
        assert!(j.contains("\"days\":365"), "got {j}");
        assert!(j.contains("\"interest\":12000.00"), "got {j}");
        assert!(j.contains("\"total\":112000.00"), "got {j}");
    }

    #[test]
    fn arrears_deducts_paid() {
        let j = calculate_arrears_json(15_000.0, 10, 40_000.0);
        assert!(j.contains("\"grossDue\":150000.00"), "got {j}");
        assert!(j.contains("\"netArrears\":110000.00"), "got {j}");
    }
}
