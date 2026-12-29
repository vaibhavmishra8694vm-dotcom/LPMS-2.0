//! Indian legal query expander: IPC ↔ BNS, CrPC ↔ BNSS, IEA ↔ BSA & Hindi/English synonyms.
//! Fixes digit boundary bug ("Section 1380" no longer triggers "section 138") and full Hindi code names.

use crate::is_unicode_word_char;

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ExpansionResult {
    pub search_phrases: Vec<String>,
    pub display_labels: Vec<String>,
}

impl ExpansionResult {
    pub fn is_empty(&self) -> bool {
        self.search_phrases.is_empty()
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
enum CodeFamily {
    Ipc,
    Bns,
    Crpc,
    Bnss,
}

struct SectionMap {
    from: CodeFamily,
    from_sec: &'static str,
    to: CodeFamily,
    to_sec: &'static str,
}

const SECTION_MAP: &[SectionMap] = &[
    // IPC <-> BNS
    SectionMap { from: CodeFamily::Ipc, from_sec: "302", to: CodeFamily::Bns, to_sec: "103" },
    SectionMap { from: CodeFamily::Bns, from_sec: "103", to: CodeFamily::Ipc, to_sec: "302" },
    SectionMap { from: CodeFamily::Ipc, from_sec: "307", to: CodeFamily::Bns, to_sec: "109" },
    SectionMap { from: CodeFamily::Bns, from_sec: "109", to: CodeFamily::Ipc, to_sec: "307" },
    SectionMap { from: CodeFamily::Ipc, from_sec: "304", to: CodeFamily::Bns, to_sec: "105" },
    SectionMap { from: CodeFamily::Bns, from_sec: "105", to: CodeFamily::Ipc, to_sec: "304" },
    SectionMap { from: CodeFamily::Ipc, from_sec: "304b", to: CodeFamily::Bns, to_sec: "80" },
    SectionMap { from: CodeFamily::Bns, from_sec: "80", to: CodeFamily::Ipc, to_sec: "304b" },
    SectionMap { from: CodeFamily::Ipc, from_sec: "420", to: CodeFamily::Bns, to_sec: "318" },
    SectionMap { from: CodeFamily::Bns, from_sec: "318", to: CodeFamily::Ipc, to_sec: "420" },
    SectionMap { from: CodeFamily::Ipc, from_sec: "406", to: CodeFamily::Bns, to_sec: "316" },
    SectionMap { from: CodeFamily::Bns, from_sec: "316", to: CodeFamily::Ipc, to_sec: "406" },
    SectionMap { from: CodeFamily::Ipc, from_sec: "498a", to: CodeFamily::Bns, to_sec: "85" },
    SectionMap { from: CodeFamily::Bns, from_sec: "85", to: CodeFamily::Ipc, to_sec: "498a" },
    SectionMap { from: CodeFamily::Ipc, from_sec: "376", to: CodeFamily::Bns, to_sec: "64" },
    SectionMap { from: CodeFamily::Bns, from_sec: "64", to: CodeFamily::Ipc, to_sec: "376" },
    SectionMap { from: CodeFamily::Ipc, from_sec: "120b", to: CodeFamily::Bns, to_sec: "61" },
    SectionMap { from: CodeFamily::Bns, from_sec: "61", to: CodeFamily::Ipc, to_sec: "120b" },
    SectionMap { from: CodeFamily::Ipc, from_sec: "34", to: CodeFamily::Bns, to_sec: "3" },
    SectionMap { from: CodeFamily::Ipc, from_sec: "323", to: CodeFamily::Bns, to_sec: "115" },
    SectionMap { from: CodeFamily::Bns, from_sec: "115", to: CodeFamily::Ipc, to_sec: "323" },
    SectionMap { from: CodeFamily::Ipc, from_sec: "506", to: CodeFamily::Bns, to_sec: "351" },
    SectionMap { from: CodeFamily::Bns, from_sec: "351", to: CodeFamily::Ipc, to_sec: "506" },
    // CrPC <-> BNSS
    SectionMap { from: CodeFamily::Crpc, from_sec: "482", to: CodeFamily::Bnss, to_sec: "528" },
    SectionMap { from: CodeFamily::Bnss, from_sec: "528", to: CodeFamily::Crpc, to_sec: "482" },
    SectionMap { from: CodeFamily::Crpc, from_sec: "438", to: CodeFamily::Bnss, to_sec: "482" },
    SectionMap { from: CodeFamily::Bnss, from_sec: "482", to: CodeFamily::Crpc, to_sec: "438" },
    SectionMap { from: CodeFamily::Crpc, from_sec: "439", to: CodeFamily::Bnss, to_sec: "483" },
    SectionMap { from: CodeFamily::Bnss, from_sec: "483", to: CodeFamily::Crpc, to_sec: "439" },
    SectionMap { from: CodeFamily::Crpc, from_sec: "437", to: CodeFamily::Bnss, to_sec: "480" },
    SectionMap { from: CodeFamily::Bnss, from_sec: "480", to: CodeFamily::Crpc, to_sec: "437" },
    SectionMap { from: CodeFamily::Crpc, from_sec: "154", to: CodeFamily::Bnss, to_sec: "173" },
    SectionMap { from: CodeFamily::Bnss, from_sec: "173", to: CodeFamily::Crpc, to_sec: "154" },
    SectionMap { from: CodeFamily::Crpc, from_sec: "125", to: CodeFamily::Bnss, to_sec: "144" },
    SectionMap { from: CodeFamily::Bnss, from_sec: "144", to: CodeFamily::Crpc, to_sec: "125" },
    SectionMap { from: CodeFamily::Crpc, from_sec: "161", to: CodeFamily::Bnss, to_sec: "180" },
    SectionMap { from: CodeFamily::Crpc, from_sec: "164", to: CodeFamily::Bnss, to_sec: "183" },
    SectionMap { from: CodeFamily::Crpc, from_sec: "173", to: CodeFamily::Bnss, to_sec: "193" },
];

struct SynonymGroup {
    triggers: &'static [&'static str],
    phrases: &'static [&'static str],
    labels: &'static [&'static str],
}

