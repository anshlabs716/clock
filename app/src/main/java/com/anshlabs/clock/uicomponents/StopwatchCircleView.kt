/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.uicomponents

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.util.DisplayMetrics
import android.view.View

import androidx.core.util.TypedValueCompat.dpToPx

import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.Lap
import com.anshlabs.clock.data.Stopwatch
import com.anshlabs.clock.utils.ThemeUtils
import com.google.android.material.color.MaterialColors

/**
 * Custom view that draws a reference lap as a circle when one exists.
 */
class StopwatchCircleView : View {

    /**
     * An amount to subtract from the true radius to account for drawing thicknesses.
     */
    private val mRadiusOffset: Float

    private val mCompletedPaint = Paint()
    private val mRemainingPaint = Paint()
    private val mCapPaint = Paint()
    private val mMarkerPaint = Paint()

    private val mArcRect = RectF()

    private val mDisplayMetrics: DisplayMetrics
    private val mDataModel: DataModel

    constructor(context: Context) : this(context, null)

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs) {
        mDataModel = DataModel.getDataModel()
        mDisplayMetrics = resources.displayMetrics
        val dotDiameter = dpToPx(12f, mDisplayMetrics).toInt().toFloat()
        val strokeSize = dpToPx(6f, mDisplayMetrics).toInt()
        val markerStrokeSize = dpToPx(4f, mDisplayMetrics).toInt()

        mRadiusOffset = ThemeUtils.calculateRadiusOffset(strokeSize.toFloat(), dotDiameter, markerStrokeSize.toFloat())

        val remainingArcColor = MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnPrimaryContainer, Color.BLACK)
        val completedArcColor = MaterialColors.getColor(context, com.google.android.material.R.attr.colorPrimaryInverse, Color.BLACK)

        mCompletedPaint.isAntiAlias = true
        mCompletedPaint.style = Paint.Style.STROKE
        mCompletedPaint.strokeWidth = strokeSize.toFloat()
        mCompletedPaint.color = completedArcColor

        mCapPaint.isAntiAlias = true
        mCapPaint.style = Paint.Style.STROKE
        mCapPaint.strokeCap = Paint.Cap.ROUND
        mCapPaint.strokeWidth = strokeSize.toFloat()
        mCapPaint.color = completedArcColor

        mRemainingPaint.isAntiAlias = true
        mRemainingPaint.style = Paint.Style.STROKE
        mRemainingPaint.strokeWidth = strokeSize.toFloat()
        mRemainingPaint.color = remainingArcColor

        mMarkerPaint.isAntiAlias = true
        mMarkerPaint.style = Paint.Style.STROKE
        mMarkerPaint.strokeCap = Paint.Cap.ROUND
        mMarkerPaint.strokeWidth = markerStrokeSize.toFloat()
        mMarkerPaint.color = remainingArcColor
    }

    override fun onDraw(canvas: Canvas) {
        // Compute the size and location of the circle to be drawn.
        val xCenter = width / 2
        val yCenter = height / 2
        val radius = Math.min(xCenter, yCenter) - mRadiusOffset

        val laps = getLaps()

        // If a reference lap does not exist or should not be drawn, draw a simple circle.
        if (laps.isEmpty() || !mDataModel.canAddMoreLaps()) {
            canvas.drawCircle(xCenter.toFloat(), yCenter.toFloat(), radius, mRemainingPaint)
            return
        }

        // The first lap is the reference lap to which all future laps are compared.
        val stopwatch = getStopwatch()
        val lapCount = laps.size
        val firstLap = laps[lapCount - 1]
        val priorLap = laps[0]
        val firstLapTime = firstLap.getLapTime()
        val currentLapTime = stopwatch.getTotalTime() - priorLap.getAccumulatedTime()

        // Draw a combination of red and white arcs to create a circle.
        mArcRect.top = yCenter - radius
        mArcRect.bottom = yCenter + radius
        mArcRect.left = xCenter - radius
        mArcRect.right = xCenter + radius
        val completedPercent = Math.min(currentLapTime.toFloat() / firstLapTime.toFloat(), 1.0f)
        val remainingPercent = 1 - (if (completedPercent > 1) 1f else completedPercent)

        // Draw an arc to indicate the amount of reference lap that remains.
        canvas.drawArc(mArcRect, 270 + (1 - remainingPercent) * 360, remainingPercent * 360, false, mRemainingPaint)

        // Draw an arc to indicate the amount of reference lap completed.
        canvas.drawArc(mArcRect, 270f, completedPercent * 360, false, mCompletedPaint)

        // Simulate a rounded at the end of the arc by drawing a point
        if (completedPercent > 0f && completedPercent < 1f) {
            val endAngleDeg = 270 + completedPercent * 360
            val endAngleRad = Math.toRadians(endAngleDeg.toDouble())

            val endX = xCenter + radius * Math.cos(endAngleRad).toFloat()
            val endY = yCenter + radius * Math.sin(endAngleRad).toFloat()

            canvas.drawPoint(endX, endY, mCapPaint)
        }

        // Starting on lap 2, a marker can be drawn indicating where the prior lap ended.
        if (lapCount > 1) {
            val angleFactor = 360f / firstLapTime
            val markerAngleDeg = 270 + (priorLap.getLapTime().toFloat() * angleFactor)
            val markerAngleRad = Math.toRadians(markerAngleDeg.toDouble())

            val markerLength = dpToPx(14f, mDisplayMetrics).toInt().toFloat()

            val startX = xCenter + (radius - markerLength / 2) * Math.cos(markerAngleRad).toFloat()
            val startY = yCenter + (radius - markerLength / 2) * Math.sin(markerAngleRad).toFloat()
            val endX = xCenter + (radius + markerLength / 2) * Math.cos(markerAngleRad).toFloat()
            val endY = yCenter + (radius + markerLength / 2) * Math.sin(markerAngleRad).toFloat()

            canvas.drawLine(startX, startY, endX, endY, mMarkerPaint)
        }

        // Only redraw continuously while the timer is running
        if (stopwatch.isRunning()) {
            postInvalidateOnAnimation()
        }
    }

    /**
     * Start the animation if it is not currently running.
     */
    fun update() {
        postInvalidateOnAnimation()
    }

    private fun getStopwatch(): Stopwatch {
        return mDataModel.getStopwatch()
    }

    private fun getLaps(): List<Lap> {
        return mDataModel.getLaps()
    }
}
