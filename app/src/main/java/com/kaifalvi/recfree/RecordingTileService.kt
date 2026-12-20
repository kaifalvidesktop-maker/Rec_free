package com.kaifalvi.recfree

import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.SystemClock
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * Quick Settings tile. Android's TileService API only exposes a single
 * onClick() callback per tap — there is no native "double tap" event and
 * no way to render custom views inside the QS panel itself. Double-tap is
 * therefore detected here by measuring the gap between consecutive taps.
 *
 * Long-press on a tile is reserved by Android for opening the tile's
 * "App Info" screen and cannot be intercepted or repurposed by any app.
 */
class RecordingTileService : TileService() {

    private var lastTapTimeMs: Long = 0L

    override fun onClick() {
        super.onClick()
        val now = SystemClock.elapsedRealtime()
        val gap = now - lastTapTimeMs

        if (gap in 1..DOUBLE_TAP_WINDOW_MS) {
            // Second tap arrived inside the window -> treat as double tap.
            lastTapTimeMs = 0L
            openRadialMenu()
        } else {
            // First tap, or taps too far apart -> treat as single tap.
            lastTapTimeMs = now
            toggleRecording()
        }
    }

    private fun toggleRecording() {
        val currentlyRecording = qsTile?.state == Tile.STATE_ACTIVE
        if (currentlyRecording) {
            RecordingService.stop(applicationContext)
            setTileState(Tile.STATE_INACTIVE)
        } else {
            // Must go through a real Activity to show Android's own consent
            // dialog — a tile cannot request MediaProjection consent itself.
            val intent = Intent(applicationContext, ConsentTrampolineActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startActivityAndCollapse(
                    android.app.PendingIntent.getActivity(
                        applicationContext, 0, intent,
                        android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
            setTileState(Tile.STATE_ACTIVE)
        }
    }

    private fun openRadialMenu() {
        val intent = Intent(applicationContext, RadialMenuOverlayService::class.java).apply {
            action = RadialMenuOverlayService.ACTION_SHOW
        }
        // The QS panel closes on its own once a tile action fires (Android
        // default behavior); the overlay appears right after, near the top
        // of the screen, so it reads as a continuation of the tile.
        startService(intent)
    }

    private fun setTileState(state: Int) {
        qsTile?.let { tile ->
            tile.state = state
            tile.icon = Icon.createWithResource(applicationContext, R.drawable.ic_recfree_tile)
            tile.label = if (state == Tile.STATE_ACTIVE) "Recording" else "RecFree"
            tile.updateTile()
        }
    }

    override fun onStartListening() {
        super.onStartListening()
        setTileState(Tile.STATE_INACTIVE)
    }

    companion object {
        private const val DOUBLE_TAP_WINDOW_MS = 400L
    }
}
