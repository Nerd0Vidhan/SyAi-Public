package com.mato.syai.note.ai

import android.content.Context
import dev.ffmpegkit.llama.Llama
import dev.ffmpegkit.llama.LlamaConfig
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal object LocalTextModel {
    private val lock = Mutex()

    suspend fun generate(context: Context, prompt: String, instruction: String, stage: suspend (String) -> Unit = {}): String =
        withContext(Dispatchers.IO) { lock.withLock {
            stage("Preparing bundled model")
            val directory = File(context.noBackupFilesDir, "models").apply { mkdirs() }
            val file = File(directory, "smollm2-135m-2e8040ce.gguf")
            if (file.length() != 105454432L) {
                val temporary = File(directory, "assistant.tmp")
                temporary.outputStream().use { target ->
                    for (part in 1..2) context.assets.open("models/assistant-$part.gguf").use { source -> source.copyTo(target) }
                }
                check(temporary.length() == 105454432L && temporary.renameTo(file)) { "Could not prepare model storage" }
            }
            stage("Loading text model")
            val model = Llama.loadModel(file.absolutePath, LlamaConfig(contextSize = 2048, temperature = 0.2f))
            try {
                stage("Generating on device")
                Llama.complete(model, prompt, instruction, maxTokens = 192).text.trim()
                    .also { require(it.isNotBlank()) { "Model returned an empty response" } }
            } finally { Llama.releaseModel(model) }
        } }
}
