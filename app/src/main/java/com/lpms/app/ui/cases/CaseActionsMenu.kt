package com.lpms.app.ui.cases

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AppTheme

@Composable
fun CaseActionsMenu(
    expanded: Boolean,
    isDisposed: Boolean,
    onDismissRequest: () -> Unit,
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

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        shape = RoundedCornerShape(18.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier,
    ) {
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.case_action_open),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    tint = tealColors.content,
                )
            },
            onClick = {
                onDismissRequest()
                onOpen()
            },
            modifier = Modifier.testTag("case_menu_open"),
        )

        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.case_action_edit),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    tint = tealColors.content,
                )
            },
            onClick = {
                onDismissRequest()
                onEdit()
            },
            modifier = Modifier.testTag("case_menu_edit"),
        )

        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.case_action_share),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = null,
                    tint = tealColors.content,
                )
            },
            onClick = {
                onDismissRequest()
                onShare()
            },
            modifier = Modifier.testTag("case_menu_share"),
        )

        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.case_action_export_pdf),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.PictureAsPdf,
                    contentDescription = null,
                    tint = tealColors.content,
                )
            },
            onClick = {
                onDismissRequest()
                onExportPdf()
            },
            modifier = Modifier.testTag("case_menu_export_pdf"),
        )

        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(
                        if (isDisposed) R.string.case_action_reopen else R.string.diary_mark_disposed
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isDisposed) tealColors.content else MaterialTheme.colorScheme.onSurface,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = if (isDisposed) Icons.Rounded.Refresh else Icons.Rounded.Gavel,
                    contentDescription = null,
                    tint = if (isDisposed) tealColors.content else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            onClick = {
                onDismissRequest()
                onToggleDisposed()
            },
            modifier = Modifier.testTag(
                if (isDisposed) "case_menu_reopen" else "case_menu_mark_disposed"
            ),
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(R.string.action_delete),
                    style = MaterialTheme.typography.bodyMedium,
                    color = moduleColors.destructive.content,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = moduleColors.destructive.content,
                )
            },
            onClick = {
                onDismissRequest()
                onDelete()
            },
            modifier = Modifier.testTag("case_menu_delete"),
        )
    }
}
