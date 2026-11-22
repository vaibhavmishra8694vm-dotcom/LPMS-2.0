package com.lpms.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine

private val Context.geminiUsageDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lpms_gemini_usage",
)

data class DailyGeminiUsage(
    val dateKey: String = UsageCounter.todayDateKey(),
    val requests: Int = 0,
    val promptTokens: Long = 0L,
    val outputTokens: Long = 0L,
) {
    val totalTokens: Long
        get() = promptTokens + outputTokens
}

/**
 * Tracks daily Gemini API request and token counts in DataStore.
 * Automatically resets counts whenever the local calendar date rolls past midnight.
 */
class UsageCounter(
    context: Context,
) {
    private val dataStore = context.applicationContext.geminiUsageDataStore
    private val currentDateKey = MutableStateFlow(todayDateKey())

    private object Keys {
        val DATE_KEY = stringPreferencesKey("usage_date_key")
        val REQUESTS = intPreferencesKey("usage_requests")
        val PROMPT_TOKENS = longPreferencesKey("usage_prompt_tokens")
        val OUTPUT_TOKENS = longPreferencesKey("usage_output_tokens")
    }

    val usageFlow: Flow<DailyGeminiUsage> = combine(
        dataStore.data,
        currentDateKey,
    ) { prefs, today ->
        val storedDate = prefs[Keys.DATE_KEY]
        if (storedDate != today) {
            DailyGeminiUsage(
                dateKey = today,
                requests = 0,
                promptTokens = 0L,
                outputTokens = 0L,
            )
        } else {
            DailyGeminiUsage(
                dateKey = today,
                requests = prefs[Keys.REQUESTS] ?: 0,
                promptTokens = prefs[Keys.PROMPT_TOKENS] ?: 0L,
                outputTokens = prefs[Keys.OUTPUT_TOKENS] ?: 0L,
            )
        }
    }

    fun refreshDateIfNeeded() {
        val today = todayDateKey()
        if (currentDateKey.value != today) {
            currentDateKey.value = today
        }
    }

    suspend fun recordUsage(promptTokens: Int, outputTokens: Int) {
        val today = todayDateKey()
        val safePrompt = promptTokens.coerceAtLeast(0).toLong()
        val safeOutput = outputTokens.coerceAtLeast(0).toLong()
        dataStore.edit { prefs ->
            val storedDate = prefs[Keys.DATE_KEY]
            if (storedDate != today) {
                prefs[Keys.DATE_KEY] = today
                prefs[Keys.REQUESTS] = 1
                prefs[Keys.PROMPT_TOKENS] = safePrompt
                prefs[Keys.OUTPUT_TOKENS] = safeOutput
            } else {
                prefs[Keys.REQUESTS] = (prefs[Keys.REQUESTS] ?: 0) + 1
                prefs[Keys.PROMPT_TOKENS] = (prefs[Keys.PROMPT_TOKENS] ?: 0L) + safePrompt
                prefs[Keys.OUTPUT_TOKENS] = (prefs[Keys.OUTPUT_TOKENS] ?: 0L) + safeOutput
            }
        }
        currentDateKey.value = today
    }

    suspend fun reset() {
        val today = todayDateKey()
        dataStore.edit { prefs ->
            prefs[Keys.DATE_KEY] = today
            prefs[Keys.REQUESTS] = 0
            prefs[Keys.PROMPT_TOKENS] = 0L
            prefs[Keys.OUTPUT_TOKENS] = 0L
        }
        currentDateKey.value = today
    }

    companion object {
        @Volatile
        private var instance: UsageCounter? = null

        fun getInstance(context: Context): UsageCounter {
            return instance ?: synchronized(this) {
                instance ?: UsageCounter(context.applicationContext).also { instance = it }
            }
        }

        fun todayDateKey(): String {
            return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        }
    }
}
