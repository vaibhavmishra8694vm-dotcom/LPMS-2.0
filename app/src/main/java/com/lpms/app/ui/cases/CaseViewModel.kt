package com.lpms.app.ui.cases

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.lpms.app.data.CaseDetailData
import com.lpms.app.data.CaseDocument
import com.lpms.app.data.CaseDocumentType
import com.lpms.app.data.CaseListItem
import com.lpms.app.data.CaseNote
import com.lpms.app.data.CaseNotebookLink
import com.lpms.app.data.CaseNotebookStatus
import com.lpms.app.data.CaseResearchLinker
import com.lpms.app.data.ClientEntity
import com.lpms.app.data.DocumentFileStore
import com.lpms.app.data.LpmsRepository
import com.lpms.app.data.Notebook
import com.lpms.app.data.NotebookRepository
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val FILTER_ALL = "All"

enum class CaseSortOption {
    NAME_ASC,
    NAME_DESC,
    FILING_NEWEST,
    FILING_OLDEST,
    NEXT_HEARING_NEAREST,
    RECENTLY_UPDATED,
}

data class CaseFilesFilterState(
    val sortOption: CaseSortOption = CaseSortOption.RECENTLY_UPDATED,
    val selectedCaseTypes: Set<String> = emptySet(),
    val selectedCourt: String? = null,
    val selectedClientId: Long? = null,
) {
    val hasActiveFilters: Boolean
        get() = selectedCaseTypes.isNotEmpty() ||
            !selectedCourt.isNullOrBlank() ||
            selectedClientId != null

    val isDefault: Boolean
        get() = !hasActiveFilters && sortOption == CaseSortOption.RECENTLY_UPDATED
}

data class CaseFilesUiState(
    val currentCases: List<CaseListItem> = emptyList(),
    val disposedCases: List<CaseListItem> = emptyList(),
    val totalCaseCount: Int = 0,
) {
    val isEmpty: Boolean
        get() = currentCases.isEmpty() && disposedCases.isEmpty()
}

data class ResearchSnackbarEvent(
    val message: String,
    val openNotebookId: Long? = null,
)

