package com.lpms.app.ui.cases

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.CardCornerShape
import com.example.ui.theme.PillShape
import com.lpms.app.data.CaseNotebookStatus
import com.lpms.app.data.DiaryDate
import com.lpms.app.data.FeeEntryKind
import com.lpms.app.data.FeeSummary
import com.lpms.app.data.HearingEntity
import com.lpms.app.data.LpmsDatabase
import com.lpms.app.data.OcrStage
import com.lpms.app.data.PaperbookBuilder
import com.lpms.app.ui.components.WhatsAppUpdateDialog
import com.lpms.app.ui.components.lpmsTonalTextFieldColors
import com.lpms.app.ui.diary.DiaryCalendarDialog
import com.lpms.app.ui.drafts.DraftViewModel
import com.lpms.app.ui.drafts.NewDraftSheet
import com.lpms.app.util.ContactActions
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaseDetailScreen(
    caseId: Long,
    caseViewModel: CaseViewModel,
    draftViewModel: DraftViewModel,
    onNavigateBack: () -> Unit,
    onOpenClientDetail: (Long) -> Unit,
    onOpenDiaryDate: (String) -> Unit,
    onOpenDraftsForCase: (Long) -> Unit,
    onOpenDraft: (Long) -> Unit,
    onOpenNotebook: (Long) -> Unit = {},
    isDrawerOpen: Boolean = false,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = !isDrawerOpen, onBack = onNavigateBack)

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val moduleColors = AppTheme.moduleColors
    val tealColors = moduleColors.caseFiles
    val draftColors = moduleColors.drafts
    val researchColors = moduleColors.research
    val clientColors = moduleColors.clients
    val activeStatus = moduleColors.statusActive
    val disposedStatus = moduleColors.statusDisposed
    val destructiveColors = moduleColors.destructive

    val detailFlow = remember(caseId) { caseViewModel.observeCaseDetail(caseId) }
    val detail by detailFlow.collectAsStateWithLifecycle(initialValue = null)
    val notebookStatusFlow = remember(caseId) { caseViewModel.observeCaseNotebookStatus(caseId) }
    val caseNotebookStatus by notebookStatusFlow.collectAsStateWithLifecycle(initialValue = CaseNotebookStatus())
    val isResearchSyncing by caseViewModel.isResearchSyncing.collectAsStateWithLifecycle()
    val allNotebooks by caseViewModel.allNotebooks.collectAsStateWithLifecycle()
    val clients by caseViewModel.allClients.collectAsStateWithLifecycle()
    val allCases by caseViewModel.allCaseItems.collectAsStateWithLifecycle()
    val datesWithCases by caseViewModel.datesWithCases.collectAsStateWithLifecycle()

    val openActionLabel = stringResource(R.string.send_research_open_action)

    LaunchedEffect(caseViewModel) {
        caseViewModel.documentEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(caseViewModel, openActionLabel) {
        caseViewModel.researchEvents.collect { event ->
            val targetNotebookId = event.openNotebookId
            val result = snackbarHostState.showSnackbar(
                message = event.message,
                actionLabel = if (targetNotebookId != null) openActionLabel else null,
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed && targetNotebookId != null) {
                onOpenNotebook(targetNotebookId)
            }
        }
    }

    val db = remember(context) { LpmsDatabase.getInstance(context) }
    val profile by remember(db) { db.profileDao().observeProfile() }
        .collectAsStateWithLifecycle(initialValue = null)
    val feeEntries by remember(db, caseId) { db.feeDao().observeForCase(caseId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val feeSummary = remember(feeEntries) {
        FeeSummary(
            agreedTotal = feeEntries.filter { it.kind == FeeEntryKind.AGREED_FEE }.sumOf { it.amountRupees },
            receivedTotal = feeEntries.filter { it.kind == FeeEntryKind.PAYMENT }.sumOf { it.amountRupees },
            expensesTotal = feeEntries.filter { it.kind == FeeEntryKind.EXPENSE }.sumOf { it.amountRupees },
        )
    }

    val taskCount by remember(db, caseId) { db.caseTaskDao().observeForCase(caseId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val openTasksCount = remember(taskCount) { taskCount.count { !it.done } }

    var showEditSheet by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showAddHearingDialog by remember { mutableStateOf(false) }
    var showNewDraftSheet by remember { mutableStateOf(false) }
    var showFeeLedgerDialog by remember { mutableStateOf(false) }
    var showWhatsAppDialog by remember { mutableStateOf(false) }
    var showTasksWitnessesDialog by remember { mutableStateOf(false) }
    var showCourtSlipDialog by remember { mutableStateOf(false) }
    var showExhibitPickerDialog by remember { mutableStateOf(false) }
    var exhibitTargetDoc by remember { mutableStateOf<com.lpms.app.data.CaseDocument?>(null) }
    var isBuildingPaperbook by remember { mutableStateOf(false) }

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 4 })

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = detail?.caseEntity?.caseNumber?.ifBlank {
                            stringResource(R.string.case_detail_title)
                        } ?: stringResource(R.string.case_detail_title),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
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
                                .testTag("case_detail_edit"),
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
                                .testTag("case_detail_delete"),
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
                    text = stringResource(R.string.case_empty_title),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@Scaffold
        }

        val c = current.caseEntity
        val client = current.client
        val nextHearing = current.nextHearing

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val tabTitles = listOf(
                stringResource(R.string.case_tab_overview) to null,
                stringResource(R.string.case_tab_history) to null,
                stringResource(R.string.case_tab_documents) to current.documents.size.takeIf { it > 0 },
                stringResource(R.string.case_tab_notes) to current.notes.size.takeIf { it > 0 },
            )

            ScrollableTabRow(
                selectedTabIndex = pagerState.currentPage,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = tealColors.content,
                edgePadding = 12.dp,
                indicator = { tabPositions ->
                    if (pagerState.currentPage < tabPositions.size) {
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[pagerState.currentPage]),
                            height = 3.dp,
                            color = tealColors.content,
                        )
                    }
                },
                divider = {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
                },
                modifier = Modifier.widthIn(max = 680.dp),
            ) {
                tabTitles.forEachIndexed { index, (label, badgeCount) ->
                    val selected = pagerState.currentPage == index
                    Tab(
                        selected = selected,
                        onClick = {
                            coroutineScope.launch { pagerState.animateScrollToPage(index) }
                        },
                        selectedContentColor = tealColors.content,
                        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("case_detail_tab_$index"),
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    maxLines = 1,
                                )
                                if (badgeCount != null) {
                                    Surface(
                                        shape = PillShape,
                                        color = if (selected) tealColors.container else MaterialTheme.colorScheme.surfaceVariant,
                                    ) {
                                        Text(
                                            text = badgeCount.toString(),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selected) tealColors.content else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                        )
                                    }
                                }
                            }
                        },
                    )
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
            ) { page ->
                when (page) {
                    0 -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                // Highlighted Next Hearing banner
                if (nextHearing != null) {
                    item(key = "next_hearing_highlight") {
                        Card(
                            onClick = { onOpenDiaryDate(nextHearing.date) },
                            shape = CardCornerShape,
                            colors = CardDefaults.cardColors(
                                containerColor = tealColors.container,
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("case_next_hearing_banner"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(tealColors.content),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.EventAvailable,
                                        contentDescription = null,
                                        tint = tealColors.onAccent,
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.case_next_hearing).uppercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = tealColors.content,
                                    )
                                    Text(
                                        text = DiaryDate.formatFullDate(nextHearing.date),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (nextHearing.purpose.isNotBlank()) {
                                        Text(
                                            text = nextHearing.purpose,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = stringResource(R.string.case_tap_to_open_diary),
                                    tint = tealColors.content,
                                )
                            }
                        }
                    }
                }

                // Case details card
                item(key = "case_details_card") {
                    Card(
                        shape = CardCornerShape,
                        colors = CardDefaults.cardColors(containerColor = moduleColors.tonalCardBg),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = c.caseNumber.ifBlank { "Untitled Case" },
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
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
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            if (c.displayParties.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = c.displayParties,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            Spacer(modifier = Modifier.height(14.dp))

                            CaseMetaRow(stringResource(R.string.case_court_label), c.court)
                            CaseMetaRow(stringResource(R.string.case_type_label), c.caseType)
                            CaseMetaRow(stringResource(R.string.case_our_side_label), c.ourSide)
                            CaseMetaRow(stringResource(R.string.case_stage_label), c.currentStage)
                            c.filingDate?.let {
                                CaseMetaRow(
                                    stringResource(R.string.case_filing_date_label),
                                    DiaryDate.formatFullDate(it),
                                )
                            }
                            if (c.isDisposed && c.disposalDate != null) {
                                CaseMetaRow(
                                    stringResource(R.string.case_disposal_date_label),
                                    DiaryDate.formatFullDate(c.disposalDate),
                                )
                            }
                            CaseMetaRow(stringResource(R.string.case_notes_label), c.notes)

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                FilledTonalButton(
                                    onClick = { showEditSheet = true },
                                    shape = PillShape,
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("case_detail_edit_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.action_edit))
                                }

                                if (!c.isDisposed) {
                                    FilledTonalButton(
                                        onClick = { caseViewModel.markCaseDisposed(c.id) },
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = destructiveColors.container,
                                            contentColor = destructiveColors.content,
                                        ),
                                        shape = PillShape,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("case_detail_mark_disposed"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Gavel,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.diary_mark_disposed))
                                    }
                                } else {
                                    Button(
                                        onClick = { caseViewModel.reopenCase(c.id) },
                                        shape = PillShape,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = tealColors.content,
                                            contentColor = tealColors.onAccent,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("case_detail_reopen"),
                                    ) {
                                        Text(stringResource(R.string.diary_reopen_case))
                                    }
                                }
                            }
                        }
                    }
                }

                // Client Section Card
                item(key = "case_client_card") {
                    Card(
                        onClick = {
                            if (client != null) {
                                onOpenClientDetail(client.id)
                            } else {
                                showEditSheet = true
                            }
                        },
                        shape = CardCornerShape,
                        colors = CardDefaults.cardColors(containerColor = moduleColors.tonalCardBg),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("case_detail_client_card"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(clientColors.container),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = clientColors.content,
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.case_client_section),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (client != null) {
                                    Text(
                                        text = client.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (client.fullPhone.isNotBlank()) {
                                        Text(
                                            text = client.fullPhone,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                } else {
                                    Text(
                                        text = stringResource(R.string.case_no_client_hint),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            val hasPrimaryPhone = !client?.phone.isNullOrBlank()
                            val clientPhone = if (hasPrimaryPhone) {
                                client?.phone.orEmpty()
                            } else {
                                client?.alternatePhone.orEmpty()
                            }
                            val clientDialCode = if (hasPrimaryPhone) {
                                client?.phoneCountryCode ?: "+91"
                            } else {
                                client?.alternatePhoneCountryCode ?: "+91"
                            }
                            if (clientPhone.isNotBlank()) {
                                IconButton(
                                    onClick = { ContactActions.dialPhone(context, clientPhone, clientDialCode) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("case_detail_call_client"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Call,
                                        contentDescription = stringResource(R.string.client_call),
                                        tint = clientColors.content,
                                    )
                                }
                            }
                        }
                    }
                    }

                    // Drafts (N) + New draft card
                    item(key = "case_drafts_card") {
                        Card(
                            onClick = { onOpenDraftsForCase(caseId) },
                            shape = CardCornerShape,
                            colors = CardDefaults.cardColors(containerColor = moduleColors.tonalCardBg),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("case_detail_drafts_card"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(draftColors.container),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.EditNote,
                                        contentDescription = null,
                                        tint = draftColors.content,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.case_detail_drafts_count, current.drafts.size),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = stringResource(R.string.case_detail_drafts_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                FilledTonalButton(
                                    onClick = { showNewDraftSheet = true },
                                    shape = PillShape,
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = draftColors.container,
                                        contentColor = draftColors.content,
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .heightIn(min = 40.dp)
                                        .testTag("case_detail_new_draft_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.drafts_new_button),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    )
                                }
                            }
                        }
                    }

                    // Case Research Notebook card
                    item(key = "case_research_notebook_card") {
                        Card(
                            shape = CardCornerShape,
                            colors = CardDefaults.cardColors(containerColor = moduleColors.tonalCardBg),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("case_detail_research_card"),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(researchColors.container),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoStories,
                                            contentDescription = null,
                                            tint = researchColors.content,
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.case_research_notebook_title),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        val subtitleText = if (caseNotebookStatus.isLinked) {
                                            val docs = caseNotebookStatus.documentSourceCount
                                            val notes = caseNotebookStatus.noteSourceCount
                                            when {
                                                docs == 1 && notes == 1 -> stringResource(R.string.case_research_counts_both_singular)
                                                docs == 1 -> stringResource(R.string.case_research_counts_doc_singular, notes)
                                                notes == 1 -> stringResource(R.string.case_research_counts_note_singular, docs)
                                                else -> stringResource(R.string.case_research_counts, docs, notes)
                                            }
                                        } else {
                                            stringResource(R.string.case_research_unlinked_hint)
                                        }
                                        Text(
                                            text = subtitleText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.testTag("case_research_counts_label"),
                                        )
                                    }
                                }

                                val activeOcr = caseNotebookStatus.activeOcrJob
                                val showProgress = isResearchSyncing ||
                                    caseNotebookStatus.processingCount > 0 ||
                                    activeOcr != null
                                if (showProgress) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        val progressMsg = when {
                                            isResearchSyncing -> stringResource(R.string.case_research_syncing)
                                            activeOcr != null && activeOcr.stage == OcrStage.RUNNING && activeOcr.totalPages > 0 ->
                                                stringResource(
                                                    R.string.case_research_ocr_progress,
                                                    activeOcr.currentPage.coerceAtLeast(1),
                                                    activeOcr.totalPages,
                                                )
                                            else -> stringResource(
                                                R.string.case_research_processing_status,
                                                caseNotebookStatus.processingCount.coerceAtLeast(1),
                                            )
                                        }
                                        Text(
                                            text = progressMsg,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = researchColors.content,
                                        )
                                        if (activeOcr != null && activeOcr.stage == OcrStage.RUNNING && activeOcr.totalPages > 0) {
                                            LinearProgressIndicator(
                                                progress = {
                                                    (activeOcr.currentPage.toFloat() / activeOcr.totalPages.toFloat()).coerceIn(0f, 1f)
                                                },
                                                color = researchColors.content,
                                                trackColor = researchColors.container,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        } else {
                                            LinearProgressIndicator(
                                                color = researchColors.content,
                                                trackColor = researchColors.container,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                    }
                                }

                                if (!caseNotebookStatus.isLinked) {
                                    Button(
                                        onClick = {
                                            caseViewModel.createCaseResearchNotebook(
                                                context = context,
                                                caseId = caseId,
                                                onOpenNotebook = onOpenNotebook,
                                            )
                                        },
                                        enabled = !isResearchSyncing,
                                        shape = PillShape,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = researchColors.content,
                                            contentColor = researchColors.onAccent,
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("case_create_research_notebook_button"),
                                    ) {
                                        if (isResearchSyncing) {
                                            CircularProgressIndicator(
                                                strokeWidth = 2.dp,
                                                color = researchColors.onAccent,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                        }
                                        Text(
                                            text = stringResource(R.string.case_research_create_button),
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        )
                                    }
                                } else {
                                    val linkedNotebookId = caseNotebookStatus.notebook?.id
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Button(
                                            onClick = {
                                                if (linkedNotebookId != null) {
                                                    onOpenNotebook(linkedNotebookId)
                                                }
                                            },
                                            shape = PillShape,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = researchColors.content,
                                                contentColor = researchColors.onAccent,
                                            ),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("case_open_research_notebook_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.OpenInNew,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = stringResource(R.string.case_research_open_button),
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }

                                        FilledTonalButton(
                                            onClick = {
                                                caseViewModel.syncCaseResearchNotebook(
                                                    context = context,
                                                    caseId = caseId,
                                                )
                                            },
                                            enabled = !isResearchSyncing,
                                            shape = PillShape,
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = researchColors.container,
                                                contentColor = researchColors.content,
                                            ),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("case_sync_research_notebook_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Sync,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = stringResource(R.string.case_research_sync_button),
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Case Tools: Fee Ledger, WhatsApp Update, Court Paperbook PDF
                    item(key = "case_tools_card") {
                        Card(
                            shape = CardCornerShape,
                            colors = CardDefaults.cardColors(containerColor = moduleColors.tonalCardBg),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("case_detail_tools_card"),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Practice Tools",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (feeSummary.agreedTotal > 0L || feeSummary.expensesTotal > 0L || feeSummary.receivedTotal > 0L) {
                                        Surface(
                                            shape = PillShape,
                                            color = if (feeSummary.balanceDue > 0L) {
                                                destructiveColors.container
                                            } else {
                                                activeStatus.container
                                            },
                                        ) {
                                            Text(
                                                text = if (feeSummary.balanceDue > 0L) {
                                                    "Due ₹${feeSummary.balanceDue}"
                                                } else {
                                                    "Fees Settled"
                                                },
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = if (feeSummary.balanceDue > 0L) {
                                                    destructiveColors.content
                                                } else {
                                                    activeStatus.content
                                                },
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    FilledTonalButton(
                                        onClick = { showFeeLedgerDialog = true },
                                        shape = PillShape,
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = tealColors.container,
                                            contentColor = tealColors.content,
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 46.dp)
                                            .testTag("case_detail_fee_ledger_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CurrencyRupee,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Fee Ledger",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }

                                    FilledTonalButton(
                                        onClick = {
                                            val hasPhone = !client?.phone.isNullOrBlank() || !client?.alternatePhone.isNullOrBlank()
                                            if (hasPhone) {
                                                showWhatsAppDialog = true
                                            } else {
                                                coroutineScope.launch {
                                                    snackbarHostState.showSnackbar("Add a client phone number to send WhatsApp updates.")
                                                }
                                            }
                                        },
                                        shape = PillShape,
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = activeStatus.container,
                                            contentColor = activeStatus.content,
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 46.dp)
                                            .testTag("case_detail_whatsapp_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Chat,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "WhatsApp",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    FilledTonalButton(
                                        onClick = { showTasksWitnessesDialog = true },
                                        shape = PillShape,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 42.dp)
                                            .testTag("case_detail_tasks_button"),
                                    ) {
                                        Text(
                                            text = if (openTasksCount > 0) "Tasks ($openTasksCount)" else "Tasks",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }

                                    FilledTonalButton(
                                        onClick = { showCourtSlipDialog = true },
                                        shape = PillShape,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 42.dp)
                                            .testTag("case_detail_court_slip_button"),
                                    ) {
                                        Text(
                                            text = "Court Slip",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }

                                    FilledTonalButton(
                                        onClick = {
                                            if (current.documents.isEmpty()) {
                                                coroutineScope.launch {
                                                    snackbarHostState.showSnackbar("Add a document first to tag it as an Exhibit.")
                                                }
                                            } else {
                                                showExhibitPickerDialog = true
                                            }
                                        },
                                        shape = PillShape,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 42.dp)
                                            .testTag("case_detail_exhibit_button"),
                                    ) {
                                        Text(
                                            text = "Exhibits",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        if (isBuildingPaperbook) return@Button
                                        isBuildingPaperbook = true
                                        coroutineScope.launch {
                                            val res = runCatching {
                                                val pinnedNotes = current.notes.filter { it.pinned }
                                                val pdfFile = PaperbookBuilder.buildPaperbookPdf(
                                                    context = context,
                                                    caseEntity = c,
                                                    documents = current.documents,
                                                    pinnedNotes = pinnedNotes,
                                                    profile = profile,
                                                )
                                                PaperbookBuilder.sharePaperbook(
                                                    context = context,
                                                    pdfFile = pdfFile,
                                                    title = c.caseNumber.ifBlank { c.displayParties },
                                                )
                                            }
                                            isBuildingPaperbook = false
                                            res.onFailure { err ->
                                                snackbarHostState.showSnackbar(
                                                    err.message ?: "Failed to build court paperbook PDF.",
                                                )
                                            }
                                        }
                                    },
                                    enabled = !isBuildingPaperbook,
                                    shape = PillShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = tealColors.content,
                                        contentColor = tealColors.onAccent,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 46.dp)
                                        .testTag("case_detail_paperbook_button"),
                                ) {
                                    if (isBuildingPaperbook) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            color = tealColors.onAccent,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Building Paperbook…")
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.MenuBook,
                                            contentDescription = null,
                                            modifier = Modifier.size(17.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Build Court Paperbook PDF",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    }

                    1 -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // Hearing History header + Add Hearing button
                        item(key = "hearing_history_header") {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "${stringResource(R.string.case_hearing_history)} (${current.hearings.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )

                                if (!c.isDisposed) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Button(
                                        onClick = { showAddHearingDialog = true },
                                        shape = PillShape,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = tealColors.content,
                                            contentColor = tealColors.onAccent,
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("case_add_hearing_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.case_add_hearing))
                                    }
                                }
                            }
                        }

                        if (current.hearings.isEmpty()) {
                            item(key = "no_hearings") {
                                Surface(
                                    shape = CardCornerShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = stringResource(R.string.case_no_hearings),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(18.dp),
                                    )
                                }
                            }
                        } else {
                            val hearingsList = current.hearings
                            items(
                                count = hearingsList.size,
                                key = { idx -> hearingsList[idx].id },
                            ) { index ->
                                HearingTimelineCard(
                                    hearing = hearingsList[index],
                                    isLast = index == hearingsList.lastIndex,
                                    onClick = { onOpenDiaryDate(hearingsList[index].date) },
                                )
                            }
                        }
                    }

                    2 -> DocumentsTab(
                        caseId = caseId,
                        documents = current.documents,
                        caseViewModel = caseViewModel,
                        caseNotebookStatus = caseNotebookStatus,
                        notebooks = allNotebooks,
                        onShowMessage = { msg ->
                            coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                        },
                    )

                    else -> NotesTab(
                        caseId = caseId,
                        notes = current.notes,
                        caseViewModel = caseViewModel,
                    )
                }
            }
        }
    }

    if (showEditSheet && detail != null) {
        val editingCase = detail!!.caseEntity
        AddEditCaseSheet(
            editingCase = editingCase,
            initialNextHearingDate = detail!!.editableNextHearingDate,
            clients = clients,
            datesWithCases = datesWithCases,
            accentColors = tealColors,
            onQuickCreateClient = caseViewModel::quickCreateClient,
            onSave = { clientId, caseNo, court, caseType, petitioner, respondent, ourSide, filingDate, nextHearingDate, stage, status, disposalDate, notes, syncNextHearing ->
                caseViewModel.saveCase(
                    id = editingCase.id,
                    clientId = clientId,
                    caseNumber = caseNo,
                    court = court,
                    caseType = caseType,
                    petitioner = petitioner,
                    respondent = respondent,
                    ourSide = ourSide,
                    filingDate = filingDate,
                    nextHearingDate = nextHearingDate,
                    currentStage = stage,
                    status = status,
                    disposalDate = disposalDate,
                    notes = notes,
                    syncNextHearingDate = syncNextHearing,
                )
            },
            onDismiss = { showEditSheet = false },
        )
    }

    if (showDeleteDialog) {
        val hasLinkedNotebook = caseNotebookStatus.isLinked
        var alsoDeleteNotebook by remember(caseId) { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            shape = CardCornerShape,
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.case_delete_title)) },
            text = {
                val baseMsg = stringResource(R.string.case_delete_all_hearings_message)
                val docCount = detail?.documents?.size ?: 0
                val noteCount = detail?.notes?.size ?: 0
                val draftCount = detail?.drafts?.size ?: 0
                val parts = buildList {
                    if (docCount > 0 || noteCount > 0) {
                        add(stringResource(R.string.case_delete_with_counts_prefix, docCount, noteCount))
                    }
                    add(baseMsg)
                    if (draftCount > 0) {
                        add(
                            if (draftCount == 1) {
                                stringResource(R.string.case_delete_drafts_kept_singular)
                            } else {
                                stringResource(R.string.case_delete_drafts_kept_plural, draftCount)
                            }
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(parts.joinToString("\n\n"))
                    if (hasLinkedNotebook) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { alsoDeleteNotebook = !alsoDeleteNotebook }
                                .padding(vertical = 4.dp)
                                .testTag("case_detail_delete_also_notebook_row"),
                        ) {
                            Checkbox(
                                checked = alsoDeleteNotebook,
                                onCheckedChange = { alsoDeleteNotebook = it },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = destructiveColors.content,
                                ),
                                modifier = Modifier.testTag("case_detail_delete_also_notebook_checkbox"),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.case_delete_also_notebook),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val deleteNb = hasLinkedNotebook && alsoDeleteNotebook
                        showDeleteDialog = false
                        caseViewModel.deleteCase(
                            caseId = caseId,
                            alsoDeleteNotebook = deleteNb,
                            onDeleted = onNavigateBack,
                        )
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = destructiveColors.content),
                    modifier = Modifier.testTag("confirm_delete_case"),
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

    if (showAddHearingDialog) {
        AddHearingDialog(
            datesWithCases = datesWithCases,
            onSave = { date, stage, proceedings, nextDate ->
                caseViewModel.addHearing(
                    caseId = caseId,
                    date = date,
                    stage = stage,
                    proceedings = proceedings,
                    nextDate = nextDate,
                )
                showAddHearingDialog = false
            },
            onDismiss = { showAddHearingDialog = false },
        )
    }

    if (showNewDraftSheet) {
        NewDraftSheet(
            cases = allCases,
            preselectedCaseId = caseId,
            onCreateDraft = { templateType, customTitle, selectedCaseId ->
                showNewDraftSheet = false
                coroutineScope.launch {
                    val newDraftId = draftViewModel.createDraftFromTemplate(
                        templateType = templateType,
                        customTitle = customTitle,
                        caseId = selectedCaseId,
                    )
                    onOpenDraft(newDraftId)
                }
            },
            onDismiss = { showNewDraftSheet = false },
        )
    }

    if (showFeeLedgerDialog && detail != null) {
        val currentDetail = detail!!
        FeeLedgerDialog(
            caseEntity = currentDetail.caseEntity,
            client = currentDetail.client,
            profile = profile,
            onDismiss = { showFeeLedgerDialog = false },
        )
    }

    if (showWhatsAppDialog && detail != null) {
        val currentDetail = detail!!
        val cl = currentDetail.client
        val hasPrimaryPhone = !cl?.phone.isNullOrBlank()
        val targetPhone = if (hasPrimaryPhone) cl?.phone.orEmpty() else cl?.alternatePhone.orEmpty()
        val dialCode = if (hasPrimaryPhone) cl?.phoneCountryCode ?: "+91" else cl?.alternatePhoneCountryCode ?: "+91"
        val hearingDateText = currentDetail.nextHearing?.date?.let { DiaryDate.formatFullDate(it) }
            ?: "TBD"
        WhatsAppUpdateDialog(
            clientName = cl?.name ?: currentDetail.caseEntity.petitioner.ifBlank { "Sir/Madam" },
            phone = targetPhone,
            countryCode = dialCode,
            caseNumber = currentDetail.caseEntity.caseNumber.ifBlank { currentDetail.caseEntity.displayParties },
            court = currentDetail.caseEntity.court,
            hearingDate = hearingDateText,
            stage = currentDetail.caseEntity.currentStage.ifBlank {
                currentDetail.nextHearing?.purpose.orEmpty()
            },
            amountDue = feeSummary.balanceDue.takeIf { it > 0L }?.toString().orEmpty(),
            advocateName = profile?.formattedAdvocateName.orEmpty(),
            onDismiss = { showWhatsAppDialog = false },
        )
    }

    if (showTasksWitnessesDialog && detail != null) {
        val currentDetail = detail!!
        CaseTasksWitnessesDialog(
            caseId = currentDetail.caseEntity.id,
            caseLabel = currentDetail.caseEntity.caseNumber.ifBlank { currentDetail.caseEntity.displayParties },
            onDismiss = { showTasksWitnessesDialog = false },
        )
    }

    if (showCourtSlipDialog && detail != null) {
        val currentDetail = detail!!
        CourtSlipDialog(
            caseEntity = currentDetail.caseEntity,
            hearingDateIso = currentDetail.nextHearing?.date,
            profile = profile,
            onDismiss = { showCourtSlipDialog = false },
        )
    }

    if (showExhibitPickerDialog && detail != null) {
        val docs = detail!!.documents
        AlertDialog(
            onDismissRequest = { showExhibitPickerDialog = false },
            shape = CardCornerShape,
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Select Document to Tag") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    docs.forEach { doc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showExhibitPickerDialog = false
                                    exhibitTargetDoc = doc
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(doc.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(
                                    if (doc.exhibitMark.isNotBlank()) "${doc.docType} · [${doc.exhibitMark}]" else doc.docType,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        HorizontalDivider()
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showExhibitPickerDialog = false }) {
                    Text(stringResource(R.string.diary_cancel))
                }
            },
        )
    }

    exhibitTargetDoc?.let { target ->
        val marks = detail?.documents?.map { it.exhibitMark }?.filter { it.isNotBlank() }.orEmpty()
        ExhibitTagDialog(
            document = target,
            existingMarks = marks,
            onDismiss = { exhibitTargetDoc = null },
        )
    }
}

@Composable
private fun CaseMetaRow(label: String, value: String) {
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
private fun HearingTimelineCard(
    hearing: HearingEntity,
    isLast: Boolean,
    onClick: () -> Unit,
) {
    val moduleColors = AppTheme.moduleColors
    val tealColors = moduleColors.caseFiles
    val disposedStatus = moduleColors.statusDisposed

    val isFiled = hearing.purpose.equals(com.lpms.app.data.HearingStage.FILED, ignoreCase = true)
    val isDisposed = hearing.purpose.equals(com.lpms.app.data.HearingStage.DISPOSED, ignoreCase = true)
    val dotColor = when {
        isDisposed -> disposedStatus.content
        isFiled -> tealColors.content
        else -> tealColors.content.copy(alpha = 0.85f)
    }

    Card(
        onClick = onClick,
        shape = CardCornerShape,
        colors = CardDefaults.cardColors(containerColor = moduleColors.tonalCardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hearing_history_item_${hearing.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(if (isFiled || isDisposed) 12.dp else 10.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                if (!isLast) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .height(28.dp)
                            .background(MaterialTheme.colorScheme.outline),
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = DiaryDate.formatFullDate(hearing.date),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isDisposed) disposedStatus.content else tealColors.content,
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.case_tap_to_open_diary),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                val stageText = hearing.purpose.ifBlank { stringResource(R.string.case_hearing_scheduled) }
                if (isFiled || isDisposed) {
                    Surface(
                        shape = PillShape,
                        color = if (isDisposed) disposedStatus.container else tealColors.container,
                    ) {
                        Text(
                            text = stageText,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isDisposed) disposedStatus.content else tealColors.content,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp),
                        )
                    }
                } else {
                    Text(
                        text = "${stringResource(R.string.case_hearing_stage_label)}: $stageText",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                if (hearing.proceedings.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = hearing.proceedings,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (!hearing.nextDate.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = PillShape,
                        color = tealColors.container,
                    ) {
                        Text(
                            text = "${stringResource(R.string.diary_col_next_date)}: ${DiaryDate.formatTableDate(hearing.nextDate)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = tealColors.content,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }
    }
}

private enum class HearingDialogDateTarget {
    HEARING_DATE,
    NEXT_DATE,
}

@Composable
private fun AddHearingDialog(
    datesWithCases: Set<String>,
    onSave: (date: String, stage: String, proceedings: String, nextDate: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val tealColors = AppTheme.moduleColors.caseFiles
    var hearingDate by remember { mutableStateOf(DiaryDate.today()) }
    var stage by remember { mutableStateOf("") }
    var proceedings by remember { mutableStateOf("") }
    var nextDate by remember { mutableStateOf<String?>(null) }
    var activePicker by remember { mutableStateOf<HearingDialogDateTarget?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = CardCornerShape,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(stringResource(R.string.case_add_hearing)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val fieldColors = lpmsTonalTextFieldColors(accentColor = tealColors.content)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { activePicker = HearingDialogDateTarget.HEARING_DATE },
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Event,
                            contentDescription = null,
                            tint = tealColors.content,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.case_hearing_date_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = DiaryDate.formatFullDate(hearingDate),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = tealColors.content,
                            )
                        }
                    }
                }

                TextField(
                    value = stage,
                    onValueChange = { stage = it },
                    label = { Text(stringResource(R.string.case_hearing_stage_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )

                TextField(
                    value = proceedings,
                    onValueChange = { proceedings = it },
                    label = { Text(stringResource(R.string.case_hearing_proceedings_label)) },
                    minLines = 2,
                    maxLines = 4,
                    trailingIcon = {
                        com.lpms.app.ui.components.VoiceDictationButton(
                            onTextRecognized = { spoken ->
                                proceedings = if (proceedings.isBlank()) spoken else "${proceedings.trimEnd()} $spoken"
                            },
                            prompt = "Dictate hearing proceedings…",
                            tint = tealColors.content,
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { activePicker = HearingDialogDateTarget.NEXT_DATE },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Event,
                            contentDescription = null,
                            tint = tealColors.content,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.diary_col_next_date),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = nextDate?.let { DiaryDate.formatFullDate(it) }
                                    ?: stringResource(R.string.action_select_date),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (nextDate != null) {
                                    tealColors.content
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                        if (nextDate != null) {
                            IconButton(onClick = { nextDate = null }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.diary_clear_date),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(hearingDate, stage, proceedings, nextDate) },
                shape = PillShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = tealColors.content,
                    contentColor = tealColors.onAccent,
                ),
                modifier = Modifier.testTag("add_hearing_save"),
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

    activePicker?.let { target ->
        val selected = if (target == HearingDialogDateTarget.HEARING_DATE) hearingDate else nextDate
        DiaryCalendarDialog(
            title = stringResource(
                if (target == HearingDialogDateTarget.HEARING_DATE) {
                    R.string.case_hearing_date_label
                } else {
                    R.string.diary_select_next_date
                }
            ),
            selectedDate = selected,
            initialMonthDate = selected ?: DiaryDate.addDays(hearingDate, 1),
            datesWithCases = datesWithCases,
            showTodayShortcut = target == HearingDialogDateTarget.HEARING_DATE,
            showClearAction = target == HearingDialogDateTarget.NEXT_DATE && nextDate != null,
            accentColors = tealColors,
            onDateSelected = { picked ->
                if (target == HearingDialogDateTarget.HEARING_DATE) {
                    hearingDate = picked
                } else {
                    nextDate = picked
                }
                activePicker = null
            },
            onClearDate = {
                nextDate = null
                activePicker = null
            },
            onDismiss = { activePicker = null },
        )
    }
}
