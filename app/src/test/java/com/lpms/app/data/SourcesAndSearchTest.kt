package com.lpms.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import org.jsoup.Jsoup
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SourcesAndSearchTest {

    private lateinit var context: Context
    private lateinit var database: LpmsDatabase
    private lateinit var repository: SourceRepository
    private lateinit var searchEngine: SearchEngine

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, LpmsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = SourceRepository(context, database)
        searchEngine = SearchEngine(database.chunkDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun chunkerSplitsWithOverlapAndHindiDandaWithoutBreakingWords() {
        val hindiSentence = "न्यायालय ने आदेश 39 नियम 1 के अंतर्गत अस्थायी निषेधाज्ञा प्रदान की है। "
        val longText = buildString {
            repeat(30) { idx ->
                append("अनुच्छेद ${idx + 1}: ")
                append(hindiSentence)
            }
        }

        val chunks = Chunker.chunkText(rawText = longText, pageNumber = 4)
        assertTrue("Expected multiple chunks for long text", chunks.size >= 3)
        assertTrue(chunks.all { it.pageNumber == 4 })
        assertEquals((0 until chunks.size).toList(), chunks.map { it.chunkIndex })

        // Ensure chunks respect ~800 target size and do not start/end mid-word
        for (i in 0 until chunks.lastIndex) {
            val current = chunks[i].text
            val next = chunks[i + 1].text
            assertTrue("Chunk length should be reasonable: ${current.length}", current.length in 400..950)
            // Overlap exists between consecutive chunks
            val tailWords = current.split(Regex("\\s+")).takeLast(5).filter { it.length > 2 }
            assertTrue(
                "Expected overlapping words between chunk $i and ${i + 1}",
                tailWords.any { word -> next.contains(word) },
            )
        }

        // Notes/links pass null pageNumber
        val noteChunks = Chunker.chunkText("Simple legal note on Section 302 IPC.", pageNumber = null)
        assertEquals(1, noteChunks.size)
        assertNull(noteChunks[0].pageNumber)
    }

    @Test
    fun chunkerMergesOverlappingChunksCleanlyForViewer() {
        val original = buildString {
            repeat(25) { i ->
                append("Paragraph $i explains Order 39 Rule 1 CPC temporary injunction principles in civil suits. ")
            }
        }.trim()
        val drafts = Chunker.chunkText(original, pageNumber = 1)
        assertTrue(drafts.size >= 2)

        val chunks = drafts.map {
            Chunk(
                sourceId = 1L,
                notebookId = 1L,
                chunkIndex = it.chunkIndex,
                pageNumber = it.pageNumber,
                text = it.text,
            )
        }
        val merged = Chunker.mergeChunksToText(chunks)
        assertTrue(merged.contains("Paragraph 0"))
        assertTrue(merged.contains("Paragraph 24"))
        // Overlap seam should not duplicate "Paragraph 12"
        val firstIdx = merged.indexOf("Paragraph 12 explains")
        val lastIdx = merged.lastIndexOf("Paragraph 12 explains")
        assertEquals("Overlap should be deduplicated in merged viewer text", firstIdx, lastIdx)
    }

    @Test
    fun linkExtractorStripsNoiseAndKeepsReadableContentAndTitle() {
        val html = """
            <html>
              <head>
                <title>Supreme Court on Temporary Injunctions</title>
                <script>var secret = "ignore_script_text";</script>
                <style>.hidden { display: none; }</style>
              </head>
              <body>
                <nav><a href="/">Home Menu Navigation</a></nav>
                <article>
                  <h1>Order 39 Rule 1 CPC</h1>
                  <p>The plaintiff must establish a prima facie case, balance of convenience, and irreparable injury.</p>
                  <p>Temporary injunctions preserve the subject matter of the suit pending disposal.</p>
                </article>
                <footer>Copyright 2026 Legal Footer Noise</footer>
              </body>
            </html>
        """.trimIndent()

        val doc = Jsoup.parse(html, "https://example.org/injunction")
        val extracted = LinkTextExtractor.extractReadableContent(doc, "https://example.org/injunction")

        assertEquals("Supreme Court on Temporary Injunctions", extracted.title)
        assertTrue(extracted.text.contains("prima facie case"))
        assertTrue(extracted.text.contains("Temporary injunctions preserve"))
        assertFalse(extracted.text.contains("ignore_script_text"))
        assertFalse(extracted.text.contains("Home Menu Navigation"))
        assertFalse(extracted.text.contains("Legal Footer Noise"))

        assertEquals("https://indiankanoon.org/doc/123", LinkTextExtractor.normalizeUrl("indiankanoon.org/doc/123"))
        assertNull(LinkTextExtractor.normalizeUrl("not a url"))
    }

    @Test
    fun fts4SearchSupportsEnglishHindiExactPhrasesDisabledFilterAndCascadeDelete() = runTest {
        val now = System.currentTimeMillis()
        val notebookId = database.notebookDao().insert(
            Notebook(title = "Civil & Criminal Research", emoji = "⚖️", createdAt = now, updatedAt = now),
        )
        val otherNotebookId = database.notebookDao().insert(
            Notebook(title = "Other Notebook", emoji = "📁", createdAt = now, updatedAt = now),
        )

        val cpcSourceId = database.sourceDao().insert(
            Source(
                notebookId = notebookId,
                type = SourceType.PDF,
                title = "CPC Injunction Judgment",
                status = SourceStatus.READY,
                enabled = true,
                pageCount = 2,
                charCount = 220,
                createdAt = now,
            ),
        )
        val ipcSourceId = database.sourceDao().insert(
            Source(
                notebookId = notebookId,
                type = SourceType.NOTE,
                title = "IPC & Hindi Notes",
                status = SourceStatus.READY,
                enabled = true,
                pageCount = 0,
                charCount = 180,
                createdAt = now,
            ),
        )
        val otherSourceId = database.sourceDao().insert(
            Source(
                notebookId = otherNotebookId,
                type = SourceType.NOTE,
                title = "Isolated Notebook Note",
                status = SourceStatus.READY,
                enabled = true,
                pageCount = 0,
                charCount = 100,
                createdAt = now,
            ),
        )

        database.chunkDao().insertAll(
            listOf(
                Chunk(
                    sourceId = cpcSourceId,
                    notebookId = notebookId,
                    chunkIndex = 0,
                    pageNumber = 1,
                    text = "Under Order 39 Rule 1 of the Code of Civil Procedure, the court may grant temporary injunction.",
                ),
                Chunk(
                    sourceId = cpcSourceId,
                    notebookId = notebookId,
                    chunkIndex = 1,
                    pageNumber = 2,
                    text = "Rule 1 mentions affidavit proof, whereas Order 39 deals broadly with interlocutory relief.",
                ),
                Chunk(
                    sourceId = ipcSourceId,
                    notebookId = notebookId,
                    chunkIndex = 0,
                    pageNumber = null,
                    text = "भारतीय दंड संहिता की धारा 302 हत्या के दंड का प्रावधान करती है। Section 302 requires proof beyond reasonable doubt.",
                ),
                Chunk(
                    sourceId = otherSourceId,
                    notebookId = otherNotebookId,
                    chunkIndex = 0,
                    pageNumber = null,
                    text = "Order 39 Rule 1 appears in another notebook and must never leak into search.",
                ),
            ),
        )

        // 1. Exact quoted phrase search: "Order 39 Rule 1" should only match chunk 0 (page 1), not chunk 1 or other notebook
        val exactHits = searchEngine.search(notebookId, "\"Order 39 Rule 1\"", limit = 10)
        assertEquals(1, exactHits.size)
        assertEquals(cpcSourceId, exactHits[0].sourceId)
        assertEquals(1, exactHits[0].pageNumber)
        assertTrue(exactHits[0].highlightRanges.isNotEmpty())

        // 2. Prefix search: "injunct" matches "injunction"
        val prefixHits = searchEngine.search(notebookId, "injunct", limit = 10)
        assertEquals(1, prefixHits.size)
        assertEquals("CPC Injunction Judgment", prefixHits[0].sourceTitle)

        // 3. Hindi Devanagari search + quoted English section
        val hindiHits = searchEngine.search(notebookId, "धारा 302", limit = 10)
        assertEquals(1, hindiHits.size)
        assertEquals(ipcSourceId, hindiHits[0].sourceId)
        assertNull(hindiHits[0].pageNumber)

        val sec302Hits = searchEngine.search(notebookId, "\"Section 302\"", limit = 10)
        assertEquals(1, sec302Hits.size)
        assertEquals(ipcSourceId, sec302Hits[0].sourceId)

        // 4. Disabling a source excludes it from search immediately
        repository.toggleSourceEnabled(cpcSourceId, false)
        val afterDisable = searchEngine.search(notebookId, "\"Order 39 Rule 1\"", limit = 10)
        assertTrue("Disabled source must be excluded from search", afterDisable.isEmpty())

        // Re-enable and then delete source -> chunks and FTS entries must disappear
        repository.toggleSourceEnabled(cpcSourceId, true)
        assertEquals(1, searchEngine.search(notebookId, "\"Order 39 Rule 1\"", limit = 10).size)

        repository.deleteSource(cpcSourceId)
        assertTrue(database.chunkDao().getBySourceOnce(cpcSourceId).isEmpty())
        assertTrue(searchEngine.search(notebookId, "\"Order 39 Rule 1\"", limit = 10).isEmpty())

        // 5. Deleting notebook deletes remaining sources and chunks
        repository.deleteAllSourcesForNotebook(notebookId)
        database.notebookDao().deleteById(notebookId)
        assertTrue(database.sourceDao().getByNotebookOnce(notebookId).isEmpty())
        assertTrue(searchEngine.search(notebookId, "\"Section 302\"", limit = 10).isEmpty())
        assertNotNull(database.notebookDao().getById(otherNotebookId))
    }
}
