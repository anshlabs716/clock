/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.data

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.util.ArrayMap

import androidx.annotation.VisibleForTesting

import com.anshlabs.clock.R
import com.anshlabs.clock.utils.FormattedTextUtils
import com.anshlabs.clock.utils.Utils
import com.google.android.material.color.MaterialColors

import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Calendar.DAY_OF_WEEK
import java.util.Calendar.FRIDAY
import java.util.Calendar.MONDAY
import java.util.Calendar.SATURDAY
import java.util.Calendar.SUNDAY
import java.util.Calendar.THURSDAY
import java.util.Calendar.TUESDAY
import java.util.Calendar.WEDNESDAY
import java.util.Collections

/**
 * This class is responsible for encoding a weekly repeat cycle in a {@link #getBits bitset}. It
 * also converts between those bits and the {@link Calendar#DAY_OF_WEEK} values for easier mutation
 * and querying.
 *
 * @param mBits An encoded form of a weekly repeat schedule.
 */
data class Weekdays private constructor(val mBits: Int) {

    /**
     * @param calendarDay any of the following values
     *                    <ul>
     *                    <li>{@link Calendar#SUNDAY}</li>
     *                    <li>{@link Calendar#MONDAY}</li>
     *                    <li>{@link Calendar#TUESDAY}</li>
     *                    <li>{@link Calendar#WEDNESDAY}</li>
     *                    <li>{@link Calendar#THURSDAY}</li>
     *                    <li>{@link Calendar#FRIDAY}</li>
     *                    <li>{@link Calendar#SATURDAY}</li>
     *                    </ul>
     * @param on          {@code true} if the {@code calendarDay} is on; {@code false} otherwise
     * @return a WeekDays instance with the {@code calendarDay} mutated
     */
    fun setBit(calendarDay: Int, on: Boolean): Weekdays {
        val bit = sCalendarDayToBit[calendarDay]
        if (bit == null) {
            return this
        }
        return if (on) Weekdays(mBits or bit) else Weekdays(mBits and bit.inv())
    }

    /**
     * @param calendarDay any of the following values
     *                    <ul>
     *                    <li>{@link Calendar#SUNDAY}</li>
     *                    <li>{@link Calendar#MONDAY}</li>
     *                    <li>{@link Calendar#TUESDAY}</li>
     *                    <li>{@link Calendar#WEDNESDAY}</li>
     *                    <li>{@link Calendar#THURSDAY}</li>
     *                    <li>{@link Calendar#FRIDAY}</li>
     *                    <li>{@link Calendar#SATURDAY}</li>
     *                    </ul>
     * @return {@code true} if the given {@code calendarDay}
     */
    fun isBitOn(calendarDay: Int): Boolean {
        val bit = sCalendarDayToBit[calendarDay]
        if (bit == null) {
            throw IllegalArgumentException("$calendarDay is not a valid weekday")
        }
        return (mBits and bit) > 0
    }

    /**
     * @return the weekly repeat schedule encoded as an integer
     */
    fun getBits(): Int {
        return mBits
    }

    /**
     * @return {@code true} if at least one weekday is enabled in the repeat schedule
     */
    fun isRepeating(): Boolean {
        return mBits != 0
    }

    /**
     * @return {@code true} if all days of the week are selected; {@code false} otherwise.
     */
    fun isAllDaysSelected(): Boolean {
        return mBits == ALL_DAYS
    }

    /**
     * Note: only the day-of-week is read from the {@code time}. The time fields
     * are not considered in this computation.
     *
     * @param time a timestamp relative to which the answer is given
     * @return the number of days between the given {@code time} and the previous enabled weekday
     * which is always between 1 and 7 inclusive; {@code -1} if no weekdays are enabled
     */
    fun getDistanceToPreviousDay(time: Calendar): Int {
        var calendarDay = time.get(DAY_OF_WEEK)
        for (count in 1..7) {
            calendarDay--
            if (calendarDay < SUNDAY) {
                calendarDay = SATURDAY
            }
            if (isBitOn(calendarDay)) {
                return count
            }
        }

        return -1
    }

