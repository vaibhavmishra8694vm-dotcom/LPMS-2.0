package com.lpms.app.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ProcessingProgress(
    val currentPage: Int = 0,
    val totalPages: Int = 0,
)

data class AddSourceFeedback(
    val rejectedTooLargeCount: Int = 0,
    val errorMessage: String? = null,
)

class SourceRepository(
    private val context: Context,
    private val database: LpmsDatabase,
) {
    private val appContext = context.applicationContext
    private val sourceDao = database.sourceDao()
    private val chunkDao = database.chunkDao()
    private val notebookDao = database.notebookDao()
    private val searchEngine = SearchEngine(chunkDao)

    private val workScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<Long, Job>()

    private val _processingProgress = MutableStateFlow<Map<Long, ProcessingProgress>>(emptyMap())
    val processingProgress: StateFlow<Map<Long, ProcessingProgress>> = _processingProgress.asStateFlow()

    fun observeSources(notebookId: Long): Flow<List<Source>> = sourceDao.observeByNotebook(notebookId)

    fun observeSource(sourceId: Long): Flow<Source?> = sourceDao.observeById(sourceId)

    fun observeChunks(sourceId: Long): Flow<List<Chunk>> = chunkDao.observeBySource(sourceId)

    suspend fun getSourceOnce(sourceId: Long): Source? = sourceDao.getById(sourceId)

    suspend fun getChunksOnce(sourceId: Long): List<Chunk> = chunkDao.getBySourceOnce(sourceId)

    suspend fun search(
        notebookId: Long,
        query: String,
        limit: Int = 10,
    ): List<SearchResult> = withContext(Dispatchers.IO) {
        searchEngine.search(notebookId = notebookId, query = query, limit = limit)
    }

    suspend fun addPdfSources(
        notebookId: Long,
        uris: List<Uri>,
    ): AddSourceFeedback = withContext(Dispatchers.IO) {
        var rejectedTooLarge = 0
        for (uri in uris) {
            val reportedSize = LocalSourceFileStorage.resolveReportedFileSize(appContext, uri)
            if (reportedSize != null && reportedSize > TextExtractionLimits.MAX_PDF_SIZE_BYTES) {
                rejectedTooLarge++
                continue
            }

            val rawName = LocalSourceFileStorage.resolveDisplayName(appContext, uri, "Document.pdf")
            val cleanTitle = rawName.removeSuffix(".pdf").removeSuffix(".PDF").trim().ifBlank { "PDF Document" }

            val sourceId = sourceDao.insert(
                Source(
                    notebookId = notebookId,
                    type = SourceType.PDF,
                    title = cleanTitle,
                    originalUri = uri.toString(),
                    status = SourceStatus.PROCESSING,
                    enabled = true,
                    createdAt = System.currentTimeMillis(),
                ),
            )
            touchNotebook(notebookId)
            launchPdfProcessing(sourceId = sourceId, notebookId = notebookId, uri = uri, existingLocalPath = null)
        }

        AddSourceFeedback(
            rejectedTooLargeCount = rejectedTooLarge,
            errorMessage = if (rejectedTooLarge > 0) TextExtractionLimits.PDF_TOO_LARGE_MESSAGE else null,
        )
    }

    suspend fun addNoteSource(
        notebookId: Long,
        rawTitle: String,
        rawBody: String,
    ): Long = withContext(Dispatchers.IO) {
        val cleanedText = NoteTextExtractor.cleanText(rawBody)
        val title = rawTitle.trim().ifBlank {
            cleanedText.lineSequence().firstOrNull { it.isNotBlank() }?.take(60)?.trim()
                ?: "Untitled note"
        }
        val sourceId = sourceDao.insert(
            Source(
                notebookId = notebookId,
                type = SourceType.NOTE,
                title = title,
                originalUri = null,
                status = SourceStatus.PROCESSING,
                enabled = true,
                createdAt = System.currentTimeMillis(),
            ),
        )
        touchNotebook(notebookId)
        launchNoteChunking(sourceId = sourceId, notebookId = notebookId, cleanedText = cleanedText)
        sourceId
    }

    suspend fun addLinkSource(
        notebookId: Long,
        rawUrl: String,
    ): Result<Long> = withContext(Dispatchers.IO) {
        val normalizedUrl = LinkTextExtractor.normalizeUrl(rawUrl)
            ?: return@withContext Result.failure(
                IllegalArgumentException("Please enter a valid web URL (e.g. https://example.com)."),
            )

        val fallbackTitle = runCatching {
            java.net.URI(normalizedUrl).host?.removePrefix("www.") ?: normalizedUrl
        }.getOrDefault(normalizedUrl)

        val sourceId = sourceDao.insert(
            Source(
                notebookId = notebookId,
                type = SourceType.LINK,
                title = fallbackTitle,
                originalUri = normalizedUrl,
                status = SourceStatus.PROCESSING,
                enabled = true,
                createdAt = System.currentTimeMillis(),
            ),
        )
        touchNotebook(notebookId)
        launchLinkProcessing(sourceId = sourceId, notebookId = notebookId, url = normalizedUrl)
        Result.success(sourceId)
    }

    suspend fun addTextFileSource(
        notebookId: Long,
        uri: Uri,
    ): AddSourceFeedback = withContext(Dispatchers.IO) {
        val rawName = LocalSourceFileStorage.resolveDisplayName(appContext, uri, "Document.txt")
        val cleanTitle = rawName.removeSuffix(".txt").removeSuffix(".TXT").trim().ifBlank { "Text File" }

        val sourceId = sourceDao.insert(
            Source(
                notebookId = notebookId,
                type = SourceType.TEXT_FILE,
                title = cleanTitle,
                originalUri = uri.toString(),
                status = SourceStatus.PROCESSING,
                enabled = true,
                createdAt = System.currentTimeMillis(),
            ),
        )
        touchNotebook(notebookId)
        launchTextFileProcessing(sourceId = sourceId, notebookId = notebookId, uri = uri, existingLocalPath = null)
        AddSourceFeedback()
    }

    suspend fun retrySource(sourceId: Long) = withContext(Dispatchers.IO) {
        val source = sourceDao.getById(sourceId) ?: return@withContext
        cancelJobForSource(sourceId)
        chunkDao.deleteBySourceId(sourceId)
        sourceDao.updateStatus(
            sourceId = sourceId,
            status = SourceStatus.PROCESSING,
            errorMessage = null,
            pageCount = 0,
            charCount = 0,
        )

        val uriOrPath = source.originalUri
        when (source.type) {
            SourceType.PDF -> {
                if (uriOrPath.isNullOrBlank()) {
                    markFailed(sourceId, "Original PDF file is no longer available.")
                } else {
                    val file = File(uriOrPath)
                    if (file.exists()) {
                        launchPdfProcessing(sourceId, source.notebookId, uri = null, existingLocalPath = file.absolutePath)
                    } else {
                        launchPdfProcessing(sourceId, source.notebookId, uri = Uri.parse(uriOrPath), existingLocalPath = null)
                    }
                }
            }

            SourceType.TEXT_FILE -> {
                if (uriOrPath.isNullOrBlank()) {
                    markFailed(sourceId, "Original text file is no longer available.")
                } else {
                    val file = File(uriOrPath)
                    if (file.exists()) {
                        launchTextFileProcessing(sourceId, source.notebookId, uri = null, existingLocalPath = file.absolutePath)
                    } else {
                        launchTextFileProcessing(sourceId, source.notebookId, uri = Uri.parse(uriOrPath), existingLocalPath = null)
                    }
                }
            }

            SourceType.LINK -> {
                if (uriOrPath.isNullOrBlank()) {
                    markFailed(sourceId, "Web page URL is missing.")
                } else {
                    launchLinkProcessing(sourceId, source.notebookId, url = uriOrPath)
                }
            }

            SourceType.NOTE -> {
                markFailed(sourceId, "Note text is empty.")
            }
        }
    }

    suspend fun toggleSourceEnabled(sourceId: Long, enabled: Boolean) = withContext(Dispatchers.IO) {
        sourceDao.updateEnabled(sourceId, enabled)
    }

    suspend fun renameSource(sourceId: Long, rawTitle: String) = withContext(Dispatchers.IO) {
        val cleanTitle = rawTitle.trim()
        if (cleanTitle.isNotEmpty()) {
            sourceDao.updateTitle(sourceId, cleanTitle)
        }
    }

    suspend fun deleteSource(sourceId: Long) = withContext(Dispatchers.IO) {
        cancelJobForSource(sourceId)
        val source = sourceDao.getById(sourceId)
        database.withTransaction {
            // Explicitly delete chunks first so FTS4 BEFORE DELETE triggers always fire
            chunkDao.deleteBySourceId(sourceId)
            sourceDao.deleteById(sourceId)
        }
        if (source != null) {
            LocalSourceFileStorage.deleteFileIfManaged(appContext, source.originalUri)
            touchNotebook(source.notebookId)
        }
    }

    suspend fun deleteAllSourcesForNotebook(notebookId: Long) = withContext(Dispatchers.IO) {
        val sources = sourceDao.getByNotebookOnce(notebookId)
        sources.forEach { cancelJobForSource(it.id) }
        database.withTransaction {
            chunkDao.deleteByNotebookId(notebookId)
            sourceDao.deleteByNotebookId(notebookId)
        }
        sources.forEach { LocalSourceFileStorage.deleteFileIfManaged(appContext, it.originalUri) }
    }

    private fun launchPdfProcessing(
        sourceId: Long,
        notebookId: Long,
        uri: Uri?,
        existingLocalPath: String?,
    ) {
        val job = workScope.launch {
            try {
                val localFile: File = if (!existingLocalPath.isNullOrBlank()) {
                    File(existingLocalPath)
                } else if (uri != null) {
                    val copied = LocalSourceFileStorage.copyUriToInternalStorage(
                        context = appContext,
                        uri = uri,
                        extension = "pdf",
                        maxSizeBytes = TextExtractionLimits.MAX_PDF_SIZE_BYTES,
                        fallbackName = "Document.pdf",
                    )
                    val title = copied.displayName.removeSuffix(".pdf").removeSuffix(".PDF").trim()
                        .ifBlank { "PDF Document" }
                    sourceDao.updateTitleAndUri(sourceId, title, copied.file.absolutePath)
                    copied.file
                } else {
                    throw IllegalStateException("PDF file is unavailable.")
                }

                chunkDao.deleteBySourceId(sourceId)

                val pendingBatch = mutableListOf<Chunk>()
                var nextChunkIndex = 0

                val summary = PdfTextExtractor.extractPageByPage(
                    context = appContext,
                    pdfFile = localFile,
                ) { pageNumber, totalPages, pageText ->
                    updateProgress(sourceId, ProcessingProgress(pageNumber, totalPages))
                    if (pageText.isNotBlank()) {
                        val drafts = Chunker.chunkText(
                            rawText = pageText,
                            pageNumber = pageNumber,
                            startChunkIndex = nextChunkIndex,
                        )
                        nextChunkIndex += drafts.size
                        drafts.forEach { draft ->
                            pendingBatch.add(
                                Chunk(
                                    sourceId = sourceId,
                                    notebookId = notebookId,
                                    chunkIndex = draft.chunkIndex,
                                    pageNumber = draft.pageNumber,
                                    text = draft.text,
                                ),
                            )
                        }
                        if (pendingBatch.size >= CHUNK_INSERT_BATCH_SIZE) {
                            chunkDao.insertAll(pendingBatch.toList())
                            pendingBatch.clear()
                        }
                    }
                }

                if (pendingBatch.isNotEmpty()) {
                    chunkDao.insertAll(pendingBatch.toList())
                    pendingBatch.clear()
                }

                if (!summary.hasExtractableText) {
                    chunkDao.deleteBySourceId(sourceId)
                    sourceDao.updateStatus(
                        sourceId = sourceId,
                        status = SourceStatus.NO_TEXT,
                        errorMessage = TextExtractionLimits.SCANNED_PDF_MESSAGE,
                        pageCount = summary.pageCount,
                        charCount = 0,
                    )
                } else {
                    sourceDao.updateStatus(
                        sourceId = sourceId,
                        status = SourceStatus.READY,
                        errorMessage = null,
                        pageCount = summary.pageCount,
                        charCount = summary.totalChars,
                    )
                }
                touchNotebook(notebookId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: FileTooLargeException) {
                markFailed(sourceId, e.message ?: TextExtractionLimits.PDF_TOO_LARGE_MESSAGE)
            } catch (e: Throwable) {
                markFailed(sourceId, friendlyErrorMessage(e, "Could not read this PDF file."))
            } finally {
                clearProgress(sourceId)
                activeJobs.remove(sourceId)
            }
        }
        activeJobs[sourceId] = job
    }

    private fun launchNoteChunking(
        sourceId: Long,
        notebookId: Long,
        cleanedText: String,
    ) {
        val job = workScope.launch {
            try {
                if (cleanedText.isBlank()) {
                    sourceDao.updateStatus(
                        sourceId = sourceId,
                        status = SourceStatus.NO_TEXT,
                        errorMessage = "Note has no text to index.",
                        pageCount = 0,
                        charCount = 0,
                    )
                    return@launch
                }

                val drafts = Chunker.chunkText(rawText = cleanedText, pageNumber = null)
                insertChunksInBatches(sourceId, notebookId, drafts)
                sourceDao.updateStatus(
                    sourceId = sourceId,
                    status = SourceStatus.READY,
                    errorMessage = null,
                    pageCount = 0,
                    charCount = cleanedText.length,
                )
                touchNotebook(notebookId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                markFailed(sourceId, friendlyErrorMessage(e, "Could not save note text."))
            } finally {
                activeJobs.remove(sourceId)
            }
        }
        activeJobs[sourceId] = job
    }

    private fun launchTextFileProcessing(
        sourceId: Long,
        notebookId: Long,
        uri: Uri?,
        existingLocalPath: String?,
    ) {
        val job = workScope.launch {
            try {
                val localFile: File = if (!existingLocalPath.isNullOrBlank()) {
                    File(existingLocalPath)
                } else if (uri != null) {
                    val copied = LocalSourceFileStorage.copyUriToInternalStorage(
                        context = appContext,
                        uri = uri,
                        extension = "txt",
                        maxSizeBytes = TextExtractionLimits.MAX_TEXT_FILE_SIZE_BYTES,
                        fallbackName = "Document.txt",
                    )
                    val title = copied.displayName.removeSuffix(".txt").removeSuffix(".TXT").trim()
                        .ifBlank { "Text File" }
                    sourceDao.updateTitleAndUri(sourceId, title, copied.file.absolutePath)
                    copied.file
                } else {
                    throw IllegalStateException("Text file is unavailable.")
                }

                chunkDao.deleteBySourceId(sourceId)
                val text = NoteTextExtractor.readUtf8File(localFile)
                if (text.isBlank()) {
                    sourceDao.updateStatus(
                        sourceId = sourceId,
                        status = SourceStatus.NO_TEXT,
                        errorMessage = "This text file is empty.",
                        pageCount = 0,
                        charCount = 0,
                    )
                    return@launch
                }

                val drafts = Chunker.chunkText(rawText = text, pageNumber = null)
                insertChunksInBatches(sourceId, notebookId, drafts)
                sourceDao.updateStatus(
                    sourceId = sourceId,
                    status = SourceStatus.READY,
                    errorMessage = null,
                    pageCount = 0,
                    charCount = text.length,
                )
                touchNotebook(notebookId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                markFailed(sourceId, friendlyErrorMessage(e, "Could not read this text file."))
            } finally {
                activeJobs.remove(sourceId)
            }
        }
        activeJobs[sourceId] = job
    }

    private fun launchLinkProcessing(
        sourceId: Long,
        notebookId: Long,
        url: String,
    ) {
        val job = workScope.launch {
            try {
                val extracted = LinkTextExtractor.extractFromUrl(url)
                chunkDao.deleteBySourceId(sourceId)

                val drafts = Chunker.chunkText(rawText = extracted.text, pageNumber = null)
                if (drafts.isEmpty()) {
                    markFailed(sourceId, "No readable text found on this web page.")
                    return@launch
                }

                sourceDao.updateTitleAndUri(
                    sourceId = sourceId,
                    title = extracted.title.take(160),
                    originalUri = extracted.finalUrl,
                )
                insertChunksInBatches(sourceId, notebookId, drafts)
                sourceDao.updateStatus(
                    sourceId = sourceId,
                    status = SourceStatus.READY,
                    errorMessage = null,
                    pageCount = 0,
                    charCount = extracted.text.length,
                )
                touchNotebook(notebookId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                markFailed(sourceId, friendlyErrorMessage(e, "Could not fetch this web page."))
            } finally {
                activeJobs.remove(sourceId)
            }
        }
        activeJobs[sourceId] = job
    }

    private suspend fun insertChunksInBatches(
        sourceId: Long,
        notebookId: Long,
        drafts: List<ChunkDraft>,
    ) {
        drafts.chunked(CHUNK_INSERT_BATCH_SIZE).forEach { batch ->
            chunkDao.insertAll(
                batch.map { draft ->
                    Chunk(
                        sourceId = sourceId,
                        notebookId = notebookId,
                        chunkIndex = draft.chunkIndex,
                        pageNumber = draft.pageNumber,
                        text = draft.text,
                    )
                },
            )
        }
    }

    private suspend fun markFailed(sourceId: Long, message: String) {
        sourceDao.updateStatus(
            sourceId = sourceId,
            status = SourceStatus.FAILED,
            errorMessage = message,
            pageCount = 0,
            charCount = 0,
        )
    }

    private suspend fun touchNotebook(notebookId: Long) {
        val notebook = notebookDao.getById(notebookId) ?: return
        notebookDao.updateTitle(
            notebookId = notebookId,
            title = notebook.title,
            updatedAt = System.currentTimeMillis(),
        )
    }

    private fun updateProgress(sourceId: Long, progress: ProcessingProgress) {
        _processingProgress.update { current -> current + (sourceId to progress) }
    }

    private fun clearProgress(sourceId: Long) {
        _processingProgress.update { current -> current - sourceId }
    }

    private fun cancelJobForSource(sourceId: Long) {
        activeJobs.remove(sourceId)?.cancel()
        clearProgress(sourceId)
    }

    private fun friendlyErrorMessage(t: Throwable, fallback: String): String {
        val msg = t.message?.trim()
        return when {
            t is java.net.UnknownHostException -> "Could not reach website. Check your internet connection."
            t is java.net.SocketTimeoutException -> "Connection timed out while loading this web page."
            !msg.isNullOrBlank() && msg.length <= 160 -> msg
            else -> fallback
        }
    }

    companion object {
        private const val CHUNK_INSERT_BATCH_SIZE = 20

        @Volatile
        private var instance: SourceRepository? = null

        fun getInstance(context: Context): SourceRepository {
            return instance ?: synchronized(this) {
                instance ?: SourceRepository(
                    context = context.applicationContext,
                    database = LpmsDatabase.getInstance(context),
                ).also { instance = it }
            }
        }
    }
}
