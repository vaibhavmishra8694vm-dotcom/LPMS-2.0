package com.lpms.app.data

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.yield

data class CitationMatch(
    val label: String,
    val value: String,
    val snippet: String,
    val sourceId: Long,
    val sourceTitle: String,
    val pageNumber: Int?,
)

data class CitationExtractionResult(
    val citations: List<CitationMatch>,
    val isCapped: Boolean,
    val mostlyGarbled: Boolean,
)

/**
 * Offline regex extractor that finds law report citations (AIR, SCC, SCC OnLine, CrLJ, SCR, etc.)
 * and formal case titles ("X vs. Y", "X v. Y", "X बनाम Y") without calling any AI or external DB.
 */
object CitationFinder {

    const val MAX_RESULTS = 200
    private const val BATCH_SIZE = 24
    private const val MAX_PARTY_SIDE_CHARS = 60
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    // 1. Law report citations:
    //    - AIR 1950 SC 124 / AIR OnLine 2021 SC 45
    //    - (2010) 5 SCC 123 / [2015] 4 SCR 88
    //    - 2021 SCC OnLine SC 1234 / SCC OnLine Del 456
    //    - 2015 CrLJ 123 / 2012 SCR 45 / 2018 CriLJ 100 / 2015 (2) SCC 45
    private val REPORT_CITATION_REGEX = Regex(
        pattern = buildString {
            append("(?:")
            append("\\bAIR\\s+(?:OnLine\\s+)?(?:19|20)\\d{2}\\s+[A-Z][A-Za-z.&()]{1,12}\\s+\\d+\\b")
            append("|")
            append("(?:\\(|\\[)\\s*(?:19|20)\\d{2}\\s*(?:\\)|\\])\\s*\\d+\\s+[A-Z][A-Za-z0-9.&]{1,15}(?:\\s*\\([A-Za-z.]+\\))?\\s+\\d+\\b")
            append("|")
            append("(?:\\b(?:19|20)\\d{2}\\s+)?\\bSCC\\s+OnLine\\s+[A-Z][A-Za-z.&]{1,12}\\s+\\d+\\b")
            append("|")
            append("\\b(?:19|20)\\d{2}\\s+(?:Cr\\.?\\s*L\\.?\\s*J\\.?|Cri\\.?\\s*L\\.?\\s*J\\.?|SCR|SCC|SCALE|DLT|MLJ|BLJR|MhLJ|KLT|ALD|ALT|GLR|BomCR|RCR(?:\\s*\\((?:Civil|Criminal|Crl\\.?)\\))?|JT|STPL|AllMR|MPHT|MPLJ|ILR)\\s+\\d+\\b")
            append("|")
            append("\\b(?:19|20)\\d{2}\\s*\\(\\d+\\)\\s*[A-Z][A-Za-z.]{1,10}\\s+\\d+\\b")
            append("|")
            append("\\b(?:19|20)\\d{2}\\s+INSC\\s+\\d+\\b")
            append(")")
        },
    )

    // 2. Case titles: "X vs. Y", "X v. Y", "X v/s Y", "X बनाम Y"
    //    Bounded to single line/clause, validated strictly in Kotlin for 1..6 words, <= 60 chars per side.
    private val CASE_NAME_REGEX = Regex(
        "([^\\n;:,()\\[\\]{}]{2,65}?)\\s+(vs\\.?|v\\.|v/s|बनाम)\\s+([^\\n;:,()\\[\\]{}]{2,65})",
        RegexOption.IGNORE_CASE,
    )

    private val NON_PARTY_WORDS = setOf(
        "see", "cf", "viz", "eg", "e.g", "ie", "i.e", "id", "ibid", "supra", "infra",
        "sec", "secs", "section", "sections", "art", "arts", "article", "articles",
        "order", "orders", "rule", "rules", "clause", "clauses", "para", "paras",
        "paragraph", "paragraphs", "page", "pages", "chapter", "part", "schedule",
        "vol", "volume", "no", "nos", "vide", "per", "under", "read", "held", "noted",
    )

