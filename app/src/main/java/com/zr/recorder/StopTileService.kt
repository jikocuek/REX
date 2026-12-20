package com.zr.recorder

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** Tile Quick Settings: berhenti merekam tanpa ikon apa pun di layar. */
class StopTileService : TileService() {

    override fun onStartListening() {
        refresh()
    }

    @Suppress("DEPRECATION")
    override fun onClick() {
        if (RecorderService.isRecording) {
            startService(Intent(this, RecorderService::class.java).setAction(RecorderService.ACTION_STOP))
        } else {
            val i = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (Build.VERSION.SDK_INT >= 34) {
                startActivityAndCollapse(
                    PendingIntent.getActivity(this, 2, i, PendingIntent.FLAG_IMMUTABLE)
                )
            } else {
                startActivityAndCollapse(i)
            }
        }
    }

    private fun refresh() {
        val t = qsTile ?: return
        val rec = RecorderService.isRecording
        t.state = if (rec) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.label = if (rec) "Berhenti" else "ZR Recorder"
        t.subtitle = if (rec) "Sedang merekam" else "Buka panel"
        t.updateTile()
    }
}
