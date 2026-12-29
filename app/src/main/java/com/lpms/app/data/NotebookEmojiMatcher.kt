package com.lpms.app.data

object NotebookEmojiMatcher {

    const val DEFAULT_EMOJI = "\u2696\uFE0F" // ⚖️
    const val DEFAULT_TITLE = "Untitled notebook"

    private data class EmojiRule(
        val emoji: String,
        val exactWords: List<String> = emptyList(),
        val substrings: List<String> = emptyList(),
    )

    private val rules: List<EmojiRule> = listOf(
        // Intellectual property / patents (matched before general "property")
        EmojiRule(
            emoji = "\uD83D\uDCA1", // 💡
            exactWords = listOf("ipr", "ip"),
            substrings = listOf(
                "property rights", "intellectual property", "patent", "copyright",
                "trademark", "trade mark", "design act", "geographical indication",
                "बौद्धिक", "पेटेंट", "कॉपीराइट", "ट्रेडमार्क",
            ),
        ),
        // Criminal / police / bail
        EmojiRule(
            emoji = "\uD83D\uDE94", // 🚔
            exactWords = listOf("ipc", "bns", "bnss", "crpc", "fir", "ndps", "pocso"),
            substrings = listOf(
                "criminal", "police", "bail", "arrest", "murder", "theft", "fraud",
                "cheating", "assault", "custody", "chargesheet", "prosecution", "offence",
                "अपराध", "आपराधिक", "पुलिस", "जमानत", "फौजदारी", "गिरफ्तारी", "चोरी",
            ),
        ),
        // Family / marriage / divorce
        EmojiRule(
            emoji = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67", // 👨‍👩‍👧
            exactWords = listOf("hma", "dv"),
            substrings = listOf(
                "family", "marriage", "divorce", "matrimonial", "alimony", "maintenance",
                "adoption", "guardianship", "succession", "inheritance", "dowry", "child",
                "पारिवारिक", "परिवार", "विवाह", "शादी", "तलाक", "भरण-पोषण", "उत्तराधिकार",
            ),
        ),
        // Property / land / rent
        EmojiRule(
            emoji = "\uD83C\uDFE0", // 🏠
            exactWords = listOf("rera", "tpa", "rent", "land"),
            substrings = listOf(
                "property", "tenant", "landlord", "lease", "real estate",
                "eviction", "mutation", "registry", "partition", "mortgage", "possession",
                "flat", "house", "building", "revenue",
                "संपत्ति", "भूमि", "जमीन", "किराया", "मकान", "बंटवारा", "कब्जा", "रजिस्ट्री",
            ),
        ),
        // Contract / agreement / documents
        EmojiRule(
            emoji = "\uD83D\uDCC4", // 📄
            exactWords = listOf("mou", "nda", "ica", "deed"),
            substrings = listOf(
                "contract", "agreement", "arbitration", "tender", "drafting",
                "notice", "affidavit", "indemnity",
                "अनुबंध", "समझौता", "करार", "दस्तावेज", "नोटिस", "शपथपत्र",
            ),
        ),
        // Cyber / IT / technology
        EmojiRule(
            emoji = "\uD83D\uDEE1\uFE0F", // 🛡️
            exactWords = listOf("it", "ai", "dpdp"),
            substrings = listOf(
                "cyber", "technology", "tech", "software", "digital", "data protection",
                "privacy", "hacking", "phishing", "online", "internet", "electronic",
                "साइबर", "तकनीक", "डिजिटल", "इंटरनेट", "डेटा",
            ),
        ),
        // Medical / health
        EmojiRule(
            emoji = "\uD83E\uDE7A", // 🩺
            substrings = listOf(
                "medical", "medicine", "doctor", "hospital", "health", "clinical",
                "pharma", "malpractice", "autopsy",
                "चिकित्सा", "स्वास्थ्य", "अस्पताल", "डॉक्टर", "दवा",
            ),
        ),
        // Psychology / mental health
        EmojiRule(
            emoji = "\uD83E\uDDE0", // 🧠
            exactWords = listOf("mind"),
            substrings = listOf(
                "psychology", "psychological", "mental", "psychiatr",
                "counselling", "counseling", "behaviour", "behavior", "cognitive",
                "मनोविज्ञान", "मानसिक", "मस्तिष्क", "परामर्श",
            ),
        ),
        // Women / gender
        EmojiRule(
            emoji = "\uD83D\uDC69", // 👩
            exactWords = listOf("posh"),
            substrings = listOf(
                "women", "woman", "gender", "female", "mahila", "maternity",
                "harassment", "feminis",
                "महिला", "नारी", "स्त्री", "लैंगिक",
            ),
        ),
        // Money / tax / fees / finance
        EmojiRule(
            emoji = "\uD83D\uDCB0", // 💰
            exactWords = listOf("tax", "gst", "ibc", "fee", "fees", "emi", "tds", "itr", "sebi", "rbi", "कर", "धन"),
            substrings = listOf(
                "money", "income tax", "customs", "excise", "bank", "banking", "finance",
                "cheque", "check bounce", "loan", "debt", "recovery", "insolvency",
                "bankruptcy", "compensation", "damages", "billing", "payment",
                "टैक्स", "बैंक", "पैसा", "शुल्क", "कर्ज", "वसूली", "चेक", "वित्त",
            ),
        ),
        // Environment / forest / green
        EmojiRule(
            emoji = "\uD83C\uDF3F", // 🌿
            exactWords = listOf("ngt", "वन", "जल"),
            substrings = listOf(
                "environment", "pollution", "forest", "wildlife", "climate", "water",
                "पर्यावरण", "प्रदूषण",
            ),
        ),
        // Labour / corporate / employment
        EmojiRule(
            emoji = "\uD83D\uDCBC", // 💼
            substrings = listOf(
                "labour", "labor", "employment", "employee", "worker", "industrial",
                "service matter", "company", "corporate", "merger", "shareholder",
                "श्रम", "रोजगार", "नौकरी", "कर्मचारी", "कंपनी",
            ),
        ),
        // Constitution / courts / writs
        EmojiRule(
            emoji = "\uD83C\uDFDB\uFE0F", // 🏛️
            exactWords = listOf("pil", "writ"),
            substrings = listOf(
                "constitution", "fundamental right", "supreme court", "high court",
                "tribunal", "parliament", "election",
                "संविधान", "संवैधानिक", "रिट", "संसद", "चुनाव",
            ),
        ),
        // General law / act / code / court / case
        EmojiRule(
            emoji = DEFAULT_EMOJI, // ⚖️
            exactWords = listOf("law", "act", "code", "case", "cpc", "bsa", "iea"),
            substrings = listOf(
                "court", "legal", "statute", "judgment", "judgement", "precedent",
                "advocate", "lawyer", "jurisprudence", "evidence", "civil", "consumer",
                "kanoon", "कानून", "अधिनियम", "संहिता", "न्यायालय", "अदालत", "मुकदमा", "केस", "विधि",
            ),
        ),
    )

