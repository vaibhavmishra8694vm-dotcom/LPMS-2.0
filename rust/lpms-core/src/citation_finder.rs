//! Indian legal citation extractor: AIR, SCC, SCR, INSC neutral citations, and case titles
//! (`X vs. Y`, `X v. Y`, `X v/s Y`, `X बनाम Y`).

use std::collections::HashSet;
use crate::{is_unicode_word_char, normalize_digits};

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct CitationHit {
    pub label: String,
    pub snippet: String,
}

fn starts_with_capital_or_devanagari_letter(word: &str) -> bool {
    match word.chars().next() {
        Some(ch) => {
            ch.is_ascii_uppercase()
                || ('\u{0904}'..='\u{0939}').contains(&ch)
                || ('\u{0958}'..='\u{0961}').contains(&ch)
        }
        None => false,
    }
}

pub fn is_legal_name_abbreviation(word: &str) -> bool {
    let lower = word.to_lowercase();
    if matches!(
        lower.as_str(),
        "ltd." | "pvt." | "ors." | "anr." | "co." | "corp." | "inc." | "govt." | "m/s." | "dr." | "smt." | "shri." | "mr." | "mrs." | "ms." | "hon."
    ) {
        return true;
    }
    let cs: Vec<char> = word.chars().collect();
    if cs.len() == 2 && cs[0].is_ascii_uppercase() && cs[1] == '.' {
        return true;
    }
    word.chars().filter(|&c| c == '.').count() >= 2 && cs.first().map_or(false, char::is_ascii_uppercase)
}

fn is_valid_year_str(s: &str) -> bool {
    if s.len() != 4 {
        return false;
    }
    s.parse::<u32>().map_or(false, |y| (1900..=2100).contains(&y))
}

fn is_reporter_token(tok: &str) -> bool {
    matches!(
        tok.to_ascii_uppercase().as_str(),
        "INSC" | "SCC" | "SCR" | "SCALE" | "DLT" | "MLJ" | "BLJR" | "MHLJ" | "KLT"
            | "ALD" | "ALT" | "GLR" | "BOMCR" | "JT" | "STPL" | "ALLMR" | "MPHT" | "MPLJ" | "ILR"
    )
}

