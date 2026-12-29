package com.lpms.app.ui.tools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.lpms.app.data.DiaryDate
import com.lpms.app.data.LpmsDatabase
import com.lpms.app.rust.LpmsRustCore
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private data class LawMappingRow(
    val family: String,
    val oldCode: String,
    val oldSection: String,
    val newCode: String,
    val newSection: String,
    val titleEn: String,
    val titleHi: String,
    val note: String,
)

private data class LimitationPresetRow(
    val id: String,
    val title: String,
    val statute: String,
    val notes: String,
)

private data class LimitationResultUi(
    val title: String,
    val statute: String,
    val deadlineIso: String,
    val deadlineDisplay: String,
    val daysRemaining: Long,
    val isOverdue: Boolean,
    val notes: String,
)

private data class ParsedOrderUi(
    val cnr: String,
    val caseNumber: String,
    val court: String,
    val petitioner: String,
    val respondent: String,
    val nextHearingIso: String,
    val stage: String,
)

private data class ConflictHitUi(
    val entityType: String,
    val id: Long,
    val displayName: String,
    val contextLabel: String,
    val severity: String,
    val reason: String,
)

/**
 * Offline Legal Tools hub powered by the zero-dependency Rust core (`lpms-core`):
 * 1. IPC ↔ BNS / CrPC ↔ BNSS / IEA ↔ BSA Converter
 * 2. Limitation Period & Filing Deadline Calculator
 * 3. e-Courts / CNR / Order Paste Parser
 * 4. Conflict-of-Interest Checker
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegalToolsScreen(
    onNavigateBack: () -> Unit,
    onCreateCaseFromParsed: ((caseNumber: String, court: String, petitioner: String, respondent: String, nextDate: String) -> Unit)? = null,
    isDrawerOpen: Boolean = false,
) {
    BackHandler(enabled = !isDrawerOpen, onBack = onNavigateBack)
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        "IPC↔BNS",
        "Limitation",
        "CNR Parser",
        "Conflict Check",
        "Court Fee",
        "Glossary",
        "Fee Stats",
        "Bare Acts",
    )

    fun copyToClipboard(text: String, msg: String) {
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cb?.setPrimaryClip(ClipData.newPlainText("LPMS", text))
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Legal Tools (Offline Rust)") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label) },
                    )
                }
            }

            when (selectedTab) {
                0 -> LawConverterTab(onMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } })
                1 -> LimitationCalculatorTab()
                2 -> CnrParserTab(onCreateCaseFromParsed = onCreateCaseFromParsed)
                3 -> ConflictCheckTab()
                4 -> CourtFeeInterestTab()
                5 -> GlossarySnippetsTab(onCopy = ::copyToClipboard)
                6 -> FeeAnalyticsTab()
                7 -> BareActsReferenceTab()
            }
        }
    }
}

@Composable
private fun LawConverterTab(onMessage: (String) -> Unit) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var family by remember { mutableStateOf("ALL") }
    val rows = remember(query, family) {
        val raw = LpmsRustCore.searchLawMappingsJsonOrNull(query, family).orEmpty()
        parseLawMappings(raw)
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search section or keyword (e.g. 420, 302, 65B, जमानत)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("ALL", "IPC→BNS", "CrPC→BNSS", "IEA→BSA").forEach { f ->
                FilterChip(
                    selected = family == f,
                    onClick = { family = f },
                    label = { Text(f) },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        if (!LpmsRustCore.isAvailable) {
            Text(
                "Native Rust core library is loaded automatically in Android NDK builds.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
        }
        LazyColumn(
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(rows) { row ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${row.oldCode} ${row.oldSection}  →  ${row.newCode} ${row.newSection}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(row.titleEn, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                row.titleHi,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (row.note.isNotBlank()) {
                                Text(
                                    row.note,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                val text = "${row.oldCode} ${row.oldSection} -> ${row.newCode} ${row.newSection} (${row.titleEn})"
                                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cb?.setPrimaryClip(ClipData.newPlainText("Section Mapping", text))
                                onMessage("Copied: ${row.oldCode} ${row.oldSection} → ${row.newCode} ${row.newSection}")
                            },
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy mapping")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LimitationCalculatorTab() {
    val presets = remember {
        parseLimitationPresets(LpmsRustCore.limitationPresetsJsonOrNull().orEmpty())
    }
    var selectedId by remember { mutableStateOf(presets.firstOrNull()?.id ?: "ni138_notice") }
    var startDateIso by remember { mutableStateOf(DiaryDate.today()) }
    var excludedDaysText by remember { mutableStateOf("0") }
    val today = remember { DiaryDate.today() }
    val fallbackYear = remember { Calendar.getInstance().get(Calendar.YEAR) }

    val result = remember(selectedId, startDateIso, excludedDaysText) {
        val excl = excludedDaysText.trim().toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        val raw = LpmsRustCore.calculateLimitationJsonOrNull(selectedId, startDateIso, today, excl, fallbackYear)
            ?: return@remember null
        parseLimitationResult(raw)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Calculate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Select Statutory Period", style = MaterialTheme.typography.titleMedium)
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            presets.forEach { preset ->
                FilterChip(
                    selected = selectedId == preset.id,
                    onClick = { selectedId = preset.id },
                    label = { Text("${preset.title} (${preset.statute})") },
                )
            }
        }
        OutlinedTextField(
            value = startDateIso,
            onValueChange = { startDateIso = it },
            label = { Text("Start Date (YYYY-MM-DD)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = excludedDaysText,
            onValueChange = { excludedDaysText = it.filter(Char::isDigit) },
            label = { Text("Excluded Days (certified copy / vacation)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        if (result != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (result.isOverdue) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                ),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(result.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Deadline: ${result.deadlineDisplay} (${result.deadlineIso})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        if (result.isOverdue) {
                            "OVERDUE by ${-result.daysRemaining} day(s)"
                        } else {
                            "${result.daysRemaining} day(s) remaining"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(result.statute, style = MaterialTheme.typography.labelMedium)
                    Text(result.notes, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun CnrParserTab(
    onCreateCaseFromParsed: ((String, String, String, String, String) -> Unit)?,
) {
    var rawText by remember { mutableStateOf("") }
    var parsed by remember { mutableStateOf<ParsedOrderUi?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.DocumentScanner, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Paste e-Courts Status or Order Text", style = MaterialTheme.typography.titleMedium)
        }
        OutlinedTextField(
            value = rawText,
            onValueChange = { rawText = it },
            label = { Text("Paste raw text (CNR, Case No., Court, Parties, Next Date)") },
            minLines = 6,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = {
                val json = LpmsRustCore.parseCourtOrderJsonOrNull(rawText).orEmpty()
                parsed = parseOrderResult(json)
            },
            enabled = rawText.isNotBlank(),
        ) {
            Text("Parse Offline with Rust")
        }
        parsed?.let { p ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (p.cnr.isNotBlank()) Text("CNR: ${p.cnr}", fontWeight = FontWeight.SemiBold)
                    if (p.caseNumber.isNotBlank()) Text("Case No.: ${p.caseNumber}")
                    if (p.court.isNotBlank()) Text("Court: ${p.court}")
                    if (p.petitioner.isNotBlank() || p.respondent.isNotBlank()) {
                        Text("Parties: ${p.petitioner} vs ${p.respondent}")
                    }
                    if (p.stage.isNotBlank()) Text("Stage: ${p.stage}")
                    if (p.nextHearingIso.isNotBlank()) Text("Next Date: ${p.nextHearingIso}")
                    if (onCreateCaseFromParsed != null) {
                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = {
                                onCreateCaseFromParsed(
                                    p.caseNumber,
                                    p.court,
                                    p.petitioner,
                                    p.respondent,
                                    p.nextHearingIso,
                                )
                            },
                        ) {
                            Text("Open Cases with Parsed Details")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConflictCheckTab() {
    val context = LocalContext.current
    var partyName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<ConflictHitUi>>(emptyList()) }
    var hasSearched by remember { mutableStateOf(false) }

    LaunchedEffect(partyName, phone) {
        if (partyName.trim().length < 3 && phone.filter(Char::isDigit).length < 10) {
            hits = emptyList()
            hasSearched = false
            return@LaunchedEffect
        }
        hits = withContext(Dispatchers.IO) {
            val db = LpmsDatabase.getInstance(context)
            val sb = StringBuilder()
            db.clientDao().getAllClientsOnce().forEach { c ->
                sb.append("CLIENT\t").append(c.id).append('\t')
                    .append(c.name.replace('\t', ' ').replace('\n', ' ')).append('\t')
                    .append(c.phone).append('\t')
                    .append("Existing Client").append('\n')
            }
            db.caseDao().getAllCasesOnce().forEach { cs ->
                if (cs.petitioner.isNotBlank()) {
                    sb.append("CASE\t").append(cs.id).append('\t')
                        .append(cs.petitioner.replace('\t', ' ').replace('\n', ' ')).append("\t\t")
                        .append("Petitioner in ${cs.caseNumber.ifBlank { "Case #${cs.id}" }}").append('\n')
                }
                if (cs.respondent.isNotBlank()) {
                    sb.append("CASE\t").append(cs.id).append('\t')
                        .append(cs.respondent.replace('\t', ' ').replace('\n', ' ')).append("\t\t")
                        .append("Respondent in ${cs.caseNumber.ifBlank { "Case #${cs.id}" }}").append('\n')
                }
            }
            val json = LpmsRustCore.checkConflictsJsonOrNull(partyName, phone, sb.toString()).orEmpty()
            parseConflicts(json)
        }
        hasSearched = true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Gavel, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Check Conflict of Interest", style = MaterialTheme.typography.titleMedium)
        }
        OutlinedTextField(
            value = partyName,
            onValueChange = { partyName = it },
            label = { Text("Opposite party or client name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text("Phone number (optional)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth(),
        )
        HorizontalDivider()
        if (hasSearched && hits.isEmpty()) {
            Text(
                "No potential conflict found among saved clients or cases.",
                color = MaterialTheme.colorScheme.primary,
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(hits) { h ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = if (h.severity == "HIGH") {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.Warning, contentDescription = null)
                            Column {
                                Text("${h.severity}: ${h.displayName}", fontWeight = FontWeight.SemiBold)
                                Text(h.contextLabel, style = MaterialTheme.typography.bodySmall)
                                Text(h.reason, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun parseLawMappings(raw: String): List<LawMappingRow> {
    if (raw.isBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(raw)
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            LawMappingRow(
                family = o.optString("family"),
                oldCode = o.optString("oldCode"),
                oldSection = o.optString("oldSection"),
                newCode = o.optString("newCode"),
                newSection = o.optString("newSection"),
                titleEn = o.optString("titleEn"),
                titleHi = o.optString("titleHi"),
                note = o.optString("note"),
            )
        }
    }.getOrDefault(emptyList())
}

private fun parseLimitationPresets(raw: String): List<LimitationPresetRow> {
    if (raw.isBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(raw)
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            LimitationPresetRow(
                id = o.optString("id"),
                title = o.optString("title"),
                statute = o.optString("statute"),
                notes = o.optString("notes"),
            )
        }
    }.getOrDefault(emptyList())
}

private fun parseLimitationResult(raw: String): LimitationResultUi? {
    if (raw.isBlank() || raw == "{}") return null
    return runCatching {
        val o = JSONObject(raw)
        LimitationResultUi(
            title = o.optString("title"),
            statute = o.optString("statute"),
            deadlineIso = o.optString("deadlineIso"),
            deadlineDisplay = o.optString("deadlineDisplay"),
            daysRemaining = o.optLong("daysRemaining"),
            isOverdue = o.optBoolean("isOverdue"),
            notes = o.optString("notes"),
        )
    }.getOrNull()
}

private fun parseOrderResult(raw: String): ParsedOrderUi? {
    if (raw.isBlank()) return null
    return runCatching {
        val o = JSONObject(raw)
        ParsedOrderUi(
            cnr = o.optString("cnr"),
            caseNumber = o.optString("caseNumber"),
            court = o.optString("court"),
            petitioner = o.optString("petitioner"),
            respondent = o.optString("respondent"),
            nextHearingIso = o.optString("nextHearingIso"),
            stage = o.optString("stage"),
        )
    }.getOrNull()
}

private fun parseConflicts(raw: String): List<ConflictHitUi> {
    if (raw.isBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(raw)
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            ConflictHitUi(
                entityType = o.optString("entityType"),
                id = o.optLong("id"),
                displayName = o.optString("displayName"),
                contextLabel = o.optString("contextLabel"),
                severity = o.optString("severity"),
                reason = o.optString("reason"),
            )
        }
    }.getOrDefault(emptyList())
}
