package com.lpms.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.lpms.app.data.CaseStatus
import com.lpms.app.data.DiaryDate
import com.lpms.app.data.LpmsDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Home screen widget displaying today's hearing count and top 3 cases directly from Room DB.
 * Tapping the widget opens LPMS directly.
 */
class TodayHearingsWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateAllWidgets(context, appWidgetManager, appWidgetIds)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        fun requestRefresh(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, TodayHearingsWidgetProvider::class.java))
            if (ids.isEmpty()) return
            CoroutineScope(Dispatchers.IO).launch {
                updateAllWidgets(context, mgr, ids)
            }
        }

        private suspend fun updateAllWidgets(
            context: Context,
            manager: AppWidgetManager,
            appWidgetIds: IntArray,
        ) {
            val today = DiaryDate.today()
            val items = runCatching {
                LpmsDatabase.getInstance(context)
                    .diaryDao()
                    .observeHearingsForDate(today)
                    .first()
                    .filter { it.caseEntity.status != CaseStatus.DISPOSED }
            }.getOrDefault(emptyList())

            val bodyText = if (items.isEmpty()) {
                "No hearings scheduled for ${DiaryDate.formatTableDate(today)}."
            } else {
                buildString {
                    items.take(3).forEachIndexed { idx, hwc ->
                        if (idx > 0) append('\n')
                        val num = hwc.caseEntity.caseNumber.ifBlank { hwc.caseEntity.displayParties }
                        val court = hwc.caseEntity.court.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                        append("• $num$court")
                    }
                    if (items.size > 3) {
                        append("\n+${items.size - 3} more hearing(s)")
                    }
                }
            }

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pi = PendingIntent.getActivity(
                context,
                6201,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            for (id in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_today_hearings).apply {
                    setTextViewText(R.id.widget_title, "Today (${DiaryDate.formatTableDate(today)})")
                    setTextViewText(R.id.widget_count, items.size.toString())
                    setTextViewText(R.id.widget_body, bodyText)
                    setOnClickPendingIntent(R.id.widget_root, pi)
                }
                manager.updateAppWidget(id, views)
            }
        }
    }
}
