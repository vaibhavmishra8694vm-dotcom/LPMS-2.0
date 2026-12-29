//! Search query parser, SQLite FTS4 query builder (quote-safe!), BM25 `matchinfo('pcnalx')`
//! scorer using unsigned `u32` little-endian reads, and UTF-16 highlight range finder.

use crate::{byte_range_to_utf16_inclusive, is_unicode_word_char, normalize_digits};

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ParsedSearchQuery {
    pub phrases: Vec<String>,
    pub terms: Vec<String>,
}

impl ParsedSearchQuery {
    pub fn is_empty(&self) -> bool {
        self.phrases.is_empty() && self.terms.is_empty()
    }
}

pub fn parse_query(raw_query: &str) -> ParsedSearchQuery {
    let trimmed = raw_query.trim();
    if trimmed.is_empty() {
        return ParsedSearchQuery { phrases: Vec::new(), terms: Vec::new() };
    }

    let mut phrases: Vec<String> = Vec::new();
    let mut remainder = String::with_capacity(trimmed.len());
    let chars: Vec<char> = trimmed.chars().collect();
    let mut i = 0;

    while i < chars.len() {
        let ch = chars[i];
        if matches!(ch, '"' | '“') {
            if let Some(end_rel) = chars[i + 1..].iter().position(|&c| matches!(c, '"' | '”')) {
                let phrase: String = chars[i + 1..i + 1 + end_rel].iter().collect();
                let cleaned = phrase.split_whitespace().collect::<Vec<_>>().join(" ");
                if !cleaned.is_empty()
                    && !phrases.iter().any(|p| p.to_lowercase() == cleaned.to_lowercase())
                {
                    phrases.push(cleaned);
                }
                i = i + 1 + end_rel + 1;
                remainder.push(' ');
                continue;
            }
        }
        if !matches!(ch, '"' | '“' | '”') {
            remainder.push(ch);
        }
        i += 1;
    }

    let mut terms: Vec<String> = Vec::new();
    for tok in remainder.split(|c: char| !is_unicode_word_char(c)) {
        let t = tok.trim();
        if !t.is_empty() && !terms.iter().any(|x| x.to_lowercase() == t.to_lowercase()) {
            terms.push(t.to_string());
        }
    }

    ParsedSearchQuery { phrases, terms }
}

fn sanitize_fts_token(token: &str, allow_operators: bool) -> String {
    let cleaned: String = token.chars().filter(|&c| is_unicode_word_char(c)).collect();
    if cleaned.is_empty() {
        return String::new();
    }
    if allow_operators {
        return cleaned.to_lowercase();
    }
    match cleaned.to_ascii_uppercase().as_str() {
        "AND" | "OR" | "NOT" | "NEAR" => String::new(),
        _ => cleaned,
    }
}

/// Build an FTS4 MATCH query string.
/// Preserves `AND`/`OR`/`NOT`/`NEAR` inside quoted phrases (lowercased as literals)
/// and keeps single-word quoted phrases exact instead of expanding to prefix `*`.
pub fn build_fts_query(parsed: &ParsedSearchQuery, use_or: bool) -> String {
    let mut parts: Vec<String> = Vec::new();
    for phrase in &parsed.phrases {
        let toks: Vec<String> = phrase
            .split(|c: char| !is_unicode_word_char(c))
            .map(|t| sanitize_fts_token(t, true))
            .filter(|t| !t.is_empty())
            .collect();
        if !toks.is_empty() {
            parts.push(format!("\"{}\"", toks.join(" ")));
        }
    }
    for term in &parsed.terms {
        let safe = sanitize_fts_token(term, false);
        if !safe.is_empty() {
            parts.push(format!("{}*", safe));
        }
    }
    let joiner = if use_or { " OR " } else { " " };
    parts.join(joiner)
}

