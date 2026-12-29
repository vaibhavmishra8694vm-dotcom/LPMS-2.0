package com.lpms.app.data

data class SectionReference(
    val label: String,
    val snippet: String,
    val sourceId: Long,
    val sourceTitle: String,
    val pageNumber: Int?,
)

/**
 * Offline regex extractor that finds statutory and procedural references such as
 * "Sec. 103", "Section 302", "Order 39 Rule 1", "Article 226", and "धारा 103"
 * along with nearby context words and page numbers.
 */
object SectionFinder {

    private val MULTI_SPACE_REGEX = Regex("\\s+")

    // Order ... Rule ... is matched first so "Order 39 Rule 1" stays a single reference.
    private val SECTION_REGEX = Regex(
        pattern = buildString {
            append("(?:")
            // Order 39 Rule 1 / Order VII Rule 11 / Order 39 Rules 1 and 2
            append("\\bOrders?\\s+(?:\\d+[A-Za-z]?|(?:X{0,3}(?:IX|IV|V?I{0,3})|XL|L))\\b(?:\\s*,?\\s*Rules?\\s+\\d+[A-Za-z]?(?:\\([A-Za-z0-9]+\\))*(?:\\s*(?:to|-|&|and)\\s*\\d+[A-Za-z]?)?)?")
            append("|")
            // Section 302 / Sec. 498-A / s. 302 / u/s 138(1)(a)
            append("\\b(?:Sections?|Secs?\\.|Sec|u/s|s\\.)\\s*\\d+(?:-?[A-Za-z])?(?:\\([A-Za-z0-9]+\\))*(?:\\s*(?:read with|r/w|&|and)\\s*\\d+(?:-?[A-Za-z])?)?")
            append("|")
            // Article 226 / Art. 19(1)(a) / Art. 300-A
            append("\\b(?:Articles?|Arts?\\.|Art)\\s+\\d+(?:-?[A-Za-z])?(?:\\([A-Za-z0-9]+\\))*")
            append("|")
            // Standalone Rule 12(1)(a)
            append("\\bRules?\\s+\\d+(?:-?[A-Za-z])?(?:\\([A-Za-z0-9]+\\))*")
            append("|")
            // Hindi Devanagari: धारा 103, धारा 302बी, उपधारा 2, अनुच्छेद 21
            append("(?<!\\p{L})(?:धाराएँ|धाराएं|उपधारा|धारा|अनुच्छेद)\\s*[०-९\\d]+(?:-?(?:[A-Za-z]|[\\u0905-\\u0939][\\u093E-\\u094C\\u094D\\u0901-\\u0903\\u093C]*))?(?:\\([०-९\\dA-Za-z]+\\))*")
            append(")")
        },
        options = setOf(RegexOption.IGNORE_CASE),
    )

    fun findSections(chunks: List<ChunkWithSource>): List<SectionReference> {
        if (chunks.isEmpty()) return emptyList()

        val results = mutableListOf<SectionReference>()
        val seenKeys = HashSet<String>()

        for (chunk in chunks) {
            val text = chunk.text
            if (text.isBlank()) continue

            for (match in SECTION_REGEX.findAll(text)) {
                val rawLabel = match.value.replace(MULTI_SPACE_REGEX, " ").trim()
                if (rawLabel.length < 3) continue

                val dedupeKey = "${rawLabel.lowercase()}|${chunk.sourceId}|${chunk.pageNumber ?: -1}"
                if (!seenKeys.add(dedupeKey)) continue

                val nearby = extractNearbyWords(text, match.range)
                results.add(
                    SectionReference(
                        label = rawLabel,
                        snippet = nearby,
                        sourceId = chunk.sourceId,
                        sourceTitle = chunk.sourceTitle,
                        pageNumber = chunk.pageNumber,
                    ),
                )
            }
        }

        return results
    }

    private fun extractNearbyWords(text: String, range: IntRange): String {
        val start = (range.first - 24).coerceAtLeast(0)
        val end = (range.last + 1 + 110).coerceAtMost(text.length)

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
            if (prevSpace > range.last + 12) {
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
