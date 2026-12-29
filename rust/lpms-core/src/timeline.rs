//! Backreference-free chronological date extractor for English & Hindi legal documents.
//! Supports numeric dates (dd/MM/yyyy, dd-MM-yyyy, yyyy-MM-dd), English & Hindi month names
//! (including nukta variant `फ़रवरी`), and strict calendar validation.

use std::collections::HashSet;
use crate::{diary_date::days_in_month, is_unicode_word_char, normalize_digits};

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct TimelineHit {
    pub label: String,
    pub iso_date: String,
    pub year: i32,
    pub snippet: String,
}

fn month_from_name(name: &str) -> Option<u32> {
    match name.trim_end_matches('.').to_lowercase().as_str() {
        "january" | "jan" | "जनवरी" | "जन" => Some(1),
        "february" | "feb" | "फरवरी" | "फ़रवरी" | "फर" | "फ़र" => Some(2),
        "march" | "mar" | "मार्च" => Some(3),
        "april" | "apr" | "अप्रैल" => Some(4),
        "may" | "मई" => Some(5),
        "june" | "jun" | "जून" => Some(6),
        "july" | "jul" | "जुलाई" => Some(7),
        "august" | "aug" | "अगस्त" => Some(8),
        "september" | "sep" | "sept" | "सितंबर" | "सितम्बर" | "सित" => Some(9),
        "october" | "oct" | "अक्टूबर" | "अक्तूबर" | "अक्टू" => Some(10),
        "november" | "nov" | "नवंबर" | "नवम्बर" | "नव" => Some(11),
        "december" | "dec" | "दिसंबर" | "दिसम्बर" | "दिस" => Some(12),
        _ => None,
    }
}

fn valid_year(y: i32) -> Option<i32> {
    if (1900..=2100).contains(&y) {
        Some(y)
    } else if (0..=99).contains(&y) {
        Some(if y <= 49 { 2000 + y } else { 1900 + y })
    } else {
        None
    }
}

fn is_valid_date(y: i32, m: u32, d: u32) -> bool {
    (1900..=2100).contains(&y) && (1..=12).contains(&m) && d >= 1 && d <= days_in_month(y, m)
}

fn snippet_at(chars: &[char], s: usize, e: usize) -> String {
    let a = s.saturating_sub(24);
    let b = (e + 28).min(chars.len());
    chars[a..b].iter().collect::<String>().split_whitespace().collect::<Vec<_>>().join(" ")
}

fn read_ascii_digits(chars: &[char], mut i: usize) -> (usize, Option<u32>) {
    let start = i;
    while i < chars.len() && chars[i].is_ascii_digit() && i - start < 4 {
        i += 1;
    }
    if i == start {
        return (start, None);
    }
    let val = chars[start..i].iter().collect::<String>().parse::<u32>().ok();
    (i, val)
}

