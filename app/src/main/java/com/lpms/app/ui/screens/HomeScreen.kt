package com.lpms.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.People
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.AppTheme
import com.example.ui.theme.CardCornerShape
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.ModuleColorPair
import com.lpms.app.data.AdvocateProfileEntity
import com.lpms.app.data.PaymentQrConfig
import com.lpms.app.ui.cases.CaseViewModel
import com.lpms.app.ui.components.GlobalSearchBar
import com.lpms.app.ui.drafts.DraftViewModel
import com.lpms.app.ui.profile.HomeBusinessCard
import com.lpms.app.ui.profile.PaymentQrFullScreenDialog
import com.lpms.app.ui.research.NotebookViewModel
import com.lpms.app.util.BusinessCardExporter
import com.lpms.app.util.ContactActions
import java.util.Calendar

@Composable
fun HomeScreen(
    profile: AdvocateProfileEntity?,
    caseViewModel: CaseViewModel,
    draftViewModel: DraftViewModel,
    notebookViewModel: NotebookViewModel,
    paymentQr: PaymentQrConfig = PaymentQrConfig(),
    showDisposedInSearch: Boolean = true,
    onCompleteProfileClick: () -> Unit,
    onEditCardClick: () -> Unit,
    onCaseDiaryClick: () -> Unit,
    onCaseListClick: () -> Unit,
    onClientsClick: () -> Unit,
    onOpenCaseDetail: (Long) -> Unit,
    onOpenClientDetail: (Long) -> Unit,
    onOpenDraft: (Long) -> Unit,
    onOpenNotebook: (Long) -> Unit = {},
    scrollState: ScrollState = rememberScrollState(),
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val moduleColors = AppTheme.moduleColors
    val allCases by caseViewModel.allCaseItems.collectAsStateWithLifecycle()
    val allClients by caseViewModel.allClients.collectAsStateWithLifecycle()
    val allDrafts by draftViewModel.allDrafts.collectAsStateWithLifecycle()
    val allNotebooks by notebookViewModel.notebooks.collectAsStateWithLifecycle()
    var globalQuery by rememberSaveable { mutableStateOf("") }
    var showPaymentQrFullScreen by remember { mutableStateOf(false) }

    val greetingPrefixRes = remember { timeOfDayGreetingRes() }
    val greetingName = profile?.formattedAdvocateName?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.greeting_default_advocate)
    val greetingText = "${stringResource(greetingPrefixRes)}, $greetingName"

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // 1. Large light-weight Google-like greeting
            Text(
                text = greetingText,
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .testTag("home_greeting"),
            )

            // 2. Pill Global Search Bar (searches cases, clients, drafts & notebooks together)
            GlobalSearchBar(
                query = globalQuery,
                onQueryChange = { globalQuery = it },
                cases = allCases,
                clients = allClients,
                drafts = allDrafts,
                notebooks = allNotebooks,
                showDisposedCases = showDisposedInSearch,
                onCaseSelected = onOpenCaseDetail,
                onClientSelected = onOpenClientDetail,
                onDraftSelected = onOpenDraft,
                onNotebookSelected = onOpenNotebook,
            )

            // 3. Digital Business Card widget (single-face)
            HomeBusinessCard(
                profile = profile,
                paymentQr = paymentQr,
                onCompleteProfileClick = onCompleteProfileClick,
                onEditCardClick = onEditCardClick,
                onShareClick = {
                    if (profile != null && !profile.isEmpty) {
                        BusinessCardExporter.shareBusinessCardPng(context, profile, paymentQr)
                    }
                },
                onCallClick = {
                    if (profile != null && profile.mobile.isNotBlank()) {
                        ContactActions.dialPhone(context, profile.mobile, profile.mobileCountryCode)
                    }
                },
                onWhatsAppClick = {
                    if (profile != null && profile.mobile.isNotBlank()) {
                        ContactActions.openWhatsApp(context, profile.mobile, profile.mobileCountryCode)
                    }
                },
                onShowPaymentQrClick = if (paymentQr.isConfigured) {
                    { showPaymentQrFullScreen = true }
                } else {
                    null
                },
            )

            // 4. Quick access section: single compact row of 3 equal-width flat borderless 24dp cards
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.home_quick_access),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .testTag("home_quick_access_title"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickAccessModuleCard(
                        title = stringResource(R.string.home_case_diary),
                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = stringResource(R.string.cd_case_diary_icon),
                        colors = moduleColors.diary,
                        onClick = onCaseDiaryClick,
                        testTag = "case_diary_card",
                        modifier = Modifier.weight(1f),
                    )
                    QuickAccessModuleCard(
                        title = stringResource(R.string.home_case_list),
                        icon = Icons.Rounded.FolderCopy,
                        contentDescription = stringResource(R.string.cd_case_list_icon),
                        colors = moduleColors.caseList,
                        onClick = onCaseListClick,
                        testTag = "case_list_card",
                        modifier = Modifier.weight(1f),
                    )
                    QuickAccessModuleCard(
                        title = stringResource(R.string.home_clients),
                        icon = Icons.Rounded.People,
                        contentDescription = stringResource(R.string.cd_clients_icon),
                        colors = moduleColors.clients,
                        onClick = onClientsClick,
                        testTag = "clients_card",
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showPaymentQrFullScreen && paymentQr.isConfigured) {
        PaymentQrFullScreenDialog(
            profile = profile,
            paymentQr = paymentQr,
            onDismiss = { showPaymentQrFullScreen = false },
        )
    }
}

private fun timeOfDayGreetingRes(): Int {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when {
        hour < 12 -> R.string.greeting_morning
        hour < 17 -> R.string.greeting_afternoon
        else -> R.string.greeting_evening
    }
}

@Composable
private fun QuickAccessModuleCard(
    title: String,
    icon: ImageVector,
    contentDescription: String,
    colors: ModuleColorPair,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val moduleColors = AppTheme.moduleColors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = tween(durationMillis = 90),
        label = "quick_access_card_scale",
    )
    val containerColor by animateColorAsState(
        targetValue = if (isPressed) {
            moduleColors.quickAccessCardBg.copy(alpha = 0.8f)
        } else {
            moduleColors.quickAccessCardBg
        },
        animationSpec = tween(durationMillis = 90),
        label = "quick_access_card_bg",
    )

    Surface(
        shape = CardCornerShape,
        color = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .height(98.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CardCornerShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = colors.content.copy(alpha = 0.16f)),
                onClick = onClick,
            )
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.container),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = colors.content,
                    modifier = Modifier.size(22.dp),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            AutoShrinkSingleLineText(
                text = title,
                maxFontSize = 13.sp,
                minFontSize = 9.sp,
            )
        }
    }
}

@Composable
private fun AutoShrinkSingleLineText(
    text: String,
    maxFontSize: TextUnit,
    minFontSize: TextUnit,
    modifier: Modifier = Modifier,
) {
    var fontSize by remember(text, maxFontSize) { mutableStateOf(maxFontSize) }
    var readyToDraw by remember(text, maxFontSize) { mutableStateOf(false) }

    Text(
        text = text,
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = fontSize,
        lineHeight = fontSize * 1.2f,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        onTextLayout = { result ->
            if ((result.didOverflowWidth || result.hasVisualOverflow) && fontSize.value > minFontSize.value) {
                fontSize = (fontSize.value - 0.5f).coerceAtLeast(minFontSize.value).sp
            } else {
                readyToDraw = true
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .drawWithContent {
                if (readyToDraw) {
                    drawContent()
                }
            },
    )
}
