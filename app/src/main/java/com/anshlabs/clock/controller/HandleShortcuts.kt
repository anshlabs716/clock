/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.controller

import android.app.Activity
import android.content.Intent
import android.os.Bundle

import com.anshlabs.clock.DeskClock
import com.anshlabs.clock.R
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.events.Events
import com.anshlabs.clock.stopwatch.StopwatchReceiver
import com.anshlabs.clock.uidata.UiDataModel
import com.anshlabs.clock.uidata.UiDataModel.Tab.STOPWATCH
import com.anshlabs.clock.utils.LogUtils

class HandleShortcuts : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val intent = intent

        try {
            val action = intent.action
            val uiDataModel = UiDataModel.getUiDataModel()

            if (action != null) {
                when (action) {
                    StopwatchReceiver.ACTION_PAUSE_STOPWATCH -> {
                        Events.sendStopwatchEvent(R.string.action_pause, R.string.label_shortcut)
                        DataModel.getDataModel().pauseStopwatch()

                        // Open DeskClock positioned on the stopwatch tab.
                        uiDataModel.setSelectedTab(STOPWATCH)
                        startActivity(Intent(this, DeskClock::class.java)
                            .setAction(StopwatchReceiver.ACTION_SHOW_STOPWATCH)
                            .putExtra(Events.EXTRA_EVENT_LABEL, R.string.label_shortcut))
                        setResult(RESULT_OK)
                    }

                    StopwatchReceiver.ACTION_START_STOPWATCH -> {
                        Events.sendStopwatchEvent(R.string.action_start, R.string.label_shortcut)
                        DataModel.getDataModel().startStopwatch()

                        // Open DeskClock positioned on the stopwatch tab.
                        uiDataModel.setSelectedTab(STOPWATCH)
                        startActivity(Intent(this, DeskClock::class.java)
                            .setAction(StopwatchReceiver.ACTION_SHOW_STOPWATCH)
                            .putExtra(Events.EXTRA_EVENT_LABEL, R.string.label_shortcut))
                        setResult(RESULT_OK)
                    }

                    else -> throw IllegalArgumentException("Unsupported action: " + action)
                }
            }
        } catch (e: Exception) {
            LOGGER.e("Error handling intent: " + intent, e)
            setResult(RESULT_CANCELED)
        } finally {
            finish()
        }
    }

    companion object {
        private val LOGGER = LogUtils.Logger("HandleShortcuts")
    }
}
