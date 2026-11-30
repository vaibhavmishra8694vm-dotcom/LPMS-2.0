package com.lpms.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.CardCornerShape
import com.example.ui.theme.PillShape
import com.lpms.app.data.CaseListItem
import com.lpms.app.data.ClientEntity
import com.lpms.app.data.Draft
import com.lpms.app.data.Notebook

@Composable
fun GlobalSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    cases: List<CaseListItem>,
    clients: List<ClientEntity>,
    drafts: List<Draft> = emptyList(),
    notebooks: List<Notebook> = emptyList(),
    showDisposedCases: Boolean = true,
    onCaseSelected: (Long) -> Unit,
    onClientSelected: (Long) -> Unit,
    onDraftSelected: (Long) -> Unit = {},
    onNotebookSelected: (Long) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val moduleColors = AppTheme.moduleColors
    val focusManager = LocalFocusManager.current
    var isFocused by remember { mutableStateOf(false) }

    val trimmed = query.trim().lowercase()
    val matchedCases = remember(trimmed, cases, showDisposedCases) {
        if (trimmed.isEmpty()) {
            emptyList()
        } else {
            cases.filter { item ->
                val c = item.caseEntity
                if (!showDisposedCases && c.isDisposed) return@filter false
                c.caseNumber.lowercase().contains(trimmed) ||
                    c.displayParties.lowercase().contains(trimmed) ||
                    c.parties.lowercase().contains(trimmed) ||
                    c.court.lowercase().contains(trimmed) ||
                    (item.clientName?.lowercase()?.contains(trimmed) == true)
            }.take(6)
        }
    }

    val matchedClients = remember(trimmed, clients) {
        if (trimmed.isEmpty()) {
            emptyList()
        } else {
            clients.filter { client ->
                client.name.lowercase().contains(trimmed) ||
                    client.phone.lowercase().contains(trimmed) ||
                    client.fullPhone.lowercase().contains(trimmed) ||
                    client.alternatePhone.lowercase().contains(trimmed) ||
                    client.email.lowercase().contains(trimmed)
            }.take(6)
        }
    }

    val matchedDrafts = remember(trimmed, drafts) {
        if (trimmed.isEmpty()) {
            emptyList()
        } else {
            drafts.filter { draft ->
                draft.title.lowercase().contains(trimmed)
            }.take(6)
        }
    }

    val matchedNotebooks = remember(trimmed, notebooks) {
        if (trimmed.isEmpty()) {
            emptyList()
        } else {
            notebooks.filter { notebook ->
                notebook.title.lowercase().contains(trimmed)
            }.take(6)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            shape = PillShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 18.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.home_global_search_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { isFocused = it.isFocused }
                            .testTag("home_global_search_field"),
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            onQueryChange("")
                            focusManager.clearFocus()
                        },
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("home_global_search_clear"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.diary_clear_date),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = trimmed.isNotEmpty(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Surface(
                shape = CardCornerShape,
                color = moduleColors.tonalCardBg,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .testTag("home_global_search_results"),
            ) {
                if (matchedCases.isEmpty() && matchedClients.isEmpty() && matchedDrafts.isEmpty() && matchedNotebooks.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 22.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.global_search_no_results),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                    ) {
                        if (matchedCases.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.global_search_cases_header),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                            )

                            matchedCases.forEachIndexed { index, item ->
                                val c = item.caseEntity
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            focusManager.clearFocus()
                                            onCaseSelected(c.id)
                                        }
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                        .testTag("global_search_case_${c.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(moduleColors.caseFiles.container),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Folder,
                                            contentDescription = null,
                                            tint = moduleColors.caseFiles.content,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = c.caseNumber.ifBlank { "Untitled Case" },
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val secondary = buildList {
                                            if (c.displayParties.isNotBlank()) add(c.displayParties)
                                            if (c.court.isNotBlank()) add(c.court)
                                        }.joinToString(" · ")
                                        if (secondary.isNotBlank()) {
                                            Text(
                                                text = secondary,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }

                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                if (index < matchedCases.lastIndex) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                                        modifier = Modifier.padding(start = 66.dp, end = 16.dp),
                                    )
                                }
                            }
                        }

                        if (matchedCases.isNotEmpty() && matchedClients.isNotEmpty()) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.padding(vertical = 6.dp),
                            )
                        }

                        if (matchedClients.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.global_search_clients_header),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                            )

                            matchedClients.forEachIndexed { index, client ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            focusManager.clearFocus()
                                            onClientSelected(client.id)
                                        }
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                        .testTag("global_search_client_${client.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(moduleColors.clients.container),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = null,
                                            tint = moduleColors.clients.content,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = client.name,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val contactInfo = client.fullPhone.ifBlank { client.email }
                                        if (contactInfo.isNotBlank()) {
                                            Text(
                                                text = contactInfo,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }

                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                if (index < matchedClients.lastIndex) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                                        modifier = Modifier.padding(start = 66.dp, end = 16.dp),
                                    )
                                }
                            }
                        }

                        if ((matchedCases.isNotEmpty() || matchedClients.isNotEmpty()) && matchedDrafts.isNotEmpty()) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.padding(vertical = 6.dp),
                            )
                        }

                        if (matchedDrafts.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.global_search_drafts_header),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                            )

                            matchedDrafts.forEachIndexed { index, draft ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            focusManager.clearFocus()
                                            onDraftSelected(draft.id)
                                        }
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                        .testTag("global_search_draft_${draft.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(moduleColors.drafts.container),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.EditNote,
                                            contentDescription = null,
                                            tint = moduleColors.drafts.content,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = draft.title.ifBlank { "Untitled Draft" },
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = draft.templateType,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }

                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                if (index < matchedDrafts.lastIndex) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                                        modifier = Modifier.padding(start = 66.dp, end = 16.dp),
                                    )
                                }
                            }
                        }

                        if ((matchedCases.isNotEmpty() || matchedClients.isNotEmpty() || matchedDrafts.isNotEmpty()) && matchedNotebooks.isNotEmpty()) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outline,
                                modifier = Modifier.padding(vertical = 6.dp),
                            )
                        }

                        if (matchedNotebooks.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.global_search_notebooks_header),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                            )

                            matchedNotebooks.forEachIndexed { index, notebook ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            focusManager.clearFocus()
                                            onNotebookSelected(notebook.id)
                                        }
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                        .testTag("global_search_notebook_${notebook.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(moduleColors.research.container),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = notebook.emoji.ifBlank { "\u2696\uFE0F" },
                                            fontSize = 18.sp,
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Text(
                                        text = notebook.title.ifBlank { "Untitled Notebook" },
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )

                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                if (index < matchedNotebooks.lastIndex) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                                        modifier = Modifier.padding(start = 66.dp, end = 16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
