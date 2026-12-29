package com.lpms.app.ui.drafts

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.PillShape
import com.lpms.app.data.Draft
import com.lpms.app.data.DraftFilterCategory
import com.lpms.app.data.DraftPdfExporter
import kotlinx.coroutines.launch

@Composable
fun DraftsScreen(
    draftViewModel: DraftViewModel,
    onOpenDraft: (Long) -> Unit,
    showNewDraftSheet: Boolean,
    onDismissNewDraftSheet: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val moduleColors = AppTheme.moduleColors
    val emerald = moduleColors.drafts

    val searchQuery by draftViewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by draftViewModel.selectedCategory.collectAsStateWithLifecycle()
    val linkedCaseFilterId by draftViewModel.linkedCaseFilterId.collectAsStateWithLifecycle()
    val filteredDrafts by draftViewModel.filteredDrafts.collectAsStateWithLifecycle()
    val allDraftItems by draftViewModel.allDraftItems.collectAsStateWithLifecycle()
    val allCases by draftViewModel.allCases.collectAsStateWithLifecycle()
    val profile by draftViewModel.profile.collectAsStateWithLifecycle()

    var showCaseFilterDialog by remember { mutableStateOf(false) }
    var renamingDraft by remember { mutableStateOf<Draft?>(null) }
    var linkingCaseDraft by remember { mutableStateOf<Draft?>(null) }
    var exportingPdfDraft by remember { mutableStateOf<Draft?>(null) }
    var sharingDraft by remember { mutableStateOf<Draft?>(null) }
    var deletingDraft by remember { mutableStateOf<Draft?>(null) }

    val activeFilterCase = remember(linkedCaseFilterId, allCases) {
        allCases.firstOrNull { it.caseEntity.id == linkedCaseFilterId }
    }
    val hasActiveFilters = searchQuery.isNotBlank() ||
        selectedCategory != DraftFilterCategory.ALL ||
        linkedCaseFilterId != null

    val duplicatedMsg = stringResource(R.string.draft_duplicated_msg)
    val exportFailedMsg = stringResource(R.string.draft_export_failed_msg)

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
            // Large heading "Drafts"
            Text(
                text = stringResource(R.string.drafts_heading),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .padding(top = 4.dp, bottom = 12.dp)
                    .testTag("drafts_heading"),
            )

            // Pill search field
            DraftsSearchBar(
                query = searchQuery,
                onQueryChange = draftViewModel::setSearchQuery,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Horizontal filter chips (All, Notice, Petition, Agreement, Affidavit, Other, Linked case)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(items = DraftFilterCategory.entries, key = { it.name }) { category ->
                    val selected = selectedCategory == category
                    FilterChip(
                        selected = selected,
                        onClick = { draftViewModel.setCategory(category) },
                        label = {
                            Text(
                                text = category.label,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            )
                        },
                        shape = PillShape,
                        border = null,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            selectedContainerColor = emerald.container,
                            selectedLabelColor = emerald.content,
                        ),
                        modifier = Modifier.testTag("draft_filter_${category.name.lowercase()}"),
                    )
                }

                item(key = "filter_linked_case") {
                    val isCaseActive = linkedCaseFilterId != null
                    val labelText = activeFilterCase?.caseEntity?.caseNumber?.takeIf { it.isNotBlank() }
                        ?: stringResource(R.string.drafts_filter_linked_case)
                    FilterChip(
                        selected = isCaseActive,
                        onClick = { showCaseFilterDialog = true },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Folder,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        trailingIcon = if (isCaseActive) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_clear_search),
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { draftViewModel.setLinkedCaseFilter(null) },
                                )
                            }
                        } else {
                            null
                        },
                        label = {
                            Text(
                                text = labelText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (isCaseActive) FontWeight.SemiBold else FontWeight.Medium,
                            )
                        },
                        shape = PillShape,
                        border = null,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            selectedContainerColor = emerald.container,
                            selectedLabelColor = emerald.content,
                            selectedLeadingIconColor = emerald.content,
                            selectedTrailingIconColor = emerald.content,
                        ),
                        modifier = Modifier.testTag("draft_filter_linked_case"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (filteredDrafts.isEmpty()) {
                DraftsEmptyState(
                    isFilteredEmpty = hasActiveFilters && allDraftItems.isNotEmpty(),
                    onResetFilters = draftViewModel::resetFilters,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("drafts_list"),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = 96.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(items = filteredDrafts, key = { it.draft.id }) { item ->
                        DraftRow(
                            item = item,
                            onOpen = { onOpenDraft(item.draft.id) },
                            onRename = { renamingDraft = item.draft },
                            onDuplicate = {
                                draftViewModel.duplicateDraft(item.draft.id) {
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(duplicatedMsg)
                                    }
                                }
                            },
                            onLinkCase = { linkingCaseDraft = item.draft },
                            onExportPdf = { exportingPdfDraft = item.draft },
                            onShare = { sharingDraft = item.draft },
                            onDelete = { deletingDraft = item.draft },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 84.dp),
        )
    }

    if (showNewDraftSheet) {
        NewDraftSheet(
            cases = allCases,
            preselectedCaseId = linkedCaseFilterId,
            onCreateDraft = { templateType, customTitle, caseId ->
                onDismissNewDraftSheet()
                coroutineScope.launch {
                    val newId = draftViewModel.createDraftFromTemplate(
                        templateType = templateType,
                        customTitle = customTitle,
                        caseId = caseId,
                    )
                    onOpenDraft(newId)
                }
            },
            onDismiss = onDismissNewDraftSheet,
        )
    }

    if (showCaseFilterDialog) {
        DraftCasePickerDialog(
            title = stringResource(R.string.draft_filter_case_title),
            noneOptionLabel = stringResource(R.string.drafts_all_cases),
            selectedCaseId = linkedCaseFilterId,
            cases = allCases,
            onSelectCase = { draftViewModel.setLinkedCaseFilter(it) },
            onDismiss = { showCaseFilterDialog = false },
        )
    }

    renamingDraft?.let { draft ->
        DraftRenameDialog(
            initialTitle = draft.title,
            onConfirm = { newTitle ->
                draftViewModel.renameDraft(draft.id, newTitle)
                renamingDraft = null
            },
            onDismiss = { renamingDraft = null },
        )
    }

    linkingCaseDraft?.let { draft ->
        DraftCasePickerDialog(
            title = stringResource(R.string.draft_link_case_title),
            noneOptionLabel = stringResource(R.string.draft_unlink_case),
            selectedCaseId = draft.caseId,
            cases = allCases,
            onSelectCase = { newCaseId ->
                draftViewModel.updateDraftCaseLink(draft.id, newCaseId)
            },
            onDismiss = { linkingCaseDraft = null },
        )
    }

    exportingPdfDraft?.let { draft ->
        val liveDraft = allDraftItems.firstOrNull { it.draft.id == draft.id }?.draft ?: draft
        DraftExportPdfSheet(
            draftTitle = liveDraft.title,
            useLetterhead = liveDraft.useLetterhead,
            profile = profile,
            onToggleLetterhead = { enabled ->
                draftViewModel.updateUseLetterhead(liveDraft.id, enabled)
            },
            onSharePdf = {
                coroutineScope.launch {
                    runCatching {
                        DraftPdfExporter.createPdfInCache(
                            context = context,
                            draft = liveDraft,
                            profile = profile,
                            useLetterhead = liveDraft.useLetterhead,
                        )
                    }.onSuccess { file ->
                        DraftPdfExporter.sharePdf(context, file, liveDraft.title)
                    }.onFailure {
                        snackbarHostState.showSnackbar(exportFailedMsg)
                    }
                }
            },
            onSaveToDownloads = {
                coroutineScope.launch {
                    runCatching {
                        DraftPdfExporter.savePdfToDownloads(
                            context = context,
                            draft = liveDraft,
                            profile = profile,
                            useLetterhead = liveDraft.useLetterhead,
                        )
                    }.onSuccess { savedName ->
                        snackbarHostState.showSnackbar(
                            context.getString(R.string.draft_saved_downloads_msg, savedName)
                        )
                    }.onFailure {
                        snackbarHostState.showSnackbar(exportFailedMsg)
                    }
                }
            },
            onDismiss = { exportingPdfDraft = null },
        )
    }

    sharingDraft?.let { draft ->
        val liveDraft = allDraftItems.firstOrNull { it.draft.id == draft.id }?.draft ?: draft
        DraftShareChoiceSheet(
            draftTitle = liveDraft.title,
            onSharePdf = {
                coroutineScope.launch {
                    runCatching {
                        DraftPdfExporter.createPdfInCache(
                            context = context,
                            draft = liveDraft,
                            profile = profile,
                            useLetterhead = liveDraft.useLetterhead,
                        )
                    }.onSuccess { file ->
                        DraftPdfExporter.sharePdf(context, file, liveDraft.title)
                    }.onFailure {
                        snackbarHostState.showSnackbar(exportFailedMsg)
                    }
                }
            },
            onShareText = {
                DraftPdfExporter.shareText(context, liveDraft)
            },
            onDismiss = { sharingDraft = null },
        )
    }

    deletingDraft?.let { draft ->
        DraftDeleteConfirmDialog(
            draftTitle = draft.title,
            onConfirm = {
                draftViewModel.deleteDraft(draft.id)
                deletingDraft = null
            },
            onDismiss = { deletingDraft = null },
        )
    }
}