/// Compute Okapi BM25 from SQLite FTS4 `matchinfo(tbl, 'pcnalx')` blob (unsigned u32 LE).
pub fn compute_bm25_from_matchinfo(match_info: &[u8]) -> f64 {
    if match_info.len() < 16 || match_info.len() % 4 != 0 {
        return 0.0;
    }
    let read_u32 = |idx: usize| -> u32 {
        let o = idx * 4;
        u32::from_le_bytes([match_info[o], match_info[o + 1], match_info[o + 2], match_info[o + 3]])
    };
    let count = match_info.len() / 4;
    let p = read_u32(0) as usize;
    let c = read_u32(1) as usize;
    let n = read_u32(2) as f64;
    if p == 0 || c == 0 || n <= 0.0 {
        return 0.0;
    }
    let needed = 3 + c + c + p * c * 3;
    if count < needed {
        return 0.0;
    }
    let k1 = 1.2_f64;
    let b = 0.75_f64;
    let avg_dl = (read_u32(3) as f64).max(1.0);
    let dl = read_u32(3 + c) as f64;
    let x_base = 3 + 2 * c;

    let mut score = 0.0_f64;
    for phrase_idx in 0..p {
        let off = x_base + phrase_idx * c * 3;
        let tf = read_u32(off) as f64;
        let df = read_u32(off + 2) as f64;
        if tf <= 0.0 || df <= 0.0 {
            continue;
        }
        let idf = (((n - df + 0.5) / (df + 0.5)) + 1.0).ln().max(0.0);
        let denom = tf + k1 * (1.0 - b + b * (dl / avg_dl));
        score += idf * (tf * (k1 + 1.0)) / denom;
    }
    score
}

/// Find highlight ranges as inclusive UTF-16 `(start, end_inclusive)` tuples.
/// Respects Devanagari combining marks so mid-word positions after a matra are never treated as word starts.
pub fn find_highlight_ranges_utf16(text: &str, parsed: &ParsedSearchQuery) -> Vec<(usize, usize)> {
    if text.is_empty() || parsed.is_empty() {
        return Vec::new();
    }
    let norm_text = normalize_digits(text).to_lowercase();
    let mut byte_ranges: Vec<(usize, usize)> = Vec::new();

    for phrase in &parsed.phrases {
        let needle = normalize_digits(phrase).to_lowercase();
        collect_matches(&norm_text, &needle, false, &mut byte_ranges);
    }
    for term in &parsed.terms {
        let needle = normalize_digits(term).to_lowercase();
        collect_matches(&norm_text, &needle, true, &mut byte_ranges);
    }

    if byte_ranges.is_empty() {
        return Vec::new();
    }
    byte_ranges.sort_by_key(|r| (r.0, r.1));

    // Merge overlapping byte ranges
    let mut merged: Vec<(usize, usize)> = Vec::new();
    for (s, e) in byte_ranges {
        if let Some(last) = merged.last_mut() {
            if s <= last.1 {
                last.1 = last.1.max(e);
                continue;
            }
        }
        merged.push((s, e));
    }

    merged
        .into_iter()
        .map(|(s, e)| byte_range_to_utf16_inclusive(&norm_text, s, e))
        .collect()
}

fn collect_matches(norm_text: &str, needle: &str, word_prefix_only: bool, out: &mut Vec<(usize, usize)>) {
    if needle.is_empty() {
        return;
    }
    let mut start = 0;
    while let Some(rel) = norm_text[start..].find(needle) {
        let idx = start + rel;
        let end = idx + needle.len();
        let valid_start = !word_prefix_only
            || idx == 0
            || norm_text[..idx].chars().next_back().map_or(true, |c| !is_unicode_word_char(c));
        if valid_start {
            out.push((idx, end));
        }
        let step = norm_text[idx..].chars().next().map_or(1, char::len_utf8);
        start = idx + step;
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn preserves_and_inside_quoted_fts_phrase() {
        let parsed = parse_query("\"order and decree\"");
        assert_eq!(parsed.phrases, vec!["order and decree"]);
        assert_eq!(build_fts_query(&parsed, false), "\"order and decree\"");
    }

    #[test]
    fn mixed_curly_and_straight_quotes_parse() {
        let parsed = parse_query("“Order 39\" injunction");
        assert_eq!(parsed.phrases, vec!["Order 39"]);
        assert_eq!(parsed.terms, vec!["injunction"]);
    }

    #[test]
    fn bm25_reads_unsigned_u32_matchinfo() {
        // p=1, c=1, n=100, a=50, l=25, x=(tf=2, hits_all=5, df=10)
        let vals: [u32; 8] = [1, 1, 100, 50, 25, 2, 5, 10];
        let mut blob = Vec::new();
        for v in vals {
            blob.extend_from_slice(&v.to_le_bytes());
        }
        let score = compute_bm25_from_matchinfo(&blob);
        assert!(score > 0.0);
    }

    #[test]
    fn highlights_devanagari_digits_as_ascii() {
        let parsed = parse_query("302");
        let ranges = find_highlight_ranges_utf16("धारा ३०२ लागू है", &parsed);
        assert_eq!(ranges, vec![(5, 7)]);
    }
}
