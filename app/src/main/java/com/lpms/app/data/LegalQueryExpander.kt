package com.lpms.app.data

/**
 * Curated, bidirectional offline legal query expander supporting IPC <-> BNS, CrPC <-> BNSS,
 * IEA <-> BSA, and core English <-> Hindi legal concepts.
 *
 * All section expansions always pair a statutory prefix with the section number
 * (e.g. "BNS 103", "Section 103", "Sec. 103", "धारा 103") — bare numbers are never emitted.
 */
object LegalQueryExpander {

    data class ExpansionResult(
        val searchPhrases: List<String>,
        val displayLabels: List<String>,
    ) {
        val isEmpty: Boolean get() = searchPhrases.isEmpty()
    }

    private enum class CodeFamily(
        val canonical: String,
        val aliases: List<String>,
    ) {
        IPC("IPC", listOf("ipc", "i.p.c", "indian penal code", "आईपीसी", "भा.दं.सं.", "भारतीय दंड संहिता")),
        BNS("BNS", listOf("bns", "b.n.s", "bharatiya nyaya sanhita", "बीएनएस", "भारतीय न्याय संहिता")),
        CRPC("CrPC", listOf("crpc", "cr.p.c", "cr p c", "criminal procedure code", "सीआरपीसी", "दं.प्र.सं.", "दंड प्रक्रिया संहिता")),
        BNSS("BNSS", listOf("bnss", "b.n.s.s", "bharatiya nagarik suraksha sanhita", "बीएनएसएस", "भारतीय नागरिक सुरक्षा संहिता")),
        IEA("IEA", listOf("iea", "i.e.a", "indian evidence act", "evidence act", "भारतीय साक्ष्य अधिनियम")),
        BSA("BSA", listOf("bsa", "b.s.a", "bharatiya sakshya adhiniyam", "बीएसए", "भारतीय साक्ष्य अधिनियम्")),
    }

    private data class CodeSectionRef(
        val family: CodeFamily,
        val section: String,
    )

    private data class CodePair(
        val legacy: CodeSectionRef,
        val modern: CodeSectionRef,
    )

    private data class TermGroup(
        val triggers: List<String>,
        val expansionPhrases: List<String>,
        val displayLabels: List<String>,
    )

    /**
     * Single curated bidirectional mapping constant (codes + English/Hindi legal terms).
     * Add or edit entries here without touching expander logic.
     */
    private val CURATED_CODE_PAIRS: List<CodePair> = listOf(
        // IPC <-> BNS
        CodePair(CodeSectionRef(CodeFamily.IPC, "302"), CodeSectionRef(CodeFamily.BNS, "103")),
        CodePair(CodeSectionRef(CodeFamily.IPC, "307"), CodeSectionRef(CodeFamily.BNS, "109")),
        CodePair(CodeSectionRef(CodeFamily.IPC, "420"), CodeSectionRef(CodeFamily.BNS, "318")),
        CodePair(CodeSectionRef(CodeFamily.IPC, "406"), CodeSectionRef(CodeFamily.BNS, "316")),
        CodePair(CodeSectionRef(CodeFamily.IPC, "498A"), CodeSectionRef(CodeFamily.BNS, "85")),
        CodePair(CodeSectionRef(CodeFamily.IPC, "376"), CodeSectionRef(CodeFamily.BNS, "64")),
        CodePair(CodeSectionRef(CodeFamily.IPC, "506"), CodeSectionRef(CodeFamily.BNS, "351")),
        CodePair(CodeSectionRef(CodeFamily.IPC, "304B"), CodeSectionRef(CodeFamily.BNS, "80")),
        CodePair(CodeSectionRef(CodeFamily.IPC, "323"), CodeSectionRef(CodeFamily.BNS, "115")),
        CodePair(CodeSectionRef(CodeFamily.IPC, "379"), CodeSectionRef(CodeFamily.BNS, "303")),
        CodePair(CodeSectionRef(CodeFamily.IPC, "504"), CodeSectionRef(CodeFamily.BNS, "352")),
        CodePair(CodeSectionRef(CodeFamily.IPC, "120B"), CodeSectionRef(CodeFamily.BNS, "61")),
        // CrPC <-> BNSS
        CodePair(CodeSectionRef(CodeFamily.CRPC, "438"), CodeSectionRef(CodeFamily.BNSS, "482")),
        CodePair(CodeSectionRef(CodeFamily.CRPC, "439"), CodeSectionRef(CodeFamily.BNSS, "483")),
        CodePair(CodeSectionRef(CodeFamily.CRPC, "482"), CodeSectionRef(CodeFamily.BNSS, "528")),
        CodePair(CodeSectionRef(CodeFamily.CRPC, "125"), CodeSectionRef(CodeFamily.BNSS, "144")),
        CodePair(CodeSectionRef(CodeFamily.CRPC, "156"), CodeSectionRef(CodeFamily.BNSS, "175")),
        CodePair(CodeSectionRef(CodeFamily.CRPC, "154"), CodeSectionRef(CodeFamily.BNSS, "173")),
        CodePair(CodeSectionRef(CodeFamily.CRPC, "41"), CodeSectionRef(CodeFamily.BNSS, "35")),
        // IEA <-> BSA (act-level mapping)
        CodePair(CodeSectionRef(CodeFamily.IEA, ""), CodeSectionRef(CodeFamily.BSA, "")),
    )

