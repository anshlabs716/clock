// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.uicomponents

import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.drawable.Drawable
import android.os.SystemClock
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.roundToInt

/**
 * Drawable for the Clock tab in the bottom navigation bar whose hands track the real current time.
 */
class LiveTabClockDrawable(
    private var mIntrinsicSizePx: Int = 72
) : Drawable() {

    private var mState = ClockState(mIntrinsicSizePx)

    private val mRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.WHITE
    }

    private val mHandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Color.WHITE
    }

    private val mSecondPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        color = Color.WHITE
    }

    private var mTintList: ColorStateList? = null
    private var mColorFilter: ColorFilter? = null
    private var mAlpha = 255
    private var mCalendar = Calendar.getInstance()
    private var mIsTickScheduled = false

    private val mTicker = Runnable {
        mIsTickScheduled = false
        invalidateSelf()
        scheduleNextTick()
    }

    private fun scheduleNextTick() {
        if (!isVisible || mIsTickScheduled) return
        val now = System.currentTimeMillis()
        val delay = 1000L - (now % 1000L)
        mIsTickScheduled = true
        scheduleSelf(mTicker, SystemClock.uptimeMillis() + delay)
    }

    override fun setVisible(visible: Boolean, restart: Boolean): Boolean {
        val changed = super.setVisible(visible, restart)
        if (visible) {
            if (changed || restart) {
                unscheduleSelf(mTicker)
                mIsTickScheduled = false
                mCalendar = Calendar.getInstance(TimeZone.getDefault())
            }
            scheduleNextTick()
        } else {
            unscheduleSelf(mTicker)
            mIsTickScheduled = false
        }
        return changed
    }

    override fun getIntrinsicWidth(): Int = mIntrinsicSizePx

    override fun getIntrinsicHeight(): Int = mIntrinsicSizePx

    override fun isStateful(): Boolean = true

    override fun onStateChange(state: IntArray): Boolean {
        val tintList = mTintList ?: return false
        val color = tintList.getColorForState(state, tintList.defaultColor)
        applyActiveColor(color)
        invalidateSelf()
        return true
    }

    private fun applyActiveColor(color: Int) {
        val finalColor = Color.argb(
            ((Color.alpha(color) * mAlpha) / 255f).roundToInt().coerceIn(0, 255),
            Color.red(color),
            Color.green(color),
            Color.blue(color)
        )
        mRingPaint.color = finalColor
        mHandPaint.color = finalColor
        mSecondPaint.color = finalColor
    }

    override fun setTint(tintColor: Int) {
        setTintList(ColorStateList.valueOf(tintColor))
    }

    override fun setTintList(tint: ColorStateList?) {
        mTintList = tint
        val color = tint?.getColorForState(state, tint.defaultColor) ?: Color.WHITE
        applyActiveColor(color)
        invalidateSelf()
    }

    override fun setTintMode(tintMode: PorterDuff.Mode?) {
        invalidateSelf()
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return

        if (isVisible && !mIsTickScheduled) {
            scheduleNextTick()
        }

        val size = minOf(b.width(), b.height()).toFloat()
        val cx = b.exactCenterX()
        val cy = b.exactCenterY()
        val unit = size / 24f

        val baseColor = mTintList?.getColorForState(state, mTintList!!.defaultColor) ?: Color.WHITE
        applyActiveColor(baseColor)
        mRingPaint.colorFilter = mColorFilter
        mHandPaint.colorFilter = mColorFilter
        mSecondPaint.colorFilter = mColorFilter

        // Outer circle ring matching Material clock 24dp viewport
        mRingPaint.strokeWidth = 2.0f * unit
        canvas.drawCircle(cx, cy, 9.0f * unit, mRingPaint)

        mCalendar.timeInMillis = System.currentTimeMillis()
        val hour = mCalendar.get(Calendar.HOUR)
        val minute = mCalendar.get(Calendar.MINUTE)
        val second = mCalendar.get(Calendar.SECOND)

        val hourAngle = (hour % 12) * 30f + minute * 0.5f
        val minuteAngle = minute * 6f + second * 0.1f
        val secondAngle = second * 6f

        mHandPaint.strokeWidth = 1.9f * unit

        // Hour hand
        canvas.save()
        canvas.rotate(hourAngle, cx, cy)
        canvas.drawLine(cx, cy, cx, cy - 4.3f * unit, mHandPaint)
        canvas.restore()

        // Minute hand
        canvas.save()
        canvas.rotate(minuteAngle, cx, cy)
        canvas.drawLine(cx, cy, cx, cy - 6.3f * unit, mHandPaint)
        canvas.restore()

        // Second hand
        mSecondPaint.strokeWidth = 1.0f * unit
        canvas.save()
        canvas.rotate(secondAngle, cx, cy)
        canvas.drawLine(cx, cy, cx, cy - 7.0f * unit, mSecondPaint)
        canvas.restore()
    }

    override fun setAlpha(alpha: Int) {
        mAlpha = alpha.coerceIn(0, 255)
        val baseColor = mTintList?.getColorForState(state, mTintList!!.defaultColor) ?: Color.WHITE
        applyActiveColor(baseColor)
        invalidateSelf()
    }

    override fun getAlpha(): Int = mAlpha

    override fun setColorFilter(colorFilter: ColorFilter?) {
        mColorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    override fun mutate(): Drawable = this

    override fun getConstantState(): ConstantState = mState

    private class ClockState(private val sizePx: Int) : ConstantState() {
        override fun newDrawable(): Drawable = LiveTabClockDrawable(sizePx)
        override fun getChangingConfigurations(): Int = 0
    }

    companion object {
        fun forDensity(density: Float): LiveTabClockDrawable {
            return LiveTabClockDrawable((24f * density).roundToInt().coerceAtLeast(24))
        }
    }
}
