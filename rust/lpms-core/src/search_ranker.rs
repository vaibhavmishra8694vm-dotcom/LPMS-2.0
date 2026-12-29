//! Zero-dependency Unicode-aware search ranker, snippet windower, and highlight range extractor
//! supporting `SearchEngine.kt` with exact UTF-16 offsets for Kotlin Compose.

use crate::{byte_range_to_utf16_inclusive, is_unicode_word_char, json_escape};

/// Score a passage against space-separated query terms using term frequency,
/// phrase bonus, and Devanagari-safe matching.
pub fn score_passage(text: &str, query: &str) -> f64 {
    let q_clean = crate::normalize_digits(query).to_lowercase();
    let q_trimmed = q_clean.trim();
    if q_trimmed.is_empty() {
        return 0.0;
    }
    let t_clean = crate::normalize_digits(text).to_lowercase();
    let mut score = 0.0;

    if t_clean.contains(q_trimmed) {
        score += 12.0;
    }
    let terms: Vec<&str> = q_trimmed
        .split_whitespace()
        .filter(|w| w.chars().count() >= 2)
        .collect();
    if terms.is_empty() {
        return score;
    }
    let mut matched_terms = 0usize;
    for term in &terms {
        let count = t_clean.matches(term).count();
        if count > 0 {
            matched_terms += 1;
            score += (1.0 + (count as f64).ln()) * 3.0;
        }
    }
    if matched_terms == terms.len() && terms.len() > 1 {
        score += 6.0;
    }
    score
}

/// Build a centered snippet window around the best matching query term and return
/// JSON with `snippet` and exact UTF-16 `highlights` (`[[start, endInclusive], ...]`).
pub fn build_highlighted_snippet_json(text: &str, query: &str, window_chars: usize) -> String {
    let max_chars = window_chars.clamp(60, 600);
    let q_terms: Vec<String> = crate::normalize_digits(query)
        .to_lowercase()
        .split_whitespace()
        .filter(|w| w.chars().count() >= 2)
        .map(String::from)
        .collect();

    let lower = text.to_lowercase();
    let first_hit_byte = q_terms
        .iter()
        .filter_map(|t| lower.find(t.as_str()))
        .min()
        .unwrap_or(0);

    // Map byte position safely to char index
    let chars: Vec<(usize, char)> = text.char_indices().collect();
    let hit_char_idx = chars
        .iter()
        .position(|(b, _)| *b >= first_hit_byte)
        .unwrap_or(0);
    let start_char = hit_char_idx.saturating_sub(max_chars / 3);
    let end_char = (start_char + max_chars).min(chars.len());
    let start_byte = chars.get(start_char).map(|(b, _)| *b).unwrap_or(0);
    let end_byte = if end_char < chars.len() {
        chars[end_char].0
    } else {
        text.len()
    };

    let prefix = if start_char > 0 { "…" } else { "" };
    let suffix = if end_char < chars.len() { "…" } else { "" };
    let slice = &text[start_byte..end_byte];
    let snippet = format!("{prefix}{slice}{suffix}");

    let mut ranges: Vec<(usize, usize)> = Vec::new();
    let snip_lower = snippet.to_lowercase();
    for term in &q_terms {
        let mut from = 0usize;
        while let Some(rel) = snip_lower[from..].find(term.as_str()) {
            let abs_start = from + rel;
            let abs_end = abs_start + term.len();
            if snip_lower.is_char_boundary(abs_start) && snip_lower.is_char_boundary(abs_end) {
                let left_ok = snip_lower[..abs_start]
                    .chars()
                    .next_back()
                    .map(|c| !is_unicode_word_char(c))
                    .unwrap_or(true);
                if left_ok {
                    ranges.push(byte_range_to_utf16_inclusive(&snippet, abs_start, abs_end));
                }
            }
            from = abs_start + term.len().max(1);
            if from >= snip_lower.len() {
                break;
            }
        }
    }
    ranges.sort_unstable();
    ranges.dedup();

    let mut hl_json = String::from("[");
    for (i, (s, e)) in ranges.iter().enumerate() {
        if i > 0 {
            hl_json.push(',');
        }
        hl_json.push_str(&format!("[{s},{e}]"));
    }
    hl_json.push(']');

    format!(
        "{{\"snippet\":{},\"highlights\":{}}}",
        json_escape(&snippet),
        hl_json
    )
}

/// Rank TSV candidate lines (`id\ttext`) by search score descending and return top `limit` IDs JSON.
pub fn rank_candidates_json(query: &str, candidates_tsv: &str, limit: usize) -> String {
    let mut scored: Vec<(f64, String)> = Vec::new();
    for line in candidates_tsv.lines() {
        if line.trim().is_empty() {
            continue;
        }
        let Some((id, txt)) = line.split_once('\t') else { continue };
        let s = score_passage(txt, query);
        if s > 0.0 {
            scored.push((s, id.trim().to_string()));
        }
    }
    scored.sort_by(|a, b| b.0.partial_cmp(&a.0).unwrap_or(std::cmp::Ordering::Equal));
    let mut out = String::from("[");
    for (i, (sc, id)) in scored.iter().take(limit.max(1)).enumerate() {
        if i > 0 {
            out.push(',');
        }
        out.push_str(&format!("{{\"id\":{},\"score\":{:.2}}}", json_escape(id), sc));
    }
    out.push(']');
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn scores_ranks_and_highlights_devanagari() {
        let tsv = "1\tGeneral order regarding adjournment.\n2\tधारा 138 चेक अनादरण मामला स्वीकृत किया गया।\n";
        let ranked = rank_candidates_json("चेक अनादरण", tsv, 5);
        assert!(ranked.starts_with("[{\"id\":\"2\""), "got {ranked}");
        let snip = build_highlighted_snippet_json("मामला धारा 138 चेक अनादरण के अंतर्गत है।", "चेक", 120);
        assert!(snip.contains("highlights"));
        assert!(!snip.contains("highlights\":[]"), "expected highlight range, got {snip}");
    }
}
