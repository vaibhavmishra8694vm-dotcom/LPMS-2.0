package com.lpms.app.data

import java.util.Locale
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.yield

data class TimelineEntry(
    val label: String,
    val value: String, // yyyy-MM-dd sort key
    val year: Int,
    val snippet: String,
    val sourceId: Long,
    val sourceTitle: String,
    val pageNumber: Int?,
)

data class TimelineExtractionResult(
    val entries: List<TimelineEntry>,
    val isCapped: Boolean,
    val mostlyGarbled: Boolean,
)

/**
 * Offline regex extractor that finds valid calendar dates (numeric, English month names,
 * and Hindi month names, including Devanagari digits), normalizes them to yyyy-MM-dd
 * for chronological sorting, and preserves the original display label and nearby snippet.
 */
object TimelineExtractor {

    const val MAX_RESULTS = 200
    private const val BATCH_SIZE = 24
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    private val MONTH_MAP: Map<String, Int> = mapOf(
        // English full & abbreviated
        "january" to 1, "jan" to 1,
        "february" to 2, "feb" to 2,
        "march" to 3, "mar" to 3,
        "april" to 4, "apr" to 4,
        "may" to 5,
        "june" to 6, "jun" to 6,
        "july" to 7, "jul" to 7,
        "august" to 8, "aug" to 8,
        "september" to 9, "sep" to 9, "sept" to 9,
        "october" to 10, "oct" to 10,
        "november" to 11, "nov" to 11,
        "december" to 12, "dec" to 12,
        // Hindi Devanagari (standard + common spelling variants)
        "जनवरी" to 1,
        "फरवरी" to 2, "फ़रवरी" to 2,
        "मार्च" to 3,
        "अप्रैल" to 4,
        "मई" to 5,
        "जून" to 6,
        "जुलाई" to 7,
        "अगस्त" to 8,
        "सितंबर" to 9, "सितम्बर" to 9,
        "अक्टूबर" to 10, "अक्तूबर" to 10,
        "नवंबर" to 11, "नवम्बर" to 11,
        "दिसंबर" to 12, "दिसम्बर" to 12,
    )

    private val MONTH_ALTERNATION =
        "january|jan|february|feb|march|mar|april|apr|may|june|jun|july|jul|" +
            "august|aug|september|sept|sep|october|oct|november|nov|december|dec|" +
            "जनवरी|फरवरी|मार्च|अप्रैल|मई|जून|जुलाई|अगस्त|सितंबर|सितम्बर|अक्टूबर|अक्तूबर|नवंबर|नवम्बर|दिसंबर|दिसम्बर"

    // Numeric: dd/MM/yyyy, dd-MM-yyyy, dd.MM.yyyy (and yy)
    private val NUMERIC_DATE_REGEX = Regex(
        "(?<![\\d/\\-])(?<!\\d\\.)(\\d{1,2})([/.\\-])(\\d{1,2})\\2(\\d{2}|\\d{4})(?!(?:\\.\\d|[\\d/\\-]))",
    )

    // Day Month Year: "12 November 2024", "12th Nov, 2024", "12 नवंबर 2024"
    private val DAY_MONTH_YEAR_REGEX = Regex(
        "(?<!\\p{L})(?<!\\d)(\\d{1,2})(?:st|nd|rd|th)?\\s+(?:of\\s+)?($MONTH_ALTERNATION)\\.?,?\\s+(\\d{4})(?!\\d)",
        RegexOption.IGNORE_CASE,
    )

    // Month Day, Year: "November 12, 2024", "नवंबर 12, 2024"
    private val MONTH_DAY_YEAR_REGEX = Regex(
        "(?<!\\p{L})($MONTH_ALTERNATION)\\.?\\s+(\\d{1,2})(?:st|nd|rd|th)?,?\\s+(\\d{4})(?!\\d)",
        RegexOption.IGNORE_CASE,
    )

    private data class CandidateMatch(
        val startOffset: Int,
        val endOffset: Int,
        val year: Int,
        val month: Int,
        val day: Int,
    )

    suspend fun extractDates(chunks: List<ChunkWithSource>): TimelineExtractionResult {
        if (chunks.isEmpty()) {
            return TimelineExtractionResult(
                entries = emptyList(),
                isCapped = false,
                mostlyGarbled = false,
            )
        }

        val entries = mutableListOf<TimelineEntry>()
        val seenKeys = HashSet<String>()
        var garbledChunks = 0

        for (batch in chunks.chunked(BATCH_SIZE)) {
            currentCoroutineContext().ensureActive()
            for (chunk in batch) {
                val rawText = chunk.text
                if (rawText.isBlank()) continue
                if (isChunkGarbled(rawText)) {
                    garbledChunks++
                    continue
                }

                // 1-to-1 length-preserving digit normalization so match ranges index rawText directly
                val normalizedText = ExtractiveSummarizer.normalizeDigits(rawText)
                val matches = collectValidMatches(normalizedText)

                for (match in matches) {
                    val sortKey = String.format(Locale.US, "%04d-%02d-%02d", match.year, match.month, match.day)
                    val dedupeKey = "$sortKey|${chunk.sourceId}|${chunk.pageNumber ?: -1}"
                    if (!seenKeys.add(dedupeKey)) continue

                    val displayLabel = rawText
                        .substring(match.startOffset, match.endOffset + 1)
                        .replace(MULTI_SPACE_REGEX, " ")
                        .trim()
                    if (displayLabel.isEmpty()) continue

                    val snippet = extractSnippet(rawText, match.startOffset..match.endOffset)
                    entries.add(
                        TimelineEntry(
                            label = displayLabel,
                            value = sortKey,
                            year = match.year,
                            snippet = snippet,
                            sourceId = chunk.sourceId,
                            sourceTitle = chunk.sourceTitle,
                            pageNumber = chunk.pageNumber,
                        ),
                    )
                }
            }
            yield()
        }

        val sorted = entries.sortedWith(
            compareBy<TimelineEntry> { it.value }
                .thenBy { it.sourceId }
                .thenBy { it.pageNumber ?: 0 },
        )
        val isCapped = sorted.size > MAX_RESULTS
        val capped = if (isCapped) sorted.take(MAX_RESULTS) else sorted
        val mostlyGarbled = garbledChunks > chunks.size / 2

        return TimelineExtractionResult(
            entries = capped,
            isCapped = isCapped,
            mostlyGarbled = mostlyGarbled,
        )
    }

