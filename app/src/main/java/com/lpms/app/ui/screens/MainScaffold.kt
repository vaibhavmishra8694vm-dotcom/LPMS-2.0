package com.lpms.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.PillShape
import com.lpms.app.data.AdvocateProfileEntity
import com.lpms.app.data.LpmsSettings
import com.lpms.app.data.PaymentQrConfig
import com.lpms.app.navigation.MainTab
import com.lpms.app.ui.cases.CaseFilesScreen
import com.lpms.app.ui.cases.CaseViewModel
import com.lpms.app.ui.drafts.DraftViewModel
import com.lpms.app.ui.drafts.DraftsScreen
import com.lpms.app.ui.research.NotebookViewModel
import com.lpms.app.ui.research.ResearchScreen
import com.lpms.app.util.BusinessCardExporter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScaffold(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    profile: AdvocateProfileEntity?,
    paymentQr: PaymentQrConfig = PaymentQrConfig(),
    settings: LpmsSettings = LpmsSettings(),
    caseViewModel: CaseViewModel,
    draftViewModel: DraftViewModel,
    notebookViewModel: NotebookViewModel,
    onOpenDrawer: () -> Unit,
    onCompleteProfileClick: () -> Unit,
    onEditCardClick: () -> Unit,
    onCaseDiaryClick: () -> Unit,
    onCaseListClick: () -> Unit,
    onClientsClick: () -> Unit,
    onOpenCaseDetail: (Long) -> Unit,
    onOpenClientDetail: (Long) -> Unit,
    onOpenDraft: (Long) -> Unit,
    onOpenNotebook: (Long) -> Unit,
    homeScrollState: androidx.compose.foundation.ScrollState = rememberScrollState(),
    caseFilesListState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
    draftsListState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
    researchListState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
    isDrawerOpen: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val moduleColors = AppTheme.moduleColors
    var showAddCaseFileSheet by remember { mutableStateOf(false) }
    var showNewDraftSheet by remember { mutableStateOf(false) }

    BackHandler(enabled = selectedTab != MainTab.HOME && !isDrawerOpen) {
        onSelectTab(MainTab.HOME)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    when (selectedTab) {
                        MainTab.HOME -> Unit
                        MainTab.CASE_FILES -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(moduleColors.caseFiles.container),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = moduleColors.caseFiles.content,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.nav_case_files),
                                    style = MaterialTheme.typography.titleLarge,
                                )
                            }
                        }
                        MainTab.DRAFTS -> Unit
                        MainTab.RESEARCH -> Unit
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onOpenDrawer,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("menu_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Menu,
                            contentDescription = stringResource(R.string.cd_open_menu),
                        )
                    }
                },
                actions = {
                    ProfileAvatarButton(
                        profile = profile,
                        onClick = onCompleteProfileClick,
                        modifier = Modifier.padding(end = 12.dp),
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
        floatingActionButton = {
            Box {
                AnimatedVisibility(
                    visible = selectedTab == MainTab.CASE_FILES,
                    enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.9f, animationSpec = tween(180)),
                    exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.9f, animationSpec = tween(140)),
                ) {
                    ExtendedFloatingActionButton(
                        onClick = { showAddCaseFileSheet = true },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                            )
                        },
                        text = {
                            Text(
                                text = stringResource(R.string.case_files_add_file),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            )
                        },
                        shape = PillShape,
                        containerColor = moduleColors.caseFiles.content,
                        contentColor = moduleColors.caseFiles.onAccent,
                        elevation = FloatingActionButtonDefaults.elevation(
                            defaultElevation = 0.dp,
                            pressedElevation = 1.dp,
                        ),
                        modifier = Modifier.testTag("add_file_fab"),
                    )
                }

                AnimatedVisibility(
                    visible = selectedTab == MainTab.DRAFTS,
                    enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.9f, animationSpec = tween(180)),
                    exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.9f, animationSpec = tween(140)),
                ) {
                    ExtendedFloatingActionButton(
                        onClick = { showNewDraftSheet = true },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                            )
                        },
                        text = {
                            Text(
                                text = stringResource(R.string.drafts_new_button),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            )
                        },
                        shape = PillShape,
                        containerColor = moduleColors.drafts.content,
                        contentColor = moduleColors.drafts.onAccent,
                        elevation = FloatingActionButtonDefaults.elevation(
                            defaultElevation = 0.dp,
                            pressedElevation = 1.dp,
                        ),
                        modifier = Modifier.testTag("new_draft_fab"),
                    )
                }
            }
        },
        bottomBar = {
            Column {
                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outline,
                )
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                ) {
                    val isHome = selectedTab == MainTab.HOME
                    val isCaseFiles = selectedTab == MainTab.CASE_FILES
                    val isDrafts = selectedTab == MainTab.DRAFTS
                    val isResearch = selectedTab == MainTab.RESEARCH
                    val unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant

                    NavigationBarItem(
                        selected = isHome,
                        onClick = { onSelectTab(MainTab.HOME) },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Home,
                                contentDescription = stringResource(R.string.nav_home),
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.nav_home),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isHome) FontWeight.Bold else FontWeight.Medium,
                                ),
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = moduleColors.homeNav.content,
                            selectedTextColor = moduleColors.homeNav.content,
                            indicatorColor = moduleColors.homeNav.container,
                            unselectedIconColor = unselectedColor,
                            unselectedTextColor = unselectedColor,
                        ),
                        modifier = Modifier.testTag("nav_tab_home"),
                    )

                    NavigationBarItem(
                        selected = isCaseFiles,
                        onClick = { onSelectTab(MainTab.CASE_FILES) },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Folder,
                                contentDescription = stringResource(R.string.nav_case_files),
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.nav_case_files),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isCaseFiles) FontWeight.Bold else FontWeight.Medium,
                                ),
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = moduleColors.caseFiles.content,
                            selectedTextColor = moduleColors.caseFiles.content,
                            indicatorColor = moduleColors.caseFiles.container,
                            unselectedIconColor = unselectedColor,
                            unselectedTextColor = unselectedColor,
                        ),
                        modifier = Modifier.testTag("nav_tab_case_files"),
                    )

                    NavigationBarItem(
                        selected = isDrafts,
                        onClick = { onSelectTab(MainTab.DRAFTS) },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.EditNote,
                                contentDescription = stringResource(R.string.nav_drafts),
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.nav_drafts),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isDrafts) FontWeight.Bold else FontWeight.Medium,
                                ),
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = moduleColors.drafts.content,
                            selectedTextColor = moduleColors.drafts.content,
                            indicatorColor = moduleColors.drafts.container,
                            unselectedIconColor = unselectedColor,
                            unselectedTextColor = unselectedColor,
                        ),
                        modifier = Modifier.testTag("nav_tab_drafts"),
                    )

                    NavigationBarItem(
                        selected = isResearch,
                        onClick = { onSelectTab(MainTab.RESEARCH) },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.AutoStories,
                                contentDescription = stringResource(R.string.nav_research),
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.nav_research),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isResearch) FontWeight.Bold else FontWeight.Medium,
                                ),
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = moduleColors.research.content,
                            selectedTextColor = moduleColors.research.content,
                            indicatorColor = moduleColors.research.container,
                            unselectedIconColor = unselectedColor,
                            unselectedTextColor = unselectedColor,
                        ),
                        modifier = Modifier.testTag("nav_tab_research"),
                    )
                }
            }
        },
    ) { innerPadding ->
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                fadeIn(animationSpec = tween(durationMillis = 160)) togetherWith
                    fadeOut(animationSpec = tween(durationMillis = 120))
            },
            label = "main_tab_transition",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) { tab ->
            when (tab) {
                MainTab.HOME -> HomeScreen(
                    profile = profile,
                    caseViewModel = caseViewModel,
                    draftViewModel = draftViewModel,
                    notebookViewModel = notebookViewModel,
                    paymentQr = paymentQr,
                    onCompleteProfileClick = onCompleteProfileClick,
                    onEditCardClick = onEditCardClick,
                    onCaseDiaryClick = onCaseDiaryClick,
                    onCaseListClick = onCaseListClick,
                    onClientsClick = onClientsClick,
                    onOpenCaseDetail = onOpenCaseDetail,
                    onOpenClientDetail = onOpenClientDetail,
                    onOpenDraft = onOpenDraft,
                    onOpenNotebook = onOpenNotebook,
                    showDisposedInSearch = settings.showDisposedInSearch,
                    scrollState = homeScrollState,
                )

                MainTab.CASE_FILES -> CaseFilesScreen(
                    caseViewModel = caseViewModel,
                    advocateProfile = profile,
                    onOpenCaseDetail = onOpenCaseDetail,
                    showAddSheet = showAddCaseFileSheet,
                    onDismissAddSheet = { showAddCaseFileSheet = false },
                    defaultCourt = settings.defaultCourt,
                    defaultCaseType = settings.defaultCaseType,
                    listState = caseFilesListState,
                )

                MainTab.DRAFTS -> DraftsScreen(
                    draftViewModel = draftViewModel,
                    onOpenDraft = onOpenDraft,
                    showNewDraftSheet = showNewDraftSheet,
                    onDismissNewDraftSheet = { showNewDraftSheet = false },
                    listState = draftsListState,
                )

                MainTab.RESEARCH -> ResearchScreen(
                    notebookViewModel = notebookViewModel,
                    onOpenNotebook = onOpenNotebook,
                    listState = researchListState,
                )
            }
        }
    }
}

@Composable
private fun ProfileAvatarButton(
    profile: AdvocateProfileEntity?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val photoImage = remember(profile?.photoPath) {
        BusinessCardExporter.loadProfileBitmap(profile?.photoPath)?.asImageBitmap()
    }
    val initials = remember(profile?.fullName) {
        profile?.fullName
            ?.trim()
            ?.split(Regex("\\s+"))
            ?.filter { it.isNotBlank() }
            ?.take(2)
            ?.mapNotNull { it.firstOrNull()?.uppercaseChar() }
            ?.joinToString("")
            .orEmpty()
    }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("top_bar_profile_avatar"),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (photoImage != null) {
                Image(
                    bitmap = photoImage,
                    contentDescription = stringResource(R.string.cd_open_profile),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (initials.isNotBlank()) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = stringResource(R.string.cd_open_profile),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