const SYNONYMS: &[SynonymGroup] = &[
    SynonymGroup {
        triggers: &["bail", "जमानत"],
        phrases: &["जमानत", "bail", "anticipatory bail", "अग्रिम जमानत"],
        labels: &["Bail", "जमानत"],
    },
    SynonymGroup {
        triggers: &["writ", "रिट", "article 226", "art 226", "art. 226"],
        phrases: &["writ", "रिट", "Article 226", "अनुच्छेद 226"],
        labels: &["Writ", "Article 226"],
    },
    SynonymGroup {
        triggers: &["cheque bounce", "section 138", "sec 138", "ni act", "चेक बाउंस"],
        phrases: &["NI Act", "Section 138", "धारा 138", "cheque bounce"],
        labels: &["NI Act", "Section 138"],
    },
    SynonymGroup {
        triggers: &["murder", "हत्या"],
        phrases: &["murder", "हत्या", "Section 302", "BNS 103"],
        labels: &["Murder", "IPC 302 / BNS 103"],
    },
    SynonymGroup {
        triggers: &["partition", "विभाजन", "बंटवारा"],
        phrases: &["partition", "विभाजन", "बंटवारा"],
        labels: &["Partition", "विभाजन"],
    },
    SynonymGroup {
        triggers: &["maintenance", "भरण पोषण", "भरण-पोषण"],
        phrases: &["maintenance", "भरण पोषण", "Section 125", "BNSS 144"],
        labels: &["Maintenance", "125 CrPC / 144 BNSS"],
    },
];

fn family_name(f: CodeFamily) -> (&'static str, &'static str) {
    match f {
        CodeFamily::Ipc => ("IPC", "आईपीसी"),
        CodeFamily::Bns => ("BNS", "बीएनएस"),
        CodeFamily::Crpc => ("CrPC", "सीआरपीसी"),
        CodeFamily::Bnss => ("BNSS", "बीएनएसएस"),
    }
}

fn contains_exact_phrase(haystack_lower: &str, needle: &str) -> bool {
    let n_lower = needle.to_lowercase();
    let mut start = 0;
    while let Some(pos) = haystack_lower[start..].find(&n_lower) {
        let abs = start + pos;
        let end = abs + n_lower.len();
        let prev_ok = haystack_lower[..abs].chars().next_back().map_or(true, |c| !is_unicode_word_char(c));
        let next_ok = haystack_lower[end..].chars().next().map_or(true, |c| !is_unicode_word_char(c));
        if prev_ok && next_ok {
            return true;
        }
        let step = haystack_lower[abs..].chars().next().map_or(1, char::len_utf8);
        start = abs + step;
    }
    false
}

fn detect_family(token: &str) -> Option<CodeFamily> {
    match token {
        "ipc" | "i.p.c" | "i.p.c." | "आईपीसी" | "भा.दं.सं" | "भा.दं.सं." => Some(CodeFamily::Ipc),
        "bns" | "b.n.s" | "b.n.s." | "बीएनएस" => Some(CodeFamily::Bns),
        "crpc" | "cr.p.c" | "cr.p.c." | "सीआरपीसी" | "दं.प्र.सं" | "दं.प्र.सं." => Some(CodeFamily::Crpc),
        "bnss" | "b.n.s.s" | "b.n.s.s." | "बीएनएसएस" => Some(CodeFamily::Bnss),
        _ => None,
    }
}

