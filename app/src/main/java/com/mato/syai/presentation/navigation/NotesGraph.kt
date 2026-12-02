package com.mato.syai.presentation.navigation

import androidx.compose.runtime.remember
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.mato.syai.note.ui.home.NotesHomeScreen
import com.mato.syai.note.ui.editor.NoteEditorScreen
import com.mato.syai.note.ui.editor.PagePreviewScreen
import com.mato.syai.note.ui.editor.NoteEditorViewModel

internal fun NavGraphBuilder.notesGraph(onOpenNote: (Long) -> Unit) {
    navigation(startDestination = "notes_list", route = HomeTab.Notes.route) {
        composable("notes_list") { NotesHomeScreen(onNoteClick = onOpenNote) }
    }
}

// The editor is full screen and can also be entered from a notification.
internal fun NavGraphBuilder.noteEditorGraph(navController: NavHostController) {
    val noteIdArgument = listOf(navArgument("noteId") { type = NavType.LongType })
    navigation(startDestination = "note_editor/{noteId}", route = "note_editor_flow/{noteId}", arguments = noteIdArgument) {
        composable("note_editor/{noteId}", arguments = noteIdArgument) { backStackEntry ->
            val parentEntry = remember(backStackEntry) {
                navController.getBackStackEntry("note_editor_flow/{noteId}")
            }
            val noteId = requireNotNull(parentEntry.arguments).getLong("noteId")
            val viewModel: NoteEditorViewModel = hiltViewModel(parentEntry)

            NoteEditorScreen(
                noteId = noteId,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                parentNavController = navController
            )
        }
        composable("page_preview/{noteId}", arguments = noteIdArgument) { backStackEntry ->
            val parentEntry = remember(backStackEntry) {
                navController.getBackStackEntry("note_editor_flow/{noteId}")
            }
            val noteId = requireNotNull(parentEntry.arguments).getLong("noteId")
            val viewModel: NoteEditorViewModel = hiltViewModel(parentEntry)

            PagePreviewScreen(
                noteId = noteId,
                onBack = { navController.popBackStack() },
                navController = navController,
                viewModel = viewModel
            )
        }
    }
}
