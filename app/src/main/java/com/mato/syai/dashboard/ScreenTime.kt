package com.mato.syai.dashboard

import android.app.AppOpsManager
import android.app.usage.UsageEvents.Event
import android.app.usage.UsageStatsManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Process
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.mato.syai.presentation.bottomnavigation.bottomBarSpace
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private sealed interface UsageState {
    data object Loading : UsageState
    data object Permission : UsageState
    data object Unavailable : UsageState
    data class Ready(val daily: List<Long>, val apps: List<Pair<String, Long>>) : UsageState
}

private fun readUsage(context: Context): UsageState {
    val ops = context.getSystemService(AppOpsManager::class.java)
    if (ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        != AppOpsManager.MODE_ALLOWED) return UsageState.Permission

    val zone = ZoneId.systemDefault()
    val now = Instant.now()
    val today = now.atZone(zone).toLocalDate()
    fun midnight(day: LocalDate) = day.atStartOfDay(zone).toInstant().toEpochMilli()
    val first = today.minusDays(6)
    val boundaries = (0..7).map { midnight(first.plusDays(it.toLong())) }
    // A lookback establishes the foreground app if its session crossed midnight.
    val events = context.getSystemService(UsageStatsManager::class.java)
        .queryEvents(midnight(first.minusDays(1)), now.toEpochMilli()) ?: return UsageState.Unavailable
    val daily = LongArray(7)
    val apps = mutableMapOf<String, Long>()
    val active = linkedSetOf<Pair<String, String?>>()
    var interactive = true
    var unlocked = true
    var last = boundaries.first()
    var firstObserved: Long? = null

    fun account(end: Long) {
        val pkg = active.lastOrNull()?.first
        if (interactive && unlocked && pkg != null && end > last) {
            for (i in daily.indices) {
                val elapsed = minOf(end, boundaries[i + 1]) - maxOf(last, boundaries[i])
                if (elapsed > 0) {
                    daily[i] += elapsed
                    if (i == 6) apps[pkg] = (apps[pkg] ?: 0) + elapsed
                }
            }
        }
        last = end
    }

    val event = Event()
    while (events.hasNextEvent()) {
        events.getNextEvent(event)
        account(event.timeStamp)
        val activity = event.packageName to event.className
        when (event.eventType) {
            Event.ACTIVITY_RESUMED -> { active.remove(activity); active.add(activity) }
            Event.ACTIVITY_PAUSED, Event.ACTIVITY_STOPPED -> active.remove(activity)
            Event.SCREEN_INTERACTIVE -> interactive = true
            Event.SCREEN_NON_INTERACTIVE -> interactive = false
            Event.KEYGUARD_SHOWN -> unlocked = false
            Event.KEYGUARD_HIDDEN -> unlocked = true
            Event.DEVICE_SHUTDOWN, Event.DEVICE_STARTUP -> active.clear()
        }
        if (firstObserved == null) firstObserved = event.timeStamp
    }
    account(now.toEpochMilli())
    val observed = firstObserved ?: return UsageState.Ready(emptyList(), emptyList())
    val days = daily.indices.filter { boundaries[it + 1] > observed }.map { daily[it] }
    val pm = context.packageManager
    val top = apps.entries.sortedByDescending { it.value }.take(10).map { (pkg, duration) ->
        val name = try {
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (_: android.content.pm.PackageManager.NameNotFoundException) { pkg }
        name to duration
    }
    return UsageState.Ready(days, top)
}

private fun duration(ms: Long): String {
    val minutes = ms / 60_000
    return when {
        minutes >= 60 -> "${minutes / 60}h ${minutes % 60}m"
        ms in 1 until 60_000 -> "<1m"
        else -> "${minutes}m"
    }
}

@Composable
internal fun ScreenTimeContent(details: Boolean = false, onDetails: () -> Unit = {}) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var state by remember { mutableStateOf<UsageState>(UsageState.Loading) }
    var settingsError by remember { mutableStateOf(false) }
    LaunchedEffect(owner, context) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                state = withContext(Dispatchers.IO) {
                    try { readUsage(context.applicationContext) }
                    catch (_: SecurityException) { UsageState.Permission }
                    catch (_: IllegalStateException) { UsageState.Unavailable }
                }
                delay(60_000)
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        when (val value = state) {
            UsageState.Loading -> Text("Reading app usage…")
            UsageState.Unavailable -> Text("Usage history is unavailable right now.")
            UsageState.Permission -> {
                Text("Allow usage access to see time spent in apps on this device.")
                TextButton(onClick = {
                    try { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                    catch (_: ActivityNotFoundException) { settingsError = true }
                }) { Text("Open usage settings", color = MaterialTheme.colorScheme.secondary) }
                if (settingsError) Text("Open Settings and search for Usage access.")
            }
            is UsageState.Ready -> if (value.daily.isEmpty()) {
                Text("Android has no recent usage history yet.")
            } else {
                Text(duration(value.daily.last()), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.secondary)
                Text("Today · foreground app time")
                Text("Daily average ${duration(value.daily.average().toLong())} · ${value.daily.size} days",
                    style = MaterialTheme.typography.bodySmall)
                if (details) Chart(value.daily.map { it.toFloat() }, MaterialTheme.colorScheme.secondary, "Daily usage, oldest to newest")
                if (value.apps.isNotEmpty()) Text("Top apps today", style = MaterialTheme.typography.titleSmall)
                value.apps.take(if (details) 10 else 3).forEach { (name, time) ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        Text(duration(time), style = MaterialTheme.typography.bodySmall)
                    }
                    LinearProgressIndicator(progress = { time.toFloat() / value.apps.first().second },
                        modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.secondary)
                }
                if (!details) TextButton(onClick = onDetails) { Text("Usage details", color = MaterialTheme.colorScheme.secondary) }
            }
        }
    }
}

@Composable
internal fun ScreenTimeDetails() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
        .padding(bottom = bottomBarSpace()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Screen time", style = MaterialTheme.typography.headlineMedium)
        ScreenTimeContent(details = true)
    }
}
