package com.khaleejilens

import android.Manifest
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.core.app.ActivityCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.Lifecycle
import com.khaleejilens.data.settings.AppSettings
import com.khaleejilens.data.settings.SettingsRepository
import com.khaleejilens.overlay.OverlayCommands
import com.khaleejilens.overlay.OverlayService
import com.khaleejilens.overlay.ScreenCaptureController
import com.khaleejilens.overlay.ScreenCaptureService
import com.khaleejilens.ui.AppRoot
import com.khaleejilens.ui.theme.KhaleejiTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var settingsRepo: SettingsRepository

    private var captureRequested = false

    private val projectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val data = result.data
        if (result.resultCode == RESULT_OK && data != null) {
            ScreenCaptureService.start(this, result.resultCode, data)
            lifecycleScope.launch {
                settingsRepo.setScreenConsent(true)
                delay(600)
                val pending = ScreenCaptureController.takePending()
                if (pending != null) {
                    OverlayService.start(this@MainActivity)
                    delay(700)
                    OverlayCommands.send(pending)
                    moveTaskToBack(true)
                }
            }
        } else {
            ScreenCaptureController.takePending()
            Toast.makeText(this, "Screen capture was declined. You can grant it again any time.", Toast.LENGTH_LONG).show()
        }
        if (captureRequested) {
            captureRequested = false
            finish()
        }
    }

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        handleIntent(intent)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                ScreenCaptureController.requests.collect { launchProjection() }
            }
        }

        setContent {
            val settings by settingsRepo.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
            KhaleejiTheme(mode = settings.themeMode) {
                AppRoot(
                    settings = settings,
                    settingsRepo = settingsRepo,
                    onRequestCapture = ::launchProjection,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_CAPTURE_REQUEST, false) == true) {
            captureRequested = true
            lifecycleScope.launch {
                delay(500)
                launchProjection()
            }
        }
    }

    private fun launchProjection() {
        val manager = getSystemService(MediaProjectionManager::class.java)
        try {
            projectionLauncher.launch(manager.createScreenCaptureIntent())
        } catch (e: Exception) {
            Toast.makeText(this, "Screen capture is unavailable on this device.", Toast.LENGTH_LONG).show()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
    }

    companion object {
        const val EXTRA_CAPTURE_REQUEST = "com.khaleejilens.extra.CAPTURE_REQUEST"
    }
}
