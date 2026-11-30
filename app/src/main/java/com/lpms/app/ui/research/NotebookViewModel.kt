package com.lpms.app.ui.research

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lpms.app.data.CaseEntity
import com.lpms.app.data.CaseResearchLinker
import com.lpms.app.data.GeminiSettings
import com.lpms.app.data.GeminiSettingsRepository
import com.lpms.app.data.Notebook
import com.lpms.app.data.NotebookRepository
import java.text.Collator
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class NotebookSortOrder {
    RECENT,
    TITLE_AZ,
    TITLE_ZA,
}

class NotebookViewModel(
    private val repository: NotebookRepository,
    private val caseResearchLinker: CaseResearchLinker,
    private val geminiSettingsRepository: GeminiSettingsRepository,
) : ViewModel() {

    val geminiSettings: StateFlow<GeminiSettings> = geminiSettingsRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = GeminiSettings(),
        )

    val privacyWarnedNotebookIds: StateFlow<Set<Long>> = caseResearchLinker.privacyWarnedNotebookIdsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptySet(),
        )

    private val _sortOrder = MutableStateFlow(NotebookSortOrder.RECENT)
    val sortOrder: StateFlow<NotebookSortOrder> = _sortOrder.asStateFlow()

    val notebooks: StateFlow<List<Notebook>> = combine(
        repository.observeNotebooks(),
        _sortOrder,
    ) { items, order ->
        val collator = Collator.getInstance(Locale.getDefault()).apply {
            strength = Collator.PRIMARY
        }
        when (order) {
            NotebookSortOrder.RECENT -> items.sortedWith(
                compareByDescending<Notebook> { it.updatedAt }
                    .thenByDescending { it.id },
            )
            NotebookSortOrder.TITLE_AZ -> items.sortedWith(
                Comparator<Notebook> { a, b -> collator.compare(a.title, b.title) }
                    .thenByDescending { it.updatedAt },
            )
            NotebookSortOrder.TITLE_ZA -> items.sortedWith(
                Comparator<Notebook> { a, b -> collator.compare(b.title, a.title) }
                    .thenByDescending { it.updatedAt },
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    fun setSortOrder(order: NotebookSortOrder) {
        _sortOrder.value = order
    }

    fun observeNotebook(notebookId: Long): Flow<Notebook?> {
        return repository.observeNotebook(notebookId)
    }

    fun observeLinkedCase(notebookId: Long): Flow<CaseEntity?> {
        return caseResearchLinker.observeLinkedCaseForNotebook(notebookId)
    }

    fun observeIsNotebookOffline(notebookId: Long): Flow<Boolean> {
        return caseResearchLinker.observeIsNotebookOffline(notebookId)
    }

    fun setNotebookOffline(notebookId: Long, offline: Boolean) {
        viewModelScope.launch {
            caseResearchLinker.setNotebookOffline(notebookId, offline)
        }
    }

    fun markPrivacyWarningShown(notebookId: Long) {
        viewModelScope.launch {
            caseResearchLinker.markPrivacyWarningShown(notebookId)
        }
    }

    fun createNotebook(title: String, onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val newId = repository.createNotebook(title)
            onCreated(newId)
        }
    }

    fun renameNotebook(notebookId: Long, newTitle: String) {
        viewModelScope.launch {
            repository.renameNotebook(notebookId, newTitle)
        }
    }

    fun updateEmoji(notebookId: Long, emoji: String) {
        viewModelScope.launch {
            repository.updateEmoji(notebookId, emoji)
        }
    }

    fun deleteNotebook(notebookId: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteNotebook(notebookId)
            onDeleted()
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return NotebookViewModel(
                        repository = NotebookRepository.getInstance(appContext),
                        caseResearchLinker = CaseResearchLinker.getInstance(appContext),
                        geminiSettingsRepository = GeminiSettingsRepository.getInstance(appContext),
                    ) as T
                }
            }
        }
    }
}
