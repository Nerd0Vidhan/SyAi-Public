package com.mato.syai.data.settings

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.mato.syai.presentation.settings.ThemeMode
import com.mato.syai.ui.theme.SyAiPalette
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("settings")

class SettingsDataStore(private val context: Context) {

    companion object {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PALETTE = stringPreferencesKey("palette")
    }

    val themeModeFlow: Flow<ThemeMode> =
        context.dataStore.data.map { prefsMode ->
            ThemeMode.entries.firstOrNull { it.name == prefsMode[THEME_MODE] } ?: ThemeMode.SYSTEM
        }

    val paletteFlow: Flow<SyAiPalette> =
        context.dataStore.data.map {
            SyAiPalette.fromId(it[PALETTE])
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit {
            it[THEME_MODE] = mode.name
        }
    }

    suspend fun setPalette(palette: SyAiPalette) {
        context.dataStore.edit {
            it[PALETTE] = palette.id
        }
    }
}