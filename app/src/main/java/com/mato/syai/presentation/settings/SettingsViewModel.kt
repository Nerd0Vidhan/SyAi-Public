package com.mato.syai.presentation.settings

import com.mato.syai.ui.theme.SyAiPalette
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mato.syai.data.settings.SettingsDataStore
import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsDataStore
) : ViewModel() {

    val mode = settings.themeModeFlow
    val palette = settings.paletteFlow

    fun setMode(mode: ThemeMode) {
        viewModelScope.launch {
            settings.setThemeMode(mode)
        }
    }

    fun setPalette(palette: SyAiPalette) {
        viewModelScope.launch {
            settings.setPalette(palette)
        }
    }
}