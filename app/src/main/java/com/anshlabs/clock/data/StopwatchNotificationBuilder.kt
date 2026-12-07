/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.data

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.text.format.DateUtils
import android.view.View
import android.widget.RemoteViews

import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

import com.anshlabs.clock.DeskClock
import com.anshlabs.clock.R
import com.anshlabs.clock.events.Events
import com.anshlabs.clock.stopwatch.StopwatchReceiver
import com.anshlabs.clock.utils.NotificationUtils
import com.anshlabs.clock.utils.Utils

import java.util.ArrayList

/**
 * Builds notification to reflect the latest state of the stopwatch and recorded laps.
 */
class StopwatchNotificationBuilder {

    @RequiresApi(Build.VERSION_CODES.BAKLAVA)
    fun buildLiveUpdateNotification(context: Context, stopwatch: Stopwatch, languageCode: String): Notification {

        val eventLabel: Int = R.string.label_notification
        val localizedContext = Utils.getLocalizedContext(context, languageCode)
        val running = stopwatch.isRunning()
        val base = SystemClock.elapsedRealtime() - stopwatch.getTotalTime()

        // Intent to load the app when the notification is tapped.
        val showApp = Intent(context, DeskClock::class.java)
            .setAction(StopwatchReceiver.ACTION_SHOW_STOPWATCH)
            .putExtra(Events.EXTRA_EVENT_LABEL, eventLabel)

        val pendingShowApp = Utils.pendingActivityIntent(context, showApp)

        val builder = NotificationCompat.Builder(context, NotificationUtils.STOPWATCH_NOTIFICATION_CHANNEL_ID)
            .setLocalOnly(true)
            .setShowWhen(false)
            .setOngoing(true)
            .setContentTitle(localizedContext.getString(R.string.stopwatch_channel))
            .setContentIntent(pendingShowApp)
            .setAutoCancel(stopwatch.isPaused())
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setColor(ContextCompat.getColor(context, R.color.notificationColor))
            .setRequestPromotedOngoing(true)

        for (action in buildNotificationActions(context, localizedContext, stopwatch, eventLabel)) {
            builder.addAction(action)
        }

        builder.addExtras(buildSharedExtras(context, stopwatch, base, running))

        if (running) {
            val offset = System.currentTimeMillis() - SystemClock.elapsedRealtime()

            builder.setWhen(base + offset)
            builder.setUsesChronometer(true)
            builder.setChronometerCountDown(false)
            builder.setSmallIcon(R.drawable.ic_tab_stopwatch_static)

            val lapCount = DataModel.getDataModel().getLaps().size

            if (lapCount > 0) {
                val lapNumber = lapCount + 1
                builder.setContentText(localizedContext.getString(R.string.sw_notification_lap_number, lapNumber))
            }
        } else {
            builder.setUsesChronometer(false)
            val pausedTimeString = DateUtils.formatElapsedTime(stopwatch.getTotalTime() / 1000)
            val stateText = localizedContext.getString(R.string.swn_paused)

            builder.setContentText(stateText + " - " + pausedTimeString)
            builder.setShortCriticalText(pausedTimeString)
            builder.setSmallIcon(R.drawable.ic_fab_pause)
        }

        return builder.build()
    }

    fun build(context: Context, stopwatch: Stopwatch, languageCode: String): Notification {
        val eventLabel: Int = R.string.label_notification
        val localizedContext = Utils.getLocalizedContext(context, languageCode)
        val running = stopwatch.isRunning()
        val base = SystemClock.elapsedRealtime() - stopwatch.getTotalTime()
        val fallbackText = if (running) "" else localizedContext.getString(R.string.swn_paused)

        // Intent to load the app when the notification is tapped.
        val showApp = Intent(context, DeskClock::class.java)
            .setAction(StopwatchReceiver.ACTION_SHOW_STOPWATCH)
            .putExtra(Events.EXTRA_EVENT_LABEL, eventLabel)

        val pendingShowApp = Utils.pendingActivityIntent(context, showApp)

        val content = RemoteViews(context.getPackageName(), R.layout.chronometer_notif_content)
        content.setTextViewText(R.id.title, localizedContext.getString(R.string.stopwatch_channel))

        if (running) {
            content.setChronometer(R.id.chronometer, base, null, true)
            val lapCount = DataModel.getDataModel().getLaps().size

            if (lapCount > 0) {
                val lapNumber = lapCount + 1
                content.setTextViewText(R.id.state, localizedContext.getString(R.string.sw_notification_lap_number, lapNumber))
                content.setViewVisibility(R.id.state, View.VISIBLE)
            } else {
                content.setViewVisibility(R.id.state, View.GONE)
            }
        } else {
            val pausedTimeString = DateUtils.formatElapsedTime(stopwatch.getTotalTime() / 1000)
            content.setTextViewText(R.id.chronometer, pausedTimeString)
            content.setTextViewText(R.id.state, localizedContext.getString(R.string.swn_paused))
            content.setViewVisibility(R.id.state, View.VISIBLE)
        }

        val builder = NotificationCompat.Builder(context, NotificationUtils.STOPWATCH_NOTIFICATION_CHANNEL_ID)
            .setLocalOnly(true)
            .setShowWhen(false)
            .setOngoing(true)
            .setContentTitle(localizedContext.getString(R.string.stopwatch_channel))
            .setContentText(fallbackText)
            .setCustomContentView(content)
            .setContentIntent(pendingShowApp)
            .setAutoCancel(stopwatch.isPaused())
            .setDefaults(0) // No sound on Android 7 and earlier versions
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setSmallIcon(R.drawable.ic_tab_stopwatch_static)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setColor(ContextCompat.getColor(context, R.color.notificationColor))

        if (running) {
            val offset = System.currentTimeMillis() - SystemClock.elapsedRealtime()

            builder.setWhen(base + offset)
        }

        for (action in buildNotificationActions(context, localizedContext, stopwatch, eventLabel)) {
            builder.addAction(action)
        }

        builder.addExtras(buildSharedExtras(context, stopwatch, base, running))

        return builder.build()
    }

