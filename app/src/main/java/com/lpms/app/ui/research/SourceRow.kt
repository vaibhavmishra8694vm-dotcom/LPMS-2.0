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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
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
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.StrokeCap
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
import com.lpms.app.data.OcrJobState
import com.lpms.app.data.OcrStage
import com.lpms.app.data.ProcessingProgress
import com.lpms.app.data.Source
import com.lpms.app.data.SourceStatus
import com.lpms.app.data.SourceType
import com.lpms.app.data.hasGarbledText
import com.lpms.app.data.visibleErrorMessage
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SourceRow(
    source: Source,
    progress: ProcessingProgress?,
    ocrState: OcrJobState?,
    onToggleEnabled: (Boolean) -> Unit,
    onRenameClick: () -> Unit,
    onViewTextClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onRetryClick: () -> Unit,
    onUseOcrClick: () -> Unit,
    onCancelOcrClick: () -> Unit,
    onRescanOcrClick: () -> Unit,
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

    val showUseOcrButton = ocrState == null && (
        source.hasGarbledText ||
            (source.type == SourceType.PDF && source.status == SourceStatus.NO_TEXT)
        )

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

            if (ocrState != null) {
                OcrProgressBlock(
                    sourceId = source.id,
                    ocrState = ocrState,
                    onCancelClick = onCancelOcrClick,
                )
            } else {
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
                        source = source,
                        progress = progress,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )

                    if (showUseOcrButton) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.CenterVertically)
                                .clip(PillShape)
                                .background(researchColors.content)
                                .clickable(onClick = onUseOcrClick)
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                                .testTag("source_use_ocr_${source.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DocumentScanner,
                                contentDescription = null,
                                tint = researchColors.onAccent,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = stringResource(R.string.sources_action_use_ocr),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = researchColors.onAccent,
                            )
                        }
                    }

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

                val err = source.visibleErrorMessage
                if (err != null &&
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

                if (source.type == SourceType.PDF) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.sources_menu_rescan_ocr),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.DocumentScanner,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        enabled = ocrState == null && source.status != SourceStatus.PROCESSING,
                        onClick = {
                            menuExpanded = false
                            onRescanOcrClick()
                        },
                        modifier = Modifier.testTag("source_menu_rescan_ocr_${source.id}"),
                    )
                }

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
private fun OcrProgressBlock(
    sourceId: Long,
    ocrState: OcrJobState,
    onCancelClick: () -> Unit,
) {
    val researchColors = AppTheme.moduleColors.research

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val statusLabel = when {
                ocrState.stage == OcrStage.WAITING -> stringResource(R.string.sources_ocr_waiting)
                ocrState.totalPages > 0 -> stringResource(
                    R.string.sources_ocr_reading_pages,
                    ocrState.currentPage.coerceAtLeast(1),
                    ocrState.totalPages,
                )
                else -> stringResource(R.string.sources_ocr_starting)
            }

            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = researchColors.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )

            Row(
                modifier = Modifier
                    .clip(PillShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(onClick = onCancelClick)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
                    .testTag("source_ocr_cancel_$sourceId"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(12.dp),
                )
                Text(
                    text = stringResource(R.string.sources_ocr_cancel),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (ocrState.stage == OcrStage.RUNNING) {
            if (ocrState.totalPages > 0) {
                val fraction = (ocrState.currentPage.toFloat() / ocrState.totalPages.toFloat())
                    .coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { fraction },
                    color = researchColors.content,
                    trackColor = researchColors.container,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(PillShape),
                )
            } else {
                LinearProgressIndicator(
                    color = researchColors.content,
                    trackColor = researchColors.container,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(PillShape),
                )
            }
        }
    }
}

@Composable
private fun SourceStatusChip(
    source: Source,
    progress: ProcessingProgress?,
    modifier: Modifier = Modifier,
) {
    val moduleColors = AppTheme.moduleColors
    val researchColors = moduleColors.research

    if (source.hasGarbledText) {
        val warnBg = moduleColors.diary.container
        val warnFg = moduleColors.diary.content
        Box(
            modifier = modifier
                .clip(PillShape)
                .background(warnBg)
                .padding(horizontal = 8.dp, vertical = 2.dp),
        ) {
            Text(
                text = stringResource(R.string.sources_status_garbled),
                style = MaterialTheme.typography.labelSmall,
                color = warnFg,
            )
        }
        return
    }

    when (source.status) {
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
        SourceType.IMAGE -> Triple(
            Icons.Rounded.Image,
            moduleColors.clients.content,
            moduleColors.clients.container,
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
        SourceType.IMAGE -> stringResource(R.string.sources_type_image)
        else -> stringResource(R.string.sources_type_text_file)
    }
}

@Composable
private fun formatSourceMetric(source: Source): String? {
    return when {
        (source.type == SourceType.PDF || source.type == SourceType.IMAGE) && source.pageCount > 0 -> {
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
