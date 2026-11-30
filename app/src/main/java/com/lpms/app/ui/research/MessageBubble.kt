package com.lpms.app.ui.research

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.PillShape

/**
 * Renders either a right-aligned user question bubble (soft coral tint) or
 * a left-aligned answer bubble (plain tonal surface) with citations, passage cards,
 * collapsible "Sources used", and verification footer with Copy and Share actions.
 */
@Composable
fun MessageBubble(
    message: ChatMessage,
    onOpenSourceViewer: (sourceId: Long, initialPage: Int?, initialQuery: String?) -> Unit,
    onCopyAnswer: (ChatMessage.Assistant) -> Unit,
    onShareAnswer: (ChatMessage.Assistant) -> Unit,
    onSaveAsNote: (ChatMessage.Assistant) -> Unit,
    onSaveToCaseNotes: ((ChatMessage.Assistant) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    when (message) {
        is ChatMessage.User -> UserMessageBubble(
            message = message,
            modifier = modifier,
        )

        is ChatMessage.Assistant -> AssistantMessageBubble(
            message = message,
            onOpenSourceViewer = onOpenSourceViewer,
            onCopyAnswer = { onCopyAnswer(message) },
            onShareAnswer = { onShareAnswer(message) },
            onSaveAsNote = { onSaveAsNote(message) },
            onSaveToCaseNotes = onSaveToCaseNotes?.let { callback -> { callback(message) } },
            modifier = modifier,
        )
    }
}

@Composable
private fun UserMessageBubble(
    message: ChatMessage.User,
    modifier: Modifier = Modifier,
) {
    val researchColors = AppTheme.moduleColors.research

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = 20.dp,
                bottomEnd = 6.dp,
            ),
            color = researchColors.container,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier
                .widthIn(max = 310.dp)
                .testTag("chat_user_bubble_${message.id}"),
        ) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium.copy(
                    lineHeight = 21.sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun AssistantMessageBubble(
    message: ChatMessage.Assistant,
    onOpenSourceViewer: (sourceId: Long, initialPage: Int?, initialQuery: String?) -> Unit,
    onCopyAnswer: () -> Unit,
    onShareAnswer: () -> Unit,
    onSaveAsNote: () -> Unit,
    onSaveToCaseNotes: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val moduleColors = AppTheme.moduleColors
    val researchColors = moduleColors.research
    var sourcesExpanded by rememberSaveable(message.id) { mutableStateOf(false) }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 6.dp,
                topEnd = 20.dp,
                bottomStart = 20.dp,
                bottomEnd = 20.dp,
            ),
            color = moduleColors.tonalCardBg,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
            ),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .testTag("chat_assistant_bubble_${message.id}"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                if (!message.noticeChip.isNullOrBlank()) {
                    Surface(
                        shape = PillShape,
                        color = researchColors.container,
                        modifier = Modifier
                            .padding(bottom = 10.dp)
                            .testTag("chat_garbled_notice_chip"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = researchColors.content,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = message.noticeChip,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = researchColors.content,
                            )
                        }
                    }
                }

                if (!message.errorNote.isNullOrBlank()) {
                    Text(
                        text = message.errorNote,
                        style = MaterialTheme.typography.labelMedium,
                        color = moduleColors.destructive.content,
                        modifier = Modifier
                            .padding(bottom = 8.dp)
                            .testTag("chat_fallback_error_note"),
                    )
                }

                if (message.usedExpansions.isNotEmpty()) {
                    Text(
                        text = stringResource(
                            R.string.chat_also_searched,
                            message.usedExpansions.joinToString(", "),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(bottom = 8.dp)
                            .testTag("chat_also_searched_${message.id}"),
                    )
                }

                when (message.kind) {
                    ChatAnswerKind.GEMINI -> {
                        CitationText(
                            text = message.answerText,
                            passages = message.passages,
                            onCitationClick = { passage ->
                                onOpenSourceViewer(
                                    passage.sourceId,
                                    passage.pageNumber,
                                    message.query,
                                )
                            },
                        )

                        if (message.passages.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            CollapsibleSourcesUsed(
                                passages = message.passages,
                                expanded = sourcesExpanded,
                                onToggle = { sourcesExpanded = !sourcesExpanded },
                                onPassageClick = { passage ->
                                    onOpenSourceViewer(
                                        passage.sourceId,
                                        passage.pageNumber,
                                        message.query,
                                    )
                                },
                            )
                        }
                    }

                    ChatAnswerKind.OFFLINE_PASSAGES -> {
                        if (message.answerText.isNotBlank()) {
                            Text(
                                text = stringResource(R.string.chat_offline_brief_label),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = researchColors.content,
                                modifier = Modifier
                                    .padding(bottom = 4.dp)
                                    .testTag("chat_offline_brief_label_${message.id}"),
                            )

                            CitationText(
                                text = message.answerText,
                                passages = message.passages,
                                onCitationClick = { passage ->
                                    onOpenSourceViewer(
                                        passage.sourceId,
                                        passage.pageNumber,
                                        message.query,
                                    )
                                },
                                modifier = Modifier.testTag("chat_offline_brief_text_${message.id}"),
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = stringResource(R.string.chat_offline_brief_note),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("chat_offline_brief_note_${message.id}"),
                            )

                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        Text(
                            text = stringResource(
                                R.string.chat_offline_passages_header,
                                message.passages.size,
                            ),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )

                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            message.passages.forEach { passage ->
                                PassageCard(
                                    passage = passage,
                                    onClick = {
                                        onOpenSourceViewer(
                                            passage.sourceId,
                                            passage.pageNumber,
                                            message.query,
                                        )
                                    },
                                )
                            }
                        }
                    }

                    ChatAnswerKind.NO_MATCHES -> {
                        Text(
                            text = stringResource(R.string.chat_no_matches_title),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.chat_no_matches_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(
                    thickness = 0.8.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                )
                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.chat_answer_disclaimer),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    if (message.kind != ChatAnswerKind.NO_MATCHES) {
                        IconButton(
                            onClick = onSaveAsNote,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("chat_save_note_button_${message.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NoteAdd,
                                contentDescription = stringResource(R.string.cd_save_as_note),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        if (onSaveToCaseNotes != null) {
                            IconButton(
                                onClick = onSaveToCaseNotes,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("chat_save_case_note_button_${message.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BookmarkAdd,
                                    contentDescription = stringResource(R.string.save_to_case_notes_action),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onCopyAnswer,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_copy_button_${message.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.cd_copy_answer),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = onShareAnswer,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("chat_share_button_${message.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.cd_share_answer),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CollapsibleSourcesUsed(
    passages: List<ChatPassage>,
    expanded: Boolean,
    onToggle: () -> Unit,
    onPassageClick: (ChatPassage) -> Unit,
) {
    val researchColors = AppTheme.moduleColors.research

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onToggle)
                .padding(horizontal = 4.dp, vertical = 6.dp)
                .testTag("chat_sources_used_toggle"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.chat_sources_used_count, passages.size),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                ),
                color = researchColors.content,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = stringResource(
                    if (expanded) R.string.cd_collapse_section else R.string.cd_expand_section,
                ),
                tint = researchColors.content,
                modifier = Modifier.size(20.dp),
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            ) {
                passages.forEach { passage ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable { onPassageClick(passage) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("chat_source_used_row_${passage.number}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(researchColors.container)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = passage.number.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = researchColors.content,
                            )
                        }
                        Text(
                            text = passage.sourceTitle,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (passage.pageNumber != null) {
                            Text(
                                text = stringResource(
                                    R.string.sources_page_label,
                                    passage.pageNumber,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TypingIndicatorBubble(
    isGeminiActive: Boolean,
    modifier: Modifier = Modifier,
) {
    val moduleColors = AppTheme.moduleColors
    val researchColors = moduleColors.research
    val transition = rememberInfiniteTransition(label = "chat_typing_dots")

    val dotAlphas = List(3) { index ->
        transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = 550,
                    delayMillis = index * 150,
                    easing = LinearEasing,
                ),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "dot_alpha_$index",
        )
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 6.dp,
                topEnd = 20.dp,
                bottomStart = 20.dp,
                bottomEnd = 20.dp,
            ),
            color = moduleColors.tonalCardBg,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
            ),
            modifier = Modifier.testTag("chat_typing_indicator"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    dotAlphas.forEach { alphaState ->
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .alpha(alphaState.value)
                                .clip(CircleShape)
                                .background(researchColors.content),
                        )
                    }
                }
                Text(
                    text = stringResource(
                        if (isGeminiActive) {
                            R.string.chat_typing_gemini
                        } else {
                            R.string.chat_typing_offline
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
