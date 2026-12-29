//! Legal notebook emoji classifier supporting English and Hindi (Devanagari matra-safe).

use std::collections::HashSet;
use crate::is_unicode_word_char;

pub const DEFAULT_EMOJI: &str = "\u{2696}\u{FE0F}";
pub const DEFAULT_TITLE: &str = "Untitled notebook";

struct EmojiRule {
    emoji: &'static str,
    exact_words: &'static [&'static str],
    substrings: &'static [&'static str],
}

const RULES: &[EmojiRule] = &[
    EmojiRule {
        emoji: "\u{1F694}", // 🚔 Criminal
        exact_words: &["ipc", "bns", "crpc", "bnss", "fir", "pocso", "ndps", "pmla", "uapa"],
        substrings: &[
            "criminal", "crime", "murder", "bail", "arrest", "police", "charge", "chargesheet",
            "accused", "trial", "theft", "robbery", "fraud", "assault", "kidnap", "homicide",
            "अपराध", "हत्या", "जमानत", "गिरफ्तारी", "पुलिस", "आरोप", "चार्जशीट", "डकैती", "चोरी", "धोखाधड़ी", "अभियुक्त",
        ],
    },
    EmojiRule {
        emoji: "\u{1F468}\u{200D}\u{1F469}\u{200D}\u{1F467}", // 👨‍👩‍👧 Family
        exact_words: &["hma", "dv", "pwdva", "hsa", "sma"],
        substrings: &[
            "family", "divorce", "marriage", "maintenance", "alimony", "custody", "adoption",
            "matrimon", "domestic violence", "dowry", "succession", "inheritance", "will", "probate",
            "परिवार", "तलाक", "विवाह", "भरण", "दहेज", "गोद", "उत्तराधिकार", "वसीयत",
        ],
    },
    EmojiRule {
        emoji: "\u{1F4A1}", // 💡 IP
        exact_words: &["ipr", "tm", "gi"],
        substrings: &[
            "intellectual property", "patent", "copyright", "trademark", "trade mark",
            "design act", "geographical indication", "infringement", "plagiarism",
            "पेटेंट", "कॉपीराइट", "ट्रेडमार्क", "बौद्धिक संपदा",
        ],
    },
    EmojiRule {
        emoji: "\u{1F3E0}", // 🏠 Property
        exact_words: &["rera", "tpa", "rent", "land"],
        substrings: &[
            "property", "tenant", "landlord", "lease", "real estate", "eviction", "mutation",
            "registry", "partition", "mortgage", "possession", "flat", "house", "building", "revenue",
            "संपत्ति", "भूमि", "जमीन", "किराया", "मकान", "बंटवारा", "कब्जा", "रजिस्ट्री",
        ],
    },
    EmojiRule {
        emoji: "\u{1F4C4}", // 📄 Contract / Drafting
        exact_words: &["mou", "nda", "ica", "deed"],
        substrings: &[
            "contract", "agreement", "arbitration", "tender", "drafting", "notice", "affidavit", "indemnity",
            "अनुबंध", "समझौता", "करार", "दस्तावेज", "नोटिस", "शपथपत्र",
        ],
    },
    EmojiRule {
        emoji: "\u{1F6E1}\u{FE0F}", // 🛡️ Cyber / IT
        exact_words: &["it", "ai", "dpdp", "ip"],
        substrings: &[
            "cyber", "technology", "tech", "software", "digital", "data protection", "privacy",
            "hacking", "phishing", "online", "internet", "electronic",
            "साइबर", "तकनीक", "डिजिटल", "इंटरनेट", "डेटा",
        ],
    },
    EmojiRule {
        emoji: "\u{1FA7A}", // 🩺 Medical
        exact_words: &[],
        substrings: &[
            "medical", "medicine", "doctor", "hospital", "health", "clinical", "pharma", "malpractice", "autopsy",
            "चिकित्सा", "स्वास्थ्य", "अस्पताल", "डॉक्टर", "दवा",
        ],
    },
    EmojiRule {
        emoji: "\u{1F9E0}", // 🧠 Psychology
        exact_words: &["mind"],
        substrings: &[
            "psychology", "psychological", "mental", "psychiatr", "counselling", "counseling",
            "behaviour", "behavior", "cognitive", "मनोविज्ञान", "मानसिक", "मस्तिष्क", "परामर्श",
        ],
    },
    EmojiRule {
        emoji: "\u{1F469}", // 👩 Women
        exact_words: &["posh"],
        substrings: &[
            "women", "woman", "gender", "female", "mahila", "maternity", "harassment", "feminis",
            "महिला", "नारी", "स्त्री", "लैंगिक",
        ],
    },
    EmojiRule {
        emoji: "\u{1F4B0}", // 💰 Money / Tax
        exact_words: &["tax", "gst", "ibc", "fee", "fees", "emi", "tds", "itr", "sebi", "rbi", "कर", "धन"],
        substrings: &[
            "money", "income tax", "customs", "excise", "bank", "banking", "finance", "cheque",
            "check bounce", "loan", "debt", "recovery", "insolvency", "bankruptcy", "compensation",
            "damages", "billing", "payment", "टैक्स", "बैंक", "पैसा", "शुल्क", "कर्ज", "वसूली", "चेक", "वित्त",
        ],
    },
    EmojiRule {
        emoji: "\u{1F33F}", // 🌿 Environment
        exact_words: &["ngt", "वन", "जल"],
        substrings: &["environment", "pollution", "forest", "wildlife", "climate", "water", "पर्यावरण", "प्रदूषण"],
    },
    EmojiRule {
        emoji: "\u{1F4BC}", // 💼 Labour / Corporate
        exact_words: &[],
        substrings: &[
            "labour", "labor", "employment", "employee", "worker", "industrial", "service matter",
            "company", "corporate", "merger", "shareholder", "श्रम", "रोजगार", "नौकरी", "कर्मचारी", "कंपनी",
        ],
    },
    EmojiRule {
        emoji: "\u{1F3DB}\u{FE0F}", // 🏛️ Constitution
        exact_words: &["pil", "writ"],
        substrings: &[
            "constitution", "fundamental right", "supreme court", "high court", "tribunal", "parliament", "election",
            "संविधान", "संवैधानिक", "रिट", "संसद", "चुनाव",
        ],
    },
    EmojiRule {
        emoji: DEFAULT_EMOJI,
        exact_words: &["law", "act", "code", "case", "cpc", "bsa", "iea"],
        substrings: &[
            "court", "legal", "statute", "judgment", "judgement", "precedent", "advocate", "lawyer",
            "jurisprudence", "evidence", "civil", "consumer", "kanoon",
            "कानून", "अधिनियम", "संहिता", "न्यायालय", "अदालत", "मुकदमा", "केस", "विधि",
        ],
    },
];

