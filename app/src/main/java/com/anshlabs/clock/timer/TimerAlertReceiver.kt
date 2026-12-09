// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

import androidx.core.content.ContextCompat

import com.anshlabs.clock.R
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.events.Events

/**
 * A [BroadcastReceiver] to safely launch [TimerService] when a timer expires.
 *
 *
 * Starting with Android 12 (API 31), the system prohibits background applications
 * from starting foreground services directly from an [android.app.AlarmManager] service intent.
 * This receiver intercepts the broadcast alarm event, inherits a temporary exemption window
 * from the operating system, and safely forwards the intent to the foreground service.
 */
class TimerAlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
            ?: return

        val dataModel = DataModel.getDataModel()
        val label = intent.getIntExtra(Events.EXTRA_EVENT_LABEL, R.string.label_intent)

        when (action) {
            TimerService.ACTION_UPDATE_NOTIFICATION -> {
                dataModel.updateTimerNotification()
                return
            }
            TimerService.ACTION_RESET_EXPIRED_TIMERS -> {
                dataModel.resetOrDeleteExpiredTimers(label)
                return
            }
            TimerService.ACTION_RESET_MISSED_TIMERS -> {
                dataModel.resetOrDeleteMissedTimers(label)
                return
            }
        }

        val timerId = intent.getIntExtra(TimerService.EXTRA_TIMER_ID, -1)
        val timer = dataModel.getTimer(timerId) ?: return

        when (action) {
            TimerService.ACTION_START_TIMER -> {
                Events.sendTimerEvent(R.string.action_start, label)
                dataModel.startTimer(timer)
            }

            TimerService.ACTION_PAUSE_TIMER -> {
                Events.sendTimerEvent(R.string.action_pause, label)
                dataModel.pauseTimer(timer)
            }

            TimerService.ACTION_ADD_CUSTOM_TIME_TO_TIMER -> {
                Events.sendTimerEvent(R.string.action_add_custom_time_to_timer, label)
                dataModel.addCustomTimeToTimer(timer)
            }

            TimerService.ACTION_REMOVE_CUSTOM_TIME_TO_TIMER -> {
                Events.sendTimerEvent(R.string.action_remove_custom_time_to_timer, label)
                dataModel.removeCustomTimeFromTimer(timer)
            }

            TimerService.ACTION_RESET_TIMER -> dataModel.resetTimer(timer, label)

            TimerService.ACTION_TIMER_EXPIRED -> {
                val serviceIntent = Intent(intent)
                serviceIntent.setClass(context, TimerService::class.java)
                try {
                    ContextCompat.startForegroundService(context, serviceIntent)
                } catch (_: RuntimeException) {
                    dataModel.expireTimer(null, timer)
                }
            }
        }
    }
}