    /**
     * Builds the list of actions (buttons) for the stopwatch notification.
     */
    private fun buildNotificationActions(context: Context, localizedContext: Context,
                                         stopwatch: Stopwatch, @StringRes eventLabel: Int): List<NotificationCompat.Action> {

        val actions: MutableList<NotificationCompat.Action> = ArrayList(2)
        val running = stopwatch.isRunning()

        if (running) {
            // Left button: Pause
            val pause = Intent(context, StopwatchReceiver::class.java)
                .setAction(StopwatchReceiver.ACTION_PAUSE_STOPWATCH)
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                .putExtra(Events.EXTRA_EVENT_LABEL, eventLabel)

            val intent1 = PendingIntent.getBroadcast(
                context, 0, pause, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            actions.add(
                NotificationCompat.Action.Builder(
                    R.drawable.ic_fab_pause, localizedContext.getText(R.string.sw_pause_button), intent1).build())

            // Right button: Add Lap
            if (DataModel.getDataModel().canAddMoreLaps()) {
                val lap = Intent(context, StopwatchReceiver::class.java)
                    .setAction(StopwatchReceiver.ACTION_LAP_STOPWATCH)
                    .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                    .putExtra(Events.EXTRA_EVENT_LABEL, eventLabel)

                val intent2 = PendingIntent.getBroadcast(
                    context, 0, lap, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                actions.add(
                    NotificationCompat.Action.Builder(
                        R.drawable.ic_stopwatch_lap, localizedContext.getText(R.string.sw_lap_button), intent2).build())
            }
        } else {
            // Left button: Start
            val start = Intent(context, StopwatchReceiver::class.java)
                .setAction(StopwatchReceiver.ACTION_START_STOPWATCH)
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                .putExtra(Events.EXTRA_EVENT_LABEL, eventLabel)

            val intent1 = PendingIntent.getBroadcast(
                context, 0, start, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            actions.add(
                NotificationCompat.Action.Builder(
                    R.drawable.ic_fab_play, localizedContext.getText(R.string.sw_resume_button), intent1).build())

            // Right button: Reset
            val reset = Intent(context, StopwatchReceiver::class.java)
                .setAction(StopwatchReceiver.ACTION_RESET_STOPWATCH)
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                .putExtra(Events.EXTRA_EVENT_LABEL, eventLabel)

            val intent2 = PendingIntent.getBroadcast(
                context, 0, reset, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            actions.add(
                NotificationCompat.Action.Builder(
                    R.drawable.ic_reset, localizedContext.getText(R.string.reset), intent2).build())
        }

        return actions
    }

    /**
     * Creates the shared extras bundle for third-party apps to display stopwatch.
     */
    private fun buildSharedExtras(context: Context, stopwatch: Stopwatch, base: Long, running: Boolean): Bundle {
        val extras = Bundle()
        if (running) {
            extras.putLong("android.chronometerBase", base)
            extras.putBoolean("android.chronometerCountDown", false)
            extras.putBoolean(Notification.EXTRA_SHOW_CHRONOMETER, true)
        } else {
            extras.putBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false)
        }

        extras.putBoolean(context.getPackageName() + ".stopwatchIsRunning", running)
        extras.putLong(context.getPackageName() + ".stopwatchAccumulatedMs", stopwatch.getTotalTime())

        return extras
    }

}
