package com.lpms.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.lpmsSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lpms_settings",
)

enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class AccentStyle(val key: String, val label: String) {
    MULTICOLOUR("multicolour", "Multicolour"),
    MONOCHROME("monochrome", "Monochrome");

    companion object {
        fun fromKey(key: String?): AccentStyle = entries.firstOrNull { it.key == key } ?: MULTICOLOUR
    }
}

enum class TextSizeOption(val key: String, val label: String, val fontScale: Float) {
    SMALL("small", "Small", 0.90f),
    NORMAL("normal", "Normal", 1.00f),
    LARGE("large", "Large", 1.15f);

    companion object {
        fun fromKey(key: String?): TextSizeOption = entries.firstOrNull { it.key == key } ?: NORMAL
    }
}

enum class DiaryStartMode(val key: String, val label: String) {
    TODAY("today", "Today"),
    LAST_VIEWED("last_viewed", "Last viewed date");

    companion object {
        fun fromKey(key: String?): DiaryStartMode = entries.firstOrNull { it.key == key } ?: TODAY
    }
}

data class LpmsSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentStyle: AccentStyle = AccentStyle.MULTICOLOUR,
    val textSize: TextSizeOption = TextSizeOption.NORMAL,
    val diaryStartMode: DiaryStartMode = DiaryStartMode.TODAY,
    val lastViewedDiaryDate: String? = null,
    val diaryShowWeekNumber: Boolean = true,
    val diaryPageFlipAnimation: Boolean = true,
    val diaryPageFlipHaptic: Boolean = true,
    val defaultCourt: String = "",
    val defaultCaseType: String = CaseType.CIVIL,
    val showDisposedInSearch: Boolean = true,
    val hearingRemindersEnabled: Boolean = false,
    val reminderDayBefore: Boolean = true,
    val reminderMorningOf: Boolean = false,
    val appLockEnabled: Boolean = false,
)

class SettingsRepository(
    private val context: Context,
) {
    private val dataStore = context.applicationContext.lpmsSettingsDataStore

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_STYLE = stringPreferencesKey("accent_style")
        val TEXT_SIZE = stringPreferencesKey("text_size")
        val DIARY_START_MODE = stringPreferencesKey("diary_start_mode")
        val LAST_VIEWED_DIARY_DATE = stringPreferencesKey("last_viewed_diary_date")
        val DIARY_SHOW_WEEK_NUMBER = booleanPreferencesKey("diary_show_week_number")
        val DIARY_PAGE_FLIP_ANIMATION = booleanPreferencesKey("diary_page_flip_animation")
        val DIARY_PAGE_FLIP_HAPTIC = booleanPreferencesKey("diary_page_flip_haptic")
        val DEFAULT_COURT = stringPreferencesKey("default_court")
        val DEFAULT_CASE_TYPE = stringPreferencesKey("default_case_type")
        val SHOW_DISPOSED_IN_SEARCH = booleanPreferencesKey("show_disposed_in_search")
        val HEARING_REMINDERS_ENABLED = booleanPreferencesKey("hearing_reminders_enabled")
        val REMINDER_DAY_BEFORE = booleanPreferencesKey("reminder_day_before")
        val REMINDER_MORNING_OF = booleanPreferencesKey("reminder_morning_of")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
    }

    val settingsFlow: Flow<LpmsSettings> = dataStore.data.map { prefs ->
        LpmsSettings(
            themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            accentStyle = AccentStyle.fromKey(prefs[Keys.ACCENT_STYLE]),
            textSize = TextSizeOption.fromKey(prefs[Keys.TEXT_SIZE]),
            diaryStartMode = DiaryStartMode.fromKey(prefs[Keys.DIARY_START_MODE]),
            lastViewedDiaryDate = prefs[Keys.LAST_VIEWED_DIARY_DATE],
            diaryShowWeekNumber = prefs[Keys.DIARY_SHOW_WEEK_NUMBER] ?: true,
            diaryPageFlipAnimation = prefs[Keys.DIARY_PAGE_FLIP_ANIMATION] ?: true,
            diaryPageFlipHaptic = prefs[Keys.DIARY_PAGE_FLIP_HAPTIC] ?: true,
            defaultCourt = prefs[Keys.DEFAULT_COURT] ?: "",
            defaultCaseType = prefs[Keys.DEFAULT_CASE_TYPE] ?: CaseType.CIVIL,
            showDisposedInSearch = prefs[Keys.SHOW_DISPOSED_IN_SEARCH] ?: true,
            hearingRemindersEnabled = prefs[Keys.HEARING_REMINDERS_ENABLED] ?: false,
            reminderDayBefore = prefs[Keys.REMINDER_DAY_BEFORE] ?: true,
            reminderMorningOf = prefs[Keys.REMINDER_MORNING_OF] ?: false,
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.key }
    }

    suspend fun setAccentStyle(style: AccentStyle) {
        dataStore.edit { it[Keys.ACCENT_STYLE] = style.key }
    }

    suspend fun setTextSize(size: TextSizeOption) {
        dataStore.edit { it[Keys.TEXT_SIZE] = size.key }
    }

    suspend fun setDiaryStartMode(mode: DiaryStartMode) {
        dataStore.edit { it[Keys.DIARY_START_MODE] = mode.key }
    }

    suspend fun setLastViewedDiaryDate(isoDate: String) {
        dataStore.edit { it[Keys.LAST_VIEWED_DIARY_DATE] = isoDate }
    }

    suspend fun setDiaryShowWeekNumber(show: Boolean) {
        dataStore.edit { it[Keys.DIARY_SHOW_WEEK_NUMBER] = show }
    }

    suspend fun setDiaryPageFlipAnimation(enabled: Boolean) {
        dataStore.edit { it[Keys.DIARY_PAGE_FLIP_ANIMATION] = enabled }
    }

    suspend fun setDiaryPageFlipHaptic(enabled: Boolean) {
        dataStore.edit { it[Keys.DIARY_PAGE_FLIP_HAPTIC] = enabled }
    }

    suspend fun setDefaultCourt(court: String) {
        dataStore.edit { it[Keys.DEFAULT_COURT] = court.trim() }
    }

    suspend fun setDefaultCaseType(caseType: String) {
        dataStore.edit { it[Keys.DEFAULT_CASE_TYPE] = caseType }
    }

    suspend fun setShowDisposedInSearch(show: Boolean) {
        dataStore.edit { it[Keys.SHOW_DISPOSED_IN_SEARCH] = show }
    }

    suspend fun setHearingRemindersEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.HEARING_REMINDERS_ENABLED] = enabled }
    }

    suspend fun setReminderDayBefore(enabled: Boolean) {
        dataStore.edit { it[Keys.REMINDER_DAY_BEFORE] = enabled }
    }

    suspend fun setReminderMorningOf(enabled: Boolean) {
        dataStore.edit { it[Keys.REMINDER_MORNING_OF] = enabled }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.APP_LOCK_ENABLED] = enabled }
    }

    suspend fun clearAll() {
        dataStore.edit { it.clear() }
    }

    companion object {
        @Volatile
        private var instance: SettingsRepository? = null

        fun getInstance(context: Context): SettingsRepository {
            return instance ?: synchronized(this) {
                instance ?: SettingsRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}
