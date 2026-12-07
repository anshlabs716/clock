// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.stopwatch

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

import com.anshlabs.clock.R
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.events.Events

/**
 * This receiver exists solely to allow the stopwatch notification to alter the state of the
 * stopwatch without disturbing the notification shade. If an activity were used instead (even one
 * that is not displayed) the notification manager implicitly closes the notification shade which
 * clashes with the use case of starting/pausing/lapping/resetting the stopwatch without
 * disturbing the notification shade.
 */
class StopwatchReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
            ?: return

        val label = intent.getIntExtra(Events.EXTRA_EVENT_LABEL, R.string.label_intent)
        val dataModel = DataModel.getDataModel()

        when (action) {
            ACTION_START_STOPWATCH -> {
                Events.sendStopwatchEvent(R.string.action_start, label)
                dataModel.startStopwatch()
            }
            ACTION_PAUSE_STOPWATCH -> {
                Events.sendStopwatchEvent(R.string.action_pause, label)
                dataModel.pauseStopwatch()
            }
            ACTION_RESET_STOPWATCH -> {
                Events.sendStopwatchEvent(R.string.action_reset, label)
                dataModel.resetStopwatch()
            }
            ACTION_LAP_STOPWATCH -> {
                Events.sendStopwatchEvent(R.string.action_lap, label)
                dataModel.addLap()
            }
        }
    }

    companion object {
        private const val ACTION_PREFIX = "com.anshlabs.clock.action."

        /** Displays the Stopwatch tab */
        const val ACTION_SHOW_STOPWATCH = ACTION_PREFIX + "SHOW_STOPWATCH"

        /** Starts the current stopwatch */
        const val ACTION_START_STOPWATCH = ACTION_PREFIX + "START_STOPWATCH"

        /** Pauses the current stopwatch that's currently running */
        const val ACTION_PAUSE_STOPWATCH = ACTION_PREFIX + "PAUSE_STOPWATCH"

        /** Laps the stopwatch that's currently running */
        const val ACTION_LAP_STOPWATCH = ACTION_PREFIX + "LAP_STOPWATCH"

        /** Resets the stopwatch if it's stopped */
        const val ACTION_RESET_STOPWATCH = ACTION_PREFIX + "RESET_STOPWATCH"
    }
}
