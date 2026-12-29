package com.lpms.app.data

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.yield

enum class KeyFactCategory(val title: String) {
    AMOUNTS("Amounts"),
    CASE_NUMBERS("Case numbers"),
    COURTS("Courts"),
}

data class KeyFactItem(
    val category: KeyFactCategory,
    val label: String,
    val value: String,
    val snippet: String,
    val sourceId: Long,
    val sourceTitle: String,
    val pageNumber: Int?,
)

data class KeyFactsExtractionResult(
    val facts: List<KeyFactItem>,
    val isCapped: Boolean,
    val mostlyGarbled: Boolean,
)

/**
 * Offline regex extractor that identifies monetary amounts, case/FIR numbers,
 * and court names across English and Hindi legal documents, grouped by category.
 */
object KeyFactsExtractor {

    const val MAX_RESULTS = 200
    private const val BATCH_SIZE = 24
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    // 1. Amounts:
    //    - Currency symbol/prefix + number + optional Lakh/Crore/लाख/करोड़
    //    - Number + Lakh/Crore/लाख/करोड़/रुपये
    //    - Plain numbers with commas (e.g. 1,50,000 or 25,000.50)
    private val CURRENCY_PREFIX_AMOUNT_REGEX = Regex(
        "(?:₹|(?<!\\p{L})(?:Rs\\.?|INR|रुपये|रु\\.?))\\s*\\d[\\d,]*(?:\\.\\d+)?(?:\\s*(?:Lakhs?|Lacs?|Crores?|Thousand|लाख|करोड़|करोड|हजार|हज़ार))?(?:\\s*/-)?",
        RegexOption.IGNORE_CASE,
    )

    private val SUFFIXED_UNIT_AMOUNT_REGEX = Regex(
        "(?<![\\p{L}\\p{N}])\\d[\\d,]*(?:\\.\\d+)?\\s*(?:Lakhs?|Lacs?|Crores?|लाख|करोड़|करोड|रुपये)(?![\\p{L}\\p{M}])(?:\\s*(?:रुपये|only))?",
        RegexOption.IGNORE_CASE,
    )

    private val COMMA_NUMBER_AMOUNT_REGEX = Regex(
        "(?<![\\d/.\\-])\\d{1,3}(?:,\\d{2,3})+(?:\\.\\d+)?(?:\\s*/-)?(?![\\d/.\\-])",
    )

    // 2. Case & FIR numbers:
    //    FIR No., Crime No., Case No., W.P., Cr.M.P., Crl., CS/, OS/, SLP, एफआईआर, प्रकरण क्रमांक
    private val CASE_FIR_REGEX = Regex(
        pattern = buildString {
            append("(?:")
            append("\\b(?:FIR|F\\.I\\.R\\.?|Crime|Case|Criminal\\s+Case|Civil\\s+Suit|Execution\\s+Case|Misc\\.?\\s*Case)\\s*(?:No\\.?|Number|#|:)\\s*[A-Za-z0-9./-]*\\d+[A-Za-z0-9./-]*(?:\\s*(?:of|/)\\s*(?:19|20)?\\d{2,4})?")
            append("|")
            append("\\b(?:W\\.?P\\.?(?:\\s*\\([A-Za-z.]+\\))?|Cr\\.?M\\.?P\\.?|Crl\\.?(?:\\s*[A-Za-z.]+){0,2}|S\\.?L\\.?P\\.?(?:\\s*\\([A-Za-z.]+\\))?|M\\.?Cr\\.?C\\.?|F\\.?A\\.?|S\\.?A\\.?|R\\.?F\\.?A\\.?|R\\.?S\\.?A\\.?|C\\.?S\\.?|O\\.?S\\.?)(?:\\s*(?:No\\.?|/|(?=[0-9]))[\\s./-]*)?[A-Za-z0-9]+(?:[./-][A-Za-z0-9]+)*(?:\\s*(?:of|/)\\s*(?:19|20)?\\d{2,4})?")
            append("|")
            append("(?:एफआईआर|एफ\\.आई\\.आर\\.?|प्रकरण\\s+क्रमांक|अपराध\\s+क्रमांक|दांडिक\\s+प्रकरण|दीवानी\\s+प्रकरण)\\s*(?:सं\\.?|संख्या|क्र\\.?|क्रमांक|नंबर|No\\.?|:)?\\s*[A-Za-z0-9./-]*\\d+[A-Za-z0-9./-]*(?:\\s*/\\s*(?:19|20)?\\d{2,4})?")
            append(")")
        },
        options = setOf(RegexOption.IGNORE_CASE),
    )

