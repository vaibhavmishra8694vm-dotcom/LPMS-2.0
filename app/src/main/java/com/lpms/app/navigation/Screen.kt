package com.lpms.app.navigation

import java.util.concurrent.atomic.AtomicLong

private val diaryInstanceCounter = AtomicLong(1L)

enum class MainTab {
    HOME,
    CASE_FILES,
    DRAFTS,
    RESEARCH,
}

sealed interface Screen {
    data object Home : Screen
    data class CaseDiary(
        val initialDate: String? = null,
        val instanceId: Long = diaryInstanceCounter.getAndIncrement(),
    ) : Screen

    data object CaseList : Screen
    data class CaseDetail(val caseId: Long) : Screen
    data object ClientList : Screen
    data class ClientDetail(val clientId: Long) : Screen
    data object Profile : Screen
    data object BusinessCard : Screen
    data object Settings : Screen
    data object LegalTools : Screen
    data class DraftEditor(val draftId: Long) : Screen
    data class NotebookDetail(val notebookId: Long) : Screen
    data class SourceTextViewer(
        val sourceId: Long,
        val initialPage: Int? = null,
        val initialQuery: String? = null,
    ) : Screen
}
