package com.mato.syai

import android.app.NotificationManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.mato.syai.note.ai.ModelWorker
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalModelTest {
    @Test fun sceneKeepsCurvesColorsAndPenLifts() {
        val scene = JSONObject("""{"strokes":[
            {"color":"#C06E35","width":2,"path":"M 83 93 C 70 78 76 65 82 58 L 94 69 L 110 67 L 122 55 C 151 91 113 113 83 93 Z M 84 98 C 78 115 80 127 106 132"},
            {"color":"#4079BC","width":3,"path":"M 150 168 C 150 216 69 216 69 168 C 69 120 150 120 150 168 Z"},
            {"color":"#433952","width":2,"path":"M 170 145 L 195 145 M 183 145 L 183 177 C 219 177 219 231 183 231 C 147 231 147 177 183 177 Z"}
        ]}""")
        val lines = com.mato.syai.note.ai.LocalSketch.scene(scene)
        assertEquals(5, lines.length())
        assertEquals(3, (0 until lines.length()).map { lines.getJSONObject(it).getInt("color") }.toSet().size)
        assertTrue(lines.getJSONObject(2).getJSONArray("points").length() > 100)
    }

    @Test fun tracingPreservesInkAndSkipsPaper() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = java.io.File.createTempFile("trace-test", ".png", context.cacheDir)
        val bitmap = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
        try {
            bitmap.eraseColor(android.graphics.Color.WHITE)
            for (i in 0 until 16) bitmap.setPixel(i, 8, android.graphics.Color.RED)
            file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            val lines = com.mato.syai.note.ai.LocalSketch.trace(context, android.net.Uri.fromFile(file))
            assertTrue(lines.length() > 0)
            assertTrue((0 until lines.length()).any { lines.getJSONObject(it).getInt("color") == android.graphics.Color.RED })
        } finally {
            bitmap.recycle()
            file.delete()
        }
    }

    @Test fun bundledWorkersProduceTextAndColoredStrokes() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val manager = WorkManager.getInstance(context)
        for ((action, prompt) in listOf("DRAW" to "a red cat and a blue dog",
            "SUMMARY" to "The library opens at nine. It closes at five.")) {
            val request = OneTimeWorkRequestBuilder<ModelWorker>().setInputData(
                workDataOf("note" to -1L, "page" to "test", "action" to action, "prompt" to prompt)).build()
            val file = ModelWorker.resultFile(context, request.id)
            try {
                manager.enqueue(request)
                val info = withTimeout(180000) {
                    manager.getWorkInfoByIdFlow(request.id).filterNotNull().first { it.state.isFinished }
                }
                assertEquals(info.outputData.toString(), WorkInfo.State.SUCCEEDED, info.state)
                val result = JSONObject(file.readText())
                if (action == "DRAW") {
                    val lines = result.getJSONArray("lines")
                    val colors = (0 until lines.length()).map { lines.getJSONObject(it).getInt("color") }.toSet()
                    assertEquals(setOf(android.graphics.Color.RED, android.graphics.Color.BLUE), colors)
                } else assertTrue(result.getString("text").isNotBlank())
            } finally {
                file.delete()
                context.getSystemService(NotificationManager::class.java)
                    .cancel((request.id.hashCode() and 0x3fffffff) or 0x40000000)
            }
        }
    }
}
