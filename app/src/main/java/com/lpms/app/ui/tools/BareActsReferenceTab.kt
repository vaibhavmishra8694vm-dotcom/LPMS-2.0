package com.lpms.app.ui.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lpms.app.rust.LpmsRustCore
import org.json.JSONArray

@Composable
internal fun BareActsReferenceTab() {
    var mode by remember { mutableIntStateOf(0) } // 0=Offences, 1=CPC, 2=Constitution, 3=Limitation
    var query by remember { mutableStateOf("") }
    var offenceFilter by remember { mutableStateOf("all") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = mode == 0, onClick = { mode = 0 }, label = { Text("Offences") })
            FilterChip(selected = mode == 1, onClick = { mode = 1 }, label = { Text("CPC") })
            FilterChip(selected = mode == 2, onClick = { mode = 2 }, label = { Text("Const.") })
            FilterChip(selected = mode == 3, onClick = { mode = 3 }, label = { Text("Limit.") })
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search section, article, order, or keyword…") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (mode == 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = offenceFilter == "all", onClick = { offenceFilter = "all" }, label = { Text("All") })
                FilterChip(selected = offenceFilter == "bailable", onClick = { offenceFilter = "bailable" }, label = { Text("Bailable") })
                FilterChip(selected = offenceFilter == "non_bailable", onClick = { offenceFilter = "non_bailable" }, label = { Text("Non-Bailable") })
            }
        }

        val cards = remember(mode, query, offenceFilter) {
            when (mode) {
                0 -> runCatching {
                    val arr = JSONArray(LpmsRustCore.searchOffencesJsonOrNull(query, offenceFilter).orEmpty())
                    List(arr.length()) { i ->
                        val o = arr.getJSONObject(i)
                        val badge = buildString {
                            append(if (o.optBoolean("bailable")) "Bailable" else "Non-Bailable")
                            append(" · ")
                            append(if (o.optBoolean("cognizable")) "Cognizable" else "Non-Cognizable")
                            append(" · ")
                            append(o.optString("court"))
                        }
                        Triple(
                            "BNS ${o.optString("bns")}  (IPC ${o.optString("ipc")})",
                            "${o.optString("titleEn")} / ${o.optString("titleHi")}",
                            "$badge\n${o.optString("maxPunishment")} · ${o.optString("compoundable")}",
                        )
                    }
                }.getOrDefault(emptyList())
                1 -> runCatching {
                    val arr = JSONArray(LpmsRustCore.searchCpcOrdersJsonOrNull(query).orEmpty())
                    List(arr.length()) { i ->
                        val o = arr.getJSONObject(i)
                        Triple("${o.optString("order")} — ${o.optString("title")}", o.optString("keyRules"), o.optString("note"))
                    }
                }.getOrDefault(emptyList())
                2 -> runCatching {
                    val arr = JSONArray(LpmsRustCore.searchConstitutionJsonOrNull(query).orEmpty())
                    List(arr.length()) { i ->
                        val o = arr.getJSONObject(i)
                        Triple("${o.optString("article")} (${o.optString("part")})", o.optString("title"), o.optString("summary"))
                    }
                }.getOrDefault(emptyList())
                else -> runCatching {
                    val arr = JSONArray(LpmsRustCore.searchLimitationScheduleJsonOrNull(query, "all").orEmpty())
                    List(arr.length()) { i ->
                        val o = arr.getJSONObject(i)
                        Triple("${o.optString("article")} · ${o.optString("category")} · ${o.optString("period")}", o.optString("description"), "From: ${o.optString("startPoint")}")
                    }
                }.getOrDefault(emptyList())
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(cards) { (head, sub, body) ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(head, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        Text(body, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
