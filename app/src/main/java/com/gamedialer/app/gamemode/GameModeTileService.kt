package com.gamedialer.app.gamemode

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class GameModeTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        GameModePrefs.init(this)
        GameModePrefs.syncAutoGameModeFromUsageStats(this)
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        GameModePrefs.init(this)
        val next = !GameModePrefs.settings.value.isGameModeEnabled
        GameModePrefs.setGameModeEnabled(this, next)
        updateTile()
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        val enabled = GameModePrefs.settings.value.isGameModeEnabled
        tile.state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.subtitle = if (enabled) "Banner Only ON" else "Normal"
        tile.updateTile()
    }
}