pub fn find_citations(raw_text: &str) -> Vec<CitationHit> {
    let norm = normalize_digits(raw_text);
    let tokens: Vec<&str> = norm.split_whitespace().collect();
    let mut hits = Vec::new();
    let mut seen = HashSet::new();

    let mut push = |label: String, idx: usize, span: usize| {
        let key = label.to_lowercase();
        if !label.is_empty() && seen.insert(key) {
            let a = idx.saturating_sub(4);
            let b = (idx + span + 5).min(tokens.len());
            hits.push(CitationHit { label, snippet: tokens[a..b].join(" ") });
        }
    };

    let mut last_hit_end = 0usize;
    let mut i = 0;
    while i < tokens.len() {
        let t = tokens[i].trim_matches(|c: char| matches!(c, ',' | ';' | ':' | '.' | '\u{0964}' | '\u{0965}'));

        // AIR 2020 SC 123
        if t == "AIR" && i + 3 < tokens.len() && is_valid_year_str(tokens[i + 1]) {
            let court = tokens[i + 2];
            let page = tokens[i + 3].trim_matches(|c: char| !c.is_ascii_digit());
            if !page.is_empty() && court.chars().all(|c| c.is_ascii_alphabetic() || c == '.') {
                push(format!("AIR {} {} {}", tokens[i + 1], court, page), i, 4);
                i += 4;
                last_hit_end = i;
                continue;
            }
        }

        // 2023 INSC 1054 / 2020 SCC 123 / 2019 SCR 45
        if is_valid_year_str(t) && i + 2 < tokens.len() {
            let rep = tokens[i + 1];
            let page = tokens[i + 2].trim_matches(|c: char| !c.is_ascii_digit());
            if is_reporter_token(rep) && !page.is_empty() {
                push(format!("{} {} {}", t, rep.to_ascii_uppercase(), page), i, 3);
                i += 3;
                last_hit_end = i;
                continue;
            }
            // (2020) 5 SCC 123
            if i + 3 < tokens.len() && rep.chars().all(|c| c.is_ascii_digit()) && is_reporter_token(tokens[i + 2]) {
                let p4 = tokens[i + 3].trim_matches(|c: char| !c.is_ascii_digit());
                if !p4.is_empty() {
                    push(format!("({}) {} {} {}", t, rep, tokens[i + 2].to_ascii_uppercase(), p4), i, 4);
                    i += 4;
                    last_hit_end = i;
                    continue;
                }
            }
        }

        // Case names: "X vs. Y", "X v/s Y", "X बनाम Y" (case-insensitive)
        let tl = tokens[i].to_lowercase();
        if matches!(tl.as_str(), "vs." | "vs" | "v." | "v/s" | "बनाम") && i > last_hit_end && i + 1 < tokens.len() {
            let left_word = tokens[i - 1].trim_matches(|c: char| !is_unicode_word_char(c) && c != '.');
            let right_word = tokens[i + 1].trim_matches(|c: char| !is_unicode_word_char(c) && c != '.');
            if starts_with_capital_or_devanagari_letter(left_word)
                && starts_with_capital_or_devanagari_letter(right_word)
            {
                let mut l_start = i - 1;
                while l_start > last_hit_end && i - l_start < 4 {
                    let prev = tokens[l_start - 1];
                    if prev.ends_with('.') && !is_legal_name_abbreviation(prev) {
                        break;
                    }
                    if prev.ends_with([',', ';', ':', '\u{0964}', '\u{0965}']) {
                        break;
                    }
                    if prev.eq_ignore_ascii_case("and") && l_start - 1 == last_hit_end {
                        break;
                    }
                    if starts_with_capital_or_devanagari_letter(prev)
                        || matches!(prev.to_lowercase().as_str(), "of" | "the" | "and" | "&" | "s/o" | "w/o" | "d/o")
                    {
                        l_start -= 1;
                    } else {
                        break;
                    }
                }
                let mut r_end = i + 2;
                while r_end < tokens.len() && r_end - (i + 1) < 4 {
                    let prev = tokens[r_end - 1];
                    if (prev.ends_with('.') && !is_legal_name_abbreviation(prev))
                        || prev.ends_with([',', ';', ':', '\u{0964}', '\u{0965}'])
                    {
                        break;
                    }
                    let cur = tokens[r_end];
                    let next_starts_case = r_end + 1 < tokens.len()
                        && matches!(tokens[r_end + 1].to_lowercase().as_str(), "vs." | "vs" | "v." | "v/s" | "बनाम");
                    let and_starts_case = cur.eq_ignore_ascii_case("and")
                        && r_end + 2 < tokens.len()
                        && matches!(tokens[r_end + 2].to_lowercase().as_str(), "vs." | "vs" | "v." | "v/s" | "बनाम");
                    if next_starts_case || and_starts_case {
                        break;
                    }
                    if starts_with_capital_or_devanagari_letter(cur)
                        || matches!(cur.to_lowercase().as_str(), "of" | "the" | "and" | "&" | "ors." | "anr.")
                    {
                        r_end += 1;
                    } else {
                        break;
                    }
                }
                let label = tokens[l_start..r_end]
                    .join(" ")
                    .trim_matches(|c: char| matches!(c, ',' | ';' | ':' | '\u{0964}' | '\u{0965}'))
                    .to_string();
                push(label, l_start, r_end - l_start);
                i = r_end;
                last_hit_end = i;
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
    fn finds_insc_air_and_uppercase_case_titles() {
        let txt = "Relied on 2023 INSC 1054, AIR 2020 SC 123, STATE OF UP VS. RAMESH and मोहन बनाम राज्य।";
        let labels: Vec<String> = find_citations(txt).into_iter().map(|c| c.label).collect();
        assert!(labels.contains(&"2023 INSC 1054".to_string()));
        assert!(labels.contains(&"AIR 2020 SC 123".to_string()));
        assert!(labels.iter().any(|l| l.contains("STATE OF UP VS. RAMESH")));
        assert!(labels.iter().any(|l| l.contains("मोहन बनाम राज्य")));
    }

    #[test]
    fn ram_dot_is_not_treated_as_abbreviation() {
        assert!(!is_legal_name_abbreviation("Ram."));
        assert!(!is_legal_name_abbreviation("Goa."));
        assert!(is_legal_name_abbreviation("U.P."));
        assert!(is_legal_name_abbreviation("Dr."));
    }
}
