/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.uicomponents

import android.content.Context
import android.util.AttributeSet

import androidx.appcompat.widget.AppCompatTextView

/**
 * A TextView which automatically re-sizes its text to fit within its boundaries.
 */
class AutoSizingTextView : AppCompatTextView {

    private val mTextSizeHelper: TextSizeHelper?

    constructor(context: Context) : this(context, null)

    constructor(context: Context, attrs: AttributeSet?) : this(context, attrs, android.R.attr.textViewStyle)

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
            textSizeHelper.onTextChanged(lengthBefore, lengthAfter)
        } else {
            requestLayout()
        }
    }

    override fun requestLayout() {
        if (mTextSizeHelper == null || mTextSizeHelper!!.shouldIgnoreRequestLayout()) {
            super.requestLayout()
        }
    }
}
