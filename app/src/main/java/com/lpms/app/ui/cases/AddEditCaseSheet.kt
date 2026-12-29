package com.lpms.app.ui.cases

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.ModuleColorPair
import com.example.ui.theme.PillShape
import com.example.ui.theme.SheetTopShape
import com.lpms.app.data.CaseEntity
import com.lpms.app.data.CaseStatus
import com.lpms.app.data.CaseType
import com.lpms.app.data.ClientEntity
import com.lpms.app.data.DiaryDate
import com.lpms.app.data.LpmsDatabase
import com.lpms.app.data.OurSide
import com.lpms.app.rust.LpmsRustCore
import com.lpms.app.ui.clients.AddEditClientSheet
import com.lpms.app.ui.components.lpmsTonalTextFieldColors
import com.lpms.app.ui.diary.DiaryCalendarDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray

private enum class CaseDateField {
    FILING,
    NEXT_HEARING,
    DISPOSAL,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditCaseSheet(
    editingCase: CaseEntity?,
    initialNextHearingDate: String? = null,
    clients: List<ClientEntity>,
    datesWithCases: Set<String>,
    defaultCourt: String = "",
    defaultCaseType: String = CaseType.CIVIL,
    accentColors: ModuleColorPair = AppTheme.moduleColors.caseList,
    onQuickCreateClient: (
        name: String,
        phone: String,
        phoneCountryCode: String,
        alternatePhone: String,
        alternatePhoneCountryCode: String,
        email: String,
        address: String,
        notes: String,
        onCreated: (Long) -> Unit,
    ) -> Unit,
    onSave: (
        clientId: Long?,
        caseNumber: String,
        court: String,
        caseType: String,
        petitioner: String,
        respondent: String,
        ourSide: String,
        filingDate: String,
        nextHearingDate: String?,
        currentStage: String,
        status: String,
        disposalDate: String?,
        notes: String,
        syncNextHearingDate: Boolean,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEditing = editingCase != null

    var caseNumber by remember(editingCase?.id) { mutableStateOf(editingCase?.caseNumber.orEmpty()) }
    var court by remember(editingCase?.id, defaultCourt) {
        mutableStateOf(editingCase?.court ?: defaultCourt)
    }
    var caseType by remember(editingCase?.id, defaultCaseType) {
        mutableStateOf(editingCase?.caseType ?: defaultCaseType.ifBlank { CaseType.CIVIL })
    }
    var petitioner by remember(editingCase?.id) { mutableStateOf(editingCase?.petitioner.orEmpty()) }
    var respondent by remember(editingCase?.id) { mutableStateOf(editingCase?.respondent.orEmpty()) }
    var ourSide by remember(editingCase?.id) { mutableStateOf(editingCase?.ourSide ?: OurSide.PETITIONER) }
    var selectedClientId by remember(editingCase?.id) { mutableStateOf(editingCase?.clientId) }
    var filingDate by remember(editingCase?.id) {
        mutableStateOf(editingCase?.filingDate?.takeIf { it.isNotBlank() } ?: DiaryDate.today())
    }
    var nextHearingDate by remember(editingCase?.id, initialNextHearingDate) {
        mutableStateOf(initialNextHearingDate)
    }
    var currentStage by remember(editingCase?.id) { mutableStateOf(editingCase?.currentStage.orEmpty()) }
    var status by remember(editingCase?.id) { mutableStateOf(editingCase?.status ?: CaseStatus.ACTIVE) }
    var disposalDate by remember(editingCase?.id) { mutableStateOf(editingCase?.disposalDate) }
    var notes by remember(editingCase?.id) { mutableStateOf(editingCase?.notes.orEmpty()) }

    var showCaseNoError by remember { mutableStateOf(false) }
    var showFilingDateError by remember { mutableStateOf(false) }
    var showTypeDropdown by remember { mutableStateOf(false) }
    var showClientDropdown by remember { mutableStateOf(false) }
    var showNewClientSheet by remember { mutableStateOf(false) }
    var activeDateField by remember { mutableStateOf<CaseDateField?>(null) }

    val selectedClientName = clients.firstOrNull { it.id == selectedClientId }?.name
        ?: stringResource(R.string.case_no_client)

    val context = LocalContext.current
    var conflictWarnings by remember(editingCase?.id) { mutableStateOf<List<String>>(emptyList()) }
    val oppositeParty = if (ourSide == OurSide.PETITIONER) respondent else petitioner
    LaunchedEffect(oppositeParty, editingCase?.id) {
        val query = oppositeParty.trim()
        if (query.length < 3) {
            conflictWarnings = emptyList()
            return@LaunchedEffect
        }
        delay(350L)
        val found = withContext(Dispatchers.IO) {
            runCatching {
                val db = LpmsDatabase.getInstance(context)
                val sb = StringBuilder()
                db.clientDao().getAllClientsOnce().forEach { cl ->
                    if (cl.id != selectedClientId) {
                        sb.append("CLIENT\t").append(cl.id).append('\t')
                            .append(cl.name.replace('\t', ' ').replace('\n', ' ')).append('\t')
                            .append(cl.phone).append('\t')
                            .append("Existing Client").append('\n')
                    }
                }
                db.caseDao().getAllCasesOnce().forEach { cs ->
                    if (cs.id == editingCase?.id) return@forEach
                    val label = cs.caseNumber.ifBlank { "Case #${cs.id}" }
                    if (cs.petitioner.isNotBlank()) {
                        sb.append("CASE\t").append(cs.id).append('\t')
                            .append(cs.petitioner.replace('\t', ' ').replace('\n', ' ')).append("\t\t")
                            .append("Petitioner in $label").append('\n')
                    }
                    if (cs.respondent.isNotBlank()) {
                        sb.append("CASE\t").append(cs.id).append('\t')
                            .append(cs.respondent.replace('\t', ' ').replace('\n', ' ')).append("\t\t")
                            .append("Respondent in $label").append('\n')
                    }
                }
                val raw = LpmsRustCore.checkConflictsJsonOrNull(query, "", sb.toString()).orEmpty()
                if (raw.isBlank()) return@runCatching emptyList()
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val sev = o.optString("severity")
                        if (sev == "HIGH" || sev == "MEDIUM") {
                            add("${o.optString("displayName")} — ${o.optString("contextLabel")} (${o.optString("reason")})")
                        }
                    }
                }.take(3)
            }.getOrDefault(emptyList())
        }
        conflictWarnings = found
    }