    /**
     * Note: only the day-of-week is read from the {@code time}. The time fields
     * are not considered in this computation.
     *
     * @param time a timestamp relative to which the answer is given
     * @return the number of days between the given {@code time} and the next enabled weekday which
     * is always between 0 and 6 inclusive; {@code -1} if no weekdays are enabled
     */
    fun getDistanceToNextDay(time: Calendar): Int {
        var calendarDay = time.get(DAY_OF_WEEK)
        for (count in 0 until 7) {
            if (isBitOn(calendarDay)) {
                return count
            }

            calendarDay++
            if (calendarDay > SATURDAY) {
                calendarDay = SUNDAY
            }
        }

        return -1
    }

    override fun equals(o: Any?): Boolean {
        if (this === o) return true
        if (o == null || this.javaClass != o.javaClass) return false

        val weekdays = o as Weekdays
        return mBits == weekdays.mBits
    }

    override fun toString(): String {
        val builder = StringBuilder(19)
        builder.append("[")
        if (isBitOn(MONDAY)) {
            builder.append(if (builder.length > 1) " M" else "M")
        }
        if (isBitOn(TUESDAY)) {
            builder.append(if (builder.length > 1) " T" else "T")
        }
        if (isBitOn(WEDNESDAY)) {
            builder.append(if (builder.length > 1) " W" else "W")
        }
        if (isBitOn(THURSDAY)) {
            builder.append(if (builder.length > 1) " Th" else "Th")
        }
        if (isBitOn(FRIDAY)) {
            builder.append(if (builder.length > 1) " F" else "F")
        }
        if (isBitOn(SATURDAY)) {
            builder.append(if (builder.length > 1) " Sa" else "Sa")
        }
        if (isBitOn(SUNDAY)) {
            builder.append(if (builder.length > 1) " Su" else "Su")
        }
        builder.append("]")
        return builder.toString()
    }

    /**
     * @param context for accessing resources
     * @param order   the order in which to present the weekdays
     * @return the enabled weekdays in the given {@code order}
     */
    fun toString(context: Context, order: Order): String {
        return toString(context, order, false)
    }

    /**
     * @param context for accessing resources
     * @param order   the order in which to present the weekdays
     * @return the enabled weekdays in the given {@code order} in a manner that
     * is most appropriate for talk-back
     */
    fun toAccessibilityString(context: Context, order: Order): String {
        return toString(context, order, true)
    }

    @VisibleForTesting
    internal fun getCount(): Int {
        var count = 0
        for (calendarDay in SUNDAY..SATURDAY) {
            if (isBitOn(calendarDay)) {
                count++
            }
        }
        return count
    }

    /**
     * @param context        for accessing resources
     * @param order          the order in which to present the weekdays
     * @param forceLongNames if {@code true} the un-abbreviated weekdays are used
     * @return the enabled weekdays in the given {@code order}
     */
    private fun toString(context: Context, order: Order, forceLongNames: Boolean): String {
        if (!isRepeating()) {
            return ""
        }

        if (mBits == ALL_DAYS) {
            return context.getString(R.string.every_day)
        }

        val longNames = forceLongNames || getCount() <= 1
        val dfs = DateFormatSymbols()
        val weekdays = if (longNames) dfs.getWeekdays() else dfs.getShortWeekdays()

        val separator = context.getString(R.string.day_concat)

        val builder = StringBuilder(40)
        for (calendarDay in order.getCalendarDays()) {
            if (isBitOn(calendarDay)) {
                if (!TextUtils.isEmpty(builder)) {
                    builder.append(separator)
                }

                val dayName = FormattedTextUtils.capitalizeFirstLetter(weekdays[calendarDay], Utils.getLocaleFromContext(context))
                builder.append(dayName)
            }
        }
        return builder.toString()
    }

