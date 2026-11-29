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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.CardCornerShape
import com.example.ui.theme.PillShape
import com.lpms.app.data.CaseListItem
import com.lpms.app.data.DraftTemplateType
import com.lpms.app.data.DraftTemplates
import com.lpms.app.ui.components.lpmsTonalTextFieldColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewDraftSheet(
    cases: List<CaseListItem>,
    preselectedCaseId: Long? = null,
    onCreateDraft: (templateType: String, customTitle: String, caseId: Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val moduleColors = AppTheme.moduleColors
    val emerald = moduleColors.drafts

    var selectedTemplate by remember { mutableStateOf(DraftTemplateType.LEGAL_NOTICE) }
    var customTitle by remember { mutableStateOf("") }
    var selectedCaseId by remember(preselectedCaseId) { mutableStateOf(preselectedCaseId) }
    var showCasePicker by remember { mutableStateOf(false) }

    val selectedCase = remember(selectedCaseId, cases) {
        cases.firstOrNull { it.caseEntity.id == selectedCaseId }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.draft_new_sheet_title),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )

            // Template list
            Text(
                text = stringResource(R.string.draft_choose_template),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DraftTemplates.allSpecs.forEach { spec ->
                    val isSelected = selectedTemplate == spec.type
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) emerald.container else moduleColors.tonalCardBg,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { selectedTemplate = spec.type }
                            .testTag("draft_template_${spec.type.lowercase().replace(' ', '_')}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) emerald.content.copy(alpha = 0.16f)
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = draftTypeIcon(spec.type),
                                    contentDescription = null,
                                    tint = if (isSelected) emerald.content else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = spec.type,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isSelected) emerald.content else MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = spec.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = emerald.content,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Optional title input
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.draft_title_label),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextField(
                    value = customTitle,
                    onValueChange = { customTitle = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.draft_title_hint)) },
                    shape = RoundedCornerShape(14.dp),
                    colors = lpmsTonalTextFieldColors(emerald.content),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_draft_title_input"),
                )
            }

            // Optional linked case picker
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.draft_link_case_label),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    shape = CardCornerShape,
                    color = if (selectedCase != null) emerald.container else moduleColors.tonalCardBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CardCornerShape)
                        .clickable { showCasePicker = true }
                        .testTag("new_draft_case_picker"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = if (selectedCase != null) emerald.content else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            if (selectedCase != null) {
                                Text(
                                    text = selectedCase.caseEntity.caseNumber.ifBlank { "Untitled Case" },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = emerald.content,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (selectedCase.caseEntity.displayParties.isNotBlank()) {
                                    Text(
                                        text = selectedCase.caseEntity.displayParties,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            } else {
                                Text(
                                    text = stringResource(R.string.draft_no_case_selected),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Button(
                onClick = {
                    onCreateDraft(selectedTemplate, customTitle, selectedCaseId)
                },
                shape = PillShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = emerald.content,
                    contentColor = emerald.onAccent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("create_draft_confirm_button"),
            ) {
                Text(
                    text = stringResource(R.string.draft_create_action),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }

    if (showCasePicker) {
        DraftCasePickerDialog(
            title = stringResource(R.string.draft_link_case_title),
            noneOptionLabel = stringResource(R.string.draft_no_case_selected),
            selectedCaseId = selectedCaseId,
            cases = cases,
            onSelectCase = { selectedCaseId = it },
            onDismiss = { showCasePicker = false },
        )
    }
}
