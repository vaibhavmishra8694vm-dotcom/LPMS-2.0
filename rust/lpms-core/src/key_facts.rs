//! Linear-time (ReDoS-free) legal key-facts extractor: monetary amounts, case/FIR numbers, and courts.
//! Fixes `"years 10"` -> `"rs 10"` false matches and broken Hindi `\b` boundaries.

use std::collections::HashSet;
use crate::{is_unicode_word_char, normalize_digits};

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum KeyFactCategory {
    Amount,
    CaseNumber,
    Court,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct KeyFactHit {
    pub category: KeyFactCategory,
    pub label: String,
    pub snippet: String,
}

fn skip_ws(chars: &[char], mut i: usize) -> usize {
    while i < chars.len() && chars[i].is_whitespace() {
        i += 1;
    }
    i
}

fn snippet_at(chars: &[char], s: usize, e: usize) -> String {
    let a = s.saturating_sub(24);
    let b = (e + 28).min(chars.len());
    chars[a..b].iter().collect::<String>().split_whitespace().collect::<Vec<_>>().join(" ")
}

fn match_ci(chars: &[char], i: usize, kw: &str) -> Option<usize> {
    let kc: Vec<char> = kw.chars().collect();
    if i + kc.len() > chars.len() {
        return None;
    }
    for (k, &c) in kc.iter().enumerate() {
        if chars[i + k].to_lowercase().next() != c.to_lowercase().next() {
            return None;
        }
    }
    Some(i + kc.len())
}

fn consume_amount_number(chars: &[char], mut i: usize) -> Option<usize> {
    let start = i;
    if i >= chars.len() || !chars[i].is_ascii_digit() {
        return None;
    }
    while i < chars.len() && (chars[i].is_ascii_digit() || chars[i] == ',') {
        i += 1;
    }
    if i < chars.len() && chars[i] == '.' && i + 1 < chars.len() && chars[i + 1].is_ascii_digit() {
        i += 1;
        while i < chars.len() && chars[i].is_ascii_digit() {
            i += 1;
        }
    }
    let j = skip_ws(chars, i);
    for unit in ["lakhs", "lakh", "lacs", "lac", "crores", "crore", "thousand", "लाख", "करोड़", "करोड", "हजार", "हज़ार"] {
        if let Some(u_end) = match_ci(chars, j, unit) {
            if u_end >= chars.len() || !is_unicode_word_char(chars[u_end]) {
                i = u_end;
                break;
            }
        }
    }
    let k = skip_ws(chars, i);
    if k + 1 < chars.len() && chars[k] == '/' && chars[k + 1] == '-' {
        i = k + 2;
    }
    if i > start { Some(i) } else { None }
}

pub fn extract_facts(raw_text: &str) -> Vec<KeyFactHit> {
    let norm = normalize_digits(raw_text);
    let chars: Vec<char> = norm.chars().collect();
    let n = chars.len();
    let mut hits = Vec::new();
    let mut seen = HashSet::new();

    let mut push_hit = |cat: KeyFactCategory, s: usize, e: usize| {
        let label: String = chars[s..e].iter().collect::<String>().split_whitespace().collect::<Vec<_>>().join(" ");
        let key = format!("{:?}|{}", cat, label.to_lowercase());
        if !label.is_empty() && seen.insert(key) {
            hits.push(KeyFactHit { category: cat, label, snippet: snippet_at(&chars, s, e) });
        }
    };

    let mut i = 0;
    while i < n {
        // 1. Currency prefix amounts (strict word boundary before Rs/INR/रु/रुपये!)
        let prev_is_alpha = i > 0 && chars[i - 1].is_alphabetic();
        if chars[i] == '₹' {
            let s1 = skip_ws(&chars, i + 1);
            if let Some(e) = consume_amount_number(&chars, s1) {
                push_hit(KeyFactCategory::Amount, i, e);
                i = e;
                continue;
            }
        } else if !prev_is_alpha {
            let mut matched_amt = false;
            for pfx in ["rs.", "rs", "inr", "रुपये", "रु."] {
                if let Some(after) = match_ci(&chars, i, pfx) {
                    let s1 = skip_ws(&chars, after);
                    if let Some(e) = consume_amount_number(&chars, s1) {
                        push_hit(KeyFactCategory::Amount, i, e);
                        i = e;
                        matched_amt = true;
                        break;
                    }
                }
            }
            if matched_amt {
                continue;
            }
        }

        // 2. Suffixed unit amounts (e.g. "5 लाख", "2 Crore")
        let prev_ok = i == 0 || !is_unicode_word_char(chars[i - 1]);
        if prev_ok && chars[i].is_ascii_digit() {
            let mut j = i;
            while j < n && (chars[j].is_ascii_digit() || chars[j] == ',') {
                j += 1;
            }
            if j < n && chars[j] == '.' && j + 1 < n && chars[j + 1].is_ascii_digit() {
                j += 1;
                while j < n && chars[j].is_ascii_digit() {
                    j += 1;
                }
            }
            let s1 = skip_ws(&chars, j);
            let mut found_unit = false;
            for unit in ["lakhs", "lakh", "lacs", "lac", "crores", "crore", "लाख", "करोड़", "करोड", "रुपये"] {
                if let Some(u_end) = match_ci(&chars, s1, unit) {
                    if u_end >= n || !is_unicode_word_char(chars[u_end]) {
                        push_hit(KeyFactCategory::Amount, i, u_end);
                        i = u_end;
                        found_unit = true;
                        break;
                    }
                }
            }
            if found_unit {
                continue;
            }
        }

        // 3. Explicit Case / FIR numbers (linear scan — zero backtracking/ReDoS!)
        if prev_ok {
            let mut matched_case = false;
            for pfx in ["fir", "f.i.r.", "crime", "case", "एफआईआर", "प्रकरण क्रमांक", "अपराध क्रमांक"] {
                if let Some(after) = match_ci(&chars, i, pfx) {
                    if after < n && is_unicode_word_char(chars[after]) && !pfx.ends_with('.') {
                        continue;
                    }
                    let mut j = skip_ws(&chars, after);
                    let mut has_label = false;
                    for lbl in ["no.", "no", "number", "सं.", "संख्या", "क्र.", "क्रमांक", "#", ":"] {
                        if let Some(le) = match_ci(&chars, j, lbl) {
                            j = skip_ws(&chars, le);
                            has_label = true;
                            break;
                        }
                    }
                    if !has_label {
                        continue;
                    }
                    let num_start = j;
                    let mut has_digit = false;
                    while j < n && (chars[j].is_ascii_alphanumeric() || matches!(chars[j], '.' | '/' | '-')) {
                        if chars[j].is_ascii_digit() {
                            has_digit = true;
                        }
                        j += 1;
                    }
                    if has_digit && j > num_start {
                        push_hit(KeyFactCategory::CaseNumber, i, j);
                        i = j;
                        matched_case = true;
                        break;
                    }
                }
            }
            if matched_case {
                continue;
            }
        }

        // 4. Courts
        if prev_ok {
            let mut matched_court = false;
            for c_name in [
                "Supreme Court of India",
                "Supreme Court",
                "District and Sessions Court",
                "District & Sessions Court",
                "Family Court",
                "Sessions Court",
                "District Court",
                "High Court",
                "Consumer Commission",
                "Lok Adalat",
                "सर्वोच्च न्यायालय",
                "उच्चतम न्यायालय",
                "उच्च न्यायालय",
                "परिवार न्यायालय",
                "जिला एवं सत्र न्यायालय",
                "सत्र न्यायालय",
                "जिला न्यायालय",
            ] {
                if let Some(ce) = match_ci(&chars, i, c_name) {
                    if ce >= n || !is_unicode_word_char(chars[ce]) {
                        push_hit(KeyFactCategory::Court, i, ce);
                        i = ce;
                        matched_court = true;
                        break;
                    }
                }
            }
            if matched_court {
                continue;
            }
        }

        i += 1;
    }

    hits
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn no_fake_rs_from_years_and_matches_hindi_amounts() {
        let text = "After years 10 and orders 5, the court awarded 5 लाख and ₹25,000/- in FIR No. 123/2024 before Supreme Court.";
        let hits = extract_facts(text);
        let labels: Vec<&str> = hits.iter().map(|h| h.label.as_str()).collect();
        assert!(!labels.iter().any(|l| l.to_lowercase().contains("rs 10")));
        assert!(!labels.iter().any(|l| l.to_lowercase().contains("rs 5")));
        assert!(labels.contains(&"5 लाख"));
        assert!(labels.contains(&"₹25,000/-"));
        assert!(labels.contains(&"FIR No. 123/2024"));
        assert!(labels.contains(&"Supreme Court"));
    }

    #[test]
    fn linear_time_on_adversarial_input() {
        let evil = format!("FIR No. {}a", ".".repeat(500));
        let _ = extract_facts(&evil);
    }
}
