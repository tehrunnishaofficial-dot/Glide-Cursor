package com.example.service

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.MainActivity
import com.example.data.CursorPreferencesRepository
import com.example.data.PermissionChecker

/**
 * Quick Settings Tile letting users turn GlideCursor on or off from the notification shade.
 */
class CursorTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val repo = CursorPreferencesRepository.getInstance(this)
        val isOn = repo.settingsFlow.value.isCursorEnabled
        if (isOn) {
            CursorForegroundService.stop(this)
        } else {
            val perms = PermissionChecker.checkAll(this)
            if (perms.canShowOverlay) {
                CursorForegroundService.start(this)
            } else {
                val intent = Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val pi = PendingIntent.getActivity(
                        this,
                        10,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    startActivityAndCollapse(pi)
                } else {
                    @Suppress("DEPRECATION")
                    startActivityAndCollapse(intent)
                }
            }
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val enabled = CursorPreferencesRepository.getInstance(this).settingsFlow.value.isCursorEnabled
        tile.state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (enabled) "Active" else "Off"
        }
        tile.updateTile()
    }

    companion object {
        fun requestListeningState(context: Context) {
            runCatching {
                requestListeningState(
                    context,
                    ComponentName(context, CursorTileService::class.java)
                )
            }
        }
    }
}
