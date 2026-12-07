/*
 * Copyright (C) 2012 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.clock

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.text.format.DateUtils
import android.util.TypedValue
import android.view.View
import android.view.View.GONE
import android.view.View.VISIBLE

import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.RecyclerView

import com.anshlabs.clock.R
import com.anshlabs.clock.data.City
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.databinding.WorldClockItemBinding
import com.anshlabs.clock.dialogfragment.LabelDialogFragment
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.utils.ClockUtils
import com.anshlabs.clock.utils.FormattedTextUtils
import com.anshlabs.clock.utils.ThemeUtils

import java.util.Calendar
import java.util.Calendar.DAY_OF_WEEK
import java.util.TimeZone

class CityViewHolder(binding: WorldClockItemBinding, adapter: SelectedCitiesAdapter) : RecyclerView.ViewHolder(binding.root) {

    private val mBinding: WorldClockItemBinding = binding
    private val mContext: Context = binding.getRoot().getContext()
    private val mAdapter: SelectedCitiesAdapter = adapter

    init {
        val fonts = mAdapter.getFonts()
        val hasBlackAccentColor = mAdapter.hasBlackAccentColor()

        mBinding.worldClockCityContainer.cityName.setTypeface(fonts.bold)
        // Allow text scrolling by clicking on the item (all other attributes are indicated
        // in the "world_clock_city_container.xml" file)
        mBinding.worldClockCityContainer.cityName.isSelected = true

        mBinding.worldClockCityContainer.hoursAhead.setTypeface(fonts.general)
        mBinding.worldClockCityContainer.cityNote.setTypeface(fonts.general)

        if (hasBlackAccentColor) {
            mBinding.digitalClock.setTextColor(Color.WHITE)
        }
    }

    fun applySettings() {
        val settings = mAdapter.getSettings()
        val fonts = mAdapter.getFonts()
        val screen = mAdapter.getScreen()

        val isDigitalClock = settings.clockStyle == DataModel.ClockStyle.DIGITAL

        if (isDigitalClock) {
            mBinding.analogClock.setVisibility(View.GONE)

            mBinding.digitalClock.setBackground(
                ThemeUtils.pillBackgroundFromAttr(mContext, screen.metrics, com.google.android.material.R.attr.colorSecondary)
            )
            mBinding.digitalClock.setTypeface(fonts.clockFont)

            mBinding.digitalClock.setTextSize(TypedValue.COMPLEX_UNIT_SP, settings.cityDigitalClockSize.toFloat())

            ClockUtils.setDigitalClockTimeFormat(
                mBinding.digitalClock, false, 0.3f, fonts.clockBoldFont, "sans-serif", Typeface.BOLD, false)

            mBinding.digitalClock.setVisibility(View.VISIBLE)
        } else {
            mBinding.digitalClock.setVisibility(View.GONE)

            mBinding.analogClock.enableSeconds(false)

            mBinding.analogClock.configure(
                settings.clockStyle!!,
                settings.clockDial!!,
                settings.clockDialMaterial!!,
                settings.clockSecondHand!!,
                settings.activeAccentColor!!,
                0,
                0,
                false
            )

            ClockUtils.adjustAnalogClockSize(
                mBinding.analogClock,
                screen.metrics,
                settings.cityAnalogClockSize.toFloat(),
                true,
                screen.isTablet,
                screen.isLandscape
            )

            mBinding.analogClock.setVisibility(View.VISIBLE)
        }

        mBinding.worldClockCityContainer.cityName.setTextSize(TypedValue.COMPLEX_UNIT_SP, settings.cityNameSize.toFloat())
        mBinding.worldClockCityContainer.hoursAhead.setTextSize(TypedValue.COMPLEX_UNIT_SP, settings.cityTimeDifferenceSize.toFloat())
        mBinding.worldClockCityContainer.cityNote.setTextSize(TypedValue.COMPLEX_UNIT_SP, settings.cityNoteSize.toFloat())
    }

    fun bind(city: City) {
        val settings = mAdapter.getSettings()
        val isDigitalClock = settings.clockStyle == DataModel.ClockStyle.DIGITAL
        val cityTimeZoneId = city.getTimeZone().getID()

        updateBackground()

        // Configure the digital clock or analog clock depending on the user preference.
        if (isDigitalClock) {
            mBinding.digitalClock.setTimeZone(cityTimeZoneId)
        } else {
            mBinding.analogClock.setTimeZone(cityTimeZoneId)
        }

        // Bind the city name.
        var cityName = city.getName()

        if (settings.isCityFlagEnabled) {
            val bidiMarker = if (mAdapter.getScreen().isRtl) "‏" else "‎"
            cityName = bidiMarker + city.getCountryFlag() + "  " + cityName
        }

        mBinding.worldClockCityContainer.cityName.text = cityName

        // Compute if the city week day matches the weekday of the current timezone.
        val localCal = Calendar.getInstance(TimeZone.getDefault())
        val cityCal = Calendar.getInstance(city.getTimeZone())
        val displayDayOfWeek = localCal.get(DAY_OF_WEEK) != cityCal.get(DAY_OF_WEEK)

        // Compare offset from UTC time on today's date (daylight savings time, etc.)
        val currentTimeZone = TimeZone.getDefault()
        val cityTimeZone = TimeZone.getTimeZone(cityTimeZoneId)
        val currentTimeMillis = System.currentTimeMillis()
        val currentUtcOffset = currentTimeZone.getOffset(currentTimeMillis).toLong()
        val cityUtcOffset = cityTimeZone.getOffset(currentTimeMillis).toLong()
        val offsetDelta = cityUtcOffset - currentUtcOffset

        val hoursDifferent = (offsetDelta / DateUtils.HOUR_IN_MILLIS).toInt()
        val minutesDifferent = (offsetDelta / DateUtils.MINUTE_IN_MILLIS).toInt() % 60
        val displayMinutes = offsetDelta % DateUtils.HOUR_IN_MILLIS != 0L
        val isAhead = hoursDifferent > 0 || (hoursDifferent == 0 && minutesDifferent > 0)
        val displayDifference = hoursDifferent != 0 || displayMinutes

        mBinding.worldClockCityContainer.hoursAhead.visibility = if (displayDifference) VISIBLE else GONE
        val timeString = createHoursDifferentString(mContext, displayMinutes, isAhead, hoursDifferent, minutesDifferent)
        mBinding.worldClockCityContainer.hoursAhead.text = if (displayDayOfWeek)
            (mContext.getString(if (isAhead)
                R.string.world_hours_tomorrow
            else
                R.string.world_hours_yesterday, timeString))
        else
            timeString

        if (settings.isCityNoteEnabled) {
            val note = mAdapter.getNoteProvider().getNote(city.getId())

            if (note != null && !note.trim().isEmpty()) {
                mBinding.worldClockCityContainer.cityNote.text = note.trim()
                mBinding.worldClockCityContainer.cityNote.visibility = VISIBLE
            } else {
                mBinding.worldClockCityContainer.cityNote.visibility = GONE
            }

            mBinding.getRoot().setOnClickListener { v ->
                val labelDialogFragment = LabelDialogFragment.newInstance(city.getId(), city.getName(), note)

                LabelDialogFragment.show((mContext as AppCompatActivity).supportFragmentManager, labelDialogFragment)
            }
        } else {
            mBinding.getRoot().setOnClickListener(null)
            mBinding.worldClockCityContainer.cityNote.setVisibility(View.GONE)
        }
    }

    fun updateBackground() {
        val cityPosition = getBindingAdapterPosition()

        if (cityPosition == RecyclerView.NO_POSITION || mAdapter == null) {
            return
        }

        val totalCities = mAdapter.getItemCount()

        if (cityPosition >= 0) {
            val bgState: Drawable.ConstantState?

            if (totalCities <= 1) {
                bgState = mAdapter.getBgSingle()
            } else if (cityPosition == 0) {
                bgState = mAdapter.getBgTop()
            } else if (cityPosition == totalCities - 1) {
                bgState = mAdapter.getBgBottom()
            } else {
                bgState = mAdapter.getBgMiddle()
            }

            if (bgState != null) {
                mBinding.getRoot().setBackground(bgState.newDrawable())
            }
        }
    }

    companion object {
        /**
         * @param context          to obtain strings.
         * @param displayMinutes   whether minutes should be included
         * @param isAhead          `true` if the time should be marked 'ahead', else 'behind'
         * @param hoursDifferent   the number of hours the time is ahead/behind
         * @param minutesDifferent the number of minutes the time is ahead/behind
         * @return String describing the hours/minutes ahead or behind
         */
        @JvmStatic
        fun createHoursDifferentString(context: Context, displayMinutes: Boolean, isAhead: Boolean, hoursDifferent: Int,
                                       minutesDifferent: Int): String {

            val timeString: String
            if (displayMinutes && hoursDifferent != 0) {
                // Both minutes and hours
                val hoursShortQuantityString = FormattedTextUtils.getNumberFormattedQuantityString(
                    context, R.plurals.hours_short, Math.abs(hoursDifferent))
                val minsShortQuantityString = FormattedTextUtils.getNumberFormattedQuantityString(
                    context, R.plurals.minutes_short, Math.abs(minutesDifferent))
                @StringRes val stringType = if (isAhead) R.string.world_hours_minutes_ahead else R.string.world_hours_minutes_behind
                timeString = context.getString(stringType, hoursShortQuantityString, minsShortQuantityString)
            } else {
                // Minutes alone or hours alone
                val hoursQuantityString = FormattedTextUtils.getNumberFormattedQuantityString(
                    context, R.plurals.hours, Math.abs(hoursDifferent))
                val minutesQuantityString = FormattedTextUtils.getNumberFormattedQuantityString(
                    context, R.plurals.minutes, Math.abs(minutesDifferent))
                @StringRes val stringType = if (isAhead) R.string.world_time_ahead else R.string.world_time_behind
                timeString = context.getString(stringType, if (displayMinutes) minutesQuantityString else hoursQuantityString)
            }
            return timeString
        }
    }
}
