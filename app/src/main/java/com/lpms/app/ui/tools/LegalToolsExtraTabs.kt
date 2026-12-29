package com.lpms.app.ui.tools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private data class StateOpt(val code: String, val label: String)
private data class GlossaryRow(val en: String, val hi: String, val category: String, val meaning: String)
private data class SnippetRow(val id: String, val title: String, val lang: String, val body: String)
private data class OverdueRow(val caseNumber: String, val clientName: String, val billed: Long, val received: Long, val due: Long)
private data class MonthColRow(val month: String, val collected: Long)

@Composable
internal fun CourtFeeInterestTab() {
    var mode by remember { mutableIntStateOf(0) } // 0 = Court Fee, 1 = Interest, 2 = Arrears
    val states = remember {
        val raw = LpmsRustCore.courtFeeStatesJsonOrNull().orEmpty()
        runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                StateOpt(o.optString("code"), o.optString("label"))
            }
        }.getOrDefault(listOf(StateOpt("DEFAULT", "Generic Estimate"), StateOpt("UP", "Uttar Pradesh"), StateOpt("DL", "Delhi"), StateOpt("MH", "Maharashtra")))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = mode == 0, onClick = { mode = 0 }, label = { Text("Court Fee") })
            FilterChip(selected = mode == 1, onClick = { mode = 1 }, label = { Text("Interest s.34") })
            FilterChip(selected = mode == 2, onClick = { mode = 2 }, label = { Text("Arrears") })
        }

        when (mode) {
            0 -> {
                var selectedState by remember { mutableStateOf(states.firstOrNull()?.code ?: "DEFAULT") }
                var valuation by remember { mutableStateOf("500000") }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(states) { st ->
                        FilterChip(
                            selected = selectedState == st.code,
                            onClick = { selectedState = st.code },
                            label = { Text(st.code) },
                        )
                    }
                }
                OutlinedTextField(
                    value = valuation,
                    onValueChange = { valuation = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Suit Valuation (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                val amt = valuation.toDoubleOrNull() ?: 0.0
                val resJson = remember(selectedState, amt) {
                    LpmsRustCore.calculateCourtFeeJsonOrNull(selectedState, amt).orEmpty()
                }
                val obj = remember(resJson) { runCatching { JSONObject(resJson) }.getOrNull() }
                if (obj != null) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(obj.optString("stateLabel"), style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Est. Court Fee: ₹${obj.optLong("estimatedFee")}",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(obj.optString("basis"), style = MaterialTheme.typography.bodySmall)
                            Text(obj.optString("note"), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            1 -> {
                var principal by remember { mutableStateOf("100000") }
                var rate by remember { mutableStateOf("12") }
                var startIso by remember { mutableStateOf("2025-01-01") }
                var endIso by remember { mutableStateOf(DiaryDate.today()) }
                var compound by remember { mutableStateOf(false) }

                OutlinedTextField(
                    value = principal,
                    onValueChange = { principal = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Principal / Cheque Amount (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = rate,
                    onValueChange = { rate = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Annual Interest Rate (%)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startIso,
                        onValueChange = { startIso = it },
                        label = { Text("From (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = endIso,
                        onValueChange = { endIso = it },
                        label = { Text("To (YYYY-MM-DD)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !compound, onClick = { compound = false }, label = { Text("Simple (s.34)") })
                    FilterChip(selected = compound, onClick = { compound = true }, label = { Text("Compound") })
                }
                val resJson = remember(principal, rate, startIso, endIso, compound) {
                    LpmsRustCore.calculateInterestJsonOrNull(
                        principal.toDoubleOrNull() ?: 0.0,
                        rate.toDoubleOrNull() ?: 0.0,
                        startIso,
                        endIso,
                        compound,
                    ).orEmpty()
                }
                val obj = remember(resJson) { runCatching { JSONObject(resJson) }.getOrNull() }
                if (obj != null && obj.has("interest")) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${obj.optString("mode")} · ${obj.optLong("days")} days", style = MaterialTheme.typography.labelMedium)
                            Text(
                                "Interest: ₹${"%.2f".format(obj.optDouble("interest"))}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "Total Payable: ₹${"%.2f".format(obj.optDouble("total"))}",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                }
            }
            else -> {
                var monthly by remember { mutableStateOf("15000") }
                var months by remember { mutableStateOf("12") }
                var paid by remember { mutableStateOf("0") }
                OutlinedTextField(
                    value = monthly,
                    onValueChange = { monthly = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Monthly Maintenance / Rent (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = months,
                        onValueChange = { months = it.filter(Char::isDigit) },
                        label = { Text("Months") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = paid,
                        onValueChange = { paid = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Already Paid (₹)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
                val resJson = remember(monthly, months, paid) {
                    LpmsRustCore.calculateArrearsJsonOrNull(
                        monthly.toDoubleOrNull() ?: 0.0,
                        months.toLongOrNull() ?: 0L,
                        paid.toDoubleOrNull() ?: 0.0,
                    ).orEmpty()
                }
                val obj = remember(resJson) { runCatching { JSONObject(resJson) }.getOrNull() }
                if (obj != null && obj.has("netArrears")) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Gross Due: ₹${"%.0f".format(obj.optDouble("grossDue"))}")
                            Text("Already Paid: ₹${"%.0f".format(obj.optDouble("alreadyPaid"))}")
                            Text(
                                "Net Arrears: ₹${"%.0f".format(obj.optDouble("netArrears"))}",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun GlossarySnippetsTab(onCopy: (String, String) -> Unit) {
    var mode by remember { mutableIntStateOf(0) } // 0 = Glossary, 1 = Snippets
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("all") }

    val terms = remember(query, category) {
        val raw = LpmsRustCore.searchGlossaryJsonOrNull(query, category).orEmpty()
        runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                GlossaryRow(o.optString("en"), o.optString("hi"), o.optString("category"), o.optString("meaning"))
            }
        }.getOrDefault(emptyList())
    }

    val snippets = remember {
        val raw = LpmsRustCore.draftSnippetsJsonOrNull().orEmpty()
        runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                SnippetRow(o.optString("id"), o.optString("title"), o.optString("lang"), o.optString("body"))
            }
        }.getOrDefault(emptyList())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = mode == 0, onClick = { mode = 0 }, label = { Text("EN ↔ HI Terms") })
            FilterChip(selected = mode == 1, onClick = { mode = 1 }, label = { Text("Draft Snippets") })
        }
        if (mode == 0) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search term (English or हिंदी)…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf("all", "Civil", "Criminal", "Procedure", "Evidence", "Limitation")) { c ->
                    FilterChip(
                        selected = category == c,
                        onClick = { category = c },
                        label = { Text(c.replaceFirstChar { it.uppercase() }) },
                    )
                }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(terms) { t ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(t.en, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(t.hi, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                                Text(t.meaning, style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { onCopy("${t.en} / ${t.hi}", "Copied term") }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy")
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(snippets, key = { it.id }) { s ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    s.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                Button(onClick = { onCopy(s.body, "Copied snippet: ${s.title}") }) {
                                    Text("Copy")
                                }
                            }
                            Text(s.body, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun FeeAnalyticsTab() {
    val context = LocalContext.current
    var agreed by remember { mutableStateOf(0L) }
    var received by remember { mutableStateOf(0L) }
    var expenses by remember { mutableStateOf(0L) }
    var due by remember { mutableStateOf(0L) }
    var overdue by remember { mutableStateOf<List<OverdueRow>>(emptyList()) }
    var monthly by remember { mutableStateOf<List<MonthColRow>>(emptyList()) }
    var portfolioTotal by remember { mutableStateOf(0) }
    var portfolioActive by remember { mutableStateOf(0) }
    var portfolioDisposed by remember { mutableStateOf(0) }
    var portfolioDisposalRate by remember { mutableStateOf(0.0) }
    var portfolioAvgDays by remember { mutableStateOf(0L) }
    var portfolioUpcoming7 by remember { mutableStateOf(0) }
    var portfolioUpcoming30 by remember { mutableStateOf(0) }
    var portfolioStale by remember { mutableStateOf(0) }
    var portfolioExportTsv by remember { mutableStateOf("") }
    var csvCopied by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val db = LpmsDatabase.getInstance(context)
            val allCases = db.caseDao().getAllCasesOnce()
            val cases = allCases.associateBy { it.id }
            val clients = db.clientDao().getAllClientsOnce().associateBy { it.id }
            val fees = db.feeDao().getAllOnce()
            val hearingsByCase = db.diaryDao().getAllHearingsOnce().groupBy { it.caseId }
            val today = DiaryDate.today()
            val tsv = buildString {
                fees.forEach { f ->
                    val cs = cases[f.caseId]
                    val clName = cs?.clientId?.let { clients[it]?.name }.orEmpty()
                    append(f.caseId).append('\t')
                    append(cs?.caseNumber.orEmpty().replace('\t', ' ')).append('\t')
                    append(clName.replace('\t', ' ')).append('\t')
                    append(f.kind).append('\t')
                    append(f.amountRupees).append('\t')
                    append(f.date).append('\n')
                }
            }
            val portfolioTsv = buildString {
                allCases.forEach { cs ->
                    val nextHearing = hearingsByCase[cs.id]
                        .orEmpty()
                        .mapNotNull { it.nextDate?.takeIf(String::isNotBlank) ?: it.date.takeIf(String::isNotBlank) }
                        .filter { it >= today }
                        .minOrNull()
                        .orEmpty()
                    append(cs.id).append('\t')
                    append(cs.caseNumber.replace('\t', ' ')).append('\t')
                    append(cs.court.replace('\t', ' ')).append('\t')
                    append(cs.caseType.replace('\t', ' ')).append('\t')
                    append(cs.status.replace('\t', ' ')).append('\t')
                    append(cs.filingDate.orEmpty()).append('\t')
                    append(cs.disposalDate.orEmpty()).append('\t')
                    append(nextHearing).append('\n')
                }
            }
            portfolioExportTsv = buildString {
                append("Case ID\tCase Number\tCourt\tType\tStatus\tFiling Date\tDisposal Date\tNext Hearing\n")
                append(portfolioTsv)
            }
            val rawPortfolio = LpmsRustCore.analyzePortfolioJsonOrNull(portfolioTsv, today).orEmpty()
            runCatching {
                val p = JSONObject(rawPortfolio)
                portfolioTotal = p.optInt("totalCases")
                portfolioActive = p.optInt("activeCases")
                portfolioDisposed = p.optInt("disposedCases")
                portfolioDisposalRate = p.optDouble("disposalRatePct")
                portfolioAvgDays = p.optLong("avgDisposalDays")
                portfolioUpcoming7 = p.optInt("upcoming7Days")
                portfolioUpcoming30 = p.optInt("upcoming30Days")
                portfolioStale = p.optInt("staleCount")
            }
            val raw = LpmsRustCore.analyzeFeesJsonOrNull(tsv).orEmpty()
            runCatching {
                val o = JSONObject(raw)
                agreed = o.optLong("agreedTotal")
                received = o.optLong("receivedTotal")
                expenses = o.optLong("expensesTotal")
                due = o.optLong("balanceDue")
                val oArr = o.optJSONArray("overdueCases") ?: JSONArray()
                overdue = List(oArr.length()) { i ->
                    val r = oArr.getJSONObject(i)
                    OverdueRow(
                        r.optString("caseNumber"),
                        r.optString("clientName"),
                        r.optLong("billed"),
                        r.optLong("received"),
                        r.optLong("balanceDue"),
                    )
                }
                val mArr = o.optJSONArray("monthlyCollections") ?: JSONArray()
                monthly = List(mArr.length()) { i ->
                    val r = mArr.getJSONObject(i)
                    MonthColRow(r.optString("month"), r.optLong("collected"))
                }
            }
            loaded = true
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "portfolio_totals") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Case Portfolio Analytics (Rust Engine)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("Total: $portfolioTotal  ·  Active: $portfolioActive  ·  Disposed: $portfolioDisposed")
                    Text("Disposal Rate: ${"%.1f".format(portfolioDisposalRate)}%  ·  Avg Disposal: ${portfolioAvgDays}d")
                    Text("Upcoming: $portfolioUpcoming7 (7d) / $portfolioUpcoming30 (30d)  ·  Stale Active: $portfolioStale")
                    Spacer(Modifier.height(4.dp))
                    Button(
                        enabled = loaded && portfolioTotal > 0,
                        onClick = {
                            val csv = LpmsRustCore.tsvToSafeCsvOrNull(portfolioExportTsv) ?: portfolioExportTsv
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("LPMS Portfolio CSV", csv))
                            csvCopied = true
                        },
                    ) {
                        Text(if (csvCopied) "Safe CSV Copied" else "Copy Safe CSV Export")
                    }
                }
            }
        }
        item(key = "fee_totals") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Chamber Fee Summary (Rust Engine)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("Agreed Fees: ₹$agreed")
                    Text("Expenses: ₹$expenses")
                    Text("Collected: ₹$received", fontWeight = FontWeight.SemiBold)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("Total Pending Due: ₹$due", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (monthly.isNotEmpty()) {
            item(key = "fee_monthly") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Recent Monthly Collections", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        monthly.forEach { m ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(m.month)
                                Text("₹${m.collected}", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
        item(key = "overdue_hdr") {
            Spacer(Modifier.height(4.dp))
            Text(
                if (loaded && overdue.isEmpty()) "All fees settled — no pending dues!"
                else "Pending by Case (${overdue.size})",
                style = MaterialTheme.typography.titleMedium,
            )
        }
        items(overdue) { r ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(r.caseNumber, fontWeight = FontWeight.SemiBold)
                        Text("${r.clientName} · Paid ₹${r.received}/₹${r.billed}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        "Due ₹${r.due}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}
