package com.lpms.app.ui.research

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lpms.app.data.Chunk
import com.lpms.app.data.OcrJobState
import com.lpms.app.data.ProcessingProgress
import com.lpms.app.data.SearchResult
import com.lpms.app.data.Source
import com.lpms.app.data.SourceRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SourcesSearchUiState(
    val notebookId: Long = -1L,
    val query: String = "",
    val isSearching: Boolean = false,
    val results: List<SearchResult> = emptyList(),
)

class SourcesViewModel(
    private val repository: SourceRepository,
) : ViewModel() {

    val processingProgress: StateFlow<Map<Long, ProcessingProgress>> = repository.processingProgress
    val ocrJobsState: StateFlow<Map<Long, OcrJobState>> = repository.ocrJobsState

    private val _searchState = MutableStateFlow(SourcesSearchUiState())
    val searchState: StateFlow<SourcesSearchUiState> = _searchState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            repository.events.collect { msg ->
                _messages.tryEmit(msg)
            }
        }
    }

    fun observeSources(notebookId: Long): Flow<List<Source>> = repository.observeSources(notebookId)

    fun observeSource(sourceId: Long): Flow<Source?> = repository.observeSource(sourceId)

    fun observeChunks(sourceId: Long): Flow<List<Chunk>> = repository.observeChunks(sourceId)

    fun addPdfSources(notebookId: Long, uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val feedback = repository.addPdfSources(notebookId, uris)
            feedback.errorMessage?.let { msg ->
                _messages.tryEmit(msg)
            }
        }
    }

    fun addImageSources(notebookId: Long, uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val feedback = repository.addImageSources(notebookId, uris)
            feedback.errorMessage?.let { msg ->
                _messages.tryEmit(msg)
            }
        }
    }

    fun addNoteSource(notebookId: Long, title: String, body: String) {
        if (body.isBlank()) {
            _messages.tryEmit("Please enter some text for the note.")
            return
        }
        viewModelScope.launch {
            repository.addNoteSource(notebookId, title, body)
            refreshSearchIfActive(notebookId)
        }
    }

    fun addLinkSource(notebookId: Long, url: String) {
        viewModelScope.launch {
            val result = repository.addLinkSource(notebookId, url)
            result.exceptionOrNull()?.message?.let { msg ->
                _messages.tryEmit(msg)
            }
        }
    }

    fun addTextFileSource(notebookId: Long, uri: Uri) {
        viewModelScope.launch {
            val feedback = repository.addTextFileSource(notebookId, uri)
            feedback.errorMessage?.let { msg ->
                _messages.tryEmit(msg)
            }
        }
    }

    fun runOcr(sourceId: Long) {
        viewModelScope.launch {
            repository.runOcrForSource(sourceId)
        }
    }

    fun cancelOcr(sourceId: Long) {
        repository.cancelOcr(sourceId)
    }

    fun toggleSourceEnabled(sourceId: Long, enabled: Boolean, notebookId: Long) {
        viewModelScope.launch {
            repository.toggleSourceEnabled(sourceId, enabled)
            refreshSearchIfActive(notebookId)
        }
    }

    fun renameSource(sourceId: Long, newTitle: String, notebookId: Long) {
        viewModelScope.launch {
            repository.renameSource(sourceId, newTitle)
            refreshSearchIfActive(notebookId)
        }
    }

    fun deleteSource(sourceId: Long, notebookId: Long) {
        viewModelScope.launch {
            repository.deleteSource(sourceId)
            refreshSearchIfActive(notebookId)
        }
    }

    fun retrySource(sourceId: Long) {
        viewModelScope.launch {
            repository.retrySource(sourceId)
        }
    }

    fun updateSearchQuery(notebookId: Long, query: String) {
        searchJob?.cancel()
        if (query.isBlank()) {
            _searchState.value = SourcesSearchUiState(
                notebookId = notebookId,
                query = "",
                isSearching = false,
                results = emptyList(),
            )
            return
        }

        _searchState.value = _searchState.value.copy(
            notebookId = notebookId,
            query = query,
            isSearching = true,
        )
        searchJob = viewModelScope.launch {
            delay(180)
            val hits = repository.search(notebookId = notebookId, query = query, limit = 10)
            _searchState.value = SourcesSearchUiState(
                notebookId = notebookId,
                query = query,
                isSearching = false,
                results = hits,
            )
        }
    }

    fun clearSearch(notebookId: Long) {
        searchJob?.cancel()
        _searchState.value = SourcesSearchUiState(notebookId = notebookId)
    }

    fun refreshSearchIfActive(notebookId: Long) {
        val current = _searchState.value
        if (current.notebookId == notebookId && current.query.isNotBlank()) {
            updateSearchQuery(notebookId, current.query)
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SourcesViewModel(SourceRepository.getInstance(appContext)) as T
                }
            }
        }
    }
}
