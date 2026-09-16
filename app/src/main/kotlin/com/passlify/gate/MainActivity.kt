package com.passlify.gate

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.passlify.gate.demo.DemoTicketManifest
import com.passlify.gate.ui.scanner.ScanSession
import com.passlify.gate.ui.scanner.ScannerScreen
import com.passlify.gate.ui.theme.PasslifyGateTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var session: ScanSession

    /** ⚠️ GATE-T1 only — supplies the demo tokens behind the debug scan buttons. */
    @Inject lateinit var demoManifest: DemoTicketManifest

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // An operator working a door should never have to wake the phone between people.
        // Held for the whole activity because the scanner is effectively the whole app;
        // revisit if the roster becomes somewhere people linger (P2).
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setContent {
            PasslifyGateTheme {
                ScannerScreen(
                    session = session,
                    debugTokens = if (BuildConfig.DEBUG) demoManifest.demoTokens else emptyList(),
                )
            }
        }
    }
}
