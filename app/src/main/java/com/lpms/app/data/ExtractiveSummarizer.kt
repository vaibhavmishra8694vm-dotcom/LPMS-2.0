package com.lpms.app.data

import com.lpms.app.ui.research.ChatPassage
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class ScoredSentence(
    val text: String,
    val sourceId: Long,
    val sourceTitle: String,
    val pageNumber: Int?,
    val originalOrder: Int,
    val score: Double,
)

/**
 * Offline extractive summarizer and relevance chunk selector supporting
 * both English and Hindi (Devanagari, including danda । / ॥ sentence boundaries).
 */
object ExtractiveSummarizer {

    private val WORD_REGEX = Regex("[\\p{L}\\p{M}\\p{N}]+")
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    // Common legal & general abbreviations that should not split a sentence on '.'
    private val ABBREVIATIONS = setOf(
        "sec", "secs", "art", "arts", "no", "nos", "vs", "v", "mr", "mrs", "ms", "dr",
        "shri", "smt", "hon", "hon'ble", "ltd", "pvt", "co", "corp", "inc", "govt",
        "dist", "dt", "p", "pp", "para", "paras", "vol", "cl", "sub", "cr", "ipc",
        "cpc", "crpc", "bns", "bnss", "bsa", "ors", "anr", "etc", "viz", "i.e", "e.g",
    )

    private val STOP_WORDS = setOf(
        // English
        "the", "and", "of", "to", "in", "is", "that", "for", "on", "with", "as", "by",
        "at", "from", "this", "it", "be", "are", "was", "were", "or", "an", "a", "have",
        "has", "had", "not", "but", "which", "their", "been", "shall", "may", "any",
        "such", "said", "under", "also", "into", "upon", "can", "will", "would", "could",
        "should", "about", "than", "then", "there", "these", "those", "they", "them",
        "we", "you", "your", "his", "her", "its", "our", "who", "whom", "whose", "what",
        "when", "where", "why", "how", "all", "each", "other", "more", "most", "some",
        "only", "very", "just", "over", "after", "before", "between", "through", "during",
        "without", "within", "same", "being", "having", "does", "did", "done", "out",
        "up", "down", "if", "so", "no", "yes", "one", "two",
        // Hindi (Devanagari)
        "के", "का", "की", "को", "में", "से", "है", "हैं", "पर", "ने", "और", "एक", "इस",
        "यह", "कि", "था", "थे", "थी", "लिए", "द्वारा", "तथा", "भी", "नहीं", "गया", "गई",
        "गए", "किया", "करने", "होता", "होती", "होते", "जो", "तो", "ही", "या", "अब", "जब",
        "तक", "कर", "रहे", "रहा", "रही", "अपने", "उनके", "इसके", "उस", "उन", "हम", "आप",
        "वे", "हो", "हुए", "हुई", "हुआ", "एवं", "अथवा", "यदि", "किन्तु", "परन्तु", "किसी",
        "सभी", "साथ", "बाद", "पूर्व", "अनुसार", "रूप", "प्रकार", "कहा", "जाता", "जाती",
    )

    private val LEGAL_SIGNAL_TERMS_ENGLISH = setOf(
        "held", "ordered", "dismissed", "allowed", "quashed", "ratio", "issue",
        "conclusion", "injunction", "bail", "limitation", "compensation",
        "acquitted", "convicted", "directed",
    )

    private const val LEGAL_SIGNAL_PHRASE_SET_ASIDE = "set aside"

    private val LEGAL_SIGNAL_TERMS_HINDI = setOf(
        "आदेश", "निष्कर्ष", "निर्णय", "याचिका", "जमानत", "निषेधाज्ञा",
        "खारिज", "मंजूर", "दोषमुक्त",
    )

