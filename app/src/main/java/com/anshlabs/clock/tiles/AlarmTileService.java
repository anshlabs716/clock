// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.tiles;

import static android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP;
import static android.content.Intent.FLAG_ACTIVITY_NEW_TASK;
import static com.anshlabs.clock.DeskClockApplication.getDefaultSharedPreferences;
import static com.anshlabs.clock.uidata.UiDataModel.Tab.ALARMS;

import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

import com.anshlabs.clock.DeskClock;
import com.anshlabs.clock.R;
import com.anshlabs.clock.base.AppExecutors;
import com.anshlabs.clock.data.SettingsDAO;
import com.anshlabs.clock.provider.AlarmInstance;
import com.anshlabs.clock.uidata.UiDataModel;
import com.anshlabs.clock.utils.AlarmUtils;
import com.anshlabs.clock.utils.SdkUtils;

@RequiresApi(api = Build.VERSION_CODES.N)
public class AlarmTileService extends TileService {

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

        UiDataModel.getUiDataModel().setSelectedTab(ALARMS);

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

        Context appContext = getApplicationContext();
        SharedPreferences prefs = getDefaultSharedPreferences(appContext);

        AppExecutors.getDiskIO().execute(() -> {
            if (!SettingsDAO.isAlarmTabVisible(prefs)) {
                AppExecutors.getMainThread().post(() -> {
                    tile.setState(Tile.STATE_UNAVAILABLE);

                    if (SdkUtils.isAtLeastAndroid10()) {
                        tile.setSubtitle(null);
                    }

                    tile.updateTile();
                });
                return;
            }

            final AlarmInstance nextAlarm = AlarmInstance.getNextFiringAlarm(appContext);

            final String nextAlarmText = nextAlarm != null ? AlarmUtils.getNextAlarm(appContext) : null;

            AppExecutors.getMainThread().post(() -> {
                if (nextAlarm == null) {
                    tile.setState(Tile.STATE_INACTIVE);
                    if (SdkUtils.isAtLeastAndroid10()) {
                        tile.setSubtitle(appContext.getString(R.string.no_scheduled_alarms));
                    }
                } else {
                    tile.setState(Tile.STATE_ACTIVE);
                    if (SdkUtils.isAtLeastAndroid10()) {
                        tile.setSubtitle(nextAlarmText);
                    }
                }

                tile.updateTile();
            });
        });
    }
}
