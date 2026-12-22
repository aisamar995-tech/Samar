package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "samar_editz_settings"
)

data class StudioSettings(
    val darkMode: Boolean = false,
    val defaultResolution: String = "1080p",
    val autoSaveDrafts: Boolean = true,
    val showWatermark: Boolean = false,
    val hapticsEnabled: Boolean = true
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val DEFAULT_RESOLUTION = stringPreferencesKey("default_resolution")
        val AUTO_SAVE_DRAFTS = booleanPreferencesKey("auto_save_drafts")
        val SHOW_WATERMARK = booleanPreferencesKey("show_watermark")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
    }

    val settings: Flow<StudioSettings> = context.settingsDataStore.data.map { prefs ->
        StudioSettings(
            darkMode = prefs[Keys.DARK_MODE] ?: false,
            defaultResolution = prefs[Keys.DEFAULT_RESOLUTION] ?: "1080p",
            autoSaveDrafts = prefs[Keys.AUTO_SAVE_DRAFTS] ?: true,
            showWatermark = prefs[Keys.SHOW_WATERMARK] ?: false,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true
        )
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setDefaultResolution(resolution: String) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_RESOLUTION] = resolution }
    }

    suspend fun setAutoSaveDrafts(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_SAVE_DRAFTS] = enabled }
    }

    suspend fun setShowWatermark(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SHOW_WATERMARK] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }
}
