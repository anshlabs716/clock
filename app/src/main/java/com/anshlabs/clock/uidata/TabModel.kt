/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.uidata

import android.content.ContentResolver
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Typeface
import android.text.TextUtils
import android.view.View.LAYOUT_DIRECTION_RTL

import com.anshlabs.clock.R
import com.anshlabs.clock.alarms.AlarmUpdateHandler
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.data.Stopwatch
import com.anshlabs.clock.data.Timer
import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_TAB_TO_DISPLAY_INTEGER
import com.anshlabs.clock.uidata.UiDataModel.Tab
import com.anshlabs.clock.utils.ThemeUtils

import java.util.ArrayList
import java.util.Locale

/**
 * All tab data is accessed via this model.
 */
class TabModel(private val mContext: Context, private val mPrefs: SharedPreferences) {

    /**
     * The listeners to notify when the selected tab is changed.
     */
    private val mTabListeners: MutableList<TabListener> = ArrayList()

    /**
     * An enumerated value indicating the currently selected tab.
     */
    private var mSelectedTab: Tab? = null

    private val mActiveTabs: MutableList<Tab> = ArrayList()

    init {
        updateActiveTabs()
    }

    /**
     * Updates the list of visible tabs based on {@link SharedPreferences}.
     *
     * <p>If the currently selected tab becomes hidden, this method automatically selects the first
     * available tab. It also performs necessary background cleanups for newly hidden tabs,
     * such as disabling active alarms, resetting timers, and resetting the stopwatch.</p>
     *
     * @return {@code true} if the visibility of the tabs has changed, {@code false} otherwise.
     */
    fun updateActiveTabs(): Boolean {
        val newActiveTabs: MutableList<Tab> = ArrayList()

        val isAlarmTabVisible = SettingsDAO.isAlarmTabVisible(mPrefs)
        val isClockTabVisible = SettingsDAO.isClockTabVisible(mPrefs)
        val isTimerTabVisible = SettingsDAO.isTimerTabVisible(mPrefs)
        val isStopwatchTabVisible = SettingsDAO.isStopwatchTabVisible(mPrefs)

        if (isAlarmTabVisible) {
            newActiveTabs.add(Tab.ALARMS)
        }

        if (isClockTabVisible) {
            newActiveTabs.add(Tab.CLOCKS)
        }

        if (isTimerTabVisible) {
            newActiveTabs.add(Tab.TIMERS)
        }

        if (isStopwatchTabVisible) {
            newActiveTabs.add(Tab.STOPWATCH)
        }

        // This shouldn't happen because it's impossible to uncheck all the entries in the "Visible tabs" setting
        if (newActiveTabs.isEmpty()) {
            newActiveTabs.add(Tab.ALARMS)
        }

        if (mActiveTabs == newActiveTabs) {
            return false
        }

        val dataModel = DataModel.getDataModel()
        val recentlyHiddenTabs: MutableList<Tab> = ArrayList(mActiveTabs)
        recentlyHiddenTabs.removeAll(newActiveTabs)

        mActiveTabs.clear()
        mActiveTabs.addAll(newActiveTabs)

        // If the currently selected tab has just been hidden, switch to the first available tab
        if (mSelectedTab != null && !mActiveTabs.contains(mSelectedTab!!)) {
            setSelectedTab(mActiveTabs[0])
        }

        // Disable alarms if the Alarm tab is not visible
        if (recentlyHiddenTabs.contains(Tab.ALARMS)) {
            val appContext: Context = mContext.applicationContext
            val cr: ContentResolver = appContext.contentResolver
            val font: Typeface = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(mPrefs)) ?: Typeface.DEFAULT
            val isVibrationsEnabled: Boolean = SettingsDAO.isVibrationsEnabled(mPrefs)

            AppExecutors.getDiskIO().execute {
                val alarmUpdateHandler = AlarmUpdateHandler(
                    appContext, mPrefs, font, null, null, isVibrationsEnabled)
                val alarms: List<Alarm> = Alarm.getAlarms(cr, null)

                for (alarm in alarms) {
                    if (alarm.enabled) {
                        alarm.enabled = false

                        alarmUpdateHandler.asyncUpdateAlarm(alarm, false, false)
                    }
                }
            }
        }

