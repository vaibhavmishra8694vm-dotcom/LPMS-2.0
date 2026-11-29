package com.lpms.app.ui.drafts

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.ui.theme.PillShape
import com.lpms.app.data.AdvocateProfileEntity
import com.lpms.app.data.CaseListItem
import com.lpms.app.data.DraftTemplateType
import com.lpms.app.ui.components.lpmsTonalTextFieldColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun draftTypeIcon(templateType: String): ImageVector = when (templateType) {
    DraftTemplateType.LEGAL_NOTICE -> Icons.Rounded.MailOutline
    DraftTemplateType.REPLY_TO_NOTICE -> Icons.Rounded.Reply
    DraftTemplateType.VAKALATNAMA -> Icons.Rounded.Assignment
    DraftTemplateType.AFFIDAVIT -> Icons.Rounded.VerifiedUser
    DraftTemplateType.RENT_AGREEMENT -> Icons.Rounded.Handshake
    DraftTemplateType.BAIL_APPLICATION -> Icons.Rounded.Gavel
    DraftTemplateType.BLANK -> Icons.Rounded.EditNote
    else -> Icons.Rounded.Description
}

internal fun formatDraftEditedDate(millis: Long): String {
    val formatter = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
    return formatter.format(Date(millis))
}

@Composable
internal fun DraftRenameDialog(
    initialTitle: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val emerald = AppTheme.moduleColors.drafts
    var title by remember(initialTitle) { mutableStateOf(initialTitle) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = CardCornerShape,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(stringResource(R.string.draft_rename_title)) },
        text = {
            TextField(
                value = title,
                onValueChange = { title = it },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.draft_rename_hint)) },
                shape = RoundedCornerShape(14.dp),
                colors = lpmsTonalTextFieldColors(emerald.content),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("draft_rename_input"),
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val cleaned = title.trim()
                    if (cleaned.isNotEmpty()) {
                        onConfirm(cleaned)
                    }
                },
                enabled = title.trim().isNotEmpty(),
                colors = ButtonDefaults.textButtonColors(contentColor = emerald.content),
                modifier = Modifier.testTag("draft_rename_confirm"),
            ) {
                Text(stringResource(R.string.action_save), fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.diary_cancel))
            }
        },
    )
}

@Composable
internal fun DraftDeleteConfirmDialog(
    draftTitle: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val destructive = AppTheme.moduleColors.destructive
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = CardCornerShape,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(stringResource(R.string.draft_delete_title)) },
        text = { Text(stringResource(R.string.draft_delete_message, draftTitle)) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = destructive.content),
                modifier = Modifier.testTag("draft_delete_confirm"),
            ) {
                Text(stringResource(R.string.action_delete), fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.diary_cancel))
            }
        },
    )
}

@Composable
internal fun DraftCasePickerDialog(
    title: String,
    noneOptionLabel: String,
    selectedCaseId: Long?,
    cases: List<CaseListItem>,
    onSelectCase: (Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    val emerald = AppTheme.moduleColors.drafts
    val moduleColors = AppTheme.moduleColors

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = CardCornerShape,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(title) },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item(key = "case_none") {
                    val isSelected = selectedCaseId == null
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) emerald.container else moduleColors.tonalCardBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onSelectCase(null)
                                onDismiss()
                            }
                            .testTag("draft_case_option_none"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LinkOff,
                                contentDescription = null,
                                tint = if (isSelected) emerald.content else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = noneOptionLabel,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = if (isSelected) emerald.content else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = emerald.content,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                items(items = cases, key = { it.caseEntity.id }) { item ->
                    val c = item.caseEntity
                    val isSelected = selectedCaseId == c.id
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) emerald.container else moduleColors.tonalCardBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onSelectCase(c.id)
                                onDismiss()
                            }
                            .testTag("draft_case_option_${c.id}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) emerald.content.copy(alpha = 0.16f)
                                        else moduleColors.caseFiles.container
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = if (isSelected) emerald.content else moduleColors.caseFiles.content,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = c.caseNumber.ifBlank { "Untitled Case" },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (c.displayParties.isNotBlank()) {
                                    Text(
                                        text = c.displayParties,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = emerald.content,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.diary_cancel))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DraftExportPdfSheet(
    draftTitle: String,
    useLetterhead: Boolean,
    profile: AdvocateProfileEntity?,
    onToggleLetterhead: (Boolean) -> Unit,
    onSharePdf: () -> Unit,
    onSaveToDownloads: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val moduleColors = AppTheme.moduleColors
    val emerald = moduleColors.drafts

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.draft_export_pdf_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = draftTitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Surface(
                shape = CardCornerShape,
                color = moduleColors.tonalCardBg,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleLetterhead(!useLetterhead) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.draft_use_letterhead_label),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (profile == null || profile.isEmpty) {
                                stringResource(R.string.draft_use_letterhead_missing_profile)
                            } else {
                                stringResource(R.string.draft_use_letterhead_desc)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = useLetterhead,
                        onCheckedChange = onToggleLetterhead,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = emerald.onAccent,
                            checkedTrackColor = emerald.content,
                        ),
                        modifier = Modifier.testTag("draft_use_letterhead_switch"),
                    )
                }
            }

            Button(
                onClick = {
                    onDismiss()
                    onSharePdf()
                },
                shape = PillShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = emerald.content,
                    contentColor = emerald.onAccent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("draft_export_share_pdf_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PictureAsPdf,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.draft_action_share_pdf))
            }

            FilledTonalButton(
                onClick = {
                    onDismiss()
                    onSaveToDownloads()
                },
                shape = PillShape,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = emerald.container,
                    contentColor = emerald.content,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("draft_export_save_downloads_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.draft_action_save_downloads))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DraftShareChoiceSheet(
    draftTitle: String,
    onSharePdf: () -> Unit,
    onShareText: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val moduleColors = AppTheme.moduleColors
    val emerald = moduleColors.drafts

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.draft_share_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = draftTitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))

            Surface(
                shape = CardCornerShape,
                color = moduleColors.tonalCardBg,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onDismiss()
                                onSharePdf()
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("draft_share_as_pdf_option"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(emerald.container),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = null,
                                tint = emerald.content,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.draft_action_share_pdf),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onDismiss()
                                onShareText()
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("draft_share_as_text_option"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(emerald.container),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                tint = emerald.content,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.draft_action_share_text),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}
