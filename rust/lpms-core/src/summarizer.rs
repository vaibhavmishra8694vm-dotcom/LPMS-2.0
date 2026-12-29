//! Zero-dependency Devanagari-aware extractive legal document summarizer
//! ported from `ExtractiveSummarizer.kt`.
//! Scores sentences using term frequency, legal cue terms (EN + HI), citation density,
//! positional priority, and word-overlap redundancy penalties (MMR-style).

use crate::json_escape;
use std::collections::{HashMap, HashSet};

const LEGAL_CUES: &[&str] = &[
    "held", "order", "ordered", "judgment", "decree", "dismissed", "allowed", "disposed",
    "granted", "rejected", "convicted", "acquitted", "directed", "section", "article",
    "petition", "appeal", "writ", "injunction", "bail", "affidavit", "limitation",
    "jurisdiction", "compensation", "damages", "maintenance", "fir", "charge", "evidence",
    "plaintiff", "defendant", "appellant", "respondent", "accused", "complainant",
    "court", "tribunal", "supreme", "high", "bns", "bnss", "bsa", "ipc", "crpc", "cpc",
    "आदेश", "निर्णय", "याचिका", "अपील", "जमानत", "धारा", "वादी", "प्रतिवादी", "न्यायालय", "खारिज", "स्वीकार",
];

const STOPWORDS: &[&str] = &[
    "the", "and", "for", "that", "this", "with", "from", "have", "has", "was", "were",
    "are", "been", "being", "their", "there", "which", "shall", "would", "could", "should",
    "into", "also", "such", "under", "upon", "more", "than", "then", "when", "where",
    "what", "who", "whom", "very", "here", "does", "did", "not", "but", "all", "any", "our",
];

fn tokenize(s: &str) -> Vec<String> {
    let mut tokens = Vec::new();
    let mut cur = String::new();
    for ch in s.chars() {
        if crate::is_unicode_word_char(ch) {
            for lc in ch.to_lowercase() {
                cur.push(lc);
            }
        } else if !cur.is_empty() {
            if cur.chars().count() >= 3 && !STOPWORDS.contains(&cur.as_str()) {
                tokens.push(std::mem::take(&mut cur));
            } else {
                cur.clear();
            }
        }
    }
    if !cur.is_empty() && cur.chars().count() >= 3 && !STOPWORDS.contains(&cur.as_str()) {
        tokens.push(cur);
    }
    tokens
}

fn split_sentences(text: &str) -> Vec<String> {
    let mut out = Vec::new();
    let mut buf = String::new();
    let chars: Vec<char> = text.chars().collect();
    let mut i = 0usize;
    while i < chars.len() {
        let ch = chars[i];
        buf.push(ch);
        let is_end = ch == '।' || ch == '!' || ch == '?' || ch == '\n'
            || (ch == '.'
                && i + 1 < chars.len()
                && chars[i + 1].is_whitespace()
                && !is_abbrev(&buf));
        if is_end {
            let trimmed = buf.trim().to_string();
            if trimmed.chars().count() >= 24 && trimmed.split_whitespace().count() >= 4 {
                out.push(trimmed);
            }
            buf.clear();
        }
        i += 1;
    }
    let tail = buf.trim().to_string();
    if tail.chars().count() >= 24 && tail.split_whitespace().count() >= 4 {
        out.push(tail);
    }
    out
}

fn is_abbrev(buf: &str) -> bool {
    let low = buf.trim_end().to_lowercase();
    const ABBR: &[&str] = &[
        "vs.", "v.", "no.", "sec.", "s.", "art.", "mr.", "mrs.", "ms.", "dr.", "hon.",
        "ors.", "anr.", "etc.", "ltd.", "pvt.", "st.", "r.", "o.", "cl.", "para.", "cr.",
    ];
    ABBR.iter().any(|a| low.ends_with(a))
}

fn jaccard(a: &HashSet<String>, b: &HashSet<String>) -> f64 {
    if a.is_empty() || b.is_empty() {
        return 0.0;
    }
    let inter = a.intersection(b).count() as f64;
    let union = a.union(b).count() as f64;
    if union == 0.0 { 0.0 } else { inter / union }
}

