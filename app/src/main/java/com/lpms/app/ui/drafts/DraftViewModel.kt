package com.lpms.app.ui.drafts

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lpms.app.data.AdvocateProfileEntity
import com.lpms.app.data.CaseListItem
import com.lpms.app.data.DiaryDate
import com.lpms.app.data.Draft
import com.lpms.app.data.DraftFilterCategory
import com.lpms.app.data.DraftListItem
import com.lpms.app.data.DraftTemplates
import com.lpms.app.data.LpmsRepository
import com.lpms.app.data.PlaceholderFiller
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DraftViewModel(
    private val repository: LpmsRepository,
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow(DraftFilterCategory.ALL)
    val selectedCategory: StateFlow<DraftFilterCategory> = _selectedCategory.asStateFlow()

    private val _linkedCaseFilterId = MutableStateFlow<Long?>(null)
    val linkedCaseFilterId: StateFlow<Long?> = _linkedCaseFilterId.asStateFlow()

    val allDraftItems: StateFlow<List<DraftListItem>> = repository.observeAllDraftItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allDrafts: StateFlow<List<Draft>> = repository.observeAllDrafts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allCases: StateFlow<List<CaseListItem>> = repository.observeAllCaseListItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val profile: StateFlow<AdvocateProfileEntity?> = repository.observeProfile()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val filteredDrafts: StateFlow<List<DraftListItem>> = combine(
        allDraftItems,
        _searchQuery,
        _selectedCategory,
        _linkedCaseFilterId,
    ) { items, query, category, caseFilterId ->
        val q = query.trim().lowercase()
        items.filter { item ->
            val draft = item.draft
            val matchesCategory = category.matches(draft.templateType)
            val matchesCase = caseFilterId == null || draft.caseId == caseFilterId
            val matchesQuery = q.isEmpty() ||
                draft.title.lowercase().contains(q) ||
                draft.body.lowercase().contains(q)
            matchesCategory && matchesCase && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setCategory(category: DraftFilterCategory) {
        _selectedCategory.value = category
    }

    fun setLinkedCaseFilter(caseId: Long?) {
        _linkedCaseFilterId.value = caseId
    }

    fun resetFilters() {
        _searchQuery.value = ""
        _selectedCategory.value = DraftFilterCategory.ALL
        _linkedCaseFilterId.value = null
    }

    fun observeDraft(draftId: Long): Flow<Draft?> = repository.observeDraftById(draftId)

    suspend fun createDraftFromTemplate(
        templateType: String,
        customTitle: String,
        caseId: Long?,
    ): Long {
        val spec = DraftTemplates.specFor(templateType)
        val caseDetail = caseId?.let { repository.getCaseDetailOnce(it) }
        val advProfile = repository.getProfileOnce()

        val filledBody = PlaceholderFiller.fill(
            templateText = spec.skeleton,
            caseEntity = caseDetail?.caseEntity,
            client = caseDetail?.client,
            profile = advProfile,
            dateText = DiaryDate.formatFullDate(DiaryDate.today()),
        )

        val defaultTitle = buildString {
            append(spec.defaultTitle)
            val caseNo = caseDetail?.caseEntity?.caseNumber?.trim().orEmpty()
            if (caseNo.isNotEmpty()) {
                append(" – ")
                append(caseNo)
            }
        }
        val finalTitle = customTitle.trim().ifEmpty { defaultTitle }

        return repository.createDraft(
            title = finalTitle,
            body = filledBody,
            templateType = templateType,
            caseId = caseId,
            useLetterhead = false,
        )
    }

    fun saveDraftContent(draftId: Long, title: String, body: String) {
        viewModelScope.launch {
            repository.updateDraftContent(draftId = draftId, title = title, body = body)
        }
    }

    suspend fun saveDraftContentNow(draftId: Long, title: String, body: String) {
        repository.updateDraftContent(draftId = draftId, title = title, body = body)
    }

    fun renameDraft(draftId: Long, newTitle: String) {
        viewModelScope.launch {
            repository.renameDraft(draftId = draftId, newTitle = newTitle)
        }
    }

    fun duplicateDraft(draftId: Long, onDuplicated: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val newId = repository.duplicateDraft(draftId)
            if (newId != null) {
                onDuplicated(newId)
            }
        }
    }

    fun updateDraftCaseLink(draftId: Long, caseId: Long?) {
        viewModelScope.launch {
            repository.updateDraftCaseLink(draftId = draftId, caseId = caseId)
        }
    }

    fun updateUseLetterhead(draftId: Long, useLetterhead: Boolean) {
        viewModelScope.launch {
            repository.updateDraftUseLetterhead(draftId = draftId, useLetterhead = useLetterhead)
        }
    }

    fun deleteDraft(draftId: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteDraft(draftId)
            onDeleted()
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory {
            val repository = LpmsRepository.getInstance(context)
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return DraftViewModel(repository) as T
                }
            }
        }
    }
}
