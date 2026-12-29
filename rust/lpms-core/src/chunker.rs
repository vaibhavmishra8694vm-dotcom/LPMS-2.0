//! Sentence-aware overlapping text chunker and overlap stitcher.
//! Handles NBSP/Unicode whitespace, legal abbreviations, and curly quotes without splitting mid-citation.

pub const TARGET_CHUNK_SIZE: usize = 800;
pub const CHUNK_OVERLAP: usize = 100;

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ChunkDraft {
    pub chunk_index: usize,
    pub page_number: Option<i32>,
    pub text: String,
}

const ABBREVIATIONS: &[&str] = &[
    "sec.", "secs.", "art.", "arts.", "no.", "nos.", "vs.", "v.", "dr.", "mr.", "mrs.",
    "ms.", "smt.", "shri.", "hon.", "rs.", "st.", "sr.", "jr.", "ltd.", "pvt.", "co.",
    "ors.", "anr.", "etc.", "viz.", "e.g.", "i.e.", "para.", "w.e.f.", "cr.", "cl.",
];

pub fn normalize_whitespace(raw: &str) -> String {
    let mut out = String::with_capacity(raw.len());
    let mut prev_space = false;
    let mut newline_run = 0usize;

    for ch in raw.replace("\u{FEFF}", "").replace("\r\n", "\n").chars() {
        let c = if ch == '\r' { '\n' } else { ch };
        if c == '\n' {
            while out.ends_with(' ') {
                out.pop();
            }
            newline_run += 1;
            if newline_run <= 2 {
                out.push('\n');
            }
            prev_space = false;
        } else if c.is_whitespace() {
            if !prev_space && newline_run == 0 && !out.is_empty() {
                out.push(' ');
                prev_space = true;
            }
        } else {
            newline_run = 0;
            prev_space = false;
            out.push(c);
        }
    }
    out.trim().to_string()
}

fn ends_with_abbreviation(prefix: &str) -> bool {
    let lower = prefix.trim_end().to_lowercase();
    let last_word = lower.split_whitespace().next_back().unwrap_or("");
    if ABBREVIATIONS.contains(&last_word) {
        return true;
    }
    // Single-letter initial like "A."
    let chars: Vec<char> = last_word.chars().collect();
    chars.len() == 2 && chars[0].is_ascii_alphabetic() && chars[1] == '.'
}

fn is_sentence_terminator_at(chars: &[char], idx: usize) -> bool {
    let ch = chars[idx];
    if !matches!(ch, '.' | '!' | '?' | '\u{0964}' | '\u{0965}') {
        return false;
    }
    if ch == '.' {
        let prefix: String = chars[..=idx].iter().collect();
        if ends_with_abbreviation(&prefix) {
            return false;
        }
        // Decimal number check
        if idx > 0 && idx + 1 < chars.len() && chars[idx - 1].is_ascii_digit() && chars[idx + 1].is_ascii_digit() {
            return false;
        }
    }
    let mut k = idx + 1;
    while k < chars.len() && matches!(chars[k], '"' | '\'' | ')' | ']' | '’' | '”' | '\u{0965}') {
        k += 1;
    }
    k >= chars.len() || chars[k].is_whitespace()
}

pub fn chunk_text(
    raw_text: &str,
    page_number: Option<i32>,
    start_chunk_index: usize,
    target_size: usize,
    overlap: usize,
) -> Vec<ChunkDraft> {
    let normalized = normalize_whitespace(raw_text);
    if normalized.is_empty() {
        return Vec::new();
    }
    let target = target_size.max(80);
    let safe_overlap = overlap.min(target / 2);

    let chars: Vec<char> = normalized.chars().collect();
    let n = chars.len();
    let mut out = Vec::new();
    let mut start = 0usize;
    let mut index = start_chunk_index;

    while start < n {
        if n - start <= target {
            let text: String = chars[start..n].iter().collect();
            let trimmed = text.trim();
            if !trimmed.is_empty() {
                out.push(ChunkDraft {
                    chunk_index: index,
                    page_number,
                    text: trimmed.to_string(),
                });
            }
            break;
        }

        let ideal_end = (start + target).min(n);
        let search_floor = start + target / 2;

        // 1. Prefer paragraph break
        let mut split = None;
        for i in (search_floor..ideal_end).rev() {
            if chars[i] == '\n' && i > 0 && chars[i - 1] == '\n' {
                split = Some(i + 1);
                break;
            }
        }
        // 2. Prefer sentence boundary
        if split.is_none() {
            for i in (search_floor..ideal_end).rev() {
                if is_sentence_terminator_at(&chars, i) {
                    let mut end = i + 1;
                    while end < n && matches!(chars[end], '"' | '\'' | ')' | ']' | '’' | '”') {
                        end += 1;
                    }
                    split = Some(end);
                    break;
                }
            }
        }
        // 3. Fallback to whitespace boundary (bounded so long URLs don't explode chunk size)
        if split.is_none() {
            for i in (search_floor..ideal_end).rev() {
                if chars[i].is_whitespace() {
                    split = Some(i);
                    break;
                }
            }
        }
        let end = split.unwrap_or(ideal_end).max(start + 1).min(n);
        let slice: String = chars[start..end].iter().collect();
        let trimmed = slice.trim();
        if !trimmed.is_empty() {
            out.push(ChunkDraft {
                chunk_index: index,
                page_number,
                text: trimmed.to_string(),
            });
            index += 1;
        }

        if end >= n {
            break;
        }

        // Compute word-aligned overlap start
        let mut next_start = end.saturating_sub(safe_overlap);
        while next_start < end && !chars[next_start].is_whitespace() {
            next_start += 1;
        }
        while next_start < end && chars[next_start].is_whitespace() {
            next_start += 1;
        }
        if next_start <= start || next_start >= end {
            next_start = end;
        }
        start = next_start;
    }

    out
}

pub fn merge_chunks_to_text(chunks: &[&str]) -> String {
    let mut acc = String::new();
    for raw in chunks {
        let part = raw.trim();
        if part.is_empty() {
            continue;
        }
        if acc.is_empty() {
            acc.push_str(part);
            continue;
        }
        let overlap = find_suffix_prefix_overlap(&acc, part, 5);
        if overlap > 0 {
            acc.push_str(&part[overlap..]);
        } else {
            acc.push('\n');
            acc.push_str(part);
        }
    }
    acc
}

fn find_suffix_prefix_overlap(left: &str, right: &str, min_chars: usize) -> usize {
    let max_check = left.len().min(right.len()).min(500);
    for len in (min_chars..=max_check).rev() {
        if left.is_char_boundary(left.len() - len) && right.is_char_boundary(len) {
            if &left[left.len() - len..] == &right[..len] {
                return len;
            }
        }
    }
    0
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn chunks_and_merges_without_splitting_abbreviations() {
        let sample = "Under Sec. 302 of the IPC, the petitioner filed an appeal. ".repeat(25);
        let chunks = chunk_text(&sample, Some(1), 0, 300, 50);
        assert!(chunks.len() >= 3);
        assert!(!chunks[0].text.ends_with("Sec."));
    }

    #[test]
    fn merges_short_overlap_cleanly() {
        let merged = merge_chunks_to_text(&["Hello world today", "today is bright"]);
        assert_eq!(merged, "Hello world today is bright");
    }
}
