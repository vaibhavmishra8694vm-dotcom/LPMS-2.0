//! Devanagari & OCR text quality checker.
//! Fixes absolute `brokenTotal >= 12` false positives on long Hindi PDFs and handles
//! NBSP, curly quotes, dashes, and trailing halant words cleanly.

const REPLACEMENT_CHAR: char = '\u{FFFD}';
const DEVANAGARI_HALANT: char = '\u{094D}';
const REPLACEMENT_RATIO_THRESHOLD: f32 = 0.03;
const BROKEN_DEVANAGARI_RATIO_THRESHOLD: f32 = 0.12;

#[derive(Debug, Default, Clone)]
pub struct QualityAccumulator {
    non_whitespace_chars: usize,
    replacement_chars: usize,
    pua_chars: usize,
    devanagari_chars: usize,
    broken_conjuncts: usize,
    orphan_matras: usize,
}

impl QualityAccumulator {
    pub fn new() -> Self {
        Self::default()
    }

    pub fn add_page(&mut self, page_text: &str) {
        let chars: Vec<char> = page_text.chars().collect();
        let len = chars.len();
        for i in 0..len {
            let ch = chars[i];
            if ch.is_whitespace() {
                continue;
            }
            self.non_whitespace_chars += 1;

            if ch == REPLACEMENT_CHAR {
                self.replacement_chars += 1;
                continue;
            }
            if is_pua(ch) {
                self.pua_chars += 1;
                continue;
            }
            if is_devanagari(ch) {
                self.devanagari_chars += 1;
                if ch == DEVANAGARI_HALANT {
                    let prev = if i > 0 { chars[i - 1] } else { ' ' };
                    let next = if i + 1 < len { chars[i + 1] } else { ' ' };
                    let next_is_valid_join =
                        is_devanagari_consonant(next) || next == '\u{200C}' || next == '\u{200D}';
                    let is_explicit_broken = next == '_' || next == REPLACEMENT_CHAR;
                    let prev_is_invalid = !is_devanagari_consonant(prev) && prev != '\u{093C}';
                    if is_explicit_broken
                        || prev_is_invalid
                        || (!next_is_valid_join && !next.is_whitespace() && !is_punctuation(next))
                    {
                        self.broken_conjuncts += 1;
                    }
                } else if is_devanagari_dependent_mark(ch) {
                    let prev = if i > 0 { chars[i - 1] } else { ' ' };
                    if !is_valid_matra_base(prev) {
                        self.orphan_matras += 1;
                    }
                }
            }
        }
    }

    pub fn is_garbled(&self) -> bool {
        if self.non_whitespace_chars < 20 {
            return false;
        }
        let replacement_ratio = self.replacement_chars as f32 / self.non_whitespace_chars as f32;
        if replacement_ratio > REPLACEMENT_RATIO_THRESHOLD {
            return true;
        }
        let pua_ratio = self.pua_chars as f32 / self.non_whitespace_chars as f32;
        if pua_ratio > REPLACEMENT_RATIO_THRESHOLD {
            return true;
        }
        let broken_total = self.broken_conjuncts + self.orphan_matras;
        if self.devanagari_chars >= 20 && broken_total >= 4 {
            let broken_ratio = broken_total as f32 / self.devanagari_chars as f32;
            if broken_ratio > BROKEN_DEVANAGARI_RATIO_THRESHOLD {
                return true;
            }
        }
        false
    }
}

pub fn is_text_garbled(text: &str) -> bool {
    let mut acc = QualityAccumulator::new();
    acc.add_page(text);
    acc.is_garbled()
}

fn is_pua(ch: char) -> bool {
    ('\u{E000}'..='\u{F8FF}').contains(&ch)
}

fn is_devanagari(ch: char) -> bool {
    ('\u{0900}'..='\u{097F}').contains(&ch)
}

fn is_devanagari_consonant(ch: char) -> bool {
    ('\u{0915}'..='\u{0939}').contains(&ch) || ('\u{0958}'..='\u{095F}').contains(&ch)
}

fn is_devanagari_dependent_mark(ch: char) -> bool {
    ('\u{093E}'..='\u{094C}').contains(&ch)
        || ch == '\u{094E}'
        || ch == '\u{094F}'
        || ch == '\u{0962}'
        || ch == '\u{0963}'
}

fn is_valid_matra_base(ch: char) -> bool {
    is_devanagari_consonant(ch)
        || ch == '\u{093C}'
        || ch == '\u{200D}'
        || ch == '\u{200C}'
        || ('\u{0904}'..='\u{0914}').contains(&ch)
}

fn is_punctuation(ch: char) -> bool {
    matches!(
        ch,
        '.' | ',' | ';' | ':' | '!' | '?' | '\u{0964}' | '\u{0965}'
            | ')' | ']' | '"' | '\'' | '’' | '‘' | '”' | '“'
            | '-' | '–' | '—' | '/'
    )
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn clean_long_hindi_with_few_quirks_is_not_garbled() {
        let mut acc = QualityAccumulator::new();
        let clean = "भारतीय दंड संहिता के अंतर्गत यह याचिका उच्च न्यायालय में दायर की गई है। ";
        for _ in 0..100 {
            acc.add_page(clean);
        }
        // Inject 14 isolated quirks (< 0.3% of document)
        acc.add_page("अ्- क्— त्’ \u{00A0} ् ् ् ् ् ् ् ् ् ् ् ्");
        assert!(!acc.is_garbled());
    }

    #[test]
    fn heavy_replacement_chars_flagged_garbled() {
        assert!(is_text_garbled("\u{FFFD}\u{FFFD}\u{FFFD}\u{FFFD}\u{FFFD}abcdef12345678901234567"));
    }

    #[test]
    fn clean_english_passes() {
        assert!(!is_text_garbled("The Supreme Court of India held that Article 21 protects life and liberty."));
    }
}
