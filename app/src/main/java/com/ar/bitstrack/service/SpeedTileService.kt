package com.ar.bitstrack.service

import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.ar.bitstrack.service.NetworkService

class SpeedTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onTileAdded() {
        super.onTileAdded()
        updateTile()
    }

    override fun onStopListening() {
        super.onStopListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        toggleMonitoring()
        updateTile()
    }

    private fun toggleMonitoring() {
        val serviceIntent = Intent(this, NetworkService::class.java)
        if (isServiceRunning()) {
            stopService(serviceIntent)
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent)
            } else {
                startService(serviceIntent)
            }
        }
    }

    private fun isServiceRunning(): Boolean {
        return NetworkService.isRunning
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        tile.state = if (isServiceRunning()) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        // Optional: Update label or icon based on state
        tile.updateTile()
    }
}
