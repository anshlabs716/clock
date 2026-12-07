// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.tiles

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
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
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.provider.AlarmInstance
import com.anshlabs.clock.uidata.UiDataModel
import com.anshlabs.clock.uidata.UiDataModel.Tab.ALARMS
import com.anshlabs.clock.utils.AlarmUtils
import com.anshlabs.clock.utils.SdkUtils

@RequiresApi(api = Build.VERSION_CODES.N)
class AlarmTileService : TileService() {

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

        UiDataModel.getUiDataModel().setSelectedTab(ALARMS)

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

        val appContext: Context = applicationContext
        val prefs: SharedPreferences = getDefaultSharedPreferences(appContext)

        AppExecutors.getDiskIO().execute {
            if (!SettingsDAO.isAlarmTabVisible(prefs)) {
                AppExecutors.getMainThread().post {
                    tile.setState(Tile.STATE_UNAVAILABLE)

                    if (SdkUtils.isAtLeastAndroid10()) {
                        tile.setSubtitle(null)
                    }

                    tile.updateTile()
                }
                return@execute
            }

            val nextAlarm = AlarmInstance.getNextFiringAlarm(appContext)

            val nextAlarmText = if (nextAlarm != null) AlarmUtils.getNextAlarm(appContext) else null

            AppExecutors.getMainThread().post {
                if (nextAlarm == null) {
                    tile.setState(Tile.STATE_INACTIVE)
                    if (SdkUtils.isAtLeastAndroid10()) {
                        tile.setSubtitle(appContext.getString(R.string.no_scheduled_alarms))
                    }
                } else {
                    tile.setState(Tile.STATE_ACTIVE)
                    if (SdkUtils.isAtLeastAndroid10()) {
                        tile.setSubtitle(nextAlarmText)
                    }
                }

                tile.updateTile()
            }
        }
    }
}
