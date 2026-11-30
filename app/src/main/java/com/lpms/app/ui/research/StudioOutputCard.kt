package com.lpms.app.ui.research

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.CardCornerShape
import com.example.ui.theme.PillShape
import com.lpms.app.data.CitationMatch
import com.lpms.app.data.KeyFactItem
import com.lpms.app.data.SectionReference
import com.lpms.app.data.TimelineEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val STUDIO_BOLD_REGEX = Regex("\\*\\*(.+?)\\*\\*")

/**
 * Flat tonal card displaying a single Studio session output with title, mode tag,
 * timestamp, content (or tappable Section list rows), and Copy / Share / Save to note /
 * Export PDF / Save to Downloads actions.
 */
@Composable
fun StudioOutputCard(
    output: StudioOutput,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onSaveToNote: () -> Unit,
    onExportPdf: () -> Unit,
    onSavePdfToDownloads: () -> Unit,
    onOpenSourceViewer: (sourceId: Long, initialPage: Int?, initialQuery: String?) -> Unit,
    onRunKeyPointsInstead: () -> Unit,
    onSaveToCaseNotes: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val moduleColors = AppTheme.moduleColors
    val researchColors = moduleColors.research
    var menuExpanded by remember { mutableStateOf(false) }

    val timeLabel = remember(output.createdAtMillis) {
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(output.createdAtMillis))
    }
    val isGeminiMode = output.modeLabel == "Gemini"

    Surface(
        shape = CardCornerShape,
        color = moduleColors.tonalCardBg,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
        ),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("studio_output_card_${output.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            // Header: icon + title + mode tag + time + 3-dot menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(researchColors.container),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = toolIcon(output.tool),
                        contentDescription = null,
                        tint = researchColors.content,
                        modifier = Modifier.size(19.dp),
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = output.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(PillShape)
                                .background(
                                    if (isGeminiMode) {
                                        researchColors.container
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = output.modeLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = if (isGeminiMode) {
                                    researchColors.content
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }

                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (!output.offerKeyPointsFallback) {
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("studio_output_menu_${output.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.cd_studio_output_menu),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.studio_action_copy)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onCopy()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.studio_action_share)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onShare()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.studio_action_save_note)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.NoteAdd,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onSaveToNote()
                                },
                            )
                            if (onSaveToCaseNotes != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.save_to_case_notes_action)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.BookmarkAdd,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onSaveToCaseNotes()
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.studio_action_export_pdf)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.PictureAsPdf,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onExportPdf()
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(stringResource(R.string.studio_action_save_downloads))
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onSavePdfToDownloads()
                                },
                            )
                        }
                    }
                }
            }

            if (!output.noticeChip.isNullOrBlank() || output.isCapped) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (!output.noticeChip.isNullOrBlank()) {
                        Surface(
                            shape = PillShape,
                            color = researchColors.container,
                            modifier = Modifier.testTag("studio_output_garbled_chip"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = researchColors.content,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = output.noticeChip,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = researchColors.content,
                                )
                            }
                        }
                    }

                    if (output.isCapped) {
                        Surface(
                            shape = PillShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.testTag("studio_output_capped_chip_${output.id}"),
                        ) {
                            Text(
                                text = stringResource(R.string.studio_showing_first_200),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }

            if (!output.errorNote.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = output.errorNote,
                    style = MaterialTheme.typography.labelMedium,
                    color = moduleColors.destructive.content,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Main content
            when {
                output.offerKeyPointsFallback -> {
                    Text(
                        text = stringResource(R.string.studio_faq_needs_gemini),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onRunKeyPointsInstead,
                        shape = PillShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = researchColors.content,
                            contentColor = researchColors.onAccent,
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("studio_faq_fallback_keypoints_btn"),
                    ) {
                        Text(stringResource(R.string.studio_try_key_points))
                    }
                }

                output.tool == StudioTool.SECTION_LIST && output.sections.isNotEmpty() -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        output.sections.forEachIndexed { idx, ref ->
                            ExtractedMatchRow(
                                label = ref.label,
                                pageNumber = ref.pageNumber,
                                snippet = ref.snippet,
                                testTag = "studio_section_row_$idx",
                                onClick = {
                                    onOpenSourceViewer(ref.sourceId, ref.pageNumber, ref.label)
                                },
                            )
                        }
                    }
                }

                output.tool == StudioTool.TIMELINE && output.timelineEntries.isNotEmpty() -> {
                    val groupedByYear = remember(output.timelineEntries) {
                        output.timelineEntries.groupBy { it.year }.entries.toList()
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        groupedByYear.forEach { (year, entries) ->
                            Text(
                                text = year.toString(),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = researchColors.content,
                                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
                            )
                            entries.forEachIndexed { idx, entry ->
                                ExtractedMatchRow(
                                    label = entry.label,
                                    pageNumber = entry.pageNumber,
                                    snippet = entry.snippet,
                                    testTag = "studio_timeline_row_${year}_$idx",
                                    onClick = {
                                        onOpenSourceViewer(entry.sourceId, entry.pageNumber, entry.label)
                                    },
                                )
                            }
                        }
                    }
                }

                output.tool == StudioTool.CASE_CITATIONS && output.citations.isNotEmpty() -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.studio_citations_unverified_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(bottom = 2.dp)
                                .testTag("studio_citations_unverified_note_${output.id}"),
                        )
                        output.citations.forEachIndexed { idx, citation ->
                            ExtractedMatchRow(
                                label = citation.label,
                                pageNumber = citation.pageNumber,
                                snippet = citation.snippet,
                                testTag = "studio_citation_row_$idx",
                                onClick = {
                                    onOpenSourceViewer(
                                        citation.sourceId,
                                        citation.pageNumber,
                                        citation.label,
                                    )
                                },
                            )
                        }
                    }
                }

                output.tool == StudioTool.KEY_FACTS && output.keyFacts.isNotEmpty() -> {
                    val groupedFacts = remember(output.keyFacts) {
                        output.keyFacts.groupBy { it.category }.entries.toList()
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        groupedFacts.forEach { (category, facts) ->
                            Text(
                                text = stringResource(
                                    R.string.studio_fact_group_header,
                                    category.title,
                                    facts.size,
                                ),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = researchColors.content,
                                modifier = Modifier
                                    .padding(top = 4.dp, bottom = 2.dp)
                                    .testTag("studio_key_facts_group_${category.name}"),
                            )
                            facts.forEachIndexed { idx, fact ->
                                ExtractedMatchRow(
                                    label = fact.label,
                                    pageNumber = fact.pageNumber,
                                    snippet = fact.snippet,
                                    testTag = "studio_key_fact_row_${category.name}_$idx",
                                    onClick = {
                                        onOpenSourceViewer(fact.sourceId, fact.pageNumber, fact.label)
                                    },
                                )
                            }
                        }
                    }
                }

                else -> {
                    val formatted = remember(output.bodyText) {
                        formatSimpleMarkdown(output.bodyText)
                    }
                    Text(
                        text = formatted,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            lineHeight = 22.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            if (!output.offerKeyPointsFallback) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(
                    thickness = 0.8.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                )
                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.studio_output_disclaimer),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onCopy,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("studio_copy_btn_${output.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.studio_action_copy),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("studio_share_btn_${output.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.studio_action_share),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = onSaveToNote,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("studio_save_note_btn_${output.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NoteAdd,
                            contentDescription = stringResource(R.string.cd_save_as_note),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    if (onSaveToCaseNotes != null) {
                        IconButton(
                            onClick = onSaveToCaseNotes,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("studio_save_case_note_btn_${output.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BookmarkAdd,
                                contentDescription = stringResource(R.string.save_to_case_notes_action),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    IconButton(
                        onClick = onExportPdf,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("studio_export_pdf_btn_${output.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = stringResource(R.string.studio_action_export_pdf),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExtractedMatchRow(
    label: String,
    pageNumber: Int?,
    snippet: String,
    testTag: String,
    onClick: () -> Unit,
) {
    val researchColors = AppTheme.moduleColors.research

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(6.dp))
                            .background(researchColors.container)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = researchColors.content,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (pageNumber != null) {
                        Text(
                            text = stringResource(R.string.sources_page_label, pageNumber),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = snippet,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private fun toolIcon(tool: StudioTool): ImageVector = when (tool) {
    StudioTool.SUMMARY -> Icons.Rounded.Summarize
    StudioTool.KEY_POINTS -> Icons.Rounded.FormatListBulleted
    StudioTool.FAQ -> Icons.Rounded.Quiz
    StudioTool.SECTION_LIST -> Icons.Rounded.Gavel
    StudioTool.TIMELINE -> Icons.Rounded.Timeline
    StudioTool.CASE_CITATIONS -> Icons.Rounded.MenuBook
    StudioTool.KEY_FACTS -> Icons.Rounded.FactCheck
}

private fun formatSimpleMarkdown(raw: String) = buildAnnotatedString {
    var cursor = 0
    for (match in STUDIO_BOLD_REGEX.findAll(raw)) {
        val start = match.range.first
        if (start > cursor) {
            append(raw.substring(cursor, start))
        }
        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
            append(match.groupValues[1])
        }
        cursor = match.range.last + 1
    }
    if (cursor < raw.length) {
        append(raw.substring(cursor))
    }
}
