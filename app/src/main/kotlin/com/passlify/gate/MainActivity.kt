package com.passlify.gate

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.passlify.gate.demo.DemoDirector
import com.passlify.gate.ui.GateApp
import com.passlify.gate.ui.theme.PasslifyGateTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import javax.inject.Provider

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    /** Debug-only launch hook (see [DemoDirector]). A Provider so release never constructs it. */
    @Inject
    lateinit var demoDirector: Provider<DemoDirector>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Dark-only: light status-bar icons on navy, always.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        // An operator working a door should never have to wake the phone between people.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        if (BuildConfig.DEBUG && savedInstanceState == null) demoDirector.get().handle(intent)

        setContent {
            PasslifyGateTheme {
                GateApp()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (BuildConfig.DEBUG) demoDirector.get().handle(intent)
    }
}
