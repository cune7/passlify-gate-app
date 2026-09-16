package com.passlify.gate

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.passlify.gate.demo.DemoEventResolver
import com.passlify.gate.ui.GateApp
import com.passlify.gate.ui.theme.PasslifyGateTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // An operator working a door should never have to wake the phone between people.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setContent {
            PasslifyGateTheme {
                GateApp(demoCode = if (BuildConfig.DEBUG) DemoEventResolver.DEMO_CODE else null)
            }
        }
    }
}
