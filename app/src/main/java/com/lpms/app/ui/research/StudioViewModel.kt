package com.lpms.app.ui.research

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lpms.app.data.CaseNoteDao
import com.lpms.app.data.CaseResearchLinker
import com.lpms.app.data.ChunkDao
import com.lpms.app.data.ChunkWithSource
import com.lpms.app.data.Chunker
import com.lpms.app.data.CitationFinder
import com.lpms.app.data.CitationMatch
import com.lpms.app.data.ExtractiveSummarizer
import com.lpms.app.data.GeminiResult
import com.lpms.app.data.GeminiService
import com.lpms.app.data.GeminiSettings
import com.lpms.app.data.GeminiSettingsRepository
import com.lpms.app.data.KeyFactItem
import com.lpms.app.data.KeyFactsExtractor
import com.lpms.app.data.LpmsDatabase
import com.lpms.app.data.LpmsRepository
import com.lpms.app.data.NoteTextExtractor
import com.lpms.app.data.PdfExporter
import com.lpms.app.data.SectionFinder
import com.lpms.app.data.SectionReference
import com.lpms.app.data.Source
import com.lpms.app.data.SourceDao
import com.lpms.app.data.SourceRepository
import com.lpms.app.data.SourceStatus
import com.lpms.app.data.SourceType
import com.lpms.app.data.StudioPdfSection
import com.lpms.app.data.TextQualityChecker
import com.lpms.app.data.TimelineEntry
import com.lpms.app.data.TimelineExtractor
import com.lpms.app.data.UsageCounter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class StudioTool(val label: String) {
    SUMMARY("Summary"),
    KEY_POINTS("Key points"),
    FAQ("FAQ"),
    SECTION_LIST("Section list"),
    TIMELINE("Timeline"),
    CASE_CITATIONS("Case citations"),
    KEY_FACTS("Key facts"),
}

sealed class StudioScope {
    data object AllEnabled : StudioScope()
    data class SingleSource(val sourceId: Long, val title: String) : StudioScope()
}

data class StudioOutput(
    val id: Long,
    val notebookId: Long,
    val tool: StudioTool,
    val title: String,
    val modeLabel: String,
    val createdAtMillis: Long,
    val sourceNames: List<String>,
    val bodyText: String,
    val sections: List<SectionReference> = emptyList(),
    val timelineEntries: List<TimelineEntry> = emptyList(),
    val citations: List<CitationMatch> = emptyList(),
    val keyFacts: List<KeyFactItem> = emptyList(),
    val isCapped: Boolean = false,
    val noticeChip: String? = null,
    val errorNote: String? = null,
    val offerKeyPointsFallback: Boolean = false,
)

data class PendingStudioConfirmation(
    val notebookId: Long,
    val tool: StudioTool,
    val scope: StudioScope,
    val scopeLabel: String,
    val estimatedTokens: Int,
    val selectedChunks: List<ChunkWithSource>,
    val sourceNames: List<String>,
)

/**
 * In-memory session controller for the notebook Studio tab.
 * Supports Summary, Key points, FAQ, and Section list tools across all enabled sources
 * or a single source, with token confirmation, garbled-text guard, Save to note,
 * and A4 PDF export (Share / Save to Downloads / Notebook PDF).
 */