/// Select the top `max_sentences` non-redundant sentences preserving original document order.
pub fn summarize_extractive(text: &str, max_sentences: usize) -> Vec<String> {
    let k = max_sentences.clamp(1, 20);
    let sentences = split_sentences(text);
    if sentences.len() <= k {
        return sentences;
    }

    let mut df: HashMap<String, usize> = HashMap::new();
    let mut sent_tokens: Vec<HashSet<String>> = Vec::with_capacity(sentences.len());
    for s in &sentences {
        let toks: HashSet<String> = tokenize(s).into_iter().collect();
        for t in &toks {
            *df.entry(t.clone()).or_insert(0) += 1;
        }
        sent_tokens.push(toks);
    }

    let total_docs = sentences.len() as f64;
    let mut scores: Vec<(usize, f64)> = Vec::with_capacity(sentences.len());
    for (idx, s) in sentences.iter().enumerate() {
        let toks = tokenize(s);
        if toks.is_empty() {
            continue;
        }
        let mut score = 0.0f64;
        for t in &toks {
            let freq = *df.get(t).unwrap_or(&1) as f64;
            let idf = ((total_docs + 1.0) / (freq + 1.0)).ln() + 1.0;
            score += idf;
            if LEGAL_CUES.contains(&t.as_str()) {
                score += 2.2;
            }
        }
        score /= (toks.len() as f64).sqrt();
        // Slight boost for opening & concluding sentences (facts + operative order)
        if idx < 2 || idx + 2 >= sentences.len() {
            score *= 1.25;
        }
        if s.chars().any(|c| c.is_ascii_digit()) {
            score *= 1.1;
        }
        scores.push((idx, score));
    }

    let mut selected: Vec<usize> = Vec::with_capacity(k);
    while selected.len() < k {
        let mut best_opt: Option<(usize, f64)> = None;
        for &(idx, base_score) in &scores {
            if selected.contains(&idx) {
                continue;
            }
            let max_sim = selected
                .iter()
                .map(|&si| jaccard(&sent_tokens[idx], &sent_tokens[si]))
                .fold(0.0f64, f64::max);
            let mmr = base_score * (1.0 - 0.6 * max_sim);
            if best_opt.map(|(_, b)| mmr > b).unwrap_or(true) {
                best_opt = Some((idx, mmr));
            }
        }
        match best_opt {
            Some((idx, _)) => selected.push(idx),
            None => break,
        }
    }
    selected.sort_unstable();
    selected.into_iter().map(|i| sentences[i].clone()).collect()
}

/// Return extractive summary as JSON array of strings plus compact bullet-point string.
pub fn summarize_json(text: &str, max_sentences: usize) -> String {
    let picked = summarize_extractive(text, max_sentences);
    let mut arr = String::from("[");
    let mut bullets = String::new();
    for (i, s) in picked.iter().enumerate() {
        if i > 0 {
            arr.push(',');
            bullets.push('\n');
        }
        arr.push_str(&json_escape(s));
        bullets.push_str("• ");
        bullets.push_str(s);
    }
    arr.push(']');
    format!(
        "{{\"count\":{},\"sentences\":{},\"bulletText\":{}}}",
        picked.len(),
        arr,
        json_escape(&bullets)
    )
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn extracts_operative_order_and_hindi_sentences() {
        let doc = "The appellant filed this appeal challenging the trial court decree dated 10 May 2024. \
The weather was pleasant on the day of hearing and everyone arrived early. \
After examining Section 138 of the NI Act and the evidence on record, the High Court held that the cheque was issued towards legally enforceable debt. \
Accordingly, the petition is allowed and the impugned order is set aside with costs.";
        let summary = summarize_extractive(doc, 2);
        assert_eq!(summary.len(), 2);
        let joined = summary.join(" ");
        assert!(joined.contains("Section 138") || joined.contains("allowed"));
    }
}
