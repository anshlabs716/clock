/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.data

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.text.TextUtils
import android.text.format.DateUtils
import android.widget.RemoteViews

import androidx.annotation.DrawableRes
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

import com.anshlabs.clock.DeskClock
import com.anshlabs.clock.R
import com.anshlabs.clock.events.Events
import com.anshlabs.clock.timer.ExpiredTimersActivity
import com.anshlabs.clock.timer.TimerAlertReceiver
import com.anshlabs.clock.timer.TimerService
import com.anshlabs.clock.settings.PreferencesDefaultValues
import com.anshlabs.clock.utils.AlarmUtils
import com.anshlabs.clock.utils.FormattedTextUtils
import com.anshlabs.clock.utils.NotificationUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.Utils

import java.util.ArrayList
import java.util.Arrays

/**
 * Builds notifications to reflect the latest state of the timers.
 */
class TimerNotificationBuilder {

    /**
     * @return the live update notification for running timers.
     */
    @RequiresApi(Build.VERSION_CODES.BAKLAVA)
    fun buildLiveUpdateNotification(context: Context, nm: NotificationModel, timer: Timer,
                                    languageCode: String, isPrimary: Boolean): Notification {

        val localizedContext = Utils.getLocalizedContext(context, languageCode)
        val base = getChronometerBase(timer)
        val running = timer.isRunning()

        val contentTitle: CharSequence =
            if (TextUtils.isEmpty(timer.getLabel()))
                localizedContext.getString(R.string.timer_notification_label)
            else
                timer.getLabel()!!

        val builder = NotificationCompat.Builder(context, NotificationUtils.TIMER_MODEL_NOTIFICATION_CHANNEL_ID)
            .setOngoing(true)
            .setLocalOnly(true)
            .setShowWhen(false)
            .setAutoCancel(false)
            .setContentTitle(contentTitle)
            .setContentIntent(createShowTimerPendingIntent(context, timer.getId()))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setSortKey(nm.getTimerNotificationSortKey())
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setColor(ContextCompat.getColor(context, R.color.notificationColor))
            .setGroup(nm.getTimerNotificationGroupKey())

        if (isPrimary) {
            builder.setRequestPromotedOngoing(true)
        }

        for (action in buildNotificationActions(context, localizedContext, timer)) {
            builder.addAction(action)
        }

        builder.addExtras(buildSharedExtras(context, timer, base, running))

        if (running) {
            val offset = System.currentTimeMillis() - SystemClock.elapsedRealtime()

            builder.setWhen(base + offset)
            builder.setUsesChronometer(true)
            builder.setChronometerCountDown(true)
            builder.setSmallIcon(R.drawable.ic_tab_timer_static)
        } else {
            val remainingMillis = base - SystemClock.elapsedRealtime()
            val remainingSeconds = remainingMillis / 1000
            val pausedTimeString = DateUtils.formatElapsedTime(remainingSeconds)
            val stateText = localizedContext.getString(R.string.timer_paused)

            builder.setUsesChronometer(false)
            builder.setContentText(stateText + " - " + pausedTimeString)
            builder.setShortCriticalText(pausedTimeString)
            builder.setSmallIcon(R.drawable.ic_fab_pause)
        }

        val totalLength = timer.getTotalLength()
        if (totalLength > 0) {
            val elapsedTime = totalLength - timer.getRemainingTime()

            var progressPercent = ((elapsedTime * 100) / totalLength).toInt()
            progressPercent = Math.max(0, Math.min(100, progressPercent))

            val progressStyle = NotificationCompat.ProgressStyle()
                .setProgress(progressPercent)
                .setProgressPoints(Arrays.asList(
                    NotificationCompat.ProgressStyle.Point(25),
                    NotificationCompat.ProgressStyle.Point(50),
                    NotificationCompat.ProgressStyle.Point(75)
                ))

            builder.setStyle(progressStyle)
        }

        return builder.build()
    }

