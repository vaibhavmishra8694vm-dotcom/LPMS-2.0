package com.lpms.app.data

/**
 * Inspects extracted PDF text to detect garbled encodings (U+FFFD replacement chars,
 * broken Devanagari conjuncts/halants, or orphan matras without base consonants).
 */
object TextQualityChecker {

    private const val REPLACEMENT_CHAR = '\uFFFD'
    private const val DEVANAGARI_HALANT = '\u094D'
    private const val REPLACEMENT_RATIO_THRESHOLD = 0.03f
    private const val BROKEN_DEVANAGARI_RATIO_THRESHOLD = 0.025f

    /**
     * Stateful accumulator so large 500-page PDFs can be quality-checked page-by-page
     * without retaining the full document text in memory.
     */
    class QualityAccumulator {
        private var nonWhitespaceChars = 0
        private var replacementChars = 0
        private var devanagariChars = 0
        private var brokenConjuncts = 0
        private var orphanMatras = 0
        private var puaChars = 0

        fun addPage(pageText: String) {
            if (pageText.isEmpty()) return
            val len = pageText.length
            for (i in 0 until len) {
                val ch = pageText[i]
                if (ch.isWhitespace()) continue
                nonWhitespaceChars++

                if (ch == REPLACEMENT_CHAR) {
                    replacementChars++
                    continue
                }

                if (ch in '\uE000'..'\uF8FF') {
                    puaChars++
                    continue
                }

                if (isDevanagari(ch)) {
                    devanagariChars++

                    if (ch == DEVANAGARI_HALANT) {
                        val next = if (i + 1 < len) pageText[i + 1] else ' '
                        val prev = if (i > 0) pageText[i - 1] else ' '
                        val nextIsValidJoin = isDevanagariConsonant(next) ||
                            next == '\u200C' || next == '\u200D'
                        val isExplicitBroken = next == '_' || next == REPLACEMENT_CHAR
                        val prevIsInvalid = !isDevanagariConsonant(prev) && prev != '\u093C'
                        if (isExplicitBroken || prevIsInvalid || (!nextIsValidJoin && !next.isWhitespace() && next != '\u00A0' && !isPunctuation(next))) {
                            brokenConjuncts++
                        }
                    } else if (isDevanagariDependentMark(ch)) {
                        val prev = if (i > 0) pageText[i - 1] else ' '
                        if (!isValidMatraBase(prev)) {
                            orphanMatras++
                        }
                    }
                }
            }
        }

        fun isGarbled(): Boolean {
            if (nonWhitespaceChars < 20) return false

            val replacementRatio = replacementChars.toFloat() / nonWhitespaceChars.toFloat()
            if (replacementRatio > REPLACEMENT_RATIO_THRESHOLD) return true

            val puaRatio = puaChars.toFloat() / nonWhitespaceChars.toFloat()
            if (puaRatio > REPLACEMENT_RATIO_THRESHOLD) return true

            val brokenTotal = brokenConjuncts + orphanMatras
            if (devanagariChars >= 20 && brokenTotal >= 4) {
                val brokenRatio = brokenTotal.toFloat() / devanagariChars.toFloat()
                if (brokenRatio > BROKEN_DEVANAGARI_RATIO_THRESHOLD) return true
            }

            return false
        }
    }

    fun isTextGarbled(text: String): Boolean {
        com.lpms.app.rust.LpmsRustCore.isTextGarbledOrNull(text)?.let { return it }
        val acc = QualityAccumulator()
        acc.addPage(text)
        return acc.isGarbled()
    }

    private fun isDevanagari(ch: Char): Boolean = ch in '\u0900'..'\u097F'

    private fun isDevanagariConsonant(ch: Char): Boolean {
        return ch in '\u0915'..'\u0939' || ch in '\u0958'..'\u095F'
    }

    private fun isDevanagariDependentMark(ch: Char): Boolean {
        return ch in '\u093E'..'\u094C' ||
            ch == '\u094E' || ch == '\u094F' ||
            ch == '\u0962' || ch == '\u0963'
    }

    private fun isValidMatraBase(ch: Char): Boolean {
        return isDevanagariConsonant(ch) ||
            ch == '\u093C' || // nukta
            ch == '\u200D' || ch == '\u200C' ||
            ch in '\u0904'..'\u0914' // independent vowels occasionally combined
    }

    private fun isPunctuation(ch: Char): Boolean {
        return ch == '.' || ch == ',' || ch == ';' || ch == ':' ||
            ch == '!' || ch == '?' || ch == '\u0964' || ch == '\u0965' ||
            ch == ')' || ch == ']' || ch == '"' || ch == '\'' ||
            ch == '’' || ch == '‘' || ch == '”' || ch == '“' ||
            ch == '-' || ch == '–' || ch == '—' || ch == '/'
    }
}
