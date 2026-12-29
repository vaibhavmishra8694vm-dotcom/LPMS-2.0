package com.lpms.app.ui.cases

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lpms.app.data.AdvocateProfileEntity
import com.lpms.app.data.CaseEntity
import com.lpms.app.data.ClientEntity
import com.lpms.app.data.DiaryDate
import com.lpms.app.data.FeeEntry
import com.lpms.app.data.FeeEntryKind
import com.lpms.app.data.FeeReceiptPdfExporter
import com.lpms.app.data.FeeSummary
import com.lpms.app.data.LpmsDatabase
import com.lpms.app.data.PaymentQrRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun FeeLedgerDialog(
    caseEntity: CaseEntity,
    client: ClientEntity?,
    profile: AdvocateProfileEntity?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember(context) { LpmsDatabase.getInstance(context) }
    val entries by db.feeDao().observeForCase(caseEntity.id).collectAsStateWithLifecycle(initialValue = emptyList())

    val summary = remember(entries) {
        FeeSummary(
            agreedTotal = entries.filter { it.kind == FeeEntryKind.AGREED_FEE }.sumOf { it.amountRupees },
            receivedTotal = entries.filter { it.kind == FeeEntryKind.PAYMENT }.sumOf { it.amountRupees },
            expensesTotal = entries.filter { it.kind == FeeEntryKind.EXPENSE }.sumOf { it.amountRupees },
        )
    }

    var kind by remember { mutableStateOf(FeeEntryKind.PAYMENT) }
    var amountText by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("UPI") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Fee Ledger & Expenses") },
        text = {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text("Agreed", style = MaterialTheme.typography.labelSmall)
                            Text(FeeReceiptPdfExporter.formatInr(summary.agreedTotal), fontWeight = FontWeight.SemiBold)
                        }
                        Column {
                            Text("Received", style = MaterialTheme.typography.labelSmall)
                            Text(FeeReceiptPdfExporter.formatInr(summary.receivedTotal), fontWeight = FontWeight.SemiBold)
                        }
                        Column {
                            Text("Expenses", style = MaterialTheme.typography.labelSmall)
                            Text(FeeReceiptPdfExporter.formatInr(summary.expensesTotal), fontWeight = FontWeight.SemiBold)
                        }
                        Column {
                            Text("Due", style = MaterialTheme.typography.labelSmall)
                            Text(
                                FeeReceiptPdfExporter.formatInr(summary.balanceDue),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = kind == FeeEntryKind.AGREED_FEE, onClick = { kind = FeeEntryKind.AGREED_FEE }, label = { Text("Fee") })
                    FilterChip(selected = kind == FeeEntryKind.PAYMENT, onClick = { kind = FeeEntryKind.PAYMENT }, label = { Text("Paid") })
                    FilterChip(selected = kind == FeeEntryKind.EXPENSE, onClick = { kind = FeeEntryKind.EXPENSE }, label = { Text("Expense") })
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit) },
                    label = { Text("Amount (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Particulars (e.g. Retainer, Court Fee)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("UPI", "Cash", "Bank").forEach { m ->
                        FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m) })
                    }
                }
                Button(
                    onClick = {
                        val amt = amountText.toLongOrNull() ?: return@Button
                        if (amt <= 0L) return@Button
                        scope.launch(Dispatchers.IO) {
                            val rNo = "LPMS-${caseEntity.id}-${System.currentTimeMillis().toString().takeLast(5)}"
                            db.feeDao().insert(
                                FeeEntry(
                                    caseId = caseEntity.id,
                                    kind = kind,
                                    amountRupees = amt,
                                    date = DiaryDate.today(),
                                    description = desc.trim(),
                                    paymentMode = mode,
                                    receiptNumber = if (kind == FeeEntryKind.PAYMENT) rNo else "",
                                )
                            )
                        }
                        amountText = ""
                        desc = ""
                    },
                    enabled = (amountText.toLongOrNull() ?: 0L) > 0L,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Add Entry")
                }

                HorizontalDivider()
                Spacer(Modifier.height(2.dp))
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(180.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(entries, key = { it.id }) { e ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${e.kind.replace('_', ' ')} • ${FeeReceiptPdfExporter.formatInr(e.amountRupees)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    "${e.date} • ${e.paymentMode}${if (e.description.isNotBlank()) " • ${e.description}" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                            if (e.kind == FeeEntryKind.PAYMENT || e.kind == FeeEntryKind.EXPENSE) {
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            val upi = withContext(Dispatchers.IO) {
                                                PaymentQrRepository.getInstance(context).paymentQrFlow.first().upiId
                                            }
                                            val pdf = FeeReceiptPdfExporter.exportReceiptPdf(
                                                context = context,
                                                entry = e,
                                                caseEntity = caseEntity,
                                                client = client,
                                                profile = profile,
                                                upiId = upi,
                                            )
                                            FeeReceiptPdfExporter.shareReceiptPdf(
                                                context,
                                                pdf,
                                                e.receiptNumber.ifBlank { "${e.id}" },
                                            )
                                        }
                                    },
                                ) {
                                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Share Receipt PDF")
                                }
                            }
                            IconButton(
                                onClick = {
                                    scope.launch(Dispatchers.IO) { db.feeDao().deleteById(e.id) }
                                },
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete entry")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
