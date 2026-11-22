package com.lpms.app.ui.diary

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lpms.app.data.CaseDetailData
import com.lpms.app.data.CaseEntity
import com.lpms.app.data.ClientEntity
import com.lpms.app.data.DiaryEntry
import com.lpms.app.data.LpmsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DiaryViewModel(
    private val repository: LpmsRepository,
) : ViewModel() {

    private val instanceDates = mutableMapOf<Long, String>()

    fun getDateForInstance(instanceId: Long): String? = instanceDates[instanceId]

    fun saveDateForInstance(instanceId: Long, isoDate: String) {
        instanceDates[instanceId] = isoDate
    }

    val datesWithCases: StateFlow<Set<String>> = repository.observeDatesWithCases()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptySet(),
        )

    val allCases: StateFlow<List<CaseEntity>> = repository.observeAllCases()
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

    fun observeEntriesForDate(date: String): Flow<List<DiaryEntry>> {
        return repository.observeEntriesForDate(date)
    }

    suspend fun getCaseDetailOnce(caseId: Long): CaseDetailData? {
        return repository.getCaseDetailOnce(caseId)
    }

    fun saveCase(
        id: Long,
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

    fun upsertRowText(
        date: String,
        rowIndex: Int,
        caseNumber: String,
        court: String,
        parties: String,
        positionStage: String,
    ) {
        viewModelScope.launch {
            repository.upsertRowText(
                date = date,
                rowIndex = rowIndex,
                caseNumber = caseNumber,
                court = court,
                parties = parties,
                positionStage = positionStage,
            )
        }
    }

    fun linkRowToExistingCase(
        date: String,
        rowIndex: Int,
        existingCaseId: Long,
    ) {
        viewModelScope.launch {
            repository.linkDiaryRowToExistingCase(
                date = date,
                rowIndex = rowIndex,
                existingCaseId = existingCaseId,
            )
        }
    }

    fun upsertRowPreviousDate(
        date: String,
        rowIndex: Int,
        previousDate: String?,
    ) {
        viewModelScope.launch {
            repository.upsertRowPreviousDate(
                date = date,
                rowIndex = rowIndex,
                previousDate = previousDate,
            )
        }
    }

    fun upsertRowNextDate(
        date: String,
        rowIndex: Int,
        nextDate: String?,
    ) {
        viewModelScope.launch {
            repository.upsertRowNextDate(
                date = date,
                rowIndex = rowIndex,
                nextDate = nextDate,
            )
        }
    }

    fun markCaseDisposed(caseId: Long, currentHearingId: Long, currentDate: String) {
        viewModelScope.launch {
            repository.markCaseDisposed(
                caseId = caseId,
                currentHearingId = currentHearingId,
                currentDate = currentDate,
            )
        }
    }

    fun reopenCase(caseId: Long) {
        viewModelScope.launch {
            repository.reopenCase(caseId)
        }
    }

    fun deleteHearing(hearingId: Long) {
        viewModelScope.launch {
            repository.deleteHearing(hearingId)
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return DiaryViewModel(LpmsRepository.getInstance(appContext)) as T
                }
            }
        }
    }
}
