package com.mato.syai.note.ai

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.util.AtomicFile
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.mato.syai.MainActivity
import com.mato.syai.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.UUID

enum class ModelAction(val label: String, val instruction: String = "") {
    SUMMARY("Summarize", "Summarize the supplied text briefly and accurately."),
    EXPLAIN("Explain", "Explain the supplied text in simple English."),
    PROMPT("Improve prompt", "Rewrite the request as a concise, specific prompt for another model. Preserve the user's constraints. Return the prompt only."),
    PLAN("Create plan", "Write a practical numbered plan for the stated goal. Give three to five specific steps."),
    DIAGRAM("Draw diagram", "Turn the request into a sequence of three to five steps. Write only a short label for each step, one per line, in order."),
    DRAW("Offline sketch"), SCENE("Draw with Gemini"), TRACE("Trace drawing")
}

class ModelWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val action get() = ModelAction.valueOf(requireNotNull(inputData.getString("action")))
    private val channel = "offline_model_jobs"
    private val ongoingId = id.hashCode() and 0x3fffffff

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        manager.createNotificationChannel(NotificationChannel(channel, "Offline model activity", NotificationManager.IMPORTANCE_LOW))
        try {
            stage("Waiting for local model")
            inferenceLock.withLock {
                pruneExpiredResults()
                val prompt = inputData.getString("prompt").orEmpty()
                val output = JSONObject()
                when (action) {
                    ModelAction.DIAGRAM -> {
                        val labels = complete(prompt, action.instruction)
                            .split(Regex("""(?:\r?\n|→|->)+"""))
                            .map { it.trim().removePrefix("- ").replace(Regex("""^\d+[.)]\s*"""), "").take(48) }
                            .filter { it.isNotBlank() }.take(5)
                        require(labels.size >= 2) { "Try describing a process with at least two steps." }
                        output.put("diagram", org.json.JSONArray(labels))
                    }
                    ModelAction.TRACE -> {
                        stage("Tracing colored lines")
                        output.put("lines", LocalSketch.trace(applicationContext, Uri.parse(prompt)))
                    }
                    ModelAction.SCENE -> {
                        stage("Generating scene with Gemini")
                        output.put("lines", LocalSketch.scene(GeminiClient().drawScene(prompt)))
                    }
                    ModelAction.DRAW -> {
                        val catalogue = LocalSketch.catalogue(applicationContext)
                        var names = LocalSketch.subjects(catalogue, prompt)
                        if (names.isEmpty()) {
                            val choices = catalogue.keys().asSequence().joinToString()
                            val plan = complete(prompt, "Choose the closest drawable subject from this list. Return just its name. Choices: $choices")
                            names = LocalSketch.subjects(catalogue, plan)
                        }
                        stage("Drawing strokes")
                        output.put("lines", LocalSketch.draw(catalogue, names, prompt))
                    }
                    else -> output.put("text", complete(prompt, action.instruction))
                }
                val file = AtomicFile(resultFile(applicationContext, id))
                val stream = file.startWrite()
                try {
                    stream.write(output.toString().toByteArray())
                    file.finishWrite(stream)
                } catch (e: Throwable) {
                    file.failWrite(stream)
                    throw e
                }
            }
            finish("Ready to add to the page")
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: LinkageError) {
            failed("This device cannot load the ARM64 inference runtime.")
        } catch (e: Exception) {
            failed(e.localizedMessage ?: "Local generation failed")
        }
    }

    private suspend fun complete(prompt: String, instruction: String): String {
        return LocalTextModel.generate(applicationContext, prompt, instruction, ::stage)
    }

    private fun pruneExpiredResults() {
        val cutoff = System.currentTimeMillis() - java.util.concurrent.TimeUnit.DAYS.toMillis(7)
        val files = applicationContext.noBackupFilesDir.listFiles { file ->
            file.name.startsWith("model-result-") && file.extension == "json" && file.lastModified() < cutoff
        }.orEmpty()
        for (file in files) {
            val job = UUID.fromString(file.name.removePrefix("model-result-").removeSuffix(".json"))
            if (WorkManager.getInstance(applicationContext).getWorkInfoById(job).get() == null) file.delete()
        }
    }

    private suspend fun stage(message: String) {
        val n = notification(message, true)
        setForeground(if (Build.VERSION.SDK_INT >= 34)
            ForegroundInfo(ongoingId, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else ForegroundInfo(ongoingId, n))
        setProgress(workDataOf("stage" to message))
    }

    private fun failed(message: String): Result {
        finish(message.take(240))
        return Result.failure(workDataOf("error" to message.take(240)))
    }

    private fun finish(message: String) {
        if (manager.areNotificationsEnabled()) manager.notify(ongoingId or 0x40000000, notification(message, false))
    }

    private fun notification(message: String, running: Boolean): Notification {
        val intent = openIntent(applicationContext, id, inputData.getLong("note", -1), inputData.getString("page"))
        val open = PendingIntent.getActivity(applicationContext, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return NotificationCompat.Builder(applicationContext, channel)
            .setSmallIcon(R.drawable.syai_mark).setContentTitle(action.label)
            .setContentText(message).setContentIntent(open).setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setOngoing(running).setAutoCancel(!running).setProgress(0, 0, running).build()
    }

    companion object {
        fun openIntent(context: Context, id: UUID, noteId: Long, pageId: String?) =
            Intent(context, MainActivity::class.java).apply {
                data = Uri.parse("syai://model-job/$id")
                putExtra("OPEN_NOTE", true)
                putExtra("NOTE_ID", noteId)
                putExtra("MODEL_PAGE", pageId)
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }

        private val inferenceLock = Mutex()
        fun resultFile(context: Context, id: UUID) = File(context.noBackupFilesDir, "model-result-$id.json")
    }
}
