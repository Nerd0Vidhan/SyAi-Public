package com.mato.syai.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.mato.syai.ui.theme.SyAiPalette
import com.mato.syai.ui.theme.syAiColorScheme

@Composable
fun AppearanceSection(viewModel: SettingsViewModel = hiltViewModel()) {
    val mode by viewModel.mode.collectAsState(initial = ThemeMode.SYSTEM)
    val palette by viewModel.palette.collectAsState(initial = SyAiPalette.ROYAL_ECLIPSE)
    val dark = mode.isDark()
    SettingsSectionHeader("Appearance")
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Display mode", style = MaterialTheme.typography.titleMedium)
            Column(Modifier.selectableGroup()) {
                ThemeMode.entries.forEach { option ->
                    ThemeOption(option.displayName, option == mode, { viewModel.setMode(option) })
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("Color scheme", style = MaterialTheme.typography.titleMedium)
            Column(Modifier.selectableGroup()) {
                SyAiPalette.entries.forEach { option ->
                    val colors = syAiColorScheme(option, dark)
                    ThemeOption(option.displayName, option == palette, { viewModel.setPalette(option) }) {
                        listOf(colors.primary, colors.secondary, colors.tertiary).forEach {
                            Spacer(Modifier.size(14.dp).background(it, CircleShape))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeOption(label: String, selected: Boolean, select: () -> Unit, preview: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = select)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        RadioButton(selected, onClick = null)
        Text(label, Modifier.weight(1f))
        preview()
    }
}
