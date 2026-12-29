package com.lpms.app.ui.research

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.CardCornerShape
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.PillShape
import com.lpms.app.data.GeminiModelCatalog
import com.lpms.app.data.SourceStatus
import java.text.NumberFormat
import kotlinx.coroutines.launch

@Composable
fun StudioScreen(
    notebookId: Long,
    notebookTitle: String,
    studioViewModel: StudioViewModel,
    onOpenSourceViewer: (sourceId: Long, initialPage: Int?, initialQuery: String?) -> Unit,
    linkedCaseId: Long? = null,
    isNotebookOffline: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val moduleColors = AppTheme.moduleColors
    val researchColors = moduleColors.research

    val sourcesFlow = remember(notebookId) { studioViewModel.observeSources(notebookId) }
    val outputsFlow = remember(notebookId) { studioViewModel.observeOutputs(notebookId) }
    val runningFlow = remember(notebookId) { studioViewModel.observeRunningTool(notebookId) }
    val garbledFlow = remember(notebookId) { studioViewModel.observeGarbledBanner(notebookId) }

    val sources by sourcesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val outputs by outputsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val runningTool by runningFlow.collectAsStateWithLifecycle(initialValue = null)
    val showGarbledChip by garbledFlow.collectAsStateWithLifecycle(initialValue = false)
    val geminiSettings by studioViewModel.geminiSettings.collectAsStateWithLifecycle()
    val pendingConfirmation by studioViewModel.pendingConfirmation.collectAsStateWithLifecycle()

    val readySources = remember(sources) {
        sources.filter { it.status == SourceStatus.READY }
    }

    var selectedScope by remember(notebookId) { mutableStateOf<StudioScope>(StudioScope.AllEnabled) }
    var scopeMenuExpanded by remember { mutableStateOf(false) }
    var exportAllMenuExpanded by remember { mutableStateOf(false) }

    // If a selected single source was deleted, fall back cleanly to AllEnabled
    LaunchedEffect(readySources) {
        val current = selectedScope
        if (current is StudioScope.SingleSource && readySources.none { it.id == current.sourceId }) {
            selectedScope = StudioScope.AllEnabled
        }
    }

    LaunchedEffect(notebookId) {
        studioViewModel.refreshUsageDate()
    }

    LaunchedEffect(studioViewModel) {
        studioViewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val numberFormat = remember { NumberFormat.getIntegerInstance() }
    val copiedMsg = stringResource(R.string.chat_copied_msg)
    val shareTitle = stringResource(R.string.studio_action_share)
    val disclaimer = stringResource(R.string.studio_output_disclaimer)
    val allEnabledLabel = stringResource(R.string.studio_scope_all_enabled)
    val scopeDisplayLabel = when (val scope = selectedScope) {
        StudioScope.AllEnabled -> allEnabledLabel
        is StudioScope.SingleSource -> scope.title
    }

    val isGeminiOn = geminiSettings.isGeminiActive && !isNotebookOffline
    val isBusy = runningTool != null
    val hasExportableOutputs = outputs.any { !it.offerKeyPointsFallback }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("studio_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Top row: mode badge ("Gemini" or "Offline") + Export notebook PDF action
            item(key = "studio_header_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = PillShape,
                        color = if (isGeminiOn) {
                            researchColors.container
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier.testTag("studio_mode_label"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isGeminiOn) {
                                            researchColors.content
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    ),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            val modeLabel = if (isGeminiOn) {
                                stringResource(
                                    R.string.chat_mode_gemini_with_model,
                                    GeminiModelCatalog.shortBadgeLabel(geminiSettings.modelName),
                                )
                            } else {
                                stringResource(R.string.chat_mode_offline)
                            }
                            Text(
                                text = modeLabel,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = if (isGeminiOn) {
                                    researchColors.content
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    if (hasExportableOutputs) {
                        Box {
                            OutlinedButton(
                                onClick = { exportAllMenuExpanded = true },
                                shape = PillShape,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("studio_export_notebook_pdf"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PictureAsPdf,
                                    contentDescription = null,
                                    tint = researchColors.content,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.studio_export_notebook_pdf),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }

                            DropdownMenu(
                                expanded = exportAllMenuExpanded,
                                onDismissRequest = { exportAllMenuExpanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.studio_action_export_pdf)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Share,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    onClick = {
                                        exportAllMenuExpanded = false
                                        studioViewModel.exportNotebookPdfAndShare(
                                            context = context,
                                            notebookId = notebookId,
                                            notebookTitle = notebookTitle,
                                        )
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
                                        exportAllMenuExpanded = false
                                        studioViewModel.saveNotebookPdfToDownloads(
                                            context = context,
                                            notebookId = notebookId,
                                            notebookTitle = notebookTitle,
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // 2. Source scope selector pill
            item(key = "studio_scope_row") {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        shape = PillShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(PillShape)
                            .clickable(enabled = !isBusy) { scopeMenuExpanded = true }
                            .testTag("studio_scope_selector"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FilterList,
                                contentDescription = stringResource(R.string.cd_studio_scope),
                                tint = researchColors.content,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = scopeDisplayLabel,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = scopeMenuExpanded,
                        onDismissRequest = { scopeMenuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(allEnabledLabel) },
                            trailingIcon = if (selectedScope is StudioScope.AllEnabled) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = researchColors.content,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            } else null,
                            onClick = {
                                selectedScope = StudioScope.AllEnabled
                                scopeMenuExpanded = false
                            },
                        )

                        readySources.forEach { source ->
                            val isSelected = selectedScope is StudioScope.SingleSource &&
                                (selectedScope as StudioScope.SingleSource).sourceId == source.id
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = source.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                trailingIcon = if (isSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = researchColors.content,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                } else null,
                                onClick = {
                                    selectedScope = StudioScope.SingleSource(source.id, source.title)
                                    scopeMenuExpanded = false
                                },
                            )
                        }
                    }
                }
            }

            // 3. 2-column Tool Grid (7 tools)
            item(key = "studio_tool_grid") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        StudioToolTile(
                            icon = Icons.Rounded.Summarize,
                            title = stringResource(R.string.studio_tool_summary),
                            subtitle = stringResource(R.string.studio_tool_summary_desc),
                            enabled = !isBusy,
                            onClick = {
                                studioViewModel.runTool(notebookId, StudioTool.SUMMARY, selectedScope)
                            },
                            testTag = "studio_tool_summary",
                            modifier = Modifier.weight(1f),
                        )
                        StudioToolTile(
                            icon = Icons.Rounded.FormatListBulleted,
                            title = stringResource(R.string.studio_tool_key_points),
                            subtitle = stringResource(R.string.studio_tool_key_points_desc),
                            enabled = !isBusy,
                            onClick = {
                                studioViewModel.runTool(notebookId, StudioTool.KEY_POINTS, selectedScope)
                            },
                            testTag = "studio_tool_key_points",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        StudioToolTile(
                            icon = Icons.Rounded.Quiz,
                            title = stringResource(R.string.studio_tool_faq),
                            subtitle = stringResource(R.string.studio_tool_faq_desc),
                            enabled = !isBusy,
                            onClick = {
                                studioViewModel.runTool(notebookId, StudioTool.FAQ, selectedScope)
                            },
                            testTag = "studio_tool_faq",
                            modifier = Modifier.weight(1f),
                        )
                        StudioToolTile(
                            icon = Icons.Rounded.Gavel,
                            title = stringResource(R.string.studio_tool_section_list),
                            subtitle = stringResource(R.string.studio_tool_section_list_desc),
                            enabled = !isBusy,
                            onClick = {
                                studioViewModel.runTool(notebookId, StudioTool.SECTION_LIST, selectedScope)
                            },
                            testTag = "studio_tool_section_list",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        StudioToolTile(
                            icon = Icons.Rounded.Timeline,
                            title = stringResource(R.string.studio_tool_timeline),
                            subtitle = stringResource(R.string.studio_tool_timeline_desc),
                            enabled = !isBusy,
                            onClick = {
                                studioViewModel.runTool(notebookId, StudioTool.TIMELINE, selectedScope)
                            },
                            testTag = "studio_tool_timeline",
                            modifier = Modifier.weight(1f),
                        )
                        StudioToolTile(
                            icon = Icons.Rounded.MenuBook,
                            title = stringResource(R.string.studio_tool_citations),
                            subtitle = stringResource(R.string.studio_tool_citations_desc),
                            enabled = !isBusy,
                            onClick = {
                                studioViewModel.runTool(
                                    notebookId,
                                    StudioTool.CASE_CITATIONS,
                                    selectedScope,
                                )
                            },
                            testTag = "studio_tool_case_citations",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        StudioToolTile(
                            icon = Icons.Rounded.FactCheck,
                            title = stringResource(R.string.studio_tool_key_facts),
                            subtitle = stringResource(R.string.studio_tool_key_facts_desc),
                            enabled = !isBusy,
                            onClick = {
                                studioViewModel.runTool(notebookId, StudioTool.KEY_FACTS, selectedScope)
                            },
                            testTag = "studio_tool_key_facts",
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            // 4. Progress bar + Cancel when running
            if (runningTool != null) {
                item(key = "studio_running_banner") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = moduleColors.tonalCardBg,
                        border = BorderStroke(1.dp, researchColors.content.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_progress_banner"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(
                                strokeWidth = 2.5.dp,
                                color = researchColors.content,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stringResource(
                                    R.string.studio_generating_format,
                                    runningTool!!.label,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = { studioViewModel.cancelRunning(notebookId) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("studio_cancel_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.diary_cancel),
                                    color = researchColors.content,
                                )
                            }
                        }
                    }
                }
            }

            // 5. Optional top garbled-text guard chip
            if (showGarbledChip) {
                item(key = "studio_garbled_banner") {
                    Surface(
                        shape = PillShape,
                        color = researchColors.container,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(PillShape)
                            .clickable { studioViewModel.dismissGarbledBanner(notebookId) }
                            .testTag("studio_garbled_chip"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = researchColors.content,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.studio_garbled_chip),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = researchColors.content,
                            )
                        }
                    }
                }
            }

            // 6. Session outputs list OR Empty state
            if (outputs.isEmpty() && runningTool == null) {
                item(key = "studio_empty_state") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(researchColors.container),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = researchColors.content,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(18.dp))
                        Text(
                            text = stringResource(R.string.studio_empty_message),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("studio_empty_text"),
                        )
                    }
                }
            } else if (outputs.isNotEmpty()) {
                item(key = "studio_outputs_header") {
                    Text(
                        text = stringResource(R.string.studio_outputs_header).uppercase(),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.5.sp,
                        letterSpacing = 0.8.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 6.dp, top = 4.dp),
                    )
                }

                items(
                    items = outputs,
                    key = { it.id },
                ) { output ->
                    StudioOutputCard(
                        output = output,
                        onCopy = {
                            val text = "${output.title}\n\n${output.bodyText}\n\n$disclaimer"
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                                as? ClipboardManager
                            clipboard?.setPrimaryClip(
                                ClipData.newPlainText(output.title, text),
                            )
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(copiedMsg)
                            }
                        },
                        onShare = {
                            val text = "${output.title}\n\n${output.bodyText}\n\n$disclaimer"
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, output.title)
                                putExtra(Intent.EXTRA_TEXT, text)
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(sendIntent, shareTitle))
                            }
                        },
                        onSaveToNote = {
                            studioViewModel.saveOutputToNote(output)
                        },
                        onSaveToCaseNotes = linkedCaseId?.let { caseId ->
                            { studioViewModel.saveOutputToCaseNotes(caseId, output) }
                        },
                        onExportPdf = {
                            studioViewModel.exportOutputPdfAndShare(
                                context = context,
                                notebookTitle = notebookTitle,
                                output = output,
                            )
                        },
                        onSavePdfToDownloads = {
                            studioViewModel.saveOutputPdfToDownloads(
                                context = context,
                                notebookTitle = notebookTitle,
                                output = output,
                            )
                        },
                        onOpenSourceViewer = onOpenSourceViewer,
                        onRunKeyPointsInstead = {
                            studioViewModel.runTool(notebookId, StudioTool.KEY_POINTS, selectedScope)
                        },
                    )
                }
            }

            item(key = "studio_bottom_spacer") {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp),
        )
    }

    // Token confirmation dialog before sending Gemini request
    val confirmation = pendingConfirmation
    if (confirmation != null && confirmation.notebookId == notebookId) {
        val formattedEst = remember(confirmation.estimatedTokens) {
            numberFormat.format(confirmation.estimatedTokens)
        }
        AlertDialog(
            onDismissRequest = { studioViewModel.cancelPendingConfirmation() },
            shape = CardCornerShape,
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.studio_confirm_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.studio_confirm_tokens_message, formattedEst),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = { studioViewModel.confirmAndSendGemini() },
                    shape = PillShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = researchColors.content,
                        contentColor = researchColors.onAccent,
                    ),
                    modifier = Modifier.testTag("studio_confirm_send_button"),
                ) {
                    Text(stringResource(R.string.studio_confirm_send))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { studioViewModel.cancelPendingConfirmation() },
                    modifier = Modifier.testTag("studio_confirm_cancel_button"),
                ) {
                    Text(stringResource(R.string.diary_cancel))
                }
            },
        )
    }
}

@Composable
private fun StudioToolTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val moduleColors = AppTheme.moduleColors
    val researchColors = moduleColors.research

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = moduleColors.tonalCardBg,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
        ),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .heightIn(min = 96.dp)
            .alpha(if (enabled) 1f else 0.55f)
            .clip(RoundedCornerShape(20.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(researchColors.container),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = researchColors.content,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
