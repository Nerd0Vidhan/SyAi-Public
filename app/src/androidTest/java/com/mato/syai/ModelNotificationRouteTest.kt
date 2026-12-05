package com.mato.syai

import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.mato.syai.note.ai.ModelWorker
import org.junit.Rule
import org.junit.Test

class ModelNotificationRouteTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun coldAndWarmLinksOpenTheRequestedNoteAndAction() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        // Synthetic IDs keep this navigation test independent of the user's notes.
        val note = System.currentTimeMillis()
        val ids = mutableListOf<java.util.UUID>()
        fun link(action: String, noteId: Long): android.content.Intent {
            val job = OneTimeWorkRequestBuilder<ModelWorker>()
                .setInputData(workDataOf("action" to action, "prompt" to "a red cat", "page" to "test", "note" to noteId))
                .addTag("model-note-$noteId").addTag("page=test").addTag("action=$action")
                .build()
            ids.add(job.id)
            WorkManager.getInstance(context).enqueue(job).result.get()
            return ModelWorker.openIntent(context, job.id, noteId, "test")
        }
        fun awaitText(text: String) = compose.waitUntil(30000) {
            compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        try {
            ActivityScenario.launch<MainActivity>(link("DRAW", note)).use { scenario ->
                awaitText("Sketch subjects")
                val next = link("PROMPT", note + 1)
                scenario.onActivity { activity ->
                    // ActivityScenario identifies its activity by the original intent during teardown.
                    val launchIntent = activity.intent
                    InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(activity, next)
                    activity.intent = launchIntent
                }
                awaitText("Improve prompt · Ready")
            }
        } finally {
            for (id in ids) {
                WorkManager.getInstance(context).cancelWorkById(id).result.get()
                ModelWorker.resultFile(context, id).delete()
                context.getSystemService(android.app.NotificationManager::class.java)
                    .cancel((id.hashCode() and 0x3fffffff) or 0x40000000)
            }
        }
    }
}
