package com.lpms.app.ui.diary

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupProperties
import com.example.R
import com.example.ui.theme.DiaryDisposedBg
import com.example.ui.theme.DiaryDisposedBorder
import com.example.ui.theme.DiaryDisposedText
import com.example.ui.theme.DiaryGridLine
import com.example.ui.theme.DiaryPageBg
import com.example.ui.theme.DiarySubtleDivider
import com.example.ui.theme.DiaryTextPrimary
import com.example.ui.theme.DiaryTextSecondary
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.LpmsNavy
import com.lpms.app.data.CaseEntity
import com.lpms.app.data.DiaryDate
import com.lpms.app.data.DiaryEntry
import com.lpms.app.data.HearingStage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal const val COL_PREV_DATE_WEIGHT = 0.145f
internal const val COL_CASE_COURT_WEIGHT = 0.245f
internal const val COL_PARTIES_WEIGHT = 0.295f
internal const val COL_POSITION_WEIGHT = 0.17f
internal const val COL_NEXT_DATE_WEIGHT = 0.145f

private data class RowTextSnapshot(
    val caseNumber: String,
    val court: String,
    val parties: String,
    val positionStage: String,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DiaryRow(
    pageDate: String,
    rowIndex: Int,
    entry: DiaryEntry?,
    existingCases: List<CaseEntity>,
    onTextChange: (caseNumber: String, court: String, parties: String, positionStage: String) -> Unit,
    onSelectExistingCase: (Long) -> Unit,
    onOpenCaseDetail: (Long) -> Unit,
    onPickPreviousDate: () -> Unit,
    onPickNextDate: () -> Unit,
    onLongPressRow: (DiaryEntry) -> Unit,
    flushSaveTrigger: Int = 0,
    onCellFocusChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()
    val rowBringIntoView = remember { BringIntoViewRequester() }
    val isDisposed = entry?.caseEntity?.isDisposed == true
    val hasCaseIdentity = entry != null && (
        entry.caseEntity.caseNumber.isNotBlank() ||
            entry.caseEntity.court.isNotBlank() ||
            entry.caseEntity.displayParties.isNotBlank()
        )

    val persistedSnapshot = remember(
        entry?.caseEntity?.id,
        entry?.caseEntity?.caseNumber,
        entry?.caseEntity?.court,
        entry?.caseEntity?.parties,
        entry?.caseEntity?.petitioner,
        entry?.caseEntity?.respondent,
        entry?.hearing?.purpose,
    ) {
        RowTextSnapshot(
            caseNumber = entry?.caseEntity?.caseNumber.orEmpty(),
            court = entry?.caseEntity?.court.orEmpty(),
            parties = entry?.caseEntity?.displayParties.orEmpty(),
            positionStage = entry?.hearing?.purpose.orEmpty(),
        )
    }

    var localSnapshot by remember(pageDate, rowIndex) { mutableStateOf(persistedSnapshot) }
    var lastPersisted by remember(pageDate, rowIndex) { mutableStateOf(persistedSnapshot) }
    var isCaseNoFocused by remember(pageDate, rowIndex) { mutableStateOf(false) }
    var isCourtFocused by remember(pageDate, rowIndex) { mutableStateOf(false) }
    var isPartiesFocused by remember(pageDate, rowIndex) { mutableStateOf(false) }
    var suggestionsDismissedFor by remember(pageDate, rowIndex) { mutableStateOf<String?>(null) }
    var isStageFocused by remember(pageDate, rowIndex) { mutableStateOf(false) }
    var stageSuggestionsDismissed by remember(pageDate, rowIndex) { mutableStateOf(false) }

    var isInlineAuthoring by remember(pageDate, rowIndex) { mutableStateOf(!hasCaseIdentity) }
    var wasAuthoring by remember(pageDate, rowIndex) { mutableStateOf(false) }

    val isIdentityFieldFocused = isCaseNoFocused || isCourtFocused || isPartiesFocused
    val isAnyCellFocused = isIdentityFieldFocused || isStageFocused

    LaunchedEffect(isIdentityFieldFocused) {
        if (isIdentityFieldFocused) {
            wasAuthoring = true
        }
    }

    LaunchedEffect(hasCaseIdentity, isIdentityFieldFocused) {
        if (hasCaseIdentity && !isIdentityFieldFocused) {
            if (wasAuthoring) {
                delay(200)
                wasAuthoring = false
            }
            isInlineAuthoring = false
        } else if (!hasCaseIdentity) {
            isInlineAuthoring = true
        }
    }

    val isLinkedRedirectRow = hasCaseIdentity && !isInlineAuthoring

    // Sync genuine external updates (Room initial load, carry-forward, Case Detail edits, suggestion pick)
    LaunchedEffect(pageDate, rowIndex, persistedSnapshot) {
        if (persistedSnapshot != lastPersisted) {
            localSnapshot = persistedSnapshot
            lastPersisted = persistedSnapshot
        }
    }

    // Keep focused row cleanly visible above the soft keyboard
    LaunchedEffect(isAnyCellFocused) {
        if (isAnyCellFocused) {
            delay(180)
            rowBringIntoView.bringIntoView()
        }
    }

    // Report cell editing state and flush immediately on blur
    val latestOnCellFocusChanged by rememberUpdatedState(onCellFocusChanged)
    LaunchedEffect(isAnyCellFocused) {
        latestOnCellFocusChanged(isAnyCellFocused)
        if (!isAnyCellFocused && localSnapshot != lastPersisted) {
            lastPersisted = localSnapshot
            onTextChange(
                localSnapshot.caseNumber,
                localSnapshot.court,
                localSnapshot.parties,
                localSnapshot.positionStage,
            )
        }
    }

    // Flush immediately if parent requests save right before a page flip
    LaunchedEffect(flushSaveTrigger) {
        if (flushSaveTrigger > 0 && localSnapshot != lastPersisted) {
            lastPersisted = localSnapshot
            onTextChange(
                localSnapshot.caseNumber,
                localSnapshot.court,
                localSnapshot.parties,
                localSnapshot.positionStage,
            )
        }
    }

    // Auto-save inline text edits smoothly
    LaunchedEffect(pageDate, rowIndex, localSnapshot) {
        if (localSnapshot != lastPersisted) {
            delay(300)
            lastPersisted = localSnapshot
            onTextChange(
                localSnapshot.caseNumber,
                localSnapshot.court,
                localSnapshot.parties,
                localSnapshot.positionStage,
            )
        }
    }

    // Flush unsaved typing immediately if user exits or flips mid-edit
    val latestLocal by rememberUpdatedState(localSnapshot)
    val latestPersisted by rememberUpdatedState(lastPersisted)
    val latestOnTextChange by rememberUpdatedState(onTextChange)
    DisposableEffect(pageDate, rowIndex) {
        onDispose {
            latestOnCellFocusChanged(false)
            if (latestLocal != latestPersisted) {
                latestOnTextChange(
                    latestLocal.caseNumber,
                    latestLocal.court,
                    latestLocal.parties,
                    latestLocal.positionStage,
                )
            }
        }
    }

    val query = localSnapshot.caseNumber.trim()
    val matchingSuggestions = remember(query, existingCases, entry?.caseEntity?.id) {
        if (query.isEmpty()) {
            emptyList()
        } else {
            existingCases.filter { candidate ->
                candidate.caseNumber.isNotBlank() &&
                    candidate.id != entry?.caseEntity?.id &&
                    candidate.caseNumber.contains(query, ignoreCase = true)
            }.take(5)
        }
    }
    val showSuggestions = !isLinkedRedirectRow &&
        isCaseNoFocused &&
        matchingSuggestions.isNotEmpty() &&
        suggestionsDismissedFor != query

    val stageQuery = localSnapshot.positionStage.trim()
    val matchingStages = remember(stageQuery) {
        if (stageQuery.isEmpty()) {
            HearingStage.commonStages
        } else {
            HearingStage.commonStages.filter { stage ->
                stage.contains(stageQuery, ignoreCase = true) &&
                    !stage.equals(stageQuery, ignoreCase = true)
            }
        }
    }
    val showStageSuggestions = isStageFocused &&
        !stageSuggestionsDismissed &&
        matchingStages.isNotEmpty()

    val textDecoration = if (isDisposed) TextDecoration.LineThrough else TextDecoration.None
    val inkColor = if (isDisposed) DiaryTextSecondary else DiaryTextPrimary
    val linkedCaseNoColor = if (isDisposed) DiaryTextSecondary else LpmsNavy
    val prevDateDisplay = entry?.hearing?.previousDate?.let { DiaryDate.formatTableDate(it) }.orEmpty()
    val nextDateDisplay = entry?.hearing?.nextDate?.let { DiaryDate.formatTableDate(it) }.orEmpty()

    val triggerLongPress: () -> Unit = {
        if (entry != null) {
            onLongPressRow(entry)
        }
    }

    val openLinkedCase: () -> Unit = {
        entry?.let { onOpenCaseDetail(it.caseEntity.id) }
    }

    fun requestRowIntoView() {
        coroutineScope.launch {
            rowBringIntoView.bringIntoView()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .bringIntoViewRequester(rowBringIntoView)
            .background(DiaryPageBg)
            .testTag("diary_row_${pageDate}_$rowIndex"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .heightIn(min = 48.dp)
                .combinedClickable(
                    onClick = {},
                    onLongClick = triggerLongPress,
                ),
        ) {
            GridVerticalLine()

            // Column 1: Previous Date (dd/MM/yy, opens date picker)
            Box(
                modifier = Modifier
                    .weight(COL_PREV_DATE_WEIGHT)
                    .fillMaxHeight()
                    .combinedClickable(
                        onClick = onPickPreviousDate,
                        onLongClick = triggerLongPress,
                    )
                    .padding(horizontal = 2.dp, vertical = 6.dp)
                    .testTag("cell_prev_date_${pageDate}_$rowIndex"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = prevDateDisplay,
                    fontFamily = LoraFontFamily,
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                    color = inkColor,
                    textDecoration = textDecoration,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            GridVerticalLine()

            // Column 2: Case Number / Name of the Court
            Box(
                modifier = Modifier
                    .weight(COL_CASE_COURT_WEIGHT)
                    .fillMaxHeight()
                    .combinedClickable(
                        onClick = if (isLinkedRedirectRow) openLinkedCase else ({}),
                        onLongClick = triggerLongPress,
                    )
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("cell_case_court_${pageDate}_$rowIndex"),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (isLinkedRedirectRow) {
                        Text(
                            text = localSnapshot.caseNumber,
                            fontFamily = LoraFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            color = linkedCaseNoColor,
                            textDecoration = textDecoration,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 18.dp)
                                .testTag("cell_case_no_${pageDate}_$rowIndex"),
                        )

                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = DiarySubtleDivider.copy(alpha = 0.8f),
                            modifier = Modifier.padding(vertical = 2.dp),
                        )

                        Text(
                            text = localSnapshot.court,
                            fontFamily = LoraFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp,
                            color = DiaryTextSecondary,
                            textDecoration = textDecoration,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 18.dp)
                                .testTag("cell_court_${pageDate}_$rowIndex"),
                        )
                    } else {
                        BasicTextField(
                            value = localSnapshot.caseNumber,
                            onValueChange = { updated ->
                                suggestionsDismissedFor = null
                                localSnapshot = localSnapshot.copy(caseNumber = updated)
                                requestRowIntoView()
                            },
                            textStyle = TextStyle(
                                fontFamily = LoraFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                color = inkColor,
                                textDecoration = textDecoration,
                            ),
                            cursorBrush = SolidColor(LpmsNavy),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 18.dp)
                                .onFocusChanged { isCaseNoFocused = it.isFocused }
                                .testTag("cell_case_no_${pageDate}_$rowIndex"),
                        )

                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = DiarySubtleDivider.copy(alpha = 0.8f),
                            modifier = Modifier.padding(vertical = 2.dp),
                        )

                        BasicTextField(
                            value = localSnapshot.court,
                            onValueChange = { updated ->
                                localSnapshot = localSnapshot.copy(court = updated)
                                requestRowIntoView()
                            },
                            textStyle = TextStyle(
                                fontFamily = LoraFontFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 10.5.sp,
                                lineHeight = 13.sp,
                                color = DiaryTextSecondary,
                                textDecoration = textDecoration,
                            ),
                            cursorBrush = SolidColor(LpmsNavy),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 18.dp)
                                .onFocusChanged { isCourtFocused = it.isFocused }
                                .testTag("cell_court_${pageDate}_$rowIndex"),
                        )
                    }

                    if (isDisposed) {
                        Surface(
                            shape = RoundedCornerShape(3.dp),
                            color = DiaryDisposedBg,
                            border = BorderStroke(0.75.dp, DiaryDisposedBorder),
                            modifier = Modifier
                                .padding(top = 3.dp)
                                .testTag("disposed_tag_${pageDate}_$rowIndex"),
                        ) {
                            Text(
                                text = stringResource(R.string.diary_disposed_tag),
                                fontFamily = LoraFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 8.5.sp,
                                lineHeight = 10.sp,
                                color = DiaryDisposedText,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                        }
                    }
                }

                // Autocomplete suggestion dropdown for existing cases (on empty/unlinked rows)
                DropdownMenu(
                    expanded = showSuggestions,
                    onDismissRequest = { suggestionsDismissedFor = query },
                    properties = PopupProperties(focusable = false),
                ) {
                    matchingSuggestions.forEach { candidate ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        text = candidate.caseNumber,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val subtitle = listOf(candidate.court, candidate.displayParties)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" · ")
                                    if (subtitle.isNotBlank()) {
                                        Text(
                                            text = subtitle,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            },
                            onClick = {
                                suggestionsDismissedFor = candidate.caseNumber
                                val filled = RowTextSnapshot(
                                    caseNumber = candidate.caseNumber,
                                    court = candidate.court,
                                    parties = candidate.displayParties,
                                    positionStage = localSnapshot.positionStage.ifBlank { candidate.currentStage },
                                )
                                localSnapshot = filled
                                lastPersisted = filled
                                wasAuthoring = false
                                isInlineAuthoring = false
                                focusManager.clearFocus(force = true)
                                onSelectExistingCase(candidate.id)
                            },
                        )
                    }
                }
            }

            GridVerticalLine()

            // Column 3: Party Name Versus
            Box(
                modifier = Modifier
                    .weight(COL_PARTIES_WEIGHT)
                    .fillMaxHeight()
                    .combinedClickable(
                        onClick = if (isLinkedRedirectRow) openLinkedCase else ({}),
                        onLongClick = triggerLongPress,
                    )
                    .padding(horizontal = 5.dp, vertical = 5.dp),
                contentAlignment = Alignment.TopStart,
            ) {
                if (isLinkedRedirectRow) {
                    Text(
                        text = localSnapshot.parties,
                        fontFamily = LoraFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = inkColor,
                        textDecoration = textDecoration,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 36.dp)
                            .testTag("cell_parties_${pageDate}_$rowIndex"),
                    )
                } else {
                    BasicTextField(
                        value = localSnapshot.parties,
                        onValueChange = { updated ->
                            localSnapshot = localSnapshot.copy(parties = updated)
                            requestRowIntoView()
                        },
                        textStyle = TextStyle(
                            fontFamily = LoraFontFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = inkColor,
                            textDecoration = textDecoration,
                        ),
                        cursorBrush = SolidColor(LpmsNavy),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 36.dp)
                            .onFocusChanged { isPartiesFocused = it.isFocused }
                            .testTag("cell_parties_${pageDate}_$rowIndex"),
                    )
                }
            }

            GridVerticalLine()

            // Column 4: Position / Stage (free text with common stage suggestions on tap)
            Box(
                modifier = Modifier
                    .weight(COL_POSITION_WEIGHT)
                    .fillMaxHeight()
                    .combinedClickable(
                        onClick = {},
                        onLongClick = triggerLongPress,
                    )
                    .padding(horizontal = 4.dp, vertical = 5.dp),
                contentAlignment = Alignment.TopStart,
            ) {
                BasicTextField(
                    value = localSnapshot.positionStage,
                    onValueChange = { updated ->
                        stageSuggestionsDismissed = false
                        localSnapshot = localSnapshot.copy(positionStage = updated)
                        requestRowIntoView()
                    },
                    textStyle = TextStyle(
                        fontFamily = LoraFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp,
                        color = inkColor,
                        textDecoration = textDecoration,
                    ),
                    cursorBrush = SolidColor(LpmsNavy),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 36.dp)
                        .onFocusChanged { state ->
                            isStageFocused = state.isFocused
                            if (state.isFocused) {
                                stageSuggestionsDismissed = false
                            }
                        }
                        .testTag("cell_position_${pageDate}_$rowIndex"),
                )

                DropdownMenu(
                    expanded = showStageSuggestions,
                    onDismissRequest = { stageSuggestionsDismissed = true },
                    properties = PopupProperties(focusable = false),
                ) {
                    matchingStages.forEach { stageOption ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stageOption,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            },
                            onClick = {
                                stageSuggestionsDismissed = true
                                localSnapshot = localSnapshot.copy(positionStage = stageOption)
                            },
                            modifier = Modifier.testTag("stage_suggestion_${stageOption.lowercase()}"),
                        )
                    }
                }
            }

            GridVerticalLine()

            // Column 5: Next Date (dd/MM/yy, opens date picker unless Disposed)
            Box(
                modifier = Modifier
                    .weight(COL_NEXT_DATE_WEIGHT)
                    .fillMaxHeight()
                    .combinedClickable(
                        onClick = {
                            if (!isDisposed) {
                                onPickNextDate()
                            }
                        },
                        onLongClick = triggerLongPress,
                    )
                    .padding(horizontal = 2.dp, vertical = 6.dp)
                    .testTag("cell_next_date_${pageDate}_$rowIndex"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = nextDateDisplay,
                    fontFamily = LoraFontFamily,
                    fontWeight = if (nextDateDisplay.isNotEmpty() && !isDisposed) {
                        FontWeight.SemiBold
                    } else {
                        FontWeight.Normal
                    },
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                    color = if (isDisposed) DiaryTextSecondary else LpmsNavy,
                    textDecoration = textDecoration,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            GridVerticalLine()
        }

        HorizontalDivider(
            thickness = 0.75.dp,
            color = DiaryGridLine,
        )
    }
}

@Composable
internal fun GridVerticalLine() {
    Box(
        modifier = Modifier
            .width(0.75.dp)
            .fillMaxHeight()
            .background(DiaryGridLine),
    )
}
