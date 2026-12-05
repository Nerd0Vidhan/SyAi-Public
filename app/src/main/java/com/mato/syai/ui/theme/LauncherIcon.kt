package com.mato.syai.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.mato.syai.presentation.settings.ThemeMode
import java.util.Locale

internal fun launcherComponent(context: Context, palette: SyAiPalette, mode: ThemeMode) =
    ComponentName(context.packageName, "com.mato.syai.launcher.${palette.id}_${mode.name.lowercase(Locale.ROOT)}")

/** Keep one launcher entry active. System-mode aliases use day/night icon resources. */
internal fun syncLauncherIcon(context: Context, palette: SyAiPalette, mode: ThemeMode) {
    val pm = context.packageManager
    val selected = launcherComponent(context, palette, mode)
    val changes = mutableListOf<Pair<ComponentName, Int>>()
    for (candidate in SyAiPalette.entries) {
        for (variant in ThemeMode.entries) {
            val name = launcherComponent(context, candidate, variant)
            val isDefault = candidate == SyAiPalette.ROYAL_ECLIPSE && variant == ThemeMode.SYSTEM
            val enabled = when (pm.getComponentEnabledSetting(name)) {
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> isDefault
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                else -> false
            }
            if (enabled != (name == selected)) {
                val state = if (name == selected) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                            else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                changes += name to state
            }
        }
    }
    if (changes.isEmpty()) return
    if (Build.VERSION.SDK_INT >= 33) {
        pm.setComponentEnabledSettings(changes.map { (name, state) ->
            PackageManager.ComponentEnabledSetting(name, state, PackageManager.DONT_KILL_APP)
        })
    } else {
        changes.sortedBy { it.first != selected }.forEach { (name, state) ->
            pm.setComponentEnabledSetting(name, state, PackageManager.DONT_KILL_APP)
        }
    }
}
