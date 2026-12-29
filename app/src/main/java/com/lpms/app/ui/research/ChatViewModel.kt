package com.lpms.app.ui.research

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lpms.app.data.CaseNoteDao
import com.lpms.app.data.CaseResearchLinker
import com.lpms.app.data.ChunkDao
import com.lpms.app.data.Chunker
import com.lpms.app.data.DailyGeminiUsage
import com.lpms.app.data.ExtractiveSummarizer
import com.lpms.app.data.GeminiResult
import com.lpms.app.data.GeminiService
import com.lpms.app.data.GeminiSettings
import com.lpms.app.data.GeminiSettingsRepository
import com.lpms.app.data.LegalQueryExpander
import com.lpms.app.data.LpmsDatabase
import com.lpms.app.data.LpmsRepository
import com.lpms.app.data.NoteTextExtractor
import com.lpms.app.data.QuestionSanitizer
import com.lpms.app.data.SearchEngine
import com.lpms.app.data.SearchResult
import com.lpms.app.data.SourceDao
import com.lpms.app.data.SourceRepository
import com.lpms.app.data.SourceType
import com.lpms.app.data.TextQualityChecker
import com.lpms.app.data.UsageCounter
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ChatPassage(
    val number: Int,
    val chunkId: Long,
    val sourceId: Long,
    val sourceTitle: String,
    val pageNumber: Int?,
    val chunkText: String,
    val displayText: String,
    val highlightRanges: List<IntRange>,
)

enum class ChatAnswerKind {
    GEMINI,
    OFFLINE_PASSAGES,
    NO_MATCHES,
}

sealed class ChatMessage {
    abstract val id: Long

    data class User(
        override val id: Long,
        val text: String,
    ) : ChatMessage()

    data class Assistant(
        override val id: Long,
        val query: String,
        val kind: ChatAnswerKind,
        val answerText: String = "",
        val passages: List<ChatPassage> = emptyList(),
        val noticeChip: String? = null,
        val errorNote: String? = null,
        val fromCache: Boolean = false,
        val usedExpansions: List<String> = emptyList(),
    ) : ChatMessage()
}

/**
 * In-memory session chat controller for a notebook's Chat tab.
 * Uses the existing SearchEngine for top-5 passage retrieval, GeminiService for answers
 * when enabled, LRU-30 in-memory caching, garbled-text detection, offline brief synthesis,
 * and Save-as-Note export.
 */
