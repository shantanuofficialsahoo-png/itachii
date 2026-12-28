package com.itachi.android

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.itachi.android.ui.CockpitScreen
import com.itachi.android.ui.ItachiTheme
import com.itachi.android.ui.SettingsScreen

class MainActivity : ComponentActivity() {

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val app = application as ItachiApp
        if (granted) {
            app.kernel.startVoice()
        } else {
            app.kernel.showNotice("Microphone permission is needed to talk to ITACHI.")
        }
    }

    private val notifyPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Request notification permission politely on Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notifyPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        val kernel = (application as ItachiApp).kernel

        setContent {
            ItachiTheme {
                val state by kernel.state.collectAsState()
                var showSettings by remember { mutableStateOf(false) }

                LaunchedEffect(state.openSettingsRequested) {
                    if (state.openSettingsRequested) {
                        showSettings = true
                        kernel.consumeOpenSettings()
                    }
                }

                if (showSettings) {
                    SettingsScreen(
                        kernel = kernel,
                        state = state,
                        onBack = {
                            showSettings = false
                            kernel.refreshAll()
                        }
                    )
                } else {
                    CockpitScreen(
                        kernel = kernel,
                        state = state,
                        onRequestMic = {
                            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                kernel.startVoice()
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        onOpenSettings = { showSettings = true }
                    )
                }
            }
        }
    }
}
