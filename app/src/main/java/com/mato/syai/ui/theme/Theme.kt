package com.mato.syai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import com.mato.syai.presentation.settings.ThemeMode

internal val LocalPalette = androidx.compose.runtime.staticCompositionLocalOf { SyAiPalette.ROYAL_ECLIPSE }

@Composable
fun AppTheme(
    palette: SyAiPalette = SyAiPalette.ROYAL_ECLIPSE,
    mode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    MaterialTheme(colorScheme = syAiColorScheme(palette, mode.isDark()), typography = AppTypography) {
        androidx.compose.runtime.CompositionLocalProvider(LocalPalette provides palette) {
            Surface(color = MaterialTheme.colorScheme.background, content = content)
        }
    }
}
