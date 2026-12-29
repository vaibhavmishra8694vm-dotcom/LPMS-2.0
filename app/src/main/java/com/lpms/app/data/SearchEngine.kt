package com.lpms.app.data

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.ln
import kotlin.math.max

data class SearchResult(
    val chunkId: Long,
    val sourceId: Long,
    val sourceTitle: String,
    val sourceType: String,
    val chunkIndex: Int,
    val pageNumber: Int?,
    val chunkText: String,
    val snippet: String,
    val highlightRanges: List<IntRange>,
    val score: Double,
    val usedExpansions: List<String> = emptyList(),
)

data class ParsedSearchQuery(
    val phrases: List<String>,
    val terms: List<String>,
) {
    val isEmpty: Boolean
        get() = phrases.isEmpty() && terms.isEmpty()
}

/**
 * Offline search engine over Room FTS4 (unicode61) chunks.
 * Supports Hindi (Devanagari) and English, exact quoted phrases (e.g. "Order 39 Rule 1"),
 * prefix matching, BM25-style ranking via FTS4 matchinfo('pcnalx'), and snippet highlighting.
 */
class SearchEngine(
    private val chunkDao: ChunkDao,
) {

    suspend fun search(
        notebookId: Long,
        query: String,
        limit: Int = 10,
    ): List<SearchResult> {
        val parsed = parseQuery(query)
        if (parsed.isEmpty || limit <= 0) return emptyList()

        val hasQuotes = query.contains('"') || query.contains('“') || query.contains('”')
        val rawLimit = max(limit * 6, 60)
        val andFtsQuery = buildFtsQuery(parsed, useOr = false)

        val candidatesById = LinkedHashMap<Long, ScoredCandidate>()
        var cachedEnabledChunks: List<ChunkWithSource>? = null

        suspend fun getEnabledChunks(): List<ChunkWithSource> {
            return cachedEnabledChunks ?: chunkDao.getEnabledChunksInNotebook(notebookId).also {
                cachedEnabledChunks = it
            }
        }

        suspend fun safeFtsSearch(ftsQuery: String): List<ChunkSearchRow> {
            return try {
                chunkDao.searchFtsWithMatchInfo(
                    notebookId = notebookId,
                    ftsQuery = ftsQuery,
                    rawLimit = rawLimit,
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Throwable) {
                emptyList()
            }
        }

        if (andFtsQuery.isNotBlank()) {
            val rows = safeFtsSearch(andFtsQuery)

            for (row in rows) {
                if (!matchesAllExactPhrases(row.text, parsed.phrases)) continue
                val baseScore = computeBm25FromMatchInfo(row.matchInfo)
                val boostedScore = applyRelevanceBoosts(
                    baseScore = baseScore,
                    text = row.text,
                    sourceTitle = row.sourceTitle,
                    parsed = parsed,
                )
                candidatesById[row.chunkId] = ScoredCandidate(
                    chunkId = row.chunkId,
                    sourceId = row.sourceId,
                    sourceTitle = row.sourceTitle,
                    sourceType = row.sourceType,
                    chunkIndex = row.chunkIndex,
                    pageNumber = row.pageNumber,
                    text = row.text,
                    score = boostedScore,
                    isDirect = true,
                )
            }
        }

        // If strict AND had few hits and there are multiple terms without quotes, widen with OR
        if (candidatesById.size < limit && parsed.phrases.isEmpty() && parsed.terms.size > 1) {
            val orFtsQuery = buildFtsQuery(parsed, useOr = true)
            if (orFtsQuery.isNotBlank()) {
                val rows = safeFtsSearch(orFtsQuery)

                for (row in rows) {
                    if (candidatesById.containsKey(row.chunkId)) continue
                    val baseScore = computeBm25FromMatchInfo(row.matchInfo) * 0.7
                    val boostedScore = applyRelevanceBoosts(
                        baseScore = baseScore,
                        text = row.text,
                        sourceTitle = row.sourceTitle,
                        parsed = parsed,
                    )
                    candidatesById[row.chunkId] = ScoredCandidate(
                        chunkId = row.chunkId,
                        sourceId = row.sourceId,
                        sourceTitle = row.sourceTitle,
                        sourceType = row.sourceType,
                        chunkIndex = row.chunkIndex,
                        pageNumber = row.pageNumber,
                        text = row.text,
                        score = boostedScore,
                        isDirect = true,
                    )
                }
            }
        }

        // Unicode / Devanagari fallback when FTS4 tokenizer misses combining matras, punctuation, or Devanagari digits
        if (candidatesById.isEmpty()) {
            val enabledChunks = getEnabledChunks()
            val fallbackScored = scoreFallbackChunks(enabledChunks, parsed, isDirect = true)
            for (candidate in fallbackScored) {
                candidatesById[candidate.chunkId] = candidate
            }
        }

        // Legal query expansion when fewer than 3 direct hits on unquoted queries
        var usedExpansions = emptyList<String>()
        var expandedHighlightParsed: ParsedSearchQuery? = null
        if (!hasQuotes && candidatesById.size < 3) {
            val expansion = LegalQueryExpander.expand(query)
            if (!expansion.isEmpty) {
                usedExpansions = expansion.displayLabels
                expandedHighlightParsed = buildExpansionHighlightParsed(parsed, expansion.searchPhrases)

                val expansionFtsQuery = buildExpansionFtsQuery(expansion.searchPhrases)
                var addedViaFts = 0
                if (expansionFtsQuery.isNotBlank()) {
                    val rows = safeFtsSearch(expansionFtsQuery)

                    for (row in rows) {
                        if (candidatesById.containsKey(row.chunkId)) continue
                        if (!matchesAnyExpansionPhrase(row.text, expansion.searchPhrases)) continue
                        val baseScore = computeBm25FromMatchInfo(row.matchInfo) * 0.65
                        val boostedScore = applyExpansionBoosts(
                            baseScore = baseScore,
                            text = row.text,
                            sourceTitle = row.sourceTitle,
                            phrases = expansion.searchPhrases,
                        )
                        candidatesById[row.chunkId] = ScoredCandidate(
                            chunkId = row.chunkId,
                            sourceId = row.sourceId,
                            sourceTitle = row.sourceTitle,
                            sourceType = row.sourceType,
                            chunkIndex = row.chunkIndex,
                            pageNumber = row.pageNumber,
                            text = row.text,
                            score = boostedScore,
                            isDirect = false,
                        )
                        addedViaFts++
                    }
                }

                // Devanagari / punctuation fallback for expanded phrases if FTS missed them
                if (addedViaFts == 0) {
                    val enabledChunks = getEnabledChunks()
                    val fallbackExpanded = scoreExpansionFallbackChunks(
                        chunks = enabledChunks,
                        phrases = expansion.searchPhrases,
                    )
                    for (candidate in fallbackExpanded) {
                        if (!candidatesById.containsKey(candidate.chunkId)) {
                            candidatesById[candidate.chunkId] = candidate
                        }
                    }
                }
            }
        }

        val combinedHighlightParsed = expandedHighlightParsed ?: parsed

        return candidatesById.values
            .sortedWith(
                compareByDescending<ScoredCandidate> { it.isDirect }
                    .thenByDescending { it.score }
                    .thenBy { it.sourceId }
                    .thenBy { it.chunkIndex },
            )
            .take(limit)
            .map { candidate ->
                val snippetQuery = if (candidate.isDirect) parsed else combinedHighlightParsed
                val (snippet, highlightRanges) = buildHighlightedSnippet(candidate.text, snippetQuery)
                SearchResult(
                    chunkId = candidate.chunkId,
                    sourceId = candidate.sourceId,
                    sourceTitle = candidate.sourceTitle,
                    sourceType = candidate.sourceType,
                    chunkIndex = candidate.chunkIndex,
                    pageNumber = candidate.pageNumber,
                    chunkText = candidate.text,
                    snippet = snippet,
                    highlightRanges = highlightRanges,
                    score = candidate.score,
                    usedExpansions = usedExpansions,
                )
            }
    }

    private data class ScoredCandidate(
        val chunkId: Long,
        val sourceId: Long,
        val sourceTitle: String,
        val sourceType: String,
        val chunkIndex: Int,
        val pageNumber: Int?,
        val text: String,
        val score: Double,
        val isDirect: Boolean,
    )

    private fun scoreFallbackChunks(
        chunks: List<ChunkWithSource>,
        parsed: ParsedSearchQuery,
        isDirect: Boolean = true,
    ): List<ScoredCandidate> {
        if (chunks.isEmpty()) return emptyList()
        val totalDocs = chunks.size.toDouble()
        val avgLen = chunks.map { it.text.length.coerceAtLeast(1) }.average().coerceAtLeast(1.0)
        val needles = (parsed.phrases + parsed.terms).map { ExtractiveSummarizer.normalizeDigits(it) }
        if (needles.isEmpty()) return emptyList()

        val docFreq = IntArray(needles.size)
        val perChunkCounts = Array(chunks.size) { IntArray(needles.size) }

        chunks.forEachIndexed { chunkIdx, chunk ->
            val normText = ExtractiveSummarizer.normalizeDigits(chunk.text)
            if (!matchesAllExactPhrases(normText, parsed.phrases.map { ExtractiveSummarizer.normalizeDigits(it) })) {
                return@forEachIndexed
            }
            needles.forEachIndexed { needleIdx, needle ->
                val count = countOccurrencesIgnoreCase(normText, needle)
                perChunkCounts[chunkIdx][needleIdx] = count
                if (count > 0) docFreq[needleIdx]++
            }
        }

        val k1 = 1.2
        val b = 0.75
        val results = mutableListOf<ScoredCandidate>()

        chunks.forEachIndexed { chunkIdx, chunk ->
            val counts = perChunkCounts[chunkIdx]
            var matchedTerms = 0
            var bm25 = 0.0
            val docLen = chunk.text.length.coerceAtLeast(1).toDouble()

            needles.forEachIndexed { idx, _ ->
                val tf = counts[idx].toDouble()
                if (tf > 0.0) {
                    matchedTerms++
                    val df = docFreq[idx].toDouble()
                    val idf = ln(((totalDocs - df + 0.5) / (df + 0.5)) + 1.0)
                    bm25 += idf * ((tf * (k1 + 1.0)) / (tf + k1 * (1.0 - b + b * (docLen / avgLen))))
                }
            }

            if (matchedTerms > 0) {
                val coverageBoost = if (matchedTerms == needles.size) 1.5 else 1.0
                val score = applyRelevanceBoosts(
                    baseScore = bm25 * coverageBoost,
                    text = chunk.text,
                    sourceTitle = chunk.sourceTitle,
                    parsed = parsed,
                )
                results.add(
                    ScoredCandidate(
                        chunkId = chunk.chunkId,
                        sourceId = chunk.sourceId,
                        sourceTitle = chunk.sourceTitle,
                        sourceType = chunk.sourceType,
                        chunkIndex = chunk.chunkIndex,
                        pageNumber = chunk.pageNumber,
                        text = chunk.text,
                        score = score,
                        isDirect = isDirect,
                    ),
                )
            }
        }

        return results
    }

    private fun scoreExpansionFallbackChunks(
        chunks: List<ChunkWithSource>,
        phrases: List<String>,
    ): List<ScoredCandidate> {
        if (chunks.isEmpty() || phrases.isEmpty()) return emptyList()
        val results = mutableListOf<ScoredCandidate>()
        for (chunk in chunks) {
            val normText = ExtractiveSummarizer.normalizeDigits(chunk.text)
            var hits = 0
            for (phrase in phrases) {
                val normPhrase = ExtractiveSummarizer.normalizeDigits(phrase)
                hits += countOccurrencesIgnoreCase(normText, normPhrase)
            }
            if (hits > 0) {
                val score = applyExpansionBoosts(
                    baseScore = 0.5 + (0.25 * hits.coerceAtMost(6)),
                    text = chunk.text,
                    sourceTitle = chunk.sourceTitle,
                    phrases = phrases,
                )
                results.add(
                    ScoredCandidate(
                        chunkId = chunk.chunkId,
                        sourceId = chunk.sourceId,
                        sourceTitle = chunk.sourceTitle,
                        sourceType = chunk.sourceType,
                        chunkIndex = chunk.chunkIndex,
                        pageNumber = chunk.pageNumber,
                        text = chunk.text,
                        score = score,
                        isDirect = false,
                    ),
                )
            }
        }
        return results
    }

    private fun applyExpansionBoosts(
        baseScore: Double,
        text: String,
        sourceTitle: String,
        phrases: List<String>,
    ): Double {
        var score = baseScore.coerceAtLeast(0.05)
        val normText = ExtractiveSummarizer.normalizeDigits(text)
        val normTitle = ExtractiveSummarizer.normalizeDigits(sourceTitle)
        for (phrase in phrases) {
            val normPhrase = ExtractiveSummarizer.normalizeDigits(phrase)
            val hits = countOccurrencesIgnoreCase(normText, normPhrase)
            if (hits > 0) {
                score += 1.2 + (0.3 * hits.coerceAtMost(4))
            }
            if (normTitle.contains(normPhrase, ignoreCase = true)) {
                score += 0.6
            }
        }
        return score
    }

    private fun applyRelevanceBoosts(
        baseScore: Double,
        text: String,
        sourceTitle: String,
        parsed: ParsedSearchQuery,
    ): Double {
        var score = baseScore.coerceAtLeast(0.05)

        // Boost exact quoted phrases present in text
        for (phrase in parsed.phrases) {
            val hits = countOccurrencesIgnoreCase(text, phrase)
            if (hits > 0) {
                score += 2.5 + (0.4 * hits.coerceAtMost(5))
            }
            if (sourceTitle.contains(phrase, ignoreCase = true)) {
                score += 1.2
            }
        }

        // Boost when all unquoted terms appear in this chunk
        if (parsed.terms.isNotEmpty()) {
            val matched = parsed.terms.count { term ->
                text.contains(term, ignoreCase = true)
            }
            val ratio = matched.toDouble() / parsed.terms.size.toDouble()
            score *= (0.6 + 0.8 * ratio)

            val titleHits = parsed.terms.count { term ->
                sourceTitle.contains(term, ignoreCase = true)
            }
            score += titleHits * 0.45
        }

        return score
    }

    companion object {
        private val QUOTED_PHRASE_REGEX = Regex("\"([^\"]+)\"|“([^”]+)”")
        private val UNICODE_TOKEN_REGEX = Regex("[\\p{L}\\p{M}\\p{N}]+")
        private const val SNIPPET_MAX_CHARS = 210

        fun parseQuery(rawQuery: String): ParsedSearchQuery {
            val trimmed = rawQuery.trim()
            if (trimmed.isEmpty()) return ParsedSearchQuery(emptyList(), emptyList())

            val phrases = mutableListOf<String>()
            val remainingBuilder = StringBuilder()
            var lastIndex = 0

            for (match in QUOTED_PHRASE_REGEX.findAll(trimmed)) {
                if (match.range.first > lastIndex) {
                    remainingBuilder.append(' ').append(trimmed.substring(lastIndex, match.range.first))
                }
                val inner = (match.groupValues[1].ifBlank { match.groupValues[2] })
                    .trim()
                    .replace(Regex("\\s+"), " ")
                if (inner.isNotBlank()) {
                    phrases.add(inner)
                }
                lastIndex = match.range.last + 1
            }

            if (lastIndex < trimmed.length) {
                remainingBuilder.append(' ').append(trimmed.substring(lastIndex))
            }

            val terms = UNICODE_TOKEN_REGEX.findAll(remainingBuilder.toString())
                .map { it.value.trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
                .toList()

            return ParsedSearchQuery(
                phrases = phrases.distinctBy { it.lowercase() },
                terms = terms,
            )
        }

        fun buildFtsQuery(parsed: ParsedSearchQuery, useOr: Boolean = false): String {
            val parts = mutableListOf<String>()

            for (phrase in parsed.phrases) {
                val phraseTokens = UNICODE_TOKEN_REGEX.findAll(phrase)
                    .map { sanitizeFtsToken(it.value, allowOperators = true) }
                    .filter { it.isNotEmpty() }
                    .toList()
                if (phraseTokens.isNotEmpty()) {
                    parts.add("\"${phraseTokens.joinToString(" ")}\"")
                }
            }

            for (term in parsed.terms) {
                val safe = sanitizeFtsToken(term)
                if (safe.isNotEmpty()) {
                    parts.add("$safe*")
                }
            }

            if (parts.isEmpty()) return ""
            return if (useOr) parts.joinToString(" OR ") else parts.joinToString(" ")
        }

        fun buildExpansionFtsQuery(phrases: List<String>): String {
            if (phrases.isEmpty()) return ""
            val parts = LinkedHashSet<String>()
            for (phrase in phrases) {
                val tokens = UNICODE_TOKEN_REGEX.findAll(phrase)
                    .map { sanitizeFtsToken(it.value) }
                    .filter { it.isNotEmpty() }
                    .toList()
                when {
                    tokens.size == 1 && !tokens[0].all(Char::isDigit) -> parts.add("${tokens[0]}*")
                    tokens.size > 1 -> parts.add("\"${tokens.joinToString(" ")}\"")
                }
            }
            return parts.joinToString(" OR ")
        }

        fun buildExpansionHighlightParsed(
            base: ParsedSearchQuery,
            expansionPhrases: List<String>,
        ): ParsedSearchQuery {
            val extraPhrases = LinkedHashSet<String>()
            val extraTerms = LinkedHashSet<String>()
            extraPhrases.addAll(base.phrases)
            extraTerms.addAll(base.terms)
            for (phrase in expansionPhrases) {
                if (phrase.contains(' ')) {
                    extraPhrases.add(phrase)
                } else {
                    extraTerms.add(phrase)
                }
            }
            return ParsedSearchQuery(
                phrases = extraPhrases.toList(),
                terms = extraTerms.toList(),
            )
        }

        private fun matchesAnyExpansionPhrase(text: String, phrases: List<String>): Boolean {
            if (phrases.isEmpty()) return true
            val normalizedText = ExtractiveSummarizer.normalizeDigits(text).replace(Regex("\\s+"), " ")
            return phrases.any { phrase ->
                val normPhrase = ExtractiveSummarizer.normalizeDigits(phrase)
                normalizedText.contains(normPhrase, ignoreCase = true)
            }
        }

        /**
         * Computes Okapi BM25 from SQLite FTS4 matchinfo(chunks_fts, 'pcnalx').
         * Layout of 32-bit little-endian unsigned integers:
         * [0] p = number of matchable phrases
         * [1] c = number of columns (1 for ChunkFts)
         * [2] n = total rows in FTS table
         * [3 .. 3+c-1] a = average tokens per column
         * [3+c .. 3+2c-1] l = token count in current row per column
         * [3+2c .. end] x = triples (hitsThisRow, hitsAllRows, docsWithHits) for each phrase x column
         */
        fun computeBm25FromMatchInfo(matchInfo: ByteArray?): Double {
            if (matchInfo == null || matchInfo.size < 20 || matchInfo.size % 4 != 0) {
                return 0.5
            }
            com.lpms.app.rust.LpmsRustCore.computeBm25OrNull(matchInfo)?.let { return it }
            val ints = IntArray(matchInfo.size / 4)
            ByteBuffer.wrap(matchInfo).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(ints)

            val p = ints[0]
            val c = ints[1]
            val n = ints[2].toDouble().coerceAtLeast(1.0)
            if (p <= 0 || c <= 0) return 0.5

            val avgOffset = 3
            val lenOffset = avgOffset + c
            val xOffset = lenOffset + c
            if (ints.size < xOffset + p * c * 3) return 0.5

            val k1 = 1.2
            val b = 0.75
            var score = 0.0

            for (phraseIdx in 0 until p) {
                for (colIdx in 0 until c) {
                    val base = xOffset + (phraseIdx * c + colIdx) * 3
                    val tf = ints[base].toDouble()
                    val df = ints[base + 2].toDouble().coerceAtLeast(1.0)
                    if (tf <= 0.0) continue

                    val avgLen = ints[avgOffset + colIdx].toDouble().coerceAtLeast(1.0)
                    val docLen = ints[lenOffset + colIdx].toDouble().coerceAtLeast(1.0)
                    val idf = ln(((n - df + 0.5) / (df + 0.5)) + 1.0).coerceAtLeast(0.1)
                    score += idf * ((tf * (k1 + 1.0)) / (tf + k1 * (1.0 - b + b * (docLen / avgLen))))
                }
            }

            return score.coerceAtLeast(0.1)
        }

        fun findHighlightRanges(text: String, query: String): List<IntRange> {
            return findHighlightRanges(text, parseQuery(query))
        }

        fun findHighlightRanges(text: String, parsed: ParsedSearchQuery): List<IntRange> {
            if (text.isEmpty() || parsed.isEmpty) return emptyList()
            val rawRanges = mutableListOf<IntRange>()

            // Match exact phrases first (case-insensitive)
            for (phrase in parsed.phrases) {
                collectMatches(text, phrase, rawRanges, wordPrefixOnly = false)
            }
            // Match prefix terms (word-start preferred, fallback substring for Devanagari)
            for (term in parsed.terms) {
                val beforeCount = rawRanges.size
                collectMatches(text, term, rawRanges, wordPrefixOnly = true)
                if (rawRanges.size == beforeCount) {
                    collectMatches(text, term, rawRanges, wordPrefixOnly = false)
                }
            }

            return mergeOverlappingRanges(rawRanges)
        }

        fun buildHighlightedSnippet(
            chunkText: String,
            parsed: ParsedSearchQuery,
            maxLength: Int = SNIPPET_MAX_CHARS,
        ): Pair<String, List<IntRange>> {
            val flat = chunkText.replace(Regex("\\s+"), " ").trim()
            if (flat.isEmpty()) return "" to emptyList()

            val fullRanges = findHighlightRanges(flat, parsed)
            if (flat.length <= maxLength) {
                return flat to fullRanges
            }

            val anchor = fullRanges.firstOrNull()?.first ?: 0
            val leadContext = (maxLength * 0.32f).toInt()
            var start = (anchor - leadContext).coerceAtLeast(0)
            var end = (start + maxLength).coerceAtMost(flat.length)
            if (end - start < maxLength && start > 0) {
                start = (end - maxLength).coerceAtLeast(0)
            }

            // Snap start & end to word boundaries cleanly
            if (start > 0) {
                val nextSpace = flat.indexOf(' ', start)
                if (nextSpace in (start + 1)..(start + 24) && nextSpace < anchor) {
                    start = nextSpace + 1
                }
            }
            if (end < flat.length) {
                val prevSpace = flat.lastIndexOf(' ', end)
                if (prevSpace > start + 40 && prevSpace > anchor) {
                    end = prevSpace
                }
            }

            val prefix = if (start > 0) "…" else ""
            val suffix = if (end < flat.length) "…" else ""
            val snippet = prefix + flat.substring(start, end).trim() + suffix
            val snippetRanges = findHighlightRanges(snippet, parsed)
            return snippet to snippetRanges
        }

        private fun matchesAllExactPhrases(text: String, phrases: List<String>): Boolean {
            if (phrases.isEmpty()) return true
            val normalizedText = ExtractiveSummarizer.normalizeDigits(text).replace(Regex("\\s+"), " ")
            return phrases.all { phrase ->
                val normPhrase = ExtractiveSummarizer.normalizeDigits(phrase).replace(Regex("\\s+"), " ").trim()
                normPhrase.isNotEmpty() && normalizedText.contains(normPhrase, ignoreCase = true)
            }
        }

        private fun sanitizeFtsToken(token: String, allowOperators: Boolean = false): String {
            val cleaned = token.filter {
                it.isLetterOrDigit() ||
                    Character.getType(it) == Character.NON_SPACING_MARK.toInt() ||
                    Character.getType(it) == Character.COMBINING_SPACING_MARK.toInt()
            }
            if (allowOperators) return cleaned.lowercase(java.util.Locale.ROOT)
            return when (cleaned.uppercase(java.util.Locale.ROOT)) {
                "AND", "OR", "NOT", "NEAR" -> ""
                else -> cleaned
            }
        }

        private fun collectMatches(
            text: String,
            needle: String,
            out: MutableList<IntRange>,
            wordPrefixOnly: Boolean,
        ) {
            if (needle.isEmpty()) return
            var idx = text.indexOf(needle, startIndex = 0, ignoreCase = true)
            while (idx >= 0) {
                val prevIsWord = if (idx == 0) {
                    false
                } else {
                    val prev = text[idx - 1]
                    val type = Character.getType(prev)
                    prev.isLetterOrDigit() ||
                        type == Character.NON_SPACING_MARK.toInt() ||
                        type == Character.COMBINING_SPACING_MARK.toInt()
                }
                val validStart = !wordPrefixOnly || !prevIsWord
                if (validStart) {
                    val endExclusive = idx + needle.length
                    out.add(idx until endExclusive)
                }
                idx = text.indexOf(needle, startIndex = idx + 1, ignoreCase = true)
            }
        }

        private fun countOccurrencesIgnoreCase(text: String, needle: String): Int {
            if (needle.isEmpty()) return 0
            var count = 0
            var idx = text.indexOf(needle, startIndex = 0, ignoreCase = true)
            while (idx >= 0) {
                count++
                idx = text.indexOf(needle, startIndex = idx + needle.length, ignoreCase = true)
            }
            return count
        }

        private fun mergeOverlappingRanges(ranges: List<IntRange>): List<IntRange> {
            if (ranges.size <= 1) return ranges
            val sorted = ranges.sortedBy { it.first }
            val merged = mutableListOf<IntRange>()
            var current = sorted[0]
            for (i in 1 until sorted.size) {
                val next = sorted[i]
                if (next.first <= current.last + 1) {
                    current = current.first..max(current.last, next.last)
                } else {
                    merged.add(current)
                    current = next
                }
            }
            merged.add(current)
            return merged
        }
    }
}
