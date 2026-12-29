package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeCatalog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.nexusPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "nexus_settings")

class AppPreferences(context: Context) {
    private val dataStore = context.applicationContext.nexusPrefsDataStore

    private object Keys {
        val MANUAL_OFFLINE_MODE = booleanPreferencesKey("manual_offline_mode")
        val SELECTED_VOICE_ID = stringPreferencesKey("selected_voice_id")
        val AUTO_READ_ALOUD = booleanPreferencesKey("auto_read_aloud")
        val THEME_ACCENT_ARGB = intPreferencesKey("theme_accent_argb")
    }

    val manualOfflineMode: Flow<Boolean> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences())
            else throw e
        }
        .map { prefs -> prefs[Keys.MANUAL_OFFLINE_MODE] ?: false }

    val selectedVoiceId: Flow<String> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences())
            else throw e
        }
        .map { prefs -> prefs[Keys.SELECTED_VOICE_ID] ?: VoiceCatalog.defaultVoice.id }

    val autoReadAloud: Flow<Boolean> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences())
            else throw e
        }
        .map { prefs -> prefs[Keys.AUTO_READ_ALOUD] ?: false }

    val themeAccentArgb: Flow<Int> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences())
            else throw e
        }
        .map { prefs -> prefs[Keys.THEME_ACCENT_ARGB] ?: ThemeCatalog.DEFAULT_ACCENT_ARGB }

    suspend fun setManualOfflineMode(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.MANUAL_OFFLINE_MODE] = enabled
        }
    }

    suspend fun setSelectedVoiceId(voiceId: String) {
        dataStore.edit { prefs ->
            prefs[Keys.SELECTED_VOICE_ID] = voiceId
        }
    }

    suspend fun setAutoReadAloud(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.AUTO_READ_ALOUD] = enabled
        }
    }

    suspend fun setThemeAccentArgb(argb: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_ACCENT_ARGB] = argb
        }
    }
}
