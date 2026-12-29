//! Strict proleptic Gregorian calendar math for LPMS Case Diary.
//! Fixes lenient Calendar rollover, untrimmed inputs, and hardcoded 2026 fallback.

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct DiaryDateHeaderInfo {
    pub iso_date: String,
    pub year: i32,
    /// 0-based month (0 = January .. 11 = December) to match existing Kotlin DiaryDate API.
    pub month_zero_based: u32,
    pub day_of_month: u32,
    pub weekday_name: String,
    pub month_year_upper: String,
    pub week_of_year: u32,
    pub day_of_year: u32,
}

const MONTH_NAMES: [&str; 12] = [
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December",
];

const WEEKDAY_NAMES: [&str; 7] = [
    "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday",
];

pub fn is_leap_year(year: i32) -> bool {
    (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)
}

pub fn days_in_month(year: i32, month_one_based: u32) -> u32 {
    match month_one_based {
        1 | 3 | 5 | 7 | 8 | 10 | 12 => 31,
        4 | 6 | 9 | 11 => 30,
        2 => if is_leap_year(year) { 29 } else { 28 },
        _ => 31,
    }
}

/// Convert (year, month 1..=12, day 1..=31) to days since Unix epoch (1970-01-01).
/// Howard Hinnant's exact civil_to_days algorithm.
pub fn civil_to_days(year: i32, month_one_based: u32, day: u32) -> i64 {
    let m = month_one_based as i64;
    let d = day as i64;
    let y = (year as i64) - if m <= 2 { 1 } else { 0 };
    let era = if y >= 0 { y } else { y - 399 } / 400;
    let yoe = (y - era * 400) as u64;
    let mp = if m > 2 { m - 3 } else { m + 9 } as u64;
    let doy = (153 * mp + 2) / 5 + d as u64 - 1;
    let doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
    era * 146_097 + doe as i64 - 719_468
}

/// Convert days since Unix epoch to (year, month 1..=12, day 1..=31).
pub fn days_to_civil(z: i64) -> (i32, u32, u32) {
    let z = z + 719_468;
    let era = if z >= 0 { z } else { z - 146_096 } / 146_097;
    let doe = (z - era * 146_097) as u64;
    let yoe = (doe - doe / 1460 + doe / 36524 - doe / 146_096) / 365;
    let y = yoe as i64 + era * 400;
    let doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
    let mp = (5 * doy + 2) / 153;
    let d = doy - (153 * mp + 2) / 5 + 1;
    let m = if mp < 10 { mp + 3 } else { mp - 9 };
    let year = (y + if m <= 2 { 1 } else { 0 }) as i32;
    (year, m as u32, d as u32)
}

/// Day of week Monday = 0 .. Sunday = 6 (1970-01-01 was Thursday = 3).
pub fn weekday_mon0(epoch_days: i64) -> usize {
    (((epoch_days + 3) % 7 + 7) % 7) as usize
}

pub fn format_iso(year: i32, month_zero_based: u32, day: u32) -> String {
    let m = month_zero_based.min(11) + 1;
    let max_d = days_in_month(year, m);
    let d = day.clamp(1, max_d);
    format!("{:04}-{:02}-{:02}", year, m, d)
}

/// Strictly parse an ISO date string ("yyyy-MM-dd") trimming whitespace.
/// Returns `None` on malformed or out-of-range dates (e.g. "2026-02-30").
pub fn parse_strict_iso(iso_date: &str) -> Option<(i32, u32, u32)> {
    let cleaned = iso_date.trim();
    let mut parts = cleaned.split('-');
    let y_str = parts.next()?.trim();
    let m_str = parts.next()?.trim();
    let d_str = parts.next()?.trim();
    if parts.next().is_some() {
        return None;
    }
    let year: i32 = y_str.parse().ok()?;
    let month: u32 = m_str.parse().ok()?;
    let day: u32 = d_str.parse().ok()?;
    if !(1..=9999).contains(&year) || !(1..=12).contains(&month) {
        return None;
    }
    let max_d = days_in_month(year, month);
    if !(1..=max_d).contains(&day) {
        return None;
    }
    Some((year, month - 1, day))
}

/// Clamping parser matching Kotlin `DiaryDate.parseParts` (returns `(year, monthZeroBased, day)`).
pub fn parse_parts_clamped(iso_date: &str, fallback_year: i32) -> (i32, u32, u32) {
    let cleaned = iso_date.trim();
    let parts: Vec<&str> = cleaned.split('-').collect();
    if parts.len() != 3 {
        return (fallback_year.clamp(1, 9999), 0, 1);
    }
    let year = parts[0].trim().parse::<i32>().unwrap_or(fallback_year).clamp(1, 9999);
    let month_zero = parts[1].trim().parse::<i32>().unwrap_or(1).clamp(1, 12) as u32 - 1;
    let max_day = days_in_month(year, month_zero + 1);
    let day = parts[2].trim().parse::<i32>().unwrap_or(1).clamp(1, max_day as i32) as u32;
    (year, month_zero, day)
}

pub fn day_of_year(year: i32, month_zero_based: u32, day: u32) -> u32 {
    let start = civil_to_days(year, 1, 1);
    let cur = civil_to_days(year, month_zero_based + 1, day);
    (cur - start + 1) as u32
}

