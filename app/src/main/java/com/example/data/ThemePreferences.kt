package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.HadronThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.hadronPrefs by preferencesDataStore(name = "hadron_preferences")

class ThemePreferences(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_mode")

    val themeMode: Flow<HadronThemeMode> = context.hadronPrefs.data.map { prefs ->
        val raw = prefs[themeKey]
        HadronThemeMode.entries.firstOrNull { it.name == raw } ?: HadronThemeMode.LIGHT
    }

    suspend fun setThemeMode(mode: HadronThemeMode) {
        context.hadronPrefs.edit { prefs ->
            prefs[themeKey] = mode.name
        }
    }
}
