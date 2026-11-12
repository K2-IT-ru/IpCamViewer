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
    private val THEME_KEY = stringPreferencesKey("app_theme_mode")
    private val LAYOUT_KEY = stringPreferencesKey("layout_mode")

    val themeMode: Flow<AppThemeMode> = context.themeDataStore.data.map { prefs ->
        when (prefs[THEME_KEY]) {
            "SYSTEM" -> AppThemeMode.SYSTEM
            "TERMINAL" -> AppThemeMode.TERMINAL
            else -> AppThemeMode.DARK
        }
    }

    val layoutMode: Flow<LayoutMode> = context.themeDataStore.data.map { prefs ->
        when (prefs[LAYOUT_KEY]) {
            "COLUMN3" -> LayoutMode.COLUMN3
            else -> LayoutMode.GRID
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.themeDataStore.edit { prefs ->
            prefs[THEME_KEY] = mode.name
        }
    }

    suspend fun setLayoutMode(mode: LayoutMode) {
        context.themeDataStore.edit { prefs ->
            prefs[LAYOUT_KEY] = mode.name
        }
    }
}
