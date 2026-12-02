package com.mato.syai

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.compose.rememberNavController
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.mato.syai.presentation.bottomnavigation.LocalBottomBarVisible
import com.mato.syai.presentation.bottomnavigation.bottomBarSpace
import com.mato.syai.presentation.main.HomeScreen
import com.mato.syai.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test

class HomeTabNavigationTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun bottomSpacingIsScopedToTheVisibleOverlay() {
        compose.setContent {
            Box {
                Box(Modifier.height(bottomBarSpace()).testTag("outside"))
                CompositionLocalProvider(LocalBottomBarVisible provides true) {
                    Box(Modifier.height(bottomBarSpace()).testTag("inside"))
                }
            }
        }
        compose.onNodeWithTag("outside").assertHeightIsEqualTo(0.dp)
        compose.onNodeWithTag("inside").assertHeightIsEqualTo(96.dp)
    }

    @Test
    fun toolsRestoresMoodHistoryAfterSwitchingTabs() {
        compose.setContent { AppTheme { HomeScreen(rememberNavController()) } }

        compose.onNodeWithContentDescription("Dashboard").assertIsSelected()
        compose.onNodeWithContentDescription("Notes").assertIsDisplayed()
        compose.onNodeWithText("Coming Soon").assertIsDisplayed()
        compose.onNodeWithContentDescription("Tools").performClick()
        // The mood grid continuously animates. Drive navigation transitions explicitly.
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(800)
        compose.onNodeWithContentDescription("Tools").assertIsSelected()
        compose.onNodeWithContentDescription("mood_tracker").performClick()
        compose.mainClock.advanceTimeBy(800)
        compose.onNodeWithContentDescription("History").performClick()
        compose.mainClock.advanceTimeBy(800)
        compose.onNodeWithContentDescription("Tools").assertIsSelected()

        compose.onNodeWithContentDescription("AI").performClick()
        compose.mainClock.advanceTimeBy(800)
        compose.onNodeWithContentDescription("AI").assertIsSelected()
        compose.onNodeWithText("Coming Soon").assertIsDisplayed()
        compose.onNodeWithContentDescription("Tools").performClick()
        compose.mainClock.advanceTimeBy(800)
        compose.onNodeWithText("Mood History").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.mainClock.advanceTimeBy(800)
        compose.onNodeWithText("Select Your Mood").assertIsDisplayed()
    }
}
