package com.mato.syai

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.mato.syai.ui.theme.syncLauncherIcon
import com.mato.syai.ui.theme.SyAiPalette
import com.mato.syai.presentation.theme.ThemeViewModel
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.SideEffect
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.luminance
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.navigation.compose.rememberNavController
import com.mato.syai.presentation.navigation.AppNavGraph
import com.mato.syai.presentation.settings.ThemeMode
import com.mato.syai.ui.theme.AppTheme
import com.mato.syai.utils.GlobalSnackbarState
import com.mato.syai.utils.LocalGlobalSnackbar
import com.mato.syai.utils.CustomUndoSnackbar
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.remember
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val themeViewModel by viewModels<ThemeViewModel>()
    private val notificationIntent = androidx.compose.runtime.mutableStateOf<Intent?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        notificationIntent.value = intent
    }

    override fun onStop() {
        super.onStop()
        // Some launchers close the foreground task when its previous icon is disabled.
        // Apply the saved appearance in Compose immediately, and change the icon after leaving.
        if (!isChangingConfigurations) {
            themeViewModel.themeState.value?.let { selected ->
                syncLauncherIcon(applicationContext, selected.palette, selected.themeMode)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) notificationIntent.value = intent
        WindowCompat.setDecorFitsSystemWindows(window, false)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    if (!Environment.isExternalStorageManager()) {
                        val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        context.startActivity(intent)
                    }
                }
            }
            val theme by themeViewModel.themeState.collectAsState()
            val selected = theme ?: return@setContent
            AppTheme(selected.palette, selected.themeMode) {
                val lightBars = MaterialTheme.colorScheme.background.luminance() > 0.5f
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = lightBars
                        isAppearanceLightNavigationBars = lightBars
                    }
                }
                val navController = rememberNavController()
                val globalSnackbarState = remember { GlobalSnackbarState() }

                // Handle notification intent
                LaunchedEffect(notificationIntent.value) {
                    val request = notificationIntent.value ?: return@LaunchedEffect
                    if (!request.getBooleanExtra("OPEN_NOTE", false)) return@LaunchedEffect
                    val noteId = request.getLongExtra("NOTE_ID", -1)
                    if (noteId < 0) return@LaunchedEffect
                    val entry = navController.currentBackStackEntry
                    if (entry?.destination?.route != "note_editor/{noteId}" || entry.arguments?.getLong("noteId") != noteId) {
                        navController.navigate("note_editor_flow/$noteId")
                    }
                    request.getStringExtra("MODEL_PAGE")?.let { page ->
                        navController.currentBackStackEntry?.savedStateHandle?.set("modelTarget", listOf(page, request.data?.lastPathSegment.orEmpty()))
                    }
                    notificationIntent.value = null
                }

                CompositionLocalProvider(LocalGlobalSnackbar provides globalSnackbarState) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AppNavGraph(navController = navController)
                        
                        CustomUndoSnackbar(
                            state = globalSnackbarState,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 64.dp)
                        )
                    }
                }
            }

        }
    }
}

data class ThemeState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val palette: SyAiPalette = SyAiPalette.ROYAL_ECLIPSE
)