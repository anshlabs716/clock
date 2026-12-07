/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.uicomponents

import android.content.Context
import android.text.format.DateFormat
import android.util.AttributeSet
import android.util.TypedValue
import android.widget.TextClock

import java.util.Calendar

/**
 * Wrapper around TextClock that automatically re-sizes itself to fit within the given bounds.
 */
class AutoSizingTextClock : TextClock {

    private val mTextSizeHelper: TextSizeHelper?
    private var mSuppressLayout = false

    constructor(context: Context) : this(context, null)

    constructor(context: Context, attrs: AttributeSet?) : this(context, attrs, 0)

    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr) {
        mTextSizeHelper = TextSizeHelper(this)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        mTextSizeHelper!!.onMeasure(widthMeasureSpec, heightMeasureSpec)
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    override fun onTextChanged(text: CharSequence, start: Int, lengthBefore: Int, lengthAfter: Int) {
        super.onTextChanged(text, start, lengthBefore, lengthAfter)
        val textSizeHelper = mTextSizeHelper
        if (textSizeHelper != null) {
            if (lengthBefore != lengthAfter) {
                mSuppressLayout = false
            }
            textSizeHelper.onTextChanged(lengthBefore, lengthAfter)
        } else {
            requestLayout()
        }
    }

    override fun setText(text: CharSequence, type: BufferType) {
        mSuppressLayout = true
        super.setText(text, type)
        mSuppressLayout = false
    }

    override fun requestLayout() {
        if (mTextSizeHelper == null || mTextSizeHelper!!.shouldIgnoreRequestLayout()) {
            if (!mSuppressLayout) {
                super.requestLayout()
            }
        }
    }

    fun applyUserPreferredTextSizeSp(sizeSp: Float) {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        mTextSizeHelper!!.setMaxTextSize(textSize)
    }

    /**
     * Freezes the TextClock at a specific time (useful for previewing).
     */
    fun setStaticTime(hour: Int, minute: Int) {
        val calendar = Calendar.getInstance()
        calendar[Calendar.HOUR_OF_DAY] = hour
        calendar[Calendar.MINUTE] = minute

        val formattedTime = DateFormat.getTimeFormat(context).format(calendar.time)

        // Wrap the time in single quotes to force TextClock to display it as literal text, ignoring any format patterns.
        val escapedTime = "'" + formattedTime.replace("'", "''") + "'"

        format12Hour = escapedTime
        format24Hour = escapedTime
    }
}
