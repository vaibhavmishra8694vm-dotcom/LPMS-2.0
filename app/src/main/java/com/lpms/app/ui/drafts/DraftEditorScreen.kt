package com.lpms.app.ui.drafts

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.PillShape
import com.lpms.app.data.DiaryDate
import com.lpms.app.data.DraftPdfExporter
import com.lpms.app.data.PlaceholderFiller
import com.lpms.app.ui.components.VoiceDictationButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class DraftEditorFontSize(
    val labelRes: Int,
    val fontSize: TextUnit,
    val lineHeight: TextUnit,
) {
    SMALL(R.string.draft_font_small, 14.sp, 22.sp),
    NORMAL(R.string.draft_font_normal, 16.5.sp, 26.sp),
    LARGE(R.string.draft_font_large, 19.5.sp, 30.sp),
}

private class PlaceholderHighlightTransformation(
    private val highlightBg: Color,
    private val highlightText: Color,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val matches = PlaceholderFiller.findPlaceholders(raw)
        if (matches.isEmpty()) {
            return TransformedText(text, OffsetMapping.Identity)
        }
        val styled = buildAnnotatedString {
            append(raw)
            for (range in matches) {
                addStyle(
                    style = SpanStyle(
                        background = highlightBg,
                        color = highlightText,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    start = range.first,
                    end = (range.last + 1).coerceAtMost(raw.length),
                )
            }
        }
        return TransformedText(styled, OffsetMapping.Identity)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DraftEditorScreen(
    draftId: Long,
    draftViewModel: DraftViewModel,
    onNavigateBack: () -> Unit,
    isDrawerOpen: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val moduleColors = AppTheme.moduleColors
    val emerald = moduleColors.drafts
    val destructive = moduleColors.destructive

    val draftFlow = remember(draftId) { draftViewModel.observeDraft(draftId) }
    val draft by draftFlow.collectAsStateWithLifecycle(initialValue = null)
    val allCases by draftViewModel.allCases.collectAsStateWithLifecycle()
    val profile by draftViewModel.profile.collectAsStateWithLifecycle()

    var initialized by remember(draftId) { mutableStateOf(false) }
    var titleText by remember(draftId) { mutableStateOf("") }
    var bodyValue by remember(draftId) { mutableStateOf(TextFieldValue("")) }
    var lastSavedTitle by remember(draftId) { mutableStateOf("") }
    var lastSavedBody by remember(draftId) { mutableStateOf("") }
    var isSaving by remember(draftId) { mutableStateOf(false) }
    var editorFontSize by remember { mutableStateOf(DraftEditorFontSize.NORMAL) }

    // Bounded undo / redo history stack
    val undoStack = remember(draftId) { mutableStateListOf<TextFieldValue>() }
    val redoStack = remember(draftId) { mutableStateListOf<TextFieldValue>() }

    LaunchedEffect(draft) {
        val loaded = draft ?: return@LaunchedEffect
        if (!initialized) {
            titleText = loaded.title
            bodyValue = TextFieldValue(loaded.body)
            lastSavedTitle = loaded.title
            lastSavedBody = loaded.body
            initialized = true
        }
    }

    // 1-second debounced autosave
    LaunchedEffect(initialized, titleText, bodyValue.text) {
        if (!initialized) return@LaunchedEffect
        val currentTitle = titleText
        val currentBody = bodyValue.text
        if (currentTitle == lastSavedTitle && currentBody == lastSavedBody) {
            isSaving = false
            return@LaunchedEffect
        }
        isSaving = true
        delay(1000L)
        draftViewModel.saveDraftContentNow(draftId, currentTitle, currentBody)
        lastSavedTitle = currentTitle
        lastSavedBody = currentBody
        isSaving = false
    }

    fun flushAndNavigateBack() {
        val currentTitle = titleText
        val currentBody = bodyValue.text
        if (initialized && (currentTitle != lastSavedTitle || currentBody != lastSavedBody)) {
            draftViewModel.saveDraftContent(draftId, currentTitle, currentBody)
            lastSavedTitle = currentTitle
            lastSavedBody = currentBody
        }
        onNavigateBack()
    }

    BackHandler(enabled = !isDrawerOpen) {
        flushAndNavigateBack()
    }

    fun applyBodyChange(newValue: TextFieldValue, pushHistory: Boolean = true) {
        if (pushHistory && newValue.text != bodyValue.text) {
            undoStack.add(bodyValue)
            if (undoStack.size > 40) {
                undoStack.removeAt(0)
            }
            redoStack.clear()
        }
        bodyValue = newValue
    }

    fun insertAtCursor(insertion: String) {
        val current = bodyValue
        val start = current.selection.min.coerceIn(0, current.text.length)
        val end = current.selection.max.coerceIn(0, current.text.length)
        val updated = buildString {
            append(current.text.substring(0, start))
            append(insertion)
            append(current.text.substring(end))
        }
        val newCursor = start + insertion.length
        applyBodyChange(TextFieldValue(text = updated, selection = TextRange(newCursor)))
    }

    val noPlaceholdersMsg = stringResource(R.string.draft_editor_no_placeholders)
    val copiedMsg = stringResource(R.string.draft_copied_msg)
    val exportFailedMsg = stringResource(R.string.draft_export_failed_msg)

    fun jumpToNextPlaceholder() {
        val ranges = PlaceholderFiller.findPlaceholders(bodyValue.text)
        if (ranges.isEmpty()) {
            coroutineScope.launch { snackbarHostState.showSnackbar(noPlaceholdersMsg) }
            return
        }
        val cursorEnd = bodyValue.selection.max
        val target = ranges.firstOrNull { it.first >= cursorEnd } ?: ranges.first()
        bodyValue = bodyValue.copy(
            selection = TextRange(target.first, target.last + 1),
        )
    }

    val placeholderCount by remember {
        derivedStateOf { PlaceholderFiller.countPlaceholders(bodyValue.text) }
    }
    val wordCount by remember {
        derivedStateOf {
            bodyValue.text
                .trim()
                .takeIf { it.isNotEmpty() }
                ?.split(Regex("\\s+"))
                ?.size
                ?: 0
        }
    }

    val visualTransformation = remember(emerald.container, emerald.content) {
        PlaceholderHighlightTransformation(
            highlightBg = emerald.container,
            highlightText = emerald.content,
        )
    }

    var overflowMenuExpanded by remember { mutableStateOf(false) }
    var insertMenuExpanded by remember { mutableStateOf(false) }
    var fontMenuExpanded by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showLinkCaseDialog by remember { mutableStateOf(false) }
    var showExportPdfSheet by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val linkedCase = remember(draft?.caseId, allCases) {
        val cid = draft?.caseId ?: return@remember null
        allCases.firstOrNull { it.caseEntity.id == cid }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = ::flushAndNavigateBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("draft_editor_back"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_navigate_back),
                        )
                    }
                },
                title = {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (titleText.isEmpty()) {
                            Text(
                                text = stringResource(R.string.draft_editor_title_hint),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = titleText,
                            onValueChange = { titleText = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(emerald.content),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("draft_editor_title_input"),
                        )
                    }
                },
                actions = {
                    Box {
                        IconButton(
                            onClick = { overflowMenuExpanded = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("draft_editor_menu"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.cd_draft_actions),
                            )
                        }
                        DropdownMenu(
                            expanded = overflowMenuExpanded,
                            onDismissRequest = { overflowMenuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.draft_menu_rename)) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.DriveFileRenameOutline, null, Modifier.size(19.dp))
                                },
                                onClick = {
                                    overflowMenuExpanded = false
                                    showRenameDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.draft_menu_link_case)) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Link, null, Modifier.size(19.dp))
                                },
                                onClick = {
                                    overflowMenuExpanded = false
                                    showLinkCaseDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.draft_menu_export_pdf)) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.PictureAsPdf, null, Modifier.size(19.dp))
                                },
                                onClick = {
                                    overflowMenuExpanded = false
                                    showExportPdfSheet = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.draft_menu_share)) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Share, null, Modifier.size(19.dp))
                                },
                                onClick = {
                                    overflowMenuExpanded = false
                                    showShareSheet = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.draft_menu_copy_text)) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.ContentCopy, null, Modifier.size(19.dp))
                                },
                                onClick = {
                                    overflowMenuExpanded = false
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        ?: return@DropdownMenuItem
                                    clipboard.setPrimaryClip(ClipData.newPlainText("Draft", bodyValue.text))
                                    coroutineScope.launch { snackbarHostState.showSnackbar(copiedMsg) }
                                },
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.draft_menu_delete),
                                        color = destructive.content,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        null,
                                        tint = destructive.content,
                                        modifier = Modifier.size(19.dp),
                                    )
                                },
                                onClick = {
                                    overflowMenuExpanded = false
                                    showDeleteDialog = true
                                },
                            )
                        }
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
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(
                            onClick = {
                                if (undoStack.isNotEmpty()) {
                                    redoStack.add(bodyValue)
                                    bodyValue = undoStack.removeAt(undoStack.lastIndex)
                                }
                            },
                            enabled = undoStack.isNotEmpty(),
                            modifier = Modifier.testTag("draft_toolbar_undo"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = stringResource(R.string.cd_draft_undo),
                            )
                        }

                        IconButton(
                            onClick = {
                                if (redoStack.isNotEmpty()) {
                                    undoStack.add(bodyValue)
                                    bodyValue = redoStack.removeAt(redoStack.lastIndex)
                                }
                            },
                            enabled = redoStack.isNotEmpty(),
                            modifier = Modifier.testTag("draft_toolbar_redo"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Redo,
                                contentDescription = stringResource(R.string.cd_draft_redo),
                            )
                        }

                        VoiceDictationButton(
                            onTextRecognized = { spoken ->
                                val prefix = if (bodyValue.text.isNotBlank() &&
                                    !bodyValue.text.substring(0, bodyValue.selection.min.coerceIn(0, bodyValue.text.length)).endsWith(" ") &&
                                    !bodyValue.text.substring(0, bodyValue.selection.min.coerceIn(0, bodyValue.text.length)).endsWith("\n")
                                ) {
                                    " "
                                } else {
                                    ""
                                }
                                insertAtCursor(prefix + spoken)
                            },
                            prompt = "Dictate draft text (English / Hindi)…",
                            tint = emerald.content,
                            onUnavailable = {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Voice dictation is not available on this device.")
                                }
                            },
                            modifier = Modifier.testTag("draft_toolbar_voice_dictation"),
                        )

                        // Insert menu
                        Box {
                            ToolbarChipButton(
                                icon = Icons.Rounded.Add,
                                label = stringResource(R.string.draft_editor_insert),
                                onClick = { insertMenuExpanded = true },
                                testTag = "draft_toolbar_insert",
                            )
                            DropdownMenu(
                                expanded = insertMenuExpanded,
                                onDismissRequest = { insertMenuExpanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.draft_insert_today_date)) },
                                    onClick = {
                                        insertMenuExpanded = false
                                        insertAtCursor(DiaryDate.formatFullDate(DiaryDate.today()))
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.draft_insert_numbered_para)) },
                                    onClick = {
                                        insertMenuExpanded = false
                                        val nextNum = computeNextParagraphNumber(bodyValue.text)
                                        val cursorPos = bodyValue.selection.start.coerceIn(0, bodyValue.text.length)
                                        val beforeCursor = bodyValue.text.substring(0, cursorPos)
                                        val prefix = if (beforeCursor.isNotEmpty() && !beforeCursor.endsWith("\n")) {
                                            "\n\n"
                                        } else if (beforeCursor.isNotEmpty() && !beforeCursor.endsWith("\n\n")) {
                                            "\n"
                                        } else {
                                            ""
                                        }
                                        insertAtCursor("$prefix$nextNum. ")
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.draft_insert_blank_block)) },
                                    onClick = {
                                        insertMenuExpanded = false
                                        insertAtCursor("\n\n\n")
                                    },
                                )
                            }
                        }

                        // Find placeholders
                        ToolbarChipButton(
                            icon = Icons.Rounded.FindInPage,
                            label = if (placeholderCount > 0) {
                                "${stringResource(R.string.draft_editor_find_placeholders)} ($placeholderCount)"
                            } else {
                                stringResource(R.string.draft_editor_find_placeholders)
                            },
                            highlighted = placeholderCount > 0,
                            onClick = ::jumpToNextPlaceholder,
                            testTag = "draft_toolbar_find_placeholders",
                        )

                        // Font size selector
                        Box {
                            ToolbarChipButton(
                                icon = Icons.Rounded.FormatSize,
                                label = stringResource(editorFontSize.labelRes),
                                onClick = { fontMenuExpanded = true },
                                testTag = "draft_toolbar_font_size",
                            )
                            DropdownMenu(
                                expanded = fontMenuExpanded,
                                onDismissRequest = { fontMenuExpanded = false },
                            ) {
                                DraftEditorFontSize.entries.forEach { sizeOption ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = stringResource(sizeOption.labelRes),
                                                fontWeight = if (editorFontSize == sizeOption) {
                                                    FontWeight.SemiBold
                                                } else {
                                                    FontWeight.Normal
                                                },
                                                color = if (editorFontSize == sizeOption) {
                                                    emerald.content
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                            )
                                        },
                                        onClick = {
                                            editorFontSize = sizeOption
                                            fontMenuExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
            ) {
                // Status + word count + linked case strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val linkedLabel = linkedCase?.caseEntity?.caseNumber?.takeIf { it.isNotBlank() }
                        ?: stringResource(R.string.drafts_not_linked)
                    Text(
                        text = "${draft?.templateType.orEmpty()} · $linkedLabel",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (linkedCase != null) emerald.content else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { showLinkCaseDialog = true },
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val wordsText = if (wordCount == 1) {
                        stringResource(R.string.draft_editor_word_singular)
                    } else {
                        stringResource(R.string.draft_editor_word_plural, wordCount)
                    }
                    val saveStatusText = if (isSaving) {
                        stringResource(R.string.draft_editor_saving)
                    } else {
                        stringResource(R.string.draft_editor_saved)
                    }
                    Text(
                        text = "$wordsText · $saveStatusText",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("draft_editor_status"),
                    )
                }

                // Unfilled placeholders banner
                if (placeholderCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = emerald.container,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = ::jumpToNextPlaceholder)
                            .testTag("draft_placeholder_banner"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FindInPage,
                                contentDescription = null,
                                tint = emerald.content,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (placeholderCount == 1) {
                                    stringResource(R.string.draft_editor_placeholders_singular)
                                } else {
                                    stringResource(R.string.draft_editor_placeholders_plural, placeholderCount)
                                },
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = emerald.content,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // Plain-text editor area
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                ) {
                    if (bodyValue.text.isEmpty()) {
                        Text(
                            text = stringResource(R.string.draft_editor_body_hint),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = editorFontSize.fontSize,
                                lineHeight = editorFontSize.lineHeight,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        )
                    }
                    BasicTextField(
                        value = bodyValue,
                        onValueChange = { newVal -> applyBodyChange(newVal, pushHistory = true) },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = editorFontSize.fontSize,
                            lineHeight = editorFontSize.lineHeight,
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(emerald.content),
                        visualTransformation = visualTransformation,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("draft_editor_body_input"),
                    )
                }
            }
        }
    }

    if (showRenameDialog) {
        DraftRenameDialog(
            initialTitle = titleText,
            onConfirm = { newTitle ->
                titleText = newTitle
                draftViewModel.renameDraft(draftId, newTitle)
                lastSavedTitle = newTitle
                showRenameDialog = false
            },
            onDismiss = { showRenameDialog = false },
        )
    }

    if (showLinkCaseDialog) {
        DraftCasePickerDialog(
            title = stringResource(R.string.draft_link_case_title),
            noneOptionLabel = stringResource(R.string.draft_unlink_case),
            selectedCaseId = draft?.caseId,
            cases = allCases,
            onSelectCase = { newCaseId ->
                draftViewModel.updateDraftCaseLink(draftId, newCaseId)
            },
            onDismiss = { showLinkCaseDialog = false },
        )
    }

    if (showExportPdfSheet) {
        val currentDraftSnapshot = (draft ?: com.lpms.app.data.Draft(id = draftId, title = titleText))
            .copy(title = titleText.ifBlank { "Draft" }, body = bodyValue.text)
        DraftExportPdfSheet(
            draftTitle = currentDraftSnapshot.title,
            useLetterhead = currentDraftSnapshot.useLetterhead,
            profile = profile,
            onToggleLetterhead = { enabled ->
                draftViewModel.updateUseLetterhead(draftId, enabled)
            },
            onSharePdf = {
                coroutineScope.launch {
                    draftViewModel.saveDraftContentNow(draftId, titleText, bodyValue.text)
                    lastSavedTitle = titleText
                    lastSavedBody = bodyValue.text
                    runCatching {
                        DraftPdfExporter.createPdfInCache(
                            context = context,
                            draft = currentDraftSnapshot,
                            profile = profile,
                            useLetterhead = currentDraftSnapshot.useLetterhead,
                        )
                    }.onSuccess { file ->
                        DraftPdfExporter.sharePdf(context, file, currentDraftSnapshot.title)
                    }.onFailure {
                        snackbarHostState.showSnackbar(exportFailedMsg)
                    }
                }
            },
            onSaveToDownloads = {
                coroutineScope.launch {
                    draftViewModel.saveDraftContentNow(draftId, titleText, bodyValue.text)
                    lastSavedTitle = titleText
                    lastSavedBody = bodyValue.text
                    runCatching {
                        DraftPdfExporter.savePdfToDownloads(
                            context = context,
                            draft = currentDraftSnapshot,
                            profile = profile,
                            useLetterhead = currentDraftSnapshot.useLetterhead,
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
            onDismiss = { showExportPdfSheet = false },
        )
    }

    if (showShareSheet) {
        val currentDraftSnapshot = (draft ?: com.lpms.app.data.Draft(id = draftId, title = titleText))
            .copy(title = titleText.ifBlank { "Draft" }, body = bodyValue.text)
        DraftShareChoiceSheet(
            draftTitle = currentDraftSnapshot.title,
            onSharePdf = {
                coroutineScope.launch {
                    draftViewModel.saveDraftContentNow(draftId, titleText, bodyValue.text)
                    lastSavedTitle = titleText
                    lastSavedBody = bodyValue.text
                    runCatching {
                        DraftPdfExporter.createPdfInCache(
                            context = context,
                            draft = currentDraftSnapshot,
                            profile = profile,
                            useLetterhead = currentDraftSnapshot.useLetterhead,
                        )
                    }.onSuccess { file ->
                        DraftPdfExporter.sharePdf(context, file, currentDraftSnapshot.title)
                    }.onFailure {
                        snackbarHostState.showSnackbar(exportFailedMsg)
                    }
                }
            },
            onShareText = {
                DraftPdfExporter.shareText(context, currentDraftSnapshot)
            },
            onDismiss = { showShareSheet = false },
        )
    }

    if (showDeleteDialog) {
        DraftDeleteConfirmDialog(
            draftTitle = titleText.ifBlank { "Untitled Draft" },
            onConfirm = {
                showDeleteDialog = false
                draftViewModel.deleteDraft(draftId = draftId, onDeleted = onNavigateBack)
            },
            onDismiss = { showDeleteDialog = false },
        )
    }
}

@Composable
private fun ToolbarChipButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    testTag: String,
) {
    val emerald = AppTheme.moduleColors.drafts
    Surface(
        shape = PillShape,
        color = if (highlighted) emerald.container else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .clip(PillShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlighted) emerald.content else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = if (highlighted) emerald.content else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

private fun computeNextParagraphNumber(text: String): Int {
    com.lpms.app.rust.LpmsRustCore.computeNextParagraphNumberOrNull(text)
        ?.let { return it }
    val regex = Regex("^\\s*(\\d+)\\.\\s+", RegexOption.MULTILINE)
    val maxNum = regex.findAll(text).mapNotNull { it.groupValues.getOrNull(1)?.toIntOrNull() }.maxOrNull() ?: 0
    return maxNum + 1
}