pub fn match_emoji(title: &str) -> &'static str {
    let normalized = title.trim().to_lowercase();
    if normalized.is_empty() {
        return DEFAULT_EMOJI;
    }

    let words: HashSet<&str> = normalized
        .split(|c: char| !is_unicode_word_char(c))
        .filter(|w| !w.is_empty())
        .collect();

    for rule in RULES {
        if rule.exact_words.iter().any(|w| words.contains(w)) {
            return rule.emoji;
        }
        if rule.substrings.iter().any(|sub| normalized.contains(sub)) {
            return rule.emoji;
        }
    }
    DEFAULT_EMOJI
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn fixes_false_substrings_and_devanagari_matras() {
        assert_eq!(match_emoji("Current Affairs"), DEFAULT_EMOJI);
        assert_eq!(match_emoji("संविधान संशोधन करना"), "\u{1F3DB}\u{FE0F}");
        assert_eq!(match_emoji("Child Custody"), "\u{1F468}\u{200D}\u{1F469}\u{200D}\u{1F467}");
        assert_eq!(match_emoji("IP Address"), "\u{1F6E1}\u{FE0F}");
        assert_eq!(match_emoji("GST Appeal"), "\u{1F4B0}");
        assert_eq!(match_emoji("Rent Dispute"), "\u{1F3E0}");
    }
}
