package com.lpms.app.ui.cases

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.AssignmentInd
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.CardCornerShape
import com.lpms.app.data.CaseDocument
import com.lpms.app.data.CaseDocumentType
import com.lpms.app.data.DocumentFileStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DocumentRow(
    document: CaseDocument,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onChangeType: () -> Unit,
    onEditNote: () -> Unit,
    onSendToResearch: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val moduleColors = AppTheme.moduleColors
    val tealColors = moduleColors.caseFiles
    val destructiveColors = moduleColors.destructive
    var menuExpanded by remember { mutableStateOf(false) }

    val formattedDate = remember(document.addedAt) {
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(document.addedAt))
    }
    val sizeText = remember(document.sizeBytes) {
        DocumentFileStore.formatFileSize(document.sizeBytes)
    }
    val pageLabel = document.pageCount?.takeIf { it > 0 }?.let { count ->
        if (count == 1) {
            stringResource(R.string.case_doc_pages_singular)
        } else {
            stringResource(R.string.case_doc_pages_plural, count)
        }
    }
    val subtitleMeta = buildString {
        if (document.exhibitMark.isNotBlank()) {
            append("[${document.exhibitMark}] · ")
        }
        append(document.docType)
        append(" · ")
        append(sizeText)
        if (!pageLabel.isNullOrBlank()) {
            append(" · ")
            append(pageLabel)
        }
    }

    Surface(
        shape = CardCornerShape,
        color = moduleColors.tonalCardBg,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(CardCornerShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = tealColors.content.copy(alpha = 0.12f)),
                onClick = onOpen,
            )
            .testTag("case_document_row_${document.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(tealColors.container),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = documentTypeIcon(document),
                    contentDescription = document.docType,
                    tint = tealColors.content,
                    modifier = Modifier.size(20.dp),
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = document.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Text(
                    text = subtitleMeta,
                    style = MaterialTheme.typography.bodySmall,
                    color = tealColors.content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Text(
                    text = formattedDate,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )

                if (!document.note.isNullOrBlank()) {
                    Text(
                        text = document.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("case_document_menu_${document.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.cd_case_doc_actions),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    shape = RoundedCornerShape(18.dp),
                    containerColor = MaterialTheme.colorScheme.surface,
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.case_doc_menu_open)) },
                        leadingIcon = {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            menuExpanded = false
                            onOpen()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.case_doc_menu_rename)) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.case_doc_menu_change_type)) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Label, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            menuExpanded = false
                            onChangeType()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(
                                    if (document.note.isNullOrBlank()) {
                                        R.string.case_doc_menu_add_note
                                    } else {
                                        R.string.case_doc_menu_edit_note
                                    }
                                )
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.StickyNote2, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            menuExpanded = false
                            onEditNote()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.case_doc_menu_send_research)) },
                        leadingIcon = {
                            Icon(Icons.Rounded.AutoStories, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            menuExpanded = false
                            onSendToResearch()
                        },
                        modifier = Modifier.testTag("case_document_send_research_${document.id}"),
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.case_doc_menu_share)) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        onClick = {
                            menuExpanded = false
                            onShare()
                        },
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                        color = MaterialTheme.colorScheme.outline,
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.case_doc_menu_delete),
                                color = destructiveColors.content,
                                fontWeight = FontWeight.Medium,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = destructiveColors.content,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

private fun documentTypeIcon(document: CaseDocument): ImageVector {
    return when {
        document.mimeType == "application/pdf" -> Icons.Rounded.PictureAsPdf
        document.mimeType.startsWith("image/") -> Icons.Rounded.Image
        document.docType == CaseDocumentType.ORDER ||
            document.docType == CaseDocumentType.JUDGMENT -> Icons.Rounded.Gavel
        document.docType == CaseDocumentType.NOTICE -> Icons.Rounded.NotificationsNone
        document.docType == CaseDocumentType.VAKALATNAMA -> Icons.Rounded.AssignmentInd
        document.docType == CaseDocumentType.EVIDENCE -> Icons.Rounded.Verified
        document.docType == CaseDocumentType.ID_PROOF -> Icons.Rounded.Badge
        document.docType == CaseDocumentType.PETITION ||
            document.docType == CaseDocumentType.WRITTEN_STATEMENT ||
            document.docType == CaseDocumentType.AFFIDAVIT -> Icons.Rounded.Article
        document.docType == CaseDocumentType.OTHER -> Icons.Rounded.InsertDriveFile
        else -> Icons.Rounded.Description
    }
}
