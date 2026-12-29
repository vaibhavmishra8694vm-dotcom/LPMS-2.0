package com.lpms.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.CardCornerShape
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.PillShape
import com.lpms.app.data.AccentStyle
import com.lpms.app.data.AnswerLengthOption
import com.lpms.app.data.CaseType
import com.lpms.app.data.DiaryStartMode
import com.lpms.app.data.TextSizeOption
import com.lpms.app.data.ThemeMode
import com.lpms.app.ui.components.lpmsTonalTextFieldColors
import com.lpms.app.ui.settings.GeminiModelPickerSheet
import com.lpms.app.ui.settings.GeminiPrivacyConsentDialog
import com.lpms.app.ui.settings.GeminiSettingsSection
import com.lpms.app.ui.settings.SettingsViewModel
import com.lpms.app.util.AppLockHelper
import kotlinx.coroutines.launch

private enum class SettingsDialog {
    THEME,
    ACCENT_STYLE,
    TEXT_SIZE,
    DIARY_START,
    DEFAULT_COURT,
    DEFAULT_CASE_TYPE,
    GEMINI_MAX_LENGTH,
    GEMINI_CONSENT_ENABLE,
    GEMINI_CONSENT_TEST,
    EXPORT_ZIP_BACKUP,
    CLEAR_STEP_1,
    CLEAR_STEP_2,
    TERMS,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settingsViewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    isDrawerOpen: Boolean = false,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = !isDrawerOpen, onBack = onNavigateBack)

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val moduleColors = AppTheme.moduleColors
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
    val geminiSettings by settingsViewModel.geminiSettings.collectAsStateWithLifecycle()
    val savedApiKey by settingsViewModel.savedApiKey.collectAsStateWithLifecycle()
    val dailyGeminiUsage by settingsViewModel.dailyGeminiUsage.collectAsStateWithLifecycle()
    val geminiTestState by settingsViewModel.geminiTestState.collectAsStateWithLifecycle()
    val modelPickerState by settingsViewModel.modelPickerState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        settingsViewModel.refreshGeminiState()
    }

    var activeDialog by remember { mutableStateOf<SettingsDialog?>(null) }
    var showModelPickerSheet by remember { mutableStateOf(false) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var pendingZipImportUri by remember { mutableStateOf<Uri?>(null) }
    var pendingZipIsEncrypted by remember { mutableStateOf(false) }

    val appVersion = remember(context) {
        runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            info.versionName ?: "1.0"
        }.getOrDefault("1.0")
    }

    val importFailedMsg = stringResource(R.string.settings_backup_import_failed)
    val exportFailedMsg = stringResource(R.string.settings_backup_export_failed)
    val clearedMsg = stringResource(R.string.settings_clear_data_done)
    val noDeviceLockMsg = stringResource(R.string.settings_app_lock_unavailable)
    val apiKeySavedMsg = stringResource(R.string.settings_gemini_key_saved_msg)
    val apiKeySaveFailedMsg = stringResource(R.string.settings_gemini_key_save_failed_msg)
    val apiKeyRemovedMsg = stringResource(R.string.settings_gemini_key_removed_msg)

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            settingsViewModel.setHearingRemindersEnabled(true, context)
        } else {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Notification permission is required for hearing reminders.")
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            pendingImportUri = uri
        }
    }

    val zipImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                pendingZipIsEncrypted = settingsViewModel.isEncryptedBackupUri(context, uri)
                pendingZipImportUri = uri
            }
        }
    }

    var autoBackupConfig by remember(context) {
        mutableStateOf(com.lpms.app.data.AutoBackupScheduler.loadConfig(context))
    }
    val autoBackupFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            val uriStr = uri.toString()
            com.lpms.app.data.AutoBackupScheduler.saveAndSchedule(
                context = context,
                enabled = true,
                treeUri = uriStr,
                intervalDays = 7,
            )
            autoBackupConfig = com.lpms.app.data.AutoBackupScheduler.loadConfig(context)
            coroutineScope.launch {
                val res = com.lpms.app.data.AutoBackupScheduler.runBackupToSafFolder(context, uriStr)
                res.onSuccess { name ->
                    autoBackupConfig = com.lpms.app.data.AutoBackupScheduler.loadConfig(context)
                    snackbarHostState.showSnackbar("Auto-backup enabled & saved: $name")
                }.onFailure { err ->
                    snackbarHostState.showSnackbar(err.message ?: "Folder saved; initial backup failed.")
                }
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.nav_settings),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_navigate_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .testTag("settings_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                // 1. APPEARANCE
                item(key = "section_appearance") {
                    SettingsSectionGroup(
                        title = stringResource(R.string.settings_section_appearance),
                    ) {
                        SettingsChoiceRow(
                            icon = Icons.Rounded.Contrast,
                            iconTint = moduleColors.homeNav.content,
                            iconBg = moduleColors.homeNav.container,
                            title = stringResource(R.string.settings_theme_label),
                            subtitle = settings.themeMode.label,
                            onClick = { activeDialog = SettingsDialog.THEME },
                            testTag = "settings_theme_row",
                        )
                        SettingsGroupDivider()
                        SettingsChoiceRow(
                            icon = Icons.Rounded.Palette,
                            iconTint = moduleColors.clients.content,
                            iconBg = moduleColors.clients.container,
                            title = stringResource(R.string.settings_accent_style_label),
                            subtitle = settings.accentStyle.label,
                            onClick = { activeDialog = SettingsDialog.ACCENT_STYLE },
                            testTag = "settings_accent_row",
                        )
                        SettingsGroupDivider()
                        SettingsChoiceRow(
                            icon = Icons.Rounded.FormatSize,
                            iconTint = moduleColors.caseList.content,
                            iconBg = moduleColors.caseList.container,
                            title = stringResource(R.string.settings_text_size_label),
                            subtitle = settings.textSize.label,
                            onClick = { activeDialog = SettingsDialog.TEXT_SIZE },
                            testTag = "settings_text_size_row",
                        )
                    }
                }

                // 2. DIARY
                item(key = "section_diary") {
                    SettingsSectionGroup(
                        title = stringResource(R.string.settings_section_diary),
                    ) {
                        SettingsChoiceRow(
                            icon = Icons.Rounded.CalendarMonth,
                            iconTint = moduleColors.diary.content,
                            iconBg = moduleColors.diary.container,
                            title = stringResource(R.string.settings_diary_start_label),
                            subtitle = settings.diaryStartMode.label,
                            onClick = { activeDialog = SettingsDialog.DIARY_START },
                            testTag = "settings_diary_start_row",
                        )
                        SettingsGroupDivider()
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Tag,
                            iconTint = moduleColors.diary.content,
                            iconBg = moduleColors.diary.container,
                            title = stringResource(R.string.settings_diary_week_number_label),
                            subtitle = stringResource(R.string.settings_diary_week_number_desc),
                            checked = settings.diaryShowWeekNumber,
                            onCheckedChange = settingsViewModel::setDiaryShowWeekNumber,
                            testTag = "settings_diary_week_switch",
                        )
                        SettingsGroupDivider()
                        SettingsSwitchRow(
                            icon = Icons.Rounded.MenuBook,
                            iconTint = moduleColors.diary.content,
                            iconBg = moduleColors.diary.container,
                            title = stringResource(R.string.settings_diary_flip_anim_label),
                            subtitle = stringResource(R.string.settings_diary_flip_anim_desc),
                            checked = settings.diaryPageFlipAnimation,
                            onCheckedChange = settingsViewModel::setDiaryPageFlipAnimation,
                            testTag = "settings_diary_flip_anim_switch",
                        )
                        SettingsGroupDivider()
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Vibration,
                            iconTint = moduleColors.diary.content,
                            iconBg = moduleColors.diary.container,
                            title = stringResource(R.string.settings_diary_flip_haptic_label),
                            subtitle = stringResource(R.string.settings_diary_flip_haptic_desc),
                            checked = settings.diaryPageFlipHaptic,
                            onCheckedChange = settingsViewModel::setDiaryPageFlipHaptic,
                            testTag = "settings_diary_flip_haptic_switch",
                        )
                    }
                }

                // 3. CASES
                item(key = "section_cases") {
                    SettingsSectionGroup(
                        title = stringResource(R.string.settings_section_cases),
                    ) {
                        SettingsChoiceRow(
                            icon = Icons.Rounded.AccountBalance,
                            iconTint = moduleColors.caseFiles.content,
                            iconBg = moduleColors.caseFiles.container,
                            title = stringResource(R.string.settings_default_court_label),
                            subtitle = settings.defaultCourt.ifBlank {
                                stringResource(R.string.settings_not_set)
                            },
                            onClick = { activeDialog = SettingsDialog.DEFAULT_COURT },
                            testTag = "settings_default_court_row",
                        )
                        SettingsGroupDivider()
                        SettingsChoiceRow(
                            icon = Icons.Rounded.FolderCopy,
                            iconTint = moduleColors.caseFiles.content,
                            iconBg = moduleColors.caseFiles.container,
                            title = stringResource(R.string.settings_default_case_type_label),
                            subtitle = settings.defaultCaseType,
                            onClick = { activeDialog = SettingsDialog.DEFAULT_CASE_TYPE },
                            testTag = "settings_default_case_type_row",
                        )
                        SettingsGroupDivider()
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Search,
                            iconTint = moduleColors.caseFiles.content,
                            iconBg = moduleColors.caseFiles.container,
                            title = stringResource(R.string.settings_show_disposed_search_label),
                            subtitle = stringResource(R.string.settings_show_disposed_search_desc),
                            checked = settings.showDisposedInSearch,
                            onCheckedChange = settingsViewModel::setShowDisposedInSearch,
                            testTag = "settings_show_disposed_switch",
                        )
                    }
                }

                // 4. AI (GEMINI)
                item(key = "section_ai_gemini") {
                    GeminiSettingsSection(
                        geminiSettings = geminiSettings,
                        savedApiKey = savedApiKey,
                        usage = dailyGeminiUsage,
                        testState = geminiTestState,
                        availableModels = modelPickerState.models,
                        onToggleUseGemini = { enable ->
                            if (enable && !geminiSettings.privacyConsentGiven) {
                                activeDialog = SettingsDialog.GEMINI_CONSENT_ENABLE
                            } else {
                                settingsViewModel.setUseGeminiForAnswers(enable)
                            }
                        },
                        onSaveApiKey = { rawKey ->
                            settingsViewModel.saveGeminiApiKey(rawKey) { saved ->
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(
                                        if (saved) apiKeySavedMsg else apiKeySaveFailedMsg,
                                    )
                                }
                            }
                        },
                        onRemoveApiKey = {
                            settingsViewModel.removeGeminiApiKey {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(apiKeyRemovedMsg)
                                }
                            }
                        },
                        onClickModel = {
                            settingsViewModel.clearModelSelectionError()
                            showModelPickerSheet = true
                            settingsViewModel.loadGeminiModels(forceRefresh = false)
                        },
                        onClickMaxAnswerLength = {
                            activeDialog = SettingsDialog.GEMINI_MAX_LENGTH
                        },
                        onToggleSanitizeQuestions = settingsViewModel::setGeminiSanitizeQuestions,
                        onTestConnection = {
                            if (!geminiSettings.privacyConsentGiven) {
                                activeDialog = SettingsDialog.GEMINI_CONSENT_TEST
                            } else {
                                settingsViewModel.testGeminiConnection()
                            }
                        },
                        onResetUsageCounter = settingsViewModel::resetGeminiUsageCounter,
                        onShowMessage = { msg ->
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(msg)
                            }
                        },
                    )
                }

                // 5. NOTIFICATIONS
                item(key = "section_notifications") {
                    SettingsSectionGroup(
                        title = stringResource(R.string.settings_section_notifications),
                    ) {
                        SettingsSwitchRow(
                            icon = if (settings.hearingRemindersEnabled) {
                                Icons.Rounded.NotificationsActive
                            } else {
                                Icons.Rounded.NotificationsNone
                            },
                            iconTint = moduleColors.research.content,
                            iconBg = moduleColors.research.container,
                            title = stringResource(R.string.settings_hearing_reminders_label),
                            subtitle = stringResource(R.string.settings_hearing_reminders_desc),
                            checked = settings.hearingRemindersEnabled,
                            enabled = true,
                            onCheckedChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        settingsViewModel.setHearingRemindersEnabled(true, context)
                                    } else {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                } else {
                                    settingsViewModel.setHearingRemindersEnabled(enable, context)
                                }
                            },
                            testTag = "settings_reminders_master_switch",
                        )
                        SettingsGroupDivider()
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Bedtime,
                            iconTint = moduleColors.research.content,
                            iconBg = moduleColors.research.container,
                            title = stringResource(R.string.settings_reminder_day_before_label),
                            subtitle = stringResource(R.string.settings_reminder_day_before_desc),
                            checked = settings.reminderDayBefore,
                            enabled = settings.hearingRemindersEnabled,
                            onCheckedChange = { settingsViewModel.setReminderDayBefore(it, context) },
                            testTag = "settings_reminder_evening_switch",
                        )
                        SettingsGroupDivider()
                        SettingsSwitchRow(
                            icon = Icons.Rounded.WbSunny,
                            iconTint = moduleColors.research.content,
                            iconBg = moduleColors.research.container,
                            title = stringResource(R.string.settings_reminder_morning_of_label),
                            subtitle = stringResource(R.string.settings_reminder_morning_of_desc),
                            checked = settings.reminderMorningOf,
                            enabled = settings.hearingRemindersEnabled,
                            onCheckedChange = { settingsViewModel.setReminderMorningOf(it, context) },
                            testTag = "settings_reminder_morning_switch",
                        )
                    }
                }

                // 5. DATA
                item(key = "section_data") {
                    SettingsSectionGroup(
                        title = stringResource(R.string.settings_section_data),
                    ) {
                        SettingsChoiceRow(
                            icon = Icons.Rounded.FolderZip,
                            iconTint = moduleColors.caseFiles.content,
                            iconBg = moduleColors.caseFiles.container,
                            title = "Full Backup (ZIP / Encrypted)",
                            subtitle = "Database, fee ledger, PDFs, scans, photo & QR — optional password encryption",
                            onClick = { activeDialog = SettingsDialog.EXPORT_ZIP_BACKUP },
                            testTag = "settings_export_zip_backup_row",
                        )
                        SettingsGroupDivider()
                        SettingsChoiceRow(
                            icon = Icons.Rounded.Download,
                            iconTint = moduleColors.caseFiles.content,
                            iconBg = moduleColors.caseFiles.container,
                            title = "Restore Full Backup (.zip / .lpmsbak)",
                            subtitle = "Restore encrypted or plain full archive including attached documents",
                            onClick = {
                                zipImportLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                            },
                            testTag = "settings_import_zip_backup_row",
                        )
                        SettingsGroupDivider()
                        SettingsSwitchRow(
                            icon = Icons.Rounded.FolderCopy,
                            iconTint = moduleColors.research.content,
                            iconBg = moduleColors.research.container,
                            title = "Weekly Auto-Backup (Local Folder)",
                            subtitle = if (autoBackupConfig.treeUri.isNotBlank()) {
                                "Every ${autoBackupConfig.intervalDays} days to selected folder"
                            } else {
                                "Tap to pick a safe folder for automatic weekly ZIP backups"
                            },
                            checked = autoBackupConfig.enabled && autoBackupConfig.treeUri.isNotBlank(),
                            onCheckedChange = { enable ->
                                if (enable && autoBackupConfig.treeUri.isBlank()) {
                                    autoBackupFolderLauncher.launch(null)
                                } else {
                                    com.lpms.app.data.AutoBackupScheduler.saveAndSchedule(
                                        context = context,
                                        enabled = enable,
                                        treeUri = autoBackupConfig.treeUri,
                                        intervalDays = autoBackupConfig.intervalDays,
                                    )
                                    autoBackupConfig = com.lpms.app.data.AutoBackupScheduler.loadConfig(context)
                                }
                            },
                            testTag = "settings_auto_backup_switch",
                        )
                        SettingsGroupDivider()
                        SettingsChoiceRow(
                            icon = Icons.Rounded.FileUpload,
                            iconTint = moduleColors.caseList.content,
                            iconBg = moduleColors.caseList.container,
                            title = stringResource(R.string.settings_export_backup_label),
                            subtitle = "${stringResource(R.string.settings_export_backup_desc)} ${stringResource(R.string.settings_backup_no_doc_files_note)}",
                            onClick = {
                                settingsViewModel.exportBackup(context) { result ->
                                    if (result.isFailure) {
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar(exportFailedMsg)
                                        }
                                    }
                                }
                            },
                            testTag = "settings_export_backup_row",
                        )
                        SettingsGroupDivider()
                        SettingsChoiceRow(
                            icon = Icons.Rounded.Download,
                            iconTint = moduleColors.caseList.content,
                            iconBg = moduleColors.caseList.container,
                            title = stringResource(R.string.settings_import_backup_label),
                            subtitle = stringResource(R.string.settings_import_backup_desc),
                            onClick = {
                                importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            testTag = "settings_import_backup_row",
                        )
                        SettingsGroupDivider()
                        SettingsChoiceRow(
                            icon = Icons.Rounded.DeleteForever,
                            iconTint = moduleColors.destructive.content,
                            iconBg = moduleColors.destructive.container,
                            title = stringResource(R.string.settings_clear_data_label),
                            subtitle = stringResource(R.string.settings_clear_data_desc),
                            titleColor = moduleColors.destructive.content,
                            onClick = { activeDialog = SettingsDialog.CLEAR_STEP_1 },
                            testTag = "settings_clear_data_row",
                        )
                    }
                }

                // 6. PRIVACY
                item(key = "section_privacy") {
                    SettingsSectionGroup(
                        title = stringResource(R.string.settings_section_privacy),
                    ) {
                        SettingsSwitchRow(
                            icon = Icons.Rounded.Lock,
                            iconTint = moduleColors.homeNav.content,
                            iconBg = moduleColors.homeNav.container,
                            title = stringResource(R.string.settings_app_lock_label),
                            subtitle = stringResource(R.string.settings_app_lock_desc),
                            checked = settings.appLockEnabled,
                            onCheckedChange = { enable ->
                                if (enable && !AppLockHelper.isDeviceSecure(context)) {
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(noDeviceLockMsg)
                                    }
                                } else {
                                    settingsViewModel.setAppLockEnabled(enable)
                                }
                            },
                            testTag = "settings_app_lock_switch",
                        )
                    }
                }

                // 7. ABOUT
                item(key = "section_about") {
                    SettingsSectionGroup(
                        title = stringResource(R.string.settings_section_about),
                    ) {
                        SettingsInfoRow(
                            icon = Icons.Rounded.Info,
                            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                            iconBg = MaterialTheme.colorScheme.surfaceVariant,
                            title = stringResource(R.string.app_name),
                            subtitle = stringResource(R.string.settings_version_format, appVersion),
                            testTag = "settings_about_version_row",
                        )
                        SettingsGroupDivider()
                        SettingsChoiceRow(
                            icon = Icons.Rounded.Description,
                            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                            iconBg = MaterialTheme.colorScheme.surfaceVariant,
                            title = stringResource(R.string.settings_terms_label),
                            subtitle = stringResource(R.string.settings_terms_subtitle),
                            onClick = { activeDialog = SettingsDialog.TERMS },
                            testTag = "settings_terms_row",
                        )
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }

    // Choice & Action Dialogs
    when (activeDialog) {
        SettingsDialog.THEME -> {
            SingleChoiceSettingsDialog(
                title = stringResource(R.string.settings_theme_label),
                options = ThemeMode.entries.map { it to it.label },
                selected = settings.themeMode,
                onSelect = {
                    settingsViewModel.setThemeMode(it)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null },
            )
        }

        SettingsDialog.ACCENT_STYLE -> {
            SingleChoiceSettingsDialog(
                title = stringResource(R.string.settings_accent_style_label),
                options = AccentStyle.entries.map { it to it.label },
                selected = settings.accentStyle,
                onSelect = {
                    settingsViewModel.setAccentStyle(it)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null },
            )
        }

        SettingsDialog.TEXT_SIZE -> {
            SingleChoiceSettingsDialog(
                title = stringResource(R.string.settings_text_size_label),
                options = TextSizeOption.entries.map { it to it.label },
                selected = settings.textSize,
                onSelect = {
                    settingsViewModel.setTextSize(it)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null },
            )
        }

        SettingsDialog.DIARY_START -> {
            SingleChoiceSettingsDialog(
                title = stringResource(R.string.settings_diary_start_label),
                options = DiaryStartMode.entries.map { it to it.label },
                selected = settings.diaryStartMode,
                onSelect = {
                    settingsViewModel.setDiaryStartMode(it)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null },
            )
        }

        SettingsDialog.DEFAULT_CASE_TYPE -> {
            SingleChoiceSettingsDialog(
                title = stringResource(R.string.settings_default_case_type_label),
                options = CaseType.all.map { it to it },
                selected = settings.defaultCaseType,
                onSelect = {
                    settingsViewModel.setDefaultCaseType(it)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null },
            )
        }

        SettingsDialog.GEMINI_MAX_LENGTH -> {
            SingleChoiceSettingsDialog(
                title = stringResource(R.string.settings_gemini_max_length_label),
                options = AnswerLengthOption.entries.map { it to it.label },
                selected = geminiSettings.maxAnswerLength,
                onSelect = {
                    settingsViewModel.setGeminiMaxAnswerLength(it)
                    activeDialog = null
                },
                onDismiss = { activeDialog = null },
            )
        }

        SettingsDialog.GEMINI_CONSENT_ENABLE -> {
            GeminiPrivacyConsentDialog(
                onConfirm = {
                    settingsViewModel.acceptGeminiPrivacyConsent(
                        enableGemini = true,
                        runConnectionTest = false,
                    )
                    activeDialog = null
                },
                onDismiss = { activeDialog = null },
            )
        }

        SettingsDialog.GEMINI_CONSENT_TEST -> {
            GeminiPrivacyConsentDialog(
                onConfirm = {
                    settingsViewModel.acceptGeminiPrivacyConsent(
                        enableGemini = false,
                        runConnectionTest = true,
                    )
                    activeDialog = null
                },
                onDismiss = { activeDialog = null },
            )
        }

        SettingsDialog.DEFAULT_COURT -> {
            var draftCourt by remember(settings.defaultCourt) { mutableStateOf(settings.defaultCourt) }
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                shape = CardCornerShape,
                containerColor = MaterialTheme.colorScheme.surface,
                title = {
                    Text(
                        text = stringResource(R.string.settings_default_court_label),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                text = {
                    TextField(
                        value = draftCourt,
                        onValueChange = { draftCourt = it },
                        placeholder = {
                            Text(stringResource(R.string.settings_default_court_hint))
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = lpmsTonalTextFieldColors(accentColor = moduleColors.caseFiles.content),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_default_court_input"),
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            settingsViewModel.setDefaultCourt(draftCourt)
                            activeDialog = null
                        },
                        shape = PillShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = moduleColors.caseFiles.content,
                            contentColor = moduleColors.caseFiles.onAccent,
                        ),
                    ) {
                        Text(stringResource(R.string.action_save))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { activeDialog = null }) {
                        Text(stringResource(R.string.diary_cancel))
                    }
                },
            )
        }

        SettingsDialog.CLEAR_STEP_1 -> {
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                shape = CardCornerShape,
                containerColor = MaterialTheme.colorScheme.surface,
                title = {
                    Text(
                        text = stringResource(R.string.settings_clear_step1_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.settings_clear_step1_message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = { activeDialog = SettingsDialog.CLEAR_STEP_2 },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = moduleColors.destructive.content,
                        ),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_clear_continue),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { activeDialog = null }) {
                        Text(stringResource(R.string.diary_cancel))
                    }
                },
            )
        }

        SettingsDialog.CLEAR_STEP_2 -> {
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                shape = CardCornerShape,
                containerColor = MaterialTheme.colorScheme.surface,
                title = {
                    Text(
                        text = stringResource(R.string.settings_clear_step2_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = moduleColors.destructive.content,
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.settings_clear_step2_message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            activeDialog = null
                            settingsViewModel.clearAllData(context) {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(clearedMsg)
                                }
                            }
                        },
                        shape = PillShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = moduleColors.destructive.content,
                            contentColor = Color.White,
                        ),
                        modifier = Modifier.testTag("settings_clear_confirm_final"),
                    ) {
                        Text(stringResource(R.string.settings_clear_delete_everything))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { activeDialog = null }) {
                        Text(stringResource(R.string.diary_cancel))
                    }
                },
            )
        }

        SettingsDialog.EXPORT_ZIP_BACKUP -> {
            var passphrase by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                shape = CardCornerShape,
                containerColor = MaterialTheme.colorScheme.surface,
                title = {
                    Text(
                        text = "Export Full Backup",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Includes all cases, clients, hearings, fee ledger, notebooks, PDFs, scanned images, profile photo, and payment QR. Leave password blank for a standard .zip, or enter a password to encrypt (.lpmsbak) using Rust PBKDF2-HMAC-SHA256.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextField(
                            value = passphrase,
                            onValueChange = { passphrase = it },
                            label = { Text("Password (optional)") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            shape = RoundedCornerShape(16.dp),
                            colors = lpmsTonalTextFieldColors(accentColor = moduleColors.caseFiles.content),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_zip_export_password"),
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val pass = passphrase
                            activeDialog = null
                            settingsViewModel.exportFullZipBackup(context, pass) { result ->
                                coroutineScope.launch {
                                    result.onSuccess { fileName ->
                                        snackbarHostState.showSnackbar("Backup ready: $fileName")
                                    }.onFailure { err ->
                                        snackbarHostState.showSnackbar(err.message ?: exportFailedMsg)
                                    }
                                }
                            }
                        },
                        shape = PillShape,
                    ) {
                        Text("Export & Share")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { activeDialog = null }) {
                        Text(stringResource(R.string.diary_cancel))
                    }
                },
            )
        }

        SettingsDialog.TERMS -> {
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                shape = CardCornerShape,
                containerColor = MaterialTheme.colorScheme.surface,
                title = {
                    Text(
                        text = stringResource(R.string.settings_terms_label),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.settings_terms_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                confirmButton = {
                    TextButton(onClick = { activeDialog = null }) {
                        Text(stringResource(R.string.action_done))
                    }
                },
            )
        }

        null -> Unit
    }

    pendingZipImportUri?.let { uri ->
        var passphrase by remember(uri) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pendingZipImportUri = null },
            shape = CardCornerShape,
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = if (pendingZipIsEncrypted) "Decrypt & Restore Backup" else "Restore Full Backup",
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (pendingZipIsEncrypted) {
                            "This archive is encrypted (.lpmsbak). Restoring replaces current cases, fee ledger, and attached files."
                        } else {
                            "Restoring replaces current cases, clients, hearings, fee ledger, and attached document files."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (pendingZipIsEncrypted) {
                        TextField(
                            value = passphrase,
                            onValueChange = { passphrase = it },
                            label = { Text("Backup Password") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            shape = RoundedCornerShape(16.dp),
                            colors = lpmsTonalTextFieldColors(accentColor = moduleColors.caseFiles.content),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_zip_import_password"),
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !pendingZipIsEncrypted || passphrase.isNotBlank(),
                    onClick = {
                        val pass = passphrase
                        pendingZipImportUri = null
                        settingsViewModel.importFullZipBackup(context, uri, pass) { result ->
                            coroutineScope.launch {
                                result.onSuccess { summary ->
                                    snackbarHostState.showSnackbar(
                                        context.getString(
                                            R.string.settings_backup_import_success,
                                            summary.casesCount,
                                            summary.clientsCount,
                                            summary.hearingsCount,
                                        ),
                                    )
                                }.onFailure { err ->
                                    snackbarHostState.showSnackbar(err.message ?: importFailedMsg)
                                }
                            }
                        }
                    },
                    shape = PillShape,
                ) {
                    Text(stringResource(R.string.settings_import_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingZipImportUri = null }) {
                    Text(stringResource(R.string.diary_cancel))
                }
            },
        )
    }

    pendingImportUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingImportUri = null },
            shape = CardCornerShape,
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.settings_import_confirm_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.settings_import_confirm_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingImportUri = null
                        settingsViewModel.importBackup(context, uri) { result ->
                            coroutineScope.launch {
                                result.onSuccess { summary ->
                                    snackbarHostState.showSnackbar(
                                        context.getString(
                                            R.string.settings_backup_import_success,
                                            summary.casesCount,
                                            summary.clientsCount,
                                            summary.hearingsCount,
                                        )
                                    )
                                }.onFailure {
                                    snackbarHostState.showSnackbar(importFailedMsg)
                                }
                            }
                        }
                    },
                    shape = PillShape,
                ) {
                    Text(stringResource(R.string.settings_import_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImportUri = null }) {
                    Text(stringResource(R.string.diary_cancel))
                }
            },
        )
    }

    if (showModelPickerSheet) {
        val modelSavedMsg = stringResource(R.string.settings_gemini_model_saved_msg)
        GeminiModelPickerSheet(
            uiState = modelPickerState,
            selectedModelId = geminiSettings.modelName,
            onSelectModel = { modelId ->
                settingsViewModel.selectGeminiModel(modelId) {
                    showModelPickerSheet = false
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar(modelSavedMsg)
                    }
                }
            },
            onRefreshList = {
                settingsViewModel.loadGeminiModels(forceRefresh = true)
            },
            onDismiss = {
                showModelPickerSheet = false
                settingsViewModel.clearModelSelectionError()
            },
        )
    }
}

@Composable
private fun SettingsSectionGroup(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title.uppercase(),
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.5.sp,
            letterSpacing = 0.8.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 12.dp, bottom = 8.dp),
        )
        Surface(
            shape = CardCornerShape,
            color = AppTheme.moduleColors.tonalCardBg,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content,
            )
        }
    }
}

@Composable
private fun SettingsGroupDivider() {
    HorizontalDivider(
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

@Composable
private fun SettingsChoiceRow(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun SettingsInfoRow(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .alpha(if (enabled) 1f else 0.48f)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = iconTint,
            ),
        )
    }
}

@Composable
private fun <T> SingleChoiceSettingsDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = CardCornerShape,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                options.forEach { (value, label) ->
                    val isSelected = value == selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(value) }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = { onSelect(value) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = AppTheme.moduleColors.homeNav.content,
                            ),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.diary_cancel))
            }
        },
    )
}
