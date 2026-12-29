package com.lpms.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lpms.app.navigation.MainTab
import com.lpms.app.navigation.Screen
import com.lpms.app.ui.cases.CaseDetailScreen
import com.lpms.app.ui.cases.CaseListScreen
import com.lpms.app.ui.cases.CaseViewModel
import com.lpms.app.ui.clients.ClientDetailScreen
import com.lpms.app.ui.clients.ClientListScreen
import com.lpms.app.ui.clients.ClientViewModel
import com.lpms.app.ui.components.AppDrawer
import com.lpms.app.ui.diary.DiaryViewModel
import com.lpms.app.ui.drafts.DraftEditorScreen
import com.lpms.app.ui.drafts.DraftViewModel
import com.lpms.app.ui.profile.BusinessCardScreen
import com.lpms.app.ui.profile.ProfileViewModel
import com.lpms.app.ui.research.NotebookScreen
import com.lpms.app.ui.research.NotebookViewModel
import com.lpms.app.ui.research.SourceTextViewerScreen
import com.lpms.app.ui.research.SourcesViewModel
import com.lpms.app.ui.screens.CaseDiaryScreen
import com.lpms.app.ui.screens.MainScaffold
import com.lpms.app.ui.screens.ProfileScreen
import com.lpms.app.ui.screens.SettingsScreen
import com.lpms.app.ui.settings.SettingsViewModel
import kotlinx.coroutines.launch

