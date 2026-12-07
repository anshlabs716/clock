/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.uidata

import android.content.Context
import android.content.SharedPreferences

import androidx.annotation.StringRes

import com.anshlabs.clock.DeskClockApplication
import com.anshlabs.clock.R
import com.anshlabs.clock.alarms.AlarmFragment
import com.anshlabs.clock.clock.ClockFragment
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_TAB_TO_DISPLAY_INTEGER
import com.anshlabs.clock.stopwatch.StopwatchFragment
import com.anshlabs.clock.timer.TimerFragment
import com.anshlabs.clock.utils.Utils.enforceMainLooper

import java.util.Calendar

/**
 * All application-wide user interface data is accessible through this singleton.
 */
class UiDataModel private constructor() {

    /**
     * The model from which tab data are fetched.
     */
    private lateinit var mTabModel: TabModel

    /**
     * The model from which formatted strings are fetched.
     */
    private lateinit var mFormattedStringModel: FormattedStringModel

    /**
     * The model from which timed callbacks originate.
     */
    private lateinit var mPeriodicCallbackModel: PeriodicCallbackModel

    /**
     * The context may be set precisely once during the application life.
     */
    fun init(prefs: SharedPreferences) {
        val appContext: Context = DeskClockApplication.getAppContext()

        mPeriodicCallbackModel = PeriodicCallbackModel(appContext)
        mFormattedStringModel = FormattedStringModel(appContext, prefs)
        mTabModel = TabModel(appContext, prefs)
    }

