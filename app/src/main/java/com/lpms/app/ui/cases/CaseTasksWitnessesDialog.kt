package com.lpms.app.ui.cases

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lpms.app.data.CaseTask
import com.lpms.app.data.CaseWitness
import com.lpms.app.data.DiaryDate
import com.lpms.app.data.LpmsDatabase
import com.lpms.app.data.WitnessStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun CaseTasksWitnessesDialog(
    caseId: Long,
    caseLabel: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember(context) { LpmsDatabase.getInstance(context) }
    val tasks by remember(db, caseId) { db.caseTaskDao().observeForCase(caseId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val witnesses by remember(db, caseId) { db.caseWitnessDao().observeForCase(caseId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var tabIndex by remember { mutableIntStateOf(0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tasks & Witnesses — $caseLabel", maxLines = 1) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                TabRow(selectedTabIndex = tabIndex) {
                    Tab(
                        selected = tabIndex == 0,
                        onClick = { tabIndex = 0 },
                        text = { Text("Tasks (${tasks.count { !it.done }})") },
                    )
                    Tab(
                        selected = tabIndex == 1,
                        onClick = { tabIndex = 1 },
                        text = { Text("Witnesses (${witnesses.size})") },
                    )
                }
                Spacer(Modifier.height(10.dp))

                if (tabIndex == 0) {
                    var newTask by remember { mutableStateOf("") }
                    val presets = listOf("Vakalatnama filed", "Process Fee paid", "Certified Copy applied", "Summons served")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = newTask,
                            onValueChange = { newTask = it },
                            label = { Text("New task") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            enabled = newTask.isNotBlank(),
                            onClick = {
                                val title = newTask.trim()
                                newTask = ""
                                scope.launch(Dispatchers.IO) {
                                    db.caseTaskDao().insert(
                                        CaseTask(caseId = caseId, title = title, dueDate = DiaryDate.today()),
                                    )
                                }
                            },
                        ) {
                            Text("Add")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        item(key = "task_presets") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                presets.take(2).forEach { p ->
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            scope.launch(Dispatchers.IO) {
                                                db.caseTaskDao().insert(
                                                    CaseTask(caseId = caseId, title = p, dueDate = DiaryDate.today()),
                                                )
                                            }
                                        },
                                        label = { Text("+ $p", style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }
                        }
                        items(tasks, key = { it.id }) { task ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = task.done,
                                    onCheckedChange = { checked ->
                                        scope.launch(Dispatchers.IO) {
                                            db.caseTaskDao().update(task.copy(done = checked))
                                        }
                                    },
                                )
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textDecoration = if (task.done) TextDecoration.LineThrough else null,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        scope.launch(Dispatchers.IO) { db.caseTaskDao().delete(task) }
                                    },
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete task")
                                }
                            }
                        }
                    }
                } else {
                    var wName by remember { mutableStateOf("") }
                    var wPhone by remember { mutableStateOf("") }
                    var wStatus by remember { mutableStateOf(WitnessStatus.PENDING) }
                    OutlinedTextField(
                        value = wName,
                        onValueChange = { wName = it },
                        label = { Text("Witness name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = wPhone,
                        onValueChange = { wPhone = it },
                        label = { Text("Phone (optional)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(WitnessStatus.PENDING, WitnessStatus.SUMMONED, WitnessStatus.EXAMINED).forEach { st ->
                            FilterChip(
                                selected = wStatus == st,
                                onClick = { wStatus = st },
                                label = { Text(st, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                    Button(
                        enabled = wName.isNotBlank(),
                        onClick = {
                            val nm = wName.trim()
                            val ph = wPhone.trim()
                            val st = wStatus
                            wName = ""
                            wPhone = ""
                            scope.launch(Dispatchers.IO) {
                                db.caseWitnessDao().insert(
                                    CaseWitness(caseId = caseId, name = nm, phone = ph, status = st),
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Add Witness")
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(witnesses, key = { it.id }) { w ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(w.name, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            listOf(w.status, w.phone).filter { it.isNotBlank() }.joinToString(" · "),
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                    TextButton(
                                        onClick = {
                                            val nextStatus = when (w.status) {
                                                WitnessStatus.PENDING -> WitnessStatus.SUMMONED
                                                WitnessStatus.SUMMONED -> WitnessStatus.EXAMINED
                                                else -> WitnessStatus.PENDING
                                            }
                                            scope.launch(Dispatchers.IO) {
                                                db.caseWitnessDao().update(w.copy(status = nextStatus))
                                            }
                                        },
                                    ) {
                                        Text("Next")
                                    }
                                    IconButton(
                                        onClick = {
                                            scope.launch(Dispatchers.IO) { db.caseWitnessDao().delete(w) }
                                        },
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete witness")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
    )
}
