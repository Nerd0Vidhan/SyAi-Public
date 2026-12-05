package com.mato.syai

import android.content.Intent
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.compose.rememberNavController
import com.mato.syai.presentation.theme.ThemeViewModel
import com.mato.syai.presentation.settings.SettingsScreenPremium
import com.mato.syai.ui.theme.AppTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.mato.syai.data.settings.SettingsDataStore
import com.mato.syai.presentation.settings.ThemeMode
import com.mato.syai.ui.theme.SyAiPalette
import com.mato.syai.ui.theme.launcherComponent
import com.mato.syai.ui.theme.syncLauncherIcon
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test

class SettingsThemeSwitchTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun changingPaletteAndModeFromLauncherKeepsSettingsOpen() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val settings = SettingsDataStore(context)
        val palette = runBlocking { settings.paletteFlow.first() }
        val mode = runBlocking { settings.themeModeFlow.first() }
        val otherPalette = SyAiPalette.entries.first { it != palette }
        val otherMode = if (mode == ThemeMode.LIGHT) ThemeMode.DARK else ThemeMode.LIGHT
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setPackage(context.packageName)
        fun activeEntry() = context.packageManager.queryIntentActivities(launcherIntent, 0).singleOrNull()?.let {
            android.content.ComponentName(context.packageName, it.activityInfo.name)
        }
        fun awaitAlias(selected: SyAiPalette, display: ThemeMode) {
            compose.waitUntil(10_000) {
                activeEntry() == launcherComponent(context, selected, display)
            }
        }
        fun choose(label: String) {
            compose.onNodeWithText(label).performScrollTo().performClick()
        }
        try {
            val entry = requireNotNull(activeEntry())
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val monitor = instrumentation.addMonitor(MainActivity::class.java.name, null, false)
            val activity = try {
                context.startActivity(Intent.makeMainActivity(entry).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                requireNotNull(instrumentation.waitForMonitorWithTimeout(monitor, 20_000)) as MainActivity
            } finally {
                instrumentation.removeMonitor(monitor)
            }
            // Exercise the real Settings UI and activity lifecycle without provisioning a Firebase account.
            instrumentation.runOnMainSync {
                val themes = ViewModelProvider(activity)[ThemeViewModel::class.java]
                activity.setContent {
                    val appearance by themes.themeState.collectAsState()
                    appearance?.let {
                        AppTheme(it.palette, it.themeMode) { SettingsScreenPremium(rememberNavController()) }
                    }
                }
            }
            val automation = instrumentation.uiAutomation
            compose.waitUntil(30_000) {
                if (automation.rootInActiveWindow?.packageName == "com.android.settings") {
                    automation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
                }
                compose.onAllNodesWithText("Display mode").fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
            }
            choose(otherPalette.displayName)
            compose.onNodeWithText(otherPalette.displayName).assertIsSelected()
            choose(otherMode.displayName)
            compose.onNodeWithText(otherMode.displayName).assertIsSelected()
            automation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME)
            awaitAlias(otherPalette, otherMode)
            context.startActivity(Intent.makeMainActivity(requireNotNull(activeEntry())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            compose.waitUntil(10_000) { compose.onAllNodesWithText("Display mode").fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty() }
            choose(mode.displayName)
            choose(palette.displayName)
            compose.onNodeWithText(palette.displayName).assertIsSelected()
        } finally {
            runBlocking {
                settings.setThemeMode(mode)
                settings.setPalette(palette)
            }
            syncLauncherIcon(context, palette, mode)
        }
    }
}
