package com.ar.bitstrack.service

import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.ar.bitstrack.MainActivity
import com.ar.bitstrack.NetworkService

class SpeedTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, NetworkService::class.java)
        if (isServiceRunning()) {
            stopService(intent)
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
        }
        updateTile()
    }

    private fun isServiceRunning(): Boolean {
        // Simple check, can be improved with a static state in NetworkService
        return NetworkService.isRunning
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        tile.state = if (isServiceRunning()) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}
