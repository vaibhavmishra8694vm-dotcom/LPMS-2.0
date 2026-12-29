package com.lpms.app.data

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

object HearingReminderScheduler {

    const val CHANNEL_ID = "lpms_hearing_reminders"
    const val ACTION_EVENING_REMINDER = "com.lpms.app.ACTION_EVENING_REMINDER"
    const val ACTION_MORNING_REMINDER = "com.lpms.app.ACTION_MORNING_REMINDER"
    private const val REQ_EVENING = 4101
    private const val REQ_MORNING = 4102

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Hearing Reminders",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Daily evening and morning court cause list reminders"
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun syncSchedules(context: Context, settings: LpmsSettings) {
        ensureChannel(context)
        if (!settings.hearingRemindersEnabled) {
            cancelAlarm(context, ACTION_EVENING_REMINDER, REQ_EVENING)
            cancelAlarm(context, ACTION_MORNING_REMINDER, REQ_MORNING)
            return
        }
        if (settings.reminderDayBefore) {
            scheduleDailyAlarm(context, ACTION_EVENING_REMINDER, REQ_EVENING, hourOfDay = 19, minute = 0)
        } else {
            cancelAlarm(context, ACTION_EVENING_REMINDER, REQ_EVENING)
        }
        if (settings.reminderMorningOf) {
            scheduleDailyAlarm(context, ACTION_MORNING_REMINDER, REQ_MORNING, hourOfDay = 8, minute = 0)
        } else {
            cancelAlarm(context, ACTION_MORNING_REMINDER, REQ_MORNING)
        }
    }

    private fun scheduleDailyAlarm(
        context: Context,
        action: String,
        requestCode: Int,
        hourOfDay: Int,
        minute: Int,
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, HearingReminderReceiver::class.java).apply { this.action = action }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hourOfDay)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_MONTH, 1)
            }
        }
        runCatching {
            alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                cal.timeInMillis,
                AlarmManager.INTERVAL_DAY,
                pi,
            )
        }
    }

    private fun cancelAlarm(context: Context, action: String, requestCode: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, HearingReminderReceiver::class.java).apply { this.action = action }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        runCatching { alarmManager.cancel(pi) }
        pi.cancel()
    }
}

class HearingReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val isEvening = intent.action == HearingReminderScheduler.ACTION_EVENING_REMINDER
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        android.Manifest.permission.POST_NOTIFICATIONS,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) return@launch
                }

                val targetIso = if (isEvening) {
                    DiaryDate.addDays(DiaryDate.today(), 1)
                } else {
                    DiaryDate.today()
                }
                val db = LpmsDatabase.getInstance(context)
                val items = db.diaryDao().observeHearingsForDate(targetIso).first()
                    .filter { it.caseEntity.status != CaseStatus.DISPOSED }
                if (items.isEmpty()) return@launch

                HearingReminderScheduler.ensureChannel(context)
                val title = if (isEvening) {
                    "Tomorrow's Hearings (${items.size})"
                } else {
                    "Today's Cause List (${items.size})"
                }
                val preview = items.take(4).joinToString("\n") { hwc ->
                    val num = hwc.caseEntity.caseNumber.ifBlank { hwc.caseEntity.displayParties }
                    val court = hwc.caseEntity.court.takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()
                    val stage = hwc.hearing.purpose.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                    "• $num$court$stage"
                } + if (items.size > 4) "\n+${items.size - 4} more case(s)" else ""

                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val contentPi = PendingIntent.getActivity(
                    context,
                    if (isEvening) 5101 else 5102,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )

                val notification = NotificationCompat.Builder(context, HearingReminderScheduler.CHANNEL_ID)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle(title)
                    .setContentText(preview.lineSequence().firstOrNull().orEmpty())
                    .setStyle(NotificationCompat.BigTextStyle().bigText(preview))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true)
                    .setContentIntent(contentPi)
                    .build()

                runCatching {
                    NotificationManagerCompat.from(context)
                        .notify(if (isEvening) 7101 else 7102, notification)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = SettingsRepository.getInstance(context).settingsFlow.first()
                HearingReminderScheduler.syncSchedules(context, settings)
                AutoBackupScheduler.syncSchedule(context)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
