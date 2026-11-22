package com.lpms.app.ui.cases

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lpms.app.data.CaseDetailData
import com.lpms.app.data.CaseListItem
import com.lpms.app.data.ClientEntity
import com.lpms.app.data.LpmsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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

class CaseViewModel(
    private val repository: LpmsRepository,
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

    fun deleteCase(caseId: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteCase(caseId)
            onDeleted()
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
                    return CaseViewModel(LpmsRepository.getInstance(appContext)) as T
                }
            }
        }
    }
}