    private val BIDIRECTIONAL_TERM_GROUPS: List<TermGroup> = listOf(
        TermGroup(
            triggers = listOf("bail"),
            expansionPhrases = listOf("जमानत", "ज़मानत"),
            displayLabels = listOf("जमानत"),
        ),
        TermGroup(
            triggers = listOf("जमानत", "ज़मानत"),
            expansionPhrases = listOf("bail"),
            displayLabels = listOf("bail"),
        ),
        TermGroup(
            triggers = listOf("injunction"),
            expansionPhrases = listOf("निषेधाज्ञा", "Order 39", "व्यादेश"),
            displayLabels = listOf("निषेधाज्ञा", "Order 39"),
        ),
        TermGroup(
            triggers = listOf("निषेधाज्ञा", "व्यादेश", "order 39"),
            expansionPhrases = listOf("injunction", "Order 39", "निषेधाज्ञा"),
            displayLabels = listOf("injunction", "Order 39"),
        ),
        TermGroup(
            triggers = listOf("murder"),
            expansionPhrases = listOf("हत्या"),
            displayLabels = listOf("हत्या"),
        ),
        TermGroup(
            triggers = listOf("हत्या"),
            expansionPhrases = listOf("murder"),
            displayLabels = listOf("murder"),
        ),
        TermGroup(
            triggers = listOf("divorce"),
            expansionPhrases = listOf("तलाक", "विवाह विच्छेद"),
            displayLabels = listOf("तलाक"),
        ),
        TermGroup(
            triggers = listOf("तलाक", "विवाह विच्छेद"),
            expansionPhrases = listOf("divorce"),
            displayLabels = listOf("divorce"),
        ),
        TermGroup(
            triggers = listOf("maintenance"),
            expansionPhrases = listOf("भरण-पोषण", "भरण पोषण", "गुजारा भत्ता"),
            displayLabels = listOf("भरण-पोषण"),
        ),
        TermGroup(
            triggers = listOf("भरण-पोषण", "भरण पोषण", "गुजारा भत्ता"),
            expansionPhrases = listOf("maintenance"),
            displayLabels = listOf("maintenance"),
        ),
        TermGroup(
            triggers = listOf("limitation"),
            expansionPhrases = listOf("परिसीमा", "मियाद"),
            displayLabels = listOf("परिसीमा"),
        ),
        TermGroup(
            triggers = listOf("परिसीमा", "मियाद"),
            expansionPhrases = listOf("limitation"),
            displayLabels = listOf("limitation"),
        ),
        TermGroup(
            triggers = listOf("eviction"),
            expansionPhrases = listOf("बेदखली"),
            displayLabels = listOf("बेदखली"),
        ),
        TermGroup(
            triggers = listOf("बेदखली"),
            expansionPhrases = listOf("eviction"),
            displayLabels = listOf("eviction"),
        ),
        TermGroup(
            triggers = listOf("partition"),
            expansionPhrases = listOf("बंटवारा", "बँटवारा", "विभाजन"),
            displayLabels = listOf("बंटवारा"),
        ),
        TermGroup(
            triggers = listOf("बंटवारा", "बँटवारा"),
            expansionPhrases = listOf("partition"),
            displayLabels = listOf("partition"),
        ),
        TermGroup(
            triggers = listOf("cheque", "check"),
            expansionPhrases = listOf("NI Act", "Section 138", "Sec. 138", "धारा 138"),
            displayLabels = listOf("NI Act", "Section 138"),
        ),
        TermGroup(
            triggers = listOf("ni act", "section 138", "sec 138", "sec. 138", "धारा 138"),
            expansionPhrases = listOf("cheque", "NI Act", "Section 138"),
            displayLabels = listOf("cheque", "NI Act", "Section 138"),
        ),
        TermGroup(
            triggers = listOf("writ"),
            expansionPhrases = listOf("Article 226", "रिट", "अनुच्छेद 226"),
            displayLabels = listOf("Article 226", "रिट"),
        ),
        TermGroup(
            triggers = listOf("रिट", "article 226", "art 226", "art. 226", "अनुच्छेद 226"),
            expansionPhrases = listOf("writ", "Article 226", "रिट"),
            displayLabels = listOf("writ", "Article 226"),
        ),
    )

