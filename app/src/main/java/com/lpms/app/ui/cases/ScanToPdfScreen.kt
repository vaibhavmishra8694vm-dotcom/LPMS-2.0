package com.lpms.app.ui.cases

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.CardCornerShape
import com.example.ui.theme.PillShape
import com.lpms.app.data.CaseDocumentType
import com.lpms.app.data.DocumentFileStore
import com.lpms.app.ui.components.lpmsTonalTextFieldColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanToPdfScreen(
    caseId: Long,
    isBusy: Boolean,
    onCreatePdf: (imageFiles: List<File>, title: String, docType: String, onFinished: (Boolean) -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val moduleColors = AppTheme.moduleColors
    val tealColors = moduleColors.caseFiles

    val defaultScanTitle = remember {
        "Scan ${SimpleDateFormat("dd MMM HHmm", Locale.getDefault()).format(Date())}"
    }
    var docTitle by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(defaultScanTitle) }
    var selectedType by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(CaseDocumentType.PETITION) }
    val scannedPages = remember { mutableStateListOf<File>() }
    var pendingCameraPath by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }

    val cameraDeniedMsg = stringResource(R.string.photo_camera_permission_denied)
    val tooLargeMsg = stringResource(R.string.case_doc_too_large_error)

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val file = pendingCameraPath?.let(::File)
        pendingCameraPath = null
        if (success && file != null && file.exists() && file.length() > 0L) {
            scannedPages.add(file)
        } else {
            file?.delete()
        }
    }

    fun launchCameraCapture() {
        var createdFile: File? = null
        runCatching {
            val (file, uri) = DocumentFileStore.createTempCameraPhotoUri(context)
            createdFile = file
            pendingCameraPath = file.absolutePath
            takePictureLauncher.launch(uri)
        }.onFailure {
            createdFile?.delete()
            pendingCameraPath = null
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Camera is unavailable on this device.")
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            coroutineScope.launch { snackbarHostState.showSnackbar(cameraDeniedMsg) }
        }
    }

    fun requestCameraAndCapture() {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            launchCameraCapture()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            var hitTooLarge = false
            val imported = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    try {
                        DocumentFileStore.copyUriToScanTemp(context, uri)
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: DocumentFileStore.FileTooLargeException) {
                        hitTooLarge = true
                        null
                    } catch (_: Throwable) {
                        null
                    }
                }
            }
            scannedPages.addAll(imported)
            if (hitTooLarge) {
                snackbarHostState.showSnackbar(tooLargeMsg)
            }
        }
    }

    fun closeAndCleanup() {
        if (isBusy) return
        pendingCameraPath?.let { File(it).delete() }
        pendingCameraPath = null
        scannedPages.forEach { it.delete() }
        scannedPages.clear()
        onDismiss()
    }

    Dialog(
        onDismissRequest = ::closeAndCleanup,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
        ),
    ) {
        BackHandler(enabled = !isBusy, onBack = ::closeAndCleanup)

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.case_doc_scan_title),
                            style = MaterialTheme.typography.titleLarge,
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = ::closeAndCleanup,
                            enabled = !isBusy,
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_navigate_back),
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                )
            },
            bottomBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding(),
                    ) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        Button(
                            onClick = {
                                onCreatePdf(
                                    scannedPages.toList(),
                                    docTitle,
                                    selectedType,
                                ) { success ->
                                    if (success) {
                                        scannedPages.clear()
                                        onDismiss()
                                    }
                                }
                            },
                            enabled = scannedPages.isNotEmpty() && !isBusy,
                            shape = PillShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = tealColors.content,
                                contentColor = tealColors.onAccent,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                                .heightIn(min = 50.dp)
                                .testTag("scan_create_pdf_button"),
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = tealColors.onAccent,
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(stringResource(R.string.case_doc_scan_creating))
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.PictureAsPdf,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.case_doc_scan_create_pdf, scannedPages.size))
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TextField(
                        value = docTitle,
                        onValueChange = { docTitle = it },
                        label = { Text(stringResource(R.string.case_doc_title_label)) },
                        placeholder = { Text(stringResource(R.string.case_doc_title_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = lpmsTonalTextFieldColors(accentColor = tealColors.content),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CaseDocumentType.all.forEach { docType ->
                            val selected = selectedType == docType
                            FilterChip(
                                selected = selected,
                                onClick = { selectedType = docType },
                                label = { Text(docType) },
                                shape = PillShape,
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    selectedContainerColor = tealColors.container,
                                    selectedLabelColor = tealColors.content,
                                ),
                                border = null,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledTonalButton(
                            onClick = ::requestCameraAndCapture,
                            enabled = !isBusy,
                            shape = PillShape,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = tealColors.container,
                                contentColor = tealColors.content,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("scan_add_camera_button"),
                        ) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.case_doc_scan_add_camera))
                        }

                        FilledTonalButton(
                            onClick = {
                                galleryLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isBusy,
                            shape = PillShape,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("scan_add_gallery_button"),
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.case_doc_scan_add_gallery))
                        }
                    }
                }

                if (scannedPages.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 32.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(tealColors.container),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DocumentScanner,
                                contentDescription = null,
                                tint = tealColors.content,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.case_doc_scan_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(
                            count = scannedPages.size,
                            key = { idx -> scannedPages[idx].absolutePath },
                        ) { index ->
                            val pageFile = scannedPages[index]
                            ScanPageItemRow(
                                file = pageFile,
                                pageNumber = index + 1,
                                canMoveUp = index > 0 && !isBusy,
                                canMoveDown = index < scannedPages.lastIndex && !isBusy,
                                onMoveUp = {
                                    if (index > 0) {
                                        val item = scannedPages.removeAt(index)
                                        scannedPages.add(index - 1, item)
                                    }
                                },
                                onMoveDown = {
                                    if (index < scannedPages.lastIndex) {
                                        val item = scannedPages.removeAt(index)
                                        scannedPages.add(index + 1, item)
                                    }
                                },
                                onRemove = {
                                    if (!isBusy) {
                                        scannedPages.removeAt(index).delete()
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScanPageItemRow(
    file: File,
    pageNumber: Int,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    val moduleColors = AppTheme.moduleColors
    val tealColors = moduleColors.caseFiles
    val bitmap by produceState<android.graphics.Bitmap?>(initialValue = null, key1 = file.absolutePath) {
        value = withContext(Dispatchers.IO) {
            DocumentFileStore.decodeOrientedSampledBitmap(file.absolutePath, maxDimension = 320)
        }
    }

    Surface(
        shape = CardCornerShape,
        color = moduleColors.tonalCardBg,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                val bmp = bitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = stringResource(R.string.sources_page_label, pageNumber),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.sources_page_label, pageNumber),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = DocumentFileStore.formatFileSize(file.length()),
                    style = MaterialTheme.typography.bodySmall,
                    color = tealColors.content,
                )
            }

            IconButton(
                onClick = onMoveUp,
                enabled = canMoveUp,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowUpward,
                    contentDescription = stringResource(R.string.cd_move_page_up),
                )
            }
            IconButton(
                onClick = onMoveDown,
                enabled = canMoveDown,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowDownward,
                    contentDescription = stringResource(R.string.cd_move_page_down),
                )
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_remove_scan_page),
                    tint = moduleColors.destructive.content,
                )
            }
        }
    }
}
