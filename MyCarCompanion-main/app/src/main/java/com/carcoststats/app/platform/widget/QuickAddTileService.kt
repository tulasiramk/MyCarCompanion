package com.carcoststats.app.platform.widget

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.carcoststats.app.MainActivity
import com.carcoststats.app.R
import com.carcoststats.app.data.db.CarCostRepository

/**
 * Quick Settings tile for one-tap fuel / charge logging from the notification shade.
 */
class QuickAddTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val tile = qsTile ?: return
        val isElectric = runCatching {
            CarCostRepository.getInstance(applicationContext).state.value.carProfile.fuelType.isElectric
        }.getOrDefault(false)
        tile.label = getString(if (isElectric) R.string.qs_tile_add_charge else R.string.qs_tile_add_fuel)
        tile.state = Tile.STATE_INACTIVE
        tile.updateTile()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            putExtra(MainActivity.EXTRA_QUICK_ACTION, MainActivity.ACTION_ADD_FUEL)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        if (Build.VERSION.SDK_INT >= 34) {
            val pi = PendingIntent.getActivity(
                this,
                101,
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