/// ISO-8601 week number (Monday first day, min 4 days in week 1).
pub fn iso_week_number(year: i32, month_zero_based: u32, day: u32) -> u32 {
    let days = civil_to_days(year, month_zero_based + 1, day);
    let dow_mon0 = weekday_mon0(days) as i64;
    let thu_days = days + (3 - dow_mon0);
    let (thu_year, _, _) = days_to_civil(thu_days);
    let jan1_days = civil_to_days(thu_year, 1, 1);
    ((thu_days - jan1_days) / 7 + 1) as u32
}

pub fn header_info(iso_date: &str, fallback_year: i32) -> DiaryDateHeaderInfo {
    let (year, month_zero, day) = parse_parts_clamped(iso_date, fallback_year);
    let epoch_days = civil_to_days(year, month_zero + 1, day);
    let wd = WEEKDAY_NAMES[weekday_mon0(epoch_days)].to_string();
    let my_upper = format!("{} {}", MONTH_NAMES[month_zero as usize].to_uppercase(), year);
    DiaryDateHeaderInfo {
        iso_date: format_iso(year, month_zero, day),
        year,
        month_zero_based: month_zero,
        day_of_month: day,
        weekday_name: wd,
        month_year_upper: my_upper,
        week_of_year: iso_week_number(year, month_zero, day),
        day_of_year: day_of_year(year, month_zero, day),
    }
}

pub fn add_days(iso_date: &str, delta_days: i64, fallback_year: i32) -> String {
    let (y, m0, d) = parse_parts_clamped(iso_date, fallback_year);
    let next = civil_to_days(y, m0 + 1, d) + delta_days;
    let (ny, nm1, nd) = days_to_civil(next);
    format_iso(ny, nm1 - 1, nd)
}

pub fn days_between(start_iso: &str, end_iso: &str, fallback_year: i32) -> i64 {
    let (sy, sm0, sd) = parse_parts_clamped(start_iso, fallback_year);
    let (ey, em0, ed) = parse_parts_clamped(end_iso, fallback_year);
    civil_to_days(ey, em0 + 1, ed) - civil_to_days(sy, sm0 + 1, sd)
}

pub fn format_full_date(iso_date: &str, fallback_year: i32) -> String {
    let (y, m0, d) = parse_parts_clamped(iso_date, fallback_year);
    format!("{:02} {} {:04}", d, MONTH_NAMES[m0 as usize], y)
}

pub fn shift_month(year: i32, month_zero_based: u32, delta_months: i32) -> (i32, u32) {
    let total = year as i64 * 12 + month_zero_based as i64 + delta_months as i64;
    let ny = total.div_euclid(12) as i32;
    let nm0 = total.rem_euclid(12) as u32;
    (ny, nm0)
}

pub fn build_month_grid_monday_first(year: i32, month_zero_based: u32) -> Vec<Option<String>> {
    let m1 = month_zero_based.min(11) + 1;
    let first_days = civil_to_days(year, m1, 1);
    let leading = weekday_mon0(first_days);
    let total_days = days_in_month(year, m1) as usize;
    let mut grid: Vec<Option<String>> = Vec::with_capacity(42);
    for _ in 0..leading {
        grid.push(None);
    }
    for d in 1..=total_days {
        grid.push(Some(format_iso(year, month_zero_based, d as u32)));
    }
    while grid.len() % 7 != 0 {
        grid.push(None);
    }
    grid
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn strict_iso_rejects_invalid_calendar_dates() {
        assert_eq!(parse_strict_iso(" 2026-11-21 "), Some((2026, 10, 21)));
        assert_eq!(parse_strict_iso("2026-02-30"), None);
        assert_eq!(parse_strict_iso("2024-02-29"), Some((2024, 1, 29)));
        assert_eq!(parse_strict_iso("2026-02-29"), None);
        assert_eq!(parse_strict_iso("bad-date"), None);
    }

    #[test]
    fn clamped_header_normalizes_iso() {
        let info = header_info("2026-02-30", 2026);
        assert_eq!(info.iso_date, "2026-02-28");
        assert_eq!(info.month_zero_based, 1);
        assert_eq!(info.day_of_month, 28);
        assert_eq!(info.weekday_name, "Saturday");
    }

    #[test]
    fn add_and_diff_roundtrip() {
        assert_eq!(add_days("2024-02-28", 1, 2024), "2024-02-29");
        assert_eq!(add_days("2024-02-29", 1, 2024), "2024-03-01");
        assert_eq!(days_between("2026-01-01", "2026-01-31", 2026), 30);
    }

    #[test]
    fn shift_month_negative() {
        assert_eq!(shift_month(2026, 0, -1), (2025, 11));
        assert_eq!(shift_month(2026, 11, 2), (2027, 1));
    }

    #[test]
    fn month_grid_monday_first() {
        // 2026-11-01 is Sunday (leading = 6)
        let grid = build_month_grid_monday_first(2026, 10);
        assert_eq!(grid.len() % 7, 0);
        assert!(grid[..6].iter().all(|c| c.is_none()));
        assert_eq!(grid[6].as_deref(), Some("2026-11-01"));
    }
}
