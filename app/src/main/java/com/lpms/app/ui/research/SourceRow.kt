package com.lpms.app.ui.research

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.PillShape
import com.lpms.app.data.ProcessingProgress
import com.lpms.app.data.Source
import com.lpms.app.data.SourceStatus
import com.lpms.app.data.SourceType
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SourceRow(
    source: Source,
    progress: ProcessingProgress?,
    onToggleEnabled: (Boolean) -> Unit,
    onRenameClick: () -> Unit,
    onViewTextClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val moduleColors = AppTheme.moduleColors
    val researchColors = moduleColors.research
    val destructiveColor = moduleColors.destructive.content
    val canViewText = source.status == SourceStatus.READY && source.charCount > 0
    val contentAlpha = if (source.enabled) 1f else 0.48f

    var menuExpanded by remember { mutableStateOf(false) }

    val (icon, iconTint, iconBg) = sourceIconAppearance(source.type)
    val typeLabel = sourceTypeLabel(source.type)
    val sizeMetric = formatSourceMetric(source)
    val switchCd = stringResource(R.string.cd_toggle_source)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .clickable(enabled = canViewText, onClick = onViewTextClick)
            .padding(start = 20.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
            .testTag("source_row_${source.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .alpha(contentAlpha)
                .clip(CircleShape)
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = typeLabel,
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .alpha(contentAlpha)
                .padding(end = 8.dp),
        ) {
            Text(
                text = source.title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(4.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val metaText = if (sizeMetric != null) "$typeLabel · $sizeMetric" else typeLabel
                Text(
                    text = metaText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.CenterVertically),
                )

                SourceStatusChip(
                    status = source.status,
                    progress = progress,
                    modifier = Modifier.align(Alignment.CenterVertically),
                )

                if (source.status == SourceStatus.FAILED) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .clip(PillShape)
                            .background(researchColors.container)
                            .clickable(onClick = onRetryClick)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                            .testTag("source_retry_${source.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = researchColors.content,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = stringResource(R.string.sources_action_retry),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = researchColors.content,
                        )
                    }
                }
            }

            val err = source.errorMessage?.trim()
            if (!err.isNullOrEmpty() &&
                (source.status == SourceStatus.NO_TEXT || source.status == SourceStatus.FAILED)
            ) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (source.status == SourceStatus.FAILED) {
                        destructiveColor
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Switch(
            checked = source.enabled,
            onCheckedChange = onToggleEnabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = researchColors.onAccent,
                checkedTrackColor = researchColors.content,
                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                uncheckedBorderColor = MaterialTheme.colorScheme.outline,
            ),
            modifier = Modifier
                .semantics { contentDescription = switchCd }
                .testTag("source_switch_${source.id}"),
        )

        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("source_menu_${source.id}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.cd_source_actions),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                shape = RoundedCornerShape(18.dp),
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(R.string.sources_menu_rename),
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
                        menuExpanded = false
                        onRenameClick()
                    },
                    modifier = Modifier.testTag("source_menu_rename_${source.id}"),
                )

                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(R.string.sources_menu_view_text),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Visibility,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    enabled = canViewText,
                    onClick = {
                        menuExpanded = false
                        onViewTextClick()
                    },
                    modifier = Modifier.testTag("source_menu_view_text_${source.id}"),
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))

                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(R.string.sources_menu_delete),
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
                        menuExpanded = false
                        onDeleteClick()
                    },
                    modifier = Modifier.testTag("source_menu_delete_${source.id}"),
                )
            }
        }
    }
}

@Composable
private fun SourceStatusChip(
    status: String,
    progress: ProcessingProgress?,
    modifier: Modifier = Modifier,
) {
    val moduleColors = AppTheme.moduleColors
    val researchColors = moduleColors.research

    when (status) {
        SourceStatus.PROCESSING -> {
            val label = if (progress != null && progress.totalPages > 0) {
                stringResource(
                    R.string.sources_status_processing_pages,
                    progress.currentPage,
                    progress.totalPages,
                )
            } else {
                stringResource(R.string.sources_status_processing)
            }
            Row(
                modifier = modifier
                    .clip(PillShape)
                    .background(researchColors.container)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                CircularProgressIndicator(
                    strokeWidth = 1.8.dp,
                    color = researchColors.content,
                    modifier = Modifier.size(11.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = researchColors.content,
                )
            }
        }

        SourceStatus.READY -> {
            val readyBg = moduleColors.statusActive.container
            val readyFg = moduleColors.statusActive.content
            Box(
                modifier = modifier
                    .clip(PillShape)
                    .background(readyBg)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(
                    text = stringResource(R.string.sources_status_ready),
                    style = MaterialTheme.typography.labelSmall,
                    color = readyFg,
                )
            }
        }

        SourceStatus.NO_TEXT -> {
            val warnBg = moduleColors.diary.container
            val warnFg = moduleColors.diary.content
            Box(
                modifier = modifier
                    .clip(PillShape)
                    .background(warnBg)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(
                    text = stringResource(R.string.sources_status_no_text),
                    style = MaterialTheme.typography.labelSmall,
                    color = warnFg,
                )
            }
        }

        else -> {
            val errBg = moduleColors.destructive.container
            val errFg = moduleColors.destructive.content
            Box(
                modifier = modifier
                    .clip(PillShape)
                    .background(errBg)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(
                    text = stringResource(R.string.sources_status_failed),
                    style = MaterialTheme.typography.labelSmall,
                    color = errFg,
                )
            }
        }
    }
}

@Composable
private fun sourceIconAppearance(type: String): Triple<ImageVector, Color, Color> {
    val moduleColors = AppTheme.moduleColors
    return when (type) {
        SourceType.PDF -> Triple(
            Icons.Rounded.PictureAsPdf,
            moduleColors.research.content,
            moduleColors.research.container,
        )
        SourceType.NOTE -> Triple(
            Icons.AutoMirrored.Rounded.StickyNote2,
            moduleColors.diary.content,
            moduleColors.diary.container,
        )
        SourceType.LINK -> Triple(
            Icons.Rounded.Link,
            moduleColors.caseList.content,
            moduleColors.caseList.container,
        )
        else -> Triple(
            Icons.AutoMirrored.Rounded.Article,
            moduleColors.caseFiles.content,
            moduleColors.caseFiles.container,
        )
    }
}

@Composable
private fun sourceTypeLabel(type: String): String {
    return when (type) {
        SourceType.PDF -> stringResource(R.string.sources_type_pdf)
        SourceType.NOTE -> stringResource(R.string.sources_type_note)
        SourceType.LINK -> stringResource(R.string.sources_type_link)
        else -> stringResource(R.string.sources_type_text_file)
    }
}

@Composable
private fun formatSourceMetric(source: Source): String? {
    return when {
        source.type == SourceType.PDF && source.pageCount > 0 -> {
            if (source.pageCount == 1) {
                stringResource(R.string.sources_pages_singular)
            } else {
                stringResource(R.string.sources_pages_plural, source.pageCount)
            }
        }
        source.charCount > 0 -> {
            val formatted = when {
                source.charCount >= 1_000_000 -> String.format(Locale.US, "%.1fM", source.charCount / 1_000_000f)
                source.charCount >= 1_000 -> String.format(Locale.US, "%.1fk", source.charCount / 1_000f)
                else -> source.charCount.toString()
            }
            stringResource(R.string.sources_chars_format, formatted)
        }
        else -> null
    }
}
