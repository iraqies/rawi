package com.iraqies.rawi.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "rawi_settings")

class SettingsRepository(private val context: Context) {

    data class Settings(
        val theme: String = "system",       // system | light | dark
        val dynamicColor: Boolean = true,
        val targetLanguage: String = "ar",  // ar | en
    )

    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val DYNAMIC = booleanPreferencesKey("dynamic_color")
        val TARGET = stringPreferencesKey("target_language")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { prefs ->
        Settings(
            theme = prefs[Keys.THEME] ?: "system",
            dynamicColor = prefs[Keys.DYNAMIC] ?: true,
            targetLanguage = prefs[Keys.TARGET] ?: "ar",
        )
    }

    suspend fun setTheme(theme: String) {
        context.dataStore.edit { it[Keys.THEME] = theme }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC] = enabled }
    }

    suspend fun setTargetLanguage(code: String) {
        context.dataStore.edit { it[Keys.TARGET] = code }
    }
}
