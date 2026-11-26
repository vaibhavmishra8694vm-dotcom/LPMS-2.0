package com.lpms.app.ui.cases

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.CardCornerShape
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.PillShape
import com.lpms.app.data.CaseListItem
import com.lpms.app.data.DiaryDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CaseFileRow(
    item: CaseListItem,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onShare: () -> Unit,
    onExportPdf: () -> Unit,
    onToggleDisposed: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val moduleColors = AppTheme.moduleColors
    val tealColors = moduleColors.caseFiles
    val activeStatus = moduleColors.statusActive
    val disposedStatus = moduleColors.statusDisposed

    val c = item.caseEntity
    val isDisposed = c.isDisposed
    var menuExpanded by remember { mutableStateOf(false) }

    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        shape = CardCornerShape,
        color = moduleColors.tonalCardBg,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(CardCornerShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = tealColors.content.copy(alpha = 0.12f)),
                onClick = onOpen,
            )
            .testTag("case_file_row_${c.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 14.dp, bottom = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left: Minimal teal (or neutral disposed) folder-tab badge
            FolderTabBadge(
                isDisposed = isDisposed,
                modifier = Modifier.align(Alignment.Top),
            )

            Spacer(modifier = Modifier.width(12.dp))

            // Center: 3 clean lines (Case No + Court, Parties, Chips)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val line1 = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDisposed) disposedStatus.content else MaterialTheme.colorScheme.onSurface,
                        )
                    ) {
                        append(c.caseNumber.ifBlank { "Untitled Case" })
                    }
                    if (c.court.isNotBlank()) {
                        withStyle(
                            SpanStyle(
                                fontWeight = FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        ) {
                            append("  ·  ${c.court}")
                        }
                    }
                }
                Text(
                    text = line1,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (c.displayParties.isNotBlank()) {
                    Text(
                        text = c.displayParties,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Normal,
                            fontSize = 13.5.sp,
                            lineHeight = 18.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    SmallCaseTag(
                        text = c.caseType,
                        backgroundColor = MaterialTheme.colorScheme.surfaceVariant,
                        textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    val stageText = item.effectiveStage
                    if (stageText.isNotBlank() && !stageText.equals(c.status, ignoreCase = true)) {
                        SmallCaseTag(
                            text = stageText,
                            backgroundColor = tealColors.container,
                            textColor = tealColors.content,
                        )
                    }

                    SmallCaseTag(
                        text = c.status,
                        backgroundColor = if (isDisposed) disposedStatus.container else activeStatus.container,
                        textColor = if (isDisposed) disposedStatus.content else activeStatus.content,
                        fontWeight = FontWeight.SemiBold,
                    )

                    if (item.documentCount > 0 || item.noteCount > 0) {
                        val docsLabel = if (item.documentCount == 1) "1 doc" else "${item.documentCount} docs"
                        val notesLabel = if (item.noteCount == 1) "1 note" else "${item.noteCount} notes"
                        SmallCaseTag(
                            text = stringResource(R.string.case_files_docs_notes_counts, docsLabel, notesLabel),
                            backgroundColor = MaterialTheme.colorScheme.surfaceVariant,
                            textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Right side: Next hearing (Current) or Disposal date (Disposed)
            val dateIso = if (isDisposed) c.disposalDate else item.nextHearingDate
            val dateLabel = stringResource(
                if (isDisposed) R.string.case_files_disposed_label else R.string.case_files_next_label
            )
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center,
            ) {
                if (!dateIso.isNullOrBlank()) {
                    Text(
                        text = dateLabel,
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                    )
                    Text(
                        text = DiaryDate.formatTableDate(dateIso),
                        fontFamily = InterFontFamily,
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDisposed) disposedStatus.content else tealColors.content,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        softWrap = false,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.case_files_no_date),
                        fontFamily = InterFontFamily,
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        textAlign = TextAlign.End,
                    )
                }
            }

            // Very end of row: 3-dot vertical menu icon
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("case_file_menu_${c.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.cd_case_actions_menu),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }

                CaseActionsMenu(
                    expanded = menuExpanded,
                    isDisposed = isDisposed,
                    onDismissRequest = { menuExpanded = false },
                    onOpen = onOpen,
                    onEdit = onEdit,
                    onShare = onShare,
                    onExportPdf = onExportPdf,
                    onToggleDisposed = onToggleDisposed,
                    onDelete = onDelete,
                )
            }
        }
    }
}

@Composable
private fun FolderTabBadge(
    isDisposed: Boolean,
    modifier: Modifier = Modifier,
) {
    val moduleColors = AppTheme.moduleColors
    val tealColors = moduleColors.caseFiles
    val disposedStatus = moduleColors.statusDisposed

    val bgColor = if (isDisposed) disposedStatus.container else tealColors.container
    val tabColor = if (isDisposed) disposedStatus.border else tealColors.content.copy(alpha = 0.30f)
    val iconTint = if (isDisposed) disposedStatus.content else tealColors.content

    Column(
        modifier = modifier.padding(top = 2.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        Box(
            modifier = Modifier
                .width(18.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                .background(tabColor),
        )
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 3.dp,
                        topEnd = 12.dp,
                        bottomStart = 12.dp,
                        bottomEnd = 12.dp,
                    )
                )
                .background(bgColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Folder,
                contentDescription = stringResource(R.string.cd_case_file_icon),
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SmallCaseTag(
    text: String,
    backgroundColor: Color,
    textColor: Color,
    fontWeight: FontWeight = FontWeight.Medium,
) {
    Surface(
        shape = PillShape,
        color = backgroundColor,
    ) {
        Text(
            text = text,
            fontFamily = InterFontFamily,
            fontWeight = fontWeight,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
        )
    }
}
