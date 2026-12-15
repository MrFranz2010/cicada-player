package com.music.spotui.widget

import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.music.spotui.di.SongPlayer

/**
 * Quick Settings tile: play / pause the current song. When nothing has played yet in this
 * process it opens the app instead.
 */
class CicadaTileService : TileService() {
    override fun onStartListening() = update()

    override fun onClick() {
        if (SongPlayer.nowPlaying.value.uri.isBlank()) {
            val open = packageManager.getLaunchIntentForPackage(packageName)
            if (open != null) {
                open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivityAndCollapse(open)
            }
            return
        }
        if (SongPlayer.isPlaying()) SongPlayer.pause(by = "tile") else SongPlayer.play(by = "tile")
        update()
    }

    private fun update() {
        val tile = qsTile ?: return
        tile.label = getString(app.myspoti.engine.R.string.assistant_tile_label)
        tile.state = if (SongPlayer.isPlaying()) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.contentDescription = tile.label
        tile.updateTile()
    }
}
