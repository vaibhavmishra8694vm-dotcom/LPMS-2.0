package com.lpms.app.ui.profile

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.CardInkDark
import com.example.ui.theme.LpmsWhite
import com.example.ui.theme.PillShape
import com.example.ui.theme.SheetTopShape
import com.lpms.app.data.CardQrMode
import com.lpms.app.data.PaymentQrConfig
import com.lpms.app.ui.components.lpmsTonalTextFieldColors
import com.lpms.app.util.BusinessCardExporter
import com.lpms.app.util.QrCodeGenerator

@Composable
fun PaymentQrProfileSection(
    paymentQr: PaymentQrConfig,
    defaultPayeeName: String,
    onChooseQrFromGallery: () -> Unit,
    onTakeQrPhoto: () -> Unit,
    onGenerateFromUpi: (upiId: String, payeeName: String) -> Unit,
    onUpdateUpiDetails: (upiId: String, payeeName: String) -> Unit,
    onShowUpiIdOnCardChange: (Boolean) -> Unit,
    onCardQrModeChange: (CardQrMode) -> Unit,
    onOpenFullScreen: () -> Unit,
    onShareQr: () -> Unit,
    onRemoveQr: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val moduleColors = AppTheme.moduleColors
    val destructiveColors = moduleColors.destructive

    var showUploadPickerSheet by remember { mutableStateOf(false) }
    var showCreateUpiSheet by remember { mutableStateOf(false) }
    var showEditUpiDialog by remember { mutableStateOf(false) }
    var showRemoveConfirm by remember { mutableStateOf(false) }

    val qrBitmap = remember(paymentQr.qrImagePath, paymentQr.imageVersion) {
        BusinessCardExporter.loadPaymentQrBitmap(paymentQr.qrImagePath)?.asImageBitmap()
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = moduleColors.tonalCardBg,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("profile_payment_qr_section"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Section header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.payment_qr_section_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (paymentQr.isConfigured) {
                            stringResource(R.string.payment_qr_subtitle_active)
                        } else {
                            stringResource(R.string.payment_qr_subtitle_empty)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (paymentQr.isConfigured && qrBitmap != null) {
                // Configured QR preview row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable(onClick = onOpenFullScreen)
                        .padding(12.dp)
                        .testTag("payment_qr_preview_row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(LpmsWhite)
                            .padding(5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            bitmap = qrBitmap,
                            contentDescription = stringResource(R.string.cd_payment_qr_image),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        val shownPayee = paymentQr.payeeName.ifBlank { defaultPayeeName }.ifBlank {
                            stringResource(R.string.payment_qr_section_title)
                        }
                        Text(
                            text = shownPayee,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = paymentQr.upiId.ifBlank { stringResource(R.string.payment_qr_uploaded_image_label) },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                onClick = onOpenFullScreen,
                                shape = PillShape,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.testTag("payment_qr_view_fullscreen_chip"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Fullscreen,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.payment_qr_view_action),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                            Surface(
                                onClick = onShareQr,
                                shape = PillShape,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.testTag("payment_qr_share_chip"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.card_action_share),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }

                // Business card QR mode selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.payment_qr_card_mode_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    CardQrModeSelectorRow(
                        selectedMode = paymentQr.cardQrMode,
                        onSelectMode = onCardQrModeChange,
                    )
                }

                // Show UPI ID on card toggle + optional UPI ID edit row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable { onShowUpiIdOnCardChange(!paymentQr.showUpiIdOnCard) }
                        .minimumInteractiveComponentSize()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("payment_qr_show_upi_toggle"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.payment_qr_show_upi_on_card),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (paymentQr.upiId.isNotBlank()) {
                                paymentQr.upiId
                            } else {
                                stringResource(R.string.payment_qr_add_upi_optional_hint)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = paymentQr.showUpiIdOnCard,
                        onCheckedChange = onShowUpiIdOnCardChange,
                    )
                }

                PaymentQrFlatActionRow(
                    icon = Icons.Rounded.Edit,
                    title = if (paymentQr.upiId.isBlank()) {
                        stringResource(R.string.payment_qr_add_upi_details)
                    } else {
                        stringResource(R.string.payment_qr_edit_upi_details)
                    },
                    subtitle = stringResource(R.string.payment_qr_edit_upi_details_desc),
                    onClick = { showEditUpiDialog = true },
                    testTag = "payment_qr_edit_upi_row",
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            }

            // Two ways to add or replace Payment QR
            PaymentQrFlatActionRow(
                icon = Icons.Rounded.QrCodeScanner,
                title = stringResource(R.string.payment_qr_upload_title),
                subtitle = stringResource(R.string.payment_qr_upload_desc),
                onClick = { showUploadPickerSheet = true },
                testTag = "payment_qr_upload_row",
            )

            PaymentQrFlatActionRow(
                icon = Icons.Rounded.AccountBalanceWallet,
                title = stringResource(R.string.payment_qr_create_upi_title),
                subtitle = stringResource(R.string.payment_qr_create_upi_desc),
                onClick = { showCreateUpiSheet = true },
                testTag = "payment_qr_create_upi_row",
            )

            if (paymentQr.isConfigured) {
                PaymentQrFlatActionRow(
                    icon = Icons.Rounded.DeleteOutline,
                    title = stringResource(R.string.payment_qr_remove_title),
                    subtitle = null,
                    containerColor = destructiveColors.container.copy(alpha = 0.7f),
                    iconTint = destructiveColors.content,
                    titleColor = destructiveColors.content,
                    onClick = { showRemoveConfirm = true },
                    testTag = "payment_qr_remove_row",
                )
            }
        }
    }

    if (showUploadPickerSheet) {
        PaymentQrUploadSourceSheet(
            onChooseFromGallery = {
                showUploadPickerSheet = false
                onChooseQrFromGallery()
            },
            onTakePhoto = {
                showUploadPickerSheet = false
                onTakeQrPhoto()
            },
            onDismiss = { showUploadPickerSheet = false },
        )
    }

    if (showCreateUpiSheet) {
        CreateUpiQrBottomSheet(
            initialUpiId = paymentQr.upiId,
            initialPayeeName = paymentQr.payeeName.ifBlank { defaultPayeeName },
            onSave = { upiId, payeeName ->
                showCreateUpiSheet = false
                onGenerateFromUpi(upiId, payeeName)
            },
            onDismiss = { showCreateUpiSheet = false },
        )
    }

    if (showEditUpiDialog) {
        EditUpiDetailsDialog(
            initialUpiId = paymentQr.upiId,
            initialPayeeName = paymentQr.payeeName.ifBlank { defaultPayeeName },
            onSave = { upiId, payeeName ->
                showEditUpiDialog = false
                onUpdateUpiDetails(upiId, payeeName)
            },
            onDismiss = { showEditUpiDialog = false },
        )
    }

    if (showRemoveConfirm) {
        AlertDialog(
            onDismissRequest = { showRemoveConfirm = false },
            title = { Text(stringResource(R.string.payment_qr_remove_confirm_title)) },
            text = { Text(stringResource(R.string.payment_qr_remove_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRemoveConfirm = false
                        onRemoveQr()
                    },
                    modifier = Modifier.testTag("payment_qr_remove_confirm_button"),
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = destructiveColors.content,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveConfirm = false }) {
                    Text(stringResource(R.string.diary_cancel))
                }
            },
        )
    }
}

@Composable
fun CardQrModeSelectorRow(
    selectedMode: CardQrMode,
    onSelectMode: (CardQrMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        CardQrMode.entries.forEach { mode ->
            val selected = selectedMode == mode
            Surface(
                onClick = { onSelectMode(mode) },
                shape = PillShape,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surface
                },
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("card_qr_mode_${mode.key}"),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = when (mode) {
                            CardQrMode.CONTACT -> stringResource(R.string.payment_qr_mode_contact)
                            CardQrMode.PAYMENT -> stringResource(R.string.payment_qr_mode_payment)
                            CardQrMode.BOTH -> stringResource(R.string.payment_qr_mode_both)
                        },
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun PaymentQrFlatActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    testTag: String,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    iconTint: Color = MaterialTheme.colorScheme.onSurface,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(containerColor)
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = titleColor,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaymentQrUploadSourceSheet(
    onChooseFromGallery: () -> Unit,
    onTakePhoto: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = SheetTopShape,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.payment_qr_upload_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 6.dp),
            )

            PaymentQrFlatActionRow(
                icon = Icons.Rounded.PhotoLibrary,
                title = stringResource(R.string.photo_choose_gallery),
                subtitle = stringResource(R.string.payment_qr_pick_gallery_desc),
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                onClick = onChooseFromGallery,
                testTag = "payment_qr_source_gallery",
            )

            PaymentQrFlatActionRow(
                icon = Icons.Rounded.PhotoCamera,
                title = stringResource(R.string.photo_take_photo),
                subtitle = stringResource(R.string.payment_qr_take_photo_desc),
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                onClick = onTakePhoto,
                testTag = "payment_qr_source_camera",
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateUpiQrBottomSheet(
    initialUpiId: String,
    initialPayeeName: String,
    onSave: (upiId: String, payeeName: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var upiId by remember { mutableStateOf(initialUpiId) }
    var payeeName by remember { mutableStateOf(initialPayeeName) }
    var showError by remember { mutableStateOf(false) }

    val isValid = QrCodeGenerator.isValidUpiId(upiId)
    val previewMatrix = remember(upiId, payeeName) {
        if (QrCodeGenerator.isValidUpiId(upiId)) {
            QrCodeGenerator.encode(QrCodeGenerator.buildUpiUri(upiId, payeeName))
        } else {
            null
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = SheetTopShape,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(R.string.payment_qr_create_upi_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            TextField(
                value = upiId,
                onValueChange = {
                    upiId = it.trim()
                    if (showError && QrCodeGenerator.isValidUpiId(upiId)) showError = false
                },
                label = { Text(stringResource(R.string.payment_qr_upi_id_label)) },
                placeholder = { Text(stringResource(R.string.payment_qr_upi_id_hint)) },
                isError = showError && !isValid,
                supportingText = if (showError && !isValid) {
                    { Text(stringResource(R.string.payment_qr_upi_id_invalid)) }
                } else {
                    { Text(stringResource(R.string.payment_qr_upi_id_helper)) }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = lpmsTonalTextFieldColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payment_qr_upi_id_input"),
            )

            TextField(
                value = payeeName,
                onValueChange = { payeeName = it },
                label = { Text(stringResource(R.string.payment_qr_payee_name_label)) },
                placeholder = { Text(stringResource(R.string.payment_qr_payee_name_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = lpmsTonalTextFieldColors(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("payment_qr_payee_name_input"),
            )

            if (previewMatrix != null) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = LpmsWhite,
                        tonalElevation = 0.dp,
                        shadowElevation = 1.dp,
                    ) {
                        Canvas(
                            modifier = Modifier
                                .padding(12.dp)
                                .size(144.dp),
                        ) {
                            val count = previewMatrix.size
                            if (count > 0) {
                                val cell = minOf(size.width, size.height) / count.toFloat()
                                val ox = (size.width - cell * count) / 2f
                                val oy = (size.height - cell * count) / 2f
                                for (r in 0 until count) {
                                    for (c in 0 until count) {
                                        if (previewMatrix.get(r, c)) {
                                            drawRect(
                                                color = CardInkDark,
                                                topLeft = Offset(ox + c * cell, oy + r * cell),
                                                size = Size(cell + 0.5f, cell + 0.5f),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(
                    onClick = onDismiss,
                    shape = PillShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Text(stringResource(R.string.diary_cancel))
                }
                Button(
                    onClick = {
                        if (isValid) {
                            onSave(upiId.trim(), payeeName.trim())
                        } else {
                            showError = true
                        }
                    },
                    shape = PillShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("payment_qr_generate_save_button"),
                ) {
                    Text(
                        text = stringResource(R.string.payment_qr_generate_save),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }
    }
}

@Composable
private fun EditUpiDetailsDialog(
    initialUpiId: String,
    initialPayeeName: String,
    onSave: (upiId: String, payeeName: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var upiId by remember { mutableStateOf(initialUpiId) }
    var payeeName by remember { mutableStateOf(initialPayeeName) }
    var upiError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.payment_qr_edit_upi_details)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TextField(
                    value = upiId,
                    onValueChange = {
                        upiId = it.trim()
                        if (upiError && (upiId.isEmpty() || QrCodeGenerator.isValidUpiId(upiId))) {
                            upiError = false
                        }
                    },
                    label = { Text(stringResource(R.string.payment_qr_upi_id_label)) },
                    placeholder = { Text(stringResource(R.string.payment_qr_upi_id_hint)) },
                    isError = upiError,
                    supportingText = if (upiError) {
                        { Text(stringResource(R.string.payment_qr_upi_id_invalid)) }
                    } else {
                        null
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = lpmsTonalTextFieldColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth(),
                )
                TextField(
                    value = payeeName,
                    onValueChange = { payeeName = it },
                    label = { Text(stringResource(R.string.payment_qr_payee_name_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = lpmsTonalTextFieldColors(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val trimmedUpi = upiId.trim()
                    if (trimmedUpi.isNotEmpty() && !QrCodeGenerator.isValidUpiId(trimmedUpi)) {
                        upiError = true
                    } else {
                        onSave(trimmedUpi, payeeName.trim())
                    }
                },
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.diary_cancel))
            }
        },
    )
}
