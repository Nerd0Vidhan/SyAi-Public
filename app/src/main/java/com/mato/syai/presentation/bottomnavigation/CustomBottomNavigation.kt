package com.mato.syai.presentation.bottomnavigation

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.mato.syai.R
import com.mato.syai.presentation.navigation.HomeTab
import com.mato.syai.presentation.navigation.homeTab
import com.mato.syai.presentation.navigation.selectTab

@Composable
fun CustomBottomNavigation(navController: NavController) {
    val entry by navController.currentBackStackEntryAsState()
    val selected = entry?.destination?.homeTab() ?: HomeTab.Dashboard
    Row(
        modifier = Modifier.fillMaxWidth().height(BottomBarHeight)
            .clip(BottomBarCutoutShape()).background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .selectableGroup().padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HomeTab.entries.forEach { tab ->
            if (tab == HomeTab.Tools) Spacer(Modifier.width(64.dp))
            val active = tab == selected
            Box(
                modifier = Modifier.weight(1f).height(56.dp).clip(CircleShape)
                    .selectable(active, role = Role.Tab) { navController.selectTab(tab) },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier.size(44.dp).then(
                        if (active) Modifier.background(MaterialTheme.colorScheme.secondaryContainer, CircleShape) else Modifier
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    when (tab) {
                        HomeTab.Dashboard -> Icon(Icons.Default.Home, tab.label, tint = MaterialTheme.colorScheme.onSurface)
                        HomeTab.Tools -> Icon(Icons.Default.Build, tab.label, tint = MaterialTheme.colorScheme.onSurface)
                        HomeTab.Notes -> Icon(painterResource(R.drawable.ic_tab_notes), tab.label, tint = MaterialTheme.colorScheme.onSurface)
                        HomeTab.Ai -> Icon(painterResource(R.drawable.ic_tab_ai), tab.label, tint = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}
