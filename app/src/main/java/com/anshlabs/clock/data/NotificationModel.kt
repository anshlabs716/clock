/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.data

/**
 * Data that must be coordinated across all notifications is accessed via this model.
 */
class NotificationModel {

    private var mApplicationInForeground = false

    companion object {

        private const val UNEXPIRED_TIMER_NOTIFICATION_BASE_ID = 1000
    }

    /**
     * @return {@code true} while the application is open in the foreground
     */
    internal fun isApplicationInForeground(): Boolean {
        return mApplicationInForeground
    }

    /**
     * @param inForeground {@code true} to indicate the application is open in the foreground
     */
    internal fun setApplicationInForeground(inForeground: Boolean) {
        mApplicationInForeground = inForeground
    }

    //
    // Notification IDs
    //
    // Used elsewhere:
    // Integer.MAX_VALUE - 4 in AlarmNotifications
    // Integer.MAX_VALUE - 5 in AlarmNotifications
    // Integer.MAX_VALUE - 6 in KeepAliveService
    // Integer.MAX_VALUE - 7 in AlarmNotifications
    //

    /**
     * @return a value that identifies the stopwatch notification
     */
    internal fun getStopwatchNotificationId(): Int {
        return Int.MAX_VALUE - 1
    }

    /**
     * @return a value that identifies the notification for running/paused timers
     */
    fun getUnexpiredTimerNotificationId(timerId: Int): Int {
        return UNEXPIRED_TIMER_NOTIFICATION_BASE_ID + timerId
    }

    /**
     * @return a value that identifies the summary notification for running/paused timers
     */
    internal fun getSummaryNotificationId(): Int {
        return Int.MAX_VALUE - 2
    }

    /**
     * @return a value that identifies the notification for expired timers
     */
    internal fun getExpiredTimerNotificationId(): Int {
        return Int.MAX_VALUE - 3
    }

    /**
     * @return a value that identifies the notification for missed timers
     */
    internal fun getMissedTimerNotificationId(timerId: Int): Int {
        return Int.MAX_VALUE - 8 - timerId
    }

    //
    // Notification Group keys
    //
    // Used elsewhere:
    // "1" in AlarmNotifications
    // "4" in AlarmNotifications

    /**
     * @return the group key for the timer notification
     */
    @SuppressWarnings("SameReturnValue")
    internal fun getTimerNotificationGroupKey(): String {
        return "2"
    }

    /**
     * @return the group key for the expired timer notification
     */
    @SuppressWarnings("SameReturnValue")
    fun getExpiredTimerNotificationGroupKey(): String {
        return "5"
    }

    //
    // Notification Sort keys
    //

    /**
     * @return the sort key for the missed timer notification
     */
    @SuppressWarnings("SameReturnValue")
    internal fun getTimerNotificationMissedSortKey(): String {
        return "0"
    }

    /**
     * @return the sort key for the timer notification
     */
    @SuppressWarnings("SameReturnValue")
    internal fun getTimerNotificationSortKey(): String {
        return "1"
    }

    /**
     * @return the sort key for the expired timer notification
     */
    @SuppressWarnings("SameReturnValue")
    fun getExpiredTimerNotificationSortKey(): String {
        return "2"
    }

}
