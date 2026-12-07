// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.tiles

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
import android.content.Intent.FLAG_ACTIVITY_NEW_TASK
import android.os.Build
import android.service.quicksettings.TileService

import androidx.annotation.RequiresApi

import com.anshlabs.clock.screensaver.ScreensaverActivity
import com.anshlabs.clock.utils.SdkUtils

@RequiresApi(api = Build.VERSION_CODES.N)
class ScreensaverTileService : TileService() {

    @SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        super.onClick()

        val intent = Intent(this, ScreensaverActivity::class.java)
            .addFlags(FLAG_ACTIVITY_NEW_TASK)
            .addFlags(FLAG_ACTIVITY_CLEAR_TOP)

        if (SdkUtils.isAtLeastAndroid14()) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            //noinspection deprecation
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
