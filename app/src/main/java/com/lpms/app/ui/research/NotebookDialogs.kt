package com.lpms.app.ui.research

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.CardCornerShape
import com.example.ui.theme.PillShape
import com.lpms.app.ui.components.lpmsTonalTextFieldColors

@Composable
fun NotebookActionsDropdown(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onRename: () -> Unit,
    onChangeEmoji: () -> Unit,
    onDelete: () -> Unit,
    isOfflineOnly: Boolean = false,
    onToggleOfflineOnly: (() -> Unit)? = null,
) {
    val destructiveColor = AppTheme.moduleColors.destructive.content

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(18.dp),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.research_action_rename),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            },
            onClick = {
                onDismiss()
                onRename()
            },
            modifier = Modifier.testTag("notebook_menu_rename"),
        )

        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.research_action_change_emoji),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.EmojiEmotions,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            },
            onClick = {
                onDismiss()
                onChangeEmoji()
            },
            modifier = Modifier.testTag("notebook_menu_change_emoji"),
        )

        if (onToggleOfflineOnly != null) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(
                            if (isOfflineOnly) {
                                R.string.notebook_menu_allow_ai
                            } else {
                                R.string.notebook_menu_use_offline
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = if (isOfflineOnly) Icons.Rounded.AutoAwesome else Icons.Rounded.WifiOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                },
                onClick = {
                    onDismiss()
                    onToggleOfflineOnly()
                },
                modifier = Modifier.testTag("notebook_menu_toggle_offline"),
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))

        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.action_delete),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = destructiveColor,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = null,
                    tint = destructiveColor,
                    modifier = Modifier.size(18.dp),
                )
            },
            onClick = {
                onDismiss()
                onDelete()
            },
            modifier = Modifier.testTag("notebook_menu_delete"),
        )
    }
}

@Composable
fun RenameNotebookDialog(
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
                text = stringResource(R.string.research_rename_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            TextField(
                value = title,
                onValueChange = { title = it },
                placeholder = {
                    Text(text = stringResource(R.string.research_notebook_title_hint))
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = { onConfirm(title) },
                ),
                colors = lpmsTonalTextFieldColors(accentColor = researchColors.content),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rename_notebook_field"),
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title) },
                shape = PillShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = researchColors.content,
                    contentColor = researchColors.onAccent,
                ),
                modifier = Modifier.testTag("rename_notebook_save"),
            ) {
                Text(text = stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("rename_notebook_cancel"),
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
fun DeleteNotebookDialog(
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
                text = stringResource(R.string.research_delete_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.research_delete_message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirmDelete,
                modifier = Modifier.testTag("delete_notebook_confirm"),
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
                modifier = Modifier.testTag("delete_notebook_cancel"),
            ) {
                Text(
                    text = stringResource(R.string.diary_cancel),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    )
}