    /**
     * @return the notification for running timers.
     */
    fun build(context: Context, nm: NotificationModel, timer: Timer, languageCode: String): Notification {
        val localizedContext = Utils.getLocalizedContext(context, languageCode)
        val running = timer.isRunning()
        val base = getChronometerBase(timer)
        val titleText: CharSequence
        val contentText: CharSequence

        val stateText: CharSequence? = if (running) null else localizedContext.getString(R.string.timer_paused)
        val contentTitle: CharSequence = localizedContext.getString(R.string.timer_notification_label)

        if (TextUtils.isEmpty(timer.getLabel())) {
            titleText = localizedContext.getString(R.string.timer_notification_label)
            contentText = timer.getTotalDuration()
        } else {
            titleText = timer.getLabel()!!
            contentText = timer.getLabel() + " - " + timer.getTotalDuration()
        }

        val builder = NotificationCompat.Builder(context, NotificationUtils.TIMER_MODEL_NOTIFICATION_CHANNEL_ID)
            .setOngoing(true)
            .setLocalOnly(true)
            .setShowWhen(false)
            .setAutoCancel(false)
            .setContentTitle(contentTitle)
            .setContentText(contentText)
            .setContentIntent(createShowTimerPendingIntent(context, timer.getId()))
            .setDefaults(0) // No sound on Android 7 and earlier versions
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setSmallIcon(R.drawable.ic_tab_timer_static)
            .setSortKey(nm.getTimerNotificationSortKey())
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setColor(ContextCompat.getColor(context, R.color.notificationColor))
            .setGroup(nm.getTimerNotificationGroupKey())

        if (running) {
            val offset = System.currentTimeMillis() - SystemClock.elapsedRealtime()

            builder.setWhen(base + offset)
        }

        for (action in buildNotificationActions(context, localizedContext, timer)) {
            builder.addAction(action)
        }

        if (SdkUtils.isAtLeastAndroid7()) {
            builder.setCustomContentView(buildChronometer(context, base, running, titleText, stateText))
        } else {
            val preNText: CharSequence? = stateText
                ?: TimerStringFormatter.formatTimeRemaining(context, timer.getRemainingTime(), false)

            builder.setContentTitle(titleText).setContentText(preNText)

            val am = context.getApplicationContext().getSystemService(AlarmManager::class.java)
            val updateNotification = TimerService.createUpdateNotificationIntent(context)
            val remainingTime = timer.getRemainingTime()
            if (timer.isRunning() && remainingTime > DateUtils.MINUTE_IN_MILLIS) {
                // Schedule a callback to update the time-sensitive information of the running timer
                val pi = PendingIntent.getBroadcast(
                    context, REQUEST_CODE_UPCOMING, updateNotification, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

                val nextMinuteChange = remainingTime % DateUtils.MINUTE_IN_MILLIS
                val triggerTime = SystemClock.elapsedRealtime() + nextMinuteChange
                TimerModel.schedulePendingIntent(am, triggerTime, pi)
            } else {
                // Cancel the update notification callback.
                val pi = PendingIntent.getBroadcast(
                    context, REQUEST_CODE_UPCOMING, updateNotification, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
                if (pi != null) {
                    am.cancel(pi)
                    pi.cancel()
                }
            }
        }

        builder.addExtras(buildSharedExtras(context, timer, base, running))

        return builder.build()
    }

    /**
     * @return the notification for expired timers.
     */
    @SuppressLint("FullScreenIntentPolicy")
    fun buildHeadsUp(context: Context, expired: List<Timer>, languageCode: String,
                     nm: NotificationModel, isSingleTimerMode: Boolean, inForeground: Boolean): Notification {

        val localizedContext = Utils.getLocalizedContext(context, languageCode)
        val timer = expired[0]
        val timerId = timer.getId()

        // First action intent is to reset all timers.
        val icon1: Int = R.drawable.ic_fab_stop
        val reset = TimerService.createResetExpiredTimersIntent(context)
        val intent1 = PendingIntent.getBroadcast(
            context, 0, reset, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        // Generate some descriptive text, a title, and an action name based on the timer count.
        val titleText: CharSequence
        val label = timer.getLabel()
        val stateText: CharSequence?
        val count = expired.size
        val actions: MutableList<NotificationCompat.Action> = ArrayList(2)

        if (count == 1) {
            if (TextUtils.isEmpty(label)) {
                titleText = localizedContext.getString(R.string.timer_notification_label) + " - " + timer.getTotalDuration()
            } else {
                titleText = timer.getLabel()!!
            }

            stateText = localizedContext.getString(R.string.timer_times_up)

            // Left button: Reset single timer
            val title1 = localizedContext.getString(
                if (isSingleTimerMode || timer.getDeleteAfterUse())
                    R.string.delete
                else
                    R.string.timer_stop)
            actions.add(NotificationCompat.Action.Builder(icon1, title1, intent1).build())

            // Right Button: +x Minutes
            if (timer.getButtonAddTime() != PreferencesDefaultValues.TIMER_TIME_BUTTON_VALUE_ZERO) {
                val addTime = TimerService.createAddCustomTimeToTimerIntent(context, timerId)
                val intent2 = PendingIntent.getBroadcast(
                    context, timerId, addTime, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                val icon2: Int = R.drawable.ic_add
                val title2 = formatButtonTimeText(localizedContext, timer, true)

                actions.add(NotificationCompat.Action.Builder(icon2, title2, intent2).build())
            }
        } else {
            titleText = localizedContext.getString(R.string.timer_multi_times_up, count)
            stateText = null

            // Left button: Reset all timers
            val title1 = localizedContext.getString(R.string.timer_stop_all)
            actions.add(NotificationCompat.Action.Builder(icon1, title1, intent1).build())
        }

        val base = getChronometerBase(timer)

        val channelId = if (inForeground) NotificationUtils.FOREGROUND_SERVICE_CHANNEL_ID else NotificationUtils.FIRING_NOTIFICATION_CHANNEL_ID

        val builder = NotificationCompat.Builder(context, channelId)
            .setOngoing(true)
            .setLocalOnly(true)
            .setShowWhen(false)
            .setAutoCancel(false)
            .setContentTitle(titleText)
            .setContentIntent(createShowTimerPendingIntent(context, timerId))
            .setPriority(if (inForeground) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setDefaults(if (inForeground) 0 else NotificationCompat.DEFAULT_LIGHTS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setSmallIcon(R.drawable.ic_tab_timer_static)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setColor(ContextCompat.getColor(context, R.color.notificationColor))
            .setOnlyAlertOnce(true)
            .setGroup(nm.getExpiredTimerNotificationGroupKey())
            .setSortKey(nm.getExpiredTimerNotificationSortKey())

        if (!inForeground) {
            val fullScreen = Intent(context, ExpiredTimersActivity::class.java)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
            val pendingFullScreen = Utils.pendingActivityIntent(context, fullScreen)

            builder.setFullScreenIntent(pendingFullScreen, true)
        }

        for (action in actions) {
            builder.addAction(action)
        }

        if (SdkUtils.isAtLeastAndroid7()) {
            builder.setCustomContentView(buildChronometer(context, base, true, titleText, stateText))
        } else {
            val contentTextPreN: CharSequence? = if (count == 1) localizedContext.getString(R.string.timer_times_up) else null

            builder.setContentText(contentTextPreN)
        }

        // Stop and reset the timer if user clears notification.
        builder.setDeleteIntent(resetTimerIntent(context, timerId, false))

        val extras = buildSharedExtras(context, timer, base, true)
        extras.putBoolean(context.getPackageName() + ".timerIsExpired", true)
        builder.addExtras(extras)

        return builder.build()
    }

    /**
     * @return the notification for missed timers.
     */
    fun buildMissed(context: Context, nm: NotificationModel, timer: Timer, languageCode: String,
                    isSingleTimerMode: Boolean): Notification {

        val localizedContext = Utils.getLocalizedContext(context, languageCode)
        val timerId = timer.getId()
        val base = getChronometerBase(timer)
        val action: NotificationCompat.Action
        val contentTitle: CharSequence
        var label = timer.getLabel()
        val contentText: CharSequence

        contentTitle = localizedContext.getString(R.string.timer_notification_label)

        if (TextUtils.isEmpty(label)) {
            label = timer.getTotalDuration()
        }

        contentText = localizedContext.getString(R.string.missed_named_timer_notification_label, label)

        // Reset button
        val reset = Intent(context, TimerAlertReceiver::class.java)
            .setAction(TimerService.ACTION_RESET_TIMER)
            .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            .setData(Uri.parse(URI_SCHEME_TIMER_RESET + timerId))
            .putExtra(TimerService.EXTRA_TIMER_ID, timerId)

        val icon: Int = R.drawable.ic_reset
        val title = localizedContext.getText(
            if (isSingleTimerMode || timer.getDeleteAfterUse())
                R.string.delete
            else
                R.string.reset)
        val intent = PendingIntent.getBroadcast(
            context, 0, reset, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        action = NotificationCompat.Action.Builder(icon, title, intent).build()

        val builder = NotificationCompat.Builder(context, NotificationUtils.TIMER_MISSED_NOTIFICATION_CHANNEL_ID)
            .setLocalOnly(true)
            .setShowWhen(false)
            .setAutoCancel(false)
            .setContentTitle(contentTitle)
            .setContentText(contentText)
            .setContentIntent(createShowTimerPendingIntent(context, timerId))
            .setDefaults(0) // No sound on Android 7 and earlier versions
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setSmallIcon(R.drawable.ic_tab_timer_static)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setSortKey(nm.getTimerNotificationMissedSortKey())
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .addAction(action)
            .setColor(ContextCompat.getColor(context, R.color.notificationColor))
            .setGroup(nm.getTimerNotificationGroupKey())

        if (SdkUtils.isAtLeastAndroid7()) {
            builder.setCustomContentView(buildChronometer(context, base, true, contentTitle, contentText))
        } else {
            val preNText = AlarmUtils.getFormattedTime(localizedContext, timer.getWallClockExpirationTime())
            builder.setContentTitle(contentTitle).setContentText(preNText)
        }

        // Reset the timer if user clears notification.
        builder.setDeleteIntent(resetTimerIntent(context, timerId, true))

        val extras = buildSharedExtras(context, timer, base, true)
        extras.putBoolean(context.getPackageName() + ".timerIsMissed", true)
        builder.addExtras(extras)

        return builder.build()
    }

    fun buildSummaryNotification(context: Context, nm: NotificationModel): Notification {
        return NotificationCompat.Builder(context, NotificationUtils.TIMER_MODEL_NOTIFICATION_CHANNEL_ID)
            .setShowWhen(true)
            .setSmallIcon(R.drawable.ic_tab_timer_static)
            .setGroup(nm.getTimerNotificationGroupKey())
            .setGroupSummary(true)
            .setOngoing(true)
            .setContentIntent(createShowTimerPendingIntent(context, -1))
            .setDefaults(0) // No sound on Android 7 and earlier versions
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setLocalOnly(true)
            .setColor(ContextCompat.getColor(context, R.color.notificationColor))
            .build()
    }

    /**
     * @return the Intent to reset the timer if user clears the notification.
     */
    private fun resetTimerIntent(context: Context, timerId: Int, isMissedTimer: Boolean): PendingIntent {
        val dismissIntent = Intent(context, TimerAlertReceiver::class.java)
            .setAction(
                if (isMissedTimer) TimerService.ACTION_RESET_MISSED_TIMERS else TimerService.ACTION_RESET_EXPIRED_TIMERS)
            .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            .setData(Uri.parse(URI_SCHEME_TIMER_RESET + timerId))
            .putExtra(TimerService.EXTRA_TIMER_ID, timerId)

        return PendingIntent.getBroadcast(
            context, timerId, dismissIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /**
     * Builds the list of actions (buttons) for the timer notification.
     */
    private fun buildNotificationActions(context: Context, localizedContext: Context,
                                         timer: Timer): List<NotificationCompat.Action> {

        val actions: MutableList<NotificationCompat.Action> = ArrayList(2)
        val running = timer.isRunning()
        val timerId = timer.getId()

        if (running) {
            // Left button: Pause
            val pause = Intent(context, TimerAlertReceiver::class.java)
                .setAction(TimerService.ACTION_PAUSE_TIMER)
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                .setData(Uri.parse(URI_SCHEME_TIMER_PAUSE + timerId))
                .putExtra(TimerService.EXTRA_TIMER_ID, timerId)

            val intent1 = PendingIntent.getBroadcast(
                context, timerId, pause, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            actions.add(
                NotificationCompat.Action.Builder(
                    R.drawable.ic_fab_pause, localizedContext.getText(R.string.timer_pause), intent1).build())

            // Center Button: -x Minutes
            if (timer.getButtonRemoveTime() != PreferencesDefaultValues.TIMER_TIME_BUTTON_VALUE_ZERO) {
                val removeMinute = Intent(context, TimerAlertReceiver::class.java)
                    .setAction(TimerService.ACTION_REMOVE_CUSTOM_TIME_TO_TIMER)
                    .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                    .setData(Uri.parse(URI_SCHEME_TIMER_REMOVE + timerId))
                    .putExtra(TimerService.EXTRA_TIMER_ID, timerId)

                val intent2 = PendingIntent.getBroadcast(
                    context, timerId, removeMinute, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                actions.add(
                    NotificationCompat.Action.Builder(
                        R.drawable.ic_minus, formatButtonTimeText(localizedContext, timer, false), intent2).build())
            }

            // Right Button: +x Minutes
            if (timer.getButtonAddTime() != PreferencesDefaultValues.TIMER_TIME_BUTTON_VALUE_ZERO) {
                val addMinute = Intent(context, TimerAlertReceiver::class.java)
                    .setAction(TimerService.ACTION_ADD_CUSTOM_TIME_TO_TIMER)
                    .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                    .setData(Uri.parse(URI_SCHEME_TIMER_ADD + timerId))
                    .putExtra(TimerService.EXTRA_TIMER_ID, timerId)

                val intent3 = PendingIntent.getBroadcast(
                    context, timerId, addMinute, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                actions.add(
                    NotificationCompat.Action.Builder(
                        R.drawable.ic_add, formatButtonTimeText(localizedContext, timer, true), intent3).build())
            }
        } else {
            // Left button: Start
            val start = Intent(context, TimerAlertReceiver::class.java)
                .setAction(TimerService.ACTION_START_TIMER)
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                .setData(Uri.parse(URI_SCHEME_TIMER_START + timerId))
                .putExtra(TimerService.EXTRA_TIMER_ID, timerId)

            val intent1 = PendingIntent.getBroadcast(
                context, timerId, start, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            actions.add(
                NotificationCompat.Action.Builder(
                    R.drawable.ic_fab_play, localizedContext.getText(R.string.sw_resume_button), intent1).build())

            // Right Button: Reset
            val reset = Intent(context, TimerAlertReceiver::class.java)
                .setAction(TimerService.ACTION_RESET_TIMER)
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                .setData(Uri.parse(URI_SCHEME_TIMER_RESET + timerId))
                .putExtra(TimerService.EXTRA_TIMER_ID, timerId)

            val intent = PendingIntent.getBroadcast(
                context, timerId, reset, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            actions.add(
                NotificationCompat.Action.Builder(
                    R.drawable.ic_reset, localizedContext.getText(R.string.reset), intent).build())
        }

        return actions
    }

    /**
     * Creates the shared extras bundle for third-party apps to display active timers.
     */
    private fun buildSharedExtras(context: Context, timer: Timer, base: Long, running: Boolean): Bundle {
        val extras = Bundle()

        if (running) {
            extras.putLong("android.chronometerBase", base)
            extras.putBoolean("android.chronometerCountDown", true)
            extras.putBoolean(Notification.EXTRA_SHOW_CHRONOMETER, true)
        } else {
            extras.putBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false)
        }

        extras.putBoolean(context.getPackageName() + ".timerIsRunning", running)
        extras.putLong(context.getPackageName() + ".timerRemainingMs", timer.getRemainingTime())

        return extras
    }

    @RequiresApi(Build.VERSION_CODES.N)
    private fun buildChronometer(context: Context, base: Long, running: Boolean, titleText: CharSequence,
                                 stateText: CharSequence?): RemoteViews {

        val content = RemoteViews(context.getPackageName(), R.layout.chronometer_notif_content)

        if (running) {
            content.setChronometerCountDown(R.id.chronometer, true)
            content.setChronometer(R.id.chronometer, base, null, true)
        } else {
            val remainingMillis = base - SystemClock.elapsedRealtime()
            val remainingSeconds = remainingMillis / 1000
            var pausedTimeString = DateUtils.formatElapsedTime(remainingSeconds)

            if (remainingMillis < 0) {
                pausedTimeString = "− " + DateUtils.formatElapsedTime(Math.abs(remainingSeconds))
            }

            content.setTextViewText(R.id.chronometer, pausedTimeString)
        }

        content.setTextViewText(R.id.title, titleText)
        content.setTextViewText(R.id.state, stateText)
        return content
    }

    companion object {

        private const val URI_SCHEME_TIMER_START = "timer:start:"
        private const val URI_SCHEME_TIMER_PAUSE = "timer:pause:"
        private const val URI_SCHEME_TIMER_RESET = "timer:reset:"
        private const val URI_SCHEME_TIMER_SHOW = "timer:show:"
        private const val URI_SCHEME_TIMER_ADD = "timer:add:"
        private const val URI_SCHEME_TIMER_REMOVE = "timer:remove:"

        private const val REQUEST_CODE_UPCOMING = 0

        /**
         * @param timer the timer on which to base the chronometer display
         * @return the time at which the chronometer will/did reach 0:00 in realtime
         */
        @JvmStatic
        private fun getChronometerBase(timer: Timer): Long {
            // The in-app timer display rounds *up* to the next second for positive timer values. Mirror
            // that behavior in the notification's Chronometer by padding in an extra second as needed.
            val remaining = timer.getRemainingTime()

            // If the timer is paused, align the notification's Chronometer with the in-app
            // display's rounded-up value. This prevents render delay desynchronization.
            if (timer.isPaused() && remaining > 0) {
                val displaySeconds = Math.ceil(remaining / 1000.0).toLong()

                // Add a 500ms buffer to absorb system rendering delays, ensuring the
                // Chronometer (which truncates downwards) displays the correct rounded second.
                return SystemClock.elapsedRealtime() + (displaySeconds * 1000) + 500
            }

            // The in-app timer display rounds *up* to the next second for positive timer values. Mirror
            // that behavior in the notification's Chronometer by padding in an extra second as needed.
            val adjustedRemaining = if (remaining < 0) remaining else remaining + DateUtils.SECOND_IN_MILLIS

            // Chronometer will/did reach 0:00 adjustedRemaining milliseconds from now.
            return SystemClock.elapsedRealtime() + adjustedRemaining
        }

        /**
         * @return the Intent to load the app and show the timer when the notification is tapped.
         */
        @JvmStatic
        private fun createShowTimerPendingIntent(context: Context, timerId: Int): PendingIntent {
            val showApp = Intent(context, DeskClock::class.java)
                .setAction(TimerService.ACTION_SHOW_TIMER)
                .setData(Uri.parse(URI_SCHEME_TIMER_SHOW + timerId))
                .putExtra(TimerService.EXTRA_TIMER_ID, timerId)
                .putExtra(Events.EXTRA_EVENT_LABEL, R.string.label_notification)

            return Utils.pendingActivityIntent(context, showApp)
        }

        @JvmStatic
        private fun formatButtonTimeText(context: Context, timer: Timer, isAddButton: Boolean): String {
            val customTime = Integer.parseInt(if (isAddButton) timer.getButtonAddTime() else timer.getButtonRemoveTime())
            val minutes = customTime / 60
            val seconds = customTime % 60
            val minText = FormattedTextUtils.getNumberFormattedQuantityString(context, R.plurals.minutes_short, minutes)
            val prefix = if (isAddButton) "+ " else "- "

            if (seconds == 0) {
                return prefix + minText
            }

            val minSecText = minText + " " + seconds

            return prefix + minSecText
        }
    }
}
