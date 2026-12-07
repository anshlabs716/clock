/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.uidata

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.util.ArrayMap
import android.util.SparseArray

import com.anshlabs.clock.R
import com.anshlabs.clock.settings.PreferencesKeys
import com.anshlabs.clock.utils.SdkUtils

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale

import java.util.Calendar.JULY

/**
 * All formatted strings that are cached for performance are accessed via this model.
 */
@SuppressLint("UnspecifiedRegisterReceiverFlag")
class FormattedStringModel(context: Context, prefs: SharedPreferences) {

    /**
     * Retain a hard reference to the shared preference observer to prevent it from being garbage
     * collected. See {@link SharedPreferences#registerOnSharedPreferenceChangeListener} for detail.
     */
    @Suppress("FieldCanBeLocal")
    private val mPreferenceListener: SharedPreferences.OnSharedPreferenceChangeListener = PreferenceListener()

    /**
     * Clears data structures containing data that is locale-sensitive.
     */
    @Suppress("FieldCanBeLocal")
    private val mLocaleChangedReceiver: BroadcastReceiver = LocaleChangedReceiver()

    /**
     * Caches formatted numbers in the current locale padded with zeroes to requested lengths.
     * The first level of the cache maps length to the second level of the cache.
     * The second level of the cache maps an integer to a formatted String in the current locale.
     */
    private val mNumberFormatCache: SparseArray<SparseArray<String>> = SparseArray(3)

    /**
     * Single-character version of weekday names; e.g.: 'S', 'M', 'T', 'W', 'T', 'F', 'S'
     */
    private var mShortWeekdayNames: MutableMap<Int, String>? = null

    /**
     * Full weekday names; e.g.: 'Sunday', 'Monday', 'Tuesday', etc.
     */
    private var mLongWeekdayNames: MutableMap<Int, String>? = null

    private val mContext: Context = context

    init {
        prefs.registerOnSharedPreferenceChangeListener(mPreferenceListener)

        // Clear caches affected by locale when locale changes.
        val localeBroadcastFilter = IntentFilter()
        localeBroadcastFilter.addAction(Intent.ACTION_LOCALE_CHANGED)

        if (SdkUtils.isAtLeastAndroid13()) {
            localeBroadcastFilter.addAction(Intent.ACTION_APPLICATION_LOCALE_CHANGED)
        }

        if (SdkUtils.isAtLeastAndroid13()) {
            context.registerReceiver(mLocaleChangedReceiver, localeBroadcastFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(mLocaleChangedReceiver, localeBroadcastFilter)
        }
    }

    /**
     * This method is intended to be used when formatting numbers occurs in a hotspot such as the
     * update loop of a timer or stopwatch. It returns cached results when possible in order to
     * provide speed and limit garbage to be collected by the virtual machine.
     *
     * @param value a positive integer to format as a String
     * @return the {@code value} formatted as a String in the current locale
     * @throws IllegalArgumentException if {@code value} is negative
     */
    fun getFormattedNumber(value: Int): String {
        val length = if (value == 0) 1 else Math.log10(value.toDouble()).toInt() + 1
        return getFormattedNumber(value, length)
    }

    /**
     * This method is intended to be used when formatting numbers occurs in a hotspot such as the
     * update loop of a timer or stopwatch. It returns cached results when possible in order to
     * provide speed and limit garbage to be collected by the virtual machine.
     *
     * @param value  a positive integer to format as a String
     * @param length the length of the String; zeroes are padded to match this length. If
     *               {@code negative} is {@code true} the return value will contain a minus sign and a total
     *               length of {@code length + 1}.
     * @return the {@code value} formatted as a String in the current locale and padded to the
     * requested {@code length}
     * @throws IllegalArgumentException if {@code value} is negative
     */
    fun getFormattedNumber(value: Int, length: Int): String {
        if (value < 0) {
            throw IllegalArgumentException("value may not be negative: " + value)
        }

        // Look up the value cache using the length; -ve and +ve values are cached separately.
        var valueCache: SparseArray<String>? = mNumberFormatCache.get(length)
        if (valueCache == null) {
            valueCache = SparseArray<String>(Math.pow(10.0, length.toDouble()).toInt())
            mNumberFormatCache.put(length, valueCache)
        }

        // Look up the cached formatted value using the value.
        var formatted: String? = valueCache.get(value)
        if (formatted == null) {
            val formatPattern = when (length) {
                1 -> "%01d"
                2 -> "%02d"
                3 -> "%03d"
                4 -> "%04d"
                else -> "%0" + length + "d"
            }

            formatted = String.format(Locale.getDefault(), formatPattern, value)
            valueCache.put(value, formatted)
        }

        return formatted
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
     * @return single-character weekday name; e.g.: 'S', 'M', 'T', 'W', 'T', 'F', 'S'
     */
    fun getShortWeekday(calendarDay: Int): String {
        if (mShortWeekdayNames == null) {
            mShortWeekdayNames = ArrayMap(7)

            val format = SimpleDateFormat("ccccc", Locale.getDefault())
            for (i in Calendar.SUNDAY..Calendar.SATURDAY) {
                val calendar = GregorianCalendar(2014, JULY, 20 + i - 1)
                val weekday = format.format(calendar.time)
                mShortWeekdayNames!!.put(i, weekday)
            }
        }

        return mShortWeekdayNames!![calendarDay]!!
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
     * @return full weekday name; e.g.: 'Sunday', 'Monday', 'Tuesday', etc.
     */
    fun getLongWeekday(calendarDay: Int): String {
        if (mLongWeekdayNames == null) {
            mLongWeekdayNames = ArrayMap(7)

            val calendar = GregorianCalendar(2014, JULY, 20)
            val pattern = mContext.getString(R.string.full_wday_only)
            val format = SimpleDateFormat(pattern, Locale.getDefault())

            for (i in Calendar.SUNDAY..Calendar.SATURDAY) {
                val weekday = format.format(calendar.time)
                mLongWeekdayNames!!.put(i, weekday)
                calendar.add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        return mLongWeekdayNames!![calendarDay]!!
    }

    /**
     * Cached information that is locale-sensitive must be cleared in response to locale changes.
     */
    private inner class LocaleChangedReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            mNumberFormatCache.clear()
            mShortWeekdayNames = null
            mLongWeekdayNames = null
        }
    }

    private inner class PreferenceListener : SharedPreferences.OnSharedPreferenceChangeListener {
        override fun onSharedPreferenceChanged(prefs: SharedPreferences, key: String?) {
            if (PreferencesKeys.KEY_LANGUAGE_CODE == key) {
                mNumberFormatCache.clear()
                mShortWeekdayNames = null
                mLongWeekdayNames = null
            }
        }
    }

}
