package com.lpms.app.ui.research

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.CardCornerShape
import com.example.ui.theme.PillShape
import com.lpms.app.data.NotebookEmojiMatcher
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotebookScreen(
    notebookId: Long,
    notebookViewModel: NotebookViewModel,
    sourcesViewModel: SourcesViewModel,
    onOpenSourceViewer: (sourceId: Long, initialPage: Int?, initialQuery: String?) -> Unit,
    onNavigateBack: () -> Unit,
    onOpenCaseDetail: (Long) -> Unit = {},
    isDrawerOpen: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val chatViewModel: ChatViewModel = viewModel(
        factory = remember(context) { ChatViewModel.factory(context) },
    )
    val studioViewModel: StudioViewModel = viewModel(
        factory = remember(context) { StudioViewModel.factory(context) },
    )
    val notebookFlow = remember(notebookId) { notebookViewModel.observeNotebook(notebookId) }
    val notebook by notebookFlow.collectAsStateWithLifecycle(initialValue = null)
    val linkedCaseFlow = remember(notebookId) { notebookViewModel.observeLinkedCase(notebookId) }
    val linkedCase by linkedCaseFlow.collectAsStateWithLifecycle(initialValue = null)
    val offlineFlow = remember(notebookId) { notebookViewModel.observeIsNotebookOffline(notebookId) }
    val isNotebookOffline by offlineFlow.collectAsStateWithLifecycle(initialValue = false)
    val privacyWarnedIds by notebookViewModel.privacyWarnedNotebookIds.collectAsStateWithLifecycle()
    val geminiSettings by notebookViewModel.geminiSettings.collectAsStateWithLifecycle()

    val moduleColors = AppTheme.moduleColors
    val researchColors = moduleColors.research
    val caseColors = moduleColors.caseFiles
    val coroutineScope = rememberCoroutineScope()

    var menuExpanded by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showEmojiPicker by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val tabTitles = listOf(
        stringResource(R.string.notebook_tab_sources),
        stringResource(R.string.notebook_tab_chat),
        stringResource(R.string.notebook_tab_studio),
    )
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { tabTitles.size })

    BackHandler(enabled = !isDrawerOpen) {
        onNavigateBack()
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
                                .testTag("notebook_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_navigate_back),
                            )
                        }
                    },
                    title = {
                        val displayEmoji = notebook?.emoji ?: NotebookEmojiMatcher.DEFAULT_EMOJI
                        val displayTitle = notebook?.title ?: stringResource(R.string.research_untitled_notebook)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = notebook != null) { showRenameDialog = true }
                                .padding(horizontal = 6.dp, vertical = 6.dp)
                                .testTag("notebook_title_tap_rename"),
                        ) {
                            Text(
                                text = displayEmoji,
                                fontSize = 22.sp,
                                lineHeight = 26.sp,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = displayTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    actions = {
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                enabled = notebook != null,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("notebook_top_menu_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = stringResource(R.string.cd_notebook_actions),
                                )
                            }

                            NotebookActionsDropdown(
                                expanded = menuExpanded,
                                onDismiss = { menuExpanded = false },
                                onRename = { showRenameDialog = true },
                                onChangeEmoji = { showEmojiPicker = true },
                                onDelete = { showDeleteDialog = true },
                                isOfflineOnly = isNotebookOffline,
                                onToggleOfflineOnly = if (linkedCase != null || isNotebookOffline) {
                                    { notebookViewModel.setNotebookOffline(notebookId, !isNotebookOffline) }
                                } else {
                                    null
                                },
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        scrolledContainerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                        actionIconContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                )

                val currentLinkedCase = linkedCase
                if (currentLinkedCase != null || isNotebookOffline) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (currentLinkedCase != null) {
                            val caseNumberLabel = currentLinkedCase.caseNumber.ifBlank {
                                currentLinkedCase.displayParties.ifBlank { "Case" }
                            }
                            Surface(
                                shape = PillShape,
                                color = caseColors.container,
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp,
                                modifier = Modifier
                                    .clip(PillShape)
                                    .clickable { onOpenCaseDetail(currentLinkedCase.id) }
                                    .testTag("notebook_linked_case_chip"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = caseColors.content,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.notebook_case_chip_format, caseNumberLabel),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = caseColors.content,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        if (isNotebookOffline) {
                            Surface(
                                shape = PillShape,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp,
                                modifier = Modifier.testTag("notebook_offline_badge"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WifiOff,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.notebook_offline_badge),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                PrimaryTabRow(
                    selectedTabIndex = pagerState.currentPage,
                    containerColor = MaterialTheme.colorScheme.background,
                    contentColor = researchColors.content,
                    indicator = {
                        TabRowDefaults.PrimaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(pagerState.currentPage),
                            width = 48.dp,
                            height = 3.dp,
                            color = researchColors.content,
                            shape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp),
                        )
                    },
                    divider = {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    },
                ) {
                    tabTitles.forEachIndexed { index, label ->
                        val isSelected = pagerState.currentPage == index
                        Tab(
                            selected = isSelected,
                            onClick = {
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(index)
                                }
                            },
                            selectedContentColor = researchColors.content,
                            unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            text = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                )
                            },
                            modifier = Modifier.testTag("notebook_tab_$index"),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("notebook_pager"),
        ) { page ->
            when (page) {
                0 -> SourcesScreen(
                    notebookId = notebookId,
                    sourcesViewModel = sourcesViewModel,
                    onOpenSourceViewer = onOpenSourceViewer,
                )
                1 -> ChatScreen(
                    notebookId = notebookId,
                    chatViewModel = chatViewModel,
                    onOpenSourceViewer = onOpenSourceViewer,
                    linkedCaseId = linkedCase?.id,
                    isNotebookOffline = isNotebookOffline,
                )
                else -> StudioScreen(
                    notebookId = notebookId,
                    notebookTitle = notebook?.title ?: stringResource(R.string.research_untitled_notebook),
                    studioViewModel = studioViewModel,
                    onOpenSourceViewer = onOpenSourceViewer,
                    linkedCaseId = linkedCase?.id,
                    isNotebookOffline = isNotebookOffline,
                )
            }
        }
    }

    val currentNotebook = notebook
    if (showRenameDialog && currentNotebook != null) {
        RenameNotebookDialog(
            initialTitle = currentNotebook.title,
            onDismiss = { showRenameDialog = false },
            onConfirm = { newTitle ->
                notebookViewModel.renameNotebook(currentNotebook.id, newTitle)
                showRenameDialog = false
            },
        )
    }

    if (showEmojiPicker && currentNotebook != null) {
        EmojiPickerSheet(
            selectedEmoji = currentNotebook.emoji,
            onDismiss = { showEmojiPicker = false },
            onEmojiSelected = { newEmoji ->
                notebookViewModel.updateEmoji(currentNotebook.id, newEmoji)
                showEmojiPicker = false
            },
        )
    }

    if (showDeleteDialog && currentNotebook != null) {
        DeleteNotebookDialog(
            onDismiss = { showDeleteDialog = false },
            onConfirmDelete = {
                showDeleteDialog = false
                notebookViewModel.deleteNotebook(currentNotebook.id) {
                    onNavigateBack()
                }
            },
        )
    }

    val showPrivacyWarning = linkedCase != null &&
        geminiSettings.isGeminiActive &&
        !isNotebookOffline &&
        notebookId !in privacyWarnedIds

    if (showPrivacyWarning) {
        AlertDialog(
            onDismissRequest = { notebookViewModel.markPrivacyWarningShown(notebookId) },
            shape = CardCornerShape,
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.notebook_privacy_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.notebook_privacy_dialog_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        notebookViewModel.setNotebookOffline(notebookId, true)
                        notebookViewModel.markPrivacyWarningShown(notebookId)
                    },
                    shape = PillShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = researchColors.content,
                        contentColor = researchColors.onAccent,
                    ),
                    modifier = Modifier.testTag("notebook_privacy_use_offline_button"),
                ) {
                    Text(stringResource(R.string.notebook_privacy_use_offline))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { notebookViewModel.markPrivacyWarningShown(notebookId) },
                    modifier = Modifier.testTag("notebook_privacy_continue_button"),
                ) {
                    Text(stringResource(R.string.notebook_privacy_continue))
                }
            },
        )
    }
}

@Composable
private fun NotebookTabEmptyState(
    icon: ImageVector,
    message: String,
    buttonLabel: String,
    showPlusIcon: Boolean,
    testTagPrefix: String,
) {
    val researchColors = AppTheme.moduleColors.research

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .padding(bottom = 32.dp),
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
                    imageVector = icon,
                    contentDescription = null,
                    tint = researchColors.content,
                    modifier = Modifier.size(30.dp),
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("${testTagPrefix}_empty_text"),
            )

            Spacer(modifier = Modifier.height(22.dp))

            Button(
                onClick = {},
                enabled = false,
                shape = PillShape,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = researchColors.content,
                    contentColor = researchColors.onAccent,
                    disabledContainerColor = researchColors.container,
                    disabledContentColor = researchColors.content.copy(alpha = 0.65f),
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("${testTagPrefix}_placeholder_button"),
            ) {
                if (showPlusIcon) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = buttonLabel,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
