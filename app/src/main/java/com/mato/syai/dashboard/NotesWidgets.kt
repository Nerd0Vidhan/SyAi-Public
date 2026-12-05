package com.mato.syai.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mato.syai.note.ai.ModelAction
import com.mato.syai.note.data.local.repository.NoteRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private data class PreviewNote(val title: String, val daysAgo: Long, val text: String)
private val recent = listOf(
    PreviewNote("Studio ideas", 2, "Try a cork board by the desk and a warmer reading light."),
    PreviewNote("Weekend plan", 0, "Walk by the lake, meet Sam for lunch, then finish the first chapter."),
    PreviewNote("Market list", 4, "Tomatoes, basil, sourdough and something for Sunday breakfast.")
).sortedBy { it.daysAgo }

@Composable
internal fun RecentNotes(open: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text("Recent notes", Modifier.padding(start = 2.dp, top = 6.dp, bottom = 4.dp),
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        recent.take(2).forEach { note ->
            Surface(onClick = open, shape = RoundedCornerShape(16.dp), color = colors.surface) {
                Row(Modifier.fillMaxWidth().heightIn(min = 61.dp).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.size(38.dp).background(colors.surfaceVariant, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center) {
                        Icon(androidx.compose.ui.res.painterResource(com.mato.syai.R.drawable.ic_tab_notes),
                            null, Modifier.size(18.dp), tint = colors.primary)
                    }
                    Column {
                        Text(note.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("Edited recently", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

internal enum class QuickAction(val label: String, val tool: ModelAction?) {
    Plan("Quick plan", null), Diagram("Draw diagram", ModelAction.DIAGRAM), AiPlan("Create plan with AI", ModelAction.PLAN)
}

@Composable
internal fun QuickActions(onAction: (QuickAction) -> Unit) {
    val accent = MaterialTheme.colorScheme.tertiary
    QuickAction.entries.forEach { action ->
        Row(Modifier.fillMaxWidth().border(1.dp, accent.copy(alpha = .5f), RoundedCornerShape(10.dp))
            .clickable { onAction(action) }.heightIn(min = 48.dp).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Canvas(Modifier.size(20.dp)) {
                val u = size.minDimension / 20f
                fun line(x: Int, y: Int, ex: Int, ey: Int) =
                    drawLine(accent, Offset(x*u, y*u), Offset(ex*u, ey*u), strokeWidth = 1.5f*u)
                when (action) {
                    QuickAction.Plan -> {
                        drawRect(accent, Offset(3*u, 3*u), Size(14*u, 15*u), style = Stroke(1.5f*u))
                        line(6, 8, 14, 8); line(6, 12, 12, 12)
                    }
                    QuickAction.Diagram -> {
                        line(10, 5, 10, 10); line(4, 10, 16, 10); line(4, 10, 4, 15); line(16, 10, 16, 15)
                        listOf(10 to 3, 4 to 16, 16 to 16).forEach { (x,y) ->
                            drawCircle(accent, 2.4f*u, Offset(x*u, y*u))
                        }
                    }
                    QuickAction.AiPlan -> drawPath(Path().apply {
                        moveTo(10*u, u); lineTo(12*u, 7*u); lineTo(18*u, 10*u); lineTo(12*u, 12*u)
                        lineTo(10*u, 19*u); lineTo(8*u, 12*u); lineTo(2*u, 10*u); lineTo(8*u, 7*u); close()
                    }, accent, style = Stroke(1.5f*u))
                }
            }
            Text(action.label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@HiltViewModel
internal class DashboardNoteViewModel @Inject constructor(private val notes: NoteRepository) : ViewModel() {
    sealed interface Result {
        data object Idle : Result
        data object Creating : Result
        data object Failed : Result
        data class Created(val id: Long) : Result
    }
    private val result = MutableStateFlow<Result>(Result.Idle)
    val state = result.asStateFlow()

    fun create(action: QuickAction) {
        if (!result.compareAndSet(Result.Idle, Result.Creating)) return
        viewModelScope.launch {
            try {
                val id = notes.createNewNote("${action.label} ${UUID.randomUUID().toString().take(8)}", "Root")
                result.value = Result.Created(id)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { result.value = Result.Failed }
        }
    }
    fun clear() { result.value = Result.Idle }
}

@Composable
internal fun NewDashboardNote(action: QuickAction, onCancel: () -> Unit, onCreated: (Long, String?) -> Unit) {
    val vm: DashboardNoteViewModel = hiltViewModel()
    val result by vm.state.collectAsState()
    LaunchedEffect(action) { vm.create(action) }
    LaunchedEffect(result) {
        val done = result as? DashboardNoteViewModel.Result.Created ?: return@LaunchedEffect
        vm.clear()
        onCreated(done.id, action.tool?.name)
    }
    if (result == DashboardNoteViewModel.Result.Failed) {
        val close = { vm.clear(); onCancel() }
        AlertDialog(onDismissRequest = close, title = { Text("Couldn’t create note") },
            text = { Text("Check that SyAi can write to your Documents folder.") },
            confirmButton = { TextButton(onClick = { vm.clear(); vm.create(action) }) { Text("Retry", color = MaterialTheme.colorScheme.primary) } },
            dismissButton = { TextButton(onClick = close) { Text("Close", color = MaterialTheme.colorScheme.primary) } })
    } else {
        AlertDialog(onDismissRequest = {}, title = { Text("Creating note…") },
            text = { LinearProgressIndicator(Modifier.fillMaxWidth()) }, confirmButton = {})
    }
}
