package com.lpms.app.ui.clients

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.PillShape
import com.example.ui.theme.SheetTopShape
import com.lpms.app.data.ClientEntity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditClientSheet(
    editingClient: ClientEntity?,
    onSave: (
        name: String,
        phone: String,
        alternatePhone: String,
        email: String,
        address: String,
        notes: String,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val purpleColors = AppTheme.moduleColors.clients
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEditing = editingClient != null
    val fieldShape = RoundedCornerShape(16.dp)

    var name by remember(editingClient?.id) { mutableStateOf(editingClient?.name.orEmpty()) }
    var phone by remember(editingClient?.id) { mutableStateOf(editingClient?.phone.orEmpty()) }
    var alternatePhone by remember(editingClient?.id) { mutableStateOf(editingClient?.alternatePhone.orEmpty()) }
    var email by remember(editingClient?.id) { mutableStateOf(editingClient?.email.orEmpty()) }
    var address by remember(editingClient?.id) { mutableStateOf(editingClient?.address.orEmpty()) }
    var notes by remember(editingClient?.id) { mutableStateOf(editingClient?.notes.orEmpty()) }
    var showNameError by remember { mutableStateOf(false) }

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
                text = stringResource(if (isEditing) R.string.edit_client else R.string.add_client),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    if (it.isNotBlank()) showNameError = false
                },
                label = { Text(stringResource(R.string.client_name_label)) },
                singleLine = true,
                isError = showNameError,
                supportingText = if (showNameError) {
                    { Text(stringResource(R.string.client_name_required)) }
                } else {
                    null
                },
                shape = fieldShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("client_sheet_name"),
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text(stringResource(R.string.client_phone_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = fieldShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("client_sheet_phone"),
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = alternatePhone,
                onValueChange = { alternatePhone = it },
                label = { Text(stringResource(R.string.client_alt_phone_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = fieldShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("client_sheet_alt_phone"),
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text(stringResource(R.string.client_email_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = fieldShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("client_sheet_email"),
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text(stringResource(R.string.client_address_label)) },
                minLines = 2,
                maxLines = 4,
                shape = fieldShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("client_sheet_address"),
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.client_notes_label)) },
                minLines = 2,
                maxLines = 5,
                shape = fieldShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("client_sheet_notes"),
            )

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = PillShape,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("client_sheet_cancel"),
                ) {
                    Text(text = stringResource(R.string.diary_cancel))
                }

                Button(
                    onClick = {
                        if (name.isBlank()) {
                            showNameError = true
                            return@Button
                        }
                        onSave(name, phone, alternatePhone, email, address, notes)
                        onDismiss()
                    },
                    shape = PillShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = purpleColors.content,
                        contentColor = purpleColors.onAccent,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("client_sheet_save"),
                ) {
                    Text(text = stringResource(R.string.action_save))
                }
            }
        }
    }
}
