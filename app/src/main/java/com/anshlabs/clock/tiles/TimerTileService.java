// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.tiles;

import static android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP;
import static android.content.Intent.FLAG_ACTIVITY_NEW_TASK;
import static com.anshlabs.clock.DeskClockApplication.getDefaultSharedPreferences;
import static com.anshlabs.clock.uidata.UiDataModel.Tab.TIMERS;

import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

import com.anshlabs.clock.DeskClock;
import com.anshlabs.clock.R;
import com.anshlabs.clock.data.DataModel;
import com.anshlabs.clock.data.SettingsDAO;
import com.anshlabs.clock.data.Timer;
import com.anshlabs.clock.uidata.UiDataModel;
import com.anshlabs.clock.utils.SdkUtils;

import java.util.List;

@RequiresApi(api = Build.VERSION_CODES.N)
public class TimerTileService extends TileService {

    @Override
    public void onTileAdded() {
        super.onTileAdded();
        updateTile(getQsTile());
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    @Override
    public void onClick() {
        super.onClick();

        final Intent intent = new Intent(this, DeskClock.class)
            .addFlags(FLAG_ACTIVITY_NEW_TASK)
            .addFlags(FLAG_ACTIVITY_CLEAR_TOP);

        UiDataModel.getUiDataModel().setSelectedTab(TIMERS);

        if (SdkUtils.isAtLeastAndroid14()) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE));
        } else {
            //noinspection deprecation
            startActivityAndCollapse(intent);
        }
    }

    @Override
    public void onStartListening() {
        super.onStartListening();

        updateTile(getQsTile());
    }

    public void onStopListening() {
        super.onStopListening();

        updateTile(getQsTile());
    }

    private void updateTile(@Nullable Tile tile) {
        if (tile == null) {
            return;
        }

        SharedPreferences prefs = getDefaultSharedPreferences(this);
        if (!SettingsDAO.isTimerTabVisible(prefs)) {
            tile.setState(Tile.STATE_UNAVAILABLE);
            if (SdkUtils.isAtLeastAndroid10()) {
                tile.setSubtitle(null);
            }

            tile.updateTile();
            return;
        }

        List<Timer> timerList = DataModel.getDataModel().getTimers();
        final int count = timerList.size();
        boolean isTimerRunningOrPaused = false;

        for (Timer timer : timerList) {
            if (timer.isRunning() || timer.isPaused()) {
                isTimerRunningOrPaused = true;
                break;
            }
        }

        if (timerList.isEmpty() || !isTimerRunningOrPaused) {
            tile.setState(Tile.STATE_INACTIVE);
        } else {
            tile.setState(Tile.STATE_ACTIVE);
        }

        if (SdkUtils.isAtLeastAndroid10()) {
            tile.setSubtitle(getString(R.string.timers_in_use, count));
        }

        tile.updateTile();
    }
}
