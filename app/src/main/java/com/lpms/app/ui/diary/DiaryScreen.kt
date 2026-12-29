package com.lpms.app.ui.diary

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.CardCornerShape
import com.example.ui.theme.DiaryGridLine
import com.example.ui.theme.DiaryPageBg
import com.example.ui.theme.LpmsNavy
import com.example.ui.theme.PillShape
import com.lpms.app.data.CaseDetailData
import com.lpms.app.data.CauseListPdfExporter
import com.lpms.app.data.DiaryDate
import com.lpms.app.data.DiaryEntry
import com.lpms.app.data.DiaryStartMode
import com.lpms.app.data.LpmsDatabase
import com.lpms.app.data.LpmsSettings
import com.lpms.app.rust.LpmsRustCore
import com.lpms.app.ui.cases.AddEditCaseSheet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private sealed interface DatePickerTarget {
    data object JumpCalendar : DatePickerTarget
    data class PreviousDate(
        val pageDate: String,
        val rowIndex: Int,
        val currentValue: String?,
    ) : DatePickerTarget

    data class NextDate(
        val pageDate: String,
        val rowIndex: Int,
        val currentValue: String?,
    ) : DatePickerTarget
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiaryScreen(
    diaryViewModel: DiaryViewModel,
    initialDate: String? = null,
    instanceId: Long = 0L,
    settings: LpmsSettings = LpmsSettings(),
    onLastViewedDateChanged: (String) -> Unit = {},
    onNavigateBack: () -> Unit,
    onOpenCaseDetail: (Long) -> Unit,
    isDrawerOpen: Boolean = false,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = !isDrawerOpen, onBack = onNavigateBack)

    val moduleColors = AppTheme.moduleColors
    val amberColors = moduleColors.diary
    val destructiveColors = moduleColors.destructive

    val baseTodayIso = remember { DiaryDate.today() }
    val startIso = remember(instanceId, baseTodayIso, initialDate) {
        diaryViewModel.getDateForInstance(instanceId)
            ?: initialDate?.takeIf { it.isNotBlank() }
            ?: if (settings.diaryStartMode == DiaryStartMode.LAST_VIEWED) {
                settings.lastViewedDiaryDate?.takeIf { it.isNotBlank() } ?: baseTodayIso
            } else {
                baseTodayIso
            }
    }

    var currentDate by remember(instanceId, startIso) { mutableStateOf(startIso) }
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()

    // Remember active date for this Diary instance and persist last viewed date in Settings
    LaunchedEffect(instanceId, currentDate) {
        diaryViewModel.saveDateForInstance(instanceId, currentDate)
        onLastViewedDateChanged(currentDate)
    }

    val datesWithCases by diaryViewModel.datesWithCases.collectAsStateWithLifecycle()
    val allCases by diaryViewModel.allCases.collectAsStateWithLifecycle()
    val allClients by diaryViewModel.allClients.collectAsStateWithLifecycle()

    var activeDatePicker by remember { mutableStateOf<DatePickerTarget?>(null) }
    var rowMenuEntry by remember { mutableStateOf<DiaryEntry?>(null) }
    var editingCaseDetail by remember { mutableStateOf<CaseDetailData?>(null) }
    var focusedCells by remember { mutableStateOf<Set<Pair<String, Int>>>(emptySet()) }
    var flushSaveTrigger by remember { mutableIntStateOf(0) }

    val isImeOpen = WindowInsets.ime.getBottom(density) > 0
    val isEditingCell = focusedCells.isNotEmpty() || isImeOpen

    // Pre-subscribe adjacent dates so page slides reveal populated rows immediately
    val prevDate = remember(currentDate) { DiaryDate.addDays(currentDate, -1) }
    val nextDate = remember(currentDate) { DiaryDate.addDays(currentDate, 1) }

    val currentEntriesFlow = remember(currentDate) { diaryViewModel.observeEntriesForDate(currentDate) }
    val prevEntriesFlow = remember(prevDate) { diaryViewModel.observeEntriesForDate(prevDate) }
    val nextEntriesFlow = remember(nextDate) { diaryViewModel.observeEntriesForDate(nextDate) }

    val currentEntries by currentEntriesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val prevEntries by prevEntriesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val nextEntries by nextEntriesFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    fun flushBeforeFlip() {
        flushSaveTrigger++
        focusManager.clearFocus(force = true)
        focusedCells = emptySet()
    }

    fun jumpToDate(targetIsoDate: String) {
        if (targetIsoDate == currentDate) return
        flushBeforeFlip()
        currentDate = targetIsoDate
        if (settings.diaryPageFlipHaptic) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    fun flipPreviousDay() {
        jumpToDate(DiaryDate.addDays(currentDate, -1))
    }

    fun flipNextDay() {
        jumpToDate(DiaryDate.addDays(currentDate, 1))
    }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        // Exclude IME from Scaffold insets so we apply imePadding() exactly ONCE on the diary body
        contentWindowInsets = WindowInsets.safeDrawing.exclude(WindowInsets.ime),
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(amberColors.container),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                    contentDescription = null,
                                    tint = amberColors.content,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Text(
                                text = stringResource(R.string.home_case_diary),
                                style = MaterialTheme.typography.titleLarge,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                flushBeforeFlip()
                                onNavigateBack()
                            },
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
                    actions = {
                        Surface(
                            onClick = { jumpToDate(DiaryDate.today()) },
                            shape = PillShape,
                            color = amberColors.container,
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .testTag("today_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.diary_today),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = amberColors.content,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            )
                        }

                        IconButton(
                            onClick = {
                                flushBeforeFlip()
                                activeDatePicker = DatePickerTarget.JumpCalendar
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("calendar_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = stringResource(R.string.cd_open_calendar),
                                tint = amberColors.content,
                            )
                        }

                        val diaryContext = LocalContext.current
                        IconButton(
                            onClick = {
                                flushBeforeFlip()
                                coroutineScope.launch {
                                    runCatching {
                                        val db = LpmsDatabase.getInstance(diaryContext)
                                        val raw = withContext(Dispatchers.IO) {
                                            db.diaryDao().observeHearingsForDate(currentDate).first()
                                        }
                                        val prof = withContext(Dispatchers.IO) {
                                            db.profileDao().getProfile()
                                        }
                                        val pdf = CauseListPdfExporter.exportCauseListPdf(diaryContext, currentDate, raw, prof)
                                        CauseListPdfExporter.sharePdf(diaryContext, pdf, DiaryDate.formatFullDate(currentDate))
                                    }
                                }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("diary_cause_list_pdf_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = "Export Daily Cause List PDF",
                                tint = amberColors.content,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        scrolledContainerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                        actionIconContentColor = amberColors.content,
                    ),
                )
                val clashMessage = remember(currentEntries) {
                    val tsv = buildString {
                        currentEntries.forEach { e ->
                            append(e.caseEntity.id).append('\t')
                            append(e.caseEntity.caseNumber.replace('\t', ' ').replace('\n', ' ')).append('\t')
                            append(e.caseEntity.court.replace('\t', ' ').replace('\n', ' ')).append('\t')
                            append(e.hearing.purpose.replace('\t', ' ').replace('\n', ' ')).append('\t')
                            append(e.caseEntity.displayParties.replace('\t', ' ').replace('\n', ' ')).append('\n')
                        }
                    }
                    val raw = LpmsRustCore.detectClashesJsonOrNull(tsv).orEmpty()
                    runCatching {
                        val obj = JSONObject(raw)
                        val sev = obj.optString("severity")
                        if (sev == "HIGH" || sev == "MEDIUM") obj.optString("summary") else ""
                    }.getOrDefault("")
                }
                if (clashMessage.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .testTag("diary_clash_warning_banner"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = clashMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
        },
    ) { innerPadding ->
        // Printed Indian Advocate's Diary page stays crisp white even in dark mode
        AnimatedContent(
            targetState = currentDate,
            transitionSpec = {
                if (settings.diaryPageFlipAnimation) {
                    val isForward = targetState > initialState
                    val slideSpec = tween<androidx.compose.ui.unit.IntOffset>(
                        durationMillis = 240,
                        easing = FastOutSlowInEasing,
                    )
                    if (isForward) {
                        (slideInHorizontally(animationSpec = slideSpec) { it } +
                            fadeIn(animationSpec = tween(200))) togetherWith
                            (slideOutHorizontally(animationSpec = slideSpec) { -it } +
                                fadeOut(animationSpec = tween(180)))
                    } else {
                        (slideInHorizontally(animationSpec = slideSpec) { -it } +
                            fadeIn(animationSpec = tween(200))) togetherWith
                            (slideOutHorizontally(animationSpec = slideSpec) { it } +
                                fadeOut(animationSpec = tween(180)))
                    }
                } else {
                    fadeIn(animationSpec = tween(180)) togetherWith
                        fadeOut(animationSpec = tween(160))
                }.using(SizeTransform(clip = true))
            },
            label = "diary_page_transition",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .background(DiaryPageBg),
        ) { pageDate ->
            val pageHeaderInfo = remember(pageDate) { DiaryDate.headerInfo(pageDate) }
            val pageEntriesFlow = remember(pageDate) {
                diaryViewModel.observeEntriesForDate(pageDate)
            }
            val preloadedEntries = when (pageDate) {
                currentDate -> currentEntries
                prevDate -> prevEntries
                nextDate -> nextEntries
                else -> emptyList()
            }
            val pageEntries by pageEntriesFlow.collectAsStateWithLifecycle(
                initialValue = preloadedEntries,
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DiaryPageBg),
            ) {
                DiaryHeader(
                    headerInfo = pageHeaderInfo,
                    todayIso = baseTodayIso,
                    datesWithCases = datesWithCases,
                    onSelectDate = ::jumpToDate,
                    onPreviousDay = ::flipPreviousDay,
                    onNextDay = ::flipNextDay,
                    collapsed = isImeOpen,
                    showWeekNumber = settings.diaryShowWeekNumber,
                )

                DiaryTable(
                    headerInfo = pageHeaderInfo,
                    entries = pageEntries,
                    existingCases = allCases,
                    onRowTextChange = { rowIndex, caseNumber, court, parties, positionStage ->
                        diaryViewModel.upsertRowText(
                            date = pageDate,
                            rowIndex = rowIndex,
                            caseNumber = caseNumber,
                            court = court,
                            parties = parties,
                            positionStage = positionStage,
                        )
                    },
                    onSelectExistingCase = { rowIndex, existingCaseId ->
                        diaryViewModel.linkRowToExistingCase(
                            date = pageDate,
                            rowIndex = rowIndex,
                            existingCaseId = existingCaseId,
                        )
                    },
                    onOpenCaseDetail = { caseId ->
                        flushBeforeFlip()
                        onOpenCaseDetail(caseId)
                    },
                    onPickPreviousDate = { rowIndex, currentPreviousDate ->
                        flushBeforeFlip()
                        activeDatePicker = DatePickerTarget.PreviousDate(
                            pageDate = pageDate,
                            rowIndex = rowIndex,
                            currentValue = currentPreviousDate,
                        )
                    },
                    onPickNextDate = { rowIndex, currentNextDate ->
                        flushBeforeFlip()
                        activeDatePicker = DatePickerTarget.NextDate(
                            pageDate = pageDate,
                            rowIndex = rowIndex,
                            currentValue = currentNextDate,
                        )
                    },
                    onLongPressRow = { entry ->
                        flushBeforeFlip()
                        rowMenuEntry = entry
                    },
                    flushSaveTrigger = flushSaveTrigger,
                    onRowFocusChanged = { rowIndex, focused ->
                        val key = pageDate to rowIndex
                        focusedCells = if (focused) {
                            focusedCells + key
                        } else {
                            focusedCells - key
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            }
        }
    }

        // Floating compact Previous / Next Day control in bottom-right corner
        AnimatedVisibility(
            visible = !isEditingCell,
            enter = fadeIn(animationSpec = tween(160)),
            exit = fadeOut(animationSpec = tween(120)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 16.dp, bottom = 16.dp),
        ) {
            Surface(
                shape = PillShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, DiaryGridLine),
                shadowElevation = 3.dp,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = ::flipPreviousDay,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("diary_fab_prev_day"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.cd_prev_day),
                            tint = LpmsNavy,
                        )
                    }

                    VerticalDivider(
                        modifier = Modifier.height(22.dp),
                        thickness = 1.dp,
                        color = DiaryGridLine,
                    )

                    IconButton(
                        onClick = ::flipNextDay,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("diary_fab_next_day"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.cd_next_day),
                            tint = LpmsNavy,
                        )
                    }
                }
            }
        }
    }

    when (val target = activeDatePicker) {
        DatePickerTarget.JumpCalendar -> {
            DiaryCalendarDialog(
                title = stringResource(R.string.diary_jump_to_date),
                selectedDate = currentDate,
                initialMonthDate = currentDate,
                datesWithCases = datesWithCases,
                showTodayShortcut = true,
                accentColors = amberColors,
                onDateSelected = { pickedDate ->
                    activeDatePicker = null
                    jumpToDate(pickedDate)
                },
                onDismiss = { activeDatePicker = null },
            )
        }

        is DatePickerTarget.PreviousDate -> {
            DiaryCalendarDialog(
                title = stringResource(R.string.diary_select_previous_date),
                selectedDate = target.currentValue,
                initialMonthDate = target.currentValue ?: target.pageDate,
                datesWithCases = datesWithCases,
                showTodayShortcut = false,
                showClearAction = target.currentValue != null,
                accentColors = amberColors,
                onDateSelected = { pickedDate ->
                    diaryViewModel.upsertRowPreviousDate(
                        date = target.pageDate,
                        rowIndex = target.rowIndex,
                        previousDate = pickedDate,
                    )
                    activeDatePicker = null
                },
                onClearDate = {
                    diaryViewModel.upsertRowPreviousDate(
                        date = target.pageDate,
                        rowIndex = target.rowIndex,
                        previousDate = null,
                    )
                    activeDatePicker = null
                },
                onDismiss = { activeDatePicker = null },
            )
        }

        is DatePickerTarget.NextDate -> {
            DiaryCalendarDialog(
                title = stringResource(R.string.diary_select_next_date),
                selectedDate = target.currentValue,
                initialMonthDate = target.currentValue ?: DiaryDate.addDays(target.pageDate, 1),
                datesWithCases = datesWithCases,
                showTodayShortcut = false,
                showClearAction = target.currentValue != null,
                accentColors = amberColors,
                onDateSelected = { pickedDate ->
                    diaryViewModel.upsertRowNextDate(
                        date = target.pageDate,
                        rowIndex = target.rowIndex,
                        nextDate = pickedDate,
                    )
                    activeDatePicker = null
                },
                onClearDate = {
                    diaryViewModel.upsertRowNextDate(
                        date = target.pageDate,
                        rowIndex = target.rowIndex,
                        nextDate = null,
                    )
                    activeDatePicker = null
                },
                onDismiss = { activeDatePicker = null },
            )
        }

        null -> Unit
    }

    rowMenuEntry?.let { entry ->
        val isDisposed = entry.caseEntity.isDisposed
        val label = entry.caseEntity.caseNumber.ifBlank {
            entry.caseEntity.displayParties.ifBlank { stringResource(R.string.diary_row_options) }
        }

        AlertDialog(
            onDismissRequest = { rowMenuEntry = null },
            shape = CardCornerShape,
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    TextButton(
                        onClick = {
                            val caseIdToEdit = entry.caseEntity.id
                            rowMenuEntry = null
                            coroutineScope.launch {
                                editingCaseDetail = diaryViewModel.getCaseDetailOnce(caseIdToEdit)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("row_option_edit_case"),
                    ) {
                        Text(
                            text = stringResource(R.string.diary_edit_case_details),
                            color = amberColors.content,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    if (!isDisposed) {
                        TextButton(
                            onClick = {
                                diaryViewModel.markCaseDisposed(
                                    caseId = entry.caseEntity.id,
                                    currentHearingId = entry.hearing.id,
                                    currentDate = entry.hearing.date,
                                )
                                rowMenuEntry = null
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("row_option_mark_disposed"),
                        ) {
                            Text(
                                text = stringResource(R.string.diary_mark_disposed),
                                color = destructiveColors.content,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        TextButton(
                            onClick = {
                                diaryViewModel.reopenCase(entry.caseEntity.id)
                                rowMenuEntry = null
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("row_option_reopen"),
                        ) {
                            Text(
                                text = stringResource(R.string.diary_reopen_case),
                                color = amberColors.content,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    TextButton(
                        onClick = {
                            diaryViewModel.deleteHearing(entry.hearing.id)
                            rowMenuEntry = null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("row_option_delete"),
                    ) {
                        Text(
                            text = stringResource(R.string.diary_delete_row),
                            color = destructiveColors.content,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = { rowMenuEntry = null },
                    modifier = Modifier.testTag("row_option_cancel"),
                ) {
                    Text(text = stringResource(R.string.diary_cancel))
                }
            },
        )
    }

    editingCaseDetail?.let { detail ->
        AddEditCaseSheet(
            editingCase = detail.caseEntity,
            initialNextHearingDate = detail.editableNextHearingDate,
            clients = allClients,
            datesWithCases = datesWithCases,
            accentColors = amberColors,
            onQuickCreateClient = diaryViewModel::quickCreateClient,
            onSave = { clientId, caseNo, court, caseType, petitioner, respondent, ourSide, filingDate, nextHearingDate, stage, status, disposalDate, notes, syncNextHearing ->
                diaryViewModel.saveCase(
                    id = detail.caseEntity.id,
                    clientId = clientId,
                    caseNumber = caseNo,
                    court = court,
                    caseType = caseType,
                    petitioner = petitioner,
                    respondent = respondent,
                    ourSide = ourSide,
                    filingDate = filingDate,
                    nextHearingDate = nextHearingDate,
                    currentStage = stage,
                    status = status,
                    disposalDate = disposalDate,
                    notes = notes,
                    syncNextHearingDate = syncNextHearing,
                )
            },
            onDismiss = { editingCaseDetail = null },
        )
    }
}