@Composable
private fun DraftsSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val emerald = AppTheme.moduleColors.drafts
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
                tint = if (isFocused) emerald.content else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.drafts_search_hint),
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
                    cursorBrush = SolidColor(emerald.content),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { isFocused = it.isFocused }
                        .testTag("drafts_search_field"),
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_clear_search),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DraftsEmptyState(
    isFilteredEmpty: Boolean,
    onResetFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val emerald = AppTheme.moduleColors.drafts
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(emerald.container),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.EditNote,
                contentDescription = null,
                tint = emerald.content,
                modifier = Modifier.size(34.dp),
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(
                if (isFilteredEmpty) R.string.drafts_no_match_title else R.string.drafts_empty_message
            ),
            style = if (isFilteredEmpty) {
                MaterialTheme.typography.titleMedium
            } else {
                MaterialTheme.typography.bodyLarge
            },
            color = if (isFilteredEmpty) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            textAlign = TextAlign.Center,
        )

        if (isFilteredEmpty) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.drafts_no_match_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(16.dp))
            FilledTonalButton(
                onClick = onResetFilters,
                shape = PillShape,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = emerald.container,
                    contentColor = emerald.content,
                ),
                modifier = Modifier.testTag("drafts_reset_filters_button"),
            ) {
                Text(stringResource(R.string.drafts_reset_filters))
            }
        }
    }
}