class CaseViewModel(
    private val repository: LpmsRepository,
    private val caseResearchLinker: CaseResearchLinker,
    private val notebookRepository: NotebookRepository,
) : ViewModel() {

    init {
        viewModelScope.launch {
            repository.ensureFilingHearingsForExistingCases()
        }
    }

    private val allCaseItemsFlow: Flow<List<CaseListItem>> = repository.observeAllCaseListItems()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    // Preserved legacy filter state for CaseListScreen compatibility
    private val _statusFilter = MutableStateFlow(FILTER_ALL)
    val statusFilter: StateFlow<String> = _statusFilter.asStateFlow()

    private val _typeFilter = MutableStateFlow(FILTER_ALL)
    val typeFilter: StateFlow<String> = _typeFilter.asStateFlow()

    // Case Files tab search, sort, filter, and collapsible section states (persisted across tab switches)
    private val _caseFilesSearchQuery = MutableStateFlow("")
    val caseFilesSearchQuery: StateFlow<String> = _caseFilesSearchQuery.asStateFlow()

    private val _filterState = MutableStateFlow(CaseFilesFilterState())
    val filterState: StateFlow<CaseFilesFilterState> = _filterState.asStateFlow()

    private val _isCurrentExpanded = MutableStateFlow(true)
    val isCurrentExpanded: StateFlow<Boolean> = _isCurrentExpanded.asStateFlow()

    private val _isDisposedExpanded = MutableStateFlow(true)
    val isDisposedExpanded: StateFlow<Boolean> = _isDisposedExpanded.asStateFlow()

    private val _showDisposedInSearch = MutableStateFlow(true)
    val showDisposedInSearch: StateFlow<Boolean> = _showDisposedInSearch.asStateFlow()

    private val _isDocumentBusy = MutableStateFlow(false)
    val isDocumentBusy: StateFlow<Boolean> = _isDocumentBusy.asStateFlow()

    private val _documentEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val documentEvents: SharedFlow<String> = _documentEvents.asSharedFlow()

    private val _isResearchSyncing = MutableStateFlow(false)
    val isResearchSyncing: StateFlow<Boolean> = _isResearchSyncing.asStateFlow()

    private val _researchEvents = MutableSharedFlow<ResearchSnackbarEvent>(extraBufferCapacity = 8)
    val researchEvents: SharedFlow<ResearchSnackbarEvent> = _researchEvents.asSharedFlow()

    val allNotebooks: StateFlow<List<Notebook>> = notebookRepository.observeNotebooks()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val allCaseNotebookLinks: StateFlow<Map<Long, CaseNotebookLink>> = caseResearchLinker.allLinksFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyMap(),
        )

    val allCaseItems: StateFlow<List<CaseListItem>> = allCaseItemsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val allClients: StateFlow<List<ClientEntity>> = repository.observeAllClients()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val datesWithCases: StateFlow<Set<String>> = repository.observeDatesWithCases()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptySet(),
        )

    val availableCourts: StateFlow<List<String>> = allCaseItemsFlow
        .map { items ->
            items.mapNotNull { it.caseEntity.court.trim().takeIf { court -> court.isNotEmpty() } }
                .distinctBy { it.lowercase() }
                .sortedBy { it.lowercase() }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val caseFilesUiState: StateFlow<CaseFilesUiState> = combine(
        allCaseItemsFlow,
        _caseFilesSearchQuery,
        _filterState,
        _showDisposedInSearch,
    ) { items, query, filter, showDisposedInSearch ->
        val trimmed = query.trim().lowercase()
        val matched = items.filter { item ->
            val entity = item.caseEntity
            if (trimmed.isNotEmpty() && !showDisposedInSearch && entity.isDisposed) {
                return@filter false
            }
            val matchesQuery = trimmed.isEmpty() ||
                entity.caseNumber.lowercase().contains(trimmed) ||
                entity.displayParties.lowercase().contains(trimmed) ||
                entity.parties.lowercase().contains(trimmed) ||
                entity.court.lowercase().contains(trimmed) ||
                (item.clientName?.lowercase()?.contains(trimmed) == true)

            val matchesType = filter.selectedCaseTypes.isEmpty() ||
                entity.caseType in filter.selectedCaseTypes

            val matchesCourt = filter.selectedCourt.isNullOrBlank() ||
                entity.court.trim().equals(filter.selectedCourt.trim(), ignoreCase = true)

            val matchesClient = filter.selectedClientId == null ||
                entity.clientId == filter.selectedClientId

            matchesQuery && matchesType && matchesCourt && matchesClient
        }

        val sorted = sortCaseItems(matched, filter.sortOption)
        val (disposed, current) = sorted.partition { it.caseEntity.isDisposed }
        CaseFilesUiState(
            currentCases = current,
            disposedCases = disposed,
            totalCaseCount = items.size,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CaseFilesUiState(),
    )

    val filteredCases: StateFlow<List<CaseListItem>> = combine(
        allCaseItemsFlow,
        _searchQuery,
        _statusFilter,
        _typeFilter,
        _showDisposedInSearch,
    ) { items, query, status, type, showDisposedInSearch ->
        val trimmed = query.trim().lowercase()
        items.filter { item ->
            if (trimmed.isNotEmpty() && !showDisposedInSearch && status == FILTER_ALL && item.caseEntity.isDisposed) {
                return@filter false
            }
            val matchesStatus = status == FILTER_ALL || item.caseEntity.status == status
            val matchesType = type == FILTER_ALL || item.caseEntity.caseType == type
            val matchesQuery = trimmed.isEmpty() ||
                item.caseEntity.caseNumber.lowercase().contains(trimmed) ||
                item.caseEntity.displayParties.lowercase().contains(trimmed) ||
                item.caseEntity.parties.lowercase().contains(trimmed) ||
                item.caseEntity.court.lowercase().contains(trimmed) ||
                (item.clientName?.lowercase()?.contains(trimmed) == true)
            matchesStatus && matchesType && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    fun setShowDisposedInSearch(show: Boolean) {
        _showDisposedInSearch.value = show
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setCaseFilesSearchQuery(query: String) {
        _caseFilesSearchQuery.value = query
    }

    fun setStatusFilter(status: String) {
        _statusFilter.value = status
    }

    fun setTypeFilter(type: String) {
        _typeFilter.value = type
    }

    fun applyFilterState(newState: CaseFilesFilterState) {
        _filterState.value = newState
    }

    fun resetFilterState() {
        _filterState.value = CaseFilesFilterState()
    }

    fun toggleCurrentExpanded() {
        _isCurrentExpanded.value = !_isCurrentExpanded.value
    }

    fun toggleDisposedExpanded() {
        _isDisposedExpanded.value = !_isDisposedExpanded.value
    }

    fun observeCaseDetail(caseId: Long): Flow<CaseDetailData?> {
        return repository.observeCaseDetail(caseId)
    }

    fun observeCaseNotebookStatus(caseId: Long): Flow<CaseNotebookStatus> {
        return caseResearchLinker.observeCaseNotebookStatus(caseId)
    }

    suspend fun getCaseDetailOnce(caseId: Long): CaseDetailData? {
        return repository.getCaseDetailOnce(caseId)
    }

    fun saveCase(
        id: Long = 0,
        clientId: Long?,
        caseNumber: String,
        court: String,
        caseType: String,
        petitioner: String,
        respondent: String,
        ourSide: String,
        filingDate: String?,
        nextHearingDate: String? = null,
        currentStage: String,
        status: String,
        disposalDate: String?,
        notes: String,
        syncNextHearingDate: Boolean = true,
    ) {
        if (caseNumber.isBlank()) return
        viewModelScope.launch {
            repository.saveCase(
                id = id,
                clientId = clientId,
                caseNumber = caseNumber,
                court = court,
                caseType = caseType,
                petitioner = petitioner,
                respondent = respondent,
                ourSide = ourSide,
                filingDate = filingDate,
                nextHearingDate = nextHearingDate,
                currentStage = currentStage,
                status = status,
                disposalDate = disposalDate,
                notes = notes,
                syncNextHearingDate = syncNextHearingDate,
            )
        }
    }

    fun markCaseDisposed(caseId: Long) {
        viewModelScope.launch {
            repository.markCaseDisposed(caseId = caseId)
        }
    }

    fun reopenCase(caseId: Long) {
        viewModelScope.launch {
            repository.reopenCase(caseId = caseId)
        }
    }

    fun deleteCase(
        caseId: Long,
        alsoDeleteNotebook: Boolean = false,
        onDeleted: () -> Unit = {},
    ) {
        viewModelScope.launch {
            caseResearchLinker.onCaseDeleted(caseId = caseId, alsoDeleteNotebook = alsoDeleteNotebook)
            repository.deleteCase(caseId)
            onDeleted()
        }
    }

    fun createCaseResearchNotebook(
        context: Context,
        caseId: Long,
        onOpenNotebook: (Long) -> Unit,
    ) {
        if (_isResearchSyncing.value) return
        val appCtx = context.applicationContext
        viewModelScope.launch {
            _isResearchSyncing.value = true
            try {
                val result = caseResearchLinker.createOrSyncCaseNotebook(caseId)
                if (result.errorMessage != null) {
                    _researchEvents.tryEmit(ResearchSnackbarEvent(result.errorMessage))
                } else {
                    if (result.skippedDocumentTitles.isNotEmpty()) {
                        val skipped = result.skippedDocumentTitles.joinToString(", ")
                        _researchEvents.tryEmit(
                            ResearchSnackbarEvent(
                                appCtx.getString(R.string.case_research_skipped_files, skipped),
                            ),
                        )
                    }
                    if (result.notebookId > 0L) {
                        onOpenNotebook(result.notebookId)
                    }
                }
            } finally {
                _isResearchSyncing.value = false
            }
        }
    }

    fun syncCaseResearchNotebook(
        context: Context,
        caseId: Long,
    ) {
        if (_isResearchSyncing.value) return
        val appCtx = context.applicationContext
        viewModelScope.launch {
            _isResearchSyncing.value = true
            try {
                val result = caseResearchLinker.syncExistingCaseNotebook(caseId)
                if (result.errorMessage != null) {
                    _researchEvents.tryEmit(ResearchSnackbarEvent(result.errorMessage))
                } else {
                    val base = if (result.addedDocumentCount > 0 || result.addedNoteCount > 0) {
                        appCtx.getString(
                            R.string.case_research_synced_summary,
                            result.addedDocumentCount,
                            result.addedNoteCount,
                        )
                    } else {
                        appCtx.getString(R.string.case_research_summary_refreshed)
                    }
                    val fullMsg = if (result.skippedDocumentTitles.isNotEmpty()) {
                        val skipped = result.skippedDocumentTitles.joinToString(", ")
                        "$base · ${appCtx.getString(R.string.case_research_skipped_files, skipped)}"
                    } else {
                        base
                    }
                    _researchEvents.tryEmit(ResearchSnackbarEvent(fullMsg))
                }
            } finally {
                _isResearchSyncing.value = false
            }
        }
    }

    fun sendDocumentToResearch(
        context: Context,
        document: CaseDocument,
        targetNotebookId: Long? = null,
        createForCaseId: Long? = null,
        newNotebookTitle: String? = null,
    ) {
        val appCtx = context.applicationContext
        viewModelScope.launch {
            _isResearchSyncing.value = true
            try {
                val result = caseResearchLinker.sendSingleDocumentToNotebook(
                    document = document,
                    targetNotebookId = targetNotebookId,
                    createForCaseId = createForCaseId,
                    newNotebookTitle = newNotebookTitle,
                )
                when {
                    result.unsupportedTitle != null -> {
                        _researchEvents.tryEmit(
                            ResearchSnackbarEvent(
                                appCtx.getString(
                                    R.string.send_research_unsupported_error,
                                    result.unsupportedTitle,
                                ),
                            ),
                        )
                    }
                    result.success && result.notebookId != null -> {
                        _researchEvents.tryEmit(
                            ResearchSnackbarEvent(
                                message = appCtx.getString(
                                    R.string.send_research_added_snackbar,
                                    result.notebookTitle,
                                ),
                                openNotebookId = result.notebookId,
                            ),
                        )
                    }
                    else -> {
                        _researchEvents.tryEmit(
                            ResearchSnackbarEvent(
                                result.errorMessage ?: appCtx.getString(R.string.case_doc_import_failed),
                            ),
                        )
                    }
                }
            } finally {
                _isResearchSyncing.value = false
            }
        }
    }

    fun addHearing(
        caseId: Long,
        date: String,
        stage: String,
        proceedings: String,
        nextDate: String?,
    ) {
        viewModelScope.launch {
            repository.addHearingForCase(
                caseId = caseId,
                date = date,
                stage = stage,
                proceedings = proceedings,
                nextDate = nextDate,
            )
        }
    }

    // -------------------- CASE DOCUMENTS & NOTES --------------------

    fun addDocumentFromUri(
        context: Context,
        caseId: Long,
        uri: Uri,
        customTitle: String? = null,
        docType: String = CaseDocumentType.OTHER,
    ) {
        addDocumentsFromUris(
            context = context,
            caseId = caseId,
            uris = listOf(uri),
            baseTitle = customTitle,
            docType = docType,
        )
    }

    fun addDocumentsFromUris(
        context: Context,
        caseId: Long,
        uris: List<Uri>,
        baseTitle: String? = null,
        docType: String = CaseDocumentType.OTHER,
    ) {
        if (uris.isEmpty()) return
        val appCtx = context.applicationContext
        viewModelScope.launch {
            _isDocumentBusy.value = true
            var addedCount = 0
            var tooLargeCount = 0
            var failedCount = 0
            withContext(Dispatchers.IO) {
                uris.forEachIndexed { index, uri ->
                    try {
                        val stored = DocumentFileStore.copyUriToCaseDir(appCtx, caseId, uri)
                        val title = when {
                            !baseTitle.isNullOrBlank() && uris.size == 1 -> baseTitle.trim()
                            !baseTitle.isNullOrBlank() -> "${baseTitle.trim()} (${index + 1})"
                            else -> stored.displayName
                        }
                        repository.insertCaseDocument(
                            CaseDocument(
                                caseId = caseId,
                                title = title,
                                docType = docType,
                                filePath = stored.filePath,
                                mimeType = stored.mimeType,
                                sizeBytes = stored.sizeBytes,
                                pageCount = stored.pageCount,
                            )
                        )
                        addedCount++
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: DocumentFileStore.FileTooLargeException) {
                        tooLargeCount++
                    } catch (_: Throwable) {
                        failedCount++
                    }
                }
            }
            _isDocumentBusy.value = false
            when {
                tooLargeCount > 0 -> _documentEvents.tryEmit(appCtx.getString(R.string.case_doc_too_large_error))
                failedCount > 0 && addedCount == 0 -> _documentEvents.tryEmit(appCtx.getString(R.string.case_doc_import_failed))
                addedCount == 1 -> _documentEvents.tryEmit(appCtx.getString(R.string.case_doc_added_single))
                addedCount > 1 -> _documentEvents.tryEmit(appCtx.getString(R.string.case_doc_added_multiple, addedCount))
            }
        }
    }

    fun addCameraPhotoDocument(
        context: Context,
        caseId: Long,
        photoFile: File,
        title: String,
        docType: String,
    ) {
        val appCtx = context.applicationContext
        viewModelScope.launch {
            _isDocumentBusy.value = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val stored = DocumentFileStore.copyFileToCaseDir(
                        context = appCtx,
                        caseId = caseId,
                        sourceFile = photoFile,
                        suggestedTitle = title,
                        mimeType = "image/jpeg",
                        deleteSource = true,
                    )
                    repository.insertCaseDocument(
                        CaseDocument(
                            caseId = caseId,
                            title = title.trim().ifBlank { stored.displayName },
                            docType = docType,
                            filePath = stored.filePath,
                            mimeType = stored.mimeType,
                            sizeBytes = stored.sizeBytes,
                            pageCount = null,
                        )
                    )
                }
            }
            _isDocumentBusy.value = false
            result.onSuccess {
                _documentEvents.tryEmit(appCtx.getString(R.string.case_doc_added_single))
            }.onFailure { err ->
                photoFile.delete()
                val msg = if (err is DocumentFileStore.FileTooLargeException) {
                    appCtx.getString(R.string.case_doc_too_large_error)
                } else {
                    appCtx.getString(R.string.case_doc_import_failed)
                }
                _documentEvents.tryEmit(msg)
            }
        }
    }

    fun createScannedPdfDocument(
        context: Context,
        caseId: Long,
        imageFiles: List<File>,
        title: String,
        docType: String,
        onFinished: (Boolean) -> Unit,
    ) {
        val appCtx = context.applicationContext
        viewModelScope.launch {
            _isDocumentBusy.value = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val resolvedTitle = title.trim().ifBlank { "Scanned Document" }
                    val stored = DocumentFileStore.combineImagesToPdf(
                        context = appCtx,
                        caseId = caseId,
                        imageFiles = imageFiles,
                        title = resolvedTitle,
                    )
                    repository.insertCaseDocument(
                        CaseDocument(
                            caseId = caseId,
                            title = resolvedTitle,
                            docType = docType,
                            filePath = stored.filePath,
                            mimeType = stored.mimeType,
                            sizeBytes = stored.sizeBytes,
                            pageCount = stored.pageCount,
                        )
                    )
                    imageFiles.forEach { it.delete() }
                }
            }
            _isDocumentBusy.value = false
            result.onSuccess {
                _documentEvents.tryEmit(appCtx.getString(R.string.case_doc_scan_pdf_saved))
                onFinished(true)
            }.onFailure { err ->
                val msg = if (err is DocumentFileStore.FileTooLargeException) {
                    appCtx.getString(R.string.case_doc_too_large_error)
                } else {
                    appCtx.getString(R.string.case_doc_scan_pdf_failed)
                }
                _documentEvents.tryEmit(msg)
                onFinished(false)
            }
        }
    }

    fun renameDocument(document: CaseDocument, newTitle: String) {
        viewModelScope.launch {
            repository.renameCaseDocument(document.id, document.caseId, newTitle)
        }
    }

    fun updateDocumentType(document: CaseDocument, docType: String) {
        viewModelScope.launch {
            repository.updateCaseDocumentType(document.id, document.caseId, docType)
        }
    }

    fun updateDocumentNote(document: CaseDocument, note: String?) {
        viewModelScope.launch {
            repository.updateCaseDocumentNote(document.id, document.caseId, note)
        }
    }

    fun deleteDocument(document: CaseDocument) {
        viewModelScope.launch {
            repository.deleteCaseDocument(document)
        }
    }

    suspend fun saveCaseNoteAwait(
        noteId: Long,
        caseId: Long,
        text: String,
        pinned: Boolean,
    ): Long {
        val deferred = CompletableDeferred<Long>()
        viewModelScope.launch {
            val savedId = runCatching {
                repository.saveCaseNote(
                    noteId = noteId,
                    caseId = caseId,
                    text = text,
                    pinned = pinned,
                )
            }.getOrDefault(noteId)
            deferred.complete(savedId)
        }
        return deferred.await()
    }

    fun toggleCaseNotePinned(note: CaseNote) {
        viewModelScope.launch {
            repository.toggleCaseNotePinned(note.id, note.caseId, !note.pinned)
        }
    }

    fun deleteCaseNote(note: CaseNote) {
        viewModelScope.launch {
            repository.deleteCaseNote(note.id, note.caseId)
        }
    }

    fun quickCreateClient(
        name: String,
        phone: String,
        phoneCountryCode: String = "+91",
        alternatePhone: String,
        alternatePhoneCountryCode: String = "+91",
        email: String,
        address: String,
        notes: String,
        onCreated: (Long) -> Unit,
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val newId = repository.saveClient(
                name = name,
                phone = phone,
                phoneCountryCode = phoneCountryCode,
                alternatePhone = alternatePhone,
                alternatePhoneCountryCode = alternatePhoneCountryCode,
                email = email,
                address = address,
                notes = notes,
            )
            onCreated(newId)
        }
    }

    companion object {
        internal fun sortCaseItems(
            items: List<CaseListItem>,
            sortOption: CaseSortOption,
        ): List<CaseListItem> {
            fun nameKey(item: CaseListItem): String =
                item.caseEntity.displayParties
                    .ifBlank { item.caseEntity.caseNumber }
                    .trim()
                    .lowercase()

            return when (sortOption) {
                CaseSortOption.NAME_ASC -> items.sortedWith(
                    compareBy<CaseListItem> { nameKey(it) }
                        .thenBy { it.caseEntity.caseNumber.lowercase() }
                )

                CaseSortOption.NAME_DESC -> items.sortedWith(
                    compareByDescending<CaseListItem> { nameKey(it) }
                        .thenByDescending { it.caseEntity.caseNumber.lowercase() }
                )

                CaseSortOption.FILING_NEWEST -> items.sortedWith(
                    compareBy<CaseListItem> { it.caseEntity.filingDate.isNullOrBlank() }
                        .thenByDescending { it.caseEntity.filingDate.orEmpty() }
                        .thenByDescending { it.caseEntity.updatedAt }
                )

                CaseSortOption.FILING_OLDEST -> items.sortedWith(
                    compareBy<CaseListItem> { it.caseEntity.filingDate.isNullOrBlank() }
                        .thenBy { it.caseEntity.filingDate.orEmpty() }
                        .thenByDescending { it.caseEntity.updatedAt }
                )

                CaseSortOption.NEXT_HEARING_NEAREST -> items.sortedWith(
                    compareBy<CaseListItem> { it.nextHearingDate.isNullOrBlank() }
                        .thenBy { it.nextHearingDate.orEmpty() }
                        .thenByDescending { it.caseEntity.updatedAt }
                )

                CaseSortOption.RECENTLY_UPDATED -> items.sortedWith(
                    compareByDescending<CaseListItem> { maxOf(it.caseEntity.updatedAt, it.caseEntity.createdAt) }
                        .thenByDescending { it.caseEntity.id }
                )
            }
        }

        fun factory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return CaseViewModel(
                        repository = LpmsRepository.getInstance(appContext),
                        caseResearchLinker = CaseResearchLinker.getInstance(appContext),
                        notebookRepository = NotebookRepository.getInstance(appContext),
                    ) as T
                }
            }
        }
    }
}
