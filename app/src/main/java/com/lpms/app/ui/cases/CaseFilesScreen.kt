package com.lpms.app.ui.cases

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.CardCornerShape
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.PillShape
import com.lpms.app.data.AdvocateProfileEntity
import com.lpms.app.data.CaseDetailData
import com.lpms.app.data.CaseListItem
import com.lpms.app.data.CaseType
import com.lpms.app.util.CaseExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CaseFilesScreen(
    caseViewModel: CaseViewModel,
    advocateProfile: AdvocateProfileEntity?,
    onOpenCaseDetail: (Long) -> Unit,
    showAddSheet: Boolean,
    onDismissAddSheet: () -> Unit,
    defaultCourt: String = "",
    defaultCaseType: String = CaseType.CIVIL,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val moduleColors = AppTheme.moduleColors
    val tealColors = moduleColors.caseFiles

    val searchQuery by caseViewModel.caseFilesSearchQuery.collectAsStateWithLifecycle()
    val filterState by caseViewModel.filterState.collectAsStateWithLifecycle()
    val uiState by caseViewModel.caseFilesUiState.collectAsStateWithLifecycle()
    val isCurrentExpanded by caseViewModel.isCurrentExpanded.collectAsStateWithLifecycle()
    val isDisposedExpanded by caseViewModel.isDisposedExpanded.collectAsStateWithLifecycle()
    val availableCourts by caseViewModel.availableCourts.collectAsStateWithLifecycle()
    val clients by caseViewModel.allClients.collectAsStateWithLifecycle()
    val datesWithCases by caseViewModel.datesWithCases.collectAsStateWithLifecycle()
    val caseNotebookLinks by caseViewModel.allCaseNotebookLinks.collectAsStateWithLifecycle()

    var showFilterSheet by remember { mutableStateOf(false) }
    var editingDetail by remember { mutableStateOf<CaseDetailData?>(null) }
    var deletingItem by remember { mutableStateOf<CaseListItem?>(null) }

    val hasAnyFilterOrSearch = searchQuery.isNotBlank() || filterState.hasActiveFilters

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
        ) {
            // Top pill search bar + circular/pill filter button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CaseFilesSearchBar(
                    query = searchQuery,
                    onQueryChange = caseViewModel::setCaseFilesSearchQuery,
                    modifier = Modifier.weight(1f),
                )

                CaseFilesFilterButton(
                    hasActiveFilters = filterState.hasActiveFilters,
                    onClick = { showFilterSheet = true },
                )
            }

            if (uiState.isEmpty) {
                CaseFilesEmptyState(
                    hasAnyFilterOrSearch = hasAnyFilterOrSearch && uiState.totalCaseCount > 0,
                    onResetFilters = {
                        caseViewModel.setCaseFilesSearchQuery("")
                        caseViewModel.resetFilterState()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("case_files_list"),
                    contentPadding = PaddingValues(bottom = 96.dp),
                ) {
                    // Section 1: Current Cases
                    if (uiState.currentCases.isNotEmpty()) {
                        stickyHeader(key = "header_current_cases") {
                            CollapsibleSectionHeader(
                                title = stringResource(R.string.case_files_section_current),
                                count = uiState.currentCases.size,
                                expanded = isCurrentExpanded,
                                onToggle = caseViewModel::toggleCurrentExpanded,
                                testTag = "section_header_current",
                            )
                        }

                        if (isCurrentExpanded) {
                            items(
                                items = uiState.currentCases,
                                key = { "current_${it.caseEntity.id}" },
                            ) { item ->
                                CaseFileRow(
                                    item = item,
                                    onOpen = { onOpenCaseDetail(item.caseEntity.id) },
                                    onEdit = {
                                        coroutineScope.launch {
                                            editingDetail = caseViewModel.getCaseDetailOnce(item.caseEntity.id)
                                        }
                                    },
                                    onShare = {
                                        coroutineScope.launch {
                                            val detail = caseViewModel.getCaseDetailOnce(item.caseEntity.id)
                                            if (detail != null) {
                                                CaseExporter.shareCaseSummary(context, detail)
                                            }
                                        }
                                    },
                                    onExportPdf = {
                                        coroutineScope.launch {
                                            val detail = caseViewModel.getCaseDetailOnce(item.caseEntity.id)
                                            if (detail != null) {
                                                val file = withContext(Dispatchers.IO) {
                                                    runCatching {
                                                        CaseExporter.generateCasePdfFile(
                                                            context = context,
                                                            detail = detail,
                                                            advocateProfile = advocateProfile,
                                                        )
                                                    }.getOrNull()
                                                }
                                                if (file != null) {
                                                    CaseExporter.sharePdfFile(
                                                        context = context,
                                                        pdfFile = file,
                                                        caseNumber = detail.caseEntity.caseNumber,
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    onToggleDisposed = {
                                        caseViewModel.markCaseDisposed(item.caseEntity.id)
                                    },
                                    onDelete = { deletingItem = item },
                                    modifier = Modifier
                                        .animateItem()
                                        .padding(horizontal = 16.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }

                    // Section 2: Disposed Cases
                    if (uiState.disposedCases.isNotEmpty()) {
                        stickyHeader(key = "header_disposed_cases") {
                            CollapsibleSectionHeader(
                                title = stringResource(R.string.case_files_section_disposed),
                                count = uiState.disposedCases.size,
                                expanded = isDisposedExpanded,
                                onToggle = caseViewModel::toggleDisposedExpanded,
                                testTag = "section_header_disposed",
                            )
                        }

                        if (isDisposedExpanded) {
                            items(
                                items = uiState.disposedCases,
                                key = { "disposed_${it.caseEntity.id}" },
                            ) { item ->
                                CaseFileRow(
                                    item = item,
                                    onOpen = { onOpenCaseDetail(item.caseEntity.id) },
                                    onEdit = {
                                        coroutineScope.launch {
                                            editingDetail = caseViewModel.getCaseDetailOnce(item.caseEntity.id)
                                        }
                                    },
                                    onShare = {
                                        coroutineScope.launch {
                                            val detail = caseViewModel.getCaseDetailOnce(item.caseEntity.id)
                                            if (detail != null) {
                                                CaseExporter.shareCaseSummary(context, detail)
                                            }
                                        }
                                    },
                                    onExportPdf = {
                                        coroutineScope.launch {
                                            val detail = caseViewModel.getCaseDetailOnce(item.caseEntity.id)
                                            if (detail != null) {
                                                val file = withContext(Dispatchers.IO) {
                                                    runCatching {
                                                        CaseExporter.generateCasePdfFile(
                                                            context = context,
                                                            detail = detail,
                                                            advocateProfile = advocateProfile,
                                                        )
                                                    }.getOrNull()
                                                }
                                                if (file != null) {
                                                    CaseExporter.sharePdfFile(
                                                        context = context,
                                                        pdfFile = file,
                                                        caseNumber = detail.caseEntity.caseNumber,
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    onToggleDisposed = {
                                        caseViewModel.reopenCase(item.caseEntity.id)
                                    },
                                    onDelete = { deletingItem = item },
                                    modifier = Modifier
                                        .animateItem()
                                        .padding(horizontal = 16.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        FilterSortSheet(
            currentState = filterState,
            availableCourts = availableCourts,
            clients = clients,
            onApply = caseViewModel::applyFilterState,
            onReset = caseViewModel::resetFilterState,
            onDismiss = { showFilterSheet = false },
        )
    }

    if (showAddSheet) {
        AddEditCaseSheet(
            editingCase = null,
            initialNextHearingDate = null,
            clients = clients,
            datesWithCases = datesWithCases,
            defaultCourt = defaultCourt,
            defaultCaseType = defaultCaseType,
            accentColors = tealColors,
            onQuickCreateClient = caseViewModel::quickCreateClient,
            onSave = { clientId, caseNo, court, caseType, petitioner, respondent, ourSide, filingDate, nextHearingDate, stage, status, disposalDate, notes, syncNextHearing ->
                caseViewModel.saveCase(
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
            onDismiss = onDismissAddSheet,
        )
    }

    editingDetail?.let { detailToEdit ->
        AddEditCaseSheet(
            editingCase = detailToEdit.caseEntity,
            initialNextHearingDate = detailToEdit.editableNextHearingDate,
            clients = clients,
            datesWithCases = datesWithCases,
            accentColors = tealColors,
            onQuickCreateClient = caseViewModel::quickCreateClient,
            onSave = { clientId, caseNo, court, caseType, petitioner, respondent, ourSide, filingDate, nextHearingDate, stage, status, disposalDate, notes, syncNextHearing ->
                caseViewModel.saveCase(
                    id = detailToEdit.caseEntity.id,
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
            onDismiss = { editingDetail = null },
        )
    }

    deletingItem?.let { itemToDelete ->
        val hasLinkedNotebook = caseNotebookLinks.containsKey(itemToDelete.caseEntity.id)
        var alsoDeleteNotebook by remember(itemToDelete.caseEntity.id) { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { deletingItem = null },
            shape = CardCornerShape,
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.case_delete_title),
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            text = {
                val baseMsg = stringResource(R.string.case_delete_all_hearings_message)
                val docCount = itemToDelete.documentCount
                val noteCount = itemToDelete.noteCount
                val draftCount = itemToDelete.draftCount
                val parts = buildList {
                    if (docCount > 0 || noteCount > 0) {
                        add(stringResource(R.string.case_delete_with_counts_prefix, docCount, noteCount))
                    }
                    add(baseMsg)
                    if (draftCount > 0) {
                        add(
                            if (draftCount == 1) {
                                stringResource(R.string.case_delete_drafts_kept_singular)
                            } else {
                                stringResource(R.string.case_delete_drafts_kept_plural, draftCount)
                            }
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = parts.joinToString("\n\n"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (hasLinkedNotebook) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { alsoDeleteNotebook = !alsoDeleteNotebook }
                                .padding(vertical = 4.dp)
                                .testTag("delete_case_also_notebook_checkbox_row"),
                        ) {
                            Checkbox(
                                checked = alsoDeleteNotebook,
                                onCheckedChange = { alsoDeleteNotebook = it },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = moduleColors.destructive.content,
                                ),
                                modifier = Modifier.testTag("delete_case_also_notebook_checkbox"),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.case_delete_also_notebook),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val idToDelete = itemToDelete.caseEntity.id
                        val deleteNb = hasLinkedNotebook && alsoDeleteNotebook
                        deletingItem = null
                        caseViewModel.deleteCase(
                            caseId = idToDelete,
                            alsoDeleteNotebook = deleteNb,
                        )
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = moduleColors.destructive.content),
                    modifier = Modifier.testTag("confirm_delete_case_file"),
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingItem = null }) {
                    Text(stringResource(R.string.diary_cancel))
                }
            },
        )
    }
}

@Composable
private fun CaseFilesSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tealColors = AppTheme.moduleColors.caseFiles
    var isFocused by remember { mutableStateOf(false) }

    Surface(
        shape = PillShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier.height(50.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = if (isFocused) tealColors.content else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.case_files_search_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(tealColors.content),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { isFocused = it.isFocused }
                        .testTag("case_files_search_field"),
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.diary_clear_date),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CaseFilesFilterButton(
    hasActiveFilters: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tealColors = AppTheme.moduleColors.caseFiles
    Surface(
        shape = PillShape,
        color = if (hasActiveFilters) tealColors.container else MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .size(50.dp)
            .clip(PillShape)
            .clickable(onClick = onClick)
            .testTag("case_files_filter_button"),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = stringResource(R.string.cd_filter_sort),
                tint = tealColors.content,
                modifier = Modifier.size(21.dp),
            )

            if (hasActiveFilters) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 9.dp, end = 9.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(tealColors.content)
                        .testTag("filter_active_dot"),
                )
            }
        }
    }
}

@Composable
private fun CollapsibleSectionHeader(
    title: String,
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
) {
    val tealColors = AppTheme.moduleColors.caseFiles
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 0f else -90f,
        animationSpec = tween(durationMillis = 180),
        label = "section_chevron_rotation",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 18.dp, vertical = 10.dp)
                .testTag(testTag),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "$title ($count)",
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = tealColors.content,
            )

            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = stringResource(
                    if (expanded) R.string.cd_collapse_section else R.string.cd_expand_section
                ),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = chevronRotation },
            )
        }
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
        )
    }
}

@Composable
private fun CaseFilesEmptyState(
    hasAnyFilterOrSearch: Boolean,
    onResetFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tealColors = AppTheme.moduleColors.caseFiles
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(tealColors.container),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.FolderOpen,
                contentDescription = null,
                tint = tealColors.content,
                modifier = Modifier.size(34.dp),
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(
                if (hasAnyFilterOrSearch) R.string.case_files_no_match_title else R.string.case_files_empty_title
            ),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = stringResource(
                if (hasAnyFilterOrSearch) R.string.case_files_no_match_hint else R.string.case_files_empty_hint
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        if (hasAnyFilterOrSearch) {
            Spacer(modifier = Modifier.height(16.dp))
            FilledTonalButton(
                onClick = onResetFilters,
                shape = PillShape,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = tealColors.container,
                    contentColor = tealColors.content,
                ),
                modifier = Modifier.testTag("empty_reset_filters_button"),
            ) {
                Text(stringResource(R.string.case_files_reset_filters))
            }
        }
    }
}
