// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.uicomponents

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.util.Property
import android.view.Gravity
import android.view.View

import com.anshlabs.clock.R

import java.util.Arrays

open class PillView : View {

    private val mPillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val mRect = RectF()
    private val mPath = Path()
    private val mRadii = FloatArray(8)
    private val mGravity: Int
    private var mCenterX = 0f
    private var mCenterY = 0f
    private var mWidth = 0f
    private var mHeight = 0f

    constructor(context: Context) : this(context, null)

    constructor(context: Context, attrs: AttributeSet?) : this(context, attrs, 0)

    /**
     * @noinspection resource
     */
    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr) {
        val a = context.obtainStyledAttributes(attrs, R.styleable.PillView, defStyleAttr, 0)
        try {
            mGravity = a.getInt(R.styleable.PillView_android_gravity, Gravity.NO_GRAVITY)
            mCenterX = a.getDimension(R.styleable.PillView_pillCenterX, 0.0f)
            mCenterY = a.getDimension(R.styleable.PillView_pillCenterY, 0.0f)
            mWidth = a.getDimension(R.styleable.PillView_pillWidth, 0.0f)
            mHeight = a.getDimension(R.styleable.PillView_pillHeight, 0.0f)
            mPillPaint.color = a.getColor(R.styleable.PillView_pillFillColor, Color.WHITE)
        } finally {
            a.recycle()
        }
    }

    override fun onRtlPropertiesChanged(layoutDirection: Int) {
        super.onRtlPropertiesChanged(layoutDirection)

        if (mGravity != Gravity.NO_GRAVITY) {
            applyGravity(mGravity, layoutDirection)
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)

        if (mGravity != Gravity.NO_GRAVITY) {
            applyGravity(mGravity, layoutDirection)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        if (mWidth <= 0f || mHeight <= 0f) {
            return
        }

        mRect.set(
            mCenterX - mWidth / 2f,
            mCenterY - mHeight / 2f,
            mCenterX + mWidth / 2f,
            mCenterY + mHeight / 2f
        )

        val radius = Math.min(mHeight / 2f, mWidth)
        val viewCenterX = width / 2f

        mPath.reset()

        if (mCenterX < viewCenterX) {
            // Stretches to the left: rounded left, square right (below the button)
            mRadii[0] = radius; mRadii[1] = radius // Top-left
            mRadii[2] = 0f;     mRadii[3] = 0f     // Top-right
            mRadii[4] = 0f;     mRadii[5] = 0f     // Bottom-right
            mRadii[6] = radius; mRadii[7] = radius // Bottom-left
        } else if (mCenterX > viewCenterX) {
            // Stretches to the right: left square (below the button), right rounded
            mRadii[0] = 0f;     mRadii[1] = 0f     // Top-left
            mRadii[2] = radius; mRadii[3] = radius // Top-right
            mRadii[4] = radius; mRadii[5] = radius // Bottom-right
            mRadii[6] = 0f;     mRadii[7] = 0f     // Bottom-left
        } else {
            // In the center: everything rounded by default
            Arrays.fill(mRadii, radius)
        }

        mPath.addRoundRect(mRect, mRadii, Path.Direction.CW)
        canvas.drawPath(mPath, mPillPaint)
    }

    fun getPillWidth(): Float {
        return mWidth
    }

    fun setPillWidth(width: Float) {
        if (mWidth != width) {
            mWidth = width
            invalidate()
        }
    }

    fun setPillHeight(height: Float) {
        if (mHeight != height) {
            mHeight = height
            invalidate()
        }
    }

    fun getPillCenterX(): Float {
        return mCenterX
    }

    fun setPillCenterX(centerX: Float) {
        if (mCenterX != centerX) {
            mCenterX = centerX
            invalidate()
        }
    }

    fun getFillColor(): Int {
        return mPillPaint.color
    }

    fun setFillColor(color: Int): PillView {
        if (mPillPaint.color != color) {
            mPillPaint.color = color
            invalidate()
        }
        return this
    }

    @SuppressLint("RtlHardcoded")
    private fun applyGravity(gravity: Int, layoutDirection: Int) {
        val absoluteGravity = Gravity.getAbsoluteGravity(gravity, layoutDirection)

        val oldCenterX = mCenterX
        val oldCenterY = mCenterY

        // Horizontal
        when (absoluteGravity and Gravity.HORIZONTAL_GRAVITY_MASK) {
            Gravity.LEFT -> mCenterX = 0.0f
            Gravity.CENTER_HORIZONTAL, Gravity.FILL_HORIZONTAL -> mCenterX = width / 2f
            Gravity.RIGHT -> mCenterX = width.toFloat()
        }

        // Vertical
        when (absoluteGravity and Gravity.VERTICAL_GRAVITY_MASK) {
            Gravity.TOP -> mCenterY = 0.0f
            Gravity.CENTER_VERTICAL, Gravity.FILL_VERTICAL -> mCenterY = height / 2f
            Gravity.BOTTOM -> mCenterY = height.toFloat()
        }

        if (absoluteGravity and Gravity.FILL_HORIZONTAL == Gravity.FILL_HORIZONTAL) {
            mWidth = width.toFloat()
        }

        if (absoluteGravity and Gravity.FILL_VERTICAL == Gravity.FILL_VERTICAL) {
            mHeight = height.toFloat()
        }

        if (mCenterX != oldCenterX || mCenterY != oldCenterY) {
            invalidate()
        }
    }

    companion object {
        @JvmField
        val PILL_CENTER_X: Property<PillView, Float> = object : Property<PillView, Float>(Float::class.javaObjectType, "pillCenterX") {
            override fun get(view: PillView): Float {
                return view.getPillCenterX()
            }

            override fun set(view: PillView, value: Float) {
                view.setPillCenterX(value)
            }
        }

        @JvmField
        val PILL_WIDTH: Property<PillView, Float> = object : Property<PillView, Float>(Float::class.javaObjectType, "pillWidth") {
            override fun get(view: PillView): Float {
                return view.getPillWidth()
            }

            override fun set(view: PillView, value: Float) {
                view.setPillWidth(value)
            }
        }

        @JvmField
        val FILL_COLOR: Property<PillView, Int> = object : Property<PillView, Int>(Int::class.javaObjectType, "pillFillColor") {
            override fun get(view: PillView): Int {
                return view.getFillColor()
            }

            override fun set(view: PillView, value: Int) {
                view.setFillColor(value)
            }
        }
    }
}
