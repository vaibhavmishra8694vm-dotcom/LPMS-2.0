//! Zero-dependency Rust core library for LPMS 2.0 (Legal Practice Management System).
//!
//! Ports and hardens all pure domain logic, Devanagari-aware legal NLP, search/BM25 scoring,
//! strict Gregorian calendar math, template substitution, PII sanitization, vCard escaping,
//! and Gemini model catalog helpers, with lossless UTF-16 JNI bindings for Android.

pub mod advocate_card;
pub mod backup_codec;
pub mod bnss_procedures;
pub mod bsa_evidence;
pub mod case_analytics;
pub mod case_filter;
pub mod case_summary;
pub mod chunker;
pub mod citation_finder;
pub mod clash_detector;
pub mod cnr_parser;
pub mod conflict_check;
pub mod constitution;
pub mod court_fee;
pub mod court_slips;
pub mod cpc_orders;
pub mod csv_export;
pub mod diary_calendar;
pub mod diary_date;
pub mod document_parser;
pub mod draft_templates;
pub mod draft_utils;
pub mod emoji_matcher;
pub mod encrypted_backup;
pub mod exhibit_index;
pub mod family_property_acts;
pub mod fee_analytics;
pub mod gemini_codec;
pub mod jni_bridge;
pub mod key_facts;
pub mod landmark_judgments;
pub mod law_converter;
pub mod legal_glossary;
pub mod legal_query;
pub mod limitation;
pub mod limitation_schedule;
pub mod markdown_formatter;
pub mod model_catalog;
pub mod offence_matrix;
pub mod pdf_writer;
pub mod phone_vcard;
pub mod placeholder;
pub mod qr_engine;
pub mod sanitizer;
pub mod search;
pub mod search_ranker;
pub mod section_finder;
pub mod summarizer;
pub mod text_quality;
pub mod timeline;
pub mod vcard;
pub mod whatsapp_templates;
pub mod zip_archive;

/// Crate version exposed to Kotlin/Android callers.
pub const VERSION: &str = env!("CARGO_PKG_VERSION");

/// Normalize Devanagari digits ('०'..'९') to ASCII digits ('0'..'9').
pub fn normalize_digits(input: &str) -> String {
    let mut out = String::with_capacity(input.len());
    for ch in input.chars() {
        if ('\u{0966}'..='\u{096F}').contains(&ch) {
            let d = (ch as u32 - 0x0966) as u8;
            out.push((b'0' + d) as char);
        } else {
            out.push(ch);
        }
    }
    out
}

/// Convert a UTF-8 byte offset inside `s` to a UTF-16 code-unit offset (for Kotlin `IntRange`).
pub fn byte_to_utf16_offset(s: &str, byte_idx: usize) -> usize {
    let clamped = byte_idx.min(s.len());
    s[..clamped].encode_utf16().count()
}

/// Convert a byte range inside `s` to an inclusive `(start, end_inclusive)` UTF-16 range.
pub fn byte_range_to_utf16_inclusive(s: &str, start: usize, end_exclusive: usize) -> (usize, usize) {
    let u_start = byte_to_utf16_offset(s, start);
    let u_end_excl = byte_to_utf16_offset(s, end_exclusive);
    let u_end_incl = u_end_excl.saturating_sub(1).max(u_start);
    (u_start, u_end_incl)
}

/// Minimal safe JSON string escaper (zero external deps).
pub fn json_escape(s: &str) -> String {
    let mut out = String::with_capacity(s.len() + 2);
    out.push('"');
    for ch in s.chars() {
        match ch {
            '"' => out.push_str("\\\""),
            '\\' => out.push_str("\\\\"),
            '\n' => out.push_str("\\n"),
            '\r' => out.push_str("\\r"),
            '\t' => out.push_str("\\t"),
            c if (c as u32) < 0x20 => {
                out.push_str(&format!("\\u{:04x}", c as u32));
            }
            c => out.push(c),
        }
    }
    out.push('"');
    out
}

/// Returns true if `ch` is a Devanagari combining mark (matra, halant, nukta, anusvara, etc.).
pub fn is_devanagari_combining_mark(ch: char) -> bool {
    matches!(ch,
        '\u{0900}'..='\u{0903}' |
        '\u{093A}'..='\u{094F}' |
        '\u{0951}'..='\u{0957}' |
        '\u{0962}'..='\u{0963}'
    )
}

/// Returns true if `ch` is a word character including Devanagari combining marks.
pub fn is_unicode_word_char(ch: char) -> bool {
    ch.is_alphanumeric() || is_devanagari_combining_mark(ch)
}

/// Split case parties text preferring explicit `vs.`, `vs`, `v/s`, or `versus`
/// before falling back to single-letter `v.` so middle initials like "Ramesh V. Sharma" stay intact.
pub fn split_parties_text(parties: &str) -> (String, String) {
    let trimmed = parties.trim();
    if trimmed.is_empty() {
        return (String::new(), String::new());
    }
    let primary = [" vs. ", " vs ", " v/s ", " versus "];
    let lower = trimmed.to_ascii_lowercase();
    for sep in primary {
        if let Some(pos) = lower.find(sep) {
            if trimmed.is_char_boundary(pos) && trimmed.is_char_boundary(pos + sep.len()) {
                return (
                    trimmed[..pos].trim().to_string(),
                    trimmed[pos + sep.len()..].trim().to_string(),
                );
            }
        }
    }
    for sep in [" v. ", " v "] {
        if let Some(pos) = lower.find(sep) {
            if trimmed.is_char_boundary(pos) && trimmed.is_char_boundary(pos + sep.len()) {
                return (
                    trimmed[..pos].trim().to_string(),
                    trimmed[pos + sep.len()..].trim().to_string(),
                );
            }
        }
    }
    (trimmed.to_string(), String::new())
}