    private val CONNECTOR_WORDS = setOf(
        "of", "and", "&", "for", "the", "at", "on", "in", "by", "to", "through", "with", "alias",
        "का", "की", "के", "एवं", "और", "द्वारा", "बनाम",
    )

    suspend fun findCitations(chunks: List<ChunkWithSource>): CitationExtractionResult {
        if (chunks.isEmpty()) {
            return CitationExtractionResult(
                citations = emptyList(),
                isCapped = false,
                mostlyGarbled = false,
            )
        }

        val results = mutableListOf<CitationMatch>()
        val seenKeys = HashSet<String>()
        var garbledChunks = 0
        var isCapped = false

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

                val normalizedText = ExtractiveSummarizer.normalizeDigits(rawText)
                val occupiedRanges = mutableListOf<IntRange>()

                // Pass 1: Reporter citations (AIR, SCC, SCC OnLine, CrLJ, SCR)
                for (match in REPORT_CITATION_REGEX.findAll(normalizedText)) {
                    val label = rawText
                        .substring(match.range.first, match.range.last + 1)
                        .replace(MULTI_SPACE_REGEX, " ")
                        .trim()
                    if (label.length < 5) continue

                    occupiedRanges.add(match.range)
                    val dedupeKey = "cit|${label.lowercase()}|${chunk.sourceId}|${chunk.pageNumber ?: -1}"
                    if (!seenKeys.add(dedupeKey)) continue

                    results.add(
                        CitationMatch(
                            label = label,
                            value = "Citation",
                            snippet = TimelineExtractor.extractSnippet(rawText, match.range),
                            sourceId = chunk.sourceId,
                            sourceTitle = chunk.sourceTitle,
                            pageNumber = chunk.pageNumber,
                        ),
                    )
                    if (results.size >= MAX_RESULTS) {
                        isCapped = true
                        break
                    }
                }
                if (isCapped) break

                // Pass 2: Case names ("X vs. Y", "X v. Y", "X बनाम Y")
                for (match in CASE_NAME_REGEX.findAll(rawText)) {
                    val leftRaw = match.groupValues[1].replace(MULTI_SPACE_REGEX, " ").trim()
                    val sep = match.groupValues[2]
                    val rightRaw = trimTrailingClause(match.groupValues[3])
                    if (leftRaw.isEmpty() || rightRaw.isEmpty()) continue

                    val leftSide = trimLeadingSentenceBreak(leftRaw)
                    if (!isValidPartySide(leftSide) || !isValidPartySide(rightRaw)) continue

                    val label = "$leftSide $sep $rightRaw"
                    val matchStart = match.range.last + 1 - match.value.length + match.value.indexOf(leftSide)
                    val adjustedStart = if (matchStart in match.range) matchStart else match.range.first
                    val adjustedEnd = (adjustedStart + label.length - 1).coerceAtMost(rawText.lastIndex)
                    val effectiveRange = adjustedStart..adjustedEnd

                    if (occupiedRanges.any { effectiveRange.first <= it.last && effectiveRange.last >= it.first }) {
                        continue
                    }

                    val dedupeKey = "case|${label.lowercase()}|${chunk.sourceId}|${chunk.pageNumber ?: -1}"
                    if (!seenKeys.add(dedupeKey)) continue

                    results.add(
                        CitationMatch(
                            label = label,
                            value = "Case name",
                            snippet = TimelineExtractor.extractSnippet(rawText, effectiveRange),
                            sourceId = chunk.sourceId,
                            sourceTitle = chunk.sourceTitle,
                            pageNumber = chunk.pageNumber,
                        ),
                    )
                    if (results.size >= MAX_RESULTS) {
                        isCapped = true
                        break
                    }
                }
                if (isCapped) break
            }
            yield()
        }

        val mostlyGarbled = garbledChunks > chunks.size / 2
        return CitationExtractionResult(
            citations = results,
            isCapped = isCapped,
            mostlyGarbled = mostlyGarbled,
        )
    }

    private fun trimLeadingSentenceBreak(rawLeft: String): String {
        val afterPeriod = rawLeft.substringAfterLast(". ").trim()
        val afterDanda = afterPeriod.substringAfterLast("। ").trim()
        return afterDanda.trimStart('"', '\'', '“', '‘', '-', '•', ' ')
    }

    private fun trimTrailingClause(rawRight: String): String {
        var cleaned = rawRight.replace(MULTI_SPACE_REGEX, " ").trim()
        // Stop before trailing sentence endings, citation tails, or lowercase sentence continuations
        val stopMarkers = listOf("।", "॥", " — ", " - ")
        for (marker in stopMarkers) {
            val idx = cleaned.indexOf(marker)
            if (idx > 0) cleaned = cleaned.substring(0, idx).trim()
        }
        // Cut at sentence-ending period (e.g. "State of Kerala. The court...") unless abbreviation
        val words = cleaned.split(' ').filter { it.isNotBlank() }
        val kept = mutableListOf<String>()
        for (word in words) {
            val trimmedWord = word.trimEnd(',', '"', '\'', '”', '’')
            if (kept.isNotEmpty() && isPlainSentenceStopWord(trimmedWord)) {
                break
            }
            kept.add(trimmedWord)
            if (kept.size >= 6) break
            if (trimmedWord.endsWith('.') && !isLegalNameAbbreviation(trimmedWord)) {
                kept[kept.lastIndex] = trimmedWord.trimEnd('.')
                break
            }
        }
        return kept.joinToString(" ").trim()
    }

    private fun isValidPartySide(side: String): Boolean {
        if (side.isEmpty() || side.length > MAX_PARTY_SIDE_CHARS) return false
        val words = side.split(' ').filter { it.isNotBlank() }
        if (words.isEmpty() || words.size > 6) return false

        val firstWord = words.first().trimStart('"', '\'', '“', '‘')
        if (!startsWithCapitalOrDevanagari(firstWord)) return false
        if (firstWord.trimEnd('.').lowercase() in NON_PARTY_WORDS) return false

        val lastWord = words.last().trimEnd('.', ',', '"', '\'', '”', '’')
        if (lastWord.isEmpty() || lastWord.lowercase() in CONNECTOR_WORDS) return false
        if (!startsWithCapitalOrDevanagari(lastWord)) return false

        var strongWordCount = 0
        for (word in words) {
            val clean = word.trim(',', '.', '"', '\'', '”', '’')
            if (clean.isEmpty()) continue
            val lower = clean.lowercase()
            if (lower in NON_PARTY_WORDS && words.size == 1) return false
            if (startsWithCapitalOrDevanagari(clean)) {
                strongWordCount++
            } else if (lower !in CONNECTOR_WORDS) {
                return false
            }
        }
        return strongWordCount >= 1
    }

    private fun startsWithCapitalOrDevanagari(word: String): Boolean {
        val ch = word.firstOrNull() ?: return false
        return ch in 'A'..'Z' || ch in '\u0904'..'\u0939' || ch in '\u0958'..'\u0961'
    }

    private fun isPlainSentenceStopWord(word: String): Boolean {
        val clean = word.trimEnd('.')
        val lower = clean.lowercase(java.util.Locale.ROOT)
        if (lower in CONNECTOR_WORDS) return false
        return !startsWithCapitalOrDevanagari(clean) && !clean.all { it.isDigit() }
    }

    private fun isLegalNameAbbreviation(word: String): Boolean {
        val lower = word.lowercase(java.util.Locale.ROOT)
        val known = setOf(
            "ltd.", "pvt.", "ors.", "anr.", "co.", "corp.", "inc.", "govt.",
            "m/s.", "dr.", "smt.", "shri.", "mr.", "mrs.", "ms.", "hon.",
        )
        if (lower in known) return true
        // Single-letter initial (e.g. "A.") or dotted acronym (e.g. "U.P.", "M.P.")
        if (word.length == 2 && word[0] in 'A'..'Z' && word[1] == '.') return true
        return word.count { it == '.' } >= 2 && word.first() in 'A'..'Z'
    }
}
