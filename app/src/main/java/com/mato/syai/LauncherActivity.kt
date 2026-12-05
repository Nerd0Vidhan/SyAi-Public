package com.mato.syai

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle

/** Keep the main task independent of the launcher alias that a theme change can disable. */
class LauncherActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(Intent.makeMainActivity(ComponentName(this, MainActivity::class.java)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }
}