class ChatViewModel(
    private val searchEngine: SearchEngine,
    private val geminiSettingsRepository: GeminiSettingsRepository,
    private val geminiService: GeminiService,
    private val usageCounter: UsageCounter,
    private val sourceRepository: SourceRepository,
    private val sourceDao: SourceDao,
    private val chunkDao: ChunkDao,
    private val caseResearchLinker: CaseResearchLinker,
    private val lpmsRepository: LpmsRepository,
    private val caseNoteDao: CaseNoteDao,
) : ViewModel() {

    private val messageIdGen = AtomicLong(1L)
    private val messagesByNotebook = MutableStateFlow<Map<Long, List<ChatMessage>>>(emptyMap())
    private val loadingNotebooks = MutableStateFlow<Set<Long>>(emptySet())
    private val activeJobs = mutableMapOf<Long, Job>()
    private val saveNoteLock = Any()
    private val sessionSavedNoteKeys = HashSet<String>()
    private val sessionSavedCaseNoteKeys = HashSet<String>()

    private val cacheLock = Any()
    private val answerCache = object : LinkedHashMap<String, String>(36, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>): Boolean {
            return size > CACHE_CAPACITY
        }
    }

    val geminiSettings: StateFlow<GeminiSettings> = geminiSettingsRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = GeminiSettings(),
        )

    val dailyUsage: StateFlow<DailyGeminiUsage> = usageCounter.usageFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DailyGeminiUsage(),
        )

    fun observeMessages(notebookId: Long): Flow<List<ChatMessage>> {
        return messagesByNotebook.map { it[notebookId].orEmpty() }
    }

    fun observeIsLoading(notebookId: Long): Flow<Boolean> {
        return loadingNotebooks.map { notebookId in it }
    }

    fun refreshUsageDate() {
        usageCounter.refreshDateIfNeeded()
    }

    fun sendQuestion(notebookId: Long, rawQuestion: String) {
        val question = rawQuestion.trim()
        if (question.isEmpty()) return
        if (notebookId in loadingNotebooks.value) return

        val previousMessages = messagesByNotebook.value[notebookId].orEmpty()
        appendMessage(
            notebookId = notebookId,
            message = ChatMessage.User(
                id = messageIdGen.getAndIncrement(),
                text = question,
            ),
        )

        loadingNotebooks.update { it + notebookId }
        val job = viewModelScope.launch {
            try {
                val results = withContext(Dispatchers.IO) {
                    searchEngine.search(
                        notebookId = notebookId,
                        query = question,
                        limit = TOP_PASSAGES_LIMIT,
                    )
                }

                if (results.isEmpty()) {
                    appendMessage(
                        notebookId = notebookId,
                        message = ChatMessage.Assistant(
                            id = messageIdGen.getAndIncrement(),
                            query = question,
                            kind = ChatAnswerKind.NO_MATCHES,
                        ),
                    )
                    return@launch
                }

                val passages = buildPassages(results, question)
                val usedExpansions = results.firstOrNull()?.usedExpansions.orEmpty()

                // Check for garbled text before sending anything to Gemini.
                if (arePassagesGarbled(passages)) {
                    val offlineBrief = withContext(Dispatchers.Default) {
                        ExtractiveSummarizer.buildOfflineBrief(question, passages)
                    }
                    appendMessage(
                        notebookId = notebookId,
                        message = ChatMessage.Assistant(
                            id = messageIdGen.getAndIncrement(),
                            query = question,
                            kind = ChatAnswerKind.OFFLINE_PASSAGES,
                            answerText = offlineBrief,
                            passages = passages,
                            noticeChip = GARBLED_CHIP_MESSAGE,
                            usedExpansions = usedExpansions,
                        ),
                    )
                    return@launch
                }

                val settings = geminiSettingsRepository.getSettingsSnapshot()
                val isNotebookOffline = caseResearchLinker.isNotebookOfflineOnce(notebookId)
                if (!settings.isGeminiActive || isNotebookOffline) {
                    val offlineBrief = withContext(Dispatchers.Default) {
                        ExtractiveSummarizer.buildOfflineBrief(question, passages)
                    }
                    appendMessage(
                        notebookId = notebookId,
                        message = ChatMessage.Assistant(
                            id = messageIdGen.getAndIncrement(),
                            query = question,
                            kind = ChatAnswerKind.OFFLINE_PASSAGES,
                            answerText = offlineBrief,
                            passages = passages,
                            noticeChip = if (offlineBrief.isBlank()) GARBLED_CHIP_MESSAGE else null,
                            usedExpansions = usedExpansions,
                        ),
                    )
                    return@launch
                }

                val sanitizedQuestion = QuestionSanitizer.sanitize(
                    text = question,
                    enabled = settings.sanitizeQuestions,
                )

                val cacheKey = buildCacheKey(
                    sanitizedQuestion = sanitizedQuestion,
                    modelName = settings.modelName,
                    maxTokens = settings.maxAnswerLength.maxTokens,
                    passages = passages,
                )
                val cachedAnswer = synchronized(cacheLock) { answerCache[cacheKey] }
                if (cachedAnswer != null) {
                    appendMessage(
                        notebookId = notebookId,
                        message = ChatMessage.Assistant(
                            id = messageIdGen.getAndIncrement(),
                            query = question,
                            kind = ChatAnswerKind.GEMINI,
                            answerText = cachedAnswer,
                            passages = passages,
                            fromCache = true,
                            usedExpansions = usedExpansions,
                        ),
                    )
                    return@launch
                }

                val prompt = buildGeminiUserPrompt(
                    sanitizedQuestion = sanitizedQuestion,
                    previousMessages = previousMessages,
                    passages = passages,
                    sanitizeHistory = settings.sanitizeQuestions,
                )

                when (
                    val result = geminiService.generate(
                        systemInstruction = SYSTEM_INSTRUCTION,
                        userText = prompt,
                        maxOutputTokens = settings.maxAnswerLength.maxTokens,
                        applyQuestionSanitizer = false,
                    )
                ) {
                    is GeminiResult.Success -> {
                        val answer = result.response.text
                        synchronized(cacheLock) {
                            answerCache[cacheKey] = answer
                        }
                        appendMessage(
                            notebookId = notebookId,
                            message = ChatMessage.Assistant(
                                id = messageIdGen.getAndIncrement(),
                                query = question,
                                kind = ChatAnswerKind.GEMINI,
                                answerText = answer,
                                passages = passages,
                                usedExpansions = usedExpansions,
                            ),
                        )
                    }

                    is GeminiResult.Failure -> {
                        val offlineBrief = withContext(Dispatchers.Default) {
                            ExtractiveSummarizer.buildOfflineBrief(question, passages)
                        }
                        appendMessage(
                            notebookId = notebookId,
                            message = ChatMessage.Assistant(
                                id = messageIdGen.getAndIncrement(),
                                query = question,
                                kind = ChatAnswerKind.OFFLINE_PASSAGES,
                                answerText = offlineBrief,
                                passages = passages,
                                noticeChip = if (offlineBrief.isBlank()) GARBLED_CHIP_MESSAGE else null,
                                errorNote = result.error.userMessage,
                                usedExpansions = usedExpansions,
                            ),
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } finally {
                val thisJob = kotlin.coroutines.coroutineContext[kotlinx.coroutines.Job]
                if (activeJobs[notebookId] === thisJob) {
                    activeJobs.remove(notebookId)
                    loadingNotebooks.update { it - notebookId }
                }
            }
        }
        activeJobs[notebookId] = job
    }

    fun stopGeneration(notebookId: Long) {
        activeJobs.remove(notebookId)?.cancel()
        loadingNotebooks.update { it - notebookId }
    }

    fun clearChat(notebookId: Long) {
        stopGeneration(notebookId)
        messagesByNotebook.update { current ->
            if (current.containsKey(notebookId)) {
                current - notebookId
            } else {
                current
            }
        }
    }

    fun saveAnswerAsNote(
        notebookId: Long,
        assistant: ChatMessage.Assistant,
        savedMessage: String,
        alreadySavedMessage: String,
        onFeedback: (String) -> Unit,
    ) {
        if (assistant.kind == ChatAnswerKind.NO_MATCHES) return
        val title = "Chat: " + assistant.query.take(40)
        val rawBody = buildNoteBodyFromAnswer(assistant)
        val cleanedBody = NoteTextExtractor.cleanText(rawBody)
        if (cleanedBody.isBlank()) return

        val normalizedSignature = "$notebookId|$title|${normalizeForComparison(cleanedBody)}"

        viewModelScope.launch {
            val alreadyInMemory = synchronized(saveNoteLock) {
                normalizedSignature in sessionSavedNoteKeys
            }
            if (alreadyInMemory) {
                onFeedback(alreadySavedMessage)
                return@launch
            }

            val alreadyInDb = withContext(Dispatchers.IO) {
                val existingNotes = sourceDao.getByNotebookOnce(notebookId)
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
                onFeedback(alreadySavedMessage)
                return@launch
            }

            val reserved = synchronized(saveNoteLock) {
                sessionSavedNoteKeys.add(normalizedSignature)
            }
            if (!reserved) {
                onFeedback(alreadySavedMessage)
                return@launch
            }

            try {
                sourceRepository.addNoteSource(
                    notebookId = notebookId,
                    rawTitle = title,
                    rawBody = cleanedBody,
                )
                onFeedback(savedMessage)
            } catch (t: Throwable) {
                synchronized(saveNoteLock) {
                    sessionSavedNoteKeys.remove(normalizedSignature)
                }
                throw t
            }
        }
    }

    fun saveAnswerToCaseNotes(
        caseId: Long,
        assistant: ChatMessage.Assistant,
        savedMessage: String,
        alreadySavedMessage: String,
        onFeedback: (String) -> Unit,
    ) {
        if (assistant.kind == ChatAnswerKind.NO_MATCHES) return
        val rawBody = buildNoteBodyFromAnswer(assistant)
        val cleanedBody = NoteTextExtractor.cleanText(rawBody)
        if (cleanedBody.isBlank()) return

        val targetComparable = normalizeForComparison(cleanedBody)
        val normalizedSignature = "$caseId|$targetComparable"

        viewModelScope.launch {
            val alreadyInMemory = synchronized(saveNoteLock) {
                normalizedSignature in sessionSavedCaseNoteKeys
            }
            if (alreadyInMemory) {
                onFeedback(alreadySavedMessage)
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
                onFeedback(alreadySavedMessage)
                return@launch
            }

            val reserved = synchronized(saveNoteLock) {
                sessionSavedCaseNoteKeys.add(normalizedSignature)
            }
            if (!reserved) {
                onFeedback(alreadySavedMessage)
                return@launch
            }

            try {
                lpmsRepository.saveCaseNote(
                    noteId = 0L,
                    caseId = caseId,
                    text = cleanedBody,
                    pinned = false,
                )
                onFeedback(savedMessage)
            } catch (t: Throwable) {
                synchronized(saveNoteLock) {
                    sessionSavedCaseNoteKeys.remove(normalizedSignature)
                }
                throw t
            }
        }
    }

    private fun buildNoteBodyFromAnswer(assistant: ChatMessage.Assistant): String {
        val sb = StringBuilder()
        sb.append("Question: ").append(assistant.query.trim()).append("\n\n")
        val mainText = assistant.answerText.trim()
        if (mainText.isNotEmpty()) {
            sb.append(mainText)
        } else if (assistant.passages.isNotEmpty()) {
            assistant.passages.forEachIndexed { idx, p ->
                if (idx > 0) sb.append("\n\n")
                sb.append('[').append(p.number).append("] ").append(p.displayText)
            }
        }
        if (assistant.passages.isNotEmpty()) {
            sb.append("\n\nSources:\n")
            assistant.passages.forEach { p ->
                sb.append('[').append(p.number).append("] ").append(p.sourceTitle)
                if (p.pageNumber != null) {
                    sb.append(" (Page ").append(p.pageNumber).append(')')
                }
                sb.append('\n')
            }
        }
        return sb.toString().trim()
    }

    private fun normalizeForComparison(text: String): String {
        return text.replace(Regex("\\s+"), " ").trim()
    }

    private fun appendMessage(notebookId: Long, message: ChatMessage) {
        messagesByNotebook.update { current ->
            val existing = current[notebookId].orEmpty()
            current + (notebookId to (existing + message))
        }
    }

    private fun buildPassages(
        results: List<SearchResult>,
        query: String,
    ): List<ChatPassage> {
        val baseParsed = SearchEngine.parseQuery(query)
        val hasExpansions = results.firstOrNull()?.usedExpansions?.isNotEmpty() == true
        val highlightParsed = if (hasExpansions) {
            val expansionPhrases = LegalQueryExpander.expand(query).searchPhrases
            SearchEngine.buildExpansionHighlightParsed(baseParsed, expansionPhrases)
        } else {
            baseParsed
        }

        return results.mapIndexed { index, result ->
            val (displayText, ranges) = SearchEngine.buildHighlightedSnippet(
                chunkText = result.chunkText,
                parsed = highlightParsed,
                maxLength = PASSAGE_CARD_MAX_CHARS,
            )
            ChatPassage(
                number = index + 1,
                chunkId = result.chunkId,
                sourceId = result.sourceId,
                sourceTitle = result.sourceTitle,
                pageNumber = result.pageNumber,
                chunkText = result.chunkText,
                displayText = displayText.ifBlank { result.snippet },
                highlightRanges = ranges,
            )
        }
    }

    private fun arePassagesGarbled(passages: List<ChatPassage>): Boolean {
        if (passages.isEmpty()) return false
        var totalNonSpace = 0
        var replacementCount = 0
        val acc = TextQualityChecker.QualityAccumulator()
        for (passage in passages) {
            val text = passage.chunkText
            acc.addPage(text)
            for (ch in text) {
                if (ch.isWhitespace()) continue
                totalNonSpace++
                if (ch == '\uFFFD') replacementCount++
            }
        }
        if (replacementCount >= 5) return true
        if (totalNonSpace > 0 && (replacementCount.toFloat() / totalNonSpace.toFloat()) > 0.02f) {
            return true
        }
        return acc.isGarbled()
    }

    private fun buildCacheKey(
        sanitizedQuestion: String,
        modelName: String,
        maxTokens: Int,
        passages: List<ChatPassage>,
    ): String {
        val normalizedQ = sanitizedQuestion.trim().lowercase().replace(Regex("\\s+"), " ")
        val passageSig = passages.joinToString("|") { "${it.chunkId}:${it.chunkText.hashCode()}" }
        return "$modelName|$maxTokens|$normalizedQ|$passageSig"
    }

    private fun buildGeminiUserPrompt(
        sanitizedQuestion: String,
        previousMessages: List<ChatMessage>,
        passages: List<ChatPassage>,
        sanitizeHistory: Boolean,
    ): String {
        val sb = StringBuilder()

        // Include up to the last 2 Q&A pairs for concise conversational context.
        val recentPairs = extractRecentQaPairs(previousMessages, maxPairs = 2)
        if (recentPairs.isNotEmpty()) {
            sb.append("Recent conversation:\n")
            recentPairs.forEach { (prevQ, prevA) ->
                val cleanQ = QuestionSanitizer.sanitize(prevQ, enabled = sanitizeHistory)
                    .take(180)
                val cleanA = prevA.replace(Regex("\\s+"), " ").trim().take(240)
                sb.append("Q: ").append(cleanQ).append('\n')
                sb.append("A: ").append(cleanA).append('\n')
            }
            sb.append('\n')
        }

        sb.append("Passages:\n")
        for (passage in passages) {
            sb.append('[').append(passage.number).append("] ")
            sb.append(passage.sourceTitle)
            if (passage.pageNumber != null) {
                sb.append(" (Page ").append(passage.pageNumber).append(')')
            }
            sb.append('\n')
            sb.append(passage.chunkText.trim().take(MAX_PASSAGE_PROMPT_CHARS))
            sb.append("\n\n")
        }

        sb.append("Question: ").append(sanitizedQuestion)
        return sb.toString()
    }

    private fun extractRecentQaPairs(
        messages: List<ChatMessage>,
        maxPairs: Int,
    ): List<Pair<String, String>> {
        if (messages.isEmpty()) return emptyList()
        val pairs = mutableListOf<Pair<String, String>>()
        var i = 0
        while (i < messages.size - 1) {
            val current = messages[i]
            val next = messages[i + 1]
            if (current is ChatMessage.User &&
                next is ChatMessage.Assistant &&
                next.kind == ChatAnswerKind.GEMINI &&
                next.answerText.isNotBlank()
            ) {
                pairs.add(current.text to next.answerText)
                i += 2
            } else {
                i++
            }
        }
        return pairs.takeLast(maxPairs)
    }

    override fun onCleared() {
        super.onCleared()
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
    }

    companion object {
        private const val TOP_PASSAGES_LIMIT = 5
        private const val CACHE_CAPACITY = 30
        private const val PASSAGE_CARD_MAX_CHARS = 380
        private const val MAX_PASSAGE_PROMPT_CHARS = 1400

        private const val GARBLED_CHIP_MESSAGE =
            "Source text looks garbled, run OCR for better results"

        private const val SYSTEM_INSTRUCTION =
            "Answer only from the numbered passages. Reply in the same language as the question (Hindi, English or Hinglish). Cite every statement with [n]. If the passages do not contain the answer, say it is not found in the sources. Do not invent law, sections or case names. Keep the answer concise."

        fun factory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val db = LpmsDatabase.getInstance(appContext)
                    return ChatViewModel(
                        searchEngine = SearchEngine(db.chunkDao()),
                        geminiSettingsRepository = GeminiSettingsRepository.getInstance(appContext),
                        geminiService = GeminiService.getInstance(appContext),
                        usageCounter = UsageCounter.getInstance(appContext),
                        sourceRepository = SourceRepository(appContext, db),
                        sourceDao = db.sourceDao(),
                        chunkDao = db.chunkDao(),
                        caseResearchLinker = CaseResearchLinker.getInstance(appContext),
                        lpmsRepository = LpmsRepository(db, appContext),
                        caseNoteDao = db.caseNoteDao(),
                    ) as T
                }
            }
        }
    }
}
