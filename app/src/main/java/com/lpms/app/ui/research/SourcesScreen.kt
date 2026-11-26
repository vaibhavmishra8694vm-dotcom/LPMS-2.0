package com.lpms.app.ui.research

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.PillShape
import com.lpms.app.data.SearchResult
import com.lpms.app.data.Source

@Composable
fun SourcesScreen(
    notebookId: Long,
    sourcesViewModel: SourcesViewModel,
    onOpenSourceViewer: (sourceId: Long, initialPage: Int?, initialQuery: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sourcesFlow = remember(notebookId) { sourcesViewModel.observeSources(notebookId) }
    val sources by sourcesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val progressMap by sourcesViewModel.processingProgress.collectAsStateWithLifecycle()
    val ocrJobsMap by sourcesViewModel.ocrJobsState.collectAsStateWithLifecycle()
    val searchState by sourcesViewModel.searchState.collectAsStateWithLifecycle()

    val researchColors = AppTheme.moduleColors.research
    val snackbarHostState = remember { SnackbarHostState() }

    var showAddSheet by remember { mutableStateOf(false) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var renamingSource by remember { mutableStateOf<Source?>(null) }
    var deletingSource by remember { mutableStateOf<Source?>(null) }
    var rescanningSource by remember { mutableStateOf<Source?>(null) }

    val activeQuery = if (searchState.notebookId == notebookId) searchState.query else ""
    val activeResults = if (searchState.notebookId == notebookId) searchState.results else emptyList()
    val isSearching = searchState.notebookId == notebookId && searchState.isSearching

    LaunchedEffect(notebookId) {
        if (searchState.notebookId != notebookId && searchState.query.isNotBlank()) {
            sourcesViewModel.clearSearch(notebookId)
        }
    }

    LaunchedEffect(ocrJobsMap.keys) {
        sourcesViewModel.refreshSearchIfActive(notebookId)
    }

    LaunchedEffect(sourcesViewModel) {
        sourcesViewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            sourcesViewModel.addPdfSources(notebookId, uris)
        }
    }

    val textFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            sourcesViewModel.addTextFileSource(notebookId, uri)
        }
    }

    val photoScanPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            sourcesViewModel.addImageSources(notebookId, uris)
        }
    }

    val enabledCount = remember(sources) { sources.count { it.enabled } }
    val summaryText = if (sources.size == 1) {
        stringResource(R.string.sources_summary_singular, sources.size, enabledCount)
    } else {
        stringResource(R.string.sources_summary_plural, sources.size, enabledCount)
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Button(
                        onClick = { showAddSheet = true },
                        shape = PillShape,
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = researchColors.content,
                            contentColor = researchColors.onAccent,
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("sources_add_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.sources_add_button),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }

                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .testTag("sources_count_summary"),
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                TestSearchPillField(
                    query = activeQuery,
                    isSearching = isSearching,
                    onQueryChange = { sourcesViewModel.updateSearchQuery(notebookId, it) },
                    onClear = { sourcesViewModel.clearSearch(notebookId) },
                )
            }

            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
            )

            when {
                activeQuery.isNotBlank() -> {
                    TestSearchResultsList(
                        query = activeQuery,
                        results = activeResults,
                        isSearching = isSearching,
                        onResultClick = { hit ->
                            onOpenSourceViewer(hit.sourceId, hit.pageNumber, activeQuery)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                sources.isEmpty() -> {
                    SourcesEmptyState(modifier = Modifier.weight(1f))
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("sources_list"),
                        contentPadding = PaddingValues(bottom = 28.dp),
                    ) {
                        itemsIndexed(
                            items = sources,
                            key = { _, source -> source.id },
                        ) { index, source ->
                            SourceRow(
                                source = source,
                                progress = progressMap[source.id],
                                ocrState = ocrJobsMap[source.id],
                                onToggleEnabled = { enabled ->
                                    sourcesViewModel.toggleSourceEnabled(source.id, enabled, notebookId)
                                },
                                onRenameClick = { renamingSource = source },
                                onViewTextClick = {
                                    onOpenSourceViewer(source.id, null, null)
                                },
                                onDeleteClick = { deletingSource = source },
                                onRetryClick = { sourcesViewModel.retrySource(source.id) },
                                onUseOcrClick = { sourcesViewModel.runOcr(source.id) },
                                onCancelOcrClick = { sourcesViewModel.cancelOcr(source.id) },
                                onRescanOcrClick = { rescanningSource = source },
                            )
                            if (index < sources.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 74.dp, end = 20.dp),
                                    thickness = 0.8.dp,
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                                )
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }

    if (showAddSheet) {
        AddSourceSheet(
            onDismiss = { showAddSheet = false },
            onPickPdfClick = {
                pdfPickerLauncher.launch(arrayOf("application/pdf"))
            },
            onAddNoteClick = { showNoteDialog = true },
            onAddLinkClick = { showLinkDialog = true },
            onPickTextFileClick = {
                textFilePickerLauncher.launch(arrayOf("text/plain"))
            },
            onPickPhotoScanClick = {
                photoScanPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
        )
    }

    if (showNoteDialog) {
        AddNoteDialog(
            onDismiss = { showNoteDialog = false },
            onSave = { title, body ->
                showNoteDialog = false
                sourcesViewModel.addNoteSource(notebookId, title, body)
            },
        )
    }

    if (showLinkDialog) {
        AddLinkDialog(
            onDismiss = { showLinkDialog = false },
            onAdd = { url ->
                showLinkDialog = false
                sourcesViewModel.addLinkSource(notebookId, url)
            },
        )
    }

    renamingSource?.let { source ->
        RenameSourceDialog(
            initialTitle = source.title,
            onDismiss = { renamingSource = null },
            onConfirm = { newTitle ->
                renamingSource = null
                sourcesViewModel.renameSource(source.id, newTitle, notebookId)
            },
        )
    }

    deletingSource?.let { source ->
        DeleteSourceDialog(
            sourceTitle = source.title,
            onDismiss = { deletingSource = null },
            onConfirmDelete = {
                deletingSource = null
                sourcesViewModel.deleteSource(source.id, notebookId)
            },
        )
    }

    rescanningSource?.let { source ->
        RescanWithOcrDialog(
            onDismiss = { rescanningSource = null },
            onConfirm = {
                rescanningSource = null
                sourcesViewModel.runOcr(source.id)
            },
        )
    }
}

@Composable
private fun TestSearchPillField(
    query: String,
    isSearching: Boolean,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
) {
    val researchColors = AppTheme.moduleColors.research

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(PillShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (query.isEmpty()) {
                Text(
                    text = stringResource(R.string.sources_test_search_hint),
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
                cursorBrush = SolidColor(researchColors.content),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sources_test_search_input"),
            )
        }
        if (isSearching) {
            CircularProgressIndicator(
                strokeWidth = 2.dp,
                color = researchColors.content,
                modifier = Modifier
                    .padding(horizontal = 10.dp)
                    .size(16.dp),
            )
        } else if (query.isNotEmpty()) {
            IconButton(
                onClick = onClear,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("sources_test_search_clear"),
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

@Composable
private fun TestSearchResultsList(
    query: String,
    results: List<SearchResult>,
    isSearching: Boolean,
    onResultClick: (SearchResult) -> Unit,
    modifier: Modifier = Modifier,
) {
    val researchColors = AppTheme.moduleColors.research

    if (!isSearching && results.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp, vertical = 32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.sources_search_no_results),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("sources_search_empty"),
            )
        }
        return
    }

    val grouped = remember(results) {
        results.groupBy { it.sourceId to it.sourceTitle }.entries.toList()
    }
    val usedExpansions = remember(results) {
        results.firstOrNull()?.usedExpansions.orEmpty()
    }

    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sources_search_results_list"),
        contentPadding = PaddingValues(vertical = 8.dp),
    ) {
        if (usedExpansions.isNotEmpty()) {
            item(key = "test_search_also_searched") {
                Text(
                    text = stringResource(
                        R.string.chat_also_searched,
                        usedExpansions.joinToString(", "),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                        .testTag("sources_search_also_searched"),
                )
            }
        }
        grouped.forEach { (sourceKey, hits) ->
            val (_, sourceTitle) = sourceKey
            item(key = "group_header_${sourceKey.first}") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = sourceTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val matchCountLabel = if (hits.size == 1) {
                        stringResource(R.string.sources_search_match_singular)
                    } else {
                        stringResource(R.string.sources_search_matches_count, hits.size)
                    }
                    Text(
                        text = matchCountLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = researchColors.content,
                    )
                }
            }

            itemsIndexed(
                items = hits,
                key = { _, hit -> "hit_${hit.chunkId}" },
            ) { index, hit ->
                val highlightBg = researchColors.container
                val highlightFg = researchColors.content
                val annotatedSnippet = remember(hit.snippet, hit.highlightRanges, query) {
                    buildAnnotatedString {
                        append(hit.snippet)
                        for (range in hit.highlightRanges) {
                            val start = range.first.coerceIn(0, hit.snippet.length)
                            val end = (range.last + 1).coerceIn(start, hit.snippet.length)
                            if (end > start) {
                                addStyle(
                                    style = SpanStyle(
                                        background = highlightBg,
                                        color = highlightFg,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    start = start,
                                    end = end,
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onResultClick(hit) }
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                        .testTag("search_result_${hit.chunkId}"),
                ) {
                    if (hit.pageNumber != null) {
                        Box(
                            modifier = Modifier
                                .clip(PillShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.sources_page_label, hit.pageNumber),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    Text(
                        text = annotatedSnippet,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (index < hits.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        thickness = 0.6.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                    )
                }
            }

            item(key = "group_divider_${sourceKey.first}") {
                HorizontalDivider(
                    thickness = 0.9.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                )
            }
        }
    }
}

@Composable
private fun SourcesEmptyState(
    modifier: Modifier = Modifier,
) {
    val researchColors = AppTheme.moduleColors.research

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 380.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(researchColors.container),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.LibraryBooks,
                    contentDescription = null,
                    tint = researchColors.content,
                    modifier = Modifier.size(30.dp),
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = stringResource(R.string.sources_empty_message),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("sources_empty_text"),
            )
        }
    }
}