pub fn expand(raw_query: &str) -> ExpansionResult {
    let trimmed = raw_query.trim();
    if trimmed.is_empty()
        || trimmed.contains('"')
        || trimmed.contains('“')
        || trimmed.contains('”')
    {
        return ExpansionResult { search_phrases: Vec::new(), display_labels: Vec::new() };
    }

    let norm = crate::normalize_digits(trimmed).to_lowercase();
    let mut phrases: Vec<String> = Vec::new();
    let mut labels: Vec<String> = Vec::new();

    let push_phrase = |list: &mut Vec<String>, p: String| {
        if !contains_exact_phrase(&norm, &p) && !list.iter().any(|x| x.eq_ignore_ascii_case(&p)) {
            list.push(p);
        }
    };

    // Detect full Hindi/English code phrases
    let mut found_family = None;
    if norm.contains("भारतीय दंड संहिता") || norm.contains("indian penal code") {
        found_family = Some(CodeFamily::Ipc);
    } else if norm.contains("भारतीय न्याय संहिता") || norm.contains("bharatiya nyaya sanhita") {
        found_family = Some(CodeFamily::Bns);
    } else if norm.contains("दंड प्रक्रिया संहिता") || norm.contains("criminal procedure code") {
        found_family = Some(CodeFamily::Crpc);
    } else if norm.contains("भारतीय नागरिक सुरक्षा संहिता") || norm.contains("bharatiya nagarik suraksha sanhita") {
        found_family = Some(CodeFamily::Bnss);
    }

    // Collect tokens preserving dots inside acronyms
    let tokens: Vec<&str> = norm
        .split(|c: char| !is_unicode_word_char(c) && c != '.')
        .map(|s| s.trim_matches('.'))
        .filter(|s| !s.is_empty())
        .collect();

    if found_family.is_none() {
        for tok in &tokens {
            if let Some(f) = detect_family(tok) {
                found_family = Some(f);
                break;
            }
        }
    }

    if let Some(fam) = found_family {
        for tok in &tokens {
            let clean_sec = tok.replace('-', "");
            if clean_sec.chars().next().map_or(false, |c| c.is_ascii_digit()) {
                for m in SECTION_MAP {
                    if m.from == fam && m.from_sec == clean_sec {
                        let (en_name, hi_name) = family_name(m.to);
                        let target_upper = m.to_sec.to_uppercase();
                        push_phrase(&mut phrases, format!("{} {}", en_name, target_upper));
                        push_phrase(&mut phrases, format!("Section {}", target_upper));
                        push_phrase(&mut phrases, format!("धारा {}", target_upper));
                        push_phrase(&mut phrases, format!("{} {}", hi_name, target_upper));
                        let lbl = format!("{} {}", en_name, target_upper);
                        if !labels.contains(&lbl) {
                            labels.push(lbl);
                        }
                    }
                }
            }
        }
    }

    // Evidence Act <-> BSA
    let is_iea = contains_exact_phrase(&norm, "iea")
        || norm.contains("indian evidence act")
        || norm.contains("भारतीय साक्ष्य अधिनियम");
    let is_bsa = contains_exact_phrase(&norm, "bsa")
        || norm.contains("bharatiya sakshya adhiniyam")
        || contains_exact_phrase(&norm, "बीएसए")
        || norm.contains("भारतीय साक्ष्य अधिनियम");
    if is_iea && !is_bsa {
        push_phrase(&mut phrases, "BSA".to_string());
        push_phrase(&mut phrases, "Bharatiya Sakshya Adhiniyam".to_string());
        labels.push("BSA".to_string());
    } else if is_bsa && !is_iea {
        push_phrase(&mut phrases, "Indian Evidence Act".to_string());
        push_phrase(&mut phrases, "IEA".to_string());
        labels.push("IEA".to_string());
    }

    // Synonym groups
    for g in SYNONYMS {
        if g.triggers.iter().any(|t| contains_exact_phrase(&norm, t)) {
            for p in g.phrases {
                push_phrase(&mut phrases, (*p).to_string());
            }
            for l in g.labels {
                if !labels.iter().any(|x| x == l) {
                    labels.push((*l).to_string());
                }
            }
        }
    }

    ExpansionResult { search_phrases: phrases, display_labels: labels }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn maps_ipc_302_to_bns_103() {
        let res = expand("IPC 302");
        assert!(res.search_phrases.contains(&"BNS 103".to_string()));
        assert!(res.display_labels.contains(&"BNS 103".to_string()));
    }

    #[test]
    fn section_1380_does_not_trigger_section_138() {
        let res = expand("Section 1380");
        assert!(!res.search_phrases.contains(&"NI Act".to_string()));
    }

    #[test]
    fn full_hindi_code_name_expands() {
        let res = expand("भारतीय दंड संहिता धारा 302");
        assert!(res.search_phrases.contains(&"BNS 103".to_string()));
    }

    #[test]
    fn quoted_queries_are_never_expanded() {
        assert!(expand("\"IPC 302\"").is_empty());
    }
}
