//! Indian statutory section/article/order/rule reference extractor.
//! Fixes false positives like "Order dated" -> "Order da" and keeps full Devanagari matras
//! in references such as "धारा 302बी".

use std::collections::HashSet;
use crate::{is_devanagari_combining_mark, is_unicode_word_char};

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct SectionHit {
    pub label: String,
    pub snippet: String,
}

fn is_valid_roman_numeral(s: &str) -> bool {
    if s.is_empty() {
        return false;
    }
    let up = s.to_ascii_uppercase();
    // Common valid Civil Procedure Code Orders: I..LI
    let valid = [
        "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X",
        "XI", "XII", "XIII", "XIV", "XV", "XVI", "XVII", "XVIII", "XIX", "XX",
        "XXI", "XXII", "XXIII", "XXIV", "XXV", "XXVI", "XXVII", "XXVIII", "XXIX", "XXX",
        "XXXI", "XXXII", "XXXIII", "XXXIV", "XXXV", "XXXVI", "XXXVII", "XXXVIII", "XXXIX", "XL",
        "XLI", "XLII", "XLIII", "XLIV", "XLV", "XLVI", "XLVII", "XLVIII", "XLIX", "L", "LI",
    ];
    valid.contains(&up.as_str())
}

fn is_any_digit(c: char) -> bool {
    c.is_ascii_digit() || ('\u{0966}'..='\u{096F}').contains(&c)
}

fn consume_section_number(chars: &[char], mut i: usize) -> Option<usize> {
    let start = i;
    while i < chars.len() && is_any_digit(chars[i]) {
        i += 1;
    }
    if i == start {
        return None;
    }
    // Optional hyphen + letter/Devanagari syllable (e.g. 498-A, 302बी)
    let mut j = i;
    if j < chars.len() && chars[j] == '-' {
        j += 1;
    }
    if j < chars.len() {
        let c = chars[j];
        if c.is_ascii_alphabetic() {
            // Only attach single suffix letter if not continuing into a whole English word
            let next_is_alpha = j + 1 < chars.len() && chars[j + 1].is_ascii_alphabetic();
            if !next_is_alpha {
                i = j + 1;
            }
        } else if ('\u{0905}'..='\u{0939}').contains(&c) {
            let mut k = j + 1;
            while k < chars.len() && is_devanagari_combining_mark(chars[k]) {
                k += 1;
            }
            i = k;
        }
    }
    // Nested sub-clauses: (1)(a)
    while i < chars.len() && chars[i] == '(' {
        let mut k = i + 1;
        let inner_start = k;
        while k < chars.len() && (is_any_digit(chars[k]) || chars[k].is_ascii_alphabetic()) {
            k += 1;
        }
        if k > inner_start && k < chars.len() && chars[k] == ')' {
            i = k + 1;
        } else {
            break;
        }
    }
    Some(i)
}

fn skip_spaces(chars: &[char], mut i: usize) -> usize {
    while i < chars.len() && chars[i].is_whitespace() {
        i += 1;
    }
    i
}

fn matches_keyword_ci(chars: &[char], i: usize, kw: &str) -> Option<usize> {
    let kw_chars: Vec<char> = kw.chars().collect();
    if i + kw_chars.len() > chars.len() {
        return None;
    }
    for (k, &kc) in kw_chars.iter().enumerate() {
        if chars[i + k].to_lowercase().next() != kc.to_lowercase().next() {
            return None;
        }
    }
    let prev_ok = i == 0 || !is_unicode_word_char(chars[i - 1]);
    if !prev_ok {
        return None;
    }
    let end = i + kw_chars.len();
    if !kw.ends_with('.') && end < chars.len() && is_unicode_word_char(chars[end]) {
        return None;
    }
    Some(end)
}

