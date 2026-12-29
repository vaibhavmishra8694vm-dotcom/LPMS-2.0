package com.lpms.app.ui.clients

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lpms.app.data.ClientDetailData
import com.lpms.app.data.ClientWithStats
import com.lpms.app.data.LpmsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ClientViewModel(
    private val repository: LpmsRepository,
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val filteredClients: StateFlow<List<ClientWithStats>> = combine(
        repository.observeClientsWithStats(),
        _searchQuery,
    ) { clients, query ->
        val trimmed = query.trim().lowercase()
        if (trimmed.isEmpty()) {
            clients
        } else {
            clients.filter { item ->
                item.client.name.lowercase().contains(trimmed) ||
                    item.client.phone.lowercase().contains(trimmed) ||
                    item.client.fullPhone.lowercase().contains(trimmed) ||
                    item.client.alternatePhone.lowercase().contains(trimmed) ||
                    item.client.fullAlternatePhone.lowercase().contains(trimmed) ||
                    item.client.email.lowercase().contains(trimmed)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun observeClientDetail(clientId: Long): Flow<ClientDetailData?> {
        return repository.observeClientDetail(clientId)
    }

    fun saveClient(
        id: Long = 0,
        name: String,
        phone: String,
        phoneCountryCode: String = "+91",
        alternatePhone: String,
        alternatePhoneCountryCode: String = "+91",
        email: String,
        address: String,
        notes: String,
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.saveClient(
                id = id,
                name = name,
                phone = phone,
                phoneCountryCode = phoneCountryCode,
                alternatePhone = alternatePhone,
                alternatePhoneCountryCode = alternatePhoneCountryCode,
                email = email,
                address = address,
                notes = notes,
            )
        }
    }

    fun deleteClient(clientId: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteClient(clientId)
            onDeleted()
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ClientViewModel(LpmsRepository.getInstance(appContext)) as T
                }
            }
        }
    }
}
