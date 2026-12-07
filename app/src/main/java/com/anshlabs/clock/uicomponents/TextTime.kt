/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.uicomponents

import android.content.Context
import android.text.format.DateFormat
import android.util.AttributeSet

import androidx.appcompat.widget.AppCompatTextView
import androidx.annotation.VisibleForTesting

import java.util.Calendar
import java.util.TimeZone

/**
 * Based on {@link android.widget.TextClock}, This widget displays a constant time of day using
 * format specifiers. {@link android.widget.TextClock} doesn't support a non-ticking clock.
 */
open class TextTime : AppCompatTextView {

    private var mFormat12: CharSequence? = null
    private var mFormat24: CharSequence? = null
    private var mFormat: CharSequence? = null
    private var mIs24HourMode = false
    private var mHour = 0
    private var mMinute = 0

    constructor(context: Context) : this(context, null)

    constructor(context: Context, attrs: AttributeSet?) : this(context, attrs, 0)

    constructor(context: Context, attrs: AttributeSet?, defStyle: Int) : super(context, attrs, defStyle)

    fun configure(is24HourMode: Boolean, format12: CharSequence?, format24: CharSequence?) {
        mIs24HourMode = is24HourMode
        mFormat12 = format12
        mFormat24 = format24

        chooseFormat()
        updateTime()
    }

    private fun chooseFormat() {
        if (mIs24HourMode) {
            mFormat = if (mFormat24 == null) DEFAULT_FORMAT_24_HOUR else mFormat24
        } else {
            mFormat = if (mFormat12 == null) DEFAULT_FORMAT_12_HOUR else mFormat12
        }
    }

    fun setTime(hour: Int, minute: Int) {
        if (isInEditMode) {
            return
        }

        mHour = hour
        mMinute = minute
        updateTime()
    }

    private fun updateTime() {
        if (isInEditMode) {
            return
        }

        // Format the time relative to UTC to ensure hour and minute are not adjusted for DST.
        val calendar = Calendar.getInstance()
        calendar.timeZone = TimeZone.getTimeZone("UTC")
        calendar.set(Calendar.HOUR_OF_DAY, mHour)
        calendar.set(Calendar.MINUTE, mMinute)
        val text = DateFormat.format(mFormat, calendar)
        setText(text)
        // Strip away the spans from text so talkback is not confused
        contentDescription = text.toString()
    }

    companion object {
        @VisibleForTesting
        internal val DEFAULT_FORMAT_12_HOUR: CharSequence = "h:mm a"

        @VisibleForTesting
        internal val DEFAULT_FORMAT_24_HOUR: CharSequence = "H:mm"
    }
}
