// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.uicomponents

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.os.Parcel
import android.os.Parcelable

import androidx.core.content.ContextCompat
import androidx.core.util.TypedValueCompat.dpToPx

import com.anshlabs.clock.R
import com.anshlabs.clock.data.Weekdays
import com.google.android.material.color.MaterialColors
import com.google.android.material.datepicker.DayViewDecorator

import java.util.Calendar
import java.util.TimeZone

/**
 * A custom calendar day decorator used to visually highlight the specific days of the week when a repeating alarm is scheduled.
 */
open class RepeatingDayDecorator(private val mRepeatingBits: Int) : DayViewDecorator() {

    @Transient
    private var mCalendar: Calendar? = null

    @Transient
    private var mWeekdays: Weekdays? = null

    private var mActiveDotDefault: Drawable? = null
    private var mActiveDotSelected: Drawable? = null
    private var mEmptyDot: Drawable? = null
    private var mTopSpacer: Drawable? = null

    init {
        initTransients()
    }

    private fun initTransients() {
        mCalendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        mWeekdays = Weekdays.fromBits(mRepeatingBits)
    }

    override fun initialize(context: Context) {
        val dotSize = dpToPx(4f, context.resources.displayMetrics).toInt()
        val marginBottom = dpToPx(6f, context.resources.displayMetrics).toInt()

        // The default green dot
        mActiveDotDefault = createIndicatorDrawable(dotSize, marginBottom, ContextCompat.getColor(context, R.color.calendarDotColor))

        // The selected dot (tinted with the text color on the primary circle)
        val colorOnPrimary = MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnPrimary, Color.WHITE)
        mActiveDotSelected = createIndicatorDrawable(dotSize, marginBottom, colorOnPrimary)

        // The transparent false dot
        mEmptyDot = createSpacerDrawable(dotSize, marginBottom)

        // The space above the date
        mTopSpacer = createSpacerDrawable(dotSize, marginBottom)
    }

    override fun getCompoundDrawableBottom(
        context: Context, year: Int, month: Int, day: Int, valid: Boolean,
        selected: Boolean
    ): Drawable? {
        if (mCalendar == null || mWeekdays == null) {
            initTransients()
        }

        mCalendar!!.clear()
        mCalendar!!.set(year, month, day)
        val dayOfWeek = mCalendar!!.get(Calendar.DAY_OF_WEEK)

        if (mActiveDotDefault == null || mActiveDotSelected == null || mEmptyDot == null) {
            return null
        }

        return if (mWeekdays!!.isBitOn(dayOfWeek)) {
            if (selected) mActiveDotSelected else mActiveDotDefault
        } else {
            mEmptyDot
        }
    }

    override fun getCompoundDrawableTop(
        context: Context, year: Int, month: Int, day: Int, valid: Boolean,
        selected: Boolean
    ): Drawable? {
        return mTopSpacer
    }

    protected constructor(`in`: Parcel) : this(`in`.readInt())

    override fun describeContents(): Int {
        return 0
    }

    override fun writeToParcel(dest: Parcel, flags: Int) {
        dest.writeInt(mRepeatingBits)
    }

    private fun createIndicatorDrawable(dotSize: Int, marginBottom: Int, color: Int): Drawable {
        val shape = GradientDrawable()
        shape.shape = GradientDrawable.OVAL
        shape.setColor(color)

        val insetDrawable = InsetDrawable(shape, 0, 0, 0, marginBottom)
        insetDrawable.setBounds(0, 0, dotSize, dotSize + marginBottom)
        return insetDrawable
    }

    private fun createSpacerDrawable(dotSize: Int, marginBottom: Int): Drawable {
        val spacer: Drawable = ColorDrawable(Color.TRANSPARENT)
        spacer.setBounds(0, 0, dotSize, dotSize + marginBottom)
        return spacer
    }

    companion object {
        @JvmField
        val CREATOR: Parcelable.Creator<RepeatingDayDecorator> = object : Parcelable.Creator<RepeatingDayDecorator> {
            override fun createFromParcel(`in`: Parcel): RepeatingDayDecorator {
                return RepeatingDayDecorator(`in`)
            }

            override fun newArray(size: Int): Array<RepeatingDayDecorator?> {
                return arrayOfNulls(size)
            }
        }
    }
}
