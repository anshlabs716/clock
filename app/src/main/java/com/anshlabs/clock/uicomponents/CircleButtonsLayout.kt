/*
 * Copyright (C) 2013 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.uicomponents

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.FrameLayout

import androidx.core.util.TypedValueCompat.dpToPx

import com.anshlabs.clock.R
import com.google.android.material.progressindicator.CircularProgressIndicator

/**
 * This class adjusts the location of the reset button.
 */
open class CircleButtonsLayout : FrameLayout {

    private val mDiamOffset: Float

    @Suppress("unused")
    constructor(context: Context) : this(context, null)

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs) {
        val strokeSize = dpToPx(6f, resources.displayMetrics)
        mDiamOffset = strokeSize * 2
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // We must call onMeasure both before and after re-measuring our views because the circle
        // may not always be drawn here yet. The first onMeasure will force the circle to be drawn,
        // and the second will force our re-measurements to take effect.
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        remeasureViews()
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    protected fun remeasureViews() {
        val progressIndicator = findViewById<CircularProgressIndicator>(R.id.circular_progress_indicator)
        val resetButton = findViewById<View>(R.id.reset_button)

        val frameWidth = measuredWidth
        val frameHeight = measuredHeight
        val minBound = Math.min(frameWidth, frameHeight)

        if (minBound <= 0) {
            return
        }

        val circleDiam = (minBound - mDiamOffset).toInt()

        if (progressIndicator != null) {
            if (progressIndicator.indicatorSize != circleDiam) {
                progressIndicator.indicatorSize = circleDiam
            }
        }

        if (resetButton != null) {
            val params = resetButton.layoutParams as MarginLayoutParams
            params.bottomMargin = circleDiam / 8
            if (minBound == frameWidth) {
                params.bottomMargin += (frameHeight - frameWidth) / 2
            }

            resetButton.layoutParams = params
        }

    }
}
