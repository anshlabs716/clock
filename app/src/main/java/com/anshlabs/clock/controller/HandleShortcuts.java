/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.controller;

import static com.anshlabs.clock.uidata.UiDataModel.Tab.STOPWATCH;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.Nullable;

import com.anshlabs.clock.DeskClock;
import com.anshlabs.clock.R;
import com.anshlabs.clock.data.DataModel;
import com.anshlabs.clock.events.Events;
import com.anshlabs.clock.stopwatch.StopwatchReceiver;
import com.anshlabs.clock.uidata.UiDataModel;
import com.anshlabs.clock.utils.LogUtils;

public class HandleShortcuts extends Activity {

    private static final LogUtils.Logger LOGGER = new LogUtils.Logger("HandleShortcuts");

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        final Intent intent = getIntent();

        try {
            final String action = intent.getAction();
            final UiDataModel uiDataModel = UiDataModel.getUiDataModel();

            if (action != null) {
                switch (action) {
                    case StopwatchReceiver.ACTION_PAUSE_STOPWATCH -> {
                        Events.sendStopwatchEvent(R.string.action_pause, R.string.label_shortcut);
                        DataModel.getDataModel().pauseStopwatch();

                        // Open DeskClock positioned on the stopwatch tab.
                        uiDataModel.setSelectedTab(STOPWATCH);
                        startActivity(new Intent(this, DeskClock.class)
                            .setAction(StopwatchReceiver.ACTION_SHOW_STOPWATCH)
                            .putExtra(Events.EXTRA_EVENT_LABEL, R.string.label_shortcut));
                        setResult(RESULT_OK);
                    }

                    case StopwatchReceiver.ACTION_START_STOPWATCH -> {
                        Events.sendStopwatchEvent(R.string.action_start, R.string.label_shortcut);
                        DataModel.getDataModel().startStopwatch();

                        // Open DeskClock positioned on the stopwatch tab.
                        uiDataModel.setSelectedTab(STOPWATCH);
                        startActivity(new Intent(this, DeskClock.class)
                            .setAction(StopwatchReceiver.ACTION_SHOW_STOPWATCH)
                            .putExtra(Events.EXTRA_EVENT_LABEL, R.string.label_shortcut));
                        setResult(RESULT_OK);
                    }

                    default -> throw new IllegalArgumentException("Unsupported action: " + action);
                }
            }
        } catch (Exception e) {
            LOGGER.e("Error handling intent: " + intent, e);
            setResult(RESULT_CANCELED);
        } finally {
            finish();
        }
    }
}
