//! Indian court working-days calculator & monthly Monday-first calendar grid builder.
//! Excludes Sundays, 2nd & 4th Saturdays (standard Indian court weekend rule),
//! and any caller-supplied holiday ISO dates (comma/newline separated).

use crate::diary_date::{civil_to_days, days_in_month, days_to_civil, parse_strict_iso, weekday_mon0};
use crate::json_escape;
use std::collections::HashSet;

fn parse_holidays(holidays_csv: &str) -> HashSet<i64> {
    let mut set = HashSet::new();
    for tok in holidays_csv.split(|c| c == ',' || c == '\n' || c == ';') {
        if let Some((y, m0, d)) = parse_strict_iso(tok) {
            set.insert(civil_to_days(y, m0 + 1, d));
        }
    }
    set
}

/// Returns true if the given day falls on a Sunday or 2nd/4th Saturday.
pub fn is_court_weekend(epoch_days: i64) -> bool {
    let wd = weekday_mon0(epoch_days); // Mon=0 .. Sat=5, Sun=6
    if wd == 6 {
        return true;
    }
    if wd == 5 {
        let (_, _, day_of_month) = days_to_civil(epoch_days);
        let sat_index = (day_of_month - 1) / 7 + 1;
        return sat_index == 2 || sat_index == 4;
    }
    false
}

/// Compute court working days between `start_iso` and `end_iso` (inclusive of start, exclusive of end).
pub fn count_working_days_json(start_iso: &str, end_iso: &str, holidays_csv: &str) -> String {
    let (Some((y1, m1, d1)), Some((y2, m2, d2))) = (parse_strict_iso(start_iso), parse_strict_iso(end_iso)) else {
        return "{}".to_string();
    };
    let s = civil_to_days(y1, m1 + 1, d1);
    let e = civil_to_days(y2, m2 + 1, d2);
    if e < s {
        return "{\"totalDays\":0,\"workingDays\":0,\"weekends\":0,\"holidays\":0}".to_string();
    }
    let holidays = parse_holidays(holidays_csv);
    let mut working = 0i64;
    let mut weekends = 0i64;
    let mut hol_hits = 0i64;
    let mut cur = s;
    let max_span = (e - s).min(36_600);
    for _ in 0..max_span {
        if is_court_weekend(cur) {
            weekends += 1;
        } else if holidays.contains(&cur) {
            hol_hits += 1;
        } else {
            working += 1;
        }
        cur += 1;
    }
    format!(
        "{{\"totalDays\":{},\"workingDays\":{},\"weekends\":{},\"holidays\":{}}}",
        max_span, working, weekends, hol_hits
    )
}

/// Add `working_days` court working days to `start_iso` (skipping Sundays, 2nd/4th Sat, and holidays).
pub fn add_working_days_iso(start_iso: &str, working_days: i64, holidays_csv: &str) -> String {
    let Some((y, m0, d)) = parse_strict_iso(start_iso) else {
        return start_iso.trim().to_string();
    };
    let holidays = parse_holidays(holidays_csv);
    let mut cur = civil_to_days(y, m0 + 1, d);
    let mut remaining = working_days.clamp(0, 3650);
    while remaining > 0 {
        cur += 1;
        if !is_court_weekend(cur) && !holidays.contains(&cur) {
            remaining -= 1;
        }
    }
    let (ny, nm, nd) = days_to_civil(cur);
    format!("{ny:04}-{nm:02}-{nd:02}")
}

/// Build a Monday-first calendar grid JSON for `(year, month_zero_based)`.
pub fn month_grid_json(year: i32, month_zero_based: u32) -> String {
    let y = year.clamp(1, 9999);
    let m1 = month_zero_based.min(11) + 1;
    let first_days = civil_to_days(y, m1, 1);
    let leading = weekday_mon0(first_days);
    let dim = days_in_month(y, m1);

    let mut out = String::from("[");
    let mut idx = 0usize;
    for _ in 0..leading {
        if idx > 0 { out.push(','); }
        out.push_str("null");
        idx += 1;
    }
    for d in 1..=dim {
        if idx > 0 { out.push(','); }
        out.push_str(&json_escape(&format!("{y:04}-{m1:02}-{d:02}")));
        idx += 1;
    }
    while idx % 7 != 0 {
        out.push_str(",null");
        idx += 1;
    }
    out.push(']');
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn skips_second_saturday_and_sunday() {
        // 2026-12-12 is 2nd Saturday, 2026-12-13 is Sunday
        let next = add_working_days_iso("2026-12-11", 1, "");
        assert_eq!(next, "2026-12-14");
        let j = count_working_days_json("2026-12-11", "2026-12-15", "");
        assert!(j.contains("\"workingDays\":2"), "got {j}");
        assert!(j.contains("\"weekends\":2"), "got {j}");
    }

    #[test]
    fn respects_custom_holiday() {
        let next = add_working_days_iso("2026-12-11", 1, "2026-12-14");
        assert_eq!(next, "2026-12-15");
    }
}
