package com.example.quicksettings

import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.R
import com.example.domain.ListeningMode
import com.example.sync.CompanionSyncBridge

class EclipseTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()
        val snapshot = CompanionSyncBridge.readSnapshot(this)
        val next = when (snapshot.activeMode) {
            ListeningMode.ANC -> ListeningMode.TRANSPARENCY
            ListeningMode.TRANSPARENCY -> ListeningMode.NORMAL
            ListeningMode.NORMAL -> ListeningMode.ANC
        }
        CompanionSyncBridge.dispatchModeFromSurface(this, next)
        updateTileState()
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        val snapshot = CompanionSyncBridge.readSnapshot(this)

        tile.icon = Icon.createWithResource(this, R.drawable.ic_tile_anc)

        val batterySummary = if (snapshot.leftBattery != null && snapshot.rightBattery != null) {
            "L ${snapshot.leftBattery}% R ${snapshot.rightBattery}%"
        } else if (snapshot.leftBattery != null) {
            "L ${snapshot.leftBattery}%"
        } else if (snapshot.rightBattery != null) {
            "R ${snapshot.rightBattery}%"
        } else {
            null
        }

        val connectionDetail = when {
            snapshot.isConnected && batterySummary != null -> batterySummary
            snapshot.isConnected && snapshot.isVirtualDemo -> "Demo active"
            snapshot.isConnected -> "Connected"
            else -> "Standby"
        }

        when (snapshot.activeMode) {
            ListeningMode.ANC -> {
                tile.state = Tile.STATE_ACTIVE
                tile.label = "ANC On"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "Noise Cancel • $connectionDetail"
                }
            }
            ListeningMode.TRANSPARENCY -> {
                tile.state = Tile.STATE_ACTIVE
                tile.label = "Transparency"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "Ambient • $connectionDetail"
                }
            }
            ListeningMode.NORMAL -> {
                tile.state = Tile.STATE_INACTIVE
                tile.label = "ANC Off"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    tile.subtitle = "Passive • $connectionDetail"
                }
            }
        }
        tile.updateTile()
    }
}
