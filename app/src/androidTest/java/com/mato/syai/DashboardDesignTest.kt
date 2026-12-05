package com.mato.syai

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.rememberNavController
import androidx.test.platform.app.InstrumentationRegistry
import com.mato.syai.presentation.main.HomeScreen
import com.mato.syai.presentation.settings.ThemeMode
import com.mato.syai.ui.theme.AppTheme
import com.mato.syai.ui.theme.SyAiPalette
import java.io.File
import org.junit.Rule
import org.junit.Test

class DashboardDesignTest {
    @get:Rule val compose = createComposeRule()

    @Test fun cosmicEmberDashboardShowsReferenceSectionsAndNavigates() {
        compose.setContent {
            AppTheme(SyAiPalette.COSMIC_EMBER, ThemeMode.LIGHT) {
                Box(Modifier.size(360.dp, 800.dp)) { HomeScreen(rememberNavController()) }
            }
        }
        listOf("Your space.", "Cosmic Ember · Light", "Mood journal", "AI reflection", "Weekend plan", "Studio ideas")
            .forEach { compose.onNodeWithText(it).assertIsDisplayed() }
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        File(context.cacheDir, "cosmic-dashboard.png").outputStream().use {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        compose.onNodeWithContentDescription("Tools").performClick()
        compose.onNodeWithContentDescription("Tools").assertIsSelected()
    }
}
