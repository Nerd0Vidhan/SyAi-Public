package com.mato.syai.presentation.navigation

import CuteAnimatedWaterTank
import FinanceTrackerScreen
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.mato.syai.CutePrompts.PromptUI
import com.mato.syai.mood_tracker.moodTrackerGraph
import com.mato.syai.remainder.ReminderAlarmScreen
import com.mato.syai.task_management.TaskManagementScreen
import com.mato.syai.tools.ToolsScreen
import com.mato.syai.voiceAssistant.VoiceAssistantScreen

internal enum class HomeTab(val route: String, val label: String) {
    Dashboard("dashboard", "Dashboard"),
    Notes("notes", "Notes"),
    Tools("tools", "Tools"),
    Ai("ai", "AI")
}

internal fun NavDestination.homeTab(): HomeTab? =
    HomeTab.entries.firstOrNull { tab -> hierarchy.any { it.route == tab.route } }

internal fun NavController.selectTab(tab: HomeTab) {
    if (currentDestination?.homeTab() == tab) return
    navigate(tab.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
internal fun HomeNavGraph(navController: NavHostController, onOpenNote: (Long) -> Unit, modifier: Modifier) {
    NavHost(navController, startDestination = HomeTab.Dashboard.route, modifier = modifier) {
        composable(HomeTab.Dashboard.route) { ComingSoonScreen() }
        notesGraph(onOpenNote)
        toolsGraph(navController)
        composable(HomeTab.Ai.route) { ComingSoonScreen() }
    }
}

private fun NavGraphBuilder.toolsGraph(navController: NavHostController) {
    navigation(startDestination = "tools_list", route = HomeTab.Tools.route) {
        composable("tools_list") {
            ToolsScreen { route ->
                if (route == HomeTab.Notes.route) navController.selectTab(HomeTab.Notes)
                else navController.navigate(route) { launchSingleTop = true }
            }
        }
        moodTrackerGraph(navController)
        composable("finance") { FinanceTrackerScreen() }
        composable("remainder") { ReminderAlarmScreen() }
        composable("tasks_manager") { TaskManagementScreen() }
        composable("prompt_box") { PromptUI() }
        composable("voice_assistant") { VoiceAssistantScreen(hiltViewModel()) }
        composable("water_tracker") { CuteAnimatedWaterTank() }
        composable("digital_wellbeing") { ComingSoonScreen("Digital Wellbeing") }
        composable("step_counter") { ComingSoonScreen("Step Counter") }
        composable("speech_to_voice") { ComingSoonScreen("Speech to Voice") }
    }
}

@Composable
private fun ComingSoonScreen(title: String? = null) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(title?.let { "$it – Coming Soon" } ?: "Coming Soon", color = MaterialTheme.colorScheme.onBackground)
    }
}
