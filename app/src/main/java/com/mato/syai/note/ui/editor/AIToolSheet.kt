package com.mato.syai.note.ui.editor

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.mato.syai.note.ai.LocalSketch
import com.mato.syai.note.ai.ModelAction
import com.mato.syai.note.ai.ModelWorker
import com.mato.syai.note.domain.local.model.PageData
import java.util.UUID
import java.util.concurrent.TimeUnit

@Composable
fun AIToolSheet(noteId: Long, page: PageData, focusedJob: String?, initialAction: ModelAction = ModelAction.SUMMARY, onInsert: (UUID, String) -> Unit) {
    val context = LocalContext.current
    val work = remember { WorkManager.getInstance(context) }
    val jobs by remember(noteId) { work.getWorkInfosByTagFlow("model-note-$noteId") }
        .collectAsState(initial = emptyList())
    var action by rememberSaveable { mutableStateOf(initialAction) }
    var prompt by rememberSaveable { mutableStateOf("") }
    var images by rememberSaveable { mutableStateOf(false) }
    val linkedAction = jobs.firstOrNull { it.id.toString() == focusedJob }?.tags
        ?.firstOrNull { it.startsWith("action=") }?.substringAfter('=')
    LaunchedEffect(focusedJob, linkedAction) {
        if (linkedAction != null) {
            images = false
            action = ModelAction.valueOf(linkedAction)
        }
    }
    val source = prompt.ifBlank {
        if (action == ModelAction.SUMMARY || action == ModelAction.EXPLAIN)
            page.linearContent.joinToString("\n") { it.value } else ""
    }.trim()
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun enqueue(value: String) {
        val request = OneTimeWorkRequestBuilder<ModelWorker>()
            .addTag("model-note-$noteId").addTag("page=${page.pageId}").addTag("action=${action.name}")
            .setInputData(workDataOf("note" to noteId, "page" to page.pageId, "action" to action.name, "prompt" to value))
            .keepResultsForAtLeast(7, TimeUnit.DAYS).build()
        work.enqueue(request)
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            enqueue(uri.toString())
        }
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!images, { images = false }, { Text("Offline tools") })
            FilterChip(images, { images = true }, { Text("Image generation") })
        }
        if (images) {
            Text("On-device image generation is coming soon.")
        } else {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ModelAction.entries.forEach { item ->
                    FilterChip(action == item, { action = item }, { Text(item.label) })
                }
            }
            if (action == ModelAction.TRACE) {
                Button(onClick = { picker.launch(arrayOf("image/*")) }) { Text("Choose a drawing to trace") }
            } else {
                OutlinedTextField(prompt, { prompt = it }, Modifier.fillMaxWidth(),
                    label = { Text(if (action in listOf(ModelAction.DRAW, ModelAction.SCENE)) "What should I draw?" else "Text or request") },
                    maxLines = 5)
                if (action == ModelAction.SUMMARY || action == ModelAction.EXPLAIN)
                    Text("Leave blank to use this page’s text.")
                if (action == ModelAction.DRAW) {
                    val names = remember { LocalSketch.catalogue(context).keys().asSequence().sorted().joinToString() }
                    Text("Sketch subjects: $names. You can specify ink colors.")
                }
                if (action == ModelAction.SCENE) {
                    Text("Uses your Gemini API key and sends this drawing prompt to Google.")
                }
                val available = action != ModelAction.SCENE || com.mato.syai.BuildConfig.GEMINI_API.isNotBlank()
                if (!available) Text("Configure GEMINI_API to use Gemini drawing.")
                val fits = source.toByteArray().size <= 1500
                if (!fits) Text("Choose a shorter passage (up to 1,500 UTF-8 bytes).")
                Button(onClick = { enqueue(source) }, enabled = source.isNotBlank() && fits && available) { Text(action.label) }
            }
            jobs.sortedByDescending { it.id.toString() == focusedJob }.forEach { job ->
                val pageId = job.tags.firstOrNull { it.startsWith("page=") }?.substringAfter('=') ?: return@forEach
                val task = job.tags.firstOrNull { it.startsWith("action=") }?.substringAfter('=') ?: return@forEach
                val status = when (job.state) {
                    WorkInfo.State.SUCCEEDED -> "Ready"
                    WorkInfo.State.FAILED -> job.outputData.getString("error") ?: "Failed"
                    WorkInfo.State.RUNNING -> job.progress.getString("stage") ?: "Starting"
                    WorkInfo.State.CANCELLED -> "Canceled"
                    else -> "Queued"
                }
                Text("${ModelAction.valueOf(task).label} · $status")
                if (job.state == WorkInfo.State.SUCCEEDED) {
                    val inserted = page.items.any { it.id == job.id.toString() }
                    OutlinedButton({ onInsert(job.id, pageId) }, enabled = !inserted) {
                        Text(if (inserted) "Added" else "Add to original page")
                    }
                }
            }
        }
    }
}
