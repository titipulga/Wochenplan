package de.wochenplan.app.data.repository

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import de.wochenplan.app.data.model.AppSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(
    name = "settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class SettingsRepository(private val context: Context) {
    val settings: Flow<AppSettings> = context.dataStore.data.map(::read)

    suspend fun current(): AppSettings = settings.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val new = transform(read(prefs))
            prefs[VACATION] = new.vacationMode
            prefs[WEEKEND] = new.showWeekend
            prefs[GRID_START] = new.gridStartMinute
            prefs[GRID_END] = new.gridEndMinute
            prefs[COMPACT] = new.compactMode
        }
    }

    private fun read(prefs: Preferences): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            vacationMode = prefs[VACATION] ?: defaults.vacationMode,
            showWeekend = prefs[WEEKEND] ?: defaults.showWeekend,
            gridStartMinute = prefs[GRID_START] ?: defaults.gridStartMinute,
            gridEndMinute = prefs[GRID_END] ?: defaults.gridEndMinute,
            compactMode = prefs[COMPACT] ?: defaults.compactMode,
        )
    }

    private companion object {
        val VACATION = booleanPreferencesKey("vacation_mode")
        val WEEKEND = booleanPreferencesKey("show_weekend")
        val GRID_START = intPreferencesKey("grid_start_minute")
        val GRID_END = intPreferencesKey("grid_end_minute")
        val COMPACT = booleanPreferencesKey("compact_mode")
    }
}
