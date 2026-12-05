package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class AppThemeMode(val label: String) {
    SYSTEM("Sistem"),
    LIGHT("Terang"),
    DARK("Gelap"),
}

private val Context.themeDataStore by preferencesDataStore(name = "dhanpro_ui_prefs")

class ThemePreferenceStore(private val context: Context) {
    private val themeModeKey = stringPreferencesKey("app_theme_mode")
    private val offlineModeKey = booleanPreferencesKey("app_offline_mode_enabled")
    private val dailyReminderEnabledKey = booleanPreferencesKey("daily_reminder_enabled")
    private val dailyReminderHourKey = intPreferencesKey("daily_reminder_hour")
    private val dailyReminderMinuteKey = intPreferencesKey("daily_reminder_minute")
    private val reminderTodoIdsKey = stringSetPreferencesKey("reminder_todo_ids")
    private val hasSeenWelcomeNoticeKey = booleanPreferencesKey("has_seen_welcome_notice")

    val themeModeFlow: Flow<AppThemeMode> = context.themeDataStore.data.map { prefs ->
        val raw = prefs[themeModeKey]
        AppThemeMode.entries.firstOrNull { it.name == raw } ?: AppThemeMode.SYSTEM
    }

    val offlineModeEnabledFlow: Flow<Boolean> = context.themeDataStore.data.map { prefs ->
        prefs[offlineModeKey] ?: false
    }

    val dailyReminderEnabledFlow: Flow<Boolean> = context.themeDataStore.data.map { prefs ->
        prefs[dailyReminderEnabledKey] ?: false
    }

    val dailyReminderHourFlow: Flow<Int> = context.themeDataStore.data.map { prefs ->
        (prefs[dailyReminderHourKey] ?: 8).coerceIn(0, 23)
    }

    val dailyReminderMinuteFlow: Flow<Int> = context.themeDataStore.data.map { prefs ->
        (prefs[dailyReminderMinuteKey] ?: 0).coerceIn(0, 59)
    }

    val reminderTodoIdsFlow: Flow<Set<String>> = context.themeDataStore.data.map { prefs ->
        prefs[reminderTodoIdsKey] ?: emptySet()
    }

    val hasSeenWelcomeNoticeFlow: Flow<Boolean> = context.themeDataStore.data.map { prefs ->
        prefs[hasSeenWelcomeNoticeKey] ?: false
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.themeDataStore.edit { prefs ->
            prefs[themeModeKey] = mode.name
        }
    }

    suspend fun setOfflineModeEnabled(enabled: Boolean) {
        context.themeDataStore.edit { prefs ->
            prefs[offlineModeKey] = enabled
        }
    }

    suspend fun setDailyReminder(enabled: Boolean, hour: Int, minute: Int) {
        context.themeDataStore.edit { prefs ->
            prefs[dailyReminderEnabledKey] = enabled
            prefs[dailyReminderHourKey] = hour.coerceIn(0, 23)
            prefs[dailyReminderMinuteKey] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setTodoReminderEnabled(todoId: String, enabled: Boolean) {
        if (todoId.isBlank()) return
        context.themeDataStore.edit { prefs ->
            val current = prefs[reminderTodoIdsKey] ?: emptySet()
            prefs[reminderTodoIdsKey] = if (enabled) current + todoId else current - todoId
        }
    }

    suspend fun setHasSeenWelcomeNotice(seen: Boolean) {
        context.themeDataStore.edit { prefs ->
            prefs[hasSeenWelcomeNoticeKey] = seen
        }
    }
}
