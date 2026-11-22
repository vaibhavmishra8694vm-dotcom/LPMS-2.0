package com.lpms.app.data

data class ChunkDraft(
    val chunkIndex: Int,
    val pageNumber: Int?,
    val text: String,
)

/**
 * Splits extracted document text into overlapping chunks (~800 chars, ~100 char overlap),
 * preferring paragraph, sentence (including Hindi danda '।'), and word boundaries.
 * Never splits in the middle of a word.
 */
object Chunker {

    const val TARGET_CHUNK_SIZE = 800
    const val CHUNK_OVERLAP = 100
    private const val MIN_CHUNK_RATIO = 0.55f
    private const val MAX_OVERLAP_MERGE_SCAN = 220

    fun chunkText(
        rawText: String,
        pageNumber: Int? = null,
        startChunkIndex: Int = 0,
        targetSize: Int = TARGET_CHUNK_SIZE,
        overlap: Int = CHUNK_OVERLAP,
    ): List<ChunkDraft> {
        val text = normalizeText(rawText)
        if (text.isEmpty()) return emptyList()

        val safeTarget = targetSize.coerceAtLeast(100)
        val safeOverlap = overlap.coerceIn(0, safeTarget / 2)

        if (text.length <= safeTarget) {
            return listOf(
                ChunkDraft(
                    chunkIndex = startChunkIndex,
                    pageNumber = pageNumber,
                    text = text,
                ),
            )
        }

        val chunks = mutableListOf<ChunkDraft>()
        val length = text.length
        var start = 0
        var nextIndex = startChunkIndex

        while (start < length) {
            while (start < length && text[start].isWhitespace()) {
                start++
            }
            if (start >= length) break

            val remaining = length - start
            val end = if (remaining <= safeTarget) {
                length
            } else {
                findBestBreakPoint(text, start, start + safeTarget)
            }

            val piece = text.substring(start, end).trim()
            if (piece.isNotEmpty()) {
                chunks.add(
                    ChunkDraft(
                        chunkIndex = nextIndex++,
                        pageNumber = pageNumber,
                        text = piece,
                    ),
                )
            }

            if (end >= length) break

            val nextStart = computeOverlapStart(text, start, end, safeOverlap)
            start = if (nextStart > start) nextStart else end
        }

        return chunks
    }

    /**
     * Reconstructs readable text from ordered chunks belonging to the same page/document,
     * stitching out the overlapping prefix/suffix seam so text does not repeat in the viewer.
     */
    fun mergeChunksToText(chunks: List<Chunk>): String {
        if (chunks.isEmpty()) return ""
        if (chunks.size == 1) return chunks[0].text

        val builder = StringBuilder(chunks[0].text)
        for (i in 1 until chunks.size) {
            val next = chunks[i].text
            if (next.isEmpty()) continue
            val currentTailStart = (builder.length - MAX_OVERLAP_MERGE_SCAN).coerceAtLeast(0)
            val tail = builder.substring(currentTailStart)
            val overlapLen = findLongestSuffixPrefixOverlap(tail, next)
            if (overlapLen > 0) {
                builder.append(next.substring(overlapLen))
            } else {
                if (builder.isNotEmpty() && !builder.last().isWhitespace() && !next.first().isWhitespace()) {
                    builder.append('\n')
                }
                builder.append(next)
            }
        }
        return builder.toString()
    }

    private fun normalizeText(raw: String): String {
        return raw
            .replace("\uFEFF", "")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace(Regex("[ \\t\\x0B\\f]+"), " ")
            .replace(Regex(" ?\\n ?"), "\n")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    private fun findBestBreakPoint(text: String, start: Int, idealEnd: Int): Int {
        val length = text.length
        val minEnd = (start + ((idealEnd - start) * MIN_CHUNK_RATIO).toInt()).coerceAtLeast(start + 1)
        val searchLimit = idealEnd.coerceAtMost(length)

        // 1. Prefer paragraph boundary ("\n\n")
        val paraIndex = text.lastIndexOf("\n\n", searchLimit - 1)
        if (paraIndex >= minEnd) {
            return paraIndex + 2
        }

        // 2. Prefer sentence boundary ('.', '!', '?', Hindi danda '।', double danda '॥')
        var sentenceBreak = -1
        for (i in (searchLimit - 1) downTo minEnd) {
            if (isSentenceTerminatorAt(text, i)) {
                sentenceBreak = i + 1
                break
            }
        }
        if (sentenceBreak > minEnd) {
            return sentenceBreak
        }

        // 3. Prefer single line break ('\n')
        val lineIndex = text.lastIndexOf('\n', searchLimit - 1)
        if (lineIndex >= minEnd) {
            return lineIndex + 1
        }

        // 4. Prefer word / whitespace boundary before idealEnd
        for (i in searchLimit downTo minEnd) {
            if (i < length && text[i].isWhitespace()) {
                return i
            }
            if (i - 1 >= minEnd && text[i - 1].isWhitespace()) {
                return i
            }
        }

        // 5. Never split in the middle of a word: scan forward to the next whitespace or end
        var forward = searchLimit
        while (forward < length && !text[forward].isWhitespace()) {
            forward++
        }
        return forward
    }

    private fun isSentenceTerminatorAt(text: String, index: Int): Boolean {
        val ch = text[index]
        val isPunct = ch == '.' || ch == '!' || ch == '?' || ch == '\u0964' || ch == '\u0965'
        if (!isPunct) return false
        val nextIndex = index + 1
        if (nextIndex >= text.length) return true
        val next = text[nextIndex]
        return next.isWhitespace() || next == '"' || next == '\'' || next == ')' || next == ']' || next == '”'
    }

    private fun computeOverlapStart(text: String, start: Int, end: Int, overlap: Int): Int {
        if (overlap <= 0) return end
        val rawCandidate = (end - overlap).coerceAtLeast(start + 1)
        // If rawCandidate lands in the middle of a word, advance to the start of the next complete word
        if (rawCandidate > start && !text[rawCandidate - 1].isWhitespace() && !text[rawCandidate].isWhitespace()) {
            var pos = rawCandidate
            while (pos < end && !text[pos].isWhitespace()) {
                pos++
            }
            while (pos < end && text[pos].isWhitespace()) {
                pos++
            }
            if (pos < end && pos > start) {
                return pos
            }
        }
        var trimmed = rawCandidate
        while (trimmed < end && text[trimmed].isWhitespace()) {
            trimmed++
        }
        return if (trimmed in (start + 1) until end) trimmed else end
    }

    private fun findLongestSuffixPrefixOverlap(tail: String, next: String): Int {
        val maxLen = minOf(tail.length, next.length)
        for (len in maxLen downTo 12) {
            if (tail.regionMatches(tail.length - len, next, 0, len, ignoreCase = false)) {
                return len
            }
        }
        return 0
    }
}
