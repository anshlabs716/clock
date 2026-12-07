/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.stopwatch

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView

import androidx.core.content.ContextCompat
import androidx.annotation.VisibleForTesting
import androidx.recyclerview.widget.RecyclerView

import com.anshlabs.clock.R
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.Lap
import com.anshlabs.clock.data.Stopwatch
import com.anshlabs.clock.databinding.LapViewBinding
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.uidata.UiDataModel
import com.google.android.material.color.MaterialColors

import java.text.DecimalFormatSymbols
import java.util.Objects

/**
 * Displays a list of lap times in reverse order. That is, the newest lap is at the top, the oldest
 * lap is at the bottom.
 */
class LapsAdapter(context: Context, dataModel: DataModel, uiDataModel: UiDataModel, fonts: UiConfig.Fonts) :
    RecyclerView.Adapter<LapsAdapter.LapItemHolder>() {

    private val mContext: Context = context
    private val mDataModel: DataModel = dataModel
    private val mUiDataModel: UiDataModel = uiDataModel
    private var mFonts: UiConfig.Fonts = fonts

    /**
     * Used to determine when the time format for the lap time column has changed length.
     */
    private var mLastFormattedLapTimeLength = 0

    /**
     * Used to determine when the time format for the total time column has changed length.
     */
    private var mLastFormattedAccumulatedTimeLength = 0

    private var minLapTime = Long.MAX_VALUE
    private var maxLapTime = Long.MIN_VALUE

    private val mDecimalSeparator: String = DecimalFormatSymbols.getInstance().decimalSeparator.toString()
    private val mDefaultLapColor: Int = MaterialColors.getColor(context, android.R.attr.textColorPrimary, Color.BLACK)
    private val mMinLapColor: Int = ContextCompat.getColor(context, android.R.color.holo_green_light)
    private val mMaxLapColor: Int = ContextCompat.getColor(context, android.R.color.holo_red_light)

    init {
        computeMinMax()

        setHasStableIds(true)
    }

    fun getFonts(): UiConfig.Fonts {
        return mFonts
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LapItemHolder {
        val binding = LapViewBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false)
        return LapItemHolder(binding, this)
    }

    override fun onBindViewHolder(viewHolder: LapItemHolder, position: Int, payloads: List<Any>) {
        if (!payloads.isEmpty()) {
            if (payloads.contains(PAYLOAD_UPDATE_SETTINGS)) {
                viewHolder.applyFonts()
            }
        } else {
            super.onBindViewHolder(viewHolder, position, payloads)
        }
    }

    override fun onBindViewHolder(viewHolder: LapItemHolder, position: Int) {
        viewHolder.applyFonts()

        val lapTime: Long
        val lapNumber: Int
        val totalTime: Long

        // Lap will be null for the current lap.
        val lap = if (position == 0) null else getLaps()[position - 1]
        if (lap != null) {
            // For a recorded lap, merely extract the values to format.
            lapTime = lap.getLapTime()
            lapNumber = lap.getLapNumber()
            totalTime = lap.getAccumulatedTime()
        } else {
            // For the current lap, compute times relative to the stopwatch.
            totalTime = getStopwatch().getTotalTime()
            lapTime = mDataModel.getCurrentLapTime(totalTime)
            lapNumber = getLaps().size + 1
        }

        applyLapColor(viewHolder, lap, lapTime)

        // Bind data into the child views.
        viewHolder.binding.lapNumber.text = formatLapNumber(getLaps().size + 1, lapNumber)
        viewHolder.binding.lapTime.text = formatLapTime(lapTime, true)
        viewHolder.binding.lapTotal.text = formatAccumulatedTime(totalTime, true)
    }

    /**
     * After recording the first lap, there is always a "current lap" in progress.
     *
     * @return 0 if no laps are yet recorded; lap count + 1 if any laps exist
     */
    override fun getItemCount(): Int {
        val lapCount = getLaps().size
        val currentLapCount = if (lapCount == 0) 0 else 1
        return currentLapCount + lapCount
    }

    override fun getItemId(position: Int): Long {
        val laps = getLaps()
        if (position == 0) {
            return (laps.size + 1).toLong()
        }

        return laps[position - 1].getLapNumber().toLong()
    }

    private fun getStopwatch(): Stopwatch {
        return mDataModel.getStopwatch()
    }

    private fun getLaps(): List<Lap> {
        return mDataModel.getLaps()
    }

    @SuppressLint("NotifyDataSetChanged")
    fun updateConfiguration(fonts: UiConfig.Fonts) {
        if (Objects.equals(mFonts, fonts)) {
            return
        }

        mFonts = fonts

        if (getItemCount() == 0) {
            return
        }

        notifyItemRangeChanged(0, getItemCount(), PAYLOAD_UPDATE_SETTINGS)
    }

    /**
     * Ensures that the minimum and maximum lap times are computed.
     */
    private fun computeMinMax() {
        minLapTime = Long.MAX_VALUE
        maxLapTime = Long.MIN_VALUE

        val laps = getLaps()
        if (laps.isEmpty()) {
            return
        }

        for (lap in laps) {
            val time = lap.getLapTime()
            if (time < minLapTime) {
                minLapTime = time
            }
            if (time > maxLapTime) {
                maxLapTime = time
            }
        }
    }

    /**
     * Applies the appropriate text color to all lap-related TextViews based on
     * the lap's duration. The fastest lap is colored green, the slowest lap is
     * colored red, and all others use the default text color.
     *
     * @param holder  the ViewHolder containing the lap TextViews
     * @param lap     the Lap object, or null if this is the current (running) lap
     * @param lapTime the duration of the lap in milliseconds
     */
    private fun applyLapColor(holder: LapItemHolder, lap: Lap?, lapTime: Long) {
        // Current lap or only one recorded lap → always default color
        if (lap == null || getLaps().size <= 1) {
            setColor(holder, mDefaultLapColor)
            return
        }

        val displayLapTime = lapTime / 10
        val displayMinTime = minLapTime / 10
        val displayMaxTime = maxLapTime / 10

        // If 2 laps have the same duration, apply the default color
        if (displayMinTime == displayMaxTime) {
            setColor(holder, mDefaultLapColor)
            return
        }

        if (displayLapTime == displayMinTime) {
            setColor(holder, mMinLapColor)
        } else if (displayLapTime == displayMaxTime) {
            setColor(holder, mMaxLapColor)
        } else {
            setColor(holder, mDefaultLapColor)
        }
    }

    /**
     * Sets the given text color on all lap-related TextViews contained in the
     * provided ViewHolder. This includes the lap number, lap time, and
     * accumulated time columns.
     *
     * @param holder the ViewHolder whose TextViews should be updated
     * @param color  the color value to apply
     */
    private fun setColor(holder: LapItemHolder, color: Int) {
        val views = arrayOf(
            holder.binding.lapNumber,
            holder.binding.lapTime,
            holder.binding.lapTotal
        )

        for (textView in views) {
            textView.setTextColor(color)
        }
    }

    /**
     * @param rv        the RecyclerView that contains the `childView`
     * @param totalTime time accumulated for the current lap and all prior laps
     */
    fun updateCurrentLap(rv: RecyclerView, totalTime: Long) {
        // If no laps exist there is nothing to do.
        if (getItemCount() == 0) {
            return
        }

        val holder = rv.findViewHolderForAdapterPosition(0)
        if (holder is LapItemHolder && holder.itemView.isAttachedToWindow) {
            // Compute the lap time using the total time.
            val lapTime = mDataModel.getCurrentLapTime(totalTime)

            holder.binding.lapTime.text = formatLapTime(lapTime, false)
            holder.binding.lapTotal.text = formatAccumulatedTime(totalTime, false)

            holder.binding.lapTime.setTextColor(mDefaultLapColor)
        }
    }

    /**
     * Record a new lap and update this adapter to include it.
     *
     * @return a newly cleared lap
     */
    @SuppressLint("NotifyDataSetChanged")
    fun addLap(): Lap? {
        val lap = mDataModel.addLap()

        computeMinMax()

        notifyDataSetChanged()

        return lap
    }

    @SuppressLint("NotifyDataSetChanged")
    fun refreshLaps() {
        computeMinMax()
        notifyDataSetChanged()
    }

    /**
     * Remove all recorded laps and update this adapter.
     */
    @SuppressLint("NotifyDataSetChanged")
    fun clearLaps() {
        // Clear the computed time lengths related to the old recorded laps.
        mLastFormattedLapTimeLength = 0
        mLastFormattedAccumulatedTimeLength = 0

        minLapTime = Long.MAX_VALUE
        maxLapTime = Long.MIN_VALUE

        notifyDataSetChanged()
    }

    /**
     * @return a formatted textual description of lap times and total time
     */
    fun getShareText(): String {
        val stopwatch = getStopwatch()
        val totalTime = stopwatch.getTotalTime()
        val stopwatchTime = formatTime(totalTime, totalTime, ":")

        // Choose a size for the builder that is unlikely to be resized.
        val builder = StringBuilder(1000)

        // Add the total elapsed time of the stopwatch.
        builder.append(mContext.getString(R.string.sw_share_main, stopwatchTime))
        builder.append("\n")

        val laps = getLaps()
        if (!laps.isEmpty()) {
            // Add a header for lap times.
            builder.append(mContext.getString(R.string.sw_share_laps))
            builder.append("\n")

            // Loop through the laps in the order they were recorded; reverse of display order.
            val separator = mDecimalSeparator + " "
            for (i in laps.size - 1 downTo 0) {
                val lap = laps[i]
                builder.append(lap.getLapNumber())
                builder.append(separator)
                val lapTime = lap.getLapTime()
                builder.append(formatTime(lapTime, lapTime, " "))
                builder.append("\n")
            }

            // Append the final lap
            builder.append(laps.size + 1)
            builder.append(separator)
            val lapTime = mDataModel.getCurrentLapTime(totalTime)
            builder.append(formatTime(lapTime, lapTime, " "))
            builder.append("\n")
        }

        return builder.toString()
    }

    /**
     * @param lapCount  the total number of recorded laps
     * @param lapNumber the number of the lap being formatted
     * @return e.g. "# 7" if `lapCount` less than 10; "# 07" if `lapCount` is 10 or more
     */
    @VisibleForTesting
    fun formatLapNumber(lapCount: Int, lapNumber: Int): String {
        if (lapCount < 10) {
            return mContext.getString(R.string.lap_number_single_digit, lapNumber)
        } else {
            return mContext.getString(R.string.lap_number_double_digit, lapNumber)
        }
    }

    /**
     * @param lapTime   the lap time to be formatted
     * @param isBinding if the lap time is requested so it can be bound avoid notifying of data
     * set changes; they are not allowed to occur during bind
     * @return a formatted version of the lap time
     */
    @SuppressLint("NotifyDataSetChanged")
    private fun formatLapTime(lapTime: Long, isBinding: Boolean): String {
        // The longest lap dictates the way the given lapTime must be formatted.
        val longestLapTime = Math.max(mDataModel.getLongestLapTime(), lapTime)
        val formattedTime = formatTime(longestLapTime, lapTime, LRM_SPACE)

        // If the newly formatted lap time has altered the format, refresh all laps.
        val newLength = formattedTime.length
        if (!isBinding && mLastFormattedLapTimeLength != newLength) {
            mLastFormattedLapTimeLength = newLength
            notifyDataSetChanged()
        }

        return formattedTime
    }

    /**
     * @param accumulatedTime the accumulated time to be formatted
     * @param isBinding       if the lap time is requested so it can be bound avoid notifying of data
     * set changes; they are not allowed to occur during bind
     * @return a formatted version of the accumulated time
     */
    @SuppressLint("NotifyDataSetChanged")
    private fun formatAccumulatedTime(accumulatedTime: Long, isBinding: Boolean): String {
        val totalTime = getStopwatch().getTotalTime()
        val longestAccumulatedTime = Math.max(totalTime, accumulatedTime)
        val formattedTime = formatTime(longestAccumulatedTime, accumulatedTime, LRM_SPACE)

        // If the newly formatted accumulated time has altered the format, refresh all laps.
        val newLength = formattedTime.length
        if (!isBinding && mLastFormattedAccumulatedTimeLength != newLength) {
            mLastFormattedAccumulatedTimeLength = newLength
            notifyDataSetChanged()
        }

        return formattedTime
    }

    /**
     * @param maxTime   the maximum amount of time; used to choose a time format
     * @param time      the time to format guaranteed not to exceed `maxTime`
     * @param separator displayed between hours and minutes as well as minutes and seconds
     * @return a formatted version of the time
     */
    @VisibleForTesting
    private fun formatTime(maxTime: Long, time: Long, separator: String): String {
        val hours: Int
        val minutes: Int
        val seconds: Int
        val hundredths: Int
        if (time <= 0L) {
            // A negative time should be impossible, but is tolerated to avoid crashing the app.
            hours = 0
            minutes = 0
            seconds = 0
            hundredths = 0
        } else {
            hours = (time / DateUtils.HOUR_IN_MILLIS).toInt()
            var remainder = (time % DateUtils.HOUR_IN_MILLIS).toInt()

            minutes = (remainder / DateUtils.MINUTE_IN_MILLIS).toInt()
            remainder = (remainder % DateUtils.MINUTE_IN_MILLIS).toInt()

            seconds = (remainder / DateUtils.SECOND_IN_MILLIS).toInt()
            remainder = (remainder % DateUtils.SECOND_IN_MILLIS).toInt()

            hundredths = remainder / 10
        }

        sTimeBuilder.setLength(0)

        // The display of hours and minutes varies based on maxTime.
        if (maxTime < TEN_MINUTES) {
            sTimeBuilder.append(mUiDataModel.getFormattedNumber(minutes, 1))
        } else if (maxTime < HOUR) {
            sTimeBuilder.append(mUiDataModel.getFormattedNumber(minutes, 2))
        } else if (maxTime < TEN_HOURS) {
            sTimeBuilder.append(mUiDataModel.getFormattedNumber(hours, 1))
            sTimeBuilder.append(separator)
            sTimeBuilder.append(mUiDataModel.getFormattedNumber(minutes, 2))
        } else if (maxTime < HUNDRED_HOURS) {
            sTimeBuilder.append(mUiDataModel.getFormattedNumber(hours, 2))
            sTimeBuilder.append(separator)
            sTimeBuilder.append(mUiDataModel.getFormattedNumber(minutes, 2))
        } else {
            sTimeBuilder.append(mUiDataModel.getFormattedNumber(hours, 3))
            sTimeBuilder.append(separator)
            sTimeBuilder.append(mUiDataModel.getFormattedNumber(minutes, 2))
        }

        // The display of seconds and hundredths-of-a-second is constant.
        sTimeBuilder.append(separator)
        sTimeBuilder.append(mUiDataModel.getFormattedNumber(seconds, 2))
        sTimeBuilder.append(mDecimalSeparator)
        sTimeBuilder.append(mUiDataModel.getFormattedNumber(hundredths, 2))

        return sTimeBuilder.toString()
    }

    /**
     * Cache the child views of each lap item view.
     */
    class LapItemHolder(val binding: LapViewBinding, adapter: LapsAdapter) : RecyclerView.ViewHolder(binding.root) {

        private val adapter: LapsAdapter = adapter

        fun applyFonts() {
            val fonts = adapter.getFonts()

            binding.lapNumber.setTypeface(fonts.bold)
            binding.lapTime.setTypeface(fonts.general)
            binding.lapTotal.setTypeface(fonts.general)
        }
    }

    companion object {
        private const val TEN_MINUTES = 10 * DateUtils.MINUTE_IN_MILLIS
        private const val HOUR = DateUtils.HOUR_IN_MILLIS
        private const val TEN_HOURS = 10 * HOUR
        private const val HUNDRED_HOURS = 100 * HOUR

        private const val PAYLOAD_UPDATE_SETTINGS = "PAYLOAD_UPDATE_SETTINGS"

        /**
         * A single space preceded by a zero-width LRM; This groups adjacent chars left-to-right.
         */
        private const val LRM_SPACE = "​ "

        /**
         * Reusable StringBuilder that assembles a formatted time; alleviates memory churn.
         */
        private val sTimeBuilder = StringBuilder(12)
    }
}
