package com.mato.syai

import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.compose.rememberNavController
import com.mato.syai.note.ui.editor.BetweenPagesInsertBar
import com.mato.syai.presentation.bottomnavigation.BottomFabGroup
import com.mato.syai.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PageSizeAnimationTest {
    @get:Rule val compose = createComposeRule()

    private fun capture(name: String) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        File(context.cacheDir, "$name.png").outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 90, it)
        }
    }

    @Test fun captureHomeFabReference() {
        compose.setContent {
            AppTheme {
                val nav = rememberNavController()
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) { BottomFabGroup(nav, nav) }
            }
        }
        compose.mainClock.autoAdvance = false
        compose.onRoot().performTouchInput { click(Offset(center.x, height - 64.dp.toPx())) }
        compose.mainClock.advanceTimeBy(1100)
        capture("home-fab-open")
    }

    @Test fun expandedSizesAreVisibleBetweenScrollablePages() {
        compose.setContent {
            AppTheme {
                var expanded by remember { mutableStateOf(false) }
                LazyColumn(Modifier.height(300.dp).testTag("pages")) {
                    item {
                        Spacer(Modifier.fillMaxWidth().height(245.dp).background(Color.White))
                        BetweenPagesInsertBar(expanded, { expanded = true }, { expanded = false }, {}, {}, {})
                    }
                    item { Spacer(Modifier.fillMaxWidth().height(245.dp).background(Color.White)) }
                }
            }
        }
        compose.onNodeWithContentDescription("Insert page").performClick()
        listOf("A4", "A3", "Custom").forEach {
            compose.onNodeWithText(it).assertHeightIsAtLeast(56.dp).assertWidthIsAtLeast(56.dp)
        }
        compose.onNodeWithContentDescription("Close page sizes").assertIsDisplayed()
        capture("page-fab-between-pages")
    }

    @Test fun singleTapOpensSizesAndEachChoiceFiresOnce() {
        val choices = mutableListOf<String>()
        compose.setContent {
            AppTheme {
                var expanded by remember { mutableStateOf(false) }
                fun choose(size: String) { choices.add(size); expanded = false }
                BetweenPagesInsertBar(expanded, { expanded = true }, { expanded = false },
                    { choose("A4") }, { choose("A3") }, { choose("Custom") })
            }
        }
        compose.mainClock.autoAdvance = false
        capture("page-fab-closed")
        listOf("A4", "A3", "Custom").forEach { size ->
            compose.onNodeWithContentDescription("Insert page").performClick()
            compose.mainClock.advanceTimeBy(1100)
            compose.onNodeWithContentDescription("Close page sizes").assertIsDisplayed()
            if (size == "A4") capture("page-fab-open")
            compose.onNodeWithText(size).assertIsDisplayed().performClick()
            compose.mainClock.advanceTimeBy(1100)
            compose.onNodeWithText(size).assertDoesNotExist()
        }
        assertEquals(listOf("A4", "A3", "Custom"), choices)
        compose.onNodeWithContentDescription("Insert page").performClick()
        compose.mainClock.advanceTimeBy(480)
        capture("page-fab-mid")
        compose.onNodeWithContentDescription("Close page sizes").performClick()
        compose.mainClock.advanceTimeBy(1100)
        compose.onNodeWithContentDescription("Insert page").assertIsDisplayed()
        assertEquals(3, choices.size)
    }
}
