package com.elt7.pingestavel.tile

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import com.elt7.pingestavel.MainActivity
import com.elt7.pingestavel.R
import com.elt7.pingestavel.engine.PingRuntime
import com.elt7.pingestavel.engine.ServicePhase
import com.elt7.pingestavel.service.PingKeepAliveService

class PingTileService : TileService() {

    private val listener: (com.elt7.pingestavel.engine.PingUiState) -> Unit = {
        qsTile?.let { tile ->
            bindTile(tile)
            tile.updateTile()
        }
    }

    override fun onStartListening() {
        super.onStartListening()
        PingRuntime.addListener(listener)
    }

    override fun onStopListening() {
        PingRuntime.removeListener(listener)
        super.onStopListening()
    }

    @android.annotation.SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        super.onClick()
        if (PingRuntime.isActive()) {
            PingKeepAliveService.stop(this)
        } else if (needsNotificationPermission()) {
            val intent = Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val pending = android.app.PendingIntent.getActivity(
                this,
                2,
                intent,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE,
            )
            if (Build.VERSION.SDK_INT >= 34) {
                startActivityAndCollapse(pending)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        } else {
            PingKeepAliveService.start(this)
        }
        qsTile?.let {
            bindTile(it)
            it.updateTile()
        }
    }

    private fun needsNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < 33) return false
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) != PackageManager.PERMISSION_GRANTED
    }

    private fun bindTile(tile: Tile) {
        val state = PingRuntime.state
        val active = state.phase != ServicePhase.STOPPED
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.app_name)
        tile.contentDescription = getString(R.string.app_name)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when (state.phase) {
                ServicePhase.STOPPED -> getString(R.string.tile_stopped)
                ServicePhase.PAUSED_WIFI -> getString(R.string.tile_paused)
                ServicePhase.NO_NETWORK -> getString(R.string.network_none)
                ServicePhase.RUNNING -> {
                    val ping = state.snapshot.currentMs
                    if (ping != null) getString(R.string.tile_ping, ping) else getString(R.string.status_active)
                }
            }
        }
    }

    companion object {
        fun requestUpdate(context: Context) {
            try {
                requestListeningState(
                    context,
                    ComponentName(context, PingTileService::class.java),
                )
            } catch (_: Exception) {
            }
        }
    }
}
