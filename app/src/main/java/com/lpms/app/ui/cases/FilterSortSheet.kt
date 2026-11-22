package com.lpms.app.ui.cases

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.CardCornerShape
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.PillShape
import com.example.ui.theme.SheetTopShape
import com.lpms.app.data.CaseType
import com.lpms.app.data.ClientEntity

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterSortSheet(
    currentState: CaseFilesFilterState,
    availableCourts: List<String>,
    clients: List<ClientEntity>,
    onApply: (CaseFilesFilterState) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val tealColors = AppTheme.moduleColors.caseFiles
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var draftSort by remember(currentState) { mutableStateOf(currentState.sortOption) }
    var draftTypes by remember(currentState) { mutableStateOf(currentState.selectedCaseTypes) }
    var draftCourt by remember(currentState) { mutableStateOf(currentState.selectedCourt) }
    var draftClientId by remember(currentState) { mutableStateOf(currentState.selectedClientId) }

    var showCourtMenu by remember { mutableStateOf(false) }
    var showClientMenu by remember { mutableStateOf(false) }

    val selectedClientName = clients.firstOrNull { it.id == draftClientId }?.name
        ?: stringResource(R.string.filter_all_clients)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = SheetTopShape,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = stringResource(R.string.filter_sort_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(modifier = Modifier.height(18.dp))

            // SORT (single choice)
            Text(
                text = stringResource(R.string.sort_section_title),
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.5.sp,
                letterSpacing = 0.8.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(8.dp))

            val sortOptions = listOf(
                CaseSortOption.NAME_ASC to stringResource(R.string.sort_name_az),
                CaseSortOption.NAME_DESC to stringResource(R.string.sort_name_za),
                CaseSortOption.FILING_NEWEST to stringResource(R.string.sort_filing_newest),
                CaseSortOption.FILING_OLDEST to stringResource(R.string.sort_filing_oldest),
                CaseSortOption.NEXT_HEARING_NEAREST to stringResource(R.string.sort_next_hearing_nearest),
                CaseSortOption.RECENTLY_UPDATED to stringResource(R.string.sort_recently_updated),
            )

            Surface(
                shape = CardCornerShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    sortOptions.forEachIndexed { index, (option, label) ->
                        val selected = draftSort == option
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { draftSort = option }
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                                .testTag("sort_option_${option.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { draftSort = option },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = tealColors.content,
                                    unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                color = if (selected) tealColors.content else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        if (index < sortOptions.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                                modifier = Modifier.padding(horizontal = 14.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // FILTER section
            Text(
                text = stringResource(R.string.filter_section_title),
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.5.sp,
                letterSpacing = 0.8.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Case Type chips
            Text(
                text = stringResource(R.string.case_type_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                CaseType.all.forEach { caseType ->
                    val isSelected = caseType in draftTypes
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            draftTypes = if (isSelected) {
                                draftTypes - caseType
                            } else {
                                draftTypes + caseType
                            }
                        },
                        label = {
                            Text(
                                text = caseType,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                            )
                        },
                        leadingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else {
                            null
                        },
                        shape = PillShape,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            selectedContainerColor = tealColors.container,
                            selectedLabelColor = tealColors.content,
                            selectedLeadingIconColor = tealColors.content,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = MaterialTheme.colorScheme.outline,
                            selectedBorderColor = tealColors.content.copy(alpha = 0.45f),
                            borderWidth = 1.dp,
                            selectedBorderWidth = 1.dp,
                        ),
                        modifier = Modifier.testTag("filter_type_chip_${caseType.lowercase()}"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Court dropdown selector
            Box(modifier = Modifier.fillMaxWidth()) {
                FilterDropdownField(
                    label = stringResource(R.string.filter_court_label),
                    value = draftCourt ?: stringResource(R.string.filter_all_courts),
                    isSelected = !draftCourt.isNullOrBlank(),
                    onClick = { showCourtMenu = true },
                    modifier = Modifier.testTag("filter_court_selector"),
                )

                DropdownMenu(
                    expanded = showCourtMenu,
                    onDismissRequest = { showCourtMenu = false },
                    shape = RoundedCornerShape(18.dp),
                    containerColor = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.filter_all_courts),
                                fontWeight = if (draftCourt == null) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (draftCourt == null) tealColors.content else MaterialTheme.colorScheme.onSurface,
                            )
                        },
                        onClick = {
                            draftCourt = null
                            showCourtMenu = false
                        },
                    )
                    availableCourts.forEach { courtOption ->
                        val selected = draftCourt.equals(courtOption, ignoreCase = true)
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = courtOption,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) tealColors.content else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            onClick = {
                                draftCourt = courtOption
                                showCourtMenu = false
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Client dropdown selector
            Box(modifier = Modifier.fillMaxWidth()) {
                FilterDropdownField(
                    label = stringResource(R.string.filter_client_label),
                    value = selectedClientName,
                    isSelected = draftClientId != null,
                    onClick = { showClientMenu = true },
                    modifier = Modifier.testTag("filter_client_selector"),
                )

                DropdownMenu(
                    expanded = showClientMenu,
                    onDismissRequest = { showClientMenu = false },
                    shape = RoundedCornerShape(18.dp),
                    containerColor = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.filter_all_clients),
                                fontWeight = if (draftClientId == null) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (draftClientId == null) tealColors.content else MaterialTheme.colorScheme.onSurface,
                            )
                        },
                        onClick = {
                            draftClientId = null
                            showClientMenu = false
                        },
                    )
                    clients.forEach { client ->
                        val selected = draftClientId == client.id
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = client.name,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) tealColors.content else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            onClick = {
                                draftClientId = client.id
                                showClientMenu = false
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Pill Buttons: Reset & Apply
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        draftSort = CaseSortOption.RECENTLY_UPDATED
                        draftTypes = emptySet()
                        draftCourt = null
                        draftClientId = null
                        onReset()
                    },
                    shape = PillShape,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("filter_reset_button"),
                ) {
                    Text(stringResource(R.string.action_reset))
                }

                Button(
                    onClick = {
                        onApply(
                            CaseFilesFilterState(
                                sortOption = draftSort,
                                selectedCaseTypes = draftTypes,
                                selectedCourt = draftCourt,
                                selectedClientId = draftClientId,
                            )
                        )
                        onDismiss()
                    },
                    shape = PillShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tealColors.content,
                        contentColor = tealColors.onAccent,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("filter_apply_button"),
                ) {
                    Text(stringResource(R.string.action_apply))
                }
            }
        }
    }
}

@Composable
private fun FilterDropdownField(
    label: String,
    value: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tealColors = AppTheme.moduleColors.caseFiles
    val shape = RoundedCornerShape(18.dp)
    Surface(
        shape = shape,
        color = if (isSelected) tealColors.container.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) tealColors.content.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline,
        ),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(shape)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = if (isSelected) tealColors.content else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ArrowDropDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
