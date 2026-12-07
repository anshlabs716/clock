/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.uidata

import android.content.SharedPreferences

import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_TAB_TO_DISPLAY_INTEGER
import com.anshlabs.clock.uidata.UiDataModel.Tab

/**
 * This class encapsulates the storage of tab data in {@link SharedPreferences}.
 */
class TabDAO private constructor() {

    companion object {

        /**
         * Key to a preference that stores the ordinal of the selected tab.
         */
        private const val KEY_SELECTED_TAB = "selected_tab"

        /**
         * @return an enumerated value indicating the currently selected primary tab
         */
        @JvmStatic
        fun getSelectedTab(prefs: SharedPreferences): Tab {
            val tabIndex = SettingsDAO.getTabToDisplay(prefs)
            return if (tabIndex == DEFAULT_TAB_TO_DISPLAY_INTEGER) {
                val ordinal = prefs.getInt(KEY_SELECTED_TAB, Tab.CLOCKS.ordinal)
                Tab.values()[ordinal]
            } else {
                Tab.values()[tabIndex]
            }
        }

        /**
         * @param tab an enumerated value indicating the newly selected primary tab
         */
        @JvmStatic
        fun setSelectedTab(prefs: SharedPreferences, tab: Tab) {
            prefs.edit().putInt(KEY_SELECTED_TAB, tab.ordinal).apply()
        }
    }
}