pub fn extract_dates(raw_text: &str) -> Vec<TimelineHit> {
    let norm = normalize_digits(raw_text);
    let chars: Vec<char> = norm.chars().collect();
    let n = chars.len();
    let mut hits = Vec::new();
    let mut seen = HashSet::new();

    let mut i = 0;
    while i < n {
        let prev_ok = i == 0 || (!chars[i - 1].is_ascii_alphanumeric() && chars[i - 1] != '.' && chars[i - 1] != '/');
        if prev_ok && chars[i].is_ascii_digit() {
            let (e1, Some(p1)) = read_ascii_digits(&chars, i) else {
                i += 1;
                continue;
            };
            let len1 = e1 - i;

            // Case A: Numeric dates with identical separators (no regex backreference needed!)
            if e1 < n && matches!(chars[e1], '/' | '-' | '.') {
                let sep = chars[e1];
                let (e2, opt2) = read_ascii_digits(&chars, e1 + 1);
                if let Some(p2) = opt2 {
                    if e2 < n && chars[e2] == sep {
                        let (e3, opt3) = read_ascii_digits(&chars, e2 + 1);
                        if let Some(p3) = opt3 {
                            let next_ok = e3 >= n || !chars[e3].is_ascii_alphanumeric();
                            if next_ok {
                                let candidate = if len1 == 4 && e3 - (e2 + 1) <= 2 {
                                    // yyyy-MM-dd
                                    let y = p1 as i32;
                                    if is_valid_date(y, p2, p3) { Some((y, p2, p3)) } else { None }
                                } else if len1 <= 2 && e2 - (e1 + 1) <= 2 && (e3 - (e2 + 1) == 4 || (sep != '.' && e3 - (e2 + 1) == 2)) {
                                    // dd/MM/yyyy (skip ambiguous dotted 1.2.20 section numbers!)
                                    if let Some(y) = valid_year(p3 as i32) {
                                        if is_valid_date(y, p2, p1) { Some((y, p2, p1)) } else { None }
                                    } else {
                                        None
                                    }
                                } else {
                                    None
                                };
                                if let Some((y, m, d)) = candidate {
                                    let iso = format!("{:04}-{:02}-{:02}", y, m, d);
                                    if seen.insert(iso.clone()) {
                                        let label: String = chars[i..e3].iter().collect();
                                        hits.push(TimelineHit {
                                            label,
                                            iso_date: iso,
                                            year: y,
                                            snippet: snippet_at(&chars, i, e3),
                                        });
                                    }
                                    i = e3;
                                    continue;
                                }
                            }
                        }
                    }
                }
            }

            // Case B: "12 November 2024", "12th November, 2024", "12-Nov-2024", "12 फ़रवरी 2025"
            if len1 <= 2 && (1..=31).contains(&p1) {
                let mut j = e1;
                // Optional ordinal suffix (st, nd, rd, th)
                if j + 1 < n {
                    let suf: String = chars[j..j + 2].iter().collect::<String>().to_ascii_lowercase();
                    if matches!(suf.as_str(), "st" | "nd" | "rd" | "th") {
                        j += 2;
                    }
                }
                if j < n && (chars[j].is_whitespace() || chars[j] == '-') {
                    while j < n && (chars[j].is_whitespace() || chars[j] == '-') {
                        j += 1;
                    }
                    let ms = j;
                    while j < n && (is_unicode_word_char(chars[j]) || chars[j] == '.') {
                        j += 1;
                    }
                    let m_tok: String = chars[ms..j].iter().collect();
                    if let Some(m) = month_from_name(&m_tok) {
                        while j < n && (chars[j].is_whitespace() || chars[j] == ',' || chars[j] == '-') {
                            j += 1;
                        }
                        let (e3, opt_y) = read_ascii_digits(&chars, j);
                        if let Some(raw_y) = opt_y {
                            if e3 - j == 4 && is_valid_date(raw_y as i32, m, p1) {
                                let y = raw_y as i32;
                                let iso = format!("{:04}-{:02}-{:02}", y, m, p1);
                                if seen.insert(iso.clone()) {
                                    let label: String = chars[i..e3].iter().collect();
                                    hits.push(TimelineHit {
                                        label,
                                        iso_date: iso,
                                        year: y,
                                        snippet: snippet_at(&chars, i, e3),
                                    });
                                }
                                i = e3;
                                continue;
                            }
                        }
                    }
                }
            }
        }
        i += 1;
    }

    hits.sort_by(|a, b| a.iso_date.cmp(&b.iso_date));
    hits
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_iso_hindi_nukta_and_ignores_dotted_rule_numbers() {
        let txt = "Rule 1.2.20 states notice was sent on 2024-03-15 and hearing held on 12 फ़रवरी 2025 and 14-Nov-2024.";
        let isos: Vec<String> = extract_dates(txt).into_iter().map(|h| h.iso_date).collect();
        assert_eq!(isos, vec!["2024-03-15", "2024-11-14", "2025-02-12"]);
    }
}
