package com.mato.syai

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.test.platform.app.InstrumentationRegistry
import com.mato.syai.presentation.settings.ThemeMode
import com.mato.syai.ui.theme.SyAiPalette
import com.mato.syai.ui.theme.syncLauncherIcon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherArtworkTest {
    @Test fun eachAppearanceResolvesToOneAdaptiveLauncherIcon() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setPackage(context.packageName)
        val original = pm.queryIntentActivities(intent, 0).single().activityInfo.name
        try {
            for (palette in SyAiPalette.entries) {
                for (mode in ThemeMode.entries) {
                    syncLauncherIcon(context, palette, mode)
                    val activity = pm.queryIntentActivities(intent, 0).single().activityInfo
                    assertEquals("com.mato.syai.launcher.${palette.id}_${mode.name.lowercase()}", activity.name)
                    assertTrue(activity.loadIcon(pm) is AdaptiveIconDrawable)
                }
            }
        } finally {
            val id = original.substringAfterLast('.')
            syncLauncherIcon(context, SyAiPalette.fromId(id.substringBeforeLast('_')),
                ThemeMode.valueOf(id.substringAfterLast('_').uppercase()))
        }
    }
}