    val fieldShape = RoundedCornerShape(16.dp)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = SheetTopShape,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = stringResource(if (isEditing) R.string.edit_case else R.string.add_case),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(modifier = Modifier.height(16.dp))

            val fieldColors = lpmsTonalTextFieldColors(accentColor = accentColors.content)

            TextField(
                value = caseNumber,
                onValueChange = {
                    caseNumber = it
                    if (it.isNotBlank()) showCaseNoError = false
                },
                label = { Text(stringResource(R.string.case_number_label)) },
                singleLine = true,
                isError = showCaseNoError,
                supportingText = if (showCaseNoError) {
                    { Text(stringResource(R.string.case_number_required)) }
                } else {
                    null
                },
                shape = fieldShape,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("case_sheet_number"),
            )

            Spacer(modifier = Modifier.height(10.dp))

            TextField(
                value = court,
                onValueChange = { court = it },
                label = { Text(stringResource(R.string.case_court_label)) },
                singleLine = true,
                shape = fieldShape,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("case_sheet_court"),
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Case Type dropdown
            Box(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    shape = fieldShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(fieldShape)
                        .clickable { showTypeDropdown = true }
                        .testTag("case_sheet_type_dropdown"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.case_type_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = caseType,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ArrowDropDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                DropdownMenu(
                    expanded = showTypeDropdown,
                    onDismissRequest = { showTypeDropdown = false },
                    shape = RoundedCornerShape(18.dp),
                    containerColor = MaterialTheme.colorScheme.surface,
                ) {
                    CaseType.all.forEach { typeOption ->
                        DropdownMenuItem(
                            text = { Text(typeOption) },
                            onClick = {
                                caseType = typeOption
                                showTypeDropdown = false
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Client dropdown with "+ New Client" option inside
            Box(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    shape = fieldShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(fieldShape)
                        .clickable { showClientDropdown = true }
                        .testTag("case_sheet_client_dropdown"),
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
                                text = stringResource(R.string.case_client_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = selectedClientName,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (selectedClientId != null) {
                                    accentColors.content
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ArrowDropDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                DropdownMenu(
                    expanded = showClientDropdown,
                    onDismissRequest = { showClientDropdown = false },
                    shape = RoundedCornerShape(18.dp),
                    containerColor = MaterialTheme.colorScheme.surface,
                ) {
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.PersonAdd,
                                    contentDescription = null,
                                    tint = AppTheme.moduleColors.clients.content,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.case_new_client_option),
                                    color = AppTheme.moduleColors.clients.content,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        },
                        onClick = {
                            showClientDropdown = false
                            showNewClientSheet = true
                        },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.case_no_client)) },
                        onClick = {
                            selectedClientId = null
                            showClientDropdown = false
                        },
                    )
                    clients.forEach { client ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(client.name)
                                    if (client.fullPhone.isNotBlank()) {
                                        Text(
                                            text = client.fullPhone,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            },
                            onClick = {
                                selectedClientId = client.id
                                showClientDropdown = false
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            TextField(
                value = petitioner,
                onValueChange = { petitioner = it },
                label = { Text(stringResource(R.string.case_petitioner_label)) },
                singleLine = true,
                shape = fieldShape,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("case_sheet_petitioner"),
            )

            Spacer(modifier = Modifier.height(10.dp))

            TextField(
                value = respondent,
                onValueChange = { respondent = it },
                label = { Text(stringResource(R.string.case_respondent_label)) },
                singleLine = true,
                shape = fieldShape,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("case_sheet_respondent"),
            )

            if (conflictWarnings.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = fieldShape,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("case_sheet_conflict_warning"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Possible Conflict of Interest",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            conflictWarnings.forEach { msg ->
                                Text(
                                    text = "• $msg",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Our Side selector (Petitioner / Respondent)
            Text(
                text = stringResource(R.string.case_our_side_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OurSide.all.forEach { side ->
                    val selected = ourSide == side
                    FilterChip(
                        selected = selected,
                        onClick = { ourSide = side },
                        label = { Text(side) },
                        shape = PillShape,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            selectedContainerColor = accentColors.container,
                            selectedLabelColor = accentColors.content,
                        ),
                        border = null,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Filing Date picker row (required)
            DateSelectorRow(
                label = "${stringResource(R.string.case_filing_date_label)} *",
                isoDate = filingDate,
                allowClear = false,
                isError = showFilingDateError,
                accentColors = accentColors,
                onPickClick = { activeDateField = CaseDateField.FILING },
                onClearClick = {},
                modifier = Modifier.testTag("case_sheet_filing_date"),
            )
            if (showFilingDateError) {
                Text(
                    text = stringResource(R.string.case_filing_date_required),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(start = 12.dp, top = 4.dp),
                )
            }

            if (status != CaseStatus.DISPOSED) {
                Spacer(modifier = Modifier.height(10.dp))

                // Next / First Hearing Date picker row (optional)
                DateSelectorRow(
                    label = stringResource(R.string.case_first_next_hearing_label),
                    isoDate = nextHearingDate,
                    allowClear = true,
                    accentColors = accentColors,
                    onPickClick = { activeDateField = CaseDateField.NEXT_HEARING },
                    onClearClick = { nextHearingDate = null },
                    modifier = Modifier.testTag("case_sheet_next_hearing_date"),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            TextField(
                value = currentStage,
                onValueChange = { currentStage = it },
                label = { Text(stringResource(R.string.case_stage_label)) },
                singleLine = true,
                shape = fieldShape,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("case_sheet_stage"),
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Status selector (Active / Disposed)
            Text(
                text = stringResource(R.string.case_status_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(CaseStatus.ACTIVE, CaseStatus.DISPOSED).forEach { st ->
                    val selected = status == st
                    FilterChip(
                        selected = selected,
                        onClick = {
                            status = st
                            if (st == CaseStatus.DISPOSED) {
                                if (disposalDate == null) {
                                    disposalDate = DiaryDate.today()
                                }
                                nextHearingDate = null
                            } else if (st == CaseStatus.ACTIVE) {
                                disposalDate = null
                            }
                        },
                        label = { Text(st) },
                        shape = PillShape,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            selectedContainerColor = accentColors.container,
                            selectedLabelColor = accentColors.content,
                        ),
                        border = null,
                    )
                }
            }

            if (status == CaseStatus.DISPOSED) {
                Spacer(modifier = Modifier.height(10.dp))
                DateSelectorRow(
                    label = stringResource(R.string.case_disposal_date_label),
                    isoDate = disposalDate,
                    allowClear = true,
                    accentColors = accentColors,
                    onPickClick = { activeDateField = CaseDateField.DISPOSAL },
                    onClearClick = { disposalDate = null },
                    modifier = Modifier.testTag("case_sheet_disposal_date"),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            TextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.case_notes_label)) },
                minLines = 2,
                maxLines = 5,
                shape = fieldShape,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("case_sheet_notes"),
            )

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FilledTonalButton(
                    onClick = onDismiss,
                    shape = PillShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("case_sheet_cancel"),
                ) {
                    Text(stringResource(R.string.diary_cancel))
                }

                Button(
                    onClick = {
                        if (caseNumber.isBlank()) {
                            showCaseNoError = true
                            return@Button
                        }
                        if (filingDate.isBlank()) {
                            showFilingDateError = true
                            return@Button
                        }
                        val effectiveNextHearing = if (status == CaseStatus.DISPOSED) null else nextHearingDate
                        val shouldSyncNextHearing = !isEditing || (effectiveNextHearing != initialNextHearingDate)
                        onSave(
                            selectedClientId,
                            caseNumber,
                            court,
                            caseType,
                            petitioner,
                            respondent,
                            ourSide,
                            filingDate,
                            effectiveNextHearing,
                            currentStage,
                            status,
                            disposalDate,
                            notes,
                            shouldSyncNextHearing,
                        )
                        onDismiss()
                    },
                    shape = PillShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColors.content,
                        contentColor = accentColors.onAccent,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("case_sheet_save"),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }

    if (showNewClientSheet) {
        AddEditClientSheet(
            editingClient = null,
            onSave = { name, phone, phoneCode, altPhone, altPhoneCode, email, address, clientNotes ->
                onQuickCreateClient(name, phone, phoneCode, altPhone, altPhoneCode, email, address, clientNotes) { newId ->
                    selectedClientId = newId
                }
            },
            onDismiss = { showNewClientSheet = false },
        )
    }

    activeDateField?.let { field ->
        val currentVal = when (field) {
            CaseDateField.FILING -> filingDate
            CaseDateField.NEXT_HEARING -> nextHearingDate
            CaseDateField.DISPOSAL -> disposalDate
        }
        val titleRes = when (field) {
            CaseDateField.FILING -> R.string.case_filing_date_label
            CaseDateField.NEXT_HEARING -> R.string.case_first_next_hearing_label
            CaseDateField.DISPOSAL -> R.string.case_disposal_date_label
        }
        val initialMonth = when (field) {
            CaseDateField.FILING -> filingDate.ifBlank { DiaryDate.today() }
            CaseDateField.NEXT_HEARING -> nextHearingDate ?: DiaryDate.addDays(filingDate.ifBlank { DiaryDate.today() }, 1)
            CaseDateField.DISPOSAL -> disposalDate ?: DiaryDate.today()
        }

        DiaryCalendarDialog(
            title = stringResource(titleRes),
            selectedDate = currentVal?.takeIf { it.isNotBlank() },
            initialMonthDate = initialMonth,
            datesWithCases = datesWithCases,
            showTodayShortcut = true,
            showClearAction = field != CaseDateField.FILING && !currentVal.isNullOrBlank(),
            accentColors = accentColors,
            onDateSelected = { picked ->
                when (field) {
                    CaseDateField.FILING -> {
                        filingDate = picked
                        showFilingDateError = false
                    }
                    CaseDateField.NEXT_HEARING -> nextHearingDate = picked
                    CaseDateField.DISPOSAL -> disposalDate = picked
                }
                activeDateField = null
            },
            onClearDate = {
                when (field) {
                    CaseDateField.FILING -> Unit
                    CaseDateField.NEXT_HEARING -> nextHearingDate = null
                    CaseDateField.DISPOSAL -> disposalDate = null
                }
                activeDateField = null
            },
            onDismiss = { activeDateField = null },
        )
    }
}

@Composable
private fun DateSelectorRow(
    label: String,
    isoDate: String?,
    allowClear: Boolean,
    accentColors: ModuleColorPair,
    onPickClick: () -> Unit,
    onClearClick: () -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isError) {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onPickClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Event,
                contentDescription = null,
                tint = if (isError) MaterialTheme.colorScheme.error else accentColors.content,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = isoDate?.takeIf { it.isNotBlank() }?.let { DiaryDate.formatFullDate(it) }
                        ?: stringResource(R.string.action_select_date),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (!isoDate.isNullOrBlank()) {
                        accentColors.content
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            if (allowClear && !isoDate.isNullOrBlank()) {
                IconButton(onClick = onClearClick) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.diary_clear_date),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