class StudioViewModel(
    private val sourceDao: SourceDao,
    private val chunkDao: ChunkDao,
    private val sourceRepository: SourceRepository,
    private val geminiSettingsRepository: GeminiSettingsRepository,
    private val geminiService: GeminiService,
    private val usageCounter: UsageCounter,
    private val caseResearchLinker: CaseResearchLinker,
    private val lpmsRepository: LpmsRepository,
    private val caseNoteDao: CaseNoteDao,
) : ViewModel() {

    private val outputIdGen = AtomicLong(1L)
    private val outputsByNotebook = MutableStateFlow<Map<Long, List<StudioOutput>>>(emptyMap())
    private val runningToolByNotebook = MutableStateFlow<Map<Long, StudioTool>>(emptyMap())
    private val garbledBannerByNotebook = MutableStateFlow<Map<Long, Boolean>>(emptyMap())

    private val _pendingConfirmation = MutableStateFlow<PendingStudioConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingStudioConfirmation?> =
        _pendingConfirmation.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val saveNoteLock = Any()
    private val sessionSavedNoteKeys = HashSet<String>()
    private val sessionSavedCaseNoteKeys = HashSet<String>()

    private var activeJob: Job? = null

    val geminiSettings: StateFlow<GeminiSettings> = geminiSettingsRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = GeminiSettings(),
        )

    fun observeSources(notebookId: Long): Flow<List<Source>> {
        return sourceDao.observeByNotebook(notebookId)
    }

    fun observeOutputs(notebookId: Long): Flow<List<StudioOutput>> {
        return outputsByNotebook.map { it[notebookId].orEmpty() }
    }

    fun observeRunningTool(notebookId: Long): Flow<StudioTool?> {
        return runningToolByNotebook.map { it[notebookId] }
    }

    fun observeGarbledBanner(notebookId: Long): Flow<Boolean> {
        return garbledBannerByNotebook.map { it[notebookId] == true }
    }

    fun dismissGarbledBanner(notebookId: Long) {
        garbledBannerByNotebook.update { it - notebookId }
    }

    fun refreshUsageDate() {
        usageCounter.refreshDateIfNeeded()
    }

    fun runTool(
        notebookId: Long,
        tool: StudioTool,
        scope: StudioScope,
    ) {
        // Strictly one request at a time across the app.
        if (activeJob?.isActive == true) return

        garbledBannerByNotebook.update { it - notebookId }
        runningToolByNotebook.update { it + (notebookId to tool) }

        activeJob = viewModelScope.launch {
            try {
                val (chunks, scopeLabel, sourceNames) = loadChunksForScope(notebookId, scope)
                if (chunks.isEmpty()) {
                    _events.tryEmit("No ready text in selected sources. Add or enable sources first.")
                    return@launch
                }

                // 1. Offline regex tools (never call Gemini, never need an API key)
                when (tool) {
                    StudioTool.SECTION_LIST -> {
                        val sections = withContext(Dispatchers.Default) {
                            SectionFinder.findSections(chunks)
                        }
                        val bodyText = if (sections.isEmpty()) {
                            "No section, order, or article references were found in the selected sources."
                        } else {
                            sections.joinToString("\n\n") { ref ->
                                val pagePart = ref.pageNumber?.let { " [p. $it]" }.orEmpty()
                                "${ref.label}$pagePart — ${ref.snippet}"
                            }
                        }
                        prependOutput(
                            StudioOutput(
                                id = outputIdGen.getAndIncrement(),
                                notebookId = notebookId,
                                tool = StudioTool.SECTION_LIST,
                                title = "${tool.label}: $scopeLabel",
                                modeLabel = MODE_OFFLINE,
                                createdAtMillis = System.currentTimeMillis(),
                                sourceNames = sourceNames,
                                bodyText = bodyText,
                                sections = sections,
                            ),
                        )
                        return@launch
                    }

                    StudioTool.TIMELINE -> {
                        val result = withContext(Dispatchers.Default) {
                            TimelineExtractor.extractDates(chunks)
                        }
                        if (result.mostlyGarbled) {
                            garbledBannerByNotebook.update { it + (notebookId to true) }
                        }
                        val bodyText = if (result.entries.isEmpty()) {
                            if (result.mostlyGarbled) {
                                GARBLED_CHIP_TEXT
                            } else {
                                "No valid dates were found in the selected sources."
                            }
                        } else {
                            buildTimelineBodyText(result.entries)
                        }
                        prependOutput(
                            StudioOutput(
                                id = outputIdGen.getAndIncrement(),
                                notebookId = notebookId,
                                tool = StudioTool.TIMELINE,
                                title = "${tool.label}: $scopeLabel",
                                modeLabel = MODE_OFFLINE,
                                createdAtMillis = System.currentTimeMillis(),
                                sourceNames = sourceNames,
                                bodyText = bodyText,
                                timelineEntries = result.entries,
                                isCapped = result.isCapped,
                                noticeChip = if (result.mostlyGarbled) GARBLED_CHIP_TEXT else null,
                            ),
                        )
                        return@launch
                    }

                    StudioTool.CASE_CITATIONS -> {
                        val result = withContext(Dispatchers.Default) {
                            CitationFinder.findCitations(chunks)
                        }
                        if (result.mostlyGarbled) {
                            garbledBannerByNotebook.update { it + (notebookId to true) }
                        }
                        val bodyText = if (result.citations.isEmpty()) {
                            if (result.mostlyGarbled) {
                                GARBLED_CHIP_TEXT
                            } else {
                                "No case citations or case names were found in the selected sources."
                            }
                        } else {
                            buildCitationsBodyText(result.citations)
                        }
                        prependOutput(
                            StudioOutput(
                                id = outputIdGen.getAndIncrement(),
                                notebookId = notebookId,
                                tool = StudioTool.CASE_CITATIONS,
                                title = "${tool.label}: $scopeLabel",
                                modeLabel = MODE_OFFLINE,
                                createdAtMillis = System.currentTimeMillis(),
                                sourceNames = sourceNames,
                                bodyText = bodyText,
                                citations = result.citations,
                                isCapped = result.isCapped,
                                noticeChip = if (result.mostlyGarbled) GARBLED_CHIP_TEXT else null,
                            ),
                        )
                        return@launch
                    }

                    StudioTool.KEY_FACTS -> {
                        val result = withContext(Dispatchers.Default) {
                            KeyFactsExtractor.extractFacts(chunks)
                        }
                        if (result.mostlyGarbled) {
                            garbledBannerByNotebook.update { it + (notebookId to true) }
                        }
                        val bodyText = if (result.facts.isEmpty()) {
                            if (result.mostlyGarbled) {
                                GARBLED_CHIP_TEXT
                            } else {
                                "No amounts, case numbers, or court names were found in the selected sources."
                            }
                        } else {
                            buildKeyFactsBodyText(result.facts)
                        }
                        prependOutput(
                            StudioOutput(
                                id = outputIdGen.getAndIncrement(),
                                notebookId = notebookId,
                                tool = StudioTool.KEY_FACTS,
                                title = "${tool.label}: $scopeLabel",
                                modeLabel = MODE_OFFLINE,
                                createdAtMillis = System.currentTimeMillis(),
                                sourceNames = sourceNames,
                                bodyText = bodyText,
                                keyFacts = result.facts,
                                isCapped = result.isCapped,
                                noticeChip = if (result.mostlyGarbled) GARBLED_CHIP_TEXT else null,
                            ),
                        )
                        return@launch
                    }

                    else -> Unit
                }

                val settings = geminiSettingsRepository.getSettingsSnapshot()
                val isNotebookOffline = caseResearchLinker.isNotebookOfflineOnce(notebookId)
                val geminiEnabled = settings.isGeminiActive && !isNotebookOffline

                // 2. FAQ is Gemini only; in Offline mode show message and offer Key points instead.
                if (tool == StudioTool.FAQ && !geminiEnabled) {
                    prependOutput(
                        StudioOutput(
                            id = outputIdGen.getAndIncrement(),
                            notebookId = notebookId,
                            tool = StudioTool.FAQ,
                            title = "${tool.label}: $scopeLabel",
                            modeLabel = MODE_OFFLINE,
                            createdAtMillis = System.currentTimeMillis(),
                            sourceNames = sourceNames,
                            bodyText = FAQ_NEEDS_GEMINI_TEXT,
                            offerKeyPointsFallback = true,
                        ),
                    )
                    return@launch
                }

                // 3. Offline Summary or Key points
                if (!geminiEnabled) {
                    runOfflineSummaryOrKeyPoints(
                        notebookId = notebookId,
                        tool = tool,
                        scopeLabel = scopeLabel,
                        sourceNames = sourceNames,
                        chunks = chunks,
                        noticeChip = null,
                        errorNote = null,
                    )
                    return@launch
                }

                // 4. Gemini mode: select ~6000 chars of most relevant chunks
                val selectedChunks = withContext(Dispatchers.Default) {
                    ExtractiveSummarizer.selectPassagesForGemini(
                        chunks = chunks,
                        maxChars = GEMINI_MAX_INPUT_CHARS,
                    )
                }

                // Garbled text guard: if chosen text has many U+FFFD chars, do NOT call Gemini.
                if (isTextGarbled(selectedChunks)) {
                    garbledBannerByNotebook.update { it + (notebookId to true) }
                    if (tool == StudioTool.FAQ) {
                        prependOutput(
                            StudioOutput(
                                id = outputIdGen.getAndIncrement(),
                                notebookId = notebookId,
                                tool = StudioTool.FAQ,
                                title = "${tool.label}: $scopeLabel",
                                modeLabel = MODE_OFFLINE,
                                createdAtMillis = System.currentTimeMillis(),
                                sourceNames = sourceNames,
                                bodyText = GARBLED_CHIP_TEXT,
                                noticeChip = GARBLED_CHIP_TEXT,
                            ),
                        )
                    } else {
                        runOfflineSummaryOrKeyPoints(
                            notebookId = notebookId,
                            tool = tool,
                            scopeLabel = scopeLabel,
                            sourceNames = sourceNames,
                            chunks = chunks,
                            noticeChip = GARBLED_CHIP_TEXT,
                            errorNote = null,
                        )
                    }
                    return@launch
                }

                // Estimate tokens and ask user to confirm before calling Gemini
                val expectedOutTokens = settings.maxAnswerLength.maxTokens
                val estimatedTokens = ExtractiveSummarizer.estimateTokens(
                    selectedChunks = selectedChunks,
                    expectedOutputTokens = expectedOutTokens,
                )
                _pendingConfirmation.value = PendingStudioConfirmation(
                    notebookId = notebookId,
                    tool = tool,
                    scope = scope,
                    scopeLabel = scopeLabel,
                    estimatedTokens = estimatedTokens,
                    selectedChunks = selectedChunks,
                    sourceNames = sourceNames,
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } finally {
                runningToolByNotebook.update { it - notebookId }
            }
        }
    }

    fun cancelPendingConfirmation() {
        _pendingConfirmation.value = null
    }

    fun confirmAndSendGemini() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null

        if (activeJob?.isActive == true) return
        runningToolByNotebook.update { it + (pending.notebookId to pending.tool) }

        activeJob = viewModelScope.launch {
            try {
                if (caseResearchLinker.isNotebookOfflineOnce(pending.notebookId)) {
                    if (pending.tool == StudioTool.FAQ) {
                        prependOutput(
                            StudioOutput(
                                id = outputIdGen.getAndIncrement(),
                                notebookId = pending.notebookId,
                                tool = StudioTool.FAQ,
                                title = "${pending.tool.label}: ${pending.scopeLabel}",
                                modeLabel = MODE_OFFLINE,
                                createdAtMillis = System.currentTimeMillis(),
                                sourceNames = pending.sourceNames,
                                bodyText = FAQ_NEEDS_GEMINI_TEXT,
                                offerKeyPointsFallback = true,
                            ),
                        )
                    } else {
                        runOfflineSummaryOrKeyPoints(
                            notebookId = pending.notebookId,
                            tool = pending.tool,
                            scopeLabel = pending.scopeLabel,
                            sourceNames = pending.sourceNames,
                            chunks = pending.selectedChunks,
                            noticeChip = null,
                            errorNote = null,
                        )
                    }
                    return@launch
                }

                val settings = geminiSettingsRepository.getSettingsSnapshot()
                val (systemInstruction, userPrompt) = buildGeminiPrompts(
                    tool = pending.tool,
                    chunks = pending.selectedChunks,
                )

                when (
                    val result = geminiService.generate(
                        systemInstruction = systemInstruction,
                        userText = userPrompt,
                        maxOutputTokens = settings.maxAnswerLength.maxTokens,
                        applyQuestionSanitizer = false,
                    )
                ) {
                    is GeminiResult.Success -> {
                        prependOutput(
                            StudioOutput(
                                id = outputIdGen.getAndIncrement(),
                                notebookId = pending.notebookId,
                                tool = pending.tool,
                                title = "${pending.tool.label}: ${pending.scopeLabel}",
                                modeLabel = MODE_GEMINI,
                                createdAtMillis = System.currentTimeMillis(),
                                sourceNames = pending.sourceNames,
                                bodyText = result.response.text,
                            ),
                        )
                    }

                    is GeminiResult.Failure -> {
                        val friendlyMsg = result.error.userMessage
                        _events.tryEmit(friendlyMsg)
                        if (pending.tool == StudioTool.SUMMARY || pending.tool == StudioTool.KEY_POINTS) {
                            // Provide offline output alongside the friendly Gemini error message
                            runOfflineSummaryOrKeyPoints(
                                notebookId = pending.notebookId,
                                tool = pending.tool,
                                scopeLabel = pending.scopeLabel,
                                sourceNames = pending.sourceNames,
                                chunks = pending.selectedChunks,
                                noticeChip = null,
                                errorNote = friendlyMsg,
                            )
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } finally {
                val thisJob = kotlin.coroutines.coroutineContext[kotlinx.coroutines.Job]
                if (activeJob === thisJob) {
                    activeJob = null
                    runningToolByNotebook.update { it - pending.notebookId }
                }
            }
        }
    }

    fun cancelRunning(notebookId: Long) {
        activeJob?.cancel()
        activeJob = null
        runningToolByNotebook.update { it - notebookId }
    }

    fun saveOutputToNote(output: StudioOutput) {
        val cleanedBody = NoteTextExtractor.cleanText(output.bodyText)
        if (cleanedBody.isBlank()) return
        val title = output.title
        val normalizedSignature = "${output.notebookId}|$title|${normalizeForComparison(cleanedBody)}"

        viewModelScope.launch {
            val alreadyInMemory = synchronized(saveNoteLock) {
                normalizedSignature in sessionSavedNoteKeys
            }
            if (alreadyInMemory) {
                _events.tryEmit("Already saved")
                return@launch
            }

            val alreadyInDb = withContext(Dispatchers.IO) {
                val existingNotes = sourceDao.getByNotebookOnce(output.notebookId)
                    .filter { it.type == SourceType.NOTE && it.title == title }
                val targetComparable = normalizeForComparison(cleanedBody)
                existingNotes.any { note ->
                    val chunks = chunkDao.getBySourceOnce(note.id)
                    if (chunks.isEmpty()) {
                        false
                    } else {
                        normalizeForComparison(Chunker.mergeChunksToText(chunks)) == targetComparable
                    }
                }
            }

            if (alreadyInDb) {
                synchronized(saveNoteLock) {
                    sessionSavedNoteKeys.add(normalizedSignature)
                }
                _events.tryEmit("Already saved")
                return@launch
            }

            val reserved = synchronized(saveNoteLock) {
                sessionSavedNoteKeys.add(normalizedSignature)
            }
            if (!reserved) {
                _events.tryEmit("Already saved")
                return@launch
            }

            runCatching {
                sourceRepository.addNoteSource(
                    notebookId = output.notebookId,
                    rawTitle = title,
                    rawBody = cleanedBody,
                )
            }.onSuccess {
                _events.tryEmit("Saved to Sources")
            }.onFailure {
                synchronized(saveNoteLock) {
                    sessionSavedNoteKeys.remove(normalizedSignature)
                }
                _events.tryEmit("Could not save note.")
            }
        }
    }

    fun saveOutputToCaseNotes(caseId: Long, output: StudioOutput) {
        val rawBody = buildCaseNoteBodyFromOutput(output)
        val cleanedBody = NoteTextExtractor.cleanText(rawBody)
        if (cleanedBody.isBlank()) return
        val targetComparable = normalizeForComparison(cleanedBody)
        val normalizedSignature = "$caseId|$targetComparable"

        viewModelScope.launch {
            val alreadyInMemory = synchronized(saveNoteLock) {
                normalizedSignature in sessionSavedCaseNoteKeys
            }
            if (alreadyInMemory) {
                _events.tryEmit("Already saved")
                return@launch
            }

            val alreadyInDb = withContext(Dispatchers.IO) {
                caseNoteDao.getForCaseOnce(caseId).any { note ->
                    normalizeForComparison(note.text) == targetComparable
                }
            }

            if (alreadyInDb) {
                synchronized(saveNoteLock) {
                    sessionSavedCaseNoteKeys.add(normalizedSignature)
                }
                _events.tryEmit("Already saved")
                return@launch
            }

            val reserved = synchronized(saveNoteLock) {
                sessionSavedCaseNoteKeys.add(normalizedSignature)
            }
            if (!reserved) {
                _events.tryEmit("Already saved")
                return@launch
            }

            runCatching {
                lpmsRepository.saveCaseNote(
                    noteId = 0L,
                    caseId = caseId,
                    text = cleanedBody,
                    pinned = false,
                )
            }.onSuccess {
                _events.tryEmit("Saved to case notes")
            }.onFailure {
                synchronized(saveNoteLock) {
                    sessionSavedCaseNoteKeys.remove(normalizedSignature)
                }
                _events.tryEmit("Could not save note.")
            }
        }
    }

    private fun buildCaseNoteBodyFromOutput(output: StudioOutput): String {
        val sb = StringBuilder()
        sb.append(output.title.trim()).append("\n\n").append(output.bodyText.trim())
        if (output.sourceNames.isNotEmpty()) {
            sb.append("\n\nSources:\n")
            output.sourceNames.forEachIndexed { idx, name ->
                sb.append('[').append(idx + 1).append("] ").append(name).append('\n')
            }
        }
        return sb.toString().trim()
    }

    private fun normalizeForComparison(text: String): String {
        return text.replace(Regex("\\s+"), " ").trim()
    }

    private fun buildTimelineBodyText(entries: List<TimelineEntry>): String {
        val grouped = entries.groupBy { it.year }
        val sb = StringBuilder()
        grouped.entries.forEachIndexed { groupIdx, (year, yearEntries) ->
            if (groupIdx > 0) sb.append("\n\n")
            sb.append(year).append('\n')
            yearEntries.forEachIndexed { idx, entry ->
                if (idx > 0) sb.append('\n')
                val pagePart = entry.pageNumber?.let { " [p. $it]" }.orEmpty()
                sb.append("${entry.label}$pagePart — ${entry.snippet}")
            }
        }
        return sb.toString()
    }

    private fun buildCitationsBodyText(citations: List<CitationMatch>): String {
        val sb = StringBuilder()
        sb.append("Found in your documents. Not verified against any law database.\n\n")
        citations.forEachIndexed { idx, citation ->
            if (idx > 0) sb.append("\n\n")
            val pagePart = citation.pageNumber?.let { " [p. $it]" }.orEmpty()
            sb.append("${citation.label}$pagePart — ${citation.snippet}")
        }
        return sb.toString()
    }

    private fun buildKeyFactsBodyText(facts: List<KeyFactItem>): String {
        val grouped = facts.groupBy { it.category }
        val sb = StringBuilder()
        grouped.entries.forEachIndexed { groupIdx, (category, items) ->
            if (groupIdx > 0) sb.append("\n\n")
            sb.append("${category.title} (${items.size})\n")
            items.forEachIndexed { idx, item ->
                if (idx > 0) sb.append('\n')
                val pagePart = item.pageNumber?.let { " [p. $it]" }.orEmpty()
                sb.append("${item.label}$pagePart — ${item.snippet}")
            }
        }
        return sb.toString()
    }

    fun exportOutputPdfAndShare(
        context: Context,
        notebookTitle: String,
        output: StudioOutput,
    ) {
        viewModelScope.launch {
            runCatching {
                val section = output.toPdfSection()
                val file = PdfExporter.createPdfInCache(
                    context = context,
                    notebookTitle = notebookTitle,
                    sections = listOf(section),
                    filePrefix = "LPMS_${output.tool.label}_${notebookTitle}",
                )
                PdfExporter.sharePdf(context, file, "Export ${output.tool.label} PDF")
            }.onFailure {
                _events.tryEmit("Could not export PDF.")
            }
        }
    }

    fun saveOutputPdfToDownloads(
        context: Context,
        notebookTitle: String,
        output: StudioOutput,
    ) {
        viewModelScope.launch {
            runCatching {
                val section = output.toPdfSection()
                PdfExporter.savePdfToDownloads(
                    context = context,
                    notebookTitle = notebookTitle,
                    sections = listOf(section),
                    filePrefix = "LPMS_${output.tool.label}_${notebookTitle}",
                )
            }.onSuccess { savedName ->
                _events.tryEmit("Saved to Downloads: $savedName")
            }.onFailure {
                _events.tryEmit("Could not save PDF to Downloads.")
            }
        }
    }

    fun exportNotebookPdfAndShare(
        context: Context,
        notebookId: Long,
        notebookTitle: String,
    ) {
        val outputs = outputsByNotebook.value[notebookId].orEmpty()
            .filterNot { it.offerKeyPointsFallback }
        if (outputs.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                val sections = outputs.reversed().map { it.toPdfSection() }
                val file = PdfExporter.createPdfInCache(
                    context = context,
                    notebookTitle = notebookTitle,
                    sections = sections,
                    filePrefix = "LPMS_Notebook_${notebookTitle}",
                )
                PdfExporter.sharePdf(context, file, "Export Notebook PDF")
            }.onFailure {
                _events.tryEmit("Could not export notebook PDF.")
            }
        }
    }

    fun saveNotebookPdfToDownloads(
        context: Context,
        notebookId: Long,
        notebookTitle: String,
    ) {
        val outputs = outputsByNotebook.value[notebookId].orEmpty()
            .filterNot { it.offerKeyPointsFallback }
        if (outputs.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                val sections = outputs.reversed().map { it.toPdfSection() }
                PdfExporter.savePdfToDownloads(
                    context = context,
                    notebookTitle = notebookTitle,
                    sections = sections,
                    filePrefix = "LPMS_Notebook_${notebookTitle}",
                )
            }.onSuccess { savedName ->
                _events.tryEmit("Saved to Downloads: $savedName")
            }.onFailure {
                _events.tryEmit("Could not save notebook PDF to Downloads.")
            }
        }
    }

    private suspend fun runOfflineSummaryOrKeyPoints(
        notebookId: Long,
        tool: StudioTool,
        scopeLabel: String,
        sourceNames: List<String>,
        chunks: List<ChunkWithSource>,
        noticeChip: String?,
        errorNote: String?,
    ) {
        val sentences = withContext(Dispatchers.Default) {
            if (tool == StudioTool.KEY_POINTS) {
                ExtractiveSummarizer.keyPoints(chunks, count = 10)
            } else {
                ExtractiveSummarizer.summarize(chunks, minSentences = 8, maxSentences = 12)
            }
        }
        val bodyText = if (tool == StudioTool.KEY_POINTS) {
            sentences.joinToString("\n\n") { s ->
                val pageTag = s.pageNumber?.let { " [p. $it]" }.orEmpty()
                "• ${s.text}$pageTag"
            }
        } else {
            sentences.joinToString("\n\n") { s ->
                val pageTag = s.pageNumber?.let { " [p. $it]" }.orEmpty()
                "${s.text}$pageTag"
            }
        }

        prependOutput(
            StudioOutput(
                id = outputIdGen.getAndIncrement(),
                notebookId = notebookId,
                tool = tool,
                title = "${tool.label}: $scopeLabel",
                modeLabel = MODE_OFFLINE,
                createdAtMillis = System.currentTimeMillis(),
                sourceNames = sourceNames,
                bodyText = bodyText.ifBlank { "No text available to summarize." },
                noticeChip = noticeChip,
                errorNote = errorNote,
            ),
        )
    }

    private suspend fun loadChunksForScope(
        notebookId: Long,
        scope: StudioScope,
    ): Triple<List<ChunkWithSource>, String, List<String>> = withContext(Dispatchers.IO) {
        when (scope) {
            StudioScope.AllEnabled -> {
                val chunks = chunkDao.getEnabledChunksInNotebook(notebookId)
                val sourceNames = chunks.map { it.sourceTitle }.distinct()
                Triple(chunks, "All enabled sources", sourceNames)
            }

            is StudioScope.SingleSource -> {
                val source = sourceDao.getById(scope.sourceId)
                if (source == null || source.status != SourceStatus.READY) {
                    Triple(emptyList(), scope.title, emptyList())
                } else {
                    val rawChunks = chunkDao.getBySourceOnce(source.id)
                    val mapped = rawChunks.map { c ->
                        ChunkWithSource(
                            chunkId = c.id,
                            sourceId = source.id,
                            sourceTitle = source.title,
                            sourceType = source.type,
                            chunkIndex = c.chunkIndex,
                            pageNumber = c.pageNumber,
                            text = c.text,
                        )
                    }
                    Triple(mapped, source.title, listOf(source.title))
                }
            }
        }
    }

    private fun isTextGarbled(chunks: List<ChunkWithSource>): Boolean {
        if (chunks.isEmpty()) return false
        var nonWhitespace = 0
        var replacementCount = 0
        val acc = TextQualityChecker.QualityAccumulator()
        for (chunk in chunks) {
            acc.addPage(chunk.text)
            for (ch in chunk.text) {
                if (ch.isWhitespace()) continue
                nonWhitespace++
                if (ch == '\uFFFD') replacementCount++
            }
        }
        if (replacementCount >= 5) return true
        if (nonWhitespace > 0 && (replacementCount.toFloat() / nonWhitespace.toFloat()) > 0.02f) {
            return true
        }
        return acc.isGarbled()
    }

    private fun buildGeminiPrompts(
        tool: StudioTool,
        chunks: List<ChunkWithSource>,
    ): Pair<String, String> {
        val systemInstruction = when (tool) {
            StudioTool.SUMMARY ->
                "Write a concise summary strictly from the provided source passages. Follow the language of the source text (Hindi, English, or Hinglish). Include page references as [p. N] where page numbers are given. Do not invent law, sections, or case names."

            StudioTool.KEY_POINTS ->
                "Extract 8 to 10 concise bullet points strictly from the provided source passages. Follow the language of the source text (Hindi, English, or Hinglish). End each bullet with its page reference [p. N] where page numbers are given. Start each bullet with '• '. Do not invent law, sections, or case names."

            StudioTool.FAQ ->
                "Create exactly 5 short question and answer pairs strictly from the provided source passages. Follow the language of the source text (Hindi, English, or Hinglish). Format each pair as 'Q1: ...' followed by 'A1: ... [p. N]'. Do not invent law, sections, or case names."

            StudioTool.SECTION_LIST,
            StudioTool.TIMELINE,
            StudioTool.CASE_CITATIONS,
            StudioTool.KEY_FACTS -> ""
        }

        val sb = StringBuilder()
        sb.append("Source passages:\n\n")
        for (chunk in chunks) {
            sb.append("Source: ").append(chunk.sourceTitle)
            if (chunk.pageNumber != null) {
                sb.append(" [p. ").append(chunk.pageNumber).append(']')
            }
            sb.append('\n')
            sb.append(chunk.text.trim().take(1400))
            sb.append("\n\n")
        }
        return systemInstruction to sb.toString()
    }

    private fun prependOutput(output: StudioOutput) {
        outputsByNotebook.update { current ->
            val list = current[output.notebookId].orEmpty()
            current + (output.notebookId to (listOf(output) + list))
        }
    }

    private fun StudioOutput.toPdfSection(): StudioPdfSection {
        val dateText = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
            .format(Date(createdAtMillis))
        return StudioPdfSection(
            toolName = tool.label,
            title = title,
            dateText = dateText,
            modeLabel = modeLabel,
            sourceNames = sourceNames,
            bodyText = bodyText,
        )
    }

    override fun onCleared() {
        super.onCleared()
        activeJob?.cancel()
    }

    companion object {
        private const val GEMINI_MAX_INPUT_CHARS = 6000
        private const val MODE_GEMINI = "Gemini"
        private const val MODE_OFFLINE = "Offline"
        private const val GARBLED_CHIP_TEXT = "Source text looks garbled, run OCR first"
        private const val FAQ_NEEDS_GEMINI_TEXT = "FAQ needs Gemini. Turn it on in Settings."

        fun factory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val db = LpmsDatabase.getInstance(appContext)
                    return StudioViewModel(
                        sourceDao = db.sourceDao(),
                        chunkDao = db.chunkDao(),
                        sourceRepository = SourceRepository.getInstance(appContext),
                        geminiSettingsRepository = GeminiSettingsRepository.getInstance(appContext),
                        geminiService = GeminiService.getInstance(appContext),
                        usageCounter = UsageCounter.getInstance(appContext),
                        caseResearchLinker = CaseResearchLinker.getInstance(appContext),
                        lpmsRepository = LpmsRepository(db, appContext),
                        caseNoteDao = db.caseNoteDao(),
                    ) as T
                }
            }
        }
    }
}
