package com.mato.syai

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test
import com.mato.syai.splashScreen.ui.SplashScreen
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

class SplashScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun splashScreen_displaysAnimation_and_callsCallbackAfterDelay() {
        var callbackCalled = false

        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            SplashScreen(onSplashFinished = { callbackCalled = true })
        }

        // Check if the animation is displayed
        composeTestRule.onNodeWithTag("SplashAnimation").assertIsDisplayed()

        composeTestRule.runOnIdle { assertFalse(callbackCalled) }
        composeTestRule.mainClock.advanceTimeBy(2_100)
        composeTestRule.runOnIdle { assertTrue(callbackCalled) }
    }
}
