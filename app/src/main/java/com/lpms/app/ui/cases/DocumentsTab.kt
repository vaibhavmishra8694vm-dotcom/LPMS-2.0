package com.lpms.app.ui.cases

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.CardCornerShape
import com.example.ui.theme.PillShape
import com.lpms.app.data.CaseDocument
import com.lpms.app.data.CaseDocumentType
import com.lpms.app.data.CaseNotebookStatus
import com.lpms.app.data.DocumentFileStore
import com.lpms.app.data.Notebook
import com.lpms.app.ui.components.lpmsTonalTextFieldColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private sealed interface PendingImageImport {
    data class CameraPhoto(val file: File) : PendingImageImport
    data class GalleryImages(val uris: List<Uri>) : PendingImageImport
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DocumentsTab(
    caseId: Long,
    documents: List<CaseDocument>,
    caseViewModel: CaseViewModel,
    caseNotebookStatus: CaseNotebookStatus,
    notebooks: List<Notebook>,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val moduleColors = AppTheme.moduleColors
    val tealColors = moduleColors.caseFiles
    val researchColors = moduleColors.research
    val destructiveColors = moduleColors.destructive
    val isBusy by caseViewModel.isDocumentBusy.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedTypeFilter by remember { mutableStateOf(FILTER_ALL) }
    var isSearchFocused by remember { mutableStateOf(false) }

    var showAddSheet by remember { mutableStateOf(false) }
    var showScanScreen by remember { mutableStateOf(false) }
    var pendingCameraPath by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var pendingImageImport by remember { mutableStateOf<PendingImageImport?>(null) }

    var viewerDocument by remember { mutableStateOf<CaseDocument?>(null) }
    var renamingDocument by remember { mutableStateOf<CaseDocument?>(null) }
    var changingTypeDocument by remember { mutableStateOf<CaseDocument?>(null) }
    var editingNoteDocument by remember { mutableStateOf<CaseDocument?>(null) }
    var deletingDocument by remember { mutableStateOf<CaseDocument?>(null) }
    var sendingToResearchDocument by remember { mutableStateOf<CaseDocument?>(null) }
    var newNotebookForDocument by remember { mutableStateOf<CaseDocument?>(null) }

    val cameraDeniedMsg = stringResource(R.string.photo_camera_permission_denied)
    val noViewerMsg = stringResource(R.string.case_doc_no_viewer)
    val fileMissingMsg = stringResource(R.string.case_doc_file_missing)

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val file = pendingCameraPath?.let(::File)
        pendingCameraPath = null
        if (success && file != null && file.exists() && file.length() > 0L) {
            pendingImageImport = PendingImageImport.CameraPhoto(file)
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
            onShowMessage("Camera is unavailable on this device.")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            onShowMessage(cameraDeniedMsg)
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
        if (uris.isNotEmpty()) {
            pendingImageImport = PendingImageImport.GalleryImages(uris)
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            caseViewModel.addDocumentFromUri(
                context = context,
                caseId = caseId,
                uri = uri,
            )
        }
    }

    val filteredDocuments = remember(documents, searchQuery, selectedTypeFilter) {
        val q = searchQuery.trim().lowercase()
        documents.filter { doc ->
            val matchesType = selectedTypeFilter == FILTER_ALL || doc.docType == selectedTypeFilter
            val matchesSearch = q.isEmpty() ||
                doc.title.lowercase().contains(q) ||
                doc.docType.lowercase().contains(q) ||
                (doc.note?.lowercase()?.contains(q) == true)
            matchesType && matchesSearch
        }
    }

    fun openDocument(doc: CaseDocument) {
        if (!File(doc.filePath).exists()) {
            onShowMessage(fileMissingMsg)
            return
        }
        if (doc.mimeType.startsWith("image/")) {
            viewerDocument = doc
        } else {
            val opened = DocumentFileStore.openDocumentExternally(context, doc)
            if (!opened) {
                onShowMessage(noViewerMsg)
            }
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = { showAddSheet = true },
                shape = PillShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = tealColors.content,
                    contentColor = tealColors.onAccent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("case_add_document_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.case_doc_add_button),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }

            if (isBusy) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = tealColors.content,
                    trackColor = tealColors.container,
                )
            }

            if (documents.isNotEmpty()) {
                Surface(
                    shape = PillShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 14.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = if (isSearchFocused) tealColors.content else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.case_doc_search_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(tealColors.content),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { isSearchFocused = it.isFocused }
                                    .testTag("case_doc_search_field"),
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_clear_search),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val presentTypes = documents.map { it.docType }.distinct()
                    val filterOptions = listOf(FILTER_ALL) + CaseDocumentType.all.filter { it in presentTypes }
                    filterOptions.forEach { option ->
                        val selected = selectedTypeFilter == option
                        val label = if (option == FILTER_ALL) {
                            stringResource(R.string.filter_all)
                        } else {
                            option
                        }
                        FilterChip(
                            selected = selected,
                            onClick = { selectedTypeFilter = option },
                            label = {
                                Text(
                                    text = label,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                )
                            },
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
            }
        }

        if (filteredDocuments.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(tealColors.container),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = tealColors.content,
                        modifier = Modifier.size(32.dp),
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(
                        if (documents.isEmpty()) R.string.case_doc_empty_message else R.string.case_doc_no_match
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(items = filteredDocuments, key = { it.id }) { doc ->
                    DocumentRow(
                        document = doc,
                        onOpen = { openDocument(doc) },
                        onRename = { renamingDocument = doc },
                        onChangeType = { changingTypeDocument = doc },
                        onEditNote = { editingNoteDocument = doc },
                        onSendToResearch = { sendingToResearchDocument = doc },
                        onShare = {
                            if (!DocumentFileStore.shareDocument(context, doc)) {
                                onShowMessage(fileMissingMsg)
                            }
                        },
                        onDelete = { deletingDocument = doc },
                    )
                }
            }
        }
    }

    if (showAddSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.case_doc_add_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )

                AddDocOptionRow(
                    icon = Icons.Rounded.CameraAlt,
                    title = stringResource(R.string.case_doc_take_photo),
                    subtitle = stringResource(R.string.case_doc_take_photo_desc),
                    onClick = {
                        showAddSheet = false
                        requestCameraAndCapture()
                    },
                    testTag = "add_doc_take_photo",
                )
                AddDocOptionRow(
                    icon = Icons.Rounded.PhotoLibrary,
                    title = stringResource(R.string.case_doc_choose_gallery),
                    subtitle = stringResource(R.string.case_doc_choose_gallery_desc),
                    onClick = {
                        showAddSheet = false
                        galleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    testTag = "add_doc_choose_gallery",
                )
                AddDocOptionRow(
                    icon = Icons.Rounded.Description,
                    title = stringResource(R.string.case_doc_pick_file),
                    subtitle = stringResource(R.string.case_doc_pick_file_desc),
                    onClick = {
                        showAddSheet = false
                        filePickerLauncher.launch(arrayOf("application/pdf", "image/*", "*/*"))
                    },
                    testTag = "add_doc_pick_file",
                )
                AddDocOptionRow(
                    icon = Icons.Rounded.DocumentScanner,
                    title = stringResource(R.string.case_doc_scan_pdf),
                    subtitle = stringResource(R.string.case_doc_scan_pdf_desc),
                    onClick = {
                        showAddSheet = false
                        showScanScreen = true
                    },
                    testTag = "add_doc_scan_pdf",
                )
            }
        }
    }

    pendingImageImport?.let { pending ->
        val defaultTitle = remember(pending) {
            "Photo ${SimpleDateFormat("dd MMM HHmm", Locale.getDefault()).format(Date())}"
        }
        var titleText by remember(pending) { mutableStateOf(defaultTitle) }
        var selectedDocType by remember(pending) { mutableStateOf(CaseDocumentType.EVIDENCE) }

        AlertDialog(
            onDismissRequest = {
                if (pending is PendingImageImport.CameraPhoto) {
                    pending.file.delete()
                }
                pendingImageImport = null
            },
            shape = CardCornerShape,
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.case_doc_details_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextField(
                        value = titleText,
                        onValueChange = { titleText = it },
                        label = { Text(stringResource(R.string.case_doc_title_label)) },
                        placeholder = { Text(stringResource(R.string.case_doc_title_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = lpmsTonalTextFieldColors(accentColor = tealColors.content),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(R.string.case_doc_type_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CaseDocumentType.all.forEach { docType ->
                            val selected = selectedDocType == docType
                            FilterChip(
                                selected = selected,
                                onClick = { selectedDocType = docType },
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
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalTitle = titleText.trim().ifBlank { defaultTitle }
                        when (pending) {
                            is PendingImageImport.CameraPhoto -> {
                                caseViewModel.addCameraPhotoDocument(
                                    context = context,
                                    caseId = caseId,
                                    photoFile = pending.file,
                                    title = finalTitle,
                                    docType = selectedDocType,
                                )
                            }
                            is PendingImageImport.GalleryImages -> {
                                caseViewModel.addDocumentsFromUris(
                                    context = context,
                                    caseId = caseId,
                                    uris = pending.uris,
                                    baseTitle = finalTitle,
                                    docType = selectedDocType,
                                )
                            }
                        }
                        pendingImageImport = null
                    },
                    shape = PillShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tealColors.content,
                        contentColor = tealColors.onAccent,
                    ),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        if (pending is PendingImageImport.CameraPhoto) {
                            pending.file.delete()
                        }
                        pendingImageImport = null
                    },
                ) {
                    Text(stringResource(R.string.diary_cancel))
                }
            },
        )
    }

    if (showScanScreen) {
        ScanToPdfScreen(
            caseId = caseId,
            isBusy = isBusy,
            onCreatePdf = { imageFiles, title, docType, onFinished ->
                caseViewModel.createScannedPdfDocument(
                    context = context,
                    caseId = caseId,
                    imageFiles = imageFiles,
                    title = title,
                    docType = docType,
                    onFinished = onFinished,
                )
            },
            onDismiss = { showScanScreen = false },
        )
    }

    viewerDocument?.let { doc ->
        FullScreenImageViewerDialog(
            document = doc,
            onDismiss = { viewerDocument = null },
        )
    }

    renamingDocument?.let { doc ->
        var draftTitle by remember(doc.id) { mutableStateOf(doc.title) }
        AlertDialog(
            onDismissRequest = { renamingDocument = null },
            shape = CardCornerShape,
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.case_doc_rename_title)) },
            text = {
                TextField(
                    value = draftTitle,
                    onValueChange = { draftTitle = it },
                    label = { Text(stringResource(R.string.case_doc_title_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = lpmsTonalTextFieldColors(accentColor = tealColors.content),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (draftTitle.isNotBlank()) {
                            caseViewModel.renameDocument(doc, draftTitle)
                        }
                        renamingDocument = null
                    },
                    shape = PillShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tealColors.content,
                        contentColor = tealColors.onAccent,
                    ),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingDocument = null }) {
                    Text(stringResource(R.string.diary_cancel))
                }
            },
        )
    }

    changingTypeDocument?.let { doc ->
        AlertDialog(
            onDismissRequest = { changingTypeDocument = null },
            shape = CardCornerShape,
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.case_doc_change_type_title)) },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(CaseDocumentType.all) { docType ->
                        val isSelected = docType == doc.docType
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    caseViewModel.updateDocumentType(doc, docType)
                                    changingTypeDocument = null
                                }
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = {
                                    caseViewModel.updateDocumentType(doc, docType)
                                    changingTypeDocument = null
                                },
                                colors = RadioButtonDefaults.colors(selectedColor = tealColors.content),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = docType,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { changingTypeDocument = null }) {
                    Text(stringResource(R.string.diary_cancel))
                }
            },
        )
    }

    editingNoteDocument?.let { doc ->
        var draftNote by remember(doc.id) { mutableStateOf(doc.note.orEmpty()) }
        AlertDialog(
            onDismissRequest = { editingNoteDocument = null },
            shape = CardCornerShape,
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.case_doc_note_title)) },
            text = {
                TextField(
                    value = draftNote,
                    onValueChange = { draftNote = it },
                    placeholder = { Text(stringResource(R.string.case_doc_note_hint)) },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(16.dp),
                    colors = lpmsTonalTextFieldColors(accentColor = tealColors.content),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        caseViewModel.updateDocumentNote(doc, draftNote)
                        editingNoteDocument = null
                    },
                    shape = PillShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tealColors.content,
                        contentColor = tealColors.onAccent,
                    ),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { editingNoteDocument = null }) {
                    Text(stringResource(R.string.diary_cancel))
                }
            },
        )
    }

    deletingDocument?.let { doc ->
        AlertDialog(
            onDismissRequest = { deletingDocument = null },
            shape = CardCornerShape,
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.case_doc_delete_title)) },
            text = { Text(stringResource(R.string.case_doc_delete_message, doc.title)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        caseViewModel.deleteDocument(doc)
                        deletingDocument = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = destructiveColors.content),
                ) {
                    Text(stringResource(R.string.action_delete), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingDocument = null }) {
                    Text(stringResource(R.string.diary_cancel))
                }
            },
        )
    }

    sendingToResearchDocument?.let { doc ->
        val linkedNotebook = caseNotebookStatus.notebook
        val otherNotebooks = remember(notebooks, linkedNotebook?.id) {
            notebooks.filter { it.id != linkedNotebook?.id }
        }
        ModalBottomSheet(
            onDismissRequest = { sendingToResearchDocument = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "send_research_header") {
                    Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
                        Text(
                            text = stringResource(R.string.send_research_sheet_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${doc.title} (${doc.docType})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                item(key = "send_research_case_notebook") {
                    Surface(
                        shape = CardCornerShape,
                        color = researchColors.container.copy(alpha = 0.65f),
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CardCornerShape)
                            .clickable {
                                sendingToResearchDocument = null
                                caseViewModel.sendDocumentToResearch(
                                    context = context,
                                    document = doc,
                                    createForCaseId = caseId,
                                )
                            }
                            .testTag("send_research_this_case_notebook"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(researchColors.container),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoStories,
                                    contentDescription = null,
                                    tint = researchColors.content,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.send_research_this_case_notebook),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = linkedNotebook?.title
                                        ?: stringResource(R.string.send_research_this_case_create_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                item(key = "send_research_new_notebook") {
                    Surface(
                        shape = CardCornerShape,
                        color = moduleColors.tonalCardBg,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CardCornerShape)
                            .clickable {
                                sendingToResearchDocument = null
                                newNotebookForDocument = doc
                            }
                            .testTag("send_research_new_notebook"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(tealColors.container),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CreateNewFolder,
                                    contentDescription = null,
                                    tint = tealColors.content,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.send_research_new_notebook),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.send_research_new_notebook_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                if (otherNotebooks.isNotEmpty()) {
                    item(key = "send_research_existing_header") {
                        Text(
                            text = stringResource(R.string.send_research_existing_header),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, top = 6.dp),
                        )
                    }
                    items(items = otherNotebooks, key = { "nb_${it.id}" }) { notebook ->
                        Surface(
                            shape = CardCornerShape,
                            color = moduleColors.tonalCardBg,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CardCornerShape)
                                .clickable {
                                    sendingToResearchDocument = null
                                    caseViewModel.sendDocumentToResearch(
                                        context = context,
                                        document = doc,
                                        targetNotebookId = notebook.id,
                                    )
                                }
                                .testTag("send_research_existing_notebook_${notebook.id}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = notebook.emoji,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = notebook.title,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    newNotebookForDocument?.let { doc ->
        var newTitle by remember(doc.id) { mutableStateOf(doc.title) }
        AlertDialog(
            onDismissRequest = { newNotebookForDocument = null },
            shape = CardCornerShape,
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.research_new_notebook_title)) },
            text = {
                TextField(
                    value = newTitle,
                    onValueChange = { newTitle = it },
                    label = { Text(stringResource(R.string.research_notebook_title_hint)) },
                    placeholder = { Text(stringResource(R.string.research_notebook_title_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = lpmsTonalTextFieldColors(accentColor = researchColors.content),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("send_research_new_notebook_title_input"),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = newTitle.trim().ifBlank { doc.title }
                        newNotebookForDocument = null
                        caseViewModel.sendDocumentToResearch(
                            context = context,
                            document = doc,
                            newNotebookTitle = trimmed,
                        )
                    },
                    shape = PillShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = researchColors.content,
                        contentColor = researchColors.onAccent,
                    ),
                    modifier = Modifier.testTag("send_research_create_notebook_confirm"),
                ) {
                    Text(stringResource(R.string.research_action_create))
                }
            },
            dismissButton = {
                TextButton(onClick = { newNotebookForDocument = null }) {
                    Text(stringResource(R.string.diary_cancel))
                }
            },
        )
    }
}

@Composable
private fun AddDocOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
) {
    val moduleColors = AppTheme.moduleColors
    val tealColors = moduleColors.caseFiles
    Surface(
        shape = CardCornerShape,
        color = moduleColors.tonalCardBg,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardCornerShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(tealColors.container),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tealColors.content,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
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
private fun FullScreenImageViewerDialog(
    document: CaseDocument,
    onDismiss: () -> Unit,
) {
    val bitmap by produceState<android.graphics.Bitmap?>(initialValue = null, key1 = document.filePath) {
        value = withContext(Dispatchers.IO) {
            DocumentFileStore.decodeOrientedSampledBitmap(document.filePath, maxDimension = 2048)
        }
    }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
        ),
    ) {
        BackHandler(onBack = onDismiss)

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Black,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = document.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_close_viewer),
                                tint = Color.White,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Black.copy(alpha = 0.72f),
                        titleContentColor = Color.White,
                        navigationIconContentColor = Color.White,
                    ),
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scale * zoom).coerceIn(1f, 5f)
                            scale = newScale
                            offset = if (newScale <= 1.01f) {
                                Offset.Zero
                            } else {
                                offset + pan
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > 1.1f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.5f
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                val bmp = bitmap
                if (bmp == null) {
                    CircularProgressIndicator(color = Color.White)
                } else {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = document.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                            },
                    )
                }
            }
        }
    }
}
