package com.mato.syai.presentation.theme

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mato.syai.ThemeState
import com.mato.syai.data.settings.SettingsDataStore
import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.StateFlow

@HiltViewModel
class ThemeViewModel @Inject constructor(
    settings: SettingsDataStore
) : ViewModel() {

    val themeState: StateFlow<ThemeState?> = combine(
        settings.themeModeFlow,
        settings.paletteFlow
    ) { mode, palette ->
        ThemeState(mode, palette)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        null
    )
}