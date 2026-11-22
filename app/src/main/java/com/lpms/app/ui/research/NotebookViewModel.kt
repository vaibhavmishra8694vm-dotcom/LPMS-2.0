package com.lpms.app.ui.research

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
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
) : ViewModel() {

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
                    return NotebookViewModel(NotebookRepository.getInstance(appContext)) as T
                }
            }
        }
    }
}
