package com.lpms.app.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lpms.app.data.AccentStyle
import com.lpms.app.data.AnswerLengthOption
import com.lpms.app.data.BackupManager
import com.lpms.app.data.BackupSummary
import com.lpms.app.data.DailyGeminiUsage
import com.lpms.app.data.DiaryStartMode
import com.lpms.app.data.GeminiError
import com.lpms.app.data.GeminiModelCatalog
import com.lpms.app.data.GeminiModelInfo
import com.lpms.app.data.GeminiModelListResult
import com.lpms.app.data.GeminiResult
import com.lpms.app.data.GeminiService
import com.lpms.app.data.GeminiSettings
import com.lpms.app.data.GeminiSettingsRepository
import com.lpms.app.data.HearingReminderScheduler
import com.lpms.app.data.LpmsSettings
import com.lpms.app.data.SettingsRepository
import com.lpms.app.data.TextSizeOption
import com.lpms.app.data.ThemeMode
import com.lpms.app.data.UsageCounter
import com.lpms.app.data.ZipBackupManager
import com.lpms.app.rust.LpmsRustCore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface GeminiConnectionTestState {
    data object Idle : GeminiConnectionTestState
    data object Testing : GeminiConnectionTestState
    data class Success(val totalTokens: Int) : GeminiConnectionTestState
    data class Error(val message: String) : GeminiConnectionTestState
}

data class GeminiModelPickerUiState(
    val models: List<GeminiModelInfo> = GeminiModelCatalog.fallbackModels,
    val isLoading: Boolean = false,
    val isCheckingModel: Boolean = false,
    val fallbackNote: String? = null,
    val selectionError: String? = null,
    val hasLoadedOnce: Boolean = false,
)

