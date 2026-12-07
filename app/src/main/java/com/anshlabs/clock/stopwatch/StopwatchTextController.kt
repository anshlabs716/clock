/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.stopwatch

import android.content.Context
import android.text.format.DateUtils.HOUR_IN_MILLIS
import android.text.format.DateUtils.MINUTE_IN_MILLIS
import android.text.format.DateUtils.SECOND_IN_MILLIS

import android.widget.TextView

import com.anshlabs.clock.uidata.UiDataModel
import com.anshlabs.clock.utils.FormattedTextUtils

/**
 * A controller which will format a provided time in millis to display as a stopwatch.
 */
class StopwatchTextController(mainTextView: TextView, hundredthsTextView: TextView) {

    private val mMainTextView: TextView = mainTextView
    private val mHundredthsTextView: TextView = hundredthsTextView

    private var mLastTime = Long.MIN_VALUE

    private var mAreMillisecondsDisplayed = true

    fun setMillisecondsDisplayed(displayed: Boolean) {
        if (mAreMillisecondsDisplayed != displayed) {
            mAreMillisecondsDisplayed = displayed

            mLastTime = Long.MIN_VALUE
        }
    }

    fun setTimeString(accumulatedTime: Long) {
        if (mAreMillisecondsDisplayed) {
            // Since time is only displayed to centiseconds, if there is a change at the milliseconds
            // level but not the centiseconds level, we can avoid unnecessary work.
            if (mLastTime / 10 == accumulatedTime / 10) {
                return
            }
        } else {
            // Avoid unnecessary work if the second has not changed.
            if (mLastTime / SECOND_IN_MILLIS == accumulatedTime / SECOND_IN_MILLIS) {
                return
            }
        }

        val hours = (accumulatedTime / HOUR_IN_MILLIS).toInt()
        var remainder = (accumulatedTime % HOUR_IN_MILLIS).toInt()

        val minutes = (remainder / MINUTE_IN_MILLIS).toInt()
        remainder = (remainder % MINUTE_IN_MILLIS).toInt()

        val seconds = (remainder / SECOND_IN_MILLIS).toInt()
        remainder = (remainder % SECOND_IN_MILLIS).toInt()

        if (mAreMillisecondsDisplayed) {
            mHundredthsTextView.text = UiDataModel.getUiDataModel().getFormattedNumber(remainder / 10, 2)
        }

        // Avoid unnecessary computations and garbage creation if seconds have not changed since last layout pass.
        if (!mAreMillisecondsDisplayed || mLastTime / SECOND_IN_MILLIS != accumulatedTime / SECOND_IN_MILLIS) {
            val context: Context = mMainTextView.context
            val time = FormattedTextUtils.getTimeString(context, hours, minutes, seconds)
            mMainTextView.text = time
        }

        mLastTime = accumulatedTime
    }
}
