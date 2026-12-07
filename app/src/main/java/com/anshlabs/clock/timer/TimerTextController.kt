/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.timer

import android.text.format.DateUtils.HOUR_IN_MILLIS
import android.text.format.DateUtils.MINUTE_IN_MILLIS
import android.text.format.DateUtils.SECOND_IN_MILLIS

import android.widget.TextView

import com.anshlabs.clock.utils.FormattedTextUtils

/**
 * A controller which will format a provided time in millis to display as a timer.
 */
data class TimerTextController(val mTextView: TextView) {

    fun setTimeString(remainingTime: Long) {
        var remainingTime = remainingTime
        var isNegative = false
        if (remainingTime < 0) {
            remainingTime = -remainingTime
            isNegative = true
        }

        var hours = (remainingTime / HOUR_IN_MILLIS).toInt()
        var remainder = (remainingTime % HOUR_IN_MILLIS).toInt()

        var minutes = (remainder / MINUTE_IN_MILLIS).toInt()
        remainder = (remainder % MINUTE_IN_MILLIS).toInt()

        var seconds = (remainder / SECOND_IN_MILLIS).toInt()
        remainder = (remainder % SECOND_IN_MILLIS).toInt()

        // Round up to the next second
        if (!isNegative && remainder != 0) {
            seconds++
            if (seconds == 60) {
                seconds = 0
                minutes++
                if (minutes == 60) {
                    minutes = 0
                    hours++
                }
            }
        }

        var time = FormattedTextUtils.getTimeString(mTextView.context, hours, minutes, seconds)
        if (isNegative && !(hours == 0 && minutes == 0 && seconds == 0)) {
            time = "−" + time
        }

        mTextView.text = time
    }
}
