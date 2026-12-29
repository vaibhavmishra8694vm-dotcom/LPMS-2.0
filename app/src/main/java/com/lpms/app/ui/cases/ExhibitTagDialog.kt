package com.lpms.app.ui.cases

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lpms.app.data.CaseDocument
import com.lpms.app.data.DiaryDate
import com.lpms.app.data.LpmsDatabase
import com.lpms.app.rust.LpmsRustCore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun ExhibitTagDialog(
    document: CaseDocument,
    existingMarks: List<String>,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var exhibitMark by remember(document.id) { mutableStateOf(document.exhibitMark) }
    var exhibitDate by remember(document.id) {
        mutableStateOf(document.exhibitDate.ifBlank { DiaryDate.today() })
    }
    var admissibility by remember(document.id) {
        mutableStateOf(document.admissibility.ifBlank { "Admitted" })
    }

    val existingJoined = remember(existingMarks) { existingMarks.joinToString("\n") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tag Exhibit — ${document.title}", maxLines = 1) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("P" to "Ex. P-#", "D" to "Ex. D-#", "MARK" to "Mark #").forEach { (kind, label) ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                val next = LpmsRustCore.suggestNextExhibitOrNull(existingJoined, kind)
                                    ?: if (kind == "MARK") "Mark A" else "Ex. $kind-1"
                                exhibitMark = next
                            },
                            label = { Text("Auto $label") },
                        )
                    }
                }
                OutlinedTextField(
                    value = exhibitMark,
                    onValueChange = { exhibitMark = it },
                    label = { Text("Exhibit Mark (e.g. Ex. P-1)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = exhibitDate,
                    onValueChange = { exhibitDate = it },
                    label = { Text("Marking Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Admitted", "Objected", "Marked").forEach { status ->
                        FilterChip(
                            selected = admissibility == status,
                            onClick = { admissibility = status },
                            label = { Text(status) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val updated = document.copy(
                        exhibitMark = exhibitMark.trim(),
                        exhibitDate = exhibitDate.trim(),
                        admissibility = admissibility.trim(),
                    )
                    scope.launch(Dispatchers.IO) {
                        LpmsDatabase.getInstance(context).caseDocumentDao().update(updated)
                    }
                    onDismiss()
                },
            ) {
                Text("Save Exhibit")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