    private val CODE_KEYWORD_PATTERN =
        "(?:ipc|i\\.p\\.c\\.?|indian\\s+penal\\s+code|bns|b\\.n\\.s\\.?|bharatiya\\s+nyaya\\s+sanhita|" +
            "crpc|cr\\.p\\.c\\.?|cr\\s+p\\s+c|criminal\\s+procedure\\s+code|" +
            "bnss|b\\.n\\.s\\.s\\.?|bharatiya\\s+nagarik\\s+suraksha\\s+sanhita|" +
            "आईपीसी|भा\\.दं\\.सं\\.?|भारतीय\\s+दंड\\s+संहिता|बीएनएसएस|बीएनएस|भारतीय\\s+न्याय\\s+संहिता|" +
            "सीआरपीसी|दं\\.प्र\\.सं\\.?|दंड\\s+प्रक्रिया\\s+संहिता|भारतीय\\s+नागरिक\\s+सुरक्षा\\s+संहिता)"

    private val SECTION_LABEL_PATTERN = "(?:sections?|secs?\\.?|u/s|धारा)"
    private val SECTION_NUM_PATTERN = "(\\d+(?:-?[A-Za-z])?)"

    // Matches: "IPC 302", "IPC section 302", "IPC sec. 302", "IPC की धारा 302", "Section 302 of the IPC"
    private val CODE_BEFORE_SECTION_REGEX = Regex(
        "\\b($CODE_KEYWORD_PATTERN)(?:\\s+(?:की|के|of(?:\\s+the)?|under(?:\\s+the)?))?(?:\\s+$SECTION_LABEL_PATTERN)?\\s+$SECTION_NUM_PATTERN\\b",
        RegexOption.IGNORE_CASE,
    )

    // Matches: "302 IPC", "section 302 IPC", "sec. 302 of the IPC", "धारा 302 आईपीसी", "धारा 302 बीएनएस"
    private val SECTION_BEFORE_CODE_REGEX = Regex(
        "(?:\\b$SECTION_LABEL_PATTERN\\s+)?$SECTION_NUM_PATTERN(?:\\s+(?:of(?:\\s+the)?|under(?:\\s+the)?|की|के))?\\s+($CODE_KEYWORD_PATTERN)\\b",
        RegexOption.IGNORE_CASE,
    )

