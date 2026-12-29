package com.lpms.app.ui.cases

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.AppTheme
import com.lpms.app.data.CaseNote
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditor(
    caseId: Long,
    initialNote: CaseNote?,
    onAutoSave: suspend (noteId: Long, caseId: Long, text: String, pinned: Boolean) -> Long,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val tealColors = AppTheme.moduleColors.caseFiles

    val saveMutex = remember { kotlinx.coroutines.sync.Mutex() }
    var noteId by androidx.compose.runtime.saveable.rememberSaveable(initialNote?.id) {
        mutableLongStateOf(initialNote?.id ?: 0L)
    }
    var text by androidx.compose.runtime.saveable.rememberSaveable(initialNote?.id) {
        mutableStateOf(initialNote?.text.orEmpty())
    }
    var pinned by androidx.compose.runtime.saveable.rememberSaveable(initialNote?.id) {
        mutableStateOf(initialNote?.pinned ?: false)
    }
    var isSaving by remember { mutableStateOf(false) }
    var lastSavedText by androidx.compose.runtime.saveable.rememberSaveable(initialNote?.id) {
        mutableStateOf(initialNote?.text.orEmpty())
    }
    var lastSavedPinned by androidx.compose.runtime.saveable.rememberSaveable(initialNote?.id) {
        mutableStateOf(initialNote?.pinned ?: false)
    }

    suspend fun flushSaveIfNeeded() {
        saveMutex.lock()
        try {
            val snapshotText = text
            val snapshotPinned = pinned
            val hasChange = snapshotText != lastSavedText || snapshotPinned != lastSavedPinned
            if (!hasChange) return
            if (noteId == 0L && snapshotText.isBlank()) return
            isSaving = true
            val savedId = onAutoSave(noteId, caseId, snapshotText, snapshotPinned)
            if (savedId != 0L) {
                noteId = savedId
            }
            lastSavedText = snapshotText
            lastSavedPinned = snapshotPinned
            isSaving = text != lastSavedText || pinned != lastSavedPinned
        } finally {
            saveMutex.unlock()
        }
    }

    LaunchedEffect(text, pinned) {
        if (noteId == 0L && text.isBlank()) return@LaunchedEffect
        if (text == lastSavedText && pinned == lastSavedPinned) return@LaunchedEffect
        isSaving = true
        delay(350)
        flushSaveIfNeeded()
    }

    fun closeWithFlush() {
        coroutineScope.launch {
            flushSaveIfNeeded()
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = ::closeWithFlush,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
        ),
    ) {
        BackHandler(onBack = ::closeWithFlush)

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = stringResource(R.string.case_note_editor_title),
                                style = MaterialTheme.typography.titleLarge,
                            )
                            val statusText = when {
                                isSaving -> stringResource(R.string.case_note_saving_status)
                                noteId != 0L -> stringResource(R.string.case_note_saved_status)
                                else -> ""
                            }
                            if (statusText.isNotEmpty()) {
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tealColors.content,
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = ::closeWithFlush,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("note_editor_back"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_navigate_back),
                            )
                        }
                    },
                    actions = {
                        com.lpms.app.ui.components.VoiceDictationButton(
                            onTextRecognized = { spoken ->
                                text = if (text.isBlank()) spoken else "${text.trimEnd()}\n$spoken"
                            },
                            tint = tealColors.content,
                        )
                        IconButton(
                            onClick = { pinned = !pinned },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("note_editor_pin_toggle"),
                        ) {
                            Icon(
                                imageVector = if (pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                contentDescription = stringResource(R.string.cd_pin_note),
                                tint = if (pinned) tealColors.content else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (text.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, text.trim())
                                    }
                                    runCatching {
                                        context.startActivity(
                                            Intent.createChooser(
                                                sendIntent,
                                                context.getString(R.string.case_note_share_chooser_title),
                                            )
                                        )
                                    }
                                },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = stringResource(R.string.case_note_menu_share),
                                )
                            }
                        }
                        IconButton(
                            onClick = ::closeWithFlush,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("note_editor_done"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = stringResource(R.string.action_done),
                                tint = tealColors.content,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                )
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding(),
            ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                ) {
                    if (text.isEmpty()) {
                        Text(
                            text = stringResource(R.string.case_note_editor_hint),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    BasicTextField(
                        value = text,
                        onValueChange = { text = it },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(tealColors.content),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("case_note_editor_field"),
                    )
                }
            }
        }
    }
}
