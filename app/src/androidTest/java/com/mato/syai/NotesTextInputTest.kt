package com.mato.syai

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.mato.syai.note.domain.local.model.TextPayload
import com.mato.syai.note.ui.editor.ManualLinearTextEditor
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NotesTextInputTest {
    @get:Rule val compose = createComposeRule()

    @Test fun disablingTextInteractionRemovesInputAndPassesPageGesturesThrough() {
        val enabled = mutableStateOf(true)
        var selections = 0
        val payload = TextPayload(text = "Existing note")
        compose.setContent {
            Box(Modifier.testTag("text")) {
                ManualLinearTextEditor(payload = payload, widthPoints = 320f,
                    editingEnabled = enabled.value, isSelected = enabled.value,
                    activeStyle = payload.style, onTextChange = { _, _ -> },
                    onSelectionChange = { selections++ })
            }
        }
        compose.onNode(hasSetTextAction()).assertIsFocused()
        compose.runOnIdle { enabled.value = false }
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        val before = compose.runOnIdle { selections }
        compose.onNodeWithTag("text").performTouchInput { click(); longClick(); swipeRight() }
        compose.runOnIdle { assertEquals(before, selections); enabled.value = true }
        compose.onNode(hasSetTextAction()).assertIsFocused()
    }
}