class SettingsViewModel(
    private val repository: SettingsRepository,
    private val geminiSettingsRepository: GeminiSettingsRepository,
    private val usageCounter: UsageCounter,
    private val geminiService: GeminiService,
) : ViewModel() {

    val settings: StateFlow<LpmsSettings> = repository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = LpmsSettings(),
        )

    val geminiSettings: StateFlow<GeminiSettings> = geminiSettingsRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = GeminiSettings(),
        )

    val dailyGeminiUsage: StateFlow<DailyGeminiUsage> = usageCounter.usageFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DailyGeminiUsage(),
        )

    private val _savedApiKey = MutableStateFlow("")
    val savedApiKey: StateFlow<String> = _savedApiKey.asStateFlow()

    private val _geminiTestState =
        MutableStateFlow<GeminiConnectionTestState>(GeminiConnectionTestState.Idle)
    val geminiTestState: StateFlow<GeminiConnectionTestState> = _geminiTestState.asStateFlow()

    private val _modelPickerState = MutableStateFlow(GeminiModelPickerUiState())
    val modelPickerState: StateFlow<GeminiModelPickerUiState> = _modelPickerState.asStateFlow()

    init {
        refreshGeminiState()
    }

    fun refreshGeminiState() {
        usageCounter.refreshDateIfNeeded()
        viewModelScope.launch {
            _savedApiKey.value = geminiSettingsRepository.getApiKey()
        }
    }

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

    fun setHearingRemindersEnabled(enabled: Boolean, context: Context? = null) {
        viewModelScope.launch {
            repository.setHearingRemindersEnabled(enabled)
            if (context != null) {
                HearingReminderScheduler.syncSchedules(
                    context.applicationContext,
                    settings.value.copy(hearingRemindersEnabled = enabled),
                )
            }
        }
    }

    fun setReminderDayBefore(enabled: Boolean, context: Context? = null) {
        viewModelScope.launch {
            repository.setReminderDayBefore(enabled)
            if (context != null) {
                HearingReminderScheduler.syncSchedules(
                    context.applicationContext,
                    settings.value.copy(reminderDayBefore = enabled),
                )
            }
        }
    }

    fun setReminderMorningOf(enabled: Boolean, context: Context? = null) {
        viewModelScope.launch {
            repository.setReminderMorningOf(enabled)
            if (context != null) {
                HearingReminderScheduler.syncSchedules(
                    context.applicationContext,
                    settings.value.copy(reminderMorningOf = enabled),
                )
            }
        }
    }

    fun setAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setAppLockEnabled(enabled) }
    }

    // --- AI (Gemini) Settings ---

    fun saveGeminiApiKey(
        rawKey: String,
        onResult: (Boolean) -> Unit,
    ) {
        viewModelScope.launch {
            val trimmed = rawKey.trim()
            val saved = geminiSettingsRepository.saveApiKey(trimmed)
            if (saved) {
                _savedApiKey.value = trimmed
                _modelPickerState.update { it.copy(hasLoadedOnce = false, selectionError = null) }
            }
            _geminiTestState.value = GeminiConnectionTestState.Idle
            onResult(saved)
        }
    }

    fun removeGeminiApiKey(onComplete: () -> Unit) {
        viewModelScope.launch {
            geminiSettingsRepository.removeApiKey()
            _savedApiKey.value = ""
            _geminiTestState.value = GeminiConnectionTestState.Idle
            _modelPickerState.update {
                it.copy(
                    models = GeminiModelCatalog.fallbackModels,
                    fallbackNote = null,
                    selectionError = null,
                    hasLoadedOnce = false,
                )
            }
            onComplete()
        }
    }

    fun clearModelSelectionError() {
        _modelPickerState.update { it.copy(selectionError = null) }
    }

    fun loadGeminiModels(forceRefresh: Boolean = false) {
        val current = _modelPickerState.value
        if (current.isLoading) return
        if (!forceRefresh && current.hasLoadedOnce && current.fallbackNote == null) return

        viewModelScope.launch {
            _modelPickerState.update { it.copy(isLoading = true, selectionError = null) }
            when (val result = geminiService.fetchAvailableModels()) {
                is GeminiModelListResult.Live -> {
                    _modelPickerState.update {
                        it.copy(
                            models = result.models,
                            isLoading = false,
                            fallbackNote = null,
                            hasLoadedOnce = true,
                        )
                    }
                    // Default to newest Flash-Lite in the live list if user hasn't picked one yet
                    val snapshot = geminiSettingsRepository.getSettingsSnapshot()
                    if (!snapshot.hasExplicitModel) {
                        val newestFlashLite = GeminiModelCatalog.newestFlashLite(result.models)?.id
                        if (!newestFlashLite.isNullOrBlank()) {
                            geminiSettingsRepository.setModelName(newestFlashLite)
                        }
                    }
                }
                is GeminiModelListResult.Fallback -> {
                    _modelPickerState.update {
                        it.copy(
                            models = result.models,
                            isLoading = false,
                            fallbackNote = result.note,
                            hasLoadedOnce = true,
                        )
                    }
                }
            }
        }
    }

    fun selectGeminiModel(
        rawModelId: String,
        onAccepted: () -> Unit,
    ) {
        if (_modelPickerState.value.isCheckingModel) return
        val cleaned = rawModelId.trim().removePrefix("models/").trim()
        if (cleaned.isEmpty()) return

        if (!SAFE_CUSTOM_MODEL_REGEX.matches(cleaned)) {
            _modelPickerState.update {
                it.copy(selectionError = GeminiModelCatalog.UNAVAILABLE_MODEL_MESSAGE)
            }
            return
        }

        viewModelScope.launch {
            _modelPickerState.update { it.copy(selectionError = null) }
            val snapshot = geminiSettingsRepository.getSettingsSnapshot()

            if (snapshot.hasApiKey && snapshot.privacyConsentGiven) {
                _modelPickerState.update { it.copy(isCheckingModel = true) }
                when (val check = geminiService.testConnection(modelOverride = cleaned)) {
                    is GeminiResult.Success -> {
                        geminiSettingsRepository.setModelName(cleaned)
                        _geminiTestState.value = GeminiConnectionTestState.Success(
                            totalTokens = check.response.usage.totalTokens,
                        )
                        _modelPickerState.update {
                            it.copy(isCheckingModel = false, selectionError = null)
                        }
                        onAccepted()
                    }
                    is GeminiResult.Failure -> {
                        if (check.error is GeminiError.InvalidModel) {
                            // Keep the old model untouched and tell the user to pick another
                            _modelPickerState.update {
                                it.copy(
                                    isCheckingModel = false,
                                    selectionError = GeminiModelCatalog.UNAVAILABLE_MODEL_MESSAGE,
                                )
                            }
                        } else {
                            // Network/rate-limit/key error — save chosen model anyway
                            geminiSettingsRepository.setModelName(cleaned)
                            _geminiTestState.value = GeminiConnectionTestState.Idle
                            _modelPickerState.update {
                                it.copy(isCheckingModel = false, selectionError = null)
                            }
                            onAccepted()
                        }
                    }
                }
            } else {
                geminiSettingsRepository.setModelName(cleaned)
                _geminiTestState.value = GeminiConnectionTestState.Idle
                onAccepted()
            }
        }
    }

    fun setGeminiMaxAnswerLength(option: AnswerLengthOption) {
        viewModelScope.launch {
            geminiSettingsRepository.setMaxAnswerLength(option)
        }
    }

    fun setUseGeminiForAnswers(enabled: Boolean) {
        viewModelScope.launch {
            geminiSettingsRepository.setUseGeminiForAnswers(enabled)
        }
    }

    fun acceptGeminiPrivacyConsent(
        enableGemini: Boolean,
        runConnectionTest: Boolean = false,
    ) {
        viewModelScope.launch {
            geminiSettingsRepository.setPrivacyConsentGiven(true)
            if (enableGemini) {
                geminiSettingsRepository.setUseGeminiForAnswers(true)
            }
            if (runConnectionTest) {
                executeConnectionTest()
            }
        }
    }

    fun setGeminiSanitizeQuestions(enabled: Boolean) {
        viewModelScope.launch {
            geminiSettingsRepository.setSanitizeQuestions(enabled)
        }
    }

    fun testGeminiConnection() {
        if (_geminiTestState.value is GeminiConnectionTestState.Testing) return
        viewModelScope.launch {
            executeConnectionTest()
        }
    }

    private suspend fun executeConnectionTest() {
        _geminiTestState.value = GeminiConnectionTestState.Testing
        when (val result = geminiService.testConnection()) {
            is GeminiResult.Success -> {
                _geminiTestState.value = GeminiConnectionTestState.Success(
                    totalTokens = result.response.usage.totalTokens,
                )
            }
            is GeminiResult.Failure -> {
                _geminiTestState.value = GeminiConnectionTestState.Error(
                    message = result.error.userMessage,
                )
            }
        }
    }

    fun resetGeminiUsageCounter() {
        viewModelScope.launch {
            usageCounter.reset()
        }
    }

    // --- Backup & Data ---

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

    fun exportFullZipBackup(
        context: Context,
        passphrase: String,
        onResult: (Result<String>) -> Unit,
    ) {
        viewModelScope.launch {
            val result = runCatching {
                val file = ZipBackupManager.exportFullBackup(context, passphrase)
                ZipBackupManager.shareBackupFile(context, file)
                file.name
            }
            onResult(result)
        }
    }

    fun importFullZipBackup(
        context: Context,
        uri: Uri,
        passphrase: String,
        onResult: (Result<BackupSummary>) -> Unit,
    ) {
        viewModelScope.launch {
            val result = runCatching {
                ZipBackupManager.importFullBackup(context, uri, passphrase)
            }
            onResult(result)
        }
    }

    suspend fun isEncryptedBackupUri(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val header = ByteArray(16)
            val count = context.contentResolver.openInputStream(uri)?.use { it.read(header) } ?: 0
            if (count >= 8) {
                LpmsRustCore.isEncryptedBackup(header.copyOf(count))
            } else {
                false
            }
        }.getOrDefault(false)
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
        private val SAFE_CUSTOM_MODEL_REGEX = Regex("^[a-zA-Z0-9._-]+$")

        fun factory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SettingsViewModel(
                        repository = SettingsRepository.getInstance(appContext),
                        geminiSettingsRepository = GeminiSettingsRepository.getInstance(appContext),
                        usageCounter = UsageCounter.getInstance(appContext),
                        geminiService = GeminiService.getInstance(appContext),
                    ) as T
                }
            }
        }
    }
}