    // 3. Court names (English & Hindi)
    private val COURT_REGEX = Regex(
        pattern = buildString {
            append("(?:")
            append("\\bSupreme\\s+Court(?:\\s+of\\s+India)?\\b")
            append("|")
            append("\\b(?:(?!The\\b|In\\b|Of\\b|Before\\b|Hon\\b)[A-Z][A-Za-z]+\\s+){0,2}High\\s+Court(?:\\s+of\\s+[A-Z][A-Za-z]+(?:\\s+[A-Z][A-Za-z]+){0,2})?\\b")
            append("|")
            append("\\b(?:Principal\\s+|Additional\\s+|Chief\\s+)?(?:District\\s+and\\s+Sessions|District\\s+&\\s+Sessions|District|Sessions|Family)\\s+Court\\b")
            append("|")
            append("\\b(?:Chief\\s+|Additional\\s+|Judicial\\s+)?Magistrate(?:\\s+Court)?\\b")
            append("|")
            append("\\b(?:(?!The\\b|In\\b|Before\\b)[A-Z][A-Za-z]+\\s+){0,3}(?:Tribunal|Consumer\\s+Commission|Lok\\s+Adalat)\\b")
            append("|")
            append("(?:सर्वोच्च\\s+न्यायालय|उच्चतम\\s+न्यायालय|(?:[\\u0904-\\u0963]+\\s+){0,2}उच्च\\s+न्यायालय|परिवार\\s+न्यायालय|जिला\\s+(?:एवं\\s+सत्र\\s+)?न्यायालय|सत्र\\s+न्यायालय|अधिकरण)")
            append(")")
        },
    )

    suspend fun extractFacts(chunks: List<ChunkWithSource>): KeyFactsExtractionResult {
        if (chunks.isEmpty()) {
            return KeyFactsExtractionResult(
                facts = emptyList(),
                isCapped = false,
                mostlyGarbled = false,
            )
        }

        val facts = mutableListOf<KeyFactItem>()
        val seenKeys = HashSet<String>()
        var garbledChunks = 0
        var isCapped = false

        fun tryAddFact(
            category: KeyFactCategory,
            rawText: String,
            range: IntRange,
            chunk: ChunkWithSource,
        ): Boolean {
            if (facts.size >= MAX_RESULTS) {
                isCapped = true
                return false
            }
            val label = rawText
                .substring(range.first, range.last + 1)
                .replace(MULTI_SPACE_REGEX, " ")
                .trim()
                .trimEnd(',', ';', ':')
            if (label.length < 2) return true

            val dedupeKey = "${category.name}|${label.lowercase()}|${chunk.sourceId}|${chunk.pageNumber ?: -1}"
            if (!seenKeys.add(dedupeKey)) return true

            facts.add(
                KeyFactItem(
                    category = category,
                    label = label,
                    value = category.title,
                    snippet = TimelineExtractor.extractSnippet(rawText, range),
                    sourceId = chunk.sourceId,
                    sourceTitle = chunk.sourceTitle,
                    pageNumber = chunk.pageNumber,
                ),
            )
            if (facts.size >= MAX_RESULTS) {
                isCapped = true
            }
            return !isCapped
        }

        for (batch in chunks.chunked(BATCH_SIZE)) {
            currentCoroutineContext().ensureActive()
            if (isCapped) break

            for (chunk in batch) {
                val rawText = chunk.text
                if (rawText.isBlank()) continue
                if (TimelineExtractor.isChunkGarbled(rawText)) {
                    garbledChunks++
                    continue
                }

                // 1-to-1 digit normalization preserves indices into rawText
                val normalizedText = ExtractiveSummarizer.normalizeDigits(rawText)
                val amountRanges = mutableListOf<IntRange>()

                // Category 1: Amounts (specific currency matches first, then comma-formatted numbers)
                for (match in CURRENCY_PREFIX_AMOUNT_REGEX.findAll(normalizedText)) {
                    amountRanges.add(match.range)
                    if (!tryAddFact(KeyFactCategory.AMOUNTS, rawText, match.range, chunk)) break
                }
                if (isCapped) break

                for (match in SUFFIXED_UNIT_AMOUNT_REGEX.findAll(normalizedText)) {
                    if (amountRanges.any { match.range.first <= it.last && match.range.last >= it.first }) {
                        continue
                    }
                    amountRanges.add(match.range)
                    if (!tryAddFact(KeyFactCategory.AMOUNTS, rawText, match.range, chunk)) break
                }
                if (isCapped) break

                for (match in COMMA_NUMBER_AMOUNT_REGEX.findAll(normalizedText)) {
                    if (amountRanges.any { match.range.first <= it.last && match.range.last >= it.first }) {
                        continue
                    }
                    amountRanges.add(match.range)
                    if (!tryAddFact(KeyFactCategory.AMOUNTS, rawText, match.range, chunk)) break
                }
                if (isCapped) break

                // Category 2: Case & FIR numbers
                for (match in CASE_FIR_REGEX.findAll(normalizedText)) {
                    if (!tryAddFact(KeyFactCategory.CASE_NUMBERS, rawText, match.range, chunk)) break
                }
                if (isCapped) break

                // Category 3: Court names
                for (match in COURT_REGEX.findAll(rawText)) {
                    if (!tryAddFact(KeyFactCategory.COURTS, rawText, match.range, chunk)) break
                }
                if (isCapped) break
            }
            yield()
        }

        val sortedGrouped = facts.sortedWith(
            compareBy<KeyFactItem> { it.category.ordinal }
                .thenBy { it.sourceId }
                .thenBy { it.pageNumber ?: 0 },
        )
        val mostlyGarbled = garbledChunks > chunks.size / 2

        return KeyFactsExtractionResult(
            facts = sortedGrouped,
            isCapped = isCapped,
            mostlyGarbled = mostlyGarbled,
        )
    }
}
