package com.lpms.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lpms.app.util.ContactActions

@Composable
fun WhatsAppUpdateDialog(
    clientName: String,
    phone: String,
    countryCode: String = "+91",
    caseNumber: String,
    court: String,
    hearingDate: String,
    stage: String,
    amountDue: String = "",
    advocateName: String = "",
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var lang by remember { mutableStateOf("en") }
    var templateId by remember { mutableStateOf("hearing_reminder") }
    var message by remember { mutableStateOf("") }

    LaunchedEffect(lang, templateId) {
        message = ContactActions.buildWhatsAppUpdateMessage(
            templateId = templateId,
            lang = lang,
            clientName = clientName,
            caseNumber = caseNumber,
            court = court,
            hearingDate = hearingDate,
            stage = stage,
            amountDue = amountDue,
            advocateName = advocateName,
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("WhatsApp Client Update") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = lang == "en",
                        onClick = { lang = "en" },
                        label = { Text("English") },
                    )
                    FilterChip(
                        selected = lang == "hi",
                        onClick = { lang = "hi" },
                        label = { Text("हिंदी") },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = templateId == "hearing_reminder",
                        onClick = { templateId = "hearing_reminder" },
                        label = { Text("Hearing") },
                    )
                    FilterChip(
                        selected = templateId == "stage_update",
                        onClick = { templateId = "stage_update" },
                        label = { Text("Update") },
                    )
                    FilterChip(
                        selected = templateId == "fee_reminder",
                        onClick = { templateId = "fee_reminder" },
                        label = { Text("Fee") },
                    )
                }
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Message") },
                    minLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    ContactActions.openWhatsAppWithMessage(context, phone, message, countryCode)
                    onDismiss()
                },
            ) {
                Text("Send on WhatsApp")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
