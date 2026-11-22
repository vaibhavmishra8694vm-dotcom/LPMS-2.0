package com.lpms.app.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lpms.app.data.AccentStyle
import com.lpms.app.data.BackupManager
import com.lpms.app.data.BackupSummary
import com.lpms.app.data.DiaryStartMode
import com.lpms.app.data.LpmsSettings
import com.lpms.app.data.SettingsRepository
import com.lpms.app.data.TextSizeOption
import com.lpms.app.data.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val repository: SettingsRepository,
) : ViewModel() {

    val settings: StateFlow<LpmsSettings> = repository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = LpmsSettings(),
        )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setAccentStyle(style: AccentStyle) {
        viewModelScope.launch { repository.setAccentStyle(style) }
    }

    fun setTextSize(size: TextSizeOption) {
        viewModelScope.launch { repository.setTextSize(size) }
    }

    fun setDiaryStartMode(mode: DiaryStartMode) {
        viewModelScope.launch { repository.setDiaryStartMode(mode) }
    }

    fun setLastViewedDiaryDate(isoDate: String) {
        viewModelScope.launch { repository.setLastViewedDiaryDate(isoDate) }
    }

    fun setDiaryShowWeekNumber(show: Boolean) {
        viewModelScope.launch { repository.setDiaryShowWeekNumber(show) }
    }

    fun setDiaryPageFlipAnimation(enabled: Boolean) {
        viewModelScope.launch { repository.setDiaryPageFlipAnimation(enabled) }
    }

    fun setDiaryPageFlipHaptic(enabled: Boolean) {
        viewModelScope.launch { repository.setDiaryPageFlipHaptic(enabled) }
    }

    fun setDefaultCourt(court: String) {
        viewModelScope.launch { repository.setDefaultCourt(court) }
    }

    fun setDefaultCaseType(caseType: String) {
        viewModelScope.launch { repository.setDefaultCaseType(caseType) }
    }

    fun setShowDisposedInSearch(show: Boolean) {
        viewModelScope.launch { repository.setShowDisposedInSearch(show) }
    }

    fun setHearingRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setHearingRemindersEnabled(enabled) }
    }

    fun setReminderDayBefore(enabled: Boolean) {
        viewModelScope.launch { repository.setReminderDayBefore(enabled) }
    }

    fun setReminderMorningOf(enabled: Boolean) {
        viewModelScope.launch { repository.setReminderMorningOf(enabled) }
    }

    fun setAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setAppLockEnabled(enabled) }
    }

    fun exportBackup(
        context: Context,
        onResult: (Result<Unit>) -> Unit,
    ) {
        viewModelScope.launch {
            val result = runCatching {
                val file = BackupManager.exportBackupToShareableFile(context)
                BackupManager.shareBackupFile(context, file)
            }
            onResult(result)
        }
    }

    fun importBackup(
        context: Context,
        uri: Uri,
        onResult: (Result<BackupSummary>) -> Unit,
    ) {
        viewModelScope.launch {
            val result = runCatching {
                BackupManager.importBackupFromUri(context, uri)
            }
            onResult(result)
        }
    }

    fun clearAllData(
        context: Context,
        onComplete: () -> Unit,
    ) {
        viewModelScope.launch {
            BackupManager.clearAllAppData(context)
            onComplete()
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SettingsViewModel(SettingsRepository.getInstance(appContext)) as T
                }
            }
        }
    }
}
