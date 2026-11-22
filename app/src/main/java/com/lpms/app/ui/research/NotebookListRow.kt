package com.lpms.app.ui.research

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.lpms.app.data.Notebook

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NotebookListRow(
    notebook: Notebook,
    onClick: () -> Unit,
    onRenameClick: () -> Unit,
    onChangeEmojiClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .combinedClickable(
                onClick = onClick,
                onLongClick = { menuExpanded = true },
            )
            .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 12.dp)
            .testTag("notebook_row_${notebook.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.width(44.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = notebook.emoji,
                fontSize = 28.sp,
                lineHeight = 32.sp,
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = notebook.title,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = FontWeight.Medium,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
        )

        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("notebook_row_menu_${notebook.id}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.cd_notebook_actions),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            NotebookActionsDropdown(
                expanded = menuExpanded,
                onDismiss = { menuExpanded = false },
                onRename = onRenameClick,
                onChangeEmoji = onChangeEmojiClick,
                onDelete = onDeleteClick,
            )
        }
    }
}
