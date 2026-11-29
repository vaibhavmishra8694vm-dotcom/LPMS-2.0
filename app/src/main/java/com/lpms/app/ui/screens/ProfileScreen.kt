package com.lpms.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.PillShape
import com.lpms.app.data.extractTenDigitLocalNumber
import com.lpms.app.ui.components.PhoneNumberField
import com.lpms.app.ui.components.isValidTenDigitPhone
import com.lpms.app.ui.components.lpmsTonalTextFieldColors
import com.lpms.app.ui.profile.PaymentQrFullScreenDialog
import com.lpms.app.ui.profile.PaymentQrProfileSection
import com.lpms.app.ui.profile.PhotoEditorScreen
import com.lpms.app.ui.profile.PhotoPickerSheet
import com.lpms.app.ui.profile.ProfileViewModel
import com.lpms.app.util.BusinessCardExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    profileViewModel: ProfileViewModel,
    onNavigateBack: () -> Unit,
    onOpenBusinessCard: () -> Unit,
    isDrawerOpen: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val savedProfile by profileViewModel.profile.collectAsStateWithLifecycle()
    val paymentQr by profileViewModel.paymentQr.collectAsStateWithLifecycle()
    val fieldShape = RoundedCornerShape(16.dp)
    val textFieldColors = lpmsTonalTextFieldColors()

    var hydrated by rememberSaveable { mutableStateOf(false) }
    var fullName by rememberSaveable { mutableStateOf("") }
    var designation by rememberSaveable { mutableStateOf("") }
    var barCouncilNo by rememberSaveable { mutableStateOf("") }
    var mobile by rememberSaveable { mutableStateOf("") }
    var mobileCountryCode by rememberSaveable { mutableStateOf("+91") }
    var alternateMobile by rememberSaveable { mutableStateOf("") }
    var alternateMobileCountryCode by rememberSaveable { mutableStateOf("+91") }
    var email by rememberSaveable { mutableStateOf("") }
    var website by rememberSaveable { mutableStateOf("") }
    var officeAddress by rememberSaveable { mutableStateOf("") }
    var photoPath by rememberSaveable { mutableStateOf<String?>(null) }

    var nameError by rememberSaveable { mutableStateOf(false) }
    var mobileError by rememberSaveable { mutableStateOf(false) }
    var altMobileError by rememberSaveable { mutableStateOf(false) }

    var showPhotoSheet by remember { mutableStateOf(false) }
    var editorSourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var qrCropSourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraForQr by remember { mutableStateOf(false) }
    var showPaymentQrFullScreen by remember { mutableStateOf(false) }

    BackHandler(
        enabled = !isDrawerOpen && editorSourceBitmap == null && qrCropSourceBitmap == null,
        onBack = onNavigateBack,
    )

    LaunchedEffect(savedProfile) {
        val current = savedProfile
        if (!hydrated && current != null) {
            fullName = current.fullName
            designation = current.designation
            barCouncilNo = current.barCouncilNo
            mobile = extractTenDigitLocalNumber(current.mobile)
            mobileCountryCode = current.mobileCountryCode.ifBlank { "+91" }
            alternateMobile = extractTenDigitLocalNumber(current.alternateMobile)
            alternateMobileCountryCode = current.alternateMobileCountryCode.ifBlank { "+91" }
            email = current.email
            website = current.website
            officeAddress = current.officeAddress
            photoPath = current.photoPath
            hydrated = true
        }
    }

    val cameraDeniedMsg = stringResource(R.string.photo_camera_permission_denied)
    val savedMessage = stringResource(R.string.profile_saved_message)
    val qrSavedMessage = stringResource(R.string.payment_qr_saved_message)
    val qrRemovedMessage = stringResource(R.string.payment_qr_removed_message)

    fun persistPhotoImmediately(newPath: String?) {
        photoPath = newPath
        if (fullName.isNotBlank()) {
            profileViewModel.saveProfile(
                fullName = fullName,
                designation = designation,
                barCouncilNo = barCouncilNo,
                mobile = mobile,
                mobileCountryCode = mobileCountryCode,
                alternateMobile = alternateMobile,
                alternateMobileCountryCode = alternateMobileCountryCode,
                email = email,
                website = website,
                officeAddress = officeAddress,
                photoPath = newPath,
            )
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val bmp = withContext(Dispatchers.IO) {
                    BusinessCardExporter.decodeBitmapFromUri(context, uri)
                }
                if (bmp != null) {
                    editorSourceBitmap = bmp
                }
            }
        }
    }

    val qrGalleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val bmp = withContext(Dispatchers.IO) {
                    BusinessCardExporter.decodeBitmapFromUri(context, uri)
                }
                if (bmp != null) {
                    qrCropSourceBitmap = bmp
                }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val uri = pendingCameraUri
        val forQr = pendingCameraForQr
        if (success && uri != null) {
            coroutineScope.launch {
                val bmp = withContext(Dispatchers.IO) {
                    BusinessCardExporter.decodeBitmapFromUri(context, uri)
                }
                if (bmp != null) {
                    if (forQr) {
                        qrCropSourceBitmap = bmp
                    } else {
                        editorSourceBitmap = bmp
                    }
                }
            }
        }
    }

    fun launchCameraCapture(forQr: Boolean) {
        pendingCameraForQr = forQr
        runCatching {
            val dir = File(context.cacheDir, "camera_photos").apply { mkdirs() }
            val photoFile = File(dir, "capture_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                photoFile,
            )
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            launchCameraCapture(forQr = pendingCameraForQr)
        } else {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(cameraDeniedMsg)
            }
        }
    }

    fun requestCameraAndCapture(forQr: Boolean = false) {
        pendingCameraForQr = forQr
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            launchCameraCapture(forQr = forQr)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Full-screen square crop-only Photo Editor for Payment QR image upload
    val activeQrCropBitmap = qrCropSourceBitmap
    if (activeQrCropBitmap != null) {
        PhotoEditorScreen(
            sourceBitmap = activeQrCropBitmap,
            cropOnlySquare = true,
            titleRes = R.string.payment_qr_crop_title,
            onSaveBitmap = { rendered ->
                profileViewModel.saveUploadedQrBitmapSync(rendered)
            },
            onSaved = {
                qrCropSourceBitmap = null
                profileViewModel.onUploadedQrSaved(defaultPayeeName = fullName.trim())
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(qrSavedMessage)
                }
            },
            onCancel = {
                qrCropSourceBitmap = null
            },
            modifier = modifier,
        )
        return
    }

    // Full-screen Photo Editor when editing/cropping a captured or chosen profile photo
    val activeEditorBitmap = editorSourceBitmap
    if (activeEditorBitmap != null) {
        PhotoEditorScreen(
            sourceBitmap = activeEditorBitmap,
            onSaved = { savedPath ->
                editorSourceBitmap = null
                persistPhotoImmediately(savedPath)
            },
            onCancel = {
                editorSourceBitmap = null
            },
            modifier = modifier,
        )
        return
    }

    fun saveCurrentProfile(showConfirmation: Boolean): Boolean {
        val nameBad = fullName.isBlank()
        val mobileBad = !isValidTenDigitPhone(mobile, required = false)
        val altBad = !isValidTenDigitPhone(alternateMobile, required = false)
        nameError = nameBad
        mobileError = mobileBad
        altMobileError = altBad
        if (nameBad || mobileBad || altBad) return false

        profileViewModel.saveProfile(
            fullName = fullName,
            designation = designation,
            barCouncilNo = barCouncilNo,
            mobile = mobile,
            mobileCountryCode = mobileCountryCode,
            alternateMobile = alternateMobile,
            alternateMobileCountryCode = alternateMobileCountryCode,
            email = email,
            website = website,
            officeAddress = officeAddress,
            photoPath = photoPath,
        )
        if (showConfirmation) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(savedMessage)
            }
        }
        return true
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.nav_profile),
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
                    TextButton(
                        onClick = { saveCurrentProfile(showConfirmation = true) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("profile_top_save_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.action_save),
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                val photoImage = remember(photoPath) {
                    BusinessCardExporter.loadProfileBitmap(photoPath)?.asImageBitmap()
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(100.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { showPhotoSheet = true }
                            .testTag("profile_photo_picker"),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (photoImage != null) {
                            Image(
                                bitmap = photoImage,
                                contentDescription = stringResource(R.string.cd_profile_photo),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = stringResource(R.string.cd_profile_icon),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(46.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    FilledTonalButton(
                        onClick = { showPhotoSheet = true },
                        shape = PillShape,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("profile_change_photo_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddAPhoto,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (photoImage == null) {
                                stringResource(R.string.profile_photo_add)
                            } else {
                                stringResource(R.string.profile_photo_change)
                            },
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                TextField(
                    value = fullName,
                    onValueChange = {
                        fullName = it
                        if (nameError && it.isNotBlank()) nameError = false
                    },
                    label = { Text(stringResource(R.string.profile_name_label)) },
                    placeholder = { Text(stringResource(R.string.profile_name_hint)) },
                    isError = nameError,
                    supportingText = if (nameError) {
                        { Text(stringResource(R.string.profile_name_required)) }
                    } else {
                        null
                    },
                    singleLine = true,
                    shape = fieldShape,
                    colors = textFieldColors,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_name_input"),
                )

                TextField(
                    value = designation,
                    onValueChange = { designation = it },
                    label = { Text(stringResource(R.string.profile_designation_label)) },
                    placeholder = { Text(stringResource(R.string.profile_designation_hint)) },
                    singleLine = true,
                    shape = fieldShape,
                    colors = textFieldColors,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_designation_input"),
                )

                TextField(
                    value = barCouncilNo,
                    onValueChange = { barCouncilNo = it },
                    label = { Text(stringResource(R.string.profile_bar_no_label)) },
                    placeholder = { Text(stringResource(R.string.profile_bar_no_hint)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Badge,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    singleLine = true,
                    shape = fieldShape,
                    colors = textFieldColors,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_bar_no_input"),
                )

                PhoneNumberField(
                    label = stringResource(R.string.profile_mobile_label),
                    countryCode = mobileCountryCode,
                    onCountryCodeChange = { mobileCountryCode = it },
                    number = mobile,
                    onNumberChange = {
                        mobile = it
                        if (isValidTenDigitPhone(it, required = false)) mobileError = false
                    },
                    isError = mobileError,
                    testTagPrefix = "profile_mobile_input",
                )

                PhoneNumberField(
                    label = stringResource(R.string.profile_alt_mobile_label),
                    countryCode = alternateMobileCountryCode,
                    onCountryCodeChange = { alternateMobileCountryCode = it },
                    number = alternateMobile,
                    onNumberChange = {
                        alternateMobile = it
                        if (isValidTenDigitPhone(it, required = false)) altMobileError = false
                    },
                    isError = altMobileError,
                    testTagPrefix = "profile_alt_mobile_input",
                )

                TextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text(stringResource(R.string.profile_email_label)) },
                    singleLine = true,
                    shape = fieldShape,
                    colors = textFieldColors,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_email_input"),
                )

                TextField(
                    value = website,
                    onValueChange = { website = it },
                    label = { Text(stringResource(R.string.profile_website_label)) },
                    placeholder = { Text(stringResource(R.string.profile_website_hint)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    singleLine = true,
                    shape = fieldShape,
                    colors = textFieldColors,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_website_input"),
                )

                TextField(
                    value = officeAddress,
                    onValueChange = { officeAddress = it },
                    label = { Text(stringResource(R.string.profile_office_label)) },
                    minLines = 2,
                    maxLines = 4,
                    shape = fieldShape,
                    colors = textFieldColors,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_office_input"),
                )

                Spacer(modifier = Modifier.height(4.dp))

                PaymentQrProfileSection(
                    paymentQr = paymentQr,
                    defaultPayeeName = fullName.trim().ifBlank { savedProfile?.fullName.orEmpty() },
                    onChooseQrFromGallery = {
                        qrGalleryPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    onTakeQrPhoto = { requestCameraAndCapture(forQr = true) },
                    onGenerateFromUpi = { upiId, payeeName ->
                        profileViewModel.generatePaymentQrFromUpi(
                            upiId = upiId,
                            payeeName = payeeName,
                        ) { ok ->
                            if (ok) {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(qrSavedMessage)
                                }
                            }
                        }
                    },
                    onUpdateUpiDetails = { upiId, payeeName ->
                        profileViewModel.updatePaymentUpiDetails(upiId = upiId, payeeName = payeeName)
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(qrSavedMessage)
                        }
                    },
                    onShowUpiIdOnCardChange = profileViewModel::setShowUpiIdOnCard,
                    onCardQrModeChange = profileViewModel::setCardQrMode,
                    onOpenFullScreen = { showPaymentQrFullScreen = true },
                    onShareQr = {
                        BusinessCardExporter.sharePaymentQrPng(context, savedProfile, paymentQr)
                    },
                    onRemoveQr = {
                        profileViewModel.removePaymentQr()
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(qrRemovedMessage)
                        }
                    },
                )

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = { saveCurrentProfile(showConfirmation = true) },
                    shape = PillShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("profile_save_button"),
                ) {
                    Text(
                        text = stringResource(R.string.action_save),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                }

                FilledTonalButton(
                    onClick = {
                        if (fullName.isNotBlank() &&
                            isValidTenDigitPhone(mobile, required = false) &&
                            isValidTenDigitPhone(alternateMobile, required = false)
                        ) {
                            saveCurrentProfile(showConfirmation = false)
                        }
                        onOpenBusinessCard()
                    },
                    shape = PillShape,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("profile_customize_card_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.profile_open_business_card),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showPhotoSheet) {
        PhotoPickerSheet(
            hasExistingPhoto = photoPath != null,
            onTakePhoto = { requestCameraAndCapture(forQr = false) },
            onChooseFromGallery = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
            onEditPhoto = {
                val existingPath = photoPath
                if (existingPath != null) {
                    coroutineScope.launch {
                        val bmp = withContext(Dispatchers.IO) {
                            BusinessCardExporter.loadProfileBitmap(existingPath)
                        }
                        if (bmp != null) {
                            editorSourceBitmap = bmp
                        }
                    }
                }
            },
            onRemovePhoto = {
                persistPhotoImmediately(null)
            },
            onDismiss = { showPhotoSheet = false },
        )
    }

    if (showPaymentQrFullScreen && paymentQr.isConfigured) {
        PaymentQrFullScreenDialog(
            profile = savedProfile,
            paymentQr = paymentQr,
            onDismiss = { showPaymentQrFullScreen = false },
        )
    }
}
