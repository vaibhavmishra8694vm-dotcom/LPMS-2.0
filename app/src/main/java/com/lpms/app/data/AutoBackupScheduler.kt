package com.lpms.app.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Scheduled encrypted local backup to a user-selected SAF folder (`ACTION_OPEN_DOCUMENT_TREE`).
 * Uses zero external dependencies (AlarmManager + DocumentsContract + Rust `LPMSENC1` encryption).
 */
object AutoBackupScheduler {

    private const val PREFS_NAME = "lpms_auto_backup"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_TREE_URI = "tree_uri"
    private const val KEY_INTERVAL_DAYS = "interval_days"
    private const val KEY_LAST_RUN = "last_run_ms"
    private const val REQ_AUTO_BACKUP = 4301
    const val ACTION_RUN_AUTO_BACKUP = "com.lpms.app.ACTION_RUN_AUTO_BACKUP"

    data class Config(
        val enabled: Boolean = false,
        val treeUri: String = "",
        val intervalDays: Int = 7,
        val lastRunMs: Long = 0L,
    )

    fun loadConfig(context: Context): Config {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return Config(
            enabled = sp.getBoolean(KEY_ENABLED, false),
            treeUri = sp.getString(KEY_TREE_URI, "").orEmpty(),
            intervalDays = sp.getInt(KEY_INTERVAL_DAYS, 7).coerceIn(1, 30),
            lastRunMs = sp.getLong(KEY_LAST_RUN, 0L),
        )
    }

    fun saveAndSchedule(context: Context, enabled: Boolean, treeUri: String, intervalDays: Int = 7) {
        val safeDays = intervalDays.coerceIn(1, 30)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_ENABLED, enabled)
            .putString(KEY_TREE_URI, treeUri)
            .putInt(KEY_INTERVAL_DAYS, safeDays)
            .apply()
        syncSchedule(context)
    }

    fun syncSchedule(context: Context) {
        val cfg = loadConfig(context)
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, AutoBackupReceiver::class.java).apply { action = ACTION_RUN_AUTO_BACKUP }
        if (!cfg.enabled || cfg.treeUri.isBlank()) {
            val pi = PendingIntent.getBroadcast(
                context,
                REQ_AUTO_BACKUP,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            ) ?: return
            runCatching { am.cancel(pi) }
            pi.cancel()
            return
        }
        val pi = PendingIntent.getBroadcast(
            context,
            REQ_AUTO_BACKUP,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 2)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_MONTH, cfg.intervalDays)
        }
        val intervalMs = cfg.intervalDays * AlarmManager.INTERVAL_DAY
        runCatching {
            am.setInexactRepeating(AlarmManager.RTC_WAKEUP, cal.timeInMillis, intervalMs, pi)
        }
    }

    suspend fun runBackupToSafFolder(context: Context, treeUriString: String): Result<String> = runCatching {
        val treeUri = Uri.parse(treeUriString)
        val docId = DocumentsContract.getTreeDocumentId(treeUri)
        val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        val file = ZipBackupManager.exportFullBackup(context, passphrase = "")
        val mime = if (file.name.endsWith(".zip")) "application/zip" else "application/octet-stream"
        val createdUri = DocumentsContract.createDocument(
            context.contentResolver,
            parentDocUri,
            mime,
            file.name,
        ) ?: throw IllegalStateException("Could not create backup file in selected folder.")
        context.contentResolver.openOutputStream(createdUri)?.use { out ->
            file.inputStream().use { input -> input.copyTo(out) }
        } ?: throw IllegalStateException("Could not open output stream for backup file.")
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putLong(KEY_LAST_RUN, System.currentTimeMillis())
            .apply()
        file.name
    }
}

class AutoBackupReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AutoBackupScheduler.ACTION_RUN_AUTO_BACKUP) return
        val cfg = AutoBackupScheduler.loadConfig(context)
        if (!cfg.enabled || cfg.treeUri.isBlank()) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AutoBackupScheduler.runBackupToSafFolder(context, cfg.treeUri)
            } finally {
                pending.finish()
            }
        }
    }
}
