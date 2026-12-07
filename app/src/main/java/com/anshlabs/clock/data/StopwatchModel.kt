/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.data

import android.Manifest
import android.app.Notification
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.service.quicksettings.TileService

import androidx.annotation.VisibleForTesting
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

import com.anshlabs.clock.tiles.StopwatchTileService
import com.anshlabs.clock.utils.SdkUtils

import java.util.ArrayList
import java.util.Collections

/**
 * All {@link Stopwatch} data is accessed via this model.
 */
class StopwatchModel internal constructor(context: Context, prefs: SharedPreferences, notificationModel: NotificationModel) {

    private val mContext: Context = context.applicationContext

    private val mPrefs: SharedPreferences = prefs

    /**
     * The model from which notification data are fetched.
     */
    private val mNotificationModel: NotificationModel = notificationModel

    /**
     * Used to create and destroy system notifications related to the stopwatch.
     */
    private val mNotificationManager: NotificationManagerCompat = NotificationManagerCompat.from(context)

    /**
     * Update stopwatch notification when locale changes.
     */
    @SuppressWarnings("FieldCanBeLocal")
    private val mLocaleChangedReceiver: BroadcastReceiver = LocaleChangedReceiver()

    /**
     * The listeners to notify when the stopwatch or its laps change.
     */
    private val mStopwatchListeners: MutableList<StopwatchListener> = ArrayList()

    /**
     * Delegate that builds platform-specific stopwatch notifications.
     */
    private val mNotificationBuilder: StopwatchNotificationBuilder = StopwatchNotificationBuilder()

    /**
     * The current state of the stopwatch.
     */
    private var mStopwatch: Stopwatch? = null

    /**
     * A mutable copy of the recorded stopwatch laps.
     */
    private var mLaps: MutableList<Lap>? = null

