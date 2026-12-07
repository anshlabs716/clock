/*
 * Copyright (C) 2007 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.alarms

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.PowerManager.WakeLock

import androidx.core.content.ContextCompat

import com.anshlabs.clock.DeskClockApplication
import com.anshlabs.clock.base.AlarmAlertWakeLock
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.base.KeepAliveService
import com.anshlabs.clock.controller.Controller
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.provider.AlarmInstance
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.NotificationUtils
import com.anshlabs.clock.utils.SdkUtils

import java.util.Calendar

class AlarmInitReceiver : BroadcastReceiver() {

    @SuppressLint("WakelockTimeout", "Wakelock")
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        LogUtils.i("AlarmInitReceiver " + action)

        val appContext = context.applicationContext
        val prefs: SharedPreferences = DeskClockApplication.getDefaultSharedPreferences(appContext)
        val dataModel = DataModel.getDataModel()
        val result = goAsync()
        val wl: WakeLock = AlarmAlertWakeLock.createPartialWakeLock(appContext)
        wl.acquire()

        // We need to increment the global id out of the async task to prevent race conditions
        SettingsDAO.updateGlobalIntentId(prefs)

        // Updates stopwatch and timer data after a device reboot so they are as accurate as
        // possible.
        // Starts the KeepAliveService if enabled in the settings.
        if (ACTION_BOOT_COMPLETED == action) {
            // Ensure that KeepAliveService is the first to be called after a restart
            if (SettingsDAO.isForegroundServiceEnabled(prefs)) {
                try {
                    ContextCompat.startForegroundService(appContext, Intent(appContext, KeepAliveService::class.java))
                } catch (e: Exception) {
                    LogUtils.e("Failed to start KeepAliveService on boot", e)
                }
            }

            dataModel.updateAfterReboot()
        } else if (Intent.ACTION_TIME_CHANGED == action) {
            // Stopwatch and timer data need to be updated on time change so the reboot
            // functionality works as expected.
            dataModel.updateAfterTimeSet()
        }

        // Update shortcuts so they exist for the user.
        if (ACTION_BOOT_COMPLETED == action ||
            Intent.ACTION_LOCALE_CHANGED == action ||
            Intent.ACTION_APPLICATION_LOCALE_CHANGED == action
        ) {
            Controller.getController().updateShortcuts()
            dataModel.updateAllNotifications()

            if (SdkUtils.isAtLeastAndroid8()) {
                NotificationUtils.updateNotificationChannels(appContext)
            }
        }

        // Update alarm status once receive the status update broadcast
        if (ACTION_UPDATE_ALARM_STATUS == action) {
            val alarmTime = intent.getLongExtra(TIME, 0L)
            val alarmStatus = intent.getIntExtra(STATUS, 0)

            if (alarmTime != 0L) {
                val cr = appContext.contentResolver
                val alarmInstances = AlarmInstance.getInstances(cr, null)
                var alarmInstance: AlarmInstance? = null
                for (instance in alarmInstances) {
                    if (instance.getAlarmTime().timeInMillis == alarmTime) {
                        alarmInstance = instance
                        break
                    }
                }

                if (alarmInstance != null) {
                    // Update alarm status if the alarm instance is not null
                    if (alarmStatus == DISMISS_STATUS) {
                        AlarmStateManager.setDismissState(appContext, prefs, alarmInstance)
                    } else if (alarmStatus == SNOOZE_STATUS) {
                        val snoozeTime = intent.getLongExtra(SNOOZE_TIME, 0L)
                        if (snoozeTime > System.currentTimeMillis()) {
                            AlarmNotifications.clearNotification(appContext, alarmInstance)
                            val calendar = Calendar.getInstance(alarmInstance.getTimeZone())
                            calendar.timeInMillis = snoozeTime
                            alarmInstance.setAlarmTime(calendar)
                            alarmInstance.mAlarmState = AlarmInstance.SNOOZE_STATE
                            alarmInstance.updateInstance(cr)
                        }
                    }
                }
            }
        }

        AppExecutors.getDiskIO().execute {
            try {
                // Update all the alarm instances
                AlarmStateManager.fixAlarmInstances(appContext, prefs)
            } finally {
                result.finish()
                wl.release()
                LogUtils.v("AlarmInitReceiver finished")
            }
        }
    }

    companion object {
        private const val ACTION_UPDATE_ALARM_STATUS = "org.codeaurora.poweroffalarm.action.UPDATE_ALARM"

        private const val SNOOZE_STATUS = 2
        private const val DISMISS_STATUS = 3

        private const val STATUS = "status"
        private const val TIME = "time"
        private const val SNOOZE_TIME = "snooze_time"

        /**
         * When running on N devices, we're interested in the boot completed event that is sent while
         * the user is still locked, so that we can schedule alarms.
         */
        private val ACTION_BOOT_COMPLETED: String = if (SdkUtils.isAtLeastAndroid7())
            Intent.ACTION_LOCKED_BOOT_COMPLETED
        else
            Intent.ACTION_BOOT_COMPLETED

        /**
         * This receiver handles a variety of actions:
         *
         * <ul>
         *     <li>Update timers and stopwatch data on ACTION_BOOT_COMPLETED, TIME_SET and TIMEZONE_CHANGED</li>
         *     <li>Starts the {@link KeepAliveService} if enabled in the settings on ACTION_BOOT_COMPLETED</li>
         *     <li>Rebuild notifications on ACTION_BOOT_COMPLETED, LOCALE_CHANGED and APPLICATION_LOCALE_CHANGED</li>
         *     <li>Fix alarm states on ACTION_BOOT_COMPLETED, TIME_SET, TIMEZONE_CHANGED, LOCALE_CHANGED and APPLICATION_LOCALE_CHANGED</li>
         * </ul>
         */
    }
}
