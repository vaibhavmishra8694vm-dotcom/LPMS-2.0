package com.lpms.app.ui.research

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.CardCornerShape
import com.example.ui.theme.PillShape
import com.lpms.app.ui.components.lpmsTonalTextFieldColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSourceSheet(
    onDismiss: () -> Unit,
    onPickPdfClick: () -> Unit,
    onAddNoteClick: () -> Unit,
    onAddLinkClick: () -> Unit,
    onPickTextFileClick: () -> Unit,
    onPickPhotoScanClick: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val moduleColors = AppTheme.moduleColors

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 18.dp),
        ) {
            Text(
                text = stringResource(R.string.sources_add_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
            )

            Spacer(modifier = Modifier.height(6.dp))

            AddSourceOptionRow(
                icon = Icons.Rounded.PictureAsPdf,
                iconTint = moduleColors.research.content,
                iconBg = moduleColors.research.container,
                title = stringResource(R.string.sources_add_pdf_title),
                subtitle = stringResource(R.string.sources_add_pdf_desc),
                testTag = "add_source_option_pdf",
                onClick = {
                    onDismiss()
                    onPickPdfClick()
                },
            )
            HorizontalDivider(
                modifier = Modifier.padding(start = 76.dp, end = 24.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
            )

            AddSourceOptionRow(
                icon = Icons.AutoMirrored.Rounded.StickyNote2,
                iconTint = moduleColors.diary.content,
                iconBg = moduleColors.diary.container,
                title = stringResource(R.string.sources_add_note_title),
                subtitle = stringResource(R.string.sources_add_note_desc),
                testTag = "add_source_option_note",
                onClick = {
                    onDismiss()
                    onAddNoteClick()
                },
            )
            HorizontalDivider(
                modifier = Modifier.padding(start = 76.dp, end = 24.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
            )

            AddSourceOptionRow(
                icon = Icons.Rounded.Link,
                iconTint = moduleColors.caseList.content,
                iconBg = moduleColors.caseList.container,
                title = stringResource(R.string.sources_add_link_title),
                subtitle = stringResource(R.string.sources_add_link_desc),
                testTag = "add_source_option_link",
                onClick = {
                    onDismiss()
                    onAddLinkClick()
                },
            )
            HorizontalDivider(
                modifier = Modifier.padding(start = 76.dp, end = 24.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
            )

            AddSourceOptionRow(
                icon = Icons.AutoMirrored.Rounded.Article,
                iconTint = moduleColors.caseFiles.content,
                iconBg = moduleColors.caseFiles.container,
                title = stringResource(R.string.sources_add_text_file_title),
                subtitle = stringResource(R.string.sources_add_text_file_desc),
                testTag = "add_source_option_text_file",
                onClick = {
                    onDismiss()
                    onPickTextFileClick()
                },
            )
            HorizontalDivider(
                modifier = Modifier.padding(start = 76.dp, end = 24.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
            )

            AddSourceOptionRow(
                icon = Icons.Rounded.Image,
                iconTint = moduleColors.clients.content,
                iconBg = moduleColors.clients.container,
                title = stringResource(R.string.sources_add_photo_scan_title),
                subtitle = stringResource(R.string.sources_add_photo_scan_desc),
                testTag = "add_source_option_photo_scan",
                onClick = {
                    onDismiss()
                    onPickPhotoScanClick()
                },
            )
        }
    }
}

@Composable
private fun AddSourceOptionRow(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun AddNoteDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, body: String) -> Unit,
) {
    val researchColors = AppTheme.moduleColors.research
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = CardCornerShape,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = stringResource(R.string.sources_note_dialog_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(text = stringResource(R.string.sources_note_title_label)) },
                    placeholder = { Text(text = stringResource(R.string.sources_note_title_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next,
                    ),
                    colors = lpmsTonalTextFieldColors(accentColor = researchColors.content),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_note_title_field"),
                )

                TextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text(text = stringResource(R.string.sources_note_body_label)) },
                    placeholder = { Text(text = stringResource(R.string.sources_note_body_hint)) },
                    minLines = 6,
                    maxLines = 12,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                    ),
                    colors = lpmsTonalTextFieldColors(accentColor = researchColors.content),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_note_body_field"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, body) },
                enabled = body.isNotBlank(),
                shape = PillShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = researchColors.content,
                    contentColor = researchColors.onAccent,
                ),
                modifier = Modifier.testTag("add_note_save_button"),
            ) {
                Text(text = stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("add_note_cancel_button"),
            ) {
                Text(
                    text = stringResource(R.string.diary_cancel),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}

@Composable
fun AddLinkDialog(
    onDismiss: () -> Unit,
    onAdd: (url: String) -> Unit,
) {
    val researchColors = AppTheme.moduleColors.research
    var url by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = CardCornerShape,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = stringResource(R.string.sources_link_dialog_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            TextField(
                value = url,
                onValueChange = { url = it },
                label = { Text(text = stringResource(R.string.sources_link_url_label)) },
                placeholder = { Text(text = stringResource(R.string.sources_link_url_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (url.isNotBlank()) onAdd(url)
                    },
                ),
                colors = lpmsTonalTextFieldColors(accentColor = researchColors.content),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_link_url_field"),
            )
        },
        confirmButton = {
            Button(
                onClick = { onAdd(url) },
                enabled = url.isNotBlank(),
                shape = PillShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = researchColors.content,
                    contentColor = researchColors.onAccent,
                ),
                modifier = Modifier.testTag("add_link_confirm_button"),
            ) {
                Text(text = stringResource(R.string.sources_link_add_action))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("add_link_cancel_button"),
            ) {
                Text(
                    text = stringResource(R.string.diary_cancel),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}

@Composable
fun RenameSourceDialog(
    initialTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val researchColors = AppTheme.moduleColors.research
    var title by remember(initialTitle) { mutableStateOf(initialTitle) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = CardCornerShape,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = stringResource(R.string.sources_rename_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            TextField(
                value = title,
                onValueChange = { title = it },
                placeholder = { Text(text = stringResource(R.string.sources_rename_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (title.isNotBlank()) onConfirm(title)
                    },
                ),
                colors = lpmsTonalTextFieldColors(accentColor = researchColors.content),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rename_source_field"),
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title) },
                enabled = title.isNotBlank(),
                shape = PillShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = researchColors.content,
                    contentColor = researchColors.onAccent,
                ),
                modifier = Modifier.testTag("rename_source_save"),
            ) {
                Text(text = stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("rename_source_cancel"),
            ) {
                Text(
                    text = stringResource(R.string.diary_cancel),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}

@Composable
fun DeleteSourceDialog(
    sourceTitle: String,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit,
) {
    val destructiveColor = AppTheme.moduleColors.destructive.content

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = CardCornerShape,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = stringResource(R.string.sources_delete_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.sources_delete_message, sourceTitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirmDelete,
                modifier = Modifier.testTag("delete_source_confirm"),
            ) {
                Text(
                    text = stringResource(R.string.action_delete),
                    color = destructiveColor,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("delete_source_cancel"),
            ) {
                Text(
                    text = stringResource(R.string.diary_cancel),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}

@Composable
fun RescanWithOcrDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val researchColors = AppTheme.moduleColors.research

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = CardCornerShape,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = stringResource(R.string.sources_rescan_confirm_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.sources_rescan_confirm_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = PillShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = researchColors.content,
                    contentColor = researchColors.onAccent,
                ),
                modifier = Modifier.testTag("rescan_ocr_confirm"),
            ) {
                Text(text = stringResource(R.string.sources_rescan_confirm_action))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("rescan_ocr_cancel"),
            ) {
                Text(
                    text = stringResource(R.string.diary_cancel),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}
