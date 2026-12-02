package com.mato.syai.presentation.bottomnavigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal val BottomBarHeight = 80.dp
internal val BottomBarMargin = 16.dp
internal val LocalBottomBarVisible = staticCompositionLocalOf { false }

// Use for scroll content padding or bottom-aligned controls inside the home shell.
// System navigation insets are handled by the shell separately.
@Composable
internal fun bottomBarSpace(): Dp =
    if (LocalBottomBarVisible.current) BottomBarHeight + BottomBarMargin else 0.dp
