package com.lpms.app.ui.research

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.PillShape
import com.lpms.app.data.Chunker
import com.lpms.app.data.SearchEngine
import com.lpms.app.data.isOcrProduced
import kotlinx.coroutines.launch

private data class ViewerPageSection(
    val pageNumber: Int?,
    val text: String,
)

private data class ViewerMatchRef(
    val sectionIndex: Int,
    val range: IntRange,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourceTextViewerScreen(
    sourceId: Long,
    initialPage: Int? = null,
    initialQuery: String? = null,
    sourcesViewModel: SourcesViewModel,
    onNavigateBack: () -> Unit,
    isDrawerOpen: Boolean = false,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = !isDrawerOpen, onBack = onNavigateBack)

    val sourceFlow = remember(sourceId) { sourcesViewModel.observeSource(sourceId) }
    val chunksFlow = remember(sourceId) { sourcesViewModel.observeChunks(sourceId) }
    val source by sourceFlow.collectAsStateWithLifecycle(initialValue = null)
    val chunks by chunksFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    val researchColors = AppTheme.moduleColors.research
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    var searchQuery by remember(sourceId, initialQuery) { mutableStateOf(initialQuery.orEmpty()) }
    var activeMatchIndex by remember(sourceId) { mutableIntStateOf(0) }
    var didInitialScroll by remember(sourceId, initialPage) { mutableStateOf(false) }

    val sections: List<ViewerPageSection> = remember(chunks) {
        if (chunks.isEmpty()) {
            emptyList()
        } else {
            val hasPages = chunks.any { it.pageNumber != null }
            if (hasPages) {
                chunks
                    .groupBy { it.pageNumber ?: 1 }
                    .toSortedMap()
                    .map { (pageNum, pageChunks) ->
                        ViewerPageSection(
                            pageNumber = pageNum,
                            text = Chunker.mergeChunksToText(pageChunks),
                        )
                    }
            } else {
                listOf(
                    ViewerPageSection(
                        pageNumber = null,
                        text = Chunker.mergeChunksToText(chunks),
                    ),
                )
            }
        }
    }

    val sectionHighlights: List<List<IntRange>> = remember(sections, searchQuery) {
        if (searchQuery.isBlank()) {
            List(sections.size) { emptyList() }
        } else {
            val parsed = SearchEngine.parseQuery(searchQuery)
            sections.map { section -> SearchEngine.findHighlightRanges(section.text, parsed) }
        }
    }

    val allMatches: List<ViewerMatchRef> = remember(sectionHighlights) {
        buildList {
            sectionHighlights.forEachIndexed { secIdx, ranges ->
                ranges.forEach { range ->
                    add(ViewerMatchRef(sectionIndex = secIdx, range = range))
                }
            }
        }
    }

    LaunchedEffect(searchQuery) {
        activeMatchIndex = 0
    }

    LaunchedEffect(sections, initialPage, didInitialScroll) {
        if (!didInitialScroll && initialPage != null && sections.isNotEmpty()) {
            val targetIdx = sections.indexOfFirst { it.pageNumber == initialPage }
            if (targetIdx >= 0) {
                listState.scrollToItem(targetIdx)
                val firstMatchOnPage = allMatches.indexOfFirst { it.sectionIndex == targetIdx }
                if (firstMatchOnPage >= 0) {
                    activeMatchIndex = firstMatchOnPage
                }
            }
            didInitialScroll = true
        }
    }

    fun stepMatch(delta: Int) {
        if (allMatches.isEmpty()) return
        val next = (activeMatchIndex + delta + allMatches.size) % allMatches.size
        activeMatchIndex = next
        val targetSection = allMatches[next].sectionIndex
        coroutineScope.launch {
            listState.animateScrollToItem(targetSection)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Column {
                TopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("source_viewer_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_navigate_back),
                            )
                        }
                    },
                    title = {
                        Text(
                            text = source?.title ?: stringResource(R.string.sources_menu_view_text),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        scrolledContainerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(PillShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(start = 14.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.sources_viewer_search_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(researchColors.content),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("source_viewer_search_input"),
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            val counterText = if (allMatches.isEmpty()) {
                                stringResource(R.string.sources_viewer_no_matches)
                            } else {
                                stringResource(
                                    R.string.sources_viewer_match_counter,
                                    (activeMatchIndex + 1).coerceAtMost(allMatches.size),
                                    allMatches.size,
                                )
                            }
                            Text(
                                text = counterText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("source_viewer_clear_search"),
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

                    if (allMatches.isNotEmpty()) {
                        IconButton(
                            onClick = { stepMatch(-1) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("source_viewer_prev_match"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = stringResource(R.string.cd_previous_match),
                            )
                        }
                        IconButton(
                            onClick = { stepMatch(1) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("source_viewer_next_match"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.cd_next_match),
                            )
                        }
                    }
                }

                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outline,
                )

                if (source?.isOcrProduced == true) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                            .padding(horizontal = 20.dp, vertical = 10.dp)
                            .testTag("source_viewer_ocr_banner"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(PillShape)
                                .background(researchColors.container)
                                .padding(horizontal = 9.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.sources_viewer_ocr_tag),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = researchColors.content,
                            )
                        }
                        Text(
                            text = stringResource(R.string.sources_viewer_ocr_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    HorizontalDivider(
                        thickness = 0.8.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                    )
                }
            }
        },
    ) { innerPadding ->
        if (sections.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.sources_viewer_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            val activeRef = allMatches.getOrNull(activeMatchIndex)
            val normalHighlightBg = researchColors.container
            val normalHighlightFg = researchColors.content
            val activeHighlightBg = researchColors.content
            val activeHighlightFg = researchColors.onAccent

            SelectionContainer(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("source_viewer_list"),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    itemsIndexed(
                        items = sections,
                        key = { idx, section -> section.pageNumber ?: idx },
                    ) { sectionIndex, section ->
                        val ranges = sectionHighlights.getOrElse(sectionIndex) { emptyList() }
                        val annotated = remember(section.text, ranges, activeRef) {
                            buildAnnotatedString {
                                append(section.text)
                                for (range in ranges) {
                                    val start = range.first.coerceIn(0, section.text.length)
                                    val end = (range.last + 1).coerceIn(start, section.text.length)
                                    if (end > start) {
                                        val isCurrent = activeRef != null &&
                                            activeRef.sectionIndex == sectionIndex &&
                                            activeRef.range == range
                                        addStyle(
                                            style = SpanStyle(
                                                background = if (isCurrent) activeHighlightBg else normalHighlightBg,
                                                color = if (isCurrent) activeHighlightFg else normalHighlightFg,
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            start = start,
                                            end = end,
                                        )
                                    }
                                }
                            }
                        }

                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (section.pageNumber != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(PillShape)
                                            .background(researchColors.container)
                                            .padding(horizontal = 10.dp, vertical = 3.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.sources_page_label, section.pageNumber),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            color = researchColors.content,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    HorizontalDivider(
                                        modifier = Modifier.weight(1f),
                                        thickness = 0.8.dp,
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                                    )
                                }
                            }

                            Text(
                                text = annotated,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    lineHeight = 23.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}