pub fn find_sections(text: &str) -> Vec<SectionHit> {
    let chars: Vec<char> = text.chars().collect();
    let n = chars.len();
    let mut hits = Vec::new();
    let mut seen = HashSet::new();
    let mut i = 0;

    while i < n {
        let mut matched_end: Option<usize> = None;

        // 1. Order <num|roman> [Rule <num>]
        for kw in ["orders", "order"] {
            if let Some(after_kw) = matches_keyword_ci(&chars, i, kw) {
                let s1 = skip_spaces(&chars, after_kw);
                if s1 > after_kw && s1 < n {
                    // Numeric Order
                    if let Some(mut ord_end) = consume_section_number(&chars, s1) {
                        // Optional Rule X
                        let mut r_pos = skip_spaces(&chars, ord_end);
                        if r_pos < n && chars[r_pos] == ',' {
                            r_pos = skip_spaces(&chars, r_pos + 1);
                        }
                        for rkw in ["rules", "rule"] {
                            if let Some(after_r) = matches_keyword_ci(&chars, r_pos, rkw) {
                                let rs = skip_spaces(&chars, after_r);
                                if rs > after_r {
                                    if let Some(r_end) = consume_section_number(&chars, rs) {
                                        ord_end = r_end;
                                        break;
                                    }
                                }
                            }
                        }
                        matched_end = Some(ord_end);
                        break;
                    }
                    // Roman numeral Order (strictly validated + word boundary!)
                    let mut r_end = s1;
                    while r_end < n && chars[r_end].is_ascii_alphabetic() {
                        r_end += 1;
                    }
                    let tok: String = chars[s1..r_end].iter().collect();
                    if is_valid_roman_numeral(&tok) && (r_end >= n || !is_unicode_word_char(chars[r_end])) {
                        let mut ord_end = r_end;
                        let mut r_pos = skip_spaces(&chars, ord_end);
                        if r_pos < n && chars[r_pos] == ',' {
                            r_pos = skip_spaces(&chars, r_pos + 1);
                        }
                        for rkw in ["rules", "rule"] {
                            if let Some(after_r) = matches_keyword_ci(&chars, r_pos, rkw) {
                                let rs = skip_spaces(&chars, after_r);
                                if rs > after_r {
                                    if let Some(r_e) = consume_section_number(&chars, rs) {
                                        ord_end = r_e;
                                        break;
                                    }
                                }
                            }
                        }
                        matched_end = Some(ord_end);
                        break;
                    }
                }
            }
        }

        // 2. Section / Sec. / u/s / s. / Article / Art. / Rule
        if matched_end.is_none() {
            for kw in [
                "sections", "section", "secs.", "sec.", "sec", "u/s", "s.",
                "articles", "article", "arts.", "art.", "art",
                "rules", "rule",
                "धाराएँ", "धाराएं", "उपधारा", "धारा", "अनुच्छेद",
            ] {
                if let Some(after_kw) = matches_keyword_ci(&chars, i, kw) {
                    let s1 = skip_spaces(&chars, after_kw);
                    let need_space = kw != "u/s" && kw != "sec." && kw != "s." && kw != "art.";
                    if (!need_space || s1 > after_kw) && s1 < n {
                        if let Some(end) = consume_section_number(&chars, s1) {
                            matched_end = Some(end);
                            break;
                        }
                    }
                }
            }
        }

        if let Some(end) = matched_end {
            let label: String = chars[i..end]
                .iter()
                .collect::<String>()
                .split_whitespace()
                .collect::<Vec<_>>()
                .join(" ");
            let key = label.to_lowercase();
            if label.chars().count() >= 3 && seen.insert(key) {
                let snip_s = i.saturating_sub(28);
                let snip_e = (end + 36).min(n);
                let snippet: String = chars[snip_s..snip_e]
                    .iter()
                    .collect::<String>()
                    .split_whitespace()
                    .collect::<Vec<_>>()
                    .join(" ");
                hits.push(SectionHit { label, snippet });
            }
            i = end;
        } else {
            i += 1;
        }
    }

    hits
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn rejects_order_dated_false_positives_and_keeps_hindi_matras() {
        let text = "Order dated 12.01.2025 dismissed the plea. Order VII Rule 11(d) applies. Section 498-A and धारा 302बी cited.";
        let hits: Vec<String> = find_sections(text).into_iter().map(|h| h.label).collect();
        assert!(!hits.iter().any(|h| h.to_lowercase().starts_with("order da")));
        assert!(hits.contains(&"Order VII Rule 11(d)".to_string()));
        assert!(hits.contains(&"Section 498-A".to_string()));
        assert!(hits.contains(&"धारा 302बी".to_string()));
    }
}
