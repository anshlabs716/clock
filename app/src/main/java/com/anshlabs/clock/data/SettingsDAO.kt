/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.data

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.icu.text.TimeZoneNames
import android.net.Uri
import android.text.format.DateUtils

import com.anshlabs.clock.R
import com.anshlabs.clock.data.DataModel.CitySort
import com.anshlabs.clock.data.DataModel.ClockStyle
import com.anshlabs.clock.data.DataModel.HeadphonesButtonBehavior
import com.anshlabs.clock.data.DataModel.PowerButtonBehavior
import com.anshlabs.clock.data.DataModel.VolumeButtonBehavior
import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.settings.PreferencesDefaultValues
import com.anshlabs.clock.settings.PreferencesKeys
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils

import java.util.Arrays
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * This class encapsulates the storage of application preferences in {@link SharedPreferences}.
 */
class SettingsDAO private constructor() {

    companion object {

        /**
         * Key to a preference that stores the preferred sort order of world cities.
         */
        private const val KEY_SORT_PREFERENCE = "sort_preference"

        /**
         * Key to a preference that stores the ringtone of an existing alarm.
         */
        const val KEY_SELECTED_ALARM_RINGTONE_URI: String = "selected_alarm_ringtone_uri"

        /**
         * Key to a preference that stores the global broadcast id.
         */
        private const val KEY_ALARM_GLOBAL_ID = "intent.extra.alarm.global.id"

        /**
         * @return the id used to discriminate relevant AlarmManager callbacks from defunct ones
         */
        @JvmStatic
        fun getGlobalIntentId(prefs: SharedPreferences): Int {
            return prefs.getInt(KEY_ALARM_GLOBAL_ID, -1)
        }

        /**
         * Update the id used to discriminate relevant AlarmManager callbacks from defunct ones
         */
        @JvmStatic
        fun updateGlobalIntentId(prefs: SharedPreferences) {
            val globalId = prefs.getInt(KEY_ALARM_GLOBAL_ID, -1) + 1
            prefs.edit().putInt(KEY_ALARM_GLOBAL_ID, globalId).apply()
        }

        /**
         * @return {@code true} if the foreground service is enabled to display a persistent notification.
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isForegroundServiceEnabled(prefs: SharedPreferences): Boolean {
            return prefs.getBoolean(PreferencesKeys.KEY_ENABLE_FOREGROUND_SERVICE, PreferencesDefaultValues.DEFAULT_ENABLE_FOREGROUND_SERVICE)
        }

        /**
         * @return an enumerated value indicating the order in which cities are ordered
         */
        @JvmStatic
        fun getCitySort(prefs: SharedPreferences): CitySort {
            val defaultSortOrdinal = CitySort.NAME.ordinal
            val citySortOrdinal = prefs.getInt(KEY_SORT_PREFERENCE, defaultSortOrdinal)
            return CitySort.values()[citySortOrdinal]
        }

        /**
         * Adjust the sort order of cities.
         */
        @JvmStatic
        internal fun toggleCitySort(prefs: SharedPreferences) {
            val oldSort = getCitySort(prefs)
            val newSort = if (oldSort == CitySort.NAME) CitySort.UTC_OFFSET else CitySort.NAME
            prefs.edit().putInt(KEY_SORT_PREFERENCE, newSort.ordinal).apply()
        }

        /**
         * @return sorting of cities by time zone in ascending order, by name or manually.
         */
        @JvmStatic
        fun getCitySorting(prefs: SharedPreferences): String {
            // Default value must match the one in res/xml/settings_clock.xml
            return prefs.getString(PreferencesKeys.KEY_SORT_CITIES, PreferencesDefaultValues.DEFAULT_SORT_CITIES_BY_ASCENDING_TIME_ZONE)!!
        }

        /**
         * @return {@code true} if a flag should be displayed next to the city name; {@code false} otherwise.
         */
        @JvmStatic
        fun isCityFlagEnabled(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_clock.xml
            return prefs.getBoolean(PreferencesKeys.KEY_ENABLE_CITY_FLAG, PreferencesDefaultValues.DEFAULT_ENABLE_CITY_FLAG)
        }

        /**
         * @return {@code true} if a note can be added to the cities; {@code false} otherwise.
         */
        @JvmStatic
        fun isCityNoteEnabled(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_clock.xml
            return prefs.getBoolean(PreferencesKeys.KEY_ENABLE_CITY_NOTE, PreferencesDefaultValues.DEFAULT_ENABLE_CITY_NOTE)
        }

        /**
         * @return {@code true} if a clock for the user's home timezone should be automatically
         * displayed when it doesn't match the current timezone
         */
        @JvmStatic
        fun getAutoShowHomeClock(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_clock.xml
            return prefs.getBoolean(PreferencesKeys.KEY_AUTO_HOME_CLOCK, PreferencesDefaultValues.DEFAULT_AUTO_HOME_CLOCK)
        }

        /**
         * @return {@code true} if the users wants to automatically show a clock for their home timezone
         * when they have traveled outside of that timezone
         */
        @JvmStatic
        fun getShowHomeClock(context: Context, prefs: SharedPreferences): Boolean {
            if (!getAutoShowHomeClock(prefs)) {
                return false
            }

            // Show the home clock if the current time and home time differ.
            // (By using UTC offset for this comparison the various DST rules are considered)
            val defaultTZ = TimeZone.getDefault()
            val homeTimeZone = getHomeTimeZone(context, prefs, defaultTZ)
            val now = System.currentTimeMillis()
            return homeTimeZone.getOffset(now) != defaultTZ.getOffset(now)
        }

        /**
         * @return the user's home timezone
         */
        @JvmStatic
        fun getHomeTimeZone(context: Context, prefs: SharedPreferences, defaultTZ: TimeZone): TimeZone {
            var timeZoneId = prefs.getString(PreferencesKeys.KEY_HOME_TIME_ZONE, PreferencesDefaultValues.DEFAULT_HOME_TIME_ZONE)

            // If the recorded home timezone is legal, use it.
            val timeZones = getTimeZones(context, System.currentTimeMillis(), isCityFlagEnabled(prefs))
            if (timeZones.contains(timeZoneId)) {
                return TimeZone.getTimeZone(timeZoneId)
            }

            // No legal home timezone has yet been recorded, attempt to record the default.
            timeZoneId = defaultTZ.getID()
            if (timeZones.contains(timeZoneId)) {
                prefs.edit().putString(PreferencesKeys.KEY_HOME_TIME_ZONE, timeZoneId).apply()
            }

            // The timezone returned here may be valid or invalid. When it matches TimeZone.getDefault()
            // the Home city will not show, regardless of its validity.
            return defaultTZ
        }

        /**
         * @param currentTime timezone offsets created relative to this time
         * @return a description of the time zones available for selection
         */
        @JvmStatic
        fun getTimeZones(context: Context, currentTime: Long, isFlagEnabled: Boolean): TimeZones {
            val timeZoneIds = context.getResources().getStringArray(R.array.timezone_values)

            // Create TimeZoneDescriptors for each TimeZone so they can be sorted.
            val descriptors = arrayOfNulls<TimeZoneDescriptor>(timeZoneIds.size)
            val appLocale = Utils.getLocaleFromContext(context)

            for (i in timeZoneIds.indices) {
                // Pass only the ID; the name will be generated automatically.
                descriptors[i] = TimeZoneDescriptor.create(context, appLocale, timeZoneIds[i], currentTime, isFlagEnabled)
            }

            @Suppress("UNCHECKED_CAST")
            Arrays.sort(descriptors as Array<TimeZoneDescriptor>)

            // Transfer the TimeZoneDescriptors into parallel arrays for easy consumption by the caller.
            val tzIds = arrayOfNulls<CharSequence>(descriptors.size)
            val tzNames = arrayOfNulls<CharSequence>(descriptors.size)
            for (i in descriptors.indices) {
                val descriptor = descriptors[i]!!
                tzIds[i] = descriptor.timeZoneId
                tzNames[i] = descriptor.timeZoneName
            }

            @Suppress("UNCHECKED_CAST")
            val timeZones = TimeZones(
                tzIds as Array<CharSequence>,
                tzNames as Array<CharSequence>
            )
            return timeZones
        }

        /**
         * @return {@code true} if the Debug settings are displayed for release versions. {@code false} otherwise.
         */
        @JvmStatic
        fun isDebugSettingsDisplayed(prefs: SharedPreferences): Boolean {
            return prefs.getBoolean(PreferencesKeys.KEY_DISPLAY_DEBUG_SETTINGS, PreferencesDefaultValues.DEFAULT_DISPLAY_DEBUG_SETTINGS)
        }

        /**
         * @return {@code true} if a ringtone is played automatically after being selected in the ringtone picker;
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isAutoPlayEnabled(prefs: SharedPreferences): Boolean {
            return prefs.getBoolean(PreferencesKeys.KEY_IS_AUTO_PLAY_ENABLED, true)
        }

        /**
         * Enables automatic ringtone playback after selecting it in the ringtone picker.
         */
        @JvmStatic
        fun setAutoPlayEnabled(prefs: SharedPreferences, isEnabled: Boolean) {
            prefs.edit().putBoolean(PreferencesKeys.KEY_IS_AUTO_PLAY_ENABLED, isEnabled).apply()
        }

        /**
         * @return a value indicating whether analog or digital clocks are displayed in the app
         */
        @JvmStatic
        fun getClockStyle(prefs: SharedPreferences): ClockStyle {
            return getClockStyle(prefs, PreferencesKeys.KEY_CLOCK_STYLE)
        }

        /**
         * @return the clock dial applied in the Clock tab.
         */
        @JvmStatic
        fun getClockDial(prefs: SharedPreferences): String {
            // Default value must match the one in res/xml/settings_clock.xml
            return prefs.getString(PreferencesKeys.KEY_CLOCK_DIAL, PreferencesDefaultValues.DEFAULT_CLOCK_DIAL)!!
        }

        /**
         * @return the material clock dial applied in the Clock tab.
         */
        @JvmStatic
        fun getClockDialMaterial(prefs: SharedPreferences): String {
            // Default value must match the one in res/xml/settings_clock.xml
            return prefs.getString(PreferencesKeys.KEY_CLOCK_DIAL_MATERIAL, PreferencesDefaultValues.DEFAULT_CLOCK_DIAL_MATERIAL)!!
        }

        /**
         * @return the analog clock size applied in the Clock tab.
         */
        @JvmStatic
        fun getAnalogClockSize(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_clock.xml
            return prefs.getInt(PreferencesKeys.KEY_ANALOG_CLOCK_SIZE, PreferencesDefaultValues.DEFAULT_ANALOG_CLOCK_SIZE)
        }

        /**
         * @return the clock second hand applied in the Clock tab.
         */
        @JvmStatic
        fun getClockSecondHand(prefs: SharedPreferences): String {
            // Default value must match the one in res/xml/settings_clock.xml
            return prefs.getString(PreferencesKeys.KEY_CLOCK_SECOND_HAND, PreferencesDefaultValues.DEFAULT_CLOCK_SECOND_HAND)!!
        }

        /**
         * @return {@code true} if the next alarm is displayed in the clock tab; {@code false} otherwise.
         */
        @JvmStatic
        fun isNextAlarmDisplayed(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_clock.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DISPLAY_NEXT_ALARM, PreferencesDefaultValues.DEFAULT_DISPLAY_NEXT_ALARM)
        }

        /**
         * @return the font applied to the digital clock in the Clock tab.
         */
        @JvmStatic
        fun getDigitalClockFont(prefs: SharedPreferences): String? {
            return prefs.getString(PreferencesKeys.KEY_DIGITAL_CLOCK_FONT, null)
        }