    /**
     * Returns a styled representation of the repeating days of the week.
     * <p>
     * This method builds a {@link SpannableStringBuilder} containing the names of the days
     * on which the alarm is set to repeat. The day corresponding to the next scheduled alarm
     * (if provided) will be colored and displayed in bold.
     * </p>
     *
     * @param context        the context used to access resources
     * @param order          the preferred order of weekdays (e.g., starting on Monday or Sunday)
     * @param forceLongNames whether to force the use of full weekday names
     * @param nextAlarmDay   the calendar day (e.g., {@link Calendar#MONDAY}) of the next alarm;
     *                       if matched, that day will be styled in bold
     * @return a {@link CharSequence} with the formatted and styled weekday names
     */
    fun toStyledString(context: Context, order: Order, forceLongNames: Boolean, nextAlarmDay: Int): CharSequence {
        if (!isRepeating()) {
            return ""
        }

        val longNames = forceLongNames || getCount() <= 1
        val dfs = DateFormatSymbols()
        val weekdays = if (longNames) dfs.getWeekdays() else dfs.getShortWeekdays()
        val separator = context.getString(R.string.day_concat)

        val builder = SpannableStringBuilder()
        for (calendarDay in order.getCalendarDays()) {
            if (isBitOn(calendarDay)) {
                if (!TextUtils.isEmpty(builder)) {
                    builder.append(separator)
                }

                val dayName = FormattedTextUtils.capitalizeFirstLetter(weekdays[calendarDay], Utils.getLocaleFromContext(context))

                val start = builder.length
                builder.append(dayName)
                val end = builder.length

                if (calendarDay == nextAlarmDay) {
                    val primaryColor = MaterialColors.getColor(context, androidx.appcompat.R.attr.colorPrimary, Color.BLACK)
                    builder.setSpan(ForegroundColorSpan(primaryColor), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    builder.setSpan(StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }
        return builder
    }

    /**
     * The preferred starting day of the week can differ by locale. This enumerated value is used to
     * describe the preferred ordering.
     */
    enum class Order(vararg calendarDays: Int) {
        SAT_TO_FRI(SATURDAY, SUNDAY, MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY),
        SUN_TO_SAT(SUNDAY, MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY, SATURDAY),
        MON_TO_SUN(MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY, SATURDAY, SUNDAY);

        private val mCalendarDays: List<Int> = calendarDays.toList()

        fun getCalendarDays(): List<Int> {
            return mCalendarDays
        }
    }

    companion object {

        /**
         * All valid bits set.
         */
        private const val ALL_DAYS = 0x7F

        /**
         * Maps calendar weekdays to the bit masks that represent them in this class.
         */
        private val sCalendarDayToBit: Map<Int, Int>

        init {
            val map: MutableMap<Int, Int> = ArrayMap(7)
            map.put(MONDAY, 0x01)
            map.put(TUESDAY, 0x02)
            map.put(WEDNESDAY, 0x04)
            map.put(THURSDAY, 0x08)
            map.put(FRIDAY, 0x10)
            map.put(SATURDAY, 0x20)
            map.put(SUNDAY, 0x40)
            sCalendarDayToBit = Collections.unmodifiableMap(map)
        }

        /**
         * An instance with no weekdays in the weekly repeat cycle.
         */
        @JvmField
        val NONE: Weekdays = fromBits(0)

        /**
         * @param bits {@link #getBits bits} representing the encoded weekly repeat schedule
         * @return a Weekdays instance representing the same repeat schedule as the {@code bits}
         */
        @JvmStatic
        fun fromBits(bits: Int): Weekdays {
            // Mask off the unused bits.
            return Weekdays(ALL_DAYS and bits)
        }

        /**
         * @param calendarDays an array containing any or all of the following values
         *                     <ul>
         *                     <li>{@link Calendar#SUNDAY}</li>
         *                     <li>{@link Calendar#MONDAY}</li>
         *                     <li>{@link Calendar#TUESDAY}</li>
         *                     <li>{@link Calendar#WEDNESDAY}</li>
         *                     <li>{@link Calendar#THURSDAY}</li>
         *                     <li>{@link Calendar#FRIDAY}</li>
         *                     <li>{@link Calendar#SATURDAY}</li>
         *                     </ul>
         * @return a Weekdays instance representing the given {@code calendarDays}
         */
        @JvmStatic
        fun fromCalendarDays(vararg calendarDays: Int): Weekdays {
            var bits = 0
            for (calendarDay in calendarDays) {
                val bit = sCalendarDayToBit[calendarDay]
                if (bit != null) {
                    bits = bits or bit
                }
            }
            return Weekdays(bits)
        }
    }
}
