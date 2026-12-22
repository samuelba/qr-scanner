package dev.samuelba.apps.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.samuelba.apps.core.domain.repository.SettingsRepository
import dev.samuelba.apps.core.model.ThemeMode
import dev.samuelba.apps.core.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject

internal class DataStoreSettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {

    override val settings: Flow<UserSettings> = dataStore.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { it.toSettings() }

    override suspend fun update(transform: (UserSettings) -> UserSettings) {
        dataStore.edit { preferences ->
            val updated = transform(preferences.toSettings())
            preferences[Keys.THEME] = updated.themeMode.name
            preferences[Keys.DYNAMIC_COLOR] = updated.dynamicColor
            preferences[Keys.VIBRATE] = updated.vibrateOnScan
            preferences[Keys.BEEP] = updated.beepOnScan
            preferences[Keys.SAVE_HISTORY] = updated.saveHistory
            preferences[Keys.AUTO_COPY] = updated.autoCopy
        }
    }

    private fun Preferences.toSettings(): UserSettings {
        val defaults = UserSettings()
        return UserSettings(
            themeMode = ThemeMode.entries.firstOrNull { it.name == this[Keys.THEME] } ?: defaults.themeMode,
            dynamicColor = this[Keys.DYNAMIC_COLOR] ?: defaults.dynamicColor,
            vibrateOnScan = this[Keys.VIBRATE] ?: defaults.vibrateOnScan,
            beepOnScan = this[Keys.BEEP] ?: defaults.beepOnScan,
            saveHistory = this[Keys.SAVE_HISTORY] ?: defaults.saveHistory,
            autoCopy = this[Keys.AUTO_COPY] ?: defaults.autoCopy,
        )
    }

    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val VIBRATE = booleanPreferencesKey("vibrate_on_scan")
        val BEEP = booleanPreferencesKey("beep_on_scan")
        val SAVE_HISTORY = booleanPreferencesKey("save_history")
        val AUTO_COPY = booleanPreferencesKey("auto_copy")
    }
}
