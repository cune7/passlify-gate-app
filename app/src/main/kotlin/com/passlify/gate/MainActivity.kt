package com.passlify.gate

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.passlify.gate.ui.DemoControls
import com.passlify.gate.ui.GateApp
import com.passlify.gate.ui.theme.PasslifyGateTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    /** Debug-only launch hooks (`DemoDirector`, `LiveDebugControls`); [DemoControls.None] in release. */
    @Inject
    lateinit var debug: DemoControls

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Dark-only: light status-bar icons on navy, always.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        // An operator working a door should never have to wake the phone between people.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // SEC-G-03: the roster, the scan log and every verdict show attendee names. No screenshots,
        // no screen recording, no Recents thumbnail. Only the debug build's in-memory demo night
        // (fake names, used for store/doc screenshots) is exempt.
        if (!(BuildConfig.DEBUG && debug.demoMode)) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(false)
        }

        if (BuildConfig.DEBUG && savedInstanceState == null) debug.handleLaunch(intent.extras)

        setContent {
            PasslifyGateTheme {
                GateApp()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (BuildConfig.DEBUG) debug.handleLaunch(intent.extras)
    }
}
