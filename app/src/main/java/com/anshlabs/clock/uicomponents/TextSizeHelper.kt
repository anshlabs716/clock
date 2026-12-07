/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.uicomponents

import android.text.Layout
import android.text.TextPaint
import android.text.TextUtils
import android.view.View
import android.util.TypedValue
import android.widget.TextView

/**
 * A TextView which automatically re-sizes its text to fit within its boundaries.
 */
class TextSizeHelper(view: TextView) {

    // The text view whose size this class controls.
    private val mTextView: TextView = view

    // Text paint used for measuring.
    private val mMeasurePaint = TextPaint()

    // The maximum size the text is allowed to be (in pixels).
    private var mMaxTextSize: Float

    // The maximum width the text is allowed to be (in pixels).
    private var mWidthConstraint = Int.MAX_VALUE

    // The maximum height the text is allowed to be (in pixels).
    private var mHeightConstraint = Int.MAX_VALUE

    // When {@code true} calls to {@link #requestLayout()} should be ignored.
    private var mIgnoreRequestLayout = false

    init {
        mMaxTextSize = view.textSize
    }

    fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        var widthConstraint = Int.MAX_VALUE
        if (View.MeasureSpec.getMode(widthMeasureSpec) != View.MeasureSpec.UNSPECIFIED) {
            widthConstraint = View.MeasureSpec.getSize(widthMeasureSpec) - mTextView.compoundPaddingLeft - mTextView.compoundPaddingRight
        }

        var heightConstraint = Int.MAX_VALUE
        if (View.MeasureSpec.getMode(heightMeasureSpec) != View.MeasureSpec.UNSPECIFIED) {
            heightConstraint = View.MeasureSpec.getSize(heightMeasureSpec) - mTextView.compoundPaddingTop - mTextView.compoundPaddingBottom
        }

        if (mTextView.isLayoutRequested || mWidthConstraint != widthConstraint || mHeightConstraint != heightConstraint) {
            mWidthConstraint = widthConstraint
            mHeightConstraint = heightConstraint

            adjustTextSize()
        }
    }

    fun onTextChanged(lengthBefore: Int, lengthAfter: Int) {
        // The length of the text has changed, request layout to recalculate the current text
        // size. This is necessary to work around an optimization in TextView#checkForRelayout()
        // which will avoid re-layout when the view has a fixed layout width.
        if (lengthBefore != lengthAfter) {
            mTextView.requestLayout()
        }
    }

    fun shouldIgnoreRequestLayout(): Boolean {
        return !mIgnoreRequestLayout
    }

    private fun adjustTextSize() {
        val text = mTextView.text
        var textSize = mMaxTextSize
        if (!TextUtils.isEmpty(text) && (mWidthConstraint < Int.MAX_VALUE || mHeightConstraint < Int.MAX_VALUE)) {
            mMeasurePaint.set(mTextView.paint)

            var minTextSize = 1f
            var maxTextSize = mMaxTextSize
            while (maxTextSize >= minTextSize) {
                val midTextSize = Math.round((maxTextSize + minTextSize) / 2f).toFloat()
                mMeasurePaint.textSize = midTextSize

                val width = Layout.getDesiredWidth(text, mMeasurePaint)
                val height = mMeasurePaint.getFontMetricsInt(null).toFloat()
                if (width > mWidthConstraint || height > mHeightConstraint) {
                    maxTextSize = midTextSize - 1f
                } else {
                    textSize = midTextSize
                    minTextSize = midTextSize + 1f
                }
            }
        }

        if (mTextView.textSize != textSize) {
            mIgnoreRequestLayout = true
            mTextView.setTextSize(TypedValue.COMPLEX_UNIT_PX, textSize)
            mIgnoreRequestLayout = false
        }
    }

    fun setMaxTextSize(sizePx: Float) {
        mMaxTextSize = sizePx
    }
}
