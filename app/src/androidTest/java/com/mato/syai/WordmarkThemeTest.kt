package com.mato.syai

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import com.mato.syai.presentation.settings.ThemeMode
import com.mato.syai.ui.theme.AppTheme
import com.mato.syai.ui.theme.SyAiPalette
import com.mato.syai.ui.theme.SyAiWordmark
import com.mato.syai.ui.theme.syAiColorScheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class WordmarkThemeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun wordmarkRecolorsWhenTheAppearanceChanges() {
        val palette = mutableStateOf(SyAiPalette.ROYAL_ECLIPSE)
        val mode = mutableStateOf(ThemeMode.LIGHT)
        compose.setContent {
            AppTheme(palette.value, mode.value) { SyAiWordmark(Modifier.size(110.dp, 60.dp)) }
        }
        fun checkLogo() {
            val bitmap = compose.onNodeWithContentDescription("SyAi").captureToImage().asAndroidBitmap()
            val expected = syAiColorScheme(palette.value, mode.value == ThemeMode.DARK).primary.toArgb()
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            val inkPixels = pixels.count { it == expected }
            assertTrue("Expected tinted letters with open space between strokes", inkPixels in 21..(pixels.size / 3))
        }
        checkLogo()
        compose.runOnIdle {
            palette.value = SyAiPalette.FOREST_SANCTUARY
            mode.value = ThemeMode.DARK
        }
        checkLogo()
    }
}
