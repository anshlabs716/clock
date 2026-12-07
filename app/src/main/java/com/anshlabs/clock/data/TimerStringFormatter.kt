/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.data

import android.annotation.SuppressLint
import android.content.Context
import android.text.format.DateUtils.HOUR_IN_MILLIS
import android.text.format.DateUtils.MINUTE_IN_MILLIS
import android.text.format.DateUtils.SECOND_IN_MILLIS

import androidx.annotation.StringRes

import com.anshlabs.clock.R
import com.anshlabs.clock.utils.FormattedTextUtils

class TimerStringFormatter {

    companion object {

        /**
         * Format "7 hours 52 minutes 14 seconds remaining"
         */
        @SuppressLint("StringFormatInvalid")
        @JvmStatic
        fun formatTimeRemaining(context: Context, remainingTime: Long, shouldShowSeconds: Boolean): String? {
            var roundedHours = (remainingTime / HOUR_IN_MILLIS).toInt()
            var roundedMinutes = (remainingTime / MINUTE_IN_MILLIS % 60).toInt()
            var roundedSeconds = (remainingTime / SECOND_IN_MILLIS % 60).toInt()

            val seconds: Int
            val minutes: Int
            val hours: Int
            if (remainingTime % SECOND_IN_MILLIS != 0L && shouldShowSeconds) {
                // Add 1 because there's a partial second.
                roundedSeconds += 1
                if (roundedSeconds == 60) {
                    // Wind back and fix the hours and minutes as needed.
                    seconds = 0
                    roundedMinutes += 1
                    if (roundedMinutes == 60) {
                        minutes = 0
                        roundedHours += 1
                    } else {
                        minutes = roundedMinutes
                    }
                } else {
                    seconds = roundedSeconds
                    minutes = roundedMinutes
                }
            } else {
                // Already perfect precision, or we don't want to consider seconds at all.
                seconds = roundedSeconds
                minutes = roundedMinutes
            }
            hours = roundedHours

            val minSeq = FormattedTextUtils.getNumberFormattedQuantityString(
                context, R.plurals.minutes, minutes)
            val hourSeq = FormattedTextUtils.getNumberFormattedQuantityString(
                context, R.plurals.hours, hours)
            val secSeq = FormattedTextUtils.getNumberFormattedQuantityString(
                context, R.plurals.seconds, seconds)

            // The verb "remaining" may have to change tense for singular subjects in some languages.
            val remainingSuffix = context.getString(
                if (minutes > 1 || hours > 1 || seconds > 1)
                    R.string.timer_remaining_multiple
                else
                    R.string.timer_remaining_single)

            val showHours = hours > 0
            val showMinutes = minutes > 0
            val showSeconds = (seconds > 0) && shouldShowSeconds

            var formatStringId = -1
            if (showHours) {
                if (showMinutes) {
                    if (showSeconds) {
                        formatStringId = R.string.timer_notifications_hours_minutes_seconds
                    } else {
                        formatStringId = R.string.timer_notifications_hours_minutes
                    }
                } else if (showSeconds) {
                    formatStringId = R.string.timer_notifications_hours_seconds
                } else {
                    formatStringId = R.string.timer_notifications_hours
                }
            } else if (showMinutes) {
                if (showSeconds) {
                    formatStringId = R.string.timer_notifications_minutes_seconds
                } else {
                    formatStringId = R.string.timer_notifications_minutes
                }
            } else if (showSeconds) {
                formatStringId = R.string.timer_notifications_seconds
            } else if (!shouldShowSeconds) {
                formatStringId = R.string.timer_notifications_less_min
            }

            if (formatStringId == -1) {
                return null
            }
            return String.format(context.getString(formatStringId), hourSeq, minSeq, remainingSuffix, secSeq)
        }

        @JvmStatic
        fun formatString(context: Context, @StringRes stringResId: Int, buttonTime: String, currentTime: Long,
                         shouldShowSeconds: Boolean): String {

            return String.format(context.getString(stringResId), buttonTime, formatTimeRemaining(context, currentTime, shouldShowSeconds))
        }
    }
}