    // Matches Devanagari code tokens reliably without \b issues on non-ASCII word boundaries
    private val DEVANAGARI_CODE_WITH_NUM_REGEX = Regex(
        "(?:(?<!\\p{L})(आईपीसी|भा\\.दं\\.सं\\.?|भारतीय\\s+दंड\\s+संहिता|बीएनएसएस|बीएनएस|भारतीय\\s+न्याय\\s+संहिता|सीआरपीसी|दं\\.प्र\\.सं\\.?|दंड\\s+प्रक्रिया\\s+संहिता|भारतीय\\s+नागरिक\\s+सुरक्षा\\s+संहिता)(?:\\s+(?:की|के))?(?:\\s+धारा)?\\s+(\\d+(?:-?[A-Za-z])?)(?![\\p{L}\\p{N}]))|" +
            "(?:(?:धारा\\s+)?(\\d+(?:-?[A-Za-z])?)(?:\\s+(?:की|के))?\\s+(आईपीसी|भा\\.दं\\.सं\\.?|भारतीय\\s+दंड\\s+संहिता|बीएनएसएस|बीएनएस|भारतीय\\s+न्याय\\s+संहिता|सीआरपीसी|दं\\.प्र\\.सं\\.?|दंड\\s+प्रक्रिया\\s+संहिता|भारतीय\\s+नागरिक\\s+सुरक्षा\\s+संहिता)(?!\\p{L}))",
        RegexOption.IGNORE_CASE,
    )

