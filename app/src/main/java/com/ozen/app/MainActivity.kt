package com.ozen.app

import android.Manifest
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.MaterialTheme
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ozen.app.session.ListeningService
import com.ozen.app.session.SessionState
import com.ozen.app.ui.MainScreen
import com.ozen.app.ui.SetupScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onResume() {
        super.onResume()
        val app = application as OzenApp
        app.appScope.launch { app.refreshReadiness() } // packs may have been installed outside Prepare
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as OzenApp
        setContent {
            MaterialTheme {
                val ui by app.controller.ui.collectAsStateWithLifecycle()
                var showSetup by remember { mutableStateOf(false) }
                val active = ui.state != SessionState.IDLE && ui.state != SessionState.STOPPED

                // Keep the screen on while a Session is active (E02-REQ-03).
                DisposableEffect(active) {
                    if (active) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    onDispose { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
                }

                val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
                    if (result[Manifest.permission.RECORD_AUDIO] == true) ListeningService.start(this@MainActivity)
                    else android.widget.Toast.makeText(this@MainActivity, R.string.permission_needed, android.widget.Toast.LENGTH_LONG).show()
                }
                val startSession = {
                    permissions.launch(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS))
                }

                if (showSetup) SetupScreen(app = app, onBack = { showSetup = false })
                else MainScreen(app = app, onStart = startSession, onSettings = { showSetup = true })
            }
        }
    }
}
