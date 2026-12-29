package com.lpms.app.ui.research

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.PillShape
import com.lpms.app.data.GeminiModelCatalog
import java.text.NumberFormat
import kotlinx.coroutines.launch

@Composable
fun ChatScreen(
    notebookId: Long,
    chatViewModel: ChatViewModel,
    onOpenSourceViewer: (sourceId: Long, initialPage: Int?, initialQuery: String?) -> Unit,
    linkedCaseId: Long? = null,
    isNotebookOffline: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val researchColors = AppTheme.moduleColors.research

    val messagesFlow = remember(notebookId) { chatViewModel.observeMessages(notebookId) }
    val loadingFlow = remember(notebookId) { chatViewModel.observeIsLoading(notebookId) }
    val messages by messagesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val isLoading by loadingFlow.collectAsStateWithLifecycle(initialValue = false)
    val geminiSettings by chatViewModel.geminiSettings.collectAsStateWithLifecycle()
    val dailyUsage by chatViewModel.dailyUsage.collectAsStateWithLifecycle()
    val isGeminiOn = geminiSettings.isGeminiActive && !isNotebookOffline

    var inputText by rememberSaveable(notebookId) { mutableStateOf("") }
    val listState = rememberLazyListState()
    val numberFormat = remember { NumberFormat.getIntegerInstance() }
    val copiedMsg = stringResource(R.string.chat_copied_msg)
    val savedNoteMsg = stringResource(R.string.chat_saved_to_sources)
    val savedCaseNoteMsg = stringResource(R.string.saved_to_case_notes_snackbar)
    val alreadySavedMsg = stringResource(R.string.chat_note_already_saved)
    val shareTitle = stringResource(R.string.chat_share_chooser_title)
    val disclaimer = stringResource(R.string.chat_answer_disclaimer)

    val exampleChips = listOf(
        stringResource(R.string.chat_example_1),
        stringResource(R.string.chat_example_2),
        stringResource(R.string.chat_example_3),
    )

    LaunchedEffect(notebookId) {
        chatViewModel.refreshUsageDate()
    }

    LaunchedEffect(messages.size, isLoading) {
        val totalItems = messages.size + if (isLoading) 1 else 0
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    fun submitQuestion(question: String) {
        val trimmed = question.trim()
        if (trimmed.isEmpty() || isLoading) return
        inputText = ""
        chatViewModel.sendQuestion(notebookId, trimmed)
    }

    fun formatShareableAnswer(answer: ChatMessage.Assistant): String {
        val sb = StringBuilder()
        when (answer.kind) {
            ChatAnswerKind.GEMINI -> {
                sb.append(answer.answerText)
                if (answer.passages.isNotEmpty()) {
                    sb.append("\n\nSources:\n")
                    answer.passages.forEach { p ->
                        sb.append("[${p.number}] ${p.sourceTitle}")
                        if (p.pageNumber != null) sb.append(" (Page ${p.pageNumber})")
                        sb.append('\n')
                    }
                }
            }
            ChatAnswerKind.OFFLINE_PASSAGES -> {
                if (answer.answerText.isNotBlank()) {
                    sb.append(answer.answerText).append("\n\n")
                }
                answer.passages.forEachIndexed { idx, p ->
                    if (idx > 0) sb.append("\n\n")
                    sb.append("[${p.number}] ${p.sourceTitle}")
                    if (p.pageNumber != null) sb.append(" (Page ${p.pageNumber})")
                    sb.append('\n').append(p.displayText)
                }
            }
            ChatAnswerKind.NO_MATCHES -> {
                sb.append(context.getString(R.string.chat_no_matches_title))
            }
        }
        sb.append("\n\n").append(disclaimer)
        return sb.toString().trim()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Optional slim top action bar for Clear chat when messages exist
            if (messages.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = { chatViewModel.clearChat(notebookId) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("chat_clear_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.chat_clear_action),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                HorizontalDivider(
                    thickness = 0.8.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                )
            }

            // Messages or Empty state
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter,
            ) {
                if (messages.isEmpty() && !isLoading) {
                    ChatEmptyState(
                        examples = exampleChips,
                        onExampleClick = ::submitQuestion,
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 680.dp)
                            .testTag("chat_message_list"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(
                            items = messages,
                            key = { it.id },
                        ) { msg ->
                            MessageBubble(
                                message = msg,
                                onOpenSourceViewer = onOpenSourceViewer,
                                onCopyAnswer = { assistant ->
                                    val textToCopy = formatShareableAnswer(assistant)
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                                        as? ClipboardManager
                                    clipboard?.setPrimaryClip(
                                        ClipData.newPlainText("LPMS Answer", textToCopy),
                                    )
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(copiedMsg)
                                    }
                                },
                                onShareAnswer = { assistant ->
                                    val textToShare = formatShareableAnswer(assistant)
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, textToShare)
                                    }
                                    runCatching {
                                        context.startActivity(
                                            Intent.createChooser(sendIntent, shareTitle),
                                        )
                                    }
                                },
                                onSaveAsNote = { assistant ->
                                    chatViewModel.saveAnswerAsNote(
                                        notebookId = notebookId,
                                        assistant = assistant,
                                        savedMessage = savedNoteMsg,
                                        alreadySavedMessage = alreadySavedMsg,
                                    ) { feedback ->
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar(feedback)
                                        }
                                    }
                                },
                                onSaveToCaseNotes = linkedCaseId?.let { caseId ->
                                    { assistant ->
                                        chatViewModel.saveAnswerToCaseNotes(
                                            caseId = caseId,
                                            assistant = assistant,
                                            savedMessage = savedCaseNoteMsg,
                                            alreadySavedMessage = alreadySavedMsg,
                                        ) { feedback ->
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar(feedback)
                                            }
                                        }
                                    }
                                },
                            )
                        }

                        if (isLoading) {
                            item(key = "typing_indicator") {
                                TypingIndicatorBubble(
                                    isGeminiActive = isGeminiOn,
                                )
                            }
                        }
                    }
                }
            }

            // Bottom composer area
            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    // Small mode label above input: "Gemini" or "Offline"
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(start = 6.dp, bottom = 6.dp)
                            .testTag("chat_mode_label"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isGeminiOn) {
                                        researchColors.content
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    },
                                ),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        val modeLabel = if (isGeminiOn) {
                            stringResource(
                                R.string.chat_mode_gemini_with_model,
                                GeminiModelCatalog.shortBadgeLabel(geminiSettings.modelName),
                            )
                        } else {
                            stringResource(R.string.chat_mode_offline)
                        }
                        Text(
                            text = modeLabel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Medium,
                            ),
                            color = if (isGeminiOn) {
                                researchColors.content
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }

                    // Pill input field + Send / Stop button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(start = 18.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (inputText.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.chat_input_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            BasicTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                maxLines = 4,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(researchColors.content),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(
                                    onSend = { submitQuestion(inputText) },
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("chat_input_field"),
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        if (isLoading) {
                            IconButton(
                                onClick = { chatViewModel.stopGeneration(notebookId) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(researchColors.container)
                                    .testTag("chat_stop_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = stringResource(R.string.cd_stop_answer),
                                    tint = researchColors.content,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        } else {
                            val canSend = inputText.isNotBlank()
                            IconButton(
                                onClick = { submitQuestion(inputText) },
                                enabled = canSend,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(
                                        if (canSend) {
                                            researchColors.content
                                        } else {
                                            MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                        },
                                    )
                                    .testTag("chat_send_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = stringResource(R.string.cd_send_question),
                                    tint = if (canSend) {
                                        researchColors.onAccent
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }

                    // Small line "Tokens today: N" under input when Gemini mode is on
                    if (isGeminiOn) {
                        val formattedTokens = remember(dailyUsage.totalTokens) {
                            numberFormat.format(dailyUsage.totalTokens)
                        }
                        Text(
                            text = stringResource(R.string.chat_tokens_today, formattedTokens),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(start = 10.dp, top = 5.dp)
                                .testTag("chat_tokens_today_label"),
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 92.dp),
        )
    }
}

@Composable
private fun ChatEmptyState(
    examples: List<String>,
    onExampleClick: (String) -> Unit,
) {
    val researchColors = AppTheme.moduleColors.research

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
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
                imageVector = Icons.Rounded.Forum,
                contentDescription = null,
                tint = researchColors.content,
                modifier = Modifier.size(30.dp),
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = stringResource(R.string.chat_empty_title),
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Medium,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("chat_empty_title"),
        )

        Spacer(modifier = Modifier.height(20.dp))

        Column(
            modifier = Modifier.widthIn(max = 420.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            examples.forEachIndexed { idx, prompt ->
                Surface(
                    shape = PillShape,
                    color = AppTheme.moduleColors.tonalCardBg,
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(PillShape)
                        .clickable { onExampleClick(prompt) }
                        .testTag("chat_example_chip_$idx"),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}