    private fun collectValidMatches(normalizedText: String): List<CandidateMatch> {
        val found = mutableListOf<CandidateMatch>()

        for (m in DAY_MONTH_YEAR_REGEX.findAll(normalizedText)) {
            val day = m.groupValues[1].toIntOrNull() ?: continue
            val month = parseMonth(m.groupValues[2]) ?: continue
            val year = m.groupValues[3].toIntOrNull() ?: continue
            if (!isValidDate(year, month, day)) continue
            found.add(CandidateMatch(m.range.first, m.range.last, year, month, day))
        }

        for (m in MONTH_DAY_YEAR_REGEX.findAll(normalizedText)) {
            val month = parseMonth(m.groupValues[1]) ?: continue
            val day = m.groupValues[2].toIntOrNull() ?: continue
            val year = m.groupValues[3].toIntOrNull() ?: continue
            if (!isValidDate(year, month, day)) continue
            if (overlapsExisting(found, m.range.first, m.range.last)) continue
            found.add(CandidateMatch(m.range.first, m.range.last, year, month, day))
        }

        for (m in NUMERIC_DATE_REGEX.findAll(normalizedText)) {
            val day = m.groupValues[1].toIntOrNull() ?: continue
            val month = m.groupValues[3].toIntOrNull() ?: continue
            val rawYear = m.groupValues[4]
            val year = when (rawYear.length) {
                4 -> rawYear.toIntOrNull() ?: continue
                2 -> {
                    val yy = rawYear.toIntOrNull() ?: continue
                    if (yy <= 49) 2000 + yy else 1900 + yy
                }
                else -> continue
            }
            if (!isValidDate(year, month, day)) continue
            if (overlapsExisting(found, m.range.first, m.range.last)) continue
            found.add(CandidateMatch(m.range.first, m.range.last, year, month, day))
        }

        return found.sortedBy { it.startOffset }
    }

    private fun overlapsExisting(existing: List<CandidateMatch>, start: Int, end: Int): Boolean {
        return existing.any { start <= it.endOffset && end >= it.startOffset }
    }

    private fun parseMonth(rawMonth: String): Int? {
        val key = rawMonth.trim().trimEnd('.').lowercase(Locale.US)
        return MONTH_MAP[key]
    }

    private fun isValidDate(year: Int, month: Int, day: Int): Boolean {
        if (year !in 1900..2100) return false
        if (month !in 1..12) return false
        val maxDays = when (month) {
            1, 3, 5, 7, 8, 10, 12 -> 31
            4, 6, 9, 11 -> 30
            2 -> if ((year % 4 == 0 && year % 100 != 0) || year % 400 == 0) 29 else 28
            else -> return false
        }
        return day in 1..maxDays
    }

    internal fun isChunkGarbled(text: String): Boolean {
        var nonWhitespace = 0
        var replacementCount = 0
        for (ch in text) {
            if (ch.isWhitespace()) continue
            nonWhitespace++
            if (ch == '\uFFFD') replacementCount++
        }
        if (replacementCount >= 5) return true
        if (nonWhitespace > 0 && (replacementCount.toFloat() / nonWhitespace.toFloat()) > 0.03f) {
            return true
        }
        return TextQualityChecker.isTextGarbled(text)
    }

    internal fun extractSnippet(text: String, range: IntRange): String {
        val start = (range.first - 48).coerceAtLeast(0)
        val end = (range.last + 1 + 72).coerceAtMost(text.length)

        var sliceStart = start
        if (sliceStart > 0) {
            val nextSpace = text.indexOf(' ', sliceStart)
            if (nextSpace in (sliceStart + 1)..(sliceStart + 18) && nextSpace < range.first) {
                sliceStart = nextSpace + 1
            }
        }

        var sliceEnd = end
        if (sliceEnd < text.length) {
            val prevSpace = text.lastIndexOf(' ', sliceEnd)
            if (prevSpace > range.last + 10) {
                sliceEnd = prevSpace
            }
        }

        val raw = text.substring(sliceStart, sliceEnd)
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
        val prefix = if (sliceStart > 0) "…" else ""
        val suffix = if (sliceEnd < text.length) "…" else ""
        return prefix + raw + suffix
    }
}
