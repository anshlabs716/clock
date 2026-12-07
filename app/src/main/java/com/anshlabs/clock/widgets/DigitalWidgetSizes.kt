// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.widgets

import android.graphics.Bitmap
import java.lang.Math.max
import java.lang.Math.round
import java.util.Locale

/**
 * Represents the target and measured dimensions of a digital widget layout.
 *
 *
 * Used to calculate optimal font and icon sizes based on available space,
 * and to detect layout violations when rendering RemoteViews.
 *
 */
class DigitalWidgetSizes(targetWidthPx: Int, targetHeightPx: Int, largestClockFontSizePx: Int) {

    @JvmField
    val mTargetWidthPx: Int = targetWidthPx

    @JvmField
    val mTargetHeightPx: Int = targetHeightPx
    private val mLargestFontSizePx: Int = largestClockFontSizePx
    private val mSmallestFontSizePx: Int = 1

    @JvmField
    var mIconBitmap: Bitmap? = null

    @JvmField
    var mLabelBitmap: Bitmap? = null

    @JvmField
    var mMeasuredWidthPx: Int = 0

    @JvmField
    var mMeasuredHeightPx: Int = 0

    @JvmField
    var mMeasuredTextWidthPx: Int = 0

    @JvmField
    var mMeasuredTextForCustomColorWidthPx: Int = 0

    @JvmField
    var mMeasuredTextHeightPx: Int = 0

    @JvmField
    var mMeasuredTextForCustomColorHeightPx: Int = 0

    /**
     * The size of the font to use on the date / next alarm time fields.
     */
    @JvmField
    var mFontSizePx: Int = 0

    /**
     * The size of the time zone font.
     */
    @JvmField
    var mTimeZoneFontSizePx: Int = 0

    /**
     * The size of the widget font.
     */
    @JvmField
    var mWidgetFontSizePx: Int = 0

    @JvmField
    var mIconFontSizePx: Int = 0

    @JvmField
    var mIconPaddingPx: Int = 0

    companion object {
        private fun append(builder: StringBuilder, format: String, vararg args: Any?) {
            builder.append(String.format(Locale.ENGLISH, format, *args))
        }
    }

    fun getLargestFontSizePx(): Int {
        return mLargestFontSizePx
    }

    fun getSmallestFontSizePx(): Int {
        return mSmallestFontSizePx
    }

    fun getWidgetFontSizePx(): Int {
        return mWidgetFontSizePx
    }

    fun setWidgetFontSizePx(widgetFontSizePx: Int, fontScaleFactor: Float) {
        mWidgetFontSizePx = widgetFontSizePx
        mFontSizePx = max(1, round(widgetFontSizePx / fontScaleFactor))
        mTimeZoneFontSizePx = (mFontSizePx * 0.7f).toInt()
        mIconFontSizePx = (mFontSizePx * 1.4f).toInt()
        mIconPaddingPx = mFontSizePx / 3
    }

    /**
     * @return the amount of widget height available to the world cities list
     */
    fun getListHeight(): Int {
        return mTargetHeightPx - mMeasuredHeightPx
    }

    fun hasViolations(): Boolean {
        return mMeasuredWidthPx > mTargetWidthPx || mMeasuredHeightPx > mTargetHeightPx
    }

    fun newSize(): DigitalWidgetSizes {
        return DigitalWidgetSizes(mTargetWidthPx, mTargetHeightPx, mLargestFontSizePx)
    }

    override fun toString(): String {
        val builder = StringBuilder(1000)
        builder.append("\n")
        append(builder, "Target dimensions: %dpx x %dpx\n",
            mTargetWidthPx, mTargetHeightPx)
        append(builder, "Last valid widget container measurement: %dpx x %dpx\n",
            mMeasuredWidthPx, mMeasuredHeightPx)
        append(builder, "Last text clock measurement: %dpx x %dpx\n",
            mMeasuredTextWidthPx, mMeasuredTextHeightPx)
        append(builder, "Last text clock measurement: %dpx x %dpx\n",
            mMeasuredTextForCustomColorWidthPx, mMeasuredTextForCustomColorHeightPx)

        if (mMeasuredWidthPx > mTargetWidthPx) {
            append(builder, "Measured width %dpx exceeded widget width %dpx\n",
                mMeasuredWidthPx, mTargetWidthPx)
        }
        if (mMeasuredHeightPx > mTargetHeightPx) {
            append(builder, "Measured height %dpx exceeded widget height %dpx\n",
                mMeasuredHeightPx, mTargetHeightPx)
        }
        append(builder, "Clock font: %dpx\n", mWidgetFontSizePx)
        return builder.toString()
    }
}