    init {
        // Update stopwatch notification when locale changes.
        val localeBroadcastFilter = IntentFilter()
        localeBroadcastFilter.addAction(Intent.ACTION_LOCALE_CHANGED)

        if (SdkUtils.isAtLeastAndroid13()) {
            localeBroadcastFilter.addAction(Intent.ACTION_APPLICATION_LOCALE_CHANGED)
        }

        if (SdkUtils.isAtLeastAndroid13()) {
            mContext.registerReceiver(mLocaleChangedReceiver, localeBroadcastFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            mContext.registerReceiver(mLocaleChangedReceiver, localeBroadcastFilter)
        }
    }

    /**
     * @param stopwatchListener to be notified when stopwatch changes or laps are added
     */
    internal fun addStopwatchListener(stopwatchListener: StopwatchListener) {
        mStopwatchListeners.add(stopwatchListener)
    }

    /**
     * @param stopwatchListener to no longer be notified when stopwatch changes or laps are added
     */
    internal fun removeStopwatchListener(stopwatchListener: StopwatchListener) {
        mStopwatchListeners.remove(stopwatchListener)
    }

    /**
     * @return the current state of the stopwatch
     */
    internal fun getStopwatch(): Stopwatch {
        if (mStopwatch == null) {
            mStopwatch = StopwatchDAO.getStopwatch(mPrefs)
        }

        return mStopwatch!!
    }

    /**
     * @param stopwatch the new state of the stopwatch
     */
    internal fun setStopwatch(stopwatch: Stopwatch) {
        val before = getStopwatch()
        if (before !== stopwatch) {
            StopwatchDAO.setStopwatch(mPrefs, stopwatch)
            mStopwatch = stopwatch

            // Refresh the stopwatch notification to reflect the latest stopwatch state.
            if (!mNotificationModel.isApplicationInForeground()) {
                updateNotification()
            }

            if (SdkUtils.isAtLeastAndroid7()) {
                TileService.requestListeningState(mContext, ComponentName(mContext, StopwatchTileService::class.java))
            }

            // Resetting the stopwatch implicitly clears the recorded laps.
            if (stopwatch.isReset()) {
                clearLaps()
            }

            // Notify listeners of the stopwatch change.
            for (stopwatchListener in mStopwatchListeners) {
                stopwatchListener.stopwatchUpdated(stopwatch)
            }
        }
    }

    /**
     * @return the laps recorded for this stopwatch
     */
    internal fun getLaps(): List<Lap> {
        return Collections.unmodifiableList(getMutableLaps())
    }

    /**
     * @return a newly recorded lap completed now; {@code null} if no more laps can be added
     */
    internal fun addLap(): Lap? {
        if (!getStopwatch().isRunning() || !canAddMoreLaps()) {
            return null
        }

        val totalTime = getStopwatch().getTotalTime()
        val laps = getMutableLaps()

        val lapNumber = laps.size + 1
        StopwatchDAO.addLap(mPrefs, lapNumber, totalTime)

        val prevAccumulatedTime = if (laps.isEmpty()) 0 else laps[0].getAccumulatedTime()
        val lapTime = totalTime - prevAccumulatedTime

        val lap = Lap(lapNumber, lapTime, totalTime)
        laps.add(0, lap)

        // Refresh the stopwatch notification to reflect the latest stopwatch state.
        if (!mNotificationModel.isApplicationInForeground()) {
            updateNotification()
        }

        return lap
    }

    /**
     * Clears the laps recorded for this stopwatch.
     */
    @VisibleForTesting
    internal fun clearLaps() {
        StopwatchDAO.clearLaps(mPrefs)
        getMutableLaps().clear()
    }

    /**
     * @return {@code true} iff more laps can be recorded
     */
    internal fun canAddMoreLaps(): Boolean {
        return getLaps().size < 98
    }

    /**
     * @return the longest lap time of all recorded laps and the current lap
     */
    internal fun getLongestLapTime(): Long {
        var maxLapTime: Long = 0

        val laps = getLaps()
        if (!laps.isEmpty()) {
            // Compute the maximum lap time across all recorded laps.
            for (lap in getLaps()) {
                maxLapTime = Math.max(maxLapTime, lap.getLapTime())
            }

            // Compare with the maximum lap time for the current lap.
            val stopwatch = getStopwatch()
            val currentLapTime = stopwatch.getTotalTime() - laps[0].getAccumulatedTime()
            maxLapTime = Math.max(maxLapTime, currentLapTime)
        }

        return maxLapTime
    }

    /**
     * In practice, {@code time} can be any value due to device reboots. When the real-time clock is
     * reset, there is no more guarantee that this time falls after the last recorded lap.
     *
     * @param time a point in time expected, but not required, to be after the end of the prior lap
     * @return the elapsed time between the given {@code time} and the end of the prior lap;
     * negative elapsed times are normalized to {@code 0}
     */
    internal fun getCurrentLapTime(time: Long): Long {
        val previousLap = getLaps()[0]
        val currentLapTime = time - previousLap.getAccumulatedTime()
        return Math.max(0, currentLapTime)
    }

    /**
     * Updates the notification to reflect the latest state of the stopwatch and recorded laps.
     */
    internal fun updateNotification() {
        val stopwatch = getStopwatch()

        // Notification should be hidden if the stopwatch has no time or the app is open.
        if (stopwatch.isReset() || mNotificationModel.isApplicationInForeground()) {
            mNotificationManager.cancel(mNotificationModel.getStopwatchNotificationId())
            return
        }

        if (ContextCompat.checkSelfPermission(mContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            // Always false, because notification activation is always checked when the application is started.
            return
        }

        // Otherwise build and post a notification reflecting the latest stopwatch state.
        val languageCode = SettingsDAO.getLanguageCode(mPrefs)
        val notification: Notification

        if (SdkUtils.isAtLeastAndroid16() && SettingsDAO.areStopwatchLiveUpdateNotificationsEnabled(mPrefs)) {
            notification = mNotificationBuilder.buildLiveUpdateNotification(mContext, stopwatch, languageCode)
        } else {
            notification = mNotificationBuilder.build(mContext, stopwatch, languageCode)
        }

        mNotificationManager.notify(mNotificationModel.getStopwatchNotificationId(), notification)
    }

    private fun getMutableLaps(): MutableList<Lap> {
        if (mLaps == null) {
            mLaps = StopwatchDAO.getLaps(mPrefs)
        }

        return mLaps!!
    }

    /**
     * Update the stopwatch notification in response to a locale change.
     */
    private inner class LocaleChangedReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            updateNotification()
        }
    }
}
