/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.data

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.media.RingtoneManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings

import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.data.DataModel.SilentSetting
import com.anshlabs.clock.utils.SdkUtils

import java.util.ArrayList

/**
 * This model fetches and stores reasons that alarms may be suppressed or silenced by system
 * settings on the device. This information is displayed passively to notify the user of this
 * condition and set their expectations for future firing alarms.
 */
internal class SilentSettingsModel(context: Context, notificationModel: NotificationModel) {

    private val mContext: Context = context.applicationContext

    /**
     * Used to query the do-not-disturb setting value, also called "interruption filter".
     */
    private val mNotificationManager: NotificationManager =
        mContext.getSystemService(NotificationManager::class.java)

    /**
     * Used to determine if the application is in the foreground.
     */
    private val mNotificationModel: NotificationModel = notificationModel

    /**
     * List of listeners to invoke upon silence state change.
     */
    private val mListeners: MutableList<OnSilentSettingsListener> = ArrayList(1)

    /**
     * The background task that checks the device system settings that influence alarm firing.
     */
    private var mCheckSilenceSettingsTask: CheckSilenceSettingsTask? = null

    init {
        // Watch for changes to the settings that may silence alarms.
        val cr: ContentResolver = mContext.contentResolver
        val contentChangeWatcher = ContentChangeWatcher()
        cr.registerContentObserver(VOLUME_URI, false, contentChangeWatcher)
        cr.registerContentObserver(Settings.System.DEFAULT_ALARM_ALERT_URI, false, contentChangeWatcher)
        val filter = IntentFilter(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
        if (SdkUtils.isAtLeastAndroid13()) {
            mContext.registerReceiver(DoNotDisturbChangeReceiver(), filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            mContext.registerReceiver(DoNotDisturbChangeReceiver(), filter)
        }
    }

    internal fun addSilentSettingsListener(listener: OnSilentSettingsListener) {
        mListeners.add(listener)
    }

    internal fun removeSilentSettingsListener(listener: OnSilentSettingsListener) {
        mListeners.remove(listener)
    }

    /**
     * If the app is in the foreground, start a task to determine if any device setting will block
     * alarms from firing. If the app is in the background, clear any results from the last time
     * those settings were inspected.
     */
    internal fun updateSilentState() {
        if (mNotificationModel.isApplicationInForeground()) {
            mCheckSilenceSettingsTask = CheckSilenceSettingsTask()
            mCheckSilenceSettingsTask!!.execute()
        } else {
            mCheckSilenceSettingsTask = null
            setSilentState(null)
        }
    }

    /**
     * @param silentSetting the latest notion of which setting is suppressing alarms; {@code null}
     *                      if no settings are suppressing alarms
     */
    private fun setSilentState(silentSetting: SilentSetting?) {
        for (listener in mListeners) {
            listener.onSilentSettingsChange(silentSetting)
        }
    }

    /**
     * This task inspects a variety of system settings that can prevent alarms from firing or the
     * associated ringtone from playing. If any of them prevented an alarm from firing or making noise,
     * a description of the setting is reported to this model on the main thread.
     */
    private inner class CheckSilenceSettingsTask {

        // Java allowed the enclosing class to call this private method of the nested class;
        // Kotlin does not, so it uses default (class-private) access.
        fun execute() {
            AppExecutors.getDiskIO().execute {
                if (mCheckSilenceSettingsTask !== this) {
                    return@execute
                }

                val silentSetting: SilentSetting?
                if (isDoNotDisturbBlockingAlarms()) {
                    silentSetting = SilentSetting.DO_NOT_DISTURB
                } else if (isSystemAlarmRingtoneSilent()) {
                    silentSetting = SilentSetting.SILENT_RINGTONE
                } else {
                    silentSetting = null
                }

                AppExecutors.getMainThread().post {
                    if (mCheckSilenceSettingsTask === this) {
                        mCheckSilenceSettingsTask = null
                        setSilentState(silentSetting)
                    }
                }
            }
        }

        private fun isDoNotDisturbBlockingAlarms(): Boolean {
            return try {
                val interruptionFilter = mNotificationManager.currentInterruptionFilter
                interruptionFilter == NotificationManager.INTERRUPTION_FILTER_NONE
            } catch (e: Exception) {
                // Since this is purely informational, avoid crashing the app.
                false
            }
        }

        private fun isSystemAlarmRingtoneSilent(): Boolean {
            return try {
                RingtoneManager.getActualDefaultRingtoneUri(mContext, RingtoneManager.TYPE_ALARM) == null
            } catch (e: Exception) {
                // Since this is purely informational, avoid crashing the app.
                false
            }
        }
    }

    /**
     * Observe changes to specific URI for settings that can silence firing alarms.
     */
    // Java allowed the enclosing class to call the private constructor of this nested class;
    // Kotlin does not, so the constructor uses default (class-private) access.
    private inner class ContentChangeWatcher() :
        ContentObserver(Handler(Looper.getMainLooper())) {

        override fun onChange(selfChange: Boolean) {
            updateSilentState()
        }
    }

    /**
     * Observe changes to the do-not-disturb setting.
     */
    private inner class DoNotDisturbChangeReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            updateSilentState()
        }
    }

    companion object {

        /**
         * The Uri to the settings entry that stores alarm stream volume.
         */
        private val VOLUME_URI: Uri = Uri.withAppendedPath(Settings.System.CONTENT_URI, "volume_alarm_speaker")
    }
}