        /**
         * @return the font size applied in the Clock tab.
         */
        @JvmStatic
        fun getDigitalClockFontSize(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_clock.xml
            return prefs.getInt(PreferencesKeys.KEY_DIGITAL_CLOCK_FONT_SIZE, PreferencesDefaultValues.DEFAULT_DIGITAL_CLOCK_FONT_SIZE)
        }

        /**
         * @return {@code true} if the text is displayed in uppercase in the clock tab; {@code false} otherwise.
         */
        @JvmStatic
        fun isTextUppercaseDisplayed(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_clock.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DISPLAY_TEXT_UPPERCASE, PreferencesDefaultValues.DEFAULT_TEXT_UPPERCASE_DISPLAYED)
        }

        /**
         * @return the font size applied to the date and next alarm in the Clock tab.
         */
        @JvmStatic
        fun getDateSize(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_clock.xml
            return prefs.getInt(PreferencesKeys.KEY_DATE_AND_NEXT_ALARM_SIZE, PreferencesDefaultValues.DEFAULT_CLOCK_TAB_TEXT_SIZE)
        }

        /**
         * @return the font size applied to the city name in the Clock tab.
         */
        @JvmStatic
        fun getCityNameSize(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_clock.xml
            return prefs.getInt(PreferencesKeys.KEY_CITY_NAME_SIZE, PreferencesDefaultValues.DEFAULT_CITY_NAME_SIZE)
        }

        /**
         * @return the font size applied to the city time difference in the Clock tab.
         */
        @JvmStatic
        fun getCityTimeDifferenceSize(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_clock.xml
            return prefs.getInt(PreferencesKeys.KEY_CITY_TIME_DIFFERENCE_SIZE, PreferencesDefaultValues.DEFAULT_CLOCK_TAB_TEXT_SIZE)
        }

        /**
         * @return the font size applied to the city note in the Clock tab.
         */
        @JvmStatic
        fun getCityNoteSize(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_clock.xml
            return prefs.getInt(PreferencesKeys.KEY_CITY_NOTE_SIZE, PreferencesDefaultValues.DEFAULT_CLOCK_TAB_TEXT_SIZE)
        }

        /**
         * @return the font size applied to the city digital clock in the Clock tab.
         */
        @JvmStatic
        fun getCityDigitalClockSize(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_clock.xml
            return prefs.getInt(PreferencesKeys.KEY_CITY_DIGITAL_CLOCK_SIZE, PreferencesDefaultValues.DEFAULT_CITY_DIGITAL_CLOCK_SIZE)
        }

        /**
         * @return the font size applied to the city analog clock in the Clock tab.
         */
        @JvmStatic
        fun getCityAnalogClockSize(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_clock.xml
            return prefs.getInt(PreferencesKeys.KEY_CITY_ANALOG_CLOCK_SIZE, PreferencesDefaultValues.DEFAULT_ANALOG_CLOCK_SIZE)
        }

        /**
         * @return the theme applied.
         */
        @JvmStatic
        fun getTheme(prefs: SharedPreferences): String {
            // Default value must match the one in res/xml/settings_interface_customization.xml
            return prefs.getString(PreferencesKeys.KEY_THEME, PreferencesDefaultValues.SYSTEM_THEME)!!
        }

        /**
         * @return the accent color applied.
         */
        @JvmStatic
        fun getAccentColor(prefs: SharedPreferences): String {
            // Default value must match the one in res/xml/settings_interface_customization.xml
            return prefs.getString(PreferencesKeys.KEY_ACCENT_COLOR, PreferencesDefaultValues.DEFAULT_ACCENT_COLOR)!!
        }

        /**
         * @return {@code true} if auto night accent color is enabled. {@code false} otherwise.
         */
        @JvmStatic
        fun isAutoNightAccentColorEnabled(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_interface_customization.xml
            return prefs.getBoolean(PreferencesKeys.KEY_AUTO_NIGHT_ACCENT_COLOR, PreferencesDefaultValues.DEFAULT_AUTO_NIGHT_ACCENT_COLOR)
        }

        /**
         * @return the night accent color applied.
         */
        @JvmStatic
        fun getNightAccentColor(prefs: SharedPreferences): String {
            // Default value must match the one in res/xml/settings_interface_customization.xml
            return prefs.getString(PreferencesKeys.KEY_NIGHT_ACCENT_COLOR, PreferencesDefaultValues.DEFAULT_NIGHT_ACCENT_COLOR)!!
        }

        /**
         * @return the dark mode of the applied theme.
         */
        @JvmStatic
        fun getDarkMode(prefs: SharedPreferences): String {
            // Default value must match the one in res/xml/settings_interface_customization.xml
            return prefs.getString(PreferencesKeys.KEY_DARK_MODE, PreferencesDefaultValues.DEFAULT_DARK_MODE)!!
        }

        /**
         * @return the font applied to the app.
         */
        @JvmStatic
        fun getGeneralFont(prefs: SharedPreferences): String? {
            return prefs.getString(PreferencesKeys.KEY_GENERAL_FONT, null)
        }

        /**
         * @return {@code true} if the background should be displayed in a view. {@code false} otherwise.
         */
        @JvmStatic
        fun isCardBackgroundDisplayed(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_interface_customization.xml
            return prefs.getBoolean(PreferencesKeys.KEY_CARD_BACKGROUND, PreferencesDefaultValues.DEFAULT_CARD_BACKGROUND)
        }

        /**
         * @return {@code true} if the border should be displayed in a view. {@code false} otherwise.
         */
        @JvmStatic
        fun isCardBorderDisplayed(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_interface_customization.xml
            return prefs.getBoolean(PreferencesKeys.KEY_CARD_BORDER, PreferencesDefaultValues.DEFAULT_CARD_BORDER)
        }

        /**
         * @return the custom language code.
         */
        @JvmStatic
        fun getLanguageCode(prefs: SharedPreferences): String {
            // Default value must match the one in res/xml/settings_interface_customization.xml
            return prefs.getString(PreferencesKeys.KEY_LANGUAGE_CODE, PreferencesDefaultValues.DEFAULT_SYSTEM_LANGUAGE_CODE)!!
        }

        /**
         * @return the set of currently visible tabs.
         */
        @JvmStatic
        fun getVisibleTabs(prefs: SharedPreferences): Set<String> {
            // Default value must match the one in res/xml/settings_interface_customization.xml
            return prefs.getStringSet(PreferencesKeys.KEY_VISIBLE_TABS, HashSet(PreferencesDefaultValues.DEFAULT_VISIBLE_TABS))!!
        }

        /**
         * @return {@code true} if the Alarm tab is visible in the bottom navigation menu. {@code false} otherwise.
         */
        @JvmStatic
        fun isAlarmTabVisible(prefs: SharedPreferences): Boolean {
            return getVisibleTabs(prefs).contains(PreferencesDefaultValues.VISIBLE_TAB_ALARM)
        }

        /**
         * @return {@code true} if the Clock tab is visible in the bottom navigation menu. {@code false} otherwise.
         */
        @JvmStatic
        fun isClockTabVisible(prefs: SharedPreferences): Boolean {
            return getVisibleTabs(prefs).contains(PreferencesDefaultValues.VISIBLE_TAB_CLOCK)
        }

        /**
         * @return {@code true} if the Timer tab is visible in the bottom navigation menu. {@code false} otherwise.
         */
        @JvmStatic
        fun isTimerTabVisible(prefs: SharedPreferences): Boolean {
            return getVisibleTabs(prefs).contains(PreferencesDefaultValues.VISIBLE_TAB_TIMER)
        }

        /**
         * @return {@code true} if the Stopwatch tab is visible in the bottom navigation menu. {@code false} otherwise.
         */
        @JvmStatic
        fun isStopwatchTabVisible(prefs: SharedPreferences): Boolean {
            return getVisibleTabs(prefs).contains(PreferencesDefaultValues.VISIBLE_TAB_STOPWATCH)
        }

        /**
         * @return the tab to be displayed once the application has launched.
         */
        @JvmStatic
        fun getTabToDisplay(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_interface_customization.xml
            val tabToDisplay = prefs.getString(PreferencesKeys.KEY_TAB_TO_DISPLAY, PreferencesDefaultValues.DEFAULT_TAB_TO_DISPLAY)
            return Integer.parseInt(tabToDisplay)
        }

        /**
         * @return {@code true} if the vibrations are enabled for the buttons. {@code false} otherwise.
         */
        @JvmStatic
        fun isVibrationsEnabled(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_interface_customization.xml
            return prefs.getBoolean(PreferencesKeys.KEY_VIBRATIONS, PreferencesDefaultValues.DEFAULT_VIBRATIONS)
        }

        /**
         * @return {@code true} if the toolbar title is displayed. {@code false} otherwise.
         */
        @JvmStatic
        fun isToolbarTitleDisplayed(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_interface_customization.xml
            return prefs.getBoolean(PreferencesKeys.KEY_TOOLBAR_TITLE, PreferencesDefaultValues.DEFAULT_TOOLBAR_TITLE)
        }

        /**
         * @return the size of the central FAB.
         */
        @JvmStatic
        fun getCentralFabSize(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_interface_customization.xml
            return prefs.getInt(PreferencesKeys.KEY_CENTRAL_FAB_SIZE, PreferencesDefaultValues.DEFAULT_CENTRAL_FAB_SIZE)
        }

        /**
         * @return the size of the side FAB.
         */
        @JvmStatic
        fun getSideFabSize(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_interface_customization.xml
            return prefs.getInt(PreferencesKeys.KEY_SIDE_FAB_SIZE, PreferencesDefaultValues.DEFAULT_SIDE_FAB_SIZE)
        }

        /**
         * @return the tab title visibility.
         */
        @JvmStatic
        fun getTabTitleVisibility(prefs: SharedPreferences): String {
            // Default value must match the one in res/xml/settings_interface_customization.xml
            return prefs.getString(PreferencesKeys.KEY_TAB_TITLE_VISIBILITY, PreferencesDefaultValues.DEFAULT_TAB_TITLE_VISIBILITY)!!
        }

        /**
         * @return {@code true} if the tab indicator is displayed in the bottom navigation menu.
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isTabIndicatorDisplayed(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_interface_customization.xml
            return prefs.getBoolean(PreferencesKeys.KEY_TAB_INDICATOR, PreferencesDefaultValues.DEFAULT_TAB_INDICATOR)
        }

        /**
         * @return the animation when switching tabs.
         */
        @JvmStatic
        fun getTabAnimation(prefs: SharedPreferences): String {
            // Default value must match the one in res/xml/settings_interface_customization.xml
            return prefs.getString(PreferencesKeys.KEY_TAB_ANIMATION, PreferencesDefaultValues.DEFAULT_TAB_ANIMATION)!!
        }

        /**
         * @return {@code true} if the fade transitions are enabled. {@code false} otherwise.
         */
        @JvmStatic
        fun isFadeTransitionsEnabled(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_interface_customization.xml
            return prefs.getBoolean(PreferencesKeys.KEY_FADE_TRANSITIONS, PreferencesDefaultValues.DEFAULT_FADE_TRANSITIONS)
        }

        /**
         * @return {@code true} if the screen should remain on. {@code false} otherwise.
         */
        @JvmStatic
        fun shouldScreenRemainOn(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_interface_customization.xml
            return prefs.getBoolean(PreferencesKeys.KEY_KEEP_SCREEN_ON, PreferencesDefaultValues.DEFAULT_KEEP_SCREEN_ON)
        }

        /**
         * @return {@code true} if the seconds are displayed on the analog or digital clock.
         * {@code false} otherwise.
         */
        @JvmStatic
        fun areClockSecondsDisplayed(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_clock.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DISPLAY_CLOCK_SECONDS, PreferencesDefaultValues.DEFAULT_DISPLAY_CLOCK_SECONDS)
        }

        /**
         * @return a value indicating whether analog or digital clocks are displayed on the screensaver.
         */
        @JvmStatic
        fun getScreensaverClockStyle(prefs: SharedPreferences): ClockStyle {
            // Default value must match the one in res/xml/settings_screensaver.xml
            return getClockStyle(prefs, PreferencesKeys.KEY_SCREENSAVER_CLOCK_STYLE)
        }

        /**
         * @return the clock dial applied for the screensaver.
         */
        @JvmStatic
        fun getScreensaverClockDial(prefs: SharedPreferences): String {
            // Default value must match the one in res/xml/settings_screensaver.xml
            return prefs.getString(PreferencesKeys.KEY_SCREENSAVER_CLOCK_DIAL, PreferencesDefaultValues.DEFAULT_CLOCK_DIAL)!!
        }

        /**
         * @return the material clock dial applied for the screensaver.
         */
        @JvmStatic
        fun getScreensaverClockDialMaterial(prefs: SharedPreferences): String {
            // Default value must match the one in res/xml/settings_screensaver.xml
            return prefs.getString(PreferencesKeys.KEY_SCREENSAVER_CLOCK_DIAL_MATERIAL, PreferencesDefaultValues.DEFAULT_CLOCK_DIAL_MATERIAL)!!
        }

        /**
         * @return the font applied to the digital clock in the screensaver.
         */
        @JvmStatic
        fun getScreensaverDigitalClockFont(prefs: SharedPreferences): String? {
            // Default value must match the one in res/xml/settings_screensaver.xml
            return prefs.getString(PreferencesKeys.KEY_SCREENSAVER_DIGITAL_CLOCK_FONT, null)
        }

        /**
         * @return the clock second hand applied for the screensaver.
         */
        @JvmStatic
        fun getScreensaverClockSecondHand(prefs: SharedPreferences): String {
            // Default value must match the one in res/xml/settings_screensaver.xml
            return prefs.getString(PreferencesKeys.KEY_SCREENSAVER_CLOCK_SECOND_HAND, PreferencesDefaultValues.DEFAULT_CLOCK_SECOND_HAND)!!
        }

        /**
         * @return {@code true} if the next alarm is displayed in the screensaver; {@code false} otherwise.
         */
        @JvmStatic
        fun isScreensaverNextAlarmDisplayed(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_screensaver.xml
            return prefs.getBoolean(PreferencesKeys.KEY_SCREENSAVER_DISPLAY_NEXT_ALARM, PreferencesDefaultValues.DEFAULT_DISPLAY_NEXT_ALARM)
        }

        /**
         * @return {@code true} if the screensaver battery level is displayed.
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isScreensaverBatteryDisplayed(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_screensaver.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DISPLAY_SCREENSAVER_BATTERY, PreferencesDefaultValues.DEFAULT_DISPLAY_SCREENSAVER_BATTERY)
        }

        /**
         * @return {@code true} if dynamic colors are applied to analog or digital clock.
         * {@code false} otherwise.
         */
        @JvmStatic
        fun areScreensaverClockDynamicColors(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_screensaver.xml
            return prefs.getBoolean(PreferencesKeys.KEY_SCREENSAVER_CLOCK_DYNAMIC_COLORS, PreferencesDefaultValues.DEFAULT_SCREENSAVER_CLOCK_DYNAMIC_COLORS)
        }

        /**
         * @return a value indicating the screensaver clock color.
         */
        @JvmStatic
        fun getScreensaverClockColorPicker(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_screensaver.xml
            return prefs.getInt(PreferencesKeys.KEY_SCREENSAVER_CLOCK_COLOR_PICKER, PreferencesDefaultValues.DEFAULT_SCREENSAVER_CUSTOM_COLOR)
        }

        /**
         * @return a value indicating the screensaver battery level color.
         */
        @JvmStatic
        fun getScreensaverBatteryColorPicker(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_screensaver.xml
            return prefs.getInt(PreferencesKeys.KEY_SCREENSAVER_BATTERY_COLOR_PICKER, PreferencesDefaultValues.DEFAULT_SCREENSAVER_CUSTOM_COLOR)
        }

        /**
         * @return a value indicating the screensaver date color.
         */
        @JvmStatic
        fun getScreensaverDateColorPicker(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_screensaver.xml
            return prefs.getInt(PreferencesKeys.KEY_SCREENSAVER_DATE_COLOR_PICKER, PreferencesDefaultValues.DEFAULT_SCREENSAVER_CUSTOM_COLOR)
        }

        /**
         * @return a value indicating the screensaver next alarm color.
         */
        @JvmStatic
        fun getScreensaverNextAlarmColorPicker(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_screensaver.xml
            return prefs.getInt(PreferencesKeys.KEY_SCREENSAVER_NEXT_ALARM_COLOR_PICKER, PreferencesDefaultValues.DEFAULT_SCREENSAVER_CUSTOM_COLOR)
        }

        /**
         * @return {@code int} the screensaver brightness level at night
         */
        @JvmStatic
        fun getScreensaverBrightness(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_screensaver.xml
            return prefs.getInt(PreferencesKeys.KEY_SCREENSAVER_BRIGHTNESS, PreferencesDefaultValues.DEFAULT_SCREENSAVER_BRIGHTNESS)
        }

        /**
         * @return the analog clock size applied to the screensaver.
         */
        @JvmStatic
        fun getScreensaverAnalogClockSize(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_screensaver.xml
            return prefs.getInt(PreferencesKeys.KEY_SCREENSAVER_ANALOG_CLOCK_SIZE, PreferencesDefaultValues.DEFAULT_ANALOG_CLOCK_SIZE)
        }

        /**
         * @return {@code true} if the seconds are displayed on the analog or digital clock in the screensaver.
         * {@code false} otherwise.
         */
        @JvmStatic
        fun areScreensaverClockSecondsDisplayed(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_screensaver.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DISPLAY_SCREENSAVER_CLOCK_SECONDS, PreferencesDefaultValues.DEFAULT_DISPLAY_SCREENSAVER_CLOCK_SECONDS)
        }

        /**
         * @return the font size applied to the alarm digital clock.
         */
        @JvmStatic
        fun getScreensaverDigitalClockFontSize(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_screensaver.xml
            return prefs.getInt(PreferencesKeys.KEY_SCREENSAVER_DIGITAL_CLOCK_FONT_SIZE, PreferencesDefaultValues.DEFAULT_DIGITAL_CLOCK_FONT_SIZE)
        }

        /**
         * @return {@code true} if the text is displayed in uppercase in the screensaver;
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isScreensaverTextUppercaseDisplayed(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_screensaver.xml
            return prefs.getBoolean(PreferencesKeys.KEY_SCREENSAVER_DISPLAY_TEXT_UPPERCASE, PreferencesDefaultValues.DEFAULT_SCREENSAVER_TEXT_UPPERCASE_DISPLAYED)
        }

        /**
         * @return {@code true} if the screensaver should show the clock in bold. {@code false} otherwise.
         */
        @JvmStatic
        fun isScreensaverDigitalClockInBold(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_screensaver.xml
            return prefs.getBoolean(PreferencesKeys.KEY_SCREENSAVER_DIGITAL_CLOCK_IN_BOLD, PreferencesDefaultValues.DEFAULT_SCREENSAVER_FORMATTING)
        }

        /**
         * @return {@code true} if the screensaver should show the clock in italic. {@code false} otherwise.
         */
        @JvmStatic
        fun isScreensaverDigitalClockInItalic(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_screensaver.xml
            return prefs.getBoolean(PreferencesKeys.KEY_SCREENSAVER_DIGITAL_CLOCK_IN_ITALIC, PreferencesDefaultValues.DEFAULT_SCREENSAVER_FORMATTING)
        }

        /**
         * @return {@code true} if the screensaver should show the battery level in bold.
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isScreensaverBatteryInBold(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_screensaver.xml
            return prefs.getBoolean(PreferencesKeys.KEY_SCREENSAVER_BATTERY_IN_BOLD, PreferencesDefaultValues.DEFAULT_SCREENSAVER_FORMATTING)
        }

        /**
         * @return {@code true} if the screensaver should show the battery level in italic.
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isScreensaverBatteryInItalic(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_screensaver.xml
            return prefs.getBoolean(PreferencesKeys.KEY_SCREENSAVER_BATTERY_IN_ITALIC, PreferencesDefaultValues.DEFAULT_SCREENSAVER_FORMATTING)
        }

        /**
         * @return {@code true} if the screensaver should show the date in bold. {@code false} otherwise.
         */
        @JvmStatic
        fun isScreensaverDateInBold(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_screensaver.xml
            return prefs.getBoolean(PreferencesKeys.KEY_SCREENSAVER_DATE_IN_BOLD, PreferencesDefaultValues.DEFAULT_SCREENSAVER_FORMATTING)
        }

        /**
         * @return {@code true} if the screensaver should show the date in italics. {@code false} otherwise.
         */
        @JvmStatic
        fun isScreensaverDateInItalic(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_screensaver.xml
            return prefs.getBoolean(PreferencesKeys.KEY_SCREENSAVER_DATE_IN_ITALIC, PreferencesDefaultValues.DEFAULT_SCREENSAVER_FORMATTING)
        }

        /**
         * @return {@code true} if the screensaver should show the next alarm in bold. {@code false} otherwise.
         */
        @JvmStatic
        fun isScreensaverNextAlarmInBold(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_screensaver.xml
            return prefs.getBoolean(PreferencesKeys.KEY_SCREENSAVER_NEXT_ALARM_IN_BOLD, PreferencesDefaultValues.DEFAULT_SCREENSAVER_FORMATTING)
        }

        /**
         * @return {@code true} if the screensaver should show the next alarm in italic. {@code false} otherwise.
         */
        @JvmStatic
        fun isScreensaverNextAlarmInItalic(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_screensaver.xml
            return prefs.getBoolean(PreferencesKeys.KEY_SCREENSAVER_NEXT_ALARM_IN_ITALIC, PreferencesDefaultValues.DEFAULT_SCREENSAVER_FORMATTING)
        }

        /**
         * @return {@code true} if the screensaver screen should remain on. {@code false} otherwise.
         */
        @JvmStatic
        fun shouldScreensaverScreenRemainOn(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_screensaver.xml
            return prefs.getBoolean(PreferencesKeys.KEY_SCREENSAVER_KEEP_SCREEN_ON, PreferencesDefaultValues.DEFAULT_SCREENSAVER_KEEP_SCREEN_ON)
        }

        /**
         * @return the URI of the image to be displayed in the screensaver.
         */
        @JvmStatic
        fun getScreensaverBackgroundImage(prefs: SharedPreferences): String? {
            return prefs.getString(PreferencesKeys.KEY_SCREENSAVER_BACKGROUND_IMAGE, null)
        }

        /**
         * @return the blur intensity applied to the screensaver image.
         */
        @JvmStatic
        fun getScreensaverBlurIntensity(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getInt(PreferencesKeys.KEY_SCREENSAVER_BLUR_INTENSITY, PreferencesDefaultValues.DEFAULT_BLUR_INTENSITY)
        }

        /**
         * @return the uri of the selected ringtone or the {@code defaultUri} if no explicit selection
         * has yet been made.
         */
        @JvmStatic
        fun getTimerRingtoneUri(prefs: SharedPreferences, defaultUri: Uri?): Uri {
            val uriString = prefs.getString(PreferencesKeys.KEY_TIMER_RINGTONE, null)
            return if (uriString == null) defaultUri!! else Uri.parse(uriString)
        }

        /**
         * @return the duration for which a timer can ring before expiring and being reset.
         */
        @JvmStatic
        fun getTimerAutoSilenceDuration(prefs: SharedPreferences): Int {
            return prefs.getInt(PreferencesKeys.KEY_TIMER_AUTO_SILENCE_DURATION, PreferencesDefaultValues.DEFAULT_TIMER_AUTO_SILENCE_DURATION)
        }

        /**
         * @return {@code true} if the timer vibrations are enabled. {@code false} otherwise.
         */
        @JvmStatic
        fun isTimerVibrate(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_timer.xml
            return prefs.getBoolean(PreferencesKeys.KEY_TIMER_VIBRATE, PreferencesDefaultValues.DEFAULT_TIMER_VIBRATE)
        }

        /**
         * @return the vibration pattern applied to timers.
         */
        @JvmStatic
        fun getTimerVibrationPattern(prefs: SharedPreferences): String {
            return prefs.getString(PreferencesKeys.KEY_TIMER_VIBRATION_PATTERN, PreferencesDefaultValues.DEFAULT_VIBRATION_PATTERN)!!
        }

        /**
         * @return {@code true} if the ringtone title should be displayed on the lock screen
         * when the timer is expired. {@code false} otherwise.
         */
        @JvmStatic
        fun isTimerRingtoneTitleDisplayed(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_timer.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DISPLAY_TIMER_RINGTONE_TITLE, PreferencesDefaultValues.DEFAULT_DISPLAY_RINGTONE_TITLE)
        }

        /**
         * @return a value indicating the timer ringtone title color.
         */
        @JvmStatic
        fun getTimerRingtoneTitleColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_timer.xml
            return prefs.getInt(PreferencesKeys.KEY_TIMER_RINGTONE_TITLE_COLOR, PreferencesDefaultValues.DEFAULT_TIMER_RINGTONE_TITLE_COLOR)
        }

        /**
         * @return {@code true} if a shadow is displayed on the texts of the expired timer.
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isTimerTextShadowDisplayed(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_timer.xml
            return prefs.getBoolean(PreferencesKeys.KEY_TIMER_DISPLAY_TEXT_SHADOW, PreferencesDefaultValues.DEFAULT_DISPLAY_TEXT_SHADOW)
        }

        /**
         * @return a value indicating the shadow color displayed on the expired timer texts.
         */
        @JvmStatic
        fun getTimerShadowColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_timer_display.xml
            return prefs.getInt(PreferencesKeys.KEY_TIMER_SHADOW_COLOR, PreferencesDefaultValues.DEFAULT_TIMER_SHADOW_COLOR)
        }

        /**
         * @return a value indicating the shadow offset for the expired timer texts.
         */
        @JvmStatic
        fun getTimerShadowOffset(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_timer_display.xml
            return prefs.getInt(PreferencesKeys.KEY_TIMER_SHADOW_OFFSET, PreferencesDefaultValues.DEFAULT_SHADOW_OFFSET)
        }

        /**
         * @return the URI of the image to be displayed on the lock screen when the timer is expired.
         */
        @JvmStatic
        fun getTimerBackgroundImage(prefs: SharedPreferences): String? {
            return prefs.getString(PreferencesKeys.KEY_TIMER_BACKGROUND_IMAGE, null)
        }

        /**
         * @return the blur intensity applied to the image when the timer is expired.
         */
        @JvmStatic
        fun getTimerBlurIntensity(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_timer_display.xml
            return prefs.getInt(PreferencesKeys.KEY_TIMER_BLUR_INTENSITY, PreferencesDefaultValues.DEFAULT_BLUR_INTENSITY)
        }

        /**
         * @return {@code true} if the expired timer is reset with the volume buttons. {@code false} otherwise.
         */
        @JvmStatic
        fun isExpiredTimerResetWithVolumeButtons(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_timer.xml
            return prefs.getBoolean(PreferencesKeys.KEY_TIMER_VOLUME_BUTTONS_ACTION, PreferencesDefaultValues.DEFAULT_TIMER_VOLUME_BUTTONS_ACTION)
        }

        /**
         * @return {@code true} if the expired timer is reset with the power button. {@code false} otherwise.
         */
        @JvmStatic
        fun isExpiredTimerResetWithPowerButton(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_timer.xml
            return prefs.getBoolean(PreferencesKeys.KEY_TIMER_POWER_BUTTON_ACTION, PreferencesDefaultValues.DEFAULT_TIMER_POWER_BUTTON_ACTION)
        }

        /**
         * @return {@code true} if the expired timer is reset with the headphones Play/Pause button. {@code false} otherwise.
         */
        @JvmStatic
        fun isExpiredTimerResetWithHeadphonesButton(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_timer.xml
            return prefs.getBoolean(PreferencesKeys.KEY_TIMER_HEADPHONES_BUTTON_ACTION, PreferencesDefaultValues.DEFAULT_TIMER_HEADPHONES_BUTTON_ACTION)
        }

        /**
         * @return {@code true} if the flip action for timers is enabled. {@code false} otherwise.
         */
        @JvmStatic
        fun isFlipActionForTimersEnabled(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_timer.xml
            return prefs.getBoolean(PreferencesKeys.KEY_TIMER_FLIP_ACTION, PreferencesDefaultValues.DEFAULT_TIMER_FLIP_ACTION)
        }

        /**
         * @return {@code true} if the shake action for timers is enabled. {@code false} otherwise.
         */
        @JvmStatic
        fun isShakeActionForTimersEnabled(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_timer.xml
            return prefs.getBoolean(PreferencesKeys.KEY_TIMER_SHAKE_ACTION, PreferencesDefaultValues.DEFAULT_TIMER_SHAKE_ACTION)
        }

        /**
         * @return the shake intensity value for timers.
         */
        @JvmStatic
        fun getTimerShakeIntensity(pref: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_timer.xml
            return pref.getInt(PreferencesKeys.KEY_TIMER_SHAKE_INTENSITY, PreferencesDefaultValues.DEFAULT_TIMER_SHAKE_INTENSITY)
        }

        /**
         * @return the set of the timer features to be displayed in the timer editing panel.
         */
        @JvmStatic
        fun getTimerFeaturesToDisplay(prefs: SharedPreferences): Set<String> {
            // Default value must match the one in res/xml/settings_alarm.xml
            return prefs.getStringSet(PreferencesKeys.KEY_TIMER_FEATURES_TO_DISPLAY, HashSet(PreferencesDefaultValues.DEFAULT_TIMER_FEATURES_TO_DISPLAY))!!
        }

        /**
         * @return {@code true} if the "Single timer mode" is enabled. {@code false} otherwise.
         */
        @JvmStatic
        fun isSingleTimerModeEnabled(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_timer_display.xml
            return prefs.getBoolean(PreferencesKeys.KEY_SINGLE_TIMER_MODE, PreferencesDefaultValues.DEFAULT_SINGLE_TIMER_MODE)
        }

        /**
         * @return the timer sorting manually, in ascending order of duration, in descending order of duration or by name
         */
        @JvmStatic
        fun getTimerSortingPreference(prefs: SharedPreferences): String {
            // Default value must match the one in res/xml/settings_timer.xml
            return prefs.getString(PreferencesKeys.KEY_SORT_TIMER, PreferencesDefaultValues.DEFAULT_SORT_TIMER_MANUALLY)!!
        }

        /**
         * @return the default duration in seconds to add to timer when the "Add Time" button is clicked.
         */
        @JvmStatic
        fun getDefaultTimeToAddToTimer(prefs: SharedPreferences): Int {
            return prefs.getInt(PreferencesKeys.KEY_TIMER_ADD_TIME_BUTTON_VALUE, PreferencesDefaultValues.DEFAULT_TIMER_TIME_BUTTON_VALUE)
        }

        /**
         * @return the default duration in seconds to subtract from timer when the "Remove Time" button is clicked.
         */
        @JvmStatic
        fun getDefaultTimeToRemoveToTimer(prefs: SharedPreferences): Int {
            return prefs.getInt(PreferencesKeys.KEY_TIMER_REMOVE_TIME_BUTTON_VALUE, PreferencesDefaultValues.DEFAULT_TIMER_TIME_BUTTON_VALUE)
        }

        /**
         * @return {@code true} if the back flash should turn on when the timer is expired. {@code false} otherwise.
         */
        @JvmStatic
        fun shouldTurnOnBackFlashForExpiredTimer(pref: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_timer.xml
            return pref.getBoolean(PreferencesKeys.KEY_TURN_ON_BACK_FLASH_FOR_EXPIRED_TIMER, PreferencesDefaultValues.DEFAULT_TURN_ON_BACK_FLASH_FOR_EXPIRED_TIMER)
        }

        /**
         * @return {@code true} if the buttons should be locked when the proximity sensor is covered in the expired timer view.
         * {@code false} otherwise.
         */
        @JvmStatic
        fun shouldLockTimerButtonsWithProximitySensor(pref: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_timer.xml
            return pref.getBoolean(PreferencesKeys.KEY_ENABLE_TIMER_PROXIMITY_SENSOR, PreferencesDefaultValues.DEFAULT_PROXIMITY_SENSOR)
        }

        /**
         * @return {@code true} if live update notifications are enabled for timers. {@code false} otherwise.
         */
        @JvmStatic
        fun areTimerLiveUpdateNotificationsEnabled(pref: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_timer.xml
            return pref.getBoolean(PreferencesKeys.KEY_TIMER_LIVE_UPDATE_NOTIFICATIONS, PreferencesDefaultValues.DEFAULT_LIVE_UPDATE_NOTIFICATIONS)
        }

        /**
         * @return the timer creation view style.
         */
        @JvmStatic
        fun getTimerCreationViewStyle(prefs: SharedPreferences): String {
            // Default value must match the one in res/xml/settings_timer.xml
            return prefs.getString(PreferencesKeys.KEY_TIMER_CREATION_VIEW_STYLE, PreferencesDefaultValues.DEFAULT_TIMER_CREATION_VIEW_STYLE)!!
        }

        /**
         * @return the font applied to the timer duration.
         */
        @JvmStatic
        fun getTimerDurationFont(prefs: SharedPreferences): String? {
            return prefs.getString(PreferencesKeys.KEY_TIMER_DURATION_FONT, null)
        }

        /**
         * @return {@code true} if active timers should remain compact. {@code false} otherwise.
         */
        @JvmStatic
        fun isCompactTimersDisplayed(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_timer_display.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DISPLAY_COMPACT_TIMERS, PreferencesDefaultValues.DEFAULT_DISPLAY_COMPACT_TIMERS)
        }

        /**
         * @return {@code true} if the "Delete" button is displayed on the timer card. {@code false} otherwise.
         */
        @JvmStatic
        fun isTimerDeleteButtonDisplayed(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_timer_display.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DISPLAY_TIMER_DELETE_BUTTON, PreferencesDefaultValues.DEFAULT_DISPLAY_TIMER_DELETE_BUTTON)
        }

        /**
         * @return {@code true} if the timer end time is displayed. {@code false} otherwise.
         */
        @JvmStatic
        fun isTimerEndTimeDisplayed(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_timer_display.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DISPLAY_TIMER_END_TIME, PreferencesDefaultValues.DEFAULT_DISPLAY_TIMER_END_TIME)
        }

        /**
         * @return {@code true} if the position of the timer buttons are inverted. {@code false} otherwise.
         */
        @JvmStatic
        fun areTimerButtonPositionsInverted(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_timer_display.xml
            return prefs.getBoolean(PreferencesKeys.KEY_INVERT_TIMER_BUTTON_POSITIONS, PreferencesDefaultValues.DEFAULT_INVERT_TIMER_BUTTON_POSITIONS)
        }

        /**
         * @return {@code true} if the timer background must be transparent. {@code false} otherwise.
         */
        @JvmStatic
        fun isTimerBackgroundTransparent(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_timer_display.xml
            return prefs.getBoolean(PreferencesKeys.KEY_TRANSPARENT_BACKGROUND_FOR_EXPIRED_TIMER, PreferencesDefaultValues.DEFAULT_TRANSPARENT_BACKGROUND_FOR_EXPIRED_TIMER)
        }

        /**
         * @return {@code true} if the vertical scrollbar is displayed in the timer list.
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isTimerStateIndicatorDisplayed(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_timer_display.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DISPLAY_TIMER_STATE_INDICATOR, PreferencesDefaultValues.DEFAULT_DISPLAY_TIMER_STATE_INDICATOR)
        }

        /**
         * @return a value indicating the running timer indicator color.
         */
        @JvmStatic
        fun getRunningTimerIndicatorColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_timer_display.xml
            return prefs.getInt(PreferencesKeys.KEY_RUNNING_TIMER_INDICATOR_COLOR, PreferencesDefaultValues.DEFAULT_RUNNING_TIMER_INDICATOR_COLOR)
        }

        /**
         * @return a value indicating the paused timer indicator color.
         */
        @JvmStatic
        fun getPausedTimerIndicatorColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_timer_display.xml
            return prefs.getInt(PreferencesKeys.KEY_PAUSED_TIMER_INDICATOR_COLOR, PreferencesDefaultValues.DEFAULT_PAUSED_TIMER_INDICATOR_COLOR)
        }

        /**
         * @return a value indicating the expired timer indicator color.
         */
        @JvmStatic
        fun getExpiredTimerIndicatorColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_timer_display.xml
            return prefs.getInt(PreferencesKeys.KEY_EXPIRED_TIMER_INDICATOR_COLOR, PreferencesDefaultValues.DEFAULT_EXPIRED_TIMER_INDICATOR_COLOR)
        }

        /**
         * @return a value indicating the missed timer indicator color.
         */
        @JvmStatic
        fun getMissedTimerIndicatorColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_timer_display.xml
            return prefs.getInt(PreferencesKeys.KEY_MISSED_TIMER_INDICATOR_COLOR, PreferencesDefaultValues.DEFAULT_MISSED_TIMER_INDICATOR_COLOR)
        }

        /**
         * @param uri the uri of the ringtone to play for all timers
         */
        @JvmStatic
        fun setTimerRingtoneUri(prefs: SharedPreferences, uri: Uri) {
            prefs.edit().putString(PreferencesKeys.KEY_TIMER_RINGTONE, uri.toString()).apply()
        }

        /**
         * @return the uri of the ringtone from the settings to play for all alarms
         */
        @JvmStatic
        fun getAlarmRingtoneUriFromSettings(prefs: SharedPreferences, defaultUri: Uri?): Uri {
            val uriString = prefs.getString(PreferencesKeys.KEY_DEFAULT_ALARM_RINGTONE, null)
            return if (uriString == null) defaultUri!! else Uri.parse(uriString)
        }

        /**
         * @param uri the uri of the ringtone from the settings to play for all alarms
         */
        @JvmStatic
        fun setAlarmRingtoneUriFromSettings(prefs: SharedPreferences, uri: Uri) {
            prefs.edit().putString(PreferencesKeys.KEY_DEFAULT_ALARM_RINGTONE, uri.toString()).apply()
        }

        /**
         * @return the duration, in seconds, of the crescendo to apply to alarm ringtone playback;
         * {@code 0} implies no crescendo should be applied.
         */
        @JvmStatic
        fun getAlarmVolumeCrescendoDuration(prefs: SharedPreferences): Int {
            return prefs.getInt(PreferencesKeys.KEY_ALARM_VOLUME_CRESCENDO_DURATION, PreferencesDefaultValues.DEFAULT_VOLUME_CRESCENDO_DURATION)
        }

        /**
         * @return {@code true} if advanced audio playback is enabled for the ringtone.
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isAdvancedAudioPlaybackEnabled(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_alarm.xml
            return prefs.getBoolean(PreferencesKeys.KEY_ADVANCED_AUDIO_PLAYBACK, PreferencesDefaultValues.DEFAULT_ADVANCED_AUDIO_PLAYBACK)
        }

        /**
         * @return {@code true} if the ringtone should be automatically routed to external audio devices
         * (Bluetooth A2DP/SCO or wired headphones/headset). {@code false} otherwise.
         */
        @JvmStatic
        fun isAutoRoutingToExternalAudioDevice(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_alarm.xml
            return isAdvancedAudioPlaybackEnabled(prefs)
                && prefs.getBoolean(PreferencesKeys.KEY_AUTO_ROUTING_TO_EXTERNAL_AUDIO_DEVICE, PreferencesDefaultValues.DEFAULT_AUTO_ROUTING_TO_EXTERNAL_AUDIO_DEVICE)
        }

        /**
         * @return {@code true} if a custom media volume should be applied instead of the
         * system media volume. {@code false} otherwise.
         */
        @JvmStatic
        fun shouldUseCustomMediaVolume(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_alarm.xml
            return isAutoRoutingToExternalAudioDevice(prefs)
                && !prefs.getBoolean(PreferencesKeys.KEY_SYSTEM_MEDIA_VOLUME, PreferencesDefaultValues.DEFAULT_SYSTEM_MEDIA_VOLUME)
        }

        /**
         * @return the volume applied to the ringtone when an external audio device is connected.
         */
        @JvmStatic
        fun getExternalAudioDeviceVolumeValue(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_alarm.xml
            return prefs.getInt(PreferencesKeys.KEY_EXTERNAL_AUDIO_DEVICE_VOLUME, PreferencesDefaultValues.DEFAULT_EXTERNAL_AUDIO_DEVICE_VOLUME)
        }

        /**
         * @return the duration, in seconds, of the crescendo to apply to timer ringtone playback;
         * {@code 0} implies no crescendo should be applied.
         */
        @JvmStatic
        fun getTimerVolumeCrescendoDuration(prefs: SharedPreferences): Int {
            return prefs.getInt(PreferencesKeys.KEY_TIMER_VOLUME_CRESCENDO_DURATION, PreferencesDefaultValues.DEFAULT_VOLUME_CRESCENDO_DURATION)
        }

        /**
         * @return {@code true} if swipe action is enabled to dismiss or snooze alarms. {@code false} otherwise.
         */
        @JvmStatic
        fun isSwipeActionEnabled(pref: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return pref.getBoolean(PreferencesKeys.KEY_SWIPE_ACTION, PreferencesDefaultValues.DEFAULT_SWIPE_ACTION)
        }

        /**
         * @return the slide zone height on the triggered alarm view.
         */
        @JvmStatic
        fun getSlideZoneHeight(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getInt(PreferencesKeys.KEY_SLIDE_ZONE_HEIGHT, PreferencesDefaultValues.DEFAULT_SLIDE_ZONE_HEIGHT)
        }

        /**
         * @return the math hardness level applied to alarms.
         */
        @JvmStatic
        fun getAlarmMathHardnessLevel(prefs: SharedPreferences): String {
            return prefs.getString(PreferencesKeys.KEY_ALARM_MATH_HARDNESS_LEVEL, PreferencesDefaultValues.DEFAULT_MATH_HARDNESS_LEVEL)!!
        }

        /**
         * @return the alarm sorting by time, by time of next alarm and by name.
         */
        @JvmStatic
        fun getAlarmSorting(prefs: SharedPreferences): String {
            // Default value must match the one in res/xml/settings_timer.xml
            return prefs.getString(PreferencesKeys.KEY_SORT_ALARM, PreferencesDefaultValues.DEFAULT_SORT_BY_ALARM_TIME)!!
        }

        /**
         * @return {@code true} if the enabled alarms are displayed first; {@code false} otherwise.
         */
        @JvmStatic
        fun areEnabledAlarmsDisplayedFirst(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_alarm.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DISPLAY_ENABLED_ALARMS_FIRST, PreferencesDefaultValues.DEFAULT_DISPLAY_ENABLED_ALARMS_FIRST)
        }

        /**
         * @return {@code true} if the locked alarms are displayed first; {@code false} otherwise.
         */
        @JvmStatic
        fun areLockedAlarmsDisplayedFirst(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_alarm.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DISPLAY_LOCKED_ALARMS_FIRST, PreferencesDefaultValues.DEFAULT_DISPLAY_LOCKED_ALARMS_FIRST)
        }

        /**
         * @return {@code true} if alarms are sorted by category; {@code false} otherwise.
         */
        @JvmStatic
        fun areAlarmsSortedByCategory(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_alarm.xml
            return prefs.getBoolean(PreferencesKeys.KEY_ENABLE_ALARM_SORTING_BY_CATEGORY, PreferencesDefaultValues.DEFAULT_ENABLE_ALARM_SORTING_BY_CATEGORY)
        }

        /**
         * @return the ID of the category tab that should be selected by default upon opening the app.
         */
        @JvmStatic
        fun getDefaultAlarmCategory(prefs: SharedPreferences): Long {
            // Default value must match the one in res/xml/settings_alarm.xml
            val defaultCategoryIdStr = Alarm.DEFAULT_CATEGORY_ID.toString()
            val categoryIdString = prefs.getString(PreferencesKeys.KEY_DEFAULT_ALARM_CATEGORY, defaultCategoryIdStr)
            return categoryIdString!!.toLong()
        }

        /**
         * @return {@code true} if the app should automatically switch to a newly created category tab; {@code false} otherwise.
         */
        @JvmStatic
        fun shouldSwitchToNewCategory(prefs: SharedPreferences): Boolean {
            return prefs.getBoolean(PreferencesKeys.KEY_SWITCH_TO_NEW_CATEGORY, PreferencesDefaultValues.DEFAULT_SWITCH_TO_NEW_CATEGORY)
        }

        /**
         * @return {@code true} if a badge is displayed when alarms are enabled; {@code false} otherwise.
         */
        @JvmStatic
        fun isEnabledAlarmBadgeDisplayed(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_alarm.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DISPLAY_ENABLED_ALARM_BADGE, PreferencesDefaultValues.DEFAULT_DISPLAY_ENABLED_ALARM_BADGE)
        }

        /**
         * @return {@code true} if alarms inside a category should be deleted when the category is deleted; {@code false} otherwise.
         */
        @JvmStatic
        fun areAlarmsDeletedWithCategory(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_alarm.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DELETE_ALARMS_WITH_CATEGORY, PreferencesDefaultValues.DEFAULT_DELETE_ALARMS_WITH_CATEGORY)
        }

        /**
         * @return {@code true} if floating action buttons to navigate between categories are displayed; {@code false} otherwise.
         */
        @JvmStatic
        fun areCategoryNavigationButtonsDisplayed(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_alarm.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DISPLAY_CATEGORY_NAVIGATION_BUTTONS, PreferencesDefaultValues.DEFAULT_DISPLAY_CATEGORY_NAVIGATION_BUTTONS)
        }

        /**
         * @return the set of the alarm features to be displayed in the alarm editing panel.
         */
        @JvmStatic
        fun getAlarmFeaturesToDisplay(prefs: SharedPreferences): Set<String> {
            // Default value must match the one in res/xml/settings_alarm.xml
            return prefs.getStringSet(PreferencesKeys.KEY_ALARM_FEATURES_TO_DISPLAY, HashSet(PreferencesDefaultValues.DEFAULT_ALARM_FEATURES_TO_DISPLAY))!!
        }

        /**
         * @return {@code true} if the long press on the alarm FAB is enabled; {@code false} otherwise.
         */
        @JvmStatic
        fun isAlarmFabLongPressEnabled(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_alarm.xml
            return prefs.getBoolean(PreferencesKeys.KEY_ENABLE_ALARM_FAB_LONG_PRESS, PreferencesDefaultValues.DEFAULT_ENABLE_ALARM_FAB_LONG_PRESS)
        }

        /**
         * @return the display order of the weekdays, which can start with {@link Calendar#SATURDAY},
         * {@link Calendar#SUNDAY} or {@link Calendar#MONDAY}
         */
        @JvmStatic
        fun getWeekdayOrder(prefs: SharedPreferences): Weekdays.Order {
            val value = prefs.getString(PreferencesKeys.KEY_WEEK_START, PreferencesDefaultValues.DEFAULT_WEEK_START)
            val firstCalendarDay = Integer.parseInt(value)
            return when (firstCalendarDay) {
                Calendar.SATURDAY -> Weekdays.Order.SAT_TO_FRI
                Calendar.SUNDAY -> Weekdays.Order.SUN_TO_SAT
                Calendar.MONDAY -> Weekdays.Order.MON_TO_SUN
                else -> throw IllegalArgumentException("Unknown weekday: $firstCalendarDay")
            }
        }

        /**
         * @return The first day of the week as a Calendar constant (e.g., Calendar.SUNDAY).
         */
        @JvmStatic
        fun getFirstDayOfWeek(prefs: SharedPreferences): Int {
            val weekStartPref = prefs.getString(PreferencesKeys.KEY_WEEK_START, PreferencesDefaultValues.DEFAULT_WEEK_START)
            return try {
                Integer.parseInt(weekStartPref)
            } catch (e: NumberFormatException) {
                Calendar.getInstance().getFirstDayOfWeek()
            }
        }

        /**
         * @return the behavior to execute when volume button is pressed while firing an alarm
         */
        @JvmStatic
        fun getAlarmVolumeButtonBehavior(prefs: SharedPreferences): VolumeButtonBehavior {
            // Default value must match the one in res/xml/settings_alarm.xml
            val value = prefs.getString(PreferencesKeys.KEY_VOLUME_BUTTONS, PreferencesDefaultValues.DEFAULT_VOLUME_BEHAVIOR)
            return when (value) {
                PreferencesDefaultValues.DEFAULT_VOLUME_BEHAVIOR -> VolumeButtonBehavior.NOTHING
                PreferencesDefaultValues.VOLUME_BEHAVIOR_CHANGE_VOLUME -> VolumeButtonBehavior.CHANGE_VOLUME
                PreferencesDefaultValues.VOLUME_BEHAVIOR_SNOOZE -> VolumeButtonBehavior.SNOOZE
                PreferencesDefaultValues.VOLUME_BEHAVIOR_DISMISS -> VolumeButtonBehavior.DISMISS
                PreferencesDefaultValues.VOLUME_BEHAVIOR_MUTE -> VolumeButtonBehavior.MUTE
                else -> throw IllegalArgumentException("Unknown volume button behavior: $value")
            }
        }

        /**
         * @return the behavior to execute when power button is pressed while firing an alarm
         */
        @JvmStatic
        fun getAlarmPowerButtonBehavior(prefs: SharedPreferences): PowerButtonBehavior {
            // Default value must match the one in res/xml/settings_alarm.xml
            val value = prefs.getString(PreferencesKeys.KEY_POWER_BUTTON, PreferencesDefaultValues.DEFAULT_POWER_BEHAVIOR)
            return when (value) {
                PreferencesDefaultValues.DEFAULT_POWER_BEHAVIOR -> PowerButtonBehavior.NOTHING
                PreferencesDefaultValues.POWER_BEHAVIOR_SNOOZE -> PowerButtonBehavior.SNOOZE
                PreferencesDefaultValues.POWER_BEHAVIOR_DISMISS -> PowerButtonBehavior.DISMISS
                PreferencesDefaultValues.POWER_BEHAVIOR_MUTE -> PowerButtonBehavior.MUTE
                else -> throw IllegalArgumentException("Unknown power button behavior: $value")
            }
        }

        /**
         * @return the behavior to execute when headphones button is pressed while firing an alarm
         */
        @JvmStatic
        fun getHeadphonesButtonBehavior(prefs: SharedPreferences): HeadphonesButtonBehavior {
            // Default value must match the one in res/xml/settings_alarm.xml
            val value = prefs.getString(PreferencesKeys.KEY_HEADPHONES_BUTTON, PreferencesDefaultValues.DEFAULT_HEADPHONES_BUTTON_BEHAVIOR)
            return when (value) {
                PreferencesDefaultValues.DEFAULT_HEADPHONES_BUTTON_BEHAVIOR -> HeadphonesButtonBehavior.NOTHING
                PreferencesDefaultValues.HEADPHONES_BUTTON_BEHAVIOR_SNOOZE -> HeadphonesButtonBehavior.SNOOZE
                PreferencesDefaultValues.HEADPHONES_BUTTON_BEHAVIOR_DISMISS -> HeadphonesButtonBehavior.DISMISS
                PreferencesDefaultValues.HEADPHONES_BUTTON_BEHAVIOR_MUTE -> HeadphonesButtonBehavior.MUTE
                else -> throw IllegalArgumentException("Unknown media button behavior: $value")
            }
        }

        /**
         * @return the number of minutes an alarm may ring before it has timed out
         */
        @JvmStatic
        fun getAlarmTimeout(prefs: SharedPreferences): Int {
            return prefs.getInt(PreferencesKeys.KEY_AUTO_SILENCE_DURATION, PreferencesDefaultValues.DEFAULT_AUTO_SILENCE_DURATION)
        }

        /**
         * @return the number of minutes an alarm will remain snoozed before it rings again
         */
        @JvmStatic
        fun getSnoozeLength(prefs: SharedPreferences): Int {
            return prefs.getInt(PreferencesKeys.KEY_ALARM_SNOOZE_DURATION, PreferencesDefaultValues.DEFAULT_ALARM_SNOOZE_DURATION)
        }

        /**
         * @return the number of times an alarm can ring before being missed.
         */
        @JvmStatic
        fun getMissedAlarmRepeatLimit(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_alarm.xml
            val string = prefs.getString(PreferencesKeys.KEY_REPEAT_MISSED_ALARM, PreferencesDefaultValues.DEFAULT_MISSED_ALARM_REPEAT_LIMIT)
            return Integer.parseInt(string)
        }

        /**
         * @return the action to be performed after flipping the device.
         */
        @JvmStatic
        fun getFlipAction(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_alarm.xml
            val string = prefs.getString(PreferencesKeys.KEY_FLIP_ACTION, PreferencesDefaultValues.DEFAULT_FLIP_ACTION)
            return Integer.parseInt(string)
        }

        /**
         * @return the action to be performed after shaking the device.
         */
        @JvmStatic
        fun getShakeAction(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_alarm.xml
            val string = prefs.getString(PreferencesKeys.KEY_SHAKE_ACTION, PreferencesDefaultValues.DEFAULT_SHAKE_ACTION)
            return Integer.parseInt(string)
        }

        /**
         * @return the shake intensity value.
         */
        @JvmStatic
        fun getShakeIntensity(pref: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_alarm.xml
            return pref.getInt(PreferencesKeys.KEY_SHAKE_INTENSITY, PreferencesDefaultValues.DEFAULT_SHAKE_INTENSITY)
        }

        /**
         * @return {@code true} if the Dismiss button should appear as soon as the alarm is enabled.
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isDismissButtonDisplayedWhenAlarmEnabled(pref: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_alarm.xml
            return pref.getBoolean(PreferencesKeys.KEY_DISPLAY_DISMISS_BUTTON, PreferencesDefaultValues.DEFAULT_DISPLAY_DISMISS_BUTTON)
        }

        /**
         * @return the number of minutes before the upcoming alarm notification appears.
         */
        @JvmStatic
        fun getAlarmNotificationReminderTime(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_alarm.xml
            return prefs.getInt(PreferencesKeys.KEY_ALARM_NOTIFICATION_REMINDER, PreferencesDefaultValues.DEFAULT_ALARM_NOTIFICATION_REMINDER)
        }

        /**
         * @return {@code true} if the time remaining until the next alarm is displayed. {@code false} otherwise.
         */
        @JvmStatic
        fun isTimeRemainingUntilNextAlarmDisplayed(pref: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_alarm.xml
            return pref.getBoolean(PreferencesKeys.KEY_DISPLAY_TIME_REMAINING_UNTIL_NEXT_ALARM, PreferencesDefaultValues.DEFAULT_DISPLAY_TIME_REMAINING_UNTIL_NEXT_ALARM)
        }

        /**
         * @return the vibration pattern applied to alarms.
         */
        @JvmStatic
        fun getVibrationPattern(prefs: SharedPreferences): String {
            return prefs.getString(PreferencesKeys.KEY_VIBRATION_PATTERN, PreferencesDefaultValues.DEFAULT_VIBRATION_PATTERN)!!
        }

        /**
         * @return the vibration start delay applied to alarms.
         */
        @JvmStatic
        fun getVibrationStartDelay(prefs: SharedPreferences): Int {
            return prefs.getInt(PreferencesKeys.KEY_VIBRATION_START_DELAY, PreferencesDefaultValues.DEFAULT_VIBRATION_START_DELAY)
        }

        /**
         * @return {@code true} if alarm vibrations are enabled when creating alarms. {@code false} otherwise.
         */
        @JvmStatic
        fun areAlarmVibrationsEnabledByDefault(pref: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_alarm.xml
            return pref.getBoolean(PreferencesKeys.KEY_ENABLE_ALARM_VIBRATIONS_BY_DEFAULT, PreferencesDefaultValues.DEFAULT_ENABLE_ALARM_VIBRATIONS_BY_DEFAULT)
        }

        /**
         * @return {@code true} if vibrations are enabled to indicate whether the alarm is snoozed or dismissed.
         * {@code false} otherwise.
         */
        @JvmStatic
        fun areSnoozedOrDismissedAlarmVibrationsEnabled(pref: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_alarm.xml
            return pref.getBoolean(PreferencesKeys.KEY_ENABLE_SNOOZED_OR_DISMISSED_ALARM_VIBRATIONS, PreferencesDefaultValues.DEFAULT_ENABLE_SNOOZED_OR_DISMISSED_ALARM_VIBRATIONS)
        }

        /**
         * @return {@code true} if the buttons should be locked when the proximity sensor is covered in the triggered alarm view.
         * {@code false} otherwise.
         */
        @JvmStatic
        fun shouldLockAlarmButtonsWithProximitySensor(pref: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_alarm.xml
            return pref.getBoolean(PreferencesKeys.KEY_ENABLE_ALARM_PROXIMITY_SENSOR, PreferencesDefaultValues.DEFAULT_PROXIMITY_SENSOR)
        }

        /**
         * @return {@code true} if the "Do Not Disturb" mode should be disabled when the alarm is triggered.
         * {@code false} otherwise.
         */
        @JvmStatic
        fun shouldDisableDNDForTriggeredAlarm(pref: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_alarm.xml
            return pref.getBoolean(PreferencesKeys.KEY_DISABLE_DND_FOR_TRIGGERED_ALARM, PreferencesDefaultValues.DEFAULT_DISABLE_DND_FOR_TRIGGERED_ALARM)
        }

        /**
         * @return {@code true} if the back flash should turn on when the alarm is triggered.
         * {@code false} otherwise.
         */
        @JvmStatic
        fun shouldTurnOnBackFlashForTriggeredAlarm(pref: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_alarm.xml
            return pref.getBoolean(PreferencesKeys.KEY_TURN_ON_BACK_FLASH_FOR_TRIGGERED_ALARM, PreferencesDefaultValues.DEFAULT_TURN_ON_BACK_FLASH_FOR_TRIGGERED_ALARM)
        }

        /**
         * @return {@code true} if occasional alarm should be deleted by default. {@code false} otherwise.
         */
        @JvmStatic
        fun isOccasionalAlarmDeletedByDefault(pref: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_alarm.xml
            return pref.getBoolean(PreferencesKeys.KEY_ENABLE_DELETE_OCCASIONAL_ALARM_BY_DEFAULT, PreferencesDefaultValues.DEFAULT_ENABLE_DELETE_OCCASIONAL_ALARM_BY_DEFAULT)
        }

        /**
         * @return {@code true} true if a warning is displayed when the volume is set to the minimum. {@code false} otherwise.
         */
        @JvmStatic
        fun isLowAlarmVolumeWarningDisplayed(pref: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_alarm.xml
            return pref.getBoolean(PreferencesKeys.KEY_DISPLAY_LOW_ALARM_VOLUME_WARNING, PreferencesDefaultValues.DEFAULT_DISPLAY_LOW_ALARM_VOLUME_WARNING)
        }

        /**
         * @return {@code true} if the styled repeat day display is enabled for a specific alarm. {@code false} otherwise.
         */
        @JvmStatic
        fun isRepeatDayStyleEnabled(prefs: SharedPreferences, alarmId: Long): Boolean {
            return prefs.getBoolean(PreferencesKeys.KEY_SHOW_STYLED_REPEAT_DAY + alarmId, false)
        }

        /**
         * Enables the styled repeat day display for this alarm only if all days are selected.
         */
        @JvmStatic
        fun enableRepeatDayStyleIfAllDaysSelected(prefs: SharedPreferences, alarmId: Long) {
            prefs.edit().putBoolean(PreferencesKeys.KEY_SHOW_STYLED_REPEAT_DAY + alarmId, true).apply()
        }

        /**
         * Removes the styled repeat day display for a specific alarm.
         */
        @JvmStatic
        fun removeRepeatDayStyle(prefs: SharedPreferences, alarmId: Long) {
            prefs.edit().remove(PreferencesKeys.KEY_SHOW_STYLED_REPEAT_DAY + alarmId).apply()
        }

        /**
         * @return the time picker style.
         */
        @JvmStatic
        fun getMaterialTimePickerStyle(prefs: SharedPreferences): String {
            // Default value must match the one in res/xml/settings_alarm.xml
            return prefs.getString(PreferencesKeys.KEY_MATERIAL_TIME_PICKER_STYLE, PreferencesDefaultValues.DEFAULT_TIME_PICKER_STYLE)!!
        }

        /**
         * @return the date picker style.
         */
        @JvmStatic
        fun getMaterialDatePickerStyle(prefs: SharedPreferences): String {
            // Default value must match the one in res/xml/settings_alarm.xml
            return prefs.getString(PreferencesKeys.KEY_MATERIAL_DATE_PICKER_STYLE, PreferencesDefaultValues.DEFAULT_DATE_PICKER_STYLE)!!
        }

        /**
         * @return a value indicating whether analog or digital clocks are displayed on the alarm.
         */
        @JvmStatic
        fun getAlarmClockStyle(prefs: SharedPreferences): ClockStyle {
            return getClockStyle(prefs, PreferencesKeys.KEY_ALARM_CLOCK_STYLE)
        }

        /**
         * @return the clock dial applied for alarms.
         */
        @JvmStatic
        fun getAlarmClockDial(prefs: SharedPreferences): String {
            return prefs.getString(PreferencesKeys.KEY_ALARM_CLOCK_DIAL, PreferencesDefaultValues.DEFAULT_CLOCK_DIAL)!!
        }

        /**
         * @return the clock second hand applied for alarms.
         */
        @JvmStatic
        fun getAlarmClockSecondHand(prefs: SharedPreferences): String {
            return prefs.getString(PreferencesKeys.KEY_ALARM_CLOCK_SECOND_HAND, PreferencesDefaultValues.DEFAULT_CLOCK_SECOND_HAND)!!
        }

        /**
         * @return the material clock dial applied for alarms.
         */
        @JvmStatic
        fun getAlarmClockDialMaterial(prefs: SharedPreferences): String {
            return prefs.getString(PreferencesKeys.KEY_ALARM_CLOCK_DIAL_MATERIAL, PreferencesDefaultValues.DEFAULT_CLOCK_DIAL_MATERIAL)!!
        }

        /**
         * @return the analog clock size for alarms.
         */
        @JvmStatic
        fun getAlarmAnalogClockSize(prefs: SharedPreferences): Int {
            return prefs.getInt(PreferencesKeys.KEY_ALARM_ANALOG_CLOCK_SIZE, PreferencesDefaultValues.DEFAULT_ANALOG_CLOCK_SIZE)
        }

        /**
         * @return {@code true} if the second hand is displayed on analog clock for the alarm.
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isAlarmSecondHandDisplayed(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DISPLAY_ALARM_SECOND_HAND, PreferencesDefaultValues.DEFAULT_DISPLAY_ALARM_SECOND_HAND)
        }

        /**
         * @return {@code true} if the snooze selector is displayed on the triggered alarm view.
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isSnoozeSelectorDisplayed(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DISPLAY_SNOOZE_SELECTOR, PreferencesDefaultValues.DEFAULT_DISPLAY_SNOOZE_SELECTOR)
        }

        /**
         * @return the font applied to the alarm.
         */
        @JvmStatic
        fun getAlarmFont(prefs: SharedPreferences): String? {
            return prefs.getString(PreferencesKeys.KEY_ALARM_FONT, null)
        }

        /**
         * @return a value indicating the alarm background color.
         */
        @JvmStatic
        fun getAlarmBackgroundColor(prefs: SharedPreferences, context: Context): Int {
            if (prefs.contains(PreferencesKeys.KEY_ALARM_BACKGROUND_COLOR)) {
                return prefs.getInt(PreferencesKeys.KEY_ALARM_BACKGROUND_COLOR, Color.WHITE)
            }

            val activeAccentColor = ThemeUtils.getActiveAccentColor(
                context, isAutoNightAccentColorEnabled(prefs), getNightAccentColor(prefs), getAccentColor(prefs))

            return ThemeUtils.getNightBackgroundColor(context, activeAccentColor)
        }

        /**
         * @return a value indicating the alarm background AMOLED color.
         */
        @JvmStatic
        fun getAlarmBackgroundAmoledColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getInt(PreferencesKeys.KEY_ALARM_BACKGROUND_AMOLED_COLOR, PreferencesDefaultValues.DEFAULT_ALARM_BACKGROUND_AMOLED_COLOR)
        }

        /**
         * @return a value indicating the alarm clock color.
         */
        @JvmStatic
        fun getAlarmClockColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getInt(PreferencesKeys.KEY_ALARM_CLOCK_COLOR, PreferencesDefaultValues.DEFAULT_ALARM_CLOCK_COLOR)
        }

        /**
         * @return a value indicating the alarm second hand color.
         */
        @JvmStatic
        fun getAlarmSecondHandColor(prefs: SharedPreferences, context: Context): Int {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getInt(PreferencesKeys.KEY_ALARM_SECOND_HAND_COLOR, PreferencesDefaultValues.getDefaultAlarmInversePrimaryColor(context))
        }

        /**
         * @return a value indicating the alarm title color.
         */
        @JvmStatic
        fun getAlarmTitleColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getInt(PreferencesKeys.KEY_ALARM_TITLE_COLOR, PreferencesDefaultValues.DEFAULT_ALARM_TITLE_COLOR)
        }

        /**
         * @return a value indicating the slide zone color.
         */
        @JvmStatic
        fun getSlideZoneColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getInt(PreferencesKeys.KEY_SLIDE_ZONE_COLOR, PreferencesDefaultValues.DEFAULT_SLIDE_ZONE_COLOR)
        }

        /**
         * @return a value indicating the alarm button color.
         */
        @JvmStatic
        fun getAlarmButtonColor(prefs: SharedPreferences, context: Context): Int {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getInt(PreferencesKeys.KEY_ALARM_BUTTON_COLOR, PreferencesDefaultValues.getDefaultAlarmInversePrimaryColor(context))
        }

        /**
         * @return a value indicating the color of "Snooze" title.
         */
        @JvmStatic
        fun getSnoozeTitleColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getInt(PreferencesKeys.KEY_SNOOZE_TITLE_COLOR, PreferencesDefaultValues.DEFAULT_SNOOZE_TITLE_COLOR)
        }

        /**
         * @return a value indicating the snooze button color.
         */
        @JvmStatic
        fun getSnoozeButtonColor(prefs: SharedPreferences, context: Context): Int {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getInt(PreferencesKeys.KEY_SNOOZE_BUTTON_COLOR, PreferencesDefaultValues.getDefaultAlarmInversePrimaryColor(context))
        }

        /**
         * @return a value indicating the color of "Dismiss" title.
         */
        @JvmStatic
        fun getDismissTitleColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getInt(PreferencesKeys.KEY_DISMISS_TITLE_COLOR, PreferencesDefaultValues.DEFAULT_DISMISS_TITLE_COLOR)
        }

        /**
         * @return a value indicating the dismiss button color.
         */
        @JvmStatic
        fun getDismissButtonColor(prefs: SharedPreferences, context: Context): Int {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getInt(PreferencesKeys.KEY_DISMISS_BUTTON_COLOR, PreferencesDefaultValues.getDefaultAlarmInversePrimaryColor(context))
        }

        /**
         * @return a value indicating the snooze zone color.
         */
        @JvmStatic
        fun getSnoozeZoneColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getInt(PreferencesKeys.KEY_SNOOZE_ZONE_COLOR, PreferencesDefaultValues.DEFAULT_SNOOZE_ZONE_COLOR)
        }

        /**
         * @return a value indicating the snooze minus button color.
         */
        @JvmStatic
        fun getSnoozeMinusButtonColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getInt(PreferencesKeys.KEY_SNOOZE_MINUS_BUTTON_COLOR, PreferencesDefaultValues.DEFAULT_SNOOZE_BUTTON_COLOR)
        }

        /**
         * @return a value indicating the snooze plus button color.
         */
        @JvmStatic
        fun getSnoozePlusButtonColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getInt(PreferencesKeys.KEY_SNOOZE_PLUS_BUTTON_COLOR, PreferencesDefaultValues.DEFAULT_SNOOZE_BUTTON_COLOR)
        }

        /**
         * @return a value indicating the snooze selector text color.
         */
        @JvmStatic
        fun getSnoozeSelectorTextColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getInt(PreferencesKeys.KEY_SNOOZE_SELECTOR_TEXT_COLOR, PreferencesDefaultValues.DEFAULT_SNOOZE_TEXT_COLOR)
        }

        /**
         * @return a value indicating the snooze minus symbol color.
         */
        @JvmStatic
        fun getSnoozeMinusSymbolColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getInt(PreferencesKeys.KEY_SNOOZE_MINUS_SYMBOL_COLOR, PreferencesDefaultValues.DEFAULT_SNOOZE_TEXT_COLOR)
        }

        /**
         * @return a value indicating the snooze plus symbol color.
         */
        @JvmStatic
        fun getSnoozePlusSymbolColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getInt(PreferencesKeys.KEY_SNOOZE_PLUS_SYMBOL_COLOR, PreferencesDefaultValues.DEFAULT_SNOOZE_TEXT_COLOR)
        }

        /**
         * @return the font size applied to the alarm digital clock.
         */
        @JvmStatic
        fun getAlarmDigitalClockFontSize(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getInt(PreferencesKeys.KEY_ALARM_DIGITAL_CLOCK_FONT_SIZE, PreferencesDefaultValues.DEFAULT_DIGITAL_CLOCK_FONT_SIZE)
        }

        /**
         * @return the font size applied to the alarm title.
         */
        @JvmStatic
        fun getAlarmTitleFontSize(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getInt(PreferencesKeys.KEY_ALARM_TITLE_FONT_SIZE_PREF, PreferencesDefaultValues.DEFAULT_ALARM_TITLE_FONT_SIZE_PREF)
        }

        /**
         * @return {@code true} if a shadow is displayed on the texts of the triggered alarm.
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isAlarmTextShadowDisplayed(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getBoolean(PreferencesKeys.KEY_ALARM_DISPLAY_TEXT_SHADOW, PreferencesDefaultValues.DEFAULT_DISPLAY_TEXT_SHADOW)
        }

        /**
         * @return a value indicating the shadow color displayed on the triggered alarm texts.
         */
        @JvmStatic
        fun getAlarmShadowColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getInt(PreferencesKeys.KEY_ALARM_SHADOW_COLOR, PreferencesDefaultValues.DEFAULT_ALARM_SHADOW_COLOR)
        }

        /**
         * @return a value indicating the shadow offset for the triggered alarm texts.
         */
        @JvmStatic
        fun getAlarmShadowOffset(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getInt(PreferencesKeys.KEY_ALARM_SHADOW_OFFSET, PreferencesDefaultValues.DEFAULT_SHADOW_OFFSET)
        }

        /**
         * @return {@code true} if the alarm action message is hidden after snoozing or dismissing the alarm. {@code false} otherwise.
         */
        @JvmStatic
        fun isAlarmActionMessageHidden(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return !prefs.getBoolean(PreferencesKeys.KEY_DISPLAY_ALARM_ACTION_MESSAGE, PreferencesDefaultValues.DEFAULT_DISPLAY_ALARM_ACTION_MESSAGE)
        }

        /**
         * @return {@code true} if the alarm title is displayed on a single line. {@code false} otherwise.
         */
        @JvmStatic
        fun isAlarmTitleDisplayedOnSingleLine(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DISPLAY_ALARM_TITLE_ON_SINGLE_LINE, PreferencesDefaultValues.DEFAULT_DISPLAY_ALARM_TITLE_ON_SINGLE_LINE)
        }

        /**
         * @return {@code true} if the ringtone title should be displayed on the lock screen when the alarm is triggered.
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isRingtoneTitleDisplayed(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DISPLAY_RINGTONE_TITLE, PreferencesDefaultValues.DEFAULT_DISPLAY_RINGTONE_TITLE)
        }

        /**
         * @return a value indicating the ringtone title color.
         */
        @JvmStatic
        fun getRingtoneTitleColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getInt(PreferencesKeys.KEY_RINGTONE_TITLE_COLOR, PreferencesDefaultValues.DEFAULT_RINGTONE_TITLE_COLOR)
        }

        /**
         * @return the URI of the image to be displayed on the lock screen when the alarm is triggered.
         */
        @JvmStatic
        fun getAlarmBackgroundImage(prefs: SharedPreferences): String {
            return prefs.getString(PreferencesKeys.KEY_ALARM_BACKGROUND_IMAGE, PreferencesDefaultValues.DEFAULT_ALARM_BACKGROUND_IMAGE)!!
        }

        /**
         * @return the blur intensity applied to the image when the alarm is triggered.
         */
        @JvmStatic
        fun getAlarmBlurIntensity(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_alarm_display.xml
            return prefs.getInt(PreferencesKeys.KEY_ALARM_BLUR_INTENSITY, PreferencesDefaultValues.DEFAULT_BLUR_INTENSITY)
        }

        @JvmStatic
        private fun getClockStyle(prefs: SharedPreferences, key: String): ClockStyle {
            val clockStyle = prefs.getString(key, PreferencesDefaultValues.DEFAULT_CLOCK_STYLE)
            // Use hardcoded locale to perform toUpperCase, because in some languages toUpperCase adds
            // accent to character, which breaks the enum conversion.
            return ClockStyle.valueOf(clockStyle!!.uppercase(Locale.US))
        }

        /**
         * @return the font applied to the stopwatch.
         */
        @JvmStatic
        fun getStopwatchFont(prefs: SharedPreferences): String? {
            return prefs.getString(PreferencesKeys.KEY_SW_FONT, null)
        }

        /**
         * @return {@code true} if milliseconds are displayed for the stopwatch. {@code false} otherwise.
         */
        @JvmStatic
        fun areMillisecondsDisplayed(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_stopwatch.xml
            return prefs.getBoolean(PreferencesKeys.KEY_SW_DISPLAY_MILLISECONDS, PreferencesDefaultValues.DEFAULT_SW_DISPLAY_MILLISECONDS)
        }

        /**
         * @return the action to execute when volume up button is pressed for the stopwatch
         */
        @JvmStatic
        fun getVolumeUpActionForStopwatch(prefs: SharedPreferences): String {
            // Default value must match the one in res/xml/settings_stopwatch.xml
            return prefs.getString(PreferencesKeys.KEY_SW_VOLUME_UP_ACTION, PreferencesDefaultValues.DEFAULT_SW_ACTION)!!
        }

        /**
         * @return the action to execute when volume up button is long pressed for the stopwatch
         */
        @JvmStatic
        fun getVolumeUpActionAfterLongPressForStopwatch(prefs: SharedPreferences): String {
            // Default value must match the one in res/xml/settings_stopwatch.xml
            return prefs.getString(PreferencesKeys.KEY_SW_VOLUME_UP_ACTION_AFTER_LONG_PRESS, PreferencesDefaultValues.DEFAULT_SW_ACTION)!!
        }

        /**
         * @return the action to execute when volume down button is pressed for the stopwatch
         */
        @JvmStatic
        fun getVolumeDownActionForStopwatch(prefs: SharedPreferences): String {
            // Default value must match the one in res/xml/settings_stopwatch.xml
            return prefs.getString(PreferencesKeys.KEY_SW_VOLUME_DOWN_ACTION, PreferencesDefaultValues.DEFAULT_SW_ACTION)!!
        }

        /**
         * @return the action to execute when volume down button is long pressed for the stopwatch
         */
        @JvmStatic
        fun getVolumeDownActionAfterLongPressForStopwatch(prefs: SharedPreferences): String {
            // Default value must match the one in res/xml/settings_stopwatch.xml
            return prefs.getString(PreferencesKeys.KEY_SW_VOLUME_DOWN_ACTION_AFTER_LONG_PRESS, PreferencesDefaultValues.DEFAULT_SW_ACTION)!!
        }

        /**
         * @return {@code true} if live update notifications are enabled for the stopwatch. {@code false} otherwise.
         */
        @JvmStatic
        fun areStopwatchLiveUpdateNotificationsEnabled(pref: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_timer.xml
            return pref.getBoolean(PreferencesKeys.KEY_SW_LIVE_UPDATE_NOTIFICATIONS, PreferencesDefaultValues.DEFAULT_LIVE_UPDATE_NOTIFICATIONS)
        }

        @JvmStatic
        fun isKeepAndroidOpenDialogDisplayed(prefs: SharedPreferences): Boolean {
            return prefs.getBoolean(PreferencesKeys.KEY_DISPLAY_KEEP_ANDROID_OPEN_DIALOG, true)
        }

        @JvmStatic
        fun setKeepAndroidOpenDialogDisplayed(prefs: SharedPreferences) {
            if (prefs.getBoolean(PreferencesKeys.KEY_DISPLAY_KEEP_ANDROID_OPEN_DIALOG, true)) {
                prefs.edit().putBoolean(PreferencesKeys.KEY_DISPLAY_KEEP_ANDROID_OPEN_DIALOG, false).apply()
            }
        }
    }

    /**
     * These descriptors have a natural order from the furthest behind of GMT to the furthest ahead GMT.
     */
    data class TimeZoneDescriptor(
        val offset: Int,
        val timeZoneId: String,
        val timeZoneName: String
    ) : Comparable<TimeZoneDescriptor> {

        override fun compareTo(other: TimeZoneDescriptor): Int {
            return Integer.compare(offset, other.offset)
        }

        companion object {

            @JvmStatic
            fun create(context: Context, locale: Locale, id: String, currentTime: Long,
                       isFlagEnabled: Boolean): TimeZoneDescriptor {

                val tz = TimeZone.getTimeZone(id)
                val currentOffset = tz.getOffset(currentTime)

                val sign = if (currentOffset < 0) '-' else '+'
                val absoluteGMTOffset = Math.abs(currentOffset)
                val hour = absoluteGMTOffset.toLong() / DateUtils.HOUR_IN_MILLIS
                val minute = (absoluteGMTOffset.toLong() / DateUtils.MINUTE_IN_MILLIS) % 60

                var locationName: String? = null

                // Edge case: UTC-12 covers only Baker Island and Howland Island.
                // Since they are uninhabited, the IANA database does not provide a specific
                // geographic identifier (like "Pacific/Baker") and strictly uses the generic "Etc/GMT+12".
                // We manually map it to a translatable string to avoid displaying the confusing
                // fallback name "GMT-12:00 GMT+12".
                when (id) {
                    // Islands
                    "Etc/GMT+12" -> locationName = context.getString(R.string.timezone_baker_howland)
                    "Pacific/Marquesas" -> locationName = context.getString(R.string.timezone_marquesas)
                    "Pacific/Chatham" -> locationName = context.getString(R.string.timezone_chatham)
                    "Pacific/Gambier" -> locationName = context.getString(R.string.timezone_gambier)
                    "Pacific/Pitcairn" -> locationName = context.getString(R.string.timezone_pitcairn)
                    "Chile/EasterIsland" -> locationName = context.getString(R.string.timezone_easter_island)
                    "America/Miquelon" -> locationName = context.getString(R.string.timezone_miquelon)
                    "America/Noronha" -> locationName = context.getString(R.string.timezone_noronha)
                    "Australia/Lord_Howe" -> locationName = context.getString(R.string.timezone_lord_howe)
                    "Pacific/Norfolk" -> locationName = context.getString(R.string.timezone_norfolk)
                    "Antarctica/Macquarie" -> locationName = context.getString(R.string.timezone_macquarie)
                    else -> {
                        // For all other time zones, retrieve the city name automatically
                        if (SdkUtils.isAtLeastAndroid7()) {
                            val tzNames = TimeZoneNames.getInstance(locale)
                            locationName = tzNames.getExemplarLocationName(id)
                        }

                        // Fallback API < 24
                        // Note: the city name will be in English regardless of the device language.
                        if (locationName == null) {
                            // Manually extract the city from the ID
                            // (e.g., “America/Buenos_Aires” -> “Buenos Aires”)
                            val lastSlashIndex = id.lastIndexOf('/')
                            if (lastSlashIndex >= 0 && lastSlashIndex < id.length - 1) {
                                locationName = id.substring(lastSlashIndex + 1).replace('_', ' ')
                            } else {
                                // Last resort
                                locationName = id
                            }
                        }
                    }
                }

                val flagPrefix = if (isFlagEnabled) Utils.getCountryFlag(id) + " " else ""
                val generatedName = String.format(locale, "(UTC%s%d:%02d) %s%s", sign, hour, minute, flagPrefix, locationName)

                return TimeZoneDescriptor(currentOffset, id, generatedName)
            }
        }
    }
}