@Composable
fun LpmsApp(
    settingsViewModel: SettingsViewModel? = null,
    lpmsViewModel: LpmsViewModel = viewModel(),
) {
    val context = LocalContext.current
    val diaryViewModel: DiaryViewModel = viewModel(
        factory = remember(context) { DiaryViewModel.factory(context) },
    )
    val caseViewModel: CaseViewModel = viewModel(
        factory = remember(context) { CaseViewModel.factory(context) },
    )
    val clientViewModel: ClientViewModel = viewModel(
        factory = remember(context) { ClientViewModel.factory(context) },
    )
    val profileViewModel: ProfileViewModel = viewModel(
        factory = remember(context) { ProfileViewModel.factory(context) },
    )
    val notebookViewModel: NotebookViewModel = viewModel(
        factory = remember(context) { NotebookViewModel.factory(context) },
    )
    val sourcesViewModel: SourcesViewModel = viewModel(
        factory = remember(context) { SourcesViewModel.factory(context) },
    )
    val draftViewModel: DraftViewModel = viewModel(
        factory = remember(context) { DraftViewModel.factory(context) },
    )
    val resolvedSettingsViewModel: SettingsViewModel = settingsViewModel ?: viewModel(
        factory = remember(context) { SettingsViewModel.factory(context) },
    )

    val profile by profileViewModel.profile.collectAsStateWithLifecycle()
    val paymentQr by profileViewModel.paymentQr.collectAsStateWithLifecycle()
    val settings by resolvedSettingsViewModel.settings.collectAsStateWithLifecycle()
    val backStack by lpmsViewModel.backStack.collectAsStateWithLifecycle()
    val selectedTab by lpmsViewModel.selectedTab.collectAsStateWithLifecycle()
    val currentScreen = backStack.lastOrNull() ?: Screen.Home

    LaunchedEffect(settings.showDisposedInSearch) {
        caseViewModel.setShowDisposedInSearch(settings.showDisposedInSearch)
    }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val homeScrollState = rememberScrollState()
    val caseFilesListState = rememberLazyListState()
    val draftsListState = rememberLazyListState()
    val researchListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    BackHandler(enabled = drawerState.isOpen) {
        coroutineScope.launch {
            drawerState.close()
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = currentScreen == Screen.Home || drawerState.isOpen,
        drawerContent = {
            AppDrawer(
                currentScreen = currentScreen,
                profile = profile,
                onProfileClick = {
                    coroutineScope.launch {
                        drawerState.close()
                        lpmsViewModel.navigateTo(Screen.Profile)
                    }
                },
                onSettingsClick = {
                    coroutineScope.launch {
                        drawerState.close()
                        lpmsViewModel.navigateTo(Screen.Settings)
                    }
                },
                onLegalToolsClick = {
                    coroutineScope.launch {
                        drawerState.close()
                        lpmsViewModel.navigateTo(Screen.LegalTools)
                    }
                },
            )
        },
    ) {
        AnimatedContent(
            targetState = currentScreen,
            transitionSpec = {
                fadeIn(animationSpec = tween(durationMillis = 180)) togetherWith
                    fadeOut(animationSpec = tween(durationMillis = 140))
            },
            label = "lpms_screen_transition",
        ) { screen ->
            when (screen) {
                Screen.Home -> MainScaffold(
                    selectedTab = selectedTab,
                    onSelectTab = lpmsViewModel::selectTab,
                    profile = profile,
                    paymentQr = paymentQr,
                    settings = settings,
                    caseViewModel = caseViewModel,
                    draftViewModel = draftViewModel,
                    notebookViewModel = notebookViewModel,
                    onOpenDrawer = {
                        coroutineScope.launch {
                            drawerState.open()
                        }
                    },
                    onCompleteProfileClick = {
                        lpmsViewModel.navigateTo(Screen.Profile)
                    },
                    onEditCardClick = {
                        lpmsViewModel.navigateTo(Screen.BusinessCard)
                    },
                    onCaseDiaryClick = {
                        lpmsViewModel.navigateTo(Screen.CaseDiary())
                    },
                    onCaseListClick = {
                        lpmsViewModel.navigateTo(Screen.CaseList)
                    },
                    onClientsClick = {
                        lpmsViewModel.navigateTo(Screen.ClientList)
                    },
                    onOpenCaseDetail = { caseId ->
                        lpmsViewModel.navigateTo(Screen.CaseDetail(caseId))
                    },
                    onOpenClientDetail = { clientId ->
                        lpmsViewModel.navigateTo(Screen.ClientDetail(clientId))
                    },
                    onOpenDraft = { draftId ->
                        lpmsViewModel.navigateTo(Screen.DraftEditor(draftId))
                    },
                    onOpenNotebook = { notebookId ->
                        lpmsViewModel.navigateTo(Screen.NotebookDetail(notebookId))
                    },
                    homeScrollState = homeScrollState,
                    caseFilesListState = caseFilesListState,
                    draftsListState = draftsListState,
                    researchListState = researchListState,
                    isDrawerOpen = drawerState.isOpen,
                )

                is Screen.CaseDiary -> CaseDiaryScreen(
                    diaryViewModel = diaryViewModel,
                    initialDate = screen.initialDate,
                    instanceId = screen.instanceId,
                    settings = settings,
                    onLastViewedDateChanged = resolvedSettingsViewModel::setLastViewedDiaryDate,
                    onNavigateBack = { lpmsViewModel.navigateBack() },
                    onOpenCaseDetail = { caseId ->
                        lpmsViewModel.navigateTo(Screen.CaseDetail(caseId))
                    },
                    isDrawerOpen = drawerState.isOpen,
                )

                Screen.CaseList -> CaseListScreen(
                    caseViewModel = caseViewModel,
                    onNavigateBack = { lpmsViewModel.navigateBack() },
                    onCaseClick = { caseId ->
                        lpmsViewModel.navigateTo(Screen.CaseDetail(caseId))
                    },
                    defaultCourt = settings.defaultCourt,
                    defaultCaseType = settings.defaultCaseType,
                    isDrawerOpen = drawerState.isOpen,
                )

                is Screen.CaseDetail -> CaseDetailScreen(
                    caseId = screen.caseId,
                    caseViewModel = caseViewModel,
                    draftViewModel = draftViewModel,
                    onNavigateBack = { lpmsViewModel.navigateBack() },
                    onOpenClientDetail = { clientId ->
                        lpmsViewModel.navigateTo(Screen.ClientDetail(clientId))
                    },
                    onOpenDiaryDate = { isoDate ->
                        lpmsViewModel.navigateTo(Screen.CaseDiary(initialDate = isoDate))
                    },
                    onOpenDraftsForCase = { linkedCaseId ->
                        draftViewModel.resetFilters()
                        draftViewModel.setLinkedCaseFilter(linkedCaseId)
                        lpmsViewModel.openTab(MainTab.DRAFTS)
                    },
                    onOpenDraft = { draftId ->
                        lpmsViewModel.navigateTo(Screen.DraftEditor(draftId))
                    },
                    onOpenNotebook = { notebookId ->
                        lpmsViewModel.navigateTo(Screen.NotebookDetail(notebookId))
                    },
                    isDrawerOpen = drawerState.isOpen,
                )

                Screen.ClientList -> ClientListScreen(
                    clientViewModel = clientViewModel,
                    onNavigateBack = { lpmsViewModel.navigateBack() },
                    onClientClick = { clientId ->
                        lpmsViewModel.navigateTo(Screen.ClientDetail(clientId))
                    },
                    isDrawerOpen = drawerState.isOpen,
                )

                is Screen.ClientDetail -> ClientDetailScreen(
                    clientId = screen.clientId,
                    clientViewModel = clientViewModel,
                    onNavigateBack = { lpmsViewModel.navigateBack() },
                    onOpenCaseDetail = { caseId ->
                        lpmsViewModel.navigateTo(Screen.CaseDetail(caseId))
                    },
                    isDrawerOpen = drawerState.isOpen,
                )

                Screen.Profile -> ProfileScreen(
                    profileViewModel = profileViewModel,
                    onNavigateBack = { lpmsViewModel.navigateBack() },
                    onOpenBusinessCard = {
                        lpmsViewModel.navigateTo(Screen.BusinessCard)
                    },
                    isDrawerOpen = drawerState.isOpen,
                )

                Screen.BusinessCard -> BusinessCardScreen(
                    profileViewModel = profileViewModel,
                    onNavigateBack = { lpmsViewModel.navigateBack() },
                    onEditProfile = {
                        lpmsViewModel.navigateTo(Screen.Profile)
                    },
                    isDrawerOpen = drawerState.isOpen,
                )

                Screen.Settings -> SettingsScreen(
                    settingsViewModel = resolvedSettingsViewModel,
                    onNavigateBack = { lpmsViewModel.navigateBack() },
                    isDrawerOpen = drawerState.isOpen,
                )

                Screen.LegalTools -> com.lpms.app.ui.tools.LegalToolsScreen(
                    onNavigateBack = { lpmsViewModel.navigateBack() },
                    onCreateCaseFromParsed = { _, _, _, _, _ ->
                        lpmsViewModel.navigateTo(Screen.CaseList)
                    },
                    isDrawerOpen = drawerState.isOpen,
                )

                is Screen.DraftEditor -> DraftEditorScreen(
                    draftId = screen.draftId,
                    draftViewModel = draftViewModel,
                    onNavigateBack = { lpmsViewModel.navigateBack() },
                    isDrawerOpen = drawerState.isOpen,
                )

                is Screen.NotebookDetail -> NotebookScreen(
                    notebookId = screen.notebookId,
                    notebookViewModel = notebookViewModel,
                    sourcesViewModel = sourcesViewModel,
                    onOpenSourceViewer = { sourceId, initialPage, initialQuery ->
                        lpmsViewModel.navigateTo(
                            Screen.SourceTextViewer(
                                sourceId = sourceId,
                                initialPage = initialPage,
                                initialQuery = initialQuery,
                            ),
                        )
                    },
                    onNavigateBack = { lpmsViewModel.navigateBack() },
                    onOpenCaseDetail = { caseId ->
                        lpmsViewModel.navigateTo(Screen.CaseDetail(caseId))
                    },
                    isDrawerOpen = drawerState.isOpen,
                )

                is Screen.SourceTextViewer -> SourceTextViewerScreen(
                    sourceId = screen.sourceId,
                    initialPage = screen.initialPage,
                    initialQuery = screen.initialQuery,
                    sourcesViewModel = sourcesViewModel,
                    onNavigateBack = { lpmsViewModel.navigateBack() },
                    isDrawerOpen = drawerState.isOpen,
                )
            }
        }
    }
}
