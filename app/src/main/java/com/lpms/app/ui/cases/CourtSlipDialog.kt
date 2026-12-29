package com.lpms.app.ui.cases

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lpms.app.data.AdvocateProfileEntity
import com.lpms.app.data.CaseEntity
import com.lpms.app.data.CourtSlipPdfExporter
import com.lpms.app.data.DiaryDate
import kotlinx.coroutines.launch

@Composable
fun CourtSlipDialog(
    caseEntity: CaseEntity,
    hearingDateIso: String?,
    profile: AdvocateProfileEntity?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var slipType by remember { mutableStateOf("appearance_memo") }
    var lang by remember { mutableStateOf("en") }
    var reason by remember { mutableStateOf("") }
    var previewText by remember { mutableStateOf("") }
    var exporting by remember { mutableStateOf(false) }

    val dateDisplay = remember(hearingDateIso) {
        hearingDateIso?.takeIf { it.isNotBlank() }?.let { DiaryDate.formatTableDate(it) }
            ?: DiaryDate.formatTableDate(DiaryDate.today())
    }

    LaunchedEffect(slipType, lang, reason) {
        previewText = CourtSlipPdfExporter.buildSlipText(
            slipType = slipType,
            lang = lang,
            caseEntity = caseEntity,
            hearingDateDisplay = dateDisplay,
            reason = reason,
            profile = profile,
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Court Slip / Application PDF") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = slipType == "appearance_memo",
                        onClick = { slipType = "appearance_memo" },
                        label = { Text("Appearance") },
                    )
                    FilterChip(
                        selected = slipType == "adjournment",
                        onClick = { slipType = "adjournment" },
                        label = { Text("Adjourn") },
                    )
                    FilterChip(
                        selected = slipType == "inspection_slip",
                        onClick = { slipType = "inspection_slip" },
                        label = { Text("Inspect") },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = lang == "en", onClick = { lang = "en" }, label = { Text("English") })
                    FilterChip(selected = lang == "hi", onClick = { lang = "hi" }, label = { Text("हिंदी") })
                }
                if (slipType != "appearance_memo") {
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                OutlinedTextField(
                    value = previewText,
                    onValueChange = { previewText = it },
                    label = { Text("Editable Preview") },
                    minLines = 7,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !exporting && previewText.isNotBlank(),
                onClick = {
                    exporting = true
                    scope.launch {
                        runCatching {
                            val file = CourtSlipPdfExporter.exportSlipPdf(
                                context = context,
                                slipType = slipType,
                                bodyText = previewText,
                                caseNumber = caseEntity.caseNumber,
                            )
                            CourtSlipPdfExporter.sharePdf(
                                context = context,
                                pdfFile = file,
                                title = "$slipType - ${caseEntity.caseNumber}",
                            )
                        }
                        exporting = false
                        onDismiss()
                    }
                },
            ) {
                Text(if (exporting) "Exporting…" else "Export PDF")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
