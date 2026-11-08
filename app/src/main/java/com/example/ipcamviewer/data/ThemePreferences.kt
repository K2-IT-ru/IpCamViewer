package com.example.ipcamviewer.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ipcamviewer.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeDataStore by preferencesDataStore("theme_prefs")

class ThemePreferences(private val context: Context) {
    private val KEY = stringPreferencesKey("app_theme_mode")

    val themeMode: Flow<AppThemeMode> = context.themeDataStore.data.map { prefs ->
        when (prefs[KEY]) {
            "SYSTEM" -> AppThemeMode.SYSTEM
            "TERMINAL" -> AppThemeMode.TERMINAL
            else -> AppThemeMode.DARK
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.themeDataStore.edit { prefs ->
            prefs[KEY] = mode.name
        }
    }
}
