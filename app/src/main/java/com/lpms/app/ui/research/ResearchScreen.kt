package com.lpms.app.ui.research

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.PillShape
import com.lpms.app.data.Notebook

@Composable
fun ResearchScreen(
    notebookViewModel: NotebookViewModel,
    onOpenNotebook: (Long) -> Unit,
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
) {
    val notebooks by notebookViewModel.notebooks.collectAsStateWithLifecycle()
    val sortOrder by notebookViewModel.sortOrder.collectAsStateWithLifecycle()
    val researchColors = AppTheme.moduleColors.research

    var showSortMenu by remember { mutableStateOf(false) }
    var showNewNotebookSheet by remember { mutableStateOf(false) }
    var notebookToRename by remember { mutableStateOf<Notebook?>(null) }
    var notebookForEmoji by remember { mutableStateOf<Notebook?>(null) }
    var notebookToDelete by remember { mutableStateOf<Notebook?>(null) }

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
            // Top header: large light heading "My notebooks" + sort icon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.research_my_notebooks),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("research_heading"),
                )

                Box {
                    IconButton(
                        onClick = { showSortMenu = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("research_sort_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = stringResource(R.string.cd_sort_notebooks),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    SortNotebooksMenu(
                        expanded = showSortMenu,
                        selectedOrder = sortOrder,
                        onDismiss = { showSortMenu = false },
                        onSelectOrder = { order ->
                            notebookViewModel.setSortOrder(order)
                            showSortMenu = false
                        },
                    )
                }
            }

            if (notebooks.isEmpty()) {
                // Empty state with coral tonal icon, message, and "+ New notebook" button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 28.dp, vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(bottom = 48.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(researchColors.container),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoStories,
                                contentDescription = stringResource(R.string.cd_research_icon),
                                tint = researchColors.content,
                                modifier = Modifier.size(34.dp),
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        Text(
                            text = stringResource(R.string.research_empty_message),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("research_empty_text"),
                        )

                        Spacer(modifier = Modifier.height(22.dp))

                        NewNotebookButton(
                            onClick = { showNewNotebookSheet = true },
                        )
                    }
                }
            } else {
                // Filled coral pill "+ New notebook" button below heading
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 14.dp),
                ) {
                    NewNotebookButton(
                        onClick = { showNewNotebookSheet = true },
                    )
                }

                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outline,
                )

                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(bottom = 96.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScrollbar(
                            state = listState,
                            thumbColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                        )
                        .testTag("notebooks_list"),
                ) {
                    itemsIndexed(
                        items = notebooks,
                        key = { _, notebook -> notebook.id },
                    ) { index, notebook ->
                        NotebookListRow(
                            notebook = notebook,
                            onClick = { onOpenNotebook(notebook.id) },
                            onRenameClick = { notebookToRename = notebook },
                            onChangeEmojiClick = { notebookForEmoji = notebook },
                            onDeleteClick = { notebookToDelete = notebook },
                        )
                        if (index < notebooks.lastIndex) {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.outline,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewNotebookSheet) {
        NewNotebookSheet(
            onDismiss = { showNewNotebookSheet = false },
            onCreate = { title ->
                showNewNotebookSheet = false
                notebookViewModel.createNotebook(title) { newNotebookId ->
                    onOpenNotebook(newNotebookId)
                }
            },
        )
    }

    notebookToRename?.let { target ->
        RenameNotebookDialog(
            initialTitle = target.title,
            onDismiss = { notebookToRename = null },
            onConfirm = { newTitle ->
                notebookViewModel.renameNotebook(target.id, newTitle)
                notebookToRename = null
            },
        )
    }

    notebookForEmoji?.let { target ->
        EmojiPickerSheet(
            selectedEmoji = target.emoji,
            onDismiss = { notebookForEmoji = null },
            onEmojiSelected = { newEmoji ->
                notebookViewModel.updateEmoji(target.id, newEmoji)
                notebookForEmoji = null
            },
        )
    }

    notebookToDelete?.let { target ->
        DeleteNotebookDialog(
            onDismiss = { notebookToDelete = null },
            onConfirmDelete = {
                notebookViewModel.deleteNotebook(target.id)
                notebookToDelete = null
            },
        )
    }
}

@Composable
private fun NewNotebookButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val researchColors = AppTheme.moduleColors.research

    Button(
        onClick = onClick,
        shape = PillShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = researchColors.content,
            contentColor = researchColors.onAccent,
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        modifier = modifier
            .height(48.dp)
            .testTag("research_new_notebook_button"),
    ) {
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.research_new_notebook),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        )
    }
}

@Composable
private fun SortNotebooksMenu(
    expanded: Boolean,
    selectedOrder: NotebookSortOrder,
    onDismiss: () -> Unit,
    onSelectOrder: (NotebookSortOrder) -> Unit,
) {
    val researchColors = AppTheme.moduleColors.research

    val options = listOf(
        Triple(NotebookSortOrder.RECENT, R.string.research_sort_recent, "sort_recent"),
        Triple(NotebookSortOrder.TITLE_AZ, R.string.research_sort_title_az, "sort_title_az"),
        Triple(NotebookSortOrder.TITLE_ZA, R.string.research_sort_title_za, "sort_title_za"),
    )

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(18.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        options.forEach { (order, labelRes, tag) ->
            val isSelected = order == selectedOrder
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        color = if (isSelected) researchColors.content else MaterialTheme.colorScheme.onSurface,
                    )
                },
                trailingIcon = {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = researchColors.content,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                },
                onClick = { onSelectOrder(order) },
                modifier = Modifier.testTag(tag),
            )
        }
    }
}

private fun Modifier.verticalScrollbar(
    state: LazyListState,
    thumbColor: Color,
    width: Dp = 3.dp,
    endPadding: Dp = 3.dp,
): Modifier = composed {
    val targetAlpha = if (state.isScrollInProgress) 1f else 0f
    val duration = if (state.isScrollInProgress) 120 else 500
    val alpha by animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(durationMillis = duration),
        label = "notebook_scrollbar_alpha",
    )

    drawWithContent {
        drawContent()
        val layoutInfo = state.layoutInfo
        val totalItems = layoutInfo.totalItemsCount
        val visibleItems = layoutInfo.visibleItemsInfo
        if (alpha > 0.01f && totalItems > 0 && visibleItems.isNotEmpty() && visibleItems.size < totalItems) {
            val firstIndex = state.firstVisibleItemIndex.toFloat()
            val firstSize = visibleItems.first().size.coerceAtLeast(1)
            val scrollFraction = (firstIndex + state.firstVisibleItemScrollOffset / firstSize.toFloat()) /
                totalItems.toFloat()
            val visibleFraction = visibleItems.size.toFloat() / totalItems.toFloat()

            val scrollbarHeight = (size.height * visibleFraction).coerceIn(28.dp.toPx(), size.height * 0.8f)
            val maxOffsetY = (size.height - scrollbarHeight).coerceAtLeast(0f)
            val scrollbarOffsetY = (scrollFraction * size.height).coerceIn(0f, maxOffsetY)
            val widthPx = width.toPx()
            val endPaddingPx = endPadding.toPx()

            drawRoundRect(
                color = thumbColor.copy(alpha = thumbColor.alpha * alpha),
                topLeft = Offset(size.width - widthPx - endPaddingPx, scrollbarOffsetY),
                size = Size(widthPx, scrollbarHeight),
                cornerRadius = CornerRadius(widthPx / 2f, widthPx / 2f),
            )
        }
    }
}