        // Reset running timers if the Timer tab is not visible
        if (recentlyHiddenTabs.contains(Tab.TIMERS)) {
            for (timer in ArrayList(dataModel.getTimers())) {
                if (!timer.isReset()) {
                    dataModel.resetTimer(timer, R.string.label_deskclock)
                }
            }
        }

        // Reset running stopwatch if the Stopwatch tab is not visible
        if (recentlyHiddenTabs.contains(Tab.STOPWATCH)) {
            val stopwatch: Stopwatch = dataModel.getStopwatch()
            if (!stopwatch.isReset()) {
                dataModel.resetStopwatch()
            }
        }

        return true
    }

    /**
     * @param tabListener to be notified when the selected tab changes
     */
    fun addTabListener(tabListener: TabListener) {
        mTabListeners.add(tabListener)
    }

    /**
     * @param tabListener to no longer be notified when the selected tab changes
     */
    fun removeTabListener(tabListener: TabListener) {
        mTabListeners.remove(tabListener)
    }

    /**
     * @return the number of tabs
     */
    fun getTabCount(): Int {
        return mActiveTabs.size
    }

    /**
     * @param ordinal the ordinal (left-to-right index) of the tab
     * @return the tab at the given {@code ordinal}
     */
    fun getTab(ordinal: Int): Tab {
        return mActiveTabs[ordinal]
    }

    /**
     * @param position the position of the tab in the user interface
     * @return the tab at the given {@code ordinal}
     */
    fun getTabAt(position: Int): Tab {
        val ordinal: Int
        if (TextUtils.getLayoutDirectionFromLocale(Locale.getDefault()) == LAYOUT_DIRECTION_RTL) {
            ordinal = getTabCount() - position - 1
        } else {
            ordinal = position
        }
        return getTab(ordinal)
    }

    /**
     * @param tab the tab to find
     * @return the current dynamic index of the tab, or -1 if hidden
     */
    fun getTabIndex(tab: Tab): Int {
        val ordinal = mActiveTabs.indexOf(tab)

        if (ordinal == -1) {
            return -1
        }

        if (TextUtils.getLayoutDirectionFromLocale(Locale.getDefault()) == LAYOUT_DIRECTION_RTL) {
            return getTabCount() - ordinal - 1
        }

        return ordinal
    }

    /**
     * @return an enumerated value indicating the currently selected primary tab
     */
    fun getSelectedTab(): Tab {
        if (mSelectedTab == null) {
            mSelectedTab = TabDAO.getSelectedTab(mPrefs)

            // At startup: make sure the saved tab is visible
            if (!mActiveTabs.contains(mSelectedTab!!)) {
                mSelectedTab = mActiveTabs[0]
            }
        }
        return mSelectedTab!!
    }

    /**
     * @param tab an enumerated value indicating the newly selected primary tab
     */
    fun setSelectedTab(tab: Tab) {
        val oldSelectedTab = getSelectedTab()
        if (oldSelectedTab !== tab) {
            mSelectedTab = tab
            val tabIndex = SettingsDAO.getTabToDisplay(mPrefs)
            if (tabIndex == DEFAULT_TAB_TO_DISPLAY_INTEGER) {
                TabDAO.setSelectedTab(mPrefs, tab)
            }

            // Notify of the tab change.
            for (tl in mTabListeners) {
                tl.selectedTabChanged(tab)
            }
        }
    }

    /**
     * Forces the selected tab to be recalculated based on the startup preferences.
     * This is crucial when the app is restarted while the process was kept alive
     * by a foreground service, preventing the cached tab from overriding the startup setting.
     */
    fun applyDefaultTabPreference() {
        val targetTab = TabDAO.getSelectedTab(mPrefs)

        if (mActiveTabs.contains(targetTab)) {
            mSelectedTab = targetTab
        } else if (!mActiveTabs.isEmpty()) {
            mSelectedTab = mActiveTabs[0]
        }
    }

}
