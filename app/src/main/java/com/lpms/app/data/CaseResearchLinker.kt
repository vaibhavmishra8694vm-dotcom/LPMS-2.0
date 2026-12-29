package com.lpms.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private val Context.caseResearchLinksDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lpms_case_research_links",
)

data class CaseNotebookLink(
    val caseId: Long,
    val notebookId: Long,
    val sentDocumentIds: Set<Long> = emptySet(),
    val sentNoteIds: Set<Long> = emptySet(),
    val summarySourceId: Long? = null,
)

data class CaseNotebookStatus(
    val link: CaseNotebookLink? = null,
    val notebook: Notebook? = null,
    val documentSourceCount: Int = 0,
    val noteSourceCount: Int = 0,
    val processingCount: Int = 0,
    val activeOcrJob: OcrJobState? = null,
) {
    val isLinked: Boolean
        get() = link != null && notebook != null
}

data class CaseResearchSyncResult(
    val notebookId: Long,
    val notebookTitle: String,
    val addedDocumentCount: Int = 0,
    val addedNoteCount: Int = 0,
    val skippedDocumentTitles: List<String> = emptyList(),
    val summaryUpdated: Boolean = false,
    val errorMessage: String? = null,
)

data class SingleDocumentSendResult(
    val success: Boolean,
    val notebookId: Long? = null,
    val notebookTitle: String = "",
    val unsupportedTitle: String? = null,
    val errorMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class CaseResearchLinker(
    private val appContext: Context,
) {
    private val dataStore = appContext.caseResearchLinksDataStore
    private val database: LpmsDatabase
        get() = LpmsDatabase.getInstance(appContext)
    private val lpmsRepository: LpmsRepository
        get() = LpmsRepository.getInstance(appContext)
    private val notebookRepository: NotebookRepository
        get() = NotebookRepository.getInstance(appContext)
    private val sourceRepository: SourceRepository
        get() = SourceRepository.getInstance(appContext)

    private object Keys {
        val LINKS_JSON = stringPreferencesKey("case_notebook_links_json")
        val OFFLINE_NOTEBOOK_IDS = stringSetPreferencesKey("offline_notebook_ids")
        val PRIVACY_WARNED_NOTEBOOK_IDS = stringSetPreferencesKey("privacy_warned_notebook_ids")
    }

    private val preferencesFlow: Flow<Preferences> = dataStore.data.catch { err ->
        if (err is IOException) {
            emit(emptyPreferences())
        } else {
            throw err
        }
    }

    val allLinksFlow: Flow<Map<Long, CaseNotebookLink>> = preferencesFlow.map { prefs ->
        decodeLinks(prefs[Keys.LINKS_JSON].orEmpty())
    }

    val offlineNotebookIdsFlow: Flow<Set<Long>> = preferencesFlow.map { prefs ->
        prefs[Keys.OFFLINE_NOTEBOOK_IDS].orEmpty().mapNotNull { it.toLongOrNull() }.toSet()
    }

    val privacyWarnedNotebookIdsFlow: Flow<Set<Long>> = preferencesFlow.map { prefs ->
        prefs[Keys.PRIVACY_WARNED_NOTEBOOK_IDS].orEmpty().mapNotNull { it.toLongOrNull() }.toSet()
    }

    fun observeIsNotebookOffline(notebookId: Long): Flow<Boolean> {
        return offlineNotebookIdsFlow.map { notebookId in it }
    }

    suspend fun isNotebookOfflineOnce(notebookId: Long): Boolean {
        return notebookId in offlineNotebookIdsFlow.first()
    }

    suspend fun setNotebookOffline(notebookId: Long, offline: Boolean) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.OFFLINE_NOTEBOOK_IDS].orEmpty().toMutableSet()
            val key = notebookId.toString()
            if (offline) {
                current.add(key)
            } else {
                current.remove(key)
            }
            prefs[Keys.OFFLINE_NOTEBOOK_IDS] = current
        }
    }

    suspend fun markPrivacyWarningShown(notebookId: Long) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.PRIVACY_WARNED_NOTEBOOK_IDS].orEmpty().toMutableSet()
            current.add(notebookId.toString())
            prefs[Keys.PRIVACY_WARNED_NOTEBOOK_IDS] = current
        }
    }

    /**
     * Observes the linked notebook status for a case. If the linked notebook no longer exists in Room,
     * drops the stale link silently and returns an unlinked status.
     */
    fun observeCaseNotebookStatus(caseId: Long): Flow<CaseNotebookStatus> {
        return allLinksFlow
            .map { it[caseId] }
            .flatMapLatest { link ->
                if (link == null) {
                    flowOf(CaseNotebookStatus())
                } else {
                    combine(
                        database.notebookDao().observeById(link.notebookId),
                        database.sourceDao().observeByNotebook(link.notebookId),
                        OcrJobManager.jobsState,
                    ) { notebook, sources, ocrJobs ->
                        if (notebook == null) {
                            CaseNotebookStatus()
                        } else {
                            val docCount = sources.count { it.type != SourceType.NOTE }
                            val noteCount = sources.count { it.type == SourceType.NOTE }
                            val sourceIds = sources.map { it.id }.toSet()
                            val activeOcr = sourceIds
                                .mapNotNull { sid -> ocrJobs[sid] }
                                .firstOrNull { it.stage == OcrStage.RUNNING }
                                ?: sourceIds.firstNotNullOfOrNull { sid -> ocrJobs[sid] }
                            val processing = sources.count { it.status == SourceStatus.PROCESSING }
                            CaseNotebookStatus(
                                link = link,
                                notebook = notebook,
                                documentSourceCount = docCount,
                                noteSourceCount = noteCount,
                                processingCount = processing,
                                activeOcrJob = activeOcr,
                            )
                        }
                    }
                }
            }
    }

    /**
     * Observes the linked case for a notebook. If the linked case no longer exists in Room,
     * emits null without mutating persisted state during collection.
     */
    fun observeLinkedCaseForNotebook(notebookId: Long): Flow<CaseEntity?> {
        return allLinksFlow
            .map { map -> map.values.firstOrNull { it.notebookId == notebookId } }
            .flatMapLatest { link ->
                if (link == null) {
                    flowOf(null)
                } else {
                    database.caseDao().observeCaseById(link.caseId)
                }
            }
    }

    suspend fun getValidLinkForCase(caseId: Long): CaseNotebookLink? = withContext(Dispatchers.IO) {
        val links = allLinksFlow.first()
        val link = links[caseId] ?: return@withContext null
        val notebookExists = database.notebookDao().getById(link.notebookId) != null
        val caseExists = database.caseDao().getCaseById(caseId) != null
        if (!notebookExists || !caseExists) {
            dropLinkForCase(caseId)
            null
        } else {
            link
        }
    }

    suspend fun createOrSyncCaseNotebook(
        caseId: Long,
    ): CaseResearchSyncResult = withContext(Dispatchers.IO) {
        val detail = lpmsRepository.getCaseDetailOnce(caseId)
            ?: return@withContext CaseResearchSyncResult(
                notebookId = 0L,
                notebookTitle = "",
                errorMessage = "Case not found.",
            )

        var link = getValidLinkForCase(caseId)
        val notebookId: Long
        val notebookTitle: String

        if (link == null) {
            val generatedTitle = CaseSummaryBuilder.buildNotebookTitle(detail.caseEntity)
            notebookId = notebookRepository.createNotebook(generatedTitle)
            notebookTitle = generatedTitle
            link = CaseNotebookLink(
                caseId = caseId,
                notebookId = notebookId,
            )
            saveLink(link)
        } else {
            notebookId = link.notebookId
            notebookTitle = database.notebookDao().getById(notebookId)?.title
                ?: CaseSummaryBuilder.buildNotebookTitle(detail.caseEntity)
        }

        syncIntoNotebookInternal(detail = detail, existingLink = link, notebookTitle = notebookTitle)
    }

    suspend fun syncExistingCaseNotebook(
        caseId: Long,
    ): CaseResearchSyncResult = withContext(Dispatchers.IO) {
        val detail = lpmsRepository.getCaseDetailOnce(caseId)
            ?: return@withContext CaseResearchSyncResult(
                notebookId = 0L,
                notebookTitle = "",
                errorMessage = "Case not found.",
            )
        val link = getValidLinkForCase(caseId)
            ?: return@withContext createOrSyncCaseNotebook(caseId)
        val notebookTitle = database.notebookDao().getById(link.notebookId)?.title
            ?: CaseSummaryBuilder.buildNotebookTitle(detail.caseEntity)

        syncIntoNotebookInternal(detail = detail, existingLink = link, notebookTitle = notebookTitle)
    }

    private suspend fun syncIntoNotebookInternal(
        detail: CaseDetailData,
        existingLink: CaseNotebookLink,
        notebookTitle: String,
    ): CaseResearchSyncResult {
        val notebookId = existingLink.notebookId
        val sentDocIds = existingLink.sentDocumentIds.toMutableSet()
        val sentNoteIds = existingLink.sentNoteIds.toMutableSet()
        val skippedTitles = mutableListOf<String>()
        var addedDocs = 0
        var addedNotes = 0

        // 1. Replace/regenerate "Case summary" note source (never duplicate)
        val summaryText = CaseSummaryBuilder.buildCaseSummaryText(detail)
        val newSummarySourceId = sourceRepository.replaceOrAddNoteSource(
            notebookId = notebookId,
            existingSourceId = existingLink.summarySourceId,
            rawTitle = CaseSummaryBuilder.CASE_SUMMARY_TITLE,
            rawBody = summaryText,
        )
        mergeLinkUpdate(existingLink.caseId) { current ->
            current.copy(summarySourceId = newSummarySourceId)
        }

        // 2. Send unsent CaseDocuments (PDFs and Images only)
        for (doc in detail.documents) {
            if (doc.id in sentDocIds) continue
            val kind = classifyDocument(doc)
            if (kind == SupportedDocKind.UNSUPPORTED) {
                skippedTitles.add(doc.title.ifBlank { "Untitled document" })
                continue
            }
            if (!DocumentFileStore.isPathInsideCaseDocuments(appContext, doc.filePath)) {
                skippedTitles.add(doc.title.ifBlank { "Invalid file path" })
                continue
            }
            val file = File(doc.filePath)
            if (!file.exists()) {
                skippedTitles.add(doc.title.ifBlank { "Missing file" })
                continue
            }
            val sourceTitle = CaseSummaryBuilder.buildDocumentSourceTitle(doc)
            val result = when (kind) {
                SupportedDocKind.PDF -> sourceRepository.addLocalPdfSource(
                    notebookId = notebookId,
                    sourceFile = file,
                    customTitle = sourceTitle,
                )
                SupportedDocKind.IMAGE -> sourceRepository.addLocalImageSource(
                    notebookId = notebookId,
                    sourceFile = file,
                    customTitle = sourceTitle,
                    extension = resolveImageExtension(doc),
                )
                SupportedDocKind.UNSUPPORTED -> Result.failure(IllegalArgumentException("Unsupported"))
            }
            if (result.isSuccess) {
                sentDocIds.add(doc.id)
                addedDocs++
                mergeLinkUpdate(existingLink.caseId) { current ->
                    current.copy(sentDocumentIds = current.sentDocumentIds + doc.id)
                }
            } else {
                skippedTitles.add(doc.title.ifBlank { "Untitled document" })
            }
        }

        // 3. Send unsent pinned CaseNotes
        for (note in detail.notes) {
            if (!note.pinned || note.id in sentNoteIds || note.text.isBlank()) continue
            val noteTitle = CaseSummaryBuilder.buildPinnedNoteSourceTitle(note)
            sourceRepository.addNoteSource(
                notebookId = notebookId,
                rawTitle = noteTitle,
                rawBody = note.text,
            )
            sentNoteIds.add(note.id)
            addedNotes++
            mergeLinkUpdate(existingLink.caseId) { current ->
                current.copy(sentNoteIds = current.sentNoteIds + note.id)
            }
        }

        return CaseResearchSyncResult(
            notebookId = notebookId,
            notebookTitle = notebookTitle,
            addedDocumentCount = addedDocs,
            addedNoteCount = addedNotes,
            skippedDocumentTitles = skippedTitles,
            summaryUpdated = true,
        )
    }

    /**
     * Sends a single CaseDocument to an existing notebook, to the case's notebook (creating/linking
     * it if needed), or to a newly created notebook.
     */
    suspend fun sendSingleDocumentToNotebook(
        document: CaseDocument,
        targetNotebookId: Long?,
        createForCaseId: Long? = null,
        newNotebookTitle: String? = null,
    ): SingleDocumentSendResult = withContext(Dispatchers.IO) {
        val kind = classifyDocument(document)
        if (kind == SupportedDocKind.UNSUPPORTED) {
            return@withContext SingleDocumentSendResult(
                success = false,
                unsupportedTitle = document.title.ifBlank { "Document" },
            )
        }
        if (!DocumentFileStore.isPathInsideCaseDocuments(appContext, document.filePath)) {
            return@withContext SingleDocumentSendResult(
                success = false,
                errorMessage = "Document file path is outside app storage.",
            )
        }
        val file = File(document.filePath)
        if (!file.exists()) {
            return@withContext SingleDocumentSendResult(
                success = false,
                errorMessage = "Document file could not be found on device.",
            )
        }

        val resolvedNotebookId: Long
        val resolvedNotebookTitle: String

        when {
            createForCaseId != null -> {
                val existingLink = getValidLinkForCase(createForCaseId)
                if (existingLink != null) {
                    resolvedNotebookId = existingLink.notebookId
                    resolvedNotebookTitle = database.notebookDao().getById(resolvedNotebookId)?.title
                        ?: "Case Notebook"
                } else {
                    val detail = lpmsRepository.getCaseDetailOnce(createForCaseId)
                    val title = if (detail != null) {
                        CaseSummaryBuilder.buildNotebookTitle(detail.caseEntity)
                    } else {
                        "Case Research Notebook"
                    }
                    resolvedNotebookId = notebookRepository.createNotebook(title)
                    resolvedNotebookTitle = title
                    val summaryId = if (detail != null) {
                        sourceRepository.replaceOrAddNoteSource(
                            notebookId = resolvedNotebookId,
                            existingSourceId = null,
                            rawTitle = CaseSummaryBuilder.CASE_SUMMARY_TITLE,
                            rawBody = CaseSummaryBuilder.buildCaseSummaryText(detail),
                        )
                    } else {
                        null
                    }
                    saveLink(
                        CaseNotebookLink(
                            caseId = createForCaseId,
                            notebookId = resolvedNotebookId,
                            summarySourceId = summaryId,
                        ),
                    )
                }
            }

            !newNotebookTitle.isNullOrBlank() -> {
                val cleanTitle = newNotebookTitle.trim()
                resolvedNotebookId = notebookRepository.createNotebook(cleanTitle)
                resolvedNotebookTitle = cleanTitle
            }

            targetNotebookId != null -> {
                val nb = database.notebookDao().getById(targetNotebookId)
                    ?: return@withContext SingleDocumentSendResult(
                        success = false,
                        errorMessage = "Selected notebook no longer exists.",
                    )
                resolvedNotebookId = nb.id
                resolvedNotebookTitle = nb.title
            }

            else -> {
                return@withContext SingleDocumentSendResult(
                    success = false,
                    errorMessage = "No target notebook selected.",
                )
            }
        }

        val sourceTitle = CaseSummaryBuilder.buildDocumentSourceTitle(document)
        val result = when (kind) {
            SupportedDocKind.PDF -> sourceRepository.addLocalPdfSource(
                notebookId = resolvedNotebookId,
                sourceFile = file,
                customTitle = sourceTitle,
            )
            SupportedDocKind.IMAGE -> sourceRepository.addLocalImageSource(
                notebookId = resolvedNotebookId,
                sourceFile = file,
                customTitle = sourceTitle,
                extension = resolveImageExtension(document),
            )
            SupportedDocKind.UNSUPPORTED -> Result.failure(IllegalArgumentException("Unsupported"))
        }

        if (result.isFailure) {
            return@withContext SingleDocumentSendResult(
                success = false,
                errorMessage = result.exceptionOrNull()?.message ?: "Could not add document to notebook.",
            )
        }

        // If sent to this case's linked notebook, record document.id atomically so future sync won't duplicate it
        mergeLinkUpdate(document.caseId) { current ->
            if (current.notebookId == resolvedNotebookId) {
                current.copy(sentDocumentIds = current.sentDocumentIds + document.id)
            } else {
                current
            }
        }

        SingleDocumentSendResult(
            success = true,
            notebookId = resolvedNotebookId,
            notebookTitle = resolvedNotebookTitle,
        )
    }

    suspend fun clearAll() {
        dataStore.edit { it.clear() }
    }

    suspend fun onNotebookDeleted(notebookId: Long) {
        dataStore.edit { prefs ->
            val links = decodeLinks(prefs[Keys.LINKS_JSON].orEmpty()).toMutableMap()
            val toRemove = links.values.filter { it.notebookId == notebookId }.map { it.caseId }
            if (toRemove.isNotEmpty()) {
                toRemove.forEach { links.remove(it) }
                prefs[Keys.LINKS_JSON] = encodeLinks(links)
            }
            val key = notebookId.toString()
            prefs[Keys.OFFLINE_NOTEBOOK_IDS] = prefs[Keys.OFFLINE_NOTEBOOK_IDS].orEmpty() - key
            prefs[Keys.PRIVACY_WARNED_NOTEBOOK_IDS] =
                prefs[Keys.PRIVACY_WARNED_NOTEBOOK_IDS].orEmpty() - key
        }
    }

    suspend fun onCaseDeleted(caseId: Long, alsoDeleteNotebook: Boolean) {
        val links = allLinksFlow.first()
        val link = links[caseId]
        dropLinkForCase(caseId)
        if (alsoDeleteNotebook && link != null) {
            notebookRepository.deleteNotebook(link.notebookId)
        }
    }

    private suspend fun saveLink(link: CaseNotebookLink) {
        dataStore.edit { prefs ->
            val current = decodeLinks(prefs[Keys.LINKS_JSON].orEmpty()).toMutableMap()
            current[link.caseId] = link
            prefs[Keys.LINKS_JSON] = encodeLinks(current)
        }
    }

    private suspend fun mergeLinkUpdate(
        caseId: Long,
        transform: (CaseNotebookLink) -> CaseNotebookLink,
    ) {
        dataStore.edit { prefs ->
            val current = decodeLinks(prefs[Keys.LINKS_JSON].orEmpty()).toMutableMap()
            val existing = current[caseId] ?: return@edit
            current[caseId] = transform(existing)
            prefs[Keys.LINKS_JSON] = encodeLinks(current)
        }
    }

    private suspend fun dropLinkForCase(caseId: Long) {
        dataStore.edit { prefs ->
            val current = decodeLinks(prefs[Keys.LINKS_JSON].orEmpty()).toMutableMap()
            if (current.remove(caseId) != null) {
                prefs[Keys.LINKS_JSON] = encodeLinks(current)
            }
        }
    }

    private enum class SupportedDocKind {
        PDF,
        IMAGE,
        UNSUPPORTED,
    }

    private fun classifyDocument(document: CaseDocument): SupportedDocKind {
        val mime = document.mimeType.trim().lowercase()
        val ext = document.filePath.substringAfterLast('.', "").lowercase()
        return when {
            mime == "application/pdf" || ext == "pdf" -> SupportedDocKind.PDF
            mime.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp") -> SupportedDocKind.IMAGE
            else -> SupportedDocKind.UNSUPPORTED
        }
    }

    private fun resolveImageExtension(document: CaseDocument): String {
        val ext = document.filePath.substringAfterLast('.', "").lowercase()
        if (ext in setOf("jpg", "jpeg", "png", "webp")) return ext
        return when (document.mimeType.trim().lowercase()) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            else -> "jpg"
        }
    }

    private fun encodeLinks(links: Map<Long, CaseNotebookLink>): String {
        val root = JSONObject()
        for ((caseId, link) in links) {
            val obj = JSONObject().apply {
                put("caseId", link.caseId)
                put("notebookId", link.notebookId)
                put("sentDocIds", JSONArray(link.sentDocumentIds.toList()))
                put("sentNoteIds", JSONArray(link.sentNoteIds.toList()))
                if (link.summarySourceId != null) {
                    put("summarySourceId", link.summarySourceId)
                }
            }
            root.put(caseId.toString(), obj)
        }
        return root.toString()
    }

    private fun decodeLinks(rawJson: String): Map<Long, CaseNotebookLink> {
        if (rawJson.isBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(rawJson)
            val result = LinkedHashMap<Long, CaseNotebookLink>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val obj = root.optJSONObject(key) ?: continue
                val caseId = obj.optLong("caseId", key.toLongOrNull() ?: continue)
                val notebookId = obj.optLong("notebookId", 0L)
                if (caseId <= 0L || notebookId <= 0L) continue

                val docIds = HashSet<Long>()
                val docArr = obj.optJSONArray("sentDocIds")
                if (docArr != null) {
                    for (i in 0 until docArr.length()) {
                        val id = docArr.optLong(i, -1L)
                        if (id > 0L) docIds.add(id)
                    }
                }

                val noteIds = HashSet<Long>()
                val noteArr = obj.optJSONArray("sentNoteIds")
                if (noteArr != null) {
                    for (i in 0 until noteArr.length()) {
                        val id = noteArr.optLong(i, -1L)
                        if (id > 0L) noteIds.add(id)
                    }
                }

                val summaryId = if (obj.has("summarySourceId") && !obj.isNull("summarySourceId")) {
                    obj.optLong("summarySourceId", -1L).takeIf { it > 0L }
                } else {
                    null
                }

                result[caseId] = CaseNotebookLink(
                    caseId = caseId,
                    notebookId = notebookId,
                    sentDocumentIds = docIds,
                    sentNoteIds = noteIds,
                    summarySourceId = summaryId,
                )
            }
            result
        }.getOrElse { emptyMap() }
    }

    companion object {
        @Volatile
        private var instance: CaseResearchLinker? = null

        fun getInstance(context: Context): CaseResearchLinker {
            return instance ?: synchronized(this) {
                instance ?: CaseResearchLinker(context.applicationContext).also { instance = it }
            }
        }
    }
}
