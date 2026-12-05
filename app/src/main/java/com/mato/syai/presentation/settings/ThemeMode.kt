package com.mato.syai.presentation.settings

enum class ThemeMode(val displayName: String) {
    SYSTEM("Follow system"),
    LIGHT("Light"),
    DARK("Dark");

    @androidx.compose.runtime.Composable
    fun isDark(): Boolean = when (this) {
        SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
        LIGHT -> false
        DARK -> true
    }
}