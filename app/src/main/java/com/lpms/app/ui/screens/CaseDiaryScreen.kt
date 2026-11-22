package com.lpms.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.lpms.app.data.LpmsSettings
import com.lpms.app.ui.diary.DiaryScreen
import com.lpms.app.ui.diary.DiaryViewModel

@Composable
fun CaseDiaryScreen(
    diaryViewModel: DiaryViewModel,
    initialDate: String? = null,
    instanceId: Long = 0L,
    settings: LpmsSettings = LpmsSettings(),
    onLastViewedDateChanged: (String) -> Unit = {},
    onNavigateBack: () -> Unit,
    onOpenCaseDetail: (Long) -> Unit,
    isDrawerOpen: Boolean = false,
    modifier: Modifier = Modifier,
) {
    DiaryScreen(
        diaryViewModel = diaryViewModel,
        initialDate = initialDate,
        instanceId = instanceId,
        settings = settings,
        onLastViewedDateChanged = onLastViewedDateChanged,
        onNavigateBack = onNavigateBack,
        onOpenCaseDetail = onOpenCaseDetail,
        isDrawerOpen = isDrawerOpen,
        modifier = modifier,
    )
}
