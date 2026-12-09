// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.uicomponents

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.os.SystemClock
import java.util.Calendar
import java.util.TimeZone

/**
 * Drawable rendering the normal blue Clock app icon with hour, minute, and second hands
 * ticking continuously in real time.
 */
class LiveClockIconDrawable : Drawable() {

    private val mBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2196F3")
        style = Paint.Style.FILL
    }

    private val mHandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val mSecondPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E53935")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val mCenterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#9E9E9E")
        style = Paint.Style.FILL
    }

    private val mHourPath = Path()
    private val mMinutePath = Path()
    private var mCalendar: Calendar = Calendar.getInstance()
    private var mAlpha = 255
    private var mIsTickScheduled = false

    private val mTicker = Runnable {
        mIsTickScheduled = false
        invalidateSelf()
        scheduleNextTick()
    }

    fun refreshTimeZone() {
        mCalendar = Calendar.getInstance(TimeZone.getDefault())
        invalidateSelf()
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

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return

        if (isVisible && !mIsTickScheduled) {
            scheduleNextTick()
        }

        val size = minOf(b.width(), b.height()).toFloat()
        val cx = b.exactCenterX()
        val cy = b.exactCenterY()
        val radius = size / 2f
        val unit = size / 108f

        mCalendar.timeInMillis = System.currentTimeMillis()
        val hour = mCalendar.get(Calendar.HOUR)
        val minute = mCalendar.get(Calendar.MINUTE)
        val second = mCalendar.get(Calendar.SECOND)

        val hourAngle = (hour % 12) * 30f + minute * 0.5f
        val minuteAngle = minute * 6f + second * 0.1f
        val secondAngle = second * 6f

        // Blue circular background
        canvas.drawCircle(cx, cy, radius, mBgPaint)

        // Hour hand (tapered white hand matching ic_launcher_foreground proportions)
        mHourPath.reset()
        mHourPath.moveTo(cx, cy - 26f * unit)
        mHourPath.cubicTo(
            cx + 1.0f * unit, cy - 26f * unit,
            cx + 1.8f * unit, cy - 25.2f * unit,
            cx + 1.9f * unit, cy - 24.2f * unit
        )
        mHourPath.lineTo(cx + 3.6f * unit, cy)
        mHourPath.arcTo(
            cx - 3.6f * unit, cy - 3.6f * unit,
            cx + 3.6f * unit, cy + 3.6f * unit,
            0f, 180f, false
        )
        mHourPath.lineTo(cx - 1.9f * unit, cy - 24.2f * unit)
        mHourPath.cubicTo(
            cx - 1.8f * unit, cy - 25.2f * unit,
            cx - 1.0f * unit, cy - 26f * unit,
            cx, cy - 26f * unit
        )
        mHourPath.close()

        canvas.save()
        canvas.rotate(hourAngle, cx, cy)
        canvas.drawPath(mHourPath, mHandPaint)
        canvas.restore()

        // Minute hand
        mMinutePath.reset()
        mMinutePath.moveTo(cx, cy - 35f * unit)
        mMinutePath.cubicTo(
            cx + 0.9f * unit, cy - 35f * unit,
            cx + 1.6f * unit, cy - 34.2f * unit,
            cx + 1.7f * unit, cy - 33.2f * unit
        )
        mMinutePath.lineTo(cx + 3.6f * unit, cy)
        mMinutePath.arcTo(
            cx - 3.6f * unit, cy - 3.6f * unit,
            cx + 3.6f * unit, cy + 3.6f * unit,
            0f, 180f, false
        )
        mMinutePath.lineTo(cx - 1.7f * unit, cy - 33.2f * unit)
        mMinutePath.cubicTo(
            cx - 1.6f * unit, cy - 34.2f * unit,
            cx - 0.9f * unit, cy - 35f * unit,
            cx, cy - 35f * unit
        )
        mMinutePath.close()

        canvas.save()
        canvas.rotate(minuteAngle, cx, cy)
        canvas.drawPath(mMinutePath, mHandPaint)
        canvas.restore()

        // Second hand
        mSecondPaint.strokeWidth = 2.4f * unit
        canvas.save()
        canvas.rotate(secondAngle, cx, cy)
        canvas.drawLine(cx, cy + 5f * unit, cx, cy - 34f * unit, mSecondPaint)
        canvas.restore()

        // Center pin
        canvas.drawCircle(cx, cy, 4.4f * unit, mCenterPaint)
    }

    override fun setAlpha(alpha: Int) {
        mAlpha = alpha
        mBgPaint.alpha = alpha
        mHandPaint.alpha = alpha
        mSecondPaint.alpha = alpha
        mCenterPaint.alpha = alpha
        invalidateSelf()
    }

    override fun getAlpha(): Int = mAlpha

    override fun setColorFilter(colorFilter: ColorFilter?) {
        mBgPaint.colorFilter = colorFilter
        mHandPaint.colorFilter = colorFilter
        mSecondPaint.colorFilter = colorFilter
        mCenterPaint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
