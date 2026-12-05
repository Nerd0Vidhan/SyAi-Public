package com.mato.syai.dashboard

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mato.syai.note.ai.LocalTextModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private data class CheckIn(val mood: String, val score: Int, val comment: String)
private val sampleWeek = listOf(
    CheckIn("Low", 2, "A packed day. I missed my walk."),
    CheckIn("Calm", 4, "Took a quiet walk after work."),
    CheckIn("Tired", 2, "Stayed up finishing my project."),
    CheckIn("Okay", 3, "Made some space for lunch outside."),
    CheckIn("Calm", 4, "Evening walk with a friend."),
    CheckIn("Happy", 5, "Walked by the lake after work."),
    CheckIn("Happy", 5, "Rested well and went outside.")
)
private val sampleMonth = List(23) { i ->
    if (i % 3 == 0) CheckIn("Happy", 5, "Had lunch with friends.")
    else CheckIn("Okay", 3, "A steady day at home.")
} + sampleWeek

@Composable
internal fun Chart(values: List<Float>, color: Color, description: String, ceiling: Float = values.maxOrNull() ?: 1f) {
    Row(Modifier.fillMaxWidth().height(58.dp).semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(if (values.size > 10) 1.dp else 4.dp),
        verticalAlignment = Alignment.Bottom) {
        values.forEach { value ->
            Spacer(Modifier.weight(1f).fillMaxHeight((value / ceiling.coerceAtLeast(1f)).coerceIn(.025f, 1f))
                .background(color, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)))
        }
    }
}

@Composable
internal fun MoodWidget(open: () -> Unit) {
    var days by rememberSaveable { mutableIntStateOf(7) }
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
        val entries = sampleMonth.takeLast(days)
        val average = entries.map { it.score }.average()
        val period = "Last $days days"
        Surface(shape = RoundedCornerShape(20.dp), color = colors.surface, onClick = open) {
            BoxWithConstraints(Modifier.fillMaxWidth().padding(14.dp)) {
                val barWidth = (maxWidth / entries.size * .62f).coerceAtMost(26.dp)
                val compact = maxWidth < 200.dp
                Column {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Mood journal", Modifier.weight(1f), fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.titleSmall)
                        if (!compact) Text("%.1f / 5".format(average), color = colors.tertiary,
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    }
                    var choosePeriod by remember { mutableStateOf(false) }
                    Box {
                        Text(period, Modifier.clickable { choosePeriod = true }, color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall)
                        DropdownMenu(choosePeriod, { choosePeriod = false }) {
                            listOf(7, 30).forEach { count ->
                                DropdownMenuItem(text = { Text("Last $count days") },
                                    onClick = { days = count; choosePeriod = false })
                            }
                        }
                    }
                    if (compact) Text("%.1f / 5".format(average), color = colors.tertiary)
                    Row(Modifier.fillMaxWidth().height(84.dp).semantics { contentDescription = "$period, average %.1f out of 5".format(average) },
                        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                        entries.forEachIndexed { index, entry ->
                            val height by animateFloatAsState(entry.score / 5f, label = "Mood score")
                            Spacer(Modifier.width(barWidth)
                                .fillMaxHeight(height).background(if (index == entries.lastIndex) colors.tertiary else colors.primary,
                                    RoundedCornerShape(if (days == 7) 7.dp else 2.dp)))
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (days == 7) "Mon" else "Day 1", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                        Text("Today", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        key(days) {
            var reflection by rememberSaveable { mutableStateOf<String?>(null) }
            var busy by remember { mutableStateOf(false) }
            var error by remember { mutableStateOf(false) }
            val scope = rememberCoroutineScope()
            val context = LocalContext.current.applicationContext
            Surface(shape = RoundedCornerShape(18.dp), color = colors.surface,
                enabled = !busy, onClick = {
                busy = true
                error = false
                scope.launch {
                    try {
                        val prompt = entries.joinToString("\n") { "${it.mood}: ${it.comment}" }
                        reflection = LocalTextModel.generate(context, prompt,
                            "Summarize these sample mood and journal entries in one kind, specific sentence. Describe an observed pattern. Avoid diagnoses or advice.")
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { error = true }
                    catch (_: LinkageError) { error = true }
                    finally { busy = false }
                }
            }) {
                Column(Modifier.fillMaxWidth().animateContentSize().heightIn(min = 76.dp).padding(14.dp)) {
                    Text(if (busy) "Reflecting…" else "AI reflection", color = colors.tertiary,
                        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(reflection ?: if (days == 7) "Evening walks appear in happier entries."
                        else "Lunch with friends stood out among the quieter days at home.",
                        color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    if (error) Text("The on-device summary is unavailable.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
