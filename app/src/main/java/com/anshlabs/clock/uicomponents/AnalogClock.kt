/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.uicomponents

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.text.format.DateFormat
import android.util.AttributeSet
import android.widget.FrameLayout
import android.widget.ImageView

import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat

import com.anshlabs.clock.R
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.DataModel.ClockStyle
import com.anshlabs.clock.settings.PreferencesDefaultValues.BLACK_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.BLUE_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.BLUE_GRAY_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.BROWN_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.CLOCK_DIAL_WITH_ROMAN_NUMBERS
import com.anshlabs.clock.settings.PreferencesDefaultValues.CLOCK_SECOND_HAND_LOLLIPOP
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_CLOCK_DIAL
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_CLOCK_DIAL_MATERIAL
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_CLOCK_SECOND_HAND
import com.anshlabs.clock.settings.PreferencesDefaultValues.GREEN_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.INDIGO_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.ORANGE_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.PINK_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.PURPLE_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.RED_ACCENT_COLOR
import com.anshlabs.clock.settings.PreferencesDefaultValues.YELLOW_ACCENT_COLOR
import com.anshlabs.clock.utils.SdkUtils
import com.google.android.material.color.MaterialColors

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.TimeZone
import android.text.format.DateUtils.SECOND_IN_MILLIS
import android.view.View.GONE
import android.view.View.VISIBLE

/**
 * This widget display an analog clock with two hands for hours and minutes.
 */
open class AnalogClock : FrameLayout {

    // Constants used for the analog clocks
    private val DIAL = "DIAL"
    private val HOUR_HAND = "HOUR_HAND"
    private val MINUTE_HAND = "MINUTE_HAND"
    private val SECOND_HAND = "SECOND_HAND"

    private var mClockStyle: ClockStyle? = null
    private var mAnalogDialPref: String? = null
    private var mAnalogDialMaterialPref: String? = null
    private var mAnalogSecondHandPref: String? = null
    private lateinit var mDial: ImageView
    private lateinit var mHourHand: ImageView
    private lateinit var mMinuteHand: ImageView
    private lateinit var mSecondHand: ImageView
    private lateinit var mDescFormat: String
    private var mTime: Calendar? = null
    private var mTimeZone: TimeZone? = null
    private var mIsAlarm = false
    private var mEnableSeconds = true

    private var mIsStaticTime = false
    private var mStaticHour = -1
    private var mStaticMinute = -1
    private var mStaticStartTimeMillis = 0L