    fun matchEmoji(title: String): String {
        com.lpms.app.rust.LpmsRustCore.matchNotebookEmojiOrNull(title)?.let { return it }
        val normalized = title.trim().lowercase(java.util.Locale.ROOT)
        if (normalized.isEmpty()) return DEFAULT_EMOJI

        val words = normalized.split(Regex("[^\\p{L}\\p{M}\\p{N}]+")).filter { it.isNotEmpty() }.toSet()

        for (rule in rules) {
            if (rule.exactWords.any { it in words }) {
                return rule.emoji
            }
            if (rule.substrings.any { normalized.contains(it) }) {
                return rule.emoji
            }
        }
        return DEFAULT_EMOJI
    }

    /** Curated 40 emojis across law, courts, documents, nature, people, and objects. */
    val pickerEmojis: List<String> = listOf(
        // Law & Court
        "\u2696\uFE0F", // ⚖️
        "\uD83C\uDFDB\uFE0F", // 🏛️
        "\uD83D\uDD28", // 🔨
        "\uD83D\uDCDC", // 📜
        "\uD83D\uDE94", // 🚔
        "\uD83D\uDEE1\uFE0F", // 🛡️
        "\uD83D\uDCBC", // 💼
        "\uD83D\uDCDA", // 📚
        // Documents & Research
        "\uD83D\uDCC4", // 📄
        "\uD83D\uDCD6", // 📖
        "\uD83D\uDDD2\uFE0F", // 🗒️
        "\uD83D\uDCDD", // 📝
        "\uD83D\uDCC1", // 📁
        "\uD83D\uDDC2\uFE0F", // 🗂️
        "\uD83D\uDD0D", // 🔍
        "\uD83D\uDD16", // 🔖
        // People & Society
        "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67", // 👨‍👩‍👧
        "\uD83D\uDC69", // 👩
        "\uD83D\uDC68\u200D\u2696\uFE0F", // 👨‍⚖️
        "\uD83D\uDC69\u200D\u2696\uFE0F", // 👩‍⚖️
        "\uD83E\uDD1D", // 🤝
        "\uD83D\uDC65", // 👥
        "\uD83E\uDDE0", // 🧠
        "\uD83E\uDE7A", // 🩺
        // Property, Money & Objects
        "\uD83C\uDFE0", // 🏠
        "\uD83C\uDFE2", // 🏢
        "\uD83D\uDCB0", // 💰
        "\uD83C\uDFE6", // 🏦
        "\uD83D\uDCA1", // 💡
        "\uD83D\uDD11", // 🔑
        "\uD83D\uDD12", // 🔒
        "\uD83D\uDCCA", // 📊
        // Nature & Symbols
        "\uD83C\uDF3F", // 🌿
        "\uD83C\uDF33", // 🌳
        "\uD83C\uDF0D", // 🌍
        "\u2B50", // ⭐
        "\uD83D\uDD25", // 🔥
        "\uD83C\uDFAF", // 🎯
        "\u23F0", // ⏰
        "\uD83D\uDCCC", // 📌
    )
}
