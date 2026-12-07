// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.tiles

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
import android.content.Intent.FLAG_ACTIVITY_NEW_TASK
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

import androidx.annotation.RequiresApi

import com.anshlabs.clock.DeskClock
import com.anshlabs.clock.DeskClockApplication.Companion.getDefaultSharedPreferences
import com.anshlabs.clock.R
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.data.Timer
import com.anshlabs.clock.uidata.UiDataModel
import com.anshlabs.clock.uidata.UiDataModel.Tab.TIMERS
import com.anshlabs.clock.utils.SdkUtils

@RequiresApi(api = Build.VERSION_CODES.N)
class TimerTileService : TileService() {

    override fun onTileAdded() {
        super.onTileAdded()
        updateTile(qsTile)
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        super.onClick()

        val intent = Intent(this, DeskClock::class.java)
            .addFlags(FLAG_ACTIVITY_NEW_TASK)
            .addFlags(FLAG_ACTIVITY_CLEAR_TOP)

        UiDataModel.getUiDataModel().setSelectedTab(TIMERS)

        if (SdkUtils.isAtLeastAndroid14()) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            //noinspection deprecation
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    override fun onStartListening() {
        super.onStartListening()

        updateTile(qsTile)
    }

    override fun onStopListening() {
        super.onStopListening()

        updateTile(qsTile)
    }

    private fun updateTile(tile: Tile?) {
        if (tile == null) {
            return
        }

        val prefs: SharedPreferences = getDefaultSharedPreferences(this)
        if (!SettingsDAO.isTimerTabVisible(prefs)) {
            tile.setState(Tile.STATE_UNAVAILABLE)
            if (SdkUtils.isAtLeastAndroid10()) {
                tile.setSubtitle(null)
            }

            tile.updateTile()
            return
        }

        val timerList: List<Timer> = DataModel.getDataModel().getTimers()
        val count = timerList.size
        var isTimerRunningOrPaused = false

        for (timer in timerList) {
            if (timer.isRunning() || timer.isPaused()) {
                isTimerRunningOrPaused = true
                break
            }
        }

        if (timerList.isEmpty() || !isTimerRunningOrPaused) {
            tile.setState(Tile.STATE_INACTIVE)
        } else {
            tile.setState(Tile.STATE_ACTIVE)
        }

        if (SdkUtils.isAtLeastAndroid10()) {
            tile.setSubtitle(getString(R.string.timers_in_use, count))
        }

        tile.updateTile()
    }
}