    private val mIntentReceiver: BroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (mTimeZone == null && Intent.ACTION_TIMEZONE_CHANGED == intent.action) {
                val tz = intent.getStringExtra("time-zone")
                mTime = Calendar.getInstance(TimeZone.getTimeZone(tz))
            }
            onTimeChanged()
        }
    }
    private val mClockTick: Runnable = object : Runnable {
        override fun run() {
            onTimeChanged()

            if (mEnableSeconds) {
                val now = System.currentTimeMillis()
                val delay = SECOND_IN_MILLIS - now % SECOND_IN_MILLIS
                postDelayed(this, delay)
            }
        }
    }

    constructor(context: Context) : this(context, null)

    constructor(context: Context, attrs: AttributeSet?) : this(context, attrs, 0)

    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr) {
        if (isInEditMode) {
            // Skip logic during Android Studio preview
            return
        }

        mTime = Calendar.getInstance()
        mDescFormat = (DateFormat.getTimeFormat(getContext()) as SimpleDateFormat).toLocalizedPattern()

        mDial = ImageView(getContext())
        mHourHand = ImageView(getContext())
        mMinuteHand = ImageView(getContext())
        mSecondHand = ImageView(getContext())

        addView(mDial)
        addView(mHourHand)
        addView(mMinuteHand)
        addView(mSecondHand)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()

        if (isInEditMode) {
            return
        }

        val filter = IntentFilter()
        filter.addAction(Intent.ACTION_TIME_TICK)
        filter.addAction(Intent.ACTION_TIME_CHANGED)
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED)
        if (SdkUtils.isAtLeastAndroid13()) {
            getContext().registerReceiver(mIntentReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            getContext().registerReceiver(mIntentReceiver, filter)
        }

        // Refresh the calendar instance since the time zone may have changed while the receiver
        // wasn't registered.
        mTime = Calendar.getInstance(mTimeZone ?: TimeZone.getDefault())
        onTimeChanged()

        // Tick every second.
        if (mEnableSeconds) {
            mClockTick.run()
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()

        getContext().unregisterReceiver(mIntentReceiver)
        removeCallbacks(mClockTick)
    }

    /**
     * Configures the visual style and components of the analog clock.
     *
     * @param clockStyle           The overall style of the clock (e.g., standard or Material).
     * @param dialPref             The preference string for the standard dial style.
     * @param materialDialPref     The preference string for the Material dial style.
     * @param secondHandPref       The preference string for the second hand style.
     * @param activeAccentColor    The resolved accent color key to apply to the clock components.
     * @param alarmClockColor      The color to use for the main clock components in an alarm context (pass 0 if not an alarm).
     * @param alarmSecondHandColor The color to use for the second hand in an alarm context (pass 0 if not an alarm).
     * @param isAlarm              True if the clock is displayed on the alarm firing screen; false otherwise.
     */
    fun configure(
        clockStyle: ClockStyle, dialPref: String, materialDialPref: String,
        secondHandPref: String, activeAccentColor: String, alarmClockColor: Int, alarmSecondHandColor: Int,
        isAlarm: Boolean
    ) {

        mClockStyle = clockStyle
        mAnalogDialPref = dialPref
        mAnalogDialMaterialPref = materialDialPref
        mAnalogSecondHandPref = secondHandPref
        mIsAlarm = isAlarm

        val defaultClockColor = MaterialColors.getColor(getContext(), android.R.attr.textColorPrimary, Color.BLACK)

        applyClockComponentStyle(mDial, activeAccentColor, DIAL, alarmClockColor, defaultClockColor)
        applyClockComponentStyle(mHourHand, activeAccentColor, HOUR_HAND, alarmClockColor, defaultClockColor)
        applyClockComponentStyle(mMinuteHand, activeAccentColor, MINUTE_HAND, alarmClockColor, defaultClockColor)

        applySecondHandStyle(mSecondHand, activeAccentColor, alarmSecondHandColor)
    }

    /**
     * Helper method to apply clock components (dial, hour hand and minute hand).
     */
    private fun applyClockComponentStyle(
        component: ImageView, accentColor: String, componentType: String,
        alarmClockColor: Int, defaultClockColor: Int
    ) {

        if (mClockStyle == ClockStyle.ANALOG_MATERIAL) {
            val drawableResId = getMaterialAnalogDrawableResId(componentType)
            val drawable = AppCompatResources.getDrawable(getContext(), drawableResId)

            if (drawable != null) {
                drawable.mutate()
                component.setImageDrawable(drawable)
                component.setColorFilter(getMaterialAnalogClockColor(accentColor, componentType))
            }
        } else {
            val drawableResId = getAnalogDrawableResId(componentType)
            val drawable = AppCompatResources.getDrawable(getContext(), drawableResId)

            if (drawable != null) {
                drawable.mutate()
                component.setImageDrawable(drawable)
                component.setColorFilter(if (mIsAlarm) alarmClockColor else defaultClockColor)
            }
        }
    }

    /**
     * Helper method to apply the second hand style with a specific color logic.
     */
    private fun applySecondHandStyle(secondHand: ImageView, activeAccentColor: String, alarmSecondHandColor: Int) {

        if (mClockStyle == ClockStyle.ANALOG_MATERIAL) {
            val drawable = AppCompatResources.getDrawable(getContext(), R.drawable.analog_clock_second_circle)

            if (drawable != null) {
                drawable.mutate()
                secondHand.setImageDrawable(drawable)
                secondHand.setColorFilter(getMaterialAnalogClockColor(activeAccentColor, SECOND_HAND))
            }
        } else {
            val isDefaultSecondHand = mAnalogSecondHandPref == DEFAULT_CLOCK_SECOND_HAND
            val isLollipopSecondHand = mAnalogSecondHandPref == CLOCK_SECOND_HAND_LOLLIPOP
            val drawable = AppCompatResources.getDrawable(
                getContext(), if (isDefaultSecondHand) R.drawable.analog_clock_second
                else if (isLollipopSecondHand) R.drawable.analog_clock_second_lollipop
                else R.drawable.analog_clock_second_vintage)

            if (drawable != null) {
                drawable.mutate()
                secondHand.setImageDrawable(drawable)

                secondHand.setColorFilter(
                    if (mIsAlarm) alarmSecondHandColor
                    else getAccentColor(activeAccentColor)
                )
            }
        }
    }

    /**
     * Helper method to get the drawable resource ID for material analog components.
     */
    private fun getMaterialAnalogDrawableResId(componentType: String): Int {
        return when (componentType) {
            DIAL -> if (mAnalogDialMaterialPref == DEFAULT_CLOCK_DIAL_MATERIAL) R.drawable.analog_clock_dial_sun
            else R.drawable.analog_clock_dial_flower
            HOUR_HAND -> R.drawable.analog_clock_hour_rounded
            MINUTE_HAND -> R.drawable.analog_clock_minute_rounded
            else -> 0 // Default, should never happen
        }
    }

    /**
     * Helper method to get the drawable resource ID for analog components (non-material).
     */
    private fun getAnalogDrawableResId(componentType: String): Int {
        val isDefaultStyle = mAnalogDialPref == DEFAULT_CLOCK_DIAL
        val isRomanStyle = mAnalogDialPref == CLOCK_DIAL_WITH_ROMAN_NUMBERS

        return when (componentType) {
            DIAL -> if (isDefaultStyle) R.drawable.analog_clock_dial_with_numbers
            else if (isRomanStyle) R.drawable.analog_clock_dial_with_roman_numbers
            else R.drawable.analog_clock_dial_without_numbers
            HOUR_HAND -> if (isRomanStyle) R.drawable.analog_clock_roman_hour
            else R.drawable.analog_clock_hour
            MINUTE_HAND -> if (isRomanStyle) R.drawable.analog_clock_roman_minute
            else R.drawable.analog_clock_minute
            else -> 0 // Default, should never happen
        }
    }

    /**
     * Helper method to get the accent color to apply to the second hand of the analog clock.
     */
    private fun getAccentColor(activeAccentColor: String): Int {
        return when (activeAccentColor) {
            BLACK_ACCENT_COLOR -> ContextCompat.getColor(getContext(), R.color.blackColorPrimary)
            BLUE_ACCENT_COLOR -> ContextCompat.getColor(getContext(), R.color.blueColorPrimary)
            BLUE_GRAY_ACCENT_COLOR -> ContextCompat.getColor(getContext(), R.color.blueGrayColorPrimary)
            BROWN_ACCENT_COLOR -> ContextCompat.getColor(getContext(), R.color.brownColorPrimary)
            GREEN_ACCENT_COLOR -> ContextCompat.getColor(getContext(), R.color.greenColorPrimary)
            INDIGO_ACCENT_COLOR -> ContextCompat.getColor(getContext(), R.color.indigoColorPrimary)
            ORANGE_ACCENT_COLOR -> ContextCompat.getColor(getContext(), R.color.orangeColorPrimary)
            PINK_ACCENT_COLOR -> ContextCompat.getColor(getContext(), R.color.pinkColorPrimary)
            PURPLE_ACCENT_COLOR -> ContextCompat.getColor(getContext(), R.color.purpleColorPrimary)
            RED_ACCENT_COLOR -> ContextCompat.getColor(getContext(), R.color.redColorPrimary)
            YELLOW_ACCENT_COLOR -> ContextCompat.getColor(getContext(), R.color.yellowColorPrimary)
            else -> ContextCompat.getColor(getContext(), R.color.md_theme_primary)
        }
    }

    /**
     * Helper method to get colors to apply to the Material analog clock.
     */
    private fun getMaterialAnalogClockColor(accentColor: String, componentType: String): Int {
        val colorResId = when (accentColor) {
            BLACK_ACCENT_COLOR -> getColorResourceForComponent(
                R.color.blackColorGray1,
                R.color.blackAnalogWidgetSecondary,
                R.color.blackAnalogWidgetPrimary,
                R.color.blackColorTertiary,
                componentType)
            BLUE_ACCENT_COLOR -> getColorResourceForComponent(
                R.color.blueSecondaryContainer,
                R.color.blueAnalogWidgetSecondary,
                R.color.blueAnalogWidgetPrimary,
                R.color.blueColorTertiary,
                componentType)
            BLUE_GRAY_ACCENT_COLOR -> getColorResourceForComponent(
                R.color.blueGraySecondaryContainer,
                R.color.blueGrayAnalogWidgetSecondary,
                R.color.blueGrayAnalogWidgetPrimary,
                R.color.blueGrayColorTertiary,
                componentType)
            BROWN_ACCENT_COLOR -> getColorResourceForComponent(
                R.color.brownSecondaryContainer,
                R.color.brownAnalogWidgetSecondary,
                R.color.brownAnalogWidgetPrimary,
                R.color.brownColorTertiary,
                componentType)
            GREEN_ACCENT_COLOR -> getColorResourceForComponent(
                R.color.greenSecondaryContainer,
                R.color.greenAnalogWidgetSecondary,
                R.color.greenAnalogWidgetPrimary,
                R.color.greenColorTertiary,
                componentType)
            INDIGO_ACCENT_COLOR -> getColorResourceForComponent(
                R.color.indigoSecondaryContainer,
                R.color.indigoAnalogWidgetSecondary,
                R.color.indigoAnalogWidgetPrimary,
                R.color.indigoColorTertiary,
                componentType)
            ORANGE_ACCENT_COLOR -> getColorResourceForComponent(
                R.color.orangeSecondaryContainer,
                R.color.orangeAnalogWidgetSecondary,
                R.color.orangeAnalogWidgetPrimary,
                R.color.orangeColorTertiary,
                componentType)
            PINK_ACCENT_COLOR -> getColorResourceForComponent(
                R.color.pinkSecondaryContainer,
                R.color.pinkAnalogWidgetSecondary,
                R.color.pinkAnalogWidgetPrimary,
                R.color.pinkColorTertiary,
                componentType)
            PURPLE_ACCENT_COLOR -> getColorResourceForComponent(
                R.color.purpleSecondaryContainer,
                R.color.purpleAnalogWidgetSecondary,
                R.color.purpleAnalogWidgetPrimary,
                R.color.purpleColorTertiary,
                componentType)
            RED_ACCENT_COLOR -> getColorResourceForComponent(
                R.color.redSecondaryContainer,
                R.color.redAnalogWidgetSecondary,
                R.color.redAnalogWidgetPrimary,
                R.color.redColorTertiary,
                componentType)
            YELLOW_ACCENT_COLOR -> getColorResourceForComponent(
                R.color.yellowSecondaryContainer,
                R.color.yellowAnalogWidgetSecondary,
                R.color.yellowAnalogWidgetPrimary,
                R.color.yellowColorTertiary,
                componentType)
            else -> getColorResourceForComponent(
                R.color.md_theme_secondaryContainer,
                R.color.md_theme_analogWidgetSecondary,
                R.color.md_theme_analogWidgetPrimary,
                R.color.md_theme_tertiary,
                componentType)
        }

        return ContextCompat.getColor(getContext(), colorResId)
    }

    /**
     * Helper method to centralize the logic to determine the color of each type of Material analog clock component.
     */
    private fun getColorResourceForComponent(
        dialColorRes: Int, hourHandColorRes: Int, minuteHandColorRes: Int, secondHandColorRes: Int,
        componentType: String
    ): Int {

        return when (componentType) {
            DIAL -> dialColorRes
            HOUR_HAND -> hourHandColorRes
            MINUTE_HAND -> minuteHandColorRes
            SECOND_HAND -> secondHandColorRes
            else -> Color.BLACK // Fallback to black color if the type is unknown
        }
    }

    private fun onTimeChanged() {
        if (!mIsStaticTime) {
            mTime!!.timeInMillis = System.currentTimeMillis()
        }

        if (mIsStaticTime) {
            mTime!![Calendar.HOUR_OF_DAY] = mStaticHour
            mTime!![Calendar.MINUTE] = mStaticMinute

            val elapsedMillisSinceStart = System.currentTimeMillis() - mStaticStartTimeMillis
            val elapsedSeconds = (elapsedMillisSinceStart / 1000 % 60).toInt()

            mTime!![Calendar.SECOND] = elapsedSeconds
        }

        // To get closer to a mechanical watch, the hour hand will move according to the minute value
        val hour = mTime!!.get(Calendar.HOUR)
        val minute = mTime!!.get(Calendar.MINUTE)
        var hourAngle = (hour % 12) * 30f
        val minuteFraction = minute * 0.5f
        hourAngle += minuteFraction
        mHourHand.rotation = hourAngle

        val minuteAngle = mTime!!.get(Calendar.MINUTE) * 6f
        mMinuteHand.rotation = minuteAngle

        if (mEnableSeconds) {
            val secondAngle = mTime!!.get(Calendar.SECOND) * 6f
            mSecondHand.rotation = secondAngle
        }

        contentDescription = DateFormat.format(mDescFormat, mTime)
        invalidate()
    }

    fun setTimeZone(id: String) {
        mTimeZone = TimeZone.getTimeZone(id)
        mTime!!.timeZone = mTimeZone
        onTimeChanged()
    }

    fun enableSeconds(enable: Boolean) {
        mEnableSeconds = enable
        if (mEnableSeconds) {
            mSecondHand.visibility = VISIBLE
            mClockTick.run()
        } else {
            mSecondHand.visibility = GONE
        }
    }

    /**
     * Freezes the analog clock at a specific time (useful for previewing).
     */
    fun setStaticTime(hour: Int, minute: Int) {
        mIsStaticTime = true
        mStaticHour = hour
        mStaticMinute = minute

        mStaticStartTimeMillis = System.currentTimeMillis()

        onTimeChanged()
    }
}
