package com.khaleejilens.tile

import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.khaleejilens.MainActivity
import com.khaleejilens.R
import com.khaleejilens.data.settings.SettingsRepository
import com.khaleejilens.overlay.OverlayService
import com.khaleejilens.overlay.OverlayState
import com.khaleejilens.util.Permissions
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Quick Settings toggle: one tap puts the lens over whatever you are using. */
@AndroidEntryPoint
class TranslateTileService : TileService() {

    @Inject lateinit var settingsRepo: SettingsRepository
    private val scope = MainScope()

    override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    override fun onClick() {
        super.onClick()
        if (!Permissions.canDrawOverlays(this)) {
            openApp()
            return
        }
        scope.launch {
            val running = OverlayState.running.value
            if (running) {
                settingsRepo.setBubble(false)
                OverlayService.stop(this@TranslateTileService)
            } else {
                settingsRepo.setBubble(true)
                OverlayService.start(this@TranslateTileService)
            }
            refresh()
        }
    }

    private fun refresh() {
        val tile = qsTile ?: return
        val active = OverlayState.running.value
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = if (active) "KhaleejiLens on" else "KhaleejiLens"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (active) "Translating the screen" else "Tap to show the lens"
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            tile.icon = Icon.createWithResource(this, R.drawable.ic_tile_lens)
        }
        tile.updateTile()
    }

    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(
                android.app.PendingIntent.getActivity(
                    this,
                    0,
                    intent,
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
                ),
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