    /**
     * Converts Devanagari digits (०–९) to ASCII digits (0–9) for matching only.
     * Never alters stored text.
     */
    fun normalizeDigits(text: String): String {
        if (text.isEmpty()) return text
        com.lpms.app.rust.LpmsRustCore.normalizeDigitsOrNull(text)?.let { return it }
        var hasDevanagariDigit = false
        for (ch in text) {
            if (ch in '\u0966'..'\u096F') {
                hasDevanagariDigit = true
                break
            }
        }
        if (!hasDevanagariDigit) return text

        val sb = StringBuilder(text.length)
        for (ch in text) {
            if (ch in '\u0966'..'\u096F') {
                sb.append(('0'.code + (ch.code - '\u0966'.code)).toChar())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Builds a concise offline bulleted brief from top retrieved passages without AI.
     * Returns "" if all passages look garbled.
     */
    fun buildOfflineBrief(
        query: String,
        passages: List<ChatPassage>,
        maxBullets: Int = 4,
    ): String {
        if (passages.isEmpty()) return ""

        val cleanPassages = passages.filterNot { isPassageGarbled(it.chunkText) }
        if (cleanPassages.isEmpty()) return ""

        val normalizedQuery = normalizeDigits(query).lowercase()
        val queryKeywords = WORD_REGEX.findAll(normalizedQuery)
            .map { it.value }
            .filter { token ->
                (token.length > 1 || token.all(Char::isDigit)) && token !in STOP_WORDS
            }
            .toSet()

        val expandedPhrases = LegalQueryExpander.expand(query)
            .searchPhrases
            .map { normalizeDigits(it).lowercase() }
            .filter { it.isNotBlank() }

        data class BriefCandidate(
            val passageNumber: Int,
            val sentence: String,
            val words: Set<String>,
            val queryMatchScore: Double,
            val totalScore: Double,
            val sentenceIndex: Int,
        )

        val candidates = mutableListOf<BriefCandidate>()
        for (passage in cleanPassages) {
            val sentences = splitSentences(passage.chunkText)
            val totalInPassage = sentences.size
            sentences.forEachIndexed { idx, rawSentence ->
                val clipped = if (rawSentence.length > 320) {
                    rawSentence.take(317).trimEnd() + "…"
                } else {
                    rawSentence
                }
                val normalizedSentence = normalizeDigits(clipped).lowercase()
                val sentenceTokens = WORD_REGEX.findAll(normalizedSentence)
                    .map { it.value }
                    .toList()
                val meaningfulWords = sentenceTokens
                    .filter { (it.length > 1 || it.all(Char::isDigit)) && it !in STOP_WORDS }
                    .toSet()

                var queryMatchScore = 0.0
                if (queryKeywords.isNotEmpty() && sentenceTokens.isNotEmpty()) {
                    val tokenSet = sentenceTokens.toSet()
                    var matchedDirect = 0
                    for (kw in queryKeywords) {
                        if (kw in tokenSet || normalizedSentence.contains(kw)) {
                            matchedDirect++
                        }
                    }
                    queryMatchScore += matchedDirect.toDouble() * 1.4
                    if (matchedDirect == queryKeywords.size) {
                        queryMatchScore += 0.8
                    }
                }

                if (expandedPhrases.isNotEmpty()) {
                    var matchedExpanded = 0
                    for (phrase in expandedPhrases) {
                        if (normalizedSentence.contains(phrase)) {
                            matchedExpanded++
                        }
                    }
                    queryMatchScore += min(matchedExpanded, 2) * 0.75
                }

                val legalBoost = computeLegalSignalBoost(normalizedSentence)
                val positionBoost = if (totalInPassage >= 3 && (idx == 0 || idx == totalInPassage - 1)) {
                    0.25
                } else {
                    0.0
                }
                val passageRankBonus = ((passages.size - passage.number + 1).coerceAtLeast(1)) * 0.08
                val totalScore = queryMatchScore + (legalBoost * 0.9) + positionBoost + passageRankBonus

                candidates.add(
                    BriefCandidate(
                        passageNumber = passage.number,
                        sentence = clipped,
                        words = if (meaningfulWords.isNotEmpty()) meaningfulWords else sentenceTokens.toSet(),
                        queryMatchScore = queryMatchScore,
                        totalScore = totalScore,
                        sentenceIndex = idx,
                    ),
                )
            }
        }

        val limit = maxBullets.coerceIn(1, 4)
        val hasStrongMatch = candidates.any { it.queryMatchScore > 0.0 || computeLegalSignalBoost(normalizeDigits(it.sentence).lowercase()) > 0.0 }

        if (candidates.isEmpty() || !hasStrongMatch) {
            val leadPassage = cleanPassages.first()
            val leadSentence = splitSentences(leadPassage.chunkText).firstOrNull()
                ?.let { if (it.length > 320) it.take(317).trimEnd() + "…" else it }
                ?: leadPassage.chunkText.replace(MULTI_SPACE_REGEX, " ").trim().take(260)
                    .let { if (leadPassage.chunkText.length > 260) "$it…" else it }
            return if (leadSentence.isBlank()) "" else "• $leadSentence [${leadPassage.number}]"
        }

        val sorted = candidates.sortedWith(
            compareByDescending<BriefCandidate> { it.totalScore }
                .thenBy { it.passageNumber }
                .thenBy { it.sentenceIndex },
        )

        val selected = mutableListOf<BriefCandidate>()
        for (candidate in sorted) {
            if (selected.size >= limit) break
            val isDuplicate = selected.any { existing ->
                wordOverlapRatio(existing.words, candidate.words) > 0.70
            }
            if (!isDuplicate) {
                selected.add(candidate)
            }
        }

        if (selected.isEmpty()) {
            val leadPassage = cleanPassages.first()
            val lead = sorted.first()
            return "• ${lead.sentence} [${leadPassage.number}]"
        }

        return selected.joinToString("\n") { item ->
            "• ${item.sentence} [${item.passageNumber}]"
        }
    }

    private fun isPassageGarbled(text: String): Boolean {
        if (text.isBlank()) return false
        var nonWhitespace = 0
        var replacementCount = 0
        for (ch in text) {
            if (ch.isWhitespace()) continue
            nonWhitespace++
            if (ch == '\uFFFD') replacementCount++
        }
        if (nonWhitespace > 0 && (replacementCount.toFloat() / nonWhitespace.toFloat()) > 0.03f) {
            return true
        }
        return TextQualityChecker.isTextGarbled(text)
    }

    private fun wordOverlapRatio(a: Set<String>, b: Set<String>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val minSize = min(a.size, b.size)
        if (minSize == 0) return 0.0
        var overlap = 0
        for (w in a) {
            if (w in b) overlap++
        }
        return overlap.toDouble() / minSize.toDouble()
    }

    fun summarize(
        chunks: List<ChunkWithSource>,
        minSentences: Int = 8,
        maxSentences: Int = 12,
    ): List<ScoredSentence> {
        val scored = extractAndScoreSentences(chunks)
        if (scored.isEmpty()) return emptyList()
        val targetCount = when {
            scored.size <= minSentences -> scored.size
            scored.size <= maxSentences -> scored.size
            else -> min(maxSentences, max(minSentences, (scored.size * 0.25).toInt().coerceIn(minSentences, maxSentences)))
        }
        return scored
            .sortedByDescending { it.score }
            .take(targetCount)
            .sortedBy { it.originalOrder }
    }

    fun keyPoints(
        chunks: List<ChunkWithSource>,
        count: Int = 10,
    ): List<ScoredSentence> {
        val scored = extractAndScoreSentences(chunks)
        if (scored.isEmpty()) return emptyList()
        return scored
            .sortedByDescending { it.score }
            .take(count.coerceAtMost(scored.size))
            .sortedBy { it.originalOrder }
    }

    /**
     * Picks up to ~maxChars of chunks combining evenly-spaced coverage across the
     * source(s) plus the highest word-frequency scoring chunks, returned in original order.
     */
    fun selectPassagesForGemini(
        chunks: List<ChunkWithSource>,
        maxChars: Int = 6000,
    ): List<ChunkWithSource> {
        if (chunks.isEmpty()) return emptyList()
        val totalChars = chunks.sumOf { it.text.length }
        if (totalChars <= maxChars) return chunks

        val wordFreq = buildWordFrequency(chunks.map { it.text })
        val maxFreq = wordFreq.values.maxOrNull()?.toDouble()?.coerceAtLeast(1.0) ?: 1.0

        val chunkScores = chunks.mapIndexed { idx, chunk ->
            idx to scoreText(chunk.text, wordFreq, maxFreq)
        }

        val selectedIndices = linkedSetOf<Int>()
        var usedChars = 0

        // 1. Evenly spaced anchors across the document (~45% of budget)
        val anchorBudget = (maxChars * 0.45).toInt()
        val anchorCount = min(6, chunks.size)
        if (anchorCount > 0) {
            for (slot in 0 until anchorCount) {
                val idx = if (anchorCount == 1) {
                    0
                } else {
                    ((slot.toDouble() / (anchorCount - 1).toDouble()) * (chunks.size - 1)).toInt()
                        .coerceIn(0, chunks.lastIndex)
                }
                if (idx !in selectedIndices) {
                    val len = chunks[idx].text.length.coerceAtMost(1400)
                    if (usedChars + len <= anchorBudget || selectedIndices.isEmpty()) {
                        selectedIndices.add(idx)
                        usedChars += len
                    }
                }
            }
        }

        // 2. Highest scoring remaining chunks up to maxChars
        for ((idx, _) in chunkScores.sortedByDescending { it.second }) {
            if (idx in selectedIndices) continue
            val len = chunks[idx].text.length.coerceAtMost(1400)
            if (usedChars + len > maxChars && selectedIndices.isNotEmpty()) continue
            selectedIndices.add(idx)
            usedChars += len
            if (usedChars >= maxChars) break
        }

        return selectedIndices.sorted().map { chunks[it] }
    }

    /**
     * Estimates total tokens (input + output) for confirmation before calling Gemini.
     */
    fun estimateTokens(
        selectedChunks: List<ChunkWithSource>,
        expectedOutputTokens: Int,
        promptOverheadChars: Int = 520,
    ): Int {
        val textChars = selectedChunks.sumOf { it.text.length.coerceAtMost(1400) + 40 }
        // Mixed English + Devanagari averages roughly ~3.2-3.5 chars per token.
        val inputTokens = ((textChars + promptOverheadChars) / 3.3).toInt().coerceAtLeast(60)
        val rawTotal = inputTokens + (expectedOutputTokens / 2).coerceAtLeast(150)
        return ((rawTotal + 25) / 50) * 50
    }

    fun splitSentences(rawText: String): List<String> {
        if (rawText.isBlank()) return emptyList()
        val normalized = rawText
            .replace("\r\n", "\n")
            .replace('\r', '\n')
        val out = mutableListOf<String>()
        val current = StringBuilder()

        fun flush() {
            val cleaned = current.toString().replace(MULTI_SPACE_REGEX, " ").trim()
            current.clear()
            if (cleaned.length >= 24 && WORD_REGEX.findAll(cleaned).count() >= 4) {
                out.add(cleaned)
            }
        }

        val len = normalized.length
        var i = 0
        while (i < len) {
            val ch = normalized[i]
            if (ch == '\n') {
                val nextIsNewline = (i + 1 < len && normalized[i + 1] == '\n')
                if (nextIsNewline) {
                    flush()
                    i += 2
                    continue
                } else {
                    current.append(' ')
                    i++
                    continue
                }
            }

            current.append(ch)

            val isBoundaryPunct = ch == '।' || ch == '॥' || ch == '!' || ch == '?' || ch == '.'
            if (isBoundaryPunct) {
                val nextChar = if (i + 1 < len) normalized[i + 1] else ' '
                val followedByBreak = nextChar.isWhitespace() || nextChar == '"' || nextChar == '\'' || nextChar == ')' || nextChar == ']'
                if (followedByBreak) {
                    val isAbbrev = ch == '.' && endsWithAbbreviation(current)
                    val isDecimalOrNumber = ch == '.' && i > 0 && normalized[i - 1].isDigit() && i + 1 < len && normalized[i + 1].isDigit()
                    if (!isAbbrev && !isDecimalOrNumber) {
                        // Consume trailing double danda or closing quote
                        if (i + 1 < len && (normalized[i + 1] == '॥' || normalized[i + 1] == '"' || normalized[i + 1] == ')')) {
                            i++
                            current.append(normalized[i])
                        }
                        flush()
                    }
                }
            }
            i++
        }
        flush()
        return out
    }

    private fun endsWithAbbreviation(sb: StringBuilder): Boolean {
        val text = sb.toString().trimEnd('.')
        val lastToken = text.substringAfterLast(' ').substringAfterLast('(').lowercase()
        if (lastToken.isEmpty()) return false
        if (lastToken.length == 1 && lastToken[0].isLetter()) return true
        return lastToken in ABBREVIATIONS
    }

    private fun extractAndScoreSentences(chunks: List<ChunkWithSource>): List<ScoredSentence> {
        if (chunks.isEmpty()) return emptyList()

        val rawSentences = mutableListOf<ScoredSentence>()
        val seenNormalized = HashSet<String>()
        var order = 0

        for (chunk in chunks) {
            val sentences = splitSentences(chunk.text)
            for (sentence in sentences) {
                val clipped = if (sentence.length > 360) sentence.take(357).trimEnd() + "…" else sentence
                val dedupeKey = clipped.lowercase().replace(MULTI_SPACE_REGEX, " ")
                if (seenNormalized.add(dedupeKey)) {
                    rawSentences.add(
                        ScoredSentence(
                            text = clipped,
                            sourceId = chunk.sourceId,
                            sourceTitle = chunk.sourceTitle,
                            pageNumber = chunk.pageNumber,
                            originalOrder = order++,
                            score = 0.0,
                        ),
                    )
                }
            }
        }

        if (rawSentences.isEmpty()) {
            // Fallback if text had no standard sentence delimiters
            return chunks.take(10).mapIndexed { idx, chunk ->
                val clipped = chunk.text.replace(MULTI_SPACE_REGEX, " ").trim().take(280)
                ScoredSentence(
                    text = clipped,
                    sourceId = chunk.sourceId,
                    sourceTitle = chunk.sourceTitle,
                    pageNumber = chunk.pageNumber,
                    originalOrder = idx,
                    score = 1.0,
                )
            }
        }

        val wordFreq = buildWordFrequency(rawSentences.map { it.text })
        val maxFreq = wordFreq.values.maxOrNull()?.toDouble()?.coerceAtLeast(1.0) ?: 1.0

        val totalBySource = rawSentences.groupingBy { it.sourceId }.eachCount()
        val seenCountBySource = HashMap<Long, Int>()

        return rawSentences.map { item ->
            val sourceTotal = totalBySource[item.sourceId] ?: 1
            val idxInSource = seenCountBySource[item.sourceId] ?: 0
            seenCountBySource[item.sourceId] = idxInSource + 1

            val nearStartOrEnd = sourceTotal >= 4 && (
                idxInSource < max(2, (sourceTotal * 0.15).toInt()) ||
                    idxInSource >= sourceTotal - max(2, (sourceTotal * 0.15).toInt())
                )
            val baseScore = scoreText(item.text, wordFreq, maxFreq)
            val positionalMultiplier = if (nearStartOrEnd) 1.18 else 1.0
            item.copy(score = baseScore * positionalMultiplier)
        }
    }

    private fun buildWordFrequency(texts: List<String>): Map<String, Int> {
        val freq = HashMap<String, Int>()
        for (text in texts) {
            val normalized = normalizeDigits(text)
            for (match in WORD_REGEX.findAll(normalized)) {
                val token = match.value.lowercase()
                if (token.length <= 1 || token in STOP_WORDS) continue
                freq[token] = (freq[token] ?: 0) + 1
            }
        }
        return freq
    }

    private fun scoreText(
        text: String,
        wordFreq: Map<String, Int>,
        maxFreq: Double,
    ): Double {
        val normalized = normalizeDigits(text)
        val tokens = WORD_REGEX.findAll(normalized)
            .map { it.value.lowercase() }
            .filter { it.length > 1 && it !in STOP_WORDS }
            .toList()
        if (tokens.isEmpty()) return 0.0

        val uniqueTokens = tokens.distinct()
        var sum = 0.0
        for (tok in uniqueTokens) {
            val f = wordFreq[tok] ?: 0
            sum += f.toDouble() / maxFreq
        }
        val lengthFactor = sqrt(tokens.size.toDouble().coerceAtLeast(1.0))
        val idealLengthBonus = if (tokens.size in 7..32) 1.15 else 1.0
        val legalMultiplier = 1.0 + computeLegalSignalBoost(normalized.lowercase()) * 0.25
        return (sum / lengthFactor) * idealLengthBonus * legalMultiplier
    }

    private fun computeLegalSignalBoost(lowerNormalizedText: String): Double {
        if (lowerNormalizedText.isEmpty()) return 0.0
        var matches = 0
        if (lowerNormalizedText.contains(LEGAL_SIGNAL_PHRASE_SET_ASIDE)) {
            matches++
        }
        val tokens = WORD_REGEX.findAll(lowerNormalizedText).map { it.value }.toSet()
        for (term in LEGAL_SIGNAL_TERMS_ENGLISH) {
            if (term in tokens) matches++
        }
        for (term in LEGAL_SIGNAL_TERMS_HINDI) {
            if (term in tokens || lowerNormalizedText.contains(term)) matches++
        }
        return min(matches, 3).toDouble() * 0.45
    }
}