    private val ACT_IEA_REGEX = Regex("(?<!\\p{L})(?:iea|i\\.e\\.a\\.?|indian\\s+evidence\\s+act|evidence\\s+act|भारतीय\\s+साक्ष्य\\s+अधिनियम)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val ACT_BSA_REGEX = Regex("(?<!\\p{L})(?:bsa|b\\.s\\.a\\.?|bharatiya\\s+sakshya\\s+adhiniyam|बीएसए|भारतीय\\s+साक्ष्य\\s+अधिनियम)(?!\\p{L})", RegexOption.IGNORE_CASE)

    fun expand(rawQuery: String): ExpansionResult {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return ExpansionResult(emptyList(), emptyList())

        // Quoted phrase queries stay untouched (no expansion)
        if (trimmed.contains('"') || trimmed.contains('“') || trimmed.contains('”')) {
            return ExpansionResult(emptyList(), emptyList())
        }

        val normalizedQuery = ExtractiveSummarizer.normalizeDigits(trimmed)
        val searchPhrases = LinkedHashSet<String>()
        val displayLabels = LinkedHashSet<String>()

        // 1. Detect code + section references
        val detectedRefs = detectCodeSectionRefs(normalizedQuery)
        for (ref in detectedRefs) {
            val counterpart = findCounterpart(ref) ?: continue
            addSectionRefExpansions(counterpart, searchPhrases, displayLabels)
        }

        // 2. Detect IEA <-> BSA act-level mapping
        if (ACT_IEA_REGEX.containsMatchIn(normalizedQuery)) {
            searchPhrases.add("BSA")
            searchPhrases.add("Bharatiya Sakshya Adhiniyam")
            searchPhrases.add("बीएसए")
            displayLabels.add("BSA")
        }
        if (ACT_BSA_REGEX.containsMatchIn(normalizedQuery)) {
            searchPhrases.add("IEA")
            searchPhrases.add("Indian Evidence Act")
            displayLabels.add("IEA")
        }

        // 3. Detect English <-> Hindi legal term mappings
        val lowerQuery = normalizedQuery.lowercase()
        for (group in BIDIRECTIONAL_TERM_GROUPS) {
            val matched = group.triggers.any { trigger -> matchesTermTrigger(lowerQuery, trigger) }
            if (matched) {
                group.expansionPhrases.forEach { phrase ->
                    if (!isAlreadyExactQueryToken(lowerQuery, phrase)) {
                        searchPhrases.add(phrase)
                    }
                }
                group.displayLabels.forEach { label ->
                    if (!isAlreadyExactQueryToken(lowerQuery, label)) {
                        displayLabels.add(label)
                    }
                }
            }
        }

        // Never emit any bare number as an expansion phrase or label
        val safeSearchPhrases = searchPhrases.filterNot { it.isBlank() || it.all(Char::isDigit) }
        val safeDisplayLabels = displayLabels.filterNot { it.isBlank() || it.all(Char::isDigit) }

        return ExpansionResult(
            searchPhrases = safeSearchPhrases,
            displayLabels = safeDisplayLabels,
        )
    }

    private fun detectCodeSectionRefs(normalizedQuery: String): List<CodeSectionRef> {
        val found = LinkedHashSet<CodeSectionRef>()

        for (match in CODE_BEFORE_SECTION_REGEX.findAll(normalizedQuery)) {
            val family = parseCodeFamily(match.groupValues[1]) ?: continue
            val section = match.groupValues[2].uppercase()
            if (section.isNotEmpty()) {
                found.add(CodeSectionRef(family, section))
            }
        }

        for (match in SECTION_BEFORE_CODE_REGEX.findAll(normalizedQuery)) {
            val section = match.groupValues[1].uppercase()
            val family = parseCodeFamily(match.groupValues[2]) ?: continue
            if (section.isNotEmpty()) {
                found.add(CodeSectionRef(family, section))
            }
        }

        for (match in DEVANAGARI_CODE_WITH_NUM_REGEX.findAll(normalizedQuery)) {
            val codeText = match.groupValues[1].ifBlank { match.groupValues[4] }
            val section = match.groupValues[2].ifBlank { match.groupValues[3] }.uppercase()
            val family = parseCodeFamily(codeText) ?: continue
            if (section.isNotEmpty()) {
                found.add(CodeSectionRef(family, section))
            }
        }

        return found.toList()
    }

    private fun parseCodeFamily(rawCode: String): CodeFamily? {
        val cleaned = rawCode.lowercase().replace(Regex("\\s+"), " ").trim().trimEnd('.')
        return when {
            cleaned in setOf("ipc", "i.p.c", "indian penal code", "आईपीसी", "भा.दं.सं", "भारतीय दंड संहिता") -> CodeFamily.IPC
            cleaned in setOf("bns", "b.n.s", "bharatiya nyaya sanhita", "बीएनएस", "भारतीय न्याय संहिता") -> CodeFamily.BNS
            cleaned in setOf("crpc", "cr.p.c", "cr p c", "criminal procedure code", "सीआरपीसी", "दं.प्र.सं", "दंड प्रक्रिया संहिता") -> CodeFamily.CRPC
            cleaned in setOf("bnss", "b.n.s.s", "bharatiya nagarik suraksha sanhita", "बीएनएसएस", "भारतीय नागरिक सुरक्षा संहिता") -> CodeFamily.BNSS
            else -> null
        }
    }

    private fun findCounterpart(ref: CodeSectionRef): CodeSectionRef? {
        for (pair in CURATED_CODE_PAIRS) {
            if (pair.legacy.family == ref.family && pair.legacy.section.equals(ref.section, ignoreCase = true)) {
                return pair.modern
            }
            if (pair.modern.family == ref.family && pair.modern.section.equals(ref.section, ignoreCase = true)) {
                return pair.legacy
            }
        }
        return null
    }

    private fun addSectionRefExpansions(
        target: CodeSectionRef,
        searchPhrases: MutableSet<String>,
        displayLabels: MutableSet<String>,
    ) {
        if (target.section.isBlank()) return
        val sec = target.section
        // Every section expansion must be a quoted phrase paired with a prefix — never a bare number.
        searchPhrases.add("Section $sec")
        searchPhrases.add("Sec. $sec")
        searchPhrases.add("धारा $sec")
        searchPhrases.add("${target.family.canonical} $sec")
        when (target.family) {
            CodeFamily.IPC -> searchPhrases.add("आईपीसी $sec")
            CodeFamily.BNS -> searchPhrases.add("बीएनएस $sec")
            CodeFamily.CRPC -> searchPhrases.add("सीआरपीसी $sec")
            CodeFamily.BNSS -> searchPhrases.add("बीएनएसएस $sec")
            else -> Unit
        }
        displayLabels.add("Section $sec")
        displayLabels.add("${target.family.canonical} $sec")
    }

    private fun matchesTermTrigger(lowerQuery: String, trigger: String): Boolean {
        val pattern = Regex("(?<![\\p{L}\\p{N}])${Regex.escape(trigger.lowercase(java.util.Locale.ROOT))}(?![\\p{L}\\p{N}])")
        return pattern.containsMatchIn(lowerQuery)
    }

    private fun isAlreadyExactQueryToken(lowerQuery: String, candidate: String): Boolean {
        val pattern = Regex("(?<![\\p{L}\\p{N}])${Regex.escape(candidate.lowercase(java.util.Locale.ROOT))}(?![\\p{L}\\p{N}])")
        return pattern.containsMatchIn(lowerQuery)
    }
}
