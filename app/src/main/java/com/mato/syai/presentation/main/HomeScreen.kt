package com.mato.syai.presentation.main

import android.content.pm.PackageManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.height
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.core.graphics.drawable.toBitmap
import com.mato.syai.presentation.settings.ThemeMode
import com.mato.syai.ui.theme.LocalPalette
import com.mato.syai.ui.theme.launcherComponent
import com.mato.syai.presentation.bottomnavigation.LocalBottomBarVisible
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.mato.syai.presentation.bottomnavigation.BottomFabGroup
import com.mato.syai.presentation.navigation.HomeNavGraph
import com.mato.syai.presentation.navigation.HomeTab
import com.mato.syai.presentation.navigation.homeTab

@Composable
fun HomeScreen(
    parentNavController: NavController
) {
    val bottomNavController = rememberNavController()
    val entry by bottomNavController.currentBackStackEntryAsState()
    val showBottomBar = entry?.destination?.homeTab() != null

    Scaffold(
        topBar = {
            HomeTopBar(bottomNavController,parentNavController)
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            CompositionLocalProvider(LocalBottomBarVisible provides showBottomBar) {
                HomeNavGraph(
                    navController = bottomNavController,
                    onOpenNote = { parentNavController.navigate("note_editor_flow/$it") },
                    onNewNote = { id, action ->
                        parentNavController.navigate("note_editor_flow/$id")
                        action?.let { parentNavController.currentBackStackEntry?.savedStateHandle?.set("dashboardAction", it) }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (showBottomBar) {
                BottomFabGroup(navController = bottomNavController, parentNavController = parentNavController)
            }
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeTopBar(
    navController: NavHostController,
    parentNavController: NavController
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    var expanded by remember { mutableStateOf(false) }

    // Mood selection and history provide their own app bars.
    if (currentRoute == "mood_grid" || currentRoute == "history") return

    val title = when (currentRoute) {
        "finance" -> "Finance"
        "remainder" -> "Reminders & Alarms"
        "tasks_manager" -> "Tasks"
        "voice_assistant" -> "Voice Assistant"
        "digital_wellbeing" -> "Digital Wellbeing"
        "step_counter" -> "Step Counter"
        "speech_to_voice" -> "Speech to Voice"
        "water_tracker" -> "Water Tracker"
        "prompt_box" -> "Prompt Box"
        else -> (navBackStackEntry?.destination?.homeTab() ?: HomeTab.Dashboard).label
    }

    TopAppBar(
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HeaderAppIcon()
                Spacer(Modifier.width(10.dp))
                VerticalDivider(Modifier.height(24.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.width(10.dp))
                AnimatedContent(
                    targetState = title,
                    transitionSpec = {
                        (slideInVertically { it / 3 } + fadeIn(tween(180))) togetherWith
                            (slideOutVertically { -it / 3 } + fadeOut(tween(120)))
                    },
                    label = "Section title"
                ) { label ->
                    Text(label, color = MaterialTheme.colorScheme.onSurface, fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold)
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(MaterialTheme.colorScheme.background),
        actions = {

            IconButton(onClick = { expanded = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = "Menu")
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {

                DropdownMenuItem(
                    text = { Text("Settings") },
                    onClick = {
                        expanded = false
                        parentNavController.navigate("settings")
                    }
                )
            }
        }
    )
}
@Composable
private fun HeaderAppIcon() {
    val context = LocalContext.current
    val palette = LocalPalette.current
    val mode = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) ThemeMode.DARK else ThemeMode.LIGHT
    val size = 32.dp
    val pixels = with(LocalDensity.current) { size.roundToPx() }
    val icon = remember(context, palette, mode, pixels) {
        val info = context.packageManager.getActivityInfo(
            launcherComponent(context, palette, mode), PackageManager.MATCH_DISABLED_COMPONENTS
        )
        context.getDrawable(info.iconResource)!!.toBitmap(pixels, pixels).asImageBitmap()
    }
    Image(icon, contentDescription = "SyAi app icon", modifier = Modifier.size(size))
}
