package com.lpms.app.ui.clients

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.CardCornerShape
import com.example.ui.theme.PillShape
import com.lpms.app.data.CaseListItem
import com.lpms.app.data.DiaryDate
import com.lpms.app.util.ContactActions

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientDetailScreen(
    clientId: Long,
    clientViewModel: ClientViewModel,
    onNavigateBack: () -> Unit,
    onOpenCaseDetail: (Long) -> Unit,
    isDrawerOpen: Boolean = false,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = !isDrawerOpen, onBack = onNavigateBack)

    val context = LocalContext.current
    val moduleColors = AppTheme.moduleColors
    val purpleColors = moduleColors.clients
    val destructiveColors = moduleColors.destructive

    val detailFlow = remember(clientId) { clientViewModel.observeClientDetail(clientId) }
    val detail by detailFlow.collectAsStateWithLifecycle(initialValue = null)

    var showEditSheet by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.client_detail_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_navigate_back),
                        )
                    }
                },
                actions = {
                    if (detail != null) {
                        IconButton(
                            onClick = { showEditSheet = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("client_detail_edit"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.action_edit),
                            )
                        }
                        IconButton(
                            onClick = { showDeleteDialog = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("client_detail_delete"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = destructiveColors.content,
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        },
    ) { innerPadding ->
        val current = detail
        if (current == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.client_empty_title),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@Scaffold
        }

        val client = current.client
        val cases = current.cases
        val primaryPhone = if (client.phone.isNotBlank()) client.phone else client.alternatePhone
        val primaryCountryCode = if (client.phone.isNotBlank()) {
            client.phoneCountryCode
        } else {
            client.alternatePhoneCountryCode
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "client_info_card") {
                    Card(
                        shape = CardCornerShape,
                        colors = CardDefaults.cardColors(containerColor = moduleColors.tonalCardBg),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(CircleShape)
                                        .background(purpleColors.container),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = client.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = purpleColors.content,
                                    )
                                }

                                Spacer(modifier = Modifier.width(14.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = client.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "${stringResource(R.string.client_created_label)}: ${DiaryDate.formatTableDate(client.createdDate)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            if (primaryPhone.isNotBlank()) {
                                Spacer(modifier = Modifier.height(16.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Button(
                                        onClick = {
                                            ContactActions.dialPhone(context, primaryPhone, primaryCountryCode)
                                        },
                                        shape = PillShape,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = purpleColors.content,
                                            contentColor = purpleColors.onAccent,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("client_call_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Call,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.client_call))
                                    }

                                    FilledTonalButton(
                                        onClick = {
                                            ContactActions.openWhatsApp(context, primaryPhone, primaryCountryCode)
                                        },
                                        shape = PillShape,
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = purpleColors.container,
                                            contentColor = purpleColors.content,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("client_whatsapp_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Chat,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.client_whatsapp))
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            Spacer(modifier = Modifier.height(12.dp))

                            DetailFieldRow(stringResource(R.string.client_phone_label), client.fullPhone)
                            DetailFieldRow(stringResource(R.string.client_alt_phone_label), client.fullAlternatePhone)
                            DetailFieldRow(stringResource(R.string.client_email_label), client.email)
                            DetailFieldRow(stringResource(R.string.client_address_label), client.address)
                            DetailFieldRow(stringResource(R.string.client_notes_label), client.notes)
                        }
                    }
                }

                item(key = "client_cases_header") {
                    Text(
                        text = "${stringResource(R.string.client_cases_section)} (${cases.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                if (cases.isEmpty()) {
                    item(key = "client_no_cases") {
                        Surface(
                            shape = CardCornerShape,
                            color = moduleColors.tonalCardBg,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(R.string.client_no_cases),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(18.dp),
                            )
                        }
                    }
                } else {
                    items(items = cases, key = { it.caseEntity.id }) { item ->
                        ClientLinkedCaseCard(
                            item = item,
                            onClick = { onOpenCaseDetail(item.caseEntity.id) },
                        )
                    }
                }
            }
        }
    }

    if (showEditSheet && detail != null) {
        val currentClient = detail!!.client
        AddEditClientSheet(
            editingClient = currentClient,
            onSave = { name, phone, phoneCode, altPhone, altCode, email, address, notes ->
                clientViewModel.saveClient(
                    id = currentClient.id,
                    name = name,
                    phone = phone,
                    phoneCountryCode = phoneCode,
                    alternatePhone = altPhone,
                    alternatePhoneCountryCode = altCode,
                    email = email,
                    address = address,
                    notes = notes,
                )
            },
            onDismiss = { showEditSheet = false },
        )
    }

    if (showDeleteDialog && detail != null) {
        val linkedCount = detail!!.cases.size
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            shape = CardCornerShape,
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.client_delete_title)) },
            text = {
                Text(
                    text = if (linkedCount > 0) {
                        stringResource(R.string.client_delete_warning_message, linkedCount)
                    } else {
                        stringResource(R.string.client_delete_simple_message)
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        clientViewModel.deleteClient(clientId = clientId, onDeleted = onNavigateBack)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = destructiveColors.content),
                    modifier = Modifier.testTag("confirm_delete_client"),
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.diary_cancel))
                }
            },
        )
    }
}

@Composable
private fun DetailFieldRow(label: String, value: String) {
    if (value.isBlank()) return
    Column(modifier = Modifier.padding(bottom = 10.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ClientLinkedCaseCard(
    item: CaseListItem,
    onClick: () -> Unit,
) {
    val moduleColors = AppTheme.moduleColors
    val tealColors = moduleColors.caseFiles
    val activeStatus = moduleColors.statusActive
    val disposedStatus = moduleColors.statusDisposed
    val c = item.caseEntity

    Card(
        onClick = onClick,
        shape = CardCornerShape,
        colors = CardDefaults.cardColors(containerColor = moduleColors.tonalCardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("client_linked_case_${c.id}"),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = c.caseNumber.ifBlank { "Untitled Case" },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (c.isDisposed) disposedStatus.content else tealColors.content,
                    modifier = Modifier.weight(1f),
                )

                Surface(
                    shape = PillShape,
                    color = if (c.isDisposed) disposedStatus.container else activeStatus.container,
                ) {
                    Text(
                        text = c.status,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (c.isDisposed) disposedStatus.content else activeStatus.content,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
            }

            if (c.displayParties.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = c.displayParties,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            if (c.court.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = c.court,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (item.effectiveStage.isNotBlank() || item.nextHearingDate != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (item.effectiveStage.isNotBlank()) {
                        Text(
                            text = item.effectiveStage,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!c.isDisposed && item.nextHearingDate != null) {
                        Text(
                            text = "Next: ${DiaryDate.formatTableDate(item.nextHearingDate)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = tealColors.content,
                        )
                    }
                }
            }
        }
    }
}
