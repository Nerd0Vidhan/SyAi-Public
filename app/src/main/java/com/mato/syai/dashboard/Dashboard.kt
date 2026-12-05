package com.mato.syai.dashboard

import androidx.compose.ui.graphics.luminance
import com.mato.syai.ui.theme.LocalPalette
import com.mato.syai.ui.theme.artworkColors
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.mato.syai.tools.tools
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mato.syai.presentation.bottomnavigation.bottomBarSpace

private enum class Widget(val title: String, val defaultSpan: Int, val accent: ColorScheme.() -> Color, val route: String? = null,
                          val sample: String = "") {
    Mood("Mood journal", 2, { primary }), Notes("Recent notes", 2, { primary }), Create("Quick actions", 1, { tertiary }),
    Usage("Screen time", 2, { secondary }),
    Tasks("Tasks", 0, { tertiary }, "tasks_manager", "3 of 5 tasks complete"),
    Finance("Finance", 0, { secondary }, "finance", "4 expenses recorded"),
    Reminders("Reminders", 0, { primary }, "remainder", "Next · Water the plants"),
    Water("Water tracker", 0, { secondary }, "water_tracker", "4 of 8 glasses"),
    Voice("Voice assistant", 0, { tertiary }, "voice_assistant", "Last used yesterday"),
    Prompts("Prompt box", 0, { primary }, "prompt_box", "2 prompts explored"),
    Steps("Step counter", 0, { secondary }, "step_counter", "4,280 steps"),
    Speech("Speech to voice", 0, { tertiary }, "speech_to_voice", "2 recent sessions")
}

@Composable
internal fun Dashboard(onOpenModule: (String) -> Unit, onNewNote: (Long, String?) -> Unit) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("dashboard_widgets", 0) }
    val widths = remember(prefs) {
        mutableStateMapOf(*Widget.entries.map { it to prefs.getInt(it.name, it.defaultSpan).coerceIn(0, 2) }.toTypedArray())
    }
    var edit by rememberSaveable { mutableStateOf(false) }
    var action by rememberSaveable { mutableStateOf<String?>(null) }
    val shown = Widget.entries.filter { widths.getValue(it) > 0 }
    LazyVerticalGrid(columns = GridCells.Fixed(2), modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 24.dp, bottom = bottomBarSpace() + 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.padding(start = 2.dp, bottom = 4.dp)) {
                Text("Your space.", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(6.dp))
                val dark = MaterialTheme.colorScheme.background.luminance() < .5f
                Text("${LocalPalette.current.displayName} · ${if (dark) "Dark" else "Light"}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
        items(shown, key = { it.name }, span = { GridItemSpan(widths.getValue(it)) }) { widget ->
            if (widget == Widget.Mood) {
                MoodWidget { onOpenModule("mood_tracker") }
                return@items
            }
            if (widget == Widget.Notes) {
                RecentNotes { onOpenModule("notes") }
                return@items
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(widget.title, color = widget.accent(MaterialTheme.colorScheme), fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium)
                when (widget) {
                    Widget.Create -> QuickActions { action = it.name }
                    Widget.Usage -> ScreenTimeContent { onOpenModule("digital_wellbeing") }
                    else -> {
                        tools.firstOrNull { it.route == widget.route }?.let {
                            Image(painterResource(it.id), null, Modifier.size(42.dp), colorFilter = artworkColors())
                        }
                        Text(widget.sample)
                        Text("Sample activity", style = MaterialTheme.typography.labelSmall)
                        TextButton(onClick = { widget.route?.let(onOpenModule) }) { Text("Open", color = widget.accent(MaterialTheme.colorScheme)) }
                    }
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            TextButton(onClick = { edit = true }) { Text("Edit layout") }
        }
        if (shown.isEmpty()) item(span = { GridItemSpan(2) }) { Text("Choose your first widget in Edit layout.") }
    }
    if (edit) AlertDialog(onDismissRequest = { edit = false }, title = { Text("Widget layout") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Choose how many columns each widget uses.", style = MaterialTheme.typography.bodySmall)
                Widget.entries.forEach { widget ->
                    Text(widget.title, Modifier.padding(top = 10.dp), fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Hide", "1 block", "2 blocks").forEachIndexed { span, label ->
                            FilterChip(selected = widths[widget] == span, onClick = {
                                widths[widget] = span
                                prefs.edit().putInt(widget.name, span).apply()
                            }, label = { Text(label) })
                        }
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = { edit = false }) { Text("Done", color = MaterialTheme.colorScheme.primary) } })
    action?.let {
        NewDashboardNote(QuickAction.valueOf(it), onCancel = { action = null }, onCreated = { id, tool ->
            action = null
            onNewNote(id, tool)
        })
    }
}