    // ***********************
    // ** FORMATTED STRINGS **
    // ***********************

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
        enforceMainLooper()
        return mFormattedStringModel.getFormattedNumber(value)
    }

    /**
     * This method is intended to be used when formatting numbers occurs in a hotspot such as the
     * update loop of a timer or stopwatch. It returns cached results when possible in order to
     * provide speed and limit garbage to be collected by the virtual machine.
     *
     * @param value  a positive integer to format as a String
     * @param length the length of the String; zeroes are padded to match this length
     * @return the {@code value} formatted as a String in the current locale and padded to the
     * requested {@code length}
     * @throws IllegalArgumentException if {@code value} is negative
     */
    fun getFormattedNumber(value: Int, length: Int): String {
        enforceMainLooper()
        return mFormattedStringModel.getFormattedNumber(value, length)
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
     * @return single-character version of weekday name; e.g.: 'S', 'M', 'T', 'W', 'T', 'F', 'S'
     */
    fun getShortWeekday(calendarDay: Int): String {
        enforceMainLooper()
        return mFormattedStringModel.getShortWeekday(calendarDay)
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
        enforceMainLooper()
        return mFormattedStringModel.getLongWeekday(calendarDay)
    }

    // **********
    // ** TABS **
    // **********

    /**
     * Updates the list of visible tabs based on SharedPreferences.
     */
    fun updateActiveTabs(): Boolean {
        enforceMainLooper()
        return mTabModel.updateActiveTabs()
    }

    /**
     * @param tabListener to be notified when the selected tab changes
     */
    fun addTabListener(tabListener: TabListener) {
        enforceMainLooper()
        mTabModel.addTabListener(tabListener)
    }

    /**
     * @param tabListener to no longer be notified when the selected tab changes
     */
    fun removeTabListener(tabListener: TabListener) {
        enforceMainLooper()
        mTabModel.removeTabListener(tabListener)
    }

    /**
     * @return the number of tabs
     */
    fun getTabCount(): Int {
        enforceMainLooper()
        return mTabModel.getTabCount()
    }

    /**
     * @param position the position of the tab in the user interface
     * @return the tab at the given {@code ordinal}
     */
    fun getTabAt(position: Int): Tab {
        enforceMainLooper()
        return mTabModel.getTabAt(position)
    }

    /**
     * @param tab the tab to find
     * @return the current dynamic index of the tab, or -1 if hidden
     */
    fun getTabIndex(tab: Tab): Int {
        enforceMainLooper()
        return mTabModel.getTabIndex(tab)
    }

    /**
     * @param tab The tab to check
     * @return true if the tab is currently visible in the bottom navigation menu
     */
    fun isTabVisible(tab: Tab): Boolean {
        return getTabIndex(tab) != DEFAULT_TAB_TO_DISPLAY_INTEGER
    }

    /**
     * @return an enumerated value indicating the currently selected primary tab
     */
    fun getSelectedTab(): Tab {
        enforceMainLooper()
        return mTabModel.getSelectedTab()
    }

    /**
     * @param tab an enumerated value indicating the newly selected primary tab
     */
    fun setSelectedTab(tab: Tab) {
        enforceMainLooper()
        mTabModel.setSelectedTab(tab)
    }

    /**
     * Forces the recalculation of the default tab to display at startup.
     */
    fun applyDefaultTabPreference() {
        enforceMainLooper()
        mTabModel.applyDefaultTabPreference()
    }

    // ******************
    // ** SHORTCUT IDS **
    // ******************

    /**
     * @param category which category of shortcut of which to get the id
     * @param action   the desired action to perform
     * @return the id of the shortcut
     */
    fun getShortcutId(@StringRes category: Int, @StringRes action: Int): String {
        val appContext: Context = DeskClockApplication.getAppContext()

        if (category == R.string.category_stopwatch) {
            return appContext.getString(category)
        }
        return appContext.getString(category) + "_" + appContext.getString(action)
    }

    // *********************
    // ** TIMED CALLBACKS **
    // *********************

    /**
     * @param runnable to be called every minute
     * @param offset   an offset applied to the minute to control when the callback occurs
     */
    fun addHalfMinuteCallback(runnable: Runnable, offset: Long) {
        enforceMainLooper()
        mPeriodicCallbackModel.addHalfMinuteCallback(runnable, offset)
    }

    /**
     * @param runnable to be called every quarter-hour
     * @param offset   an offset applied to the quarter-hour to control when the callback occurs
     */
    fun addQuarterHourCallback(runnable: Runnable, offset: Long) {
        enforceMainLooper()
        mPeriodicCallbackModel.addQuarterHourCallback(runnable, offset)
    }

    /**
     * @param runnable to be called every midnight
     * @param offset   an offset applied to the midnight to control when the callback occurs
     */
    fun addMidnightCallback(runnable: Runnable, offset: Long) {
        enforceMainLooper()
        mPeriodicCallbackModel.addMidnightCallback(runnable, offset)
    }

    /**
     * @param runnable to no longer be called periodically
     */
    fun removePeriodicCallback(runnable: Runnable) {
        enforceMainLooper()
        mPeriodicCallbackModel.removePeriodicCallback(runnable)
    }

    // **************
    // ** APP TABS **
    // **************

    /**
     * Identifies each of the primary tabs within the application.
     */
    enum class Tab(fragmentClass: Class<*>, pageResId: Int, @StringRes labelResId: Int) {
        ALARMS(AlarmFragment::class.java, R.id.page_alarm, R.string.menu_alarm),
        CLOCKS(ClockFragment::class.java, R.id.page_clock, R.string.menu_clock),
        TIMERS(TimerFragment::class.java, R.id.page_timer, R.string.menu_timer),
        STOPWATCH(StopwatchFragment::class.java, R.id.page_stopwatch, R.string.menu_stopwatch);

        private val mFragmentClassName: String = fragmentClass.name
        private val mPageResId: Int = pageResId
        private val mLabelResId: Int = labelResId

        fun getFragmentClassName(): String {
            return mFragmentClassName
        }

        fun getPageResId(): Int {
            return mPageResId
        }

        fun getLabelResId(): Int {
            return mLabelResId
        }
    }

    companion object {

        /**
         * The single instance of this data model that exists for the life of the application.
         */
        private val sUiDataModel = UiDataModel()

        @JvmStatic
        fun getUiDataModel(): UiDataModel {
            return sUiDataModel
        }
    }
}
