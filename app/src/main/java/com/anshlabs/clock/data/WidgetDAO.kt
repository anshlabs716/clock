/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.data

import android.content.SharedPreferences

import com.anshlabs.clock.settings.PreferencesDefaultValues
import com.anshlabs.clock.settings.PreferencesKeys

/**
 * This class encapsulates the transfer of data between widget objects and their permanent storage
 * in {@link SharedPreferences}.
 */
class WidgetDAO {

    companion object {

        /**
         * @param prefs               the {@link SharedPreferences} containing the user's default préférences
         * @param widgetProviderClass indicates the type of widget being counted
         * @param count               the number of widgets of the given type
         * @return the delta between the new count and the old count
         */
        @JvmStatic
        fun updateWidgetCount(prefs: SharedPreferences, widgetProviderClass: Class<*>, count: Int): Int {
            val key = widgetProviderClass.getSimpleName() + PreferencesKeys.WIDGET_COUNT
            val oldCount = prefs.getInt(key, 0)
            if (count == 0) {
                prefs.edit().remove(key).apply()
            } else {
                prefs.edit().putInt(key, count).apply()
            }
            return count - oldCount
        }

        // *******************
        // ** ANALOG WIDGET **
        // *******************

        /**
         * @return the dial applied to the clock on the analog widget.
         */
        @JvmStatic
        fun getAnalogWidgetClockDial(prefs: SharedPreferences): String {
            // Default value must match the one in res/xml/settings_customize_analog_widget.xml
            return prefs.getString(PreferencesKeys.KEY_ANALOG_WIDGET_CLOCK_DIAL, PreferencesDefaultValues.DEFAULT_ANALOG_WIDGET_CLOCK_DIAL)!!
        }

        /**
         * @return {@code true} if the second hand is displayed on the analog widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isSecondHandDisplayedOnAnalogWidget(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_analog_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_ANALOG_WIDGET_WITH_SECOND_HAND, PreferencesDefaultValues.DEFAULT_ANALOG_WIDGET_WITH_SECOND_HAND)
        }

        /**
         * @return the clock second hand displayed on the analog widget.
         */
        @JvmStatic
        fun getAnalogWidgetClockSecondHand(prefs: SharedPreferences): String {
            // Default value must match the one in res/xml/settings_customize_analog_widget.xml
            return prefs.getString(PreferencesKeys.KEY_ANALOG_WIDGET_CLOCK_SECOND_HAND, PreferencesDefaultValues.DEFAULT_CLOCK_SECOND_HAND)!!
        }

        /**
         * @return {@code true} if the default color is applied to the dial on the analog widget;
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isAnalogWidgetDefaultDialColor(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_analog_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_ANALOG_WIDGET_DEFAULT_DIAL_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_DEFAULT_COLOR)
        }

        /**
         * @return a value indicating the dial color on the analog widget.
         */
        @JvmStatic
        fun getAnalogWidgetDialColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_customize_analog_widget.xml
            return prefs.getInt(PreferencesKeys.KEY_ANALOG_WIDGET_CUSTOM_DIAL_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_CUSTOM_COLOR)
        }

        /**
         * @return {@code true} if the default color is applied to the hour hand on the analog widget;
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isAnalogWidgetDefaultHourHandColor(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_analog_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_ANALOG_WIDGET_DEFAULT_HOUR_HAND_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_DEFAULT_COLOR)
        }

        /**
         * @return a value indicating the hour hand color on the analog widget.
         */
        @JvmStatic
        fun getAnalogWidgetHourHandColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_customize_analog_widget.xml
            return prefs.getInt(PreferencesKeys.KEY_ANALOG_WIDGET_CUSTOM_HOUR_HAND_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_CUSTOM_COLOR)
        }

        /**
         * @return {@code true} if the default color is applied to the minute hand on the analog widget;
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isAnalogWidgetDefaultMinuteHandColor(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_analog_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_ANALOG_WIDGET_DEFAULT_MINUTE_HAND_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_DEFAULT_COLOR)
        }

        /**
         * @return a value indicating the minute hand color on the analog widget.
         */
        @JvmStatic
        fun getAnalogWidgetMinuteHandColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_customize_analog_widget.xml
            return prefs.getInt(PreferencesKeys.KEY_ANALOG_WIDGET_CUSTOM_MINUTE_HAND_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_CUSTOM_COLOR)
        }

        /**
         * @return {@code true} if the default color is applied to the second hand on the analog widget;
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isAnalogWidgetDefaultSecondHandColor(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_analog_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_ANALOG_WIDGET_DEFAULT_SECOND_HAND_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_DEFAULT_COLOR)
        }

        /**
         * @return a value indicating the second hand color on the analog widget.
         */
        @JvmStatic
        fun getAnalogWidgetSecondHandColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_customize_analog_widget.xml
            return prefs.getInt(PreferencesKeys.KEY_ANALOG_WIDGET_CUSTOM_SECOND_HAND_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_CUSTOM_COLOR)
        }

        // ********************
        // ** DIGITAL WIDGET **
        // ********************

        /**
         * @return {@code true} if the text is displayed in uppercase on the digital widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isTextUppercaseDisplayedOnDigitalWidget(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DIGITAL_WIDGET_DISPLAY_TEXT_UPPERCASE, PreferencesDefaultValues.DEFAULT_WIDGET_TEXT_UPPERCASE_DISPLAYED)
        }

        /**
         * @return {@code true} if the text shadow is displayed on the digital widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isTextShadowDisplayedOnDigitalWidget(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DIGITAL_WIDGET_DISPLAY_TEXT_SHADOW, PreferencesDefaultValues.DEFAULT_WIDGET_TEXT_SHADOW_DISPLAYED)
        }

        /**
         * @return {@code true} if the seconds are displayed on the digital widget;
         * {@code false} otherwise.
         */
        @JvmStatic
        fun areSecondsDisplayedOnDigitalWidget(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DIGITAL_WIDGET_SECONDS_DISPLAYED, PreferencesDefaultValues.DEFAULT_DIGITAL_WIDGET_DISPLAY_SECONDS)
        }

        /**
         * @return {@code true} if the AM/PM part is hidden on the digital widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isAmPmHiddenOnDigitalWidget(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DIGITAL_WIDGET_HIDE_AM_PM, PreferencesDefaultValues.DEFAULT_DIGITAL_WIDGET_HIDE_AM_PM)
        }

        /**
         * @return {@code true} if the background is displayed on the digital widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isBackgroundDisplayedOnDigitalWidget(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DIGITAL_WIDGET_DISPLAY_BACKGROUND, PreferencesDefaultValues.DEFAULT_DIGITAL_WIDGET_DISPLAY_BACKGROUND)
        }

        /**
         * @return {@code true} if the background corner radius is customizable for the digital widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isDigitalWidgetBackgroundCornerRadiusCustomizable(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DIGITAL_WIDGET_CUSTOMIZE_BACKGROUND_CORNER_RADIUS, PreferencesDefaultValues.DEFAULT_WIDGETS_CUSTOMIZE_BACKGROUND_CORNER_RADIUS)
        }

        /**
         * @return a value indicating the digital widget background corner radius.
         */
        @JvmStatic
        fun getDigitalWidgetBackgroundCornerRadius(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getInt(PreferencesKeys.KEY_DIGITAL_WIDGET_BACKGROUND_CORNER_RADIUS, PreferencesDefaultValues.DEFAULT_WIDGET_BACKGROUND_CORNER_RADIUS)
        }

        /**
         * @return {@code true} if the date is displayed on the digital widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isDateDisplayedOnDigitalWidget(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DIGITAL_WIDGET_DISPLAY_DATE, PreferencesDefaultValues.DEFAULT_DIGITAL_WIDGET_DISPLAY_DATE)
        }

        /**
         * @return {@code true} if the date is displayed above the time on the digital widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isTopDateDisplayedOnDigitalWidget(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DIGITAL_WIDGET_DISPLAY_TOP_DATE, PreferencesDefaultValues.DEFAULT_DIGITAL_WIDGET_DISPLAY_TOP_DATE)
        }

        /**
         * @return {@code true} if the next alarm is displayed on the digital widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isNextAlarmDisplayedOnDigitalWidget(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DIGITAL_WIDGET_DISPLAY_NEXT_ALARM, PreferencesDefaultValues.DEFAULT_DISPLAY_NEXT_ALARM)
        }

        /**
         * @return {@code true} if the title of the next alarm is displayed on the digital widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isNextAlarmTitleDisplayedOnDigitalWidget(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DIGITAL_WIDGET_DISPLAY_NEXT_ALARM_TITLE, PreferencesDefaultValues.DEFAULT_DIGITAL_WIDGET_DISPLAY_NEXT_ALARM_TITLE)
        }

        /**
         * @return {@code true} if the cities are displayed on the digital widget; {@code false} otherwise.
         */
        @JvmStatic
        fun areWorldCitiesDisplayedOnDigitalWidget(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DIGITAL_WIDGET_WORLD_CITIES_DISPLAYED, PreferencesDefaultValues.DEFAULT_DIGITAL_WIDGET_WORLD_CITIES_DISPLAYED)
        }

        /**
         * @return {@code true} if a flag should be displayed next to the city name; {@code false} otherwise.
         */
        @JvmStatic
        fun isCityFlagEnabled(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DIGITAL_WIDGET_ENABLE_CITY_FLAG, PreferencesDefaultValues.DEFAULT_ENABLE_CITY_FLAG)
        }

        /**
         * @return {@code true} if horizontal padding should be applied to the digital widget. {@code false} otherwise.
         */
        @JvmStatic
        fun isDigitalWidgetHorizontalPaddingApplied(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DIGITAL_WIDGET_APPLY_HORIZONTAL_PADDING, PreferencesDefaultValues.DEFAULT_WIDGETS_APPLY_HORIZONTAL_PADDING)
        }

        /**
         * @return {@code true} if the default color is applied to the background on the digital widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isDigitalWidgetDefaultBackgroundColor(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DIGITAL_WIDGET_DEFAULT_BACKGROUND_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_DEFAULT_COLOR)
        }

        /**
         * @return a value indicating the background color on the digital widget.
         */
        @JvmStatic
        fun getDigitalWidgetBackgroundColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getInt(PreferencesKeys.KEY_DIGITAL_WIDGET_CUSTOM_BACKGROUND_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_BACKGROUND_COLOR)
        }

        /**
         * @return {@code true} if the default color is applied to the digital clock on the digital widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isDigitalWidgetDefaultClockColor(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DIGITAL_WIDGET_DEFAULT_CLOCK_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_DEFAULT_COLOR)
        }

        /**
         * @return a value indicating the color of the clock on the digital widget.
         */
        @JvmStatic
        fun getDigitalWidgetCustomClockColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getInt(PreferencesKeys.KEY_DIGITAL_WIDGET_CUSTOM_CLOCK_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_CUSTOM_COLOR)
        }

        /**
         * @return {@code true} if the default color is applied to the date on the digital widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isDigitalWidgetDefaultDateColor(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DIGITAL_WIDGET_DEFAULT_DATE_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_DEFAULT_COLOR)
        }

        /**
         * @return a value indicating the color of the date on the digital widget.
         */
        @JvmStatic
        fun getDigitalWidgetCustomDateColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getInt(PreferencesKeys.KEY_DIGITAL_WIDGET_CUSTOM_DATE_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_CUSTOM_COLOR)
        }

        /**
         * @return {@code true} if the default color is applied to the next alarm on the digital widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isDigitalWidgetDefaultNextAlarmColor(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DIGITAL_WIDGET_DEFAULT_NEXT_ALARM_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_DEFAULT_COLOR)
        }

        /**
         * @return a value indicating the color of the next alarm on the digital widget.
         */
        @JvmStatic
        fun getDigitalWidgetCustomNextAlarmColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getInt(PreferencesKeys.KEY_DIGITAL_WIDGET_CUSTOM_NEXT_ALARM_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_CUSTOM_COLOR)
        }

        /**
         * @return {@code true} if the default color is applied to the next alarm title on the digital widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isDigitalWidgetDefaultNextAlarmTitleColor(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DIGITAL_WIDGET_DEFAULT_NEXT_ALARM_TITLE_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_DEFAULT_COLOR)
        }

        /**
         * @return a value indicating the color of the next alarm title on the digital widget.
         */
        @JvmStatic
        fun getDigitalWidgetCustomNextAlarmTitleColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getInt(PreferencesKeys.KEY_DIGITAL_WIDGET_CUSTOM_NEXT_ALARM_TITLE_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_CUSTOM_COLOR)
        }

        /**
         * @return {@code true} if the default color is applied to the city clock on the digital widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isDigitalWidgetDefaultCityClockColor(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DIGITAL_WIDGET_DEFAULT_CITY_CLOCK_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_DEFAULT_COLOR)
        }

        /**
         * @return a value indicating the color of the city clock on the digital widget.
         */
        @JvmStatic
        fun getDigitalWidgetCustomCityClockColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getInt(PreferencesKeys.KEY_DIGITAL_WIDGET_CUSTOM_CITY_CLOCK_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_CUSTOM_COLOR)
        }

        /**
         * @return {@code true} if the default color is applied to the city name on the digital widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isDigitalWidgetDefaultCityNameColor(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DIGITAL_WIDGET_DEFAULT_CITY_NAME_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_DEFAULT_COLOR)
        }

        /**
         * @return a value indicating the color of the city name on the digital widget.
         */
        @JvmStatic
        fun getDigitalWidgetCustomCityNameColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getInt(PreferencesKeys.KEY_DIGITAL_WIDGET_CUSTOM_CITY_NAME_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_CUSTOM_COLOR)
        }

        /**
         * @return {@code true} if the default color is applied to the city note on the digital widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isDigitalWidgetDefaultCityNoteColor(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_DIGITAL_WIDGET_DEFAULT_CITY_NOTE_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_DEFAULT_COLOR)
        }

        /**
         * @return a value indicating the color of the city note on the digital widget.
         */
        @JvmStatic
        fun getDigitalWidgetCustomCityNoteColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getInt(PreferencesKeys.KEY_DIGITAL_WIDGET_CUSTOM_CITY_NOTE_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_CUSTOM_COLOR)
        }

        /**
         * @return the font size applied to the clock on the digital widget.
         */
        @JvmStatic
        fun getDigitalWidgetMaxClockFontSize(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getInt(PreferencesKeys.KEY_DIGITAL_WIDGET_MAXIMUM_CLOCK_FONT_SIZE, PreferencesDefaultValues.DEFAULT_WIDGETS_FONT_SIZE)
        }

        // *********************
        // ** VERTICAL WIDGET **
        // *********************

        /**
         * @return {@code true} if the text is displayed in uppercase on the vertical widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isTextUppercaseDisplayedOnVerticalWidget(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_vertical_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_VERTICAL_WIDGET_DISPLAY_TEXT_UPPERCASE, PreferencesDefaultValues.DEFAULT_WIDGET_TEXT_UPPERCASE_DISPLAYED)
        }

        /**
         * @return {@code true} if the text shadow is displayed on the vertical widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isTextShadowDisplayedOnVerticalWidget(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_vertical_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_VERTICAL_WIDGET_DISPLAY_TEXT_SHADOW, PreferencesDefaultValues.DEFAULT_WIDGET_TEXT_SHADOW_DISPLAYED)
        }

        /**
         * @return {@code true} if the background is displayed on the vertical widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isBackgroundDisplayedOnVerticalWidget(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_vertical_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_VERTICAL_WIDGET_DISPLAY_BACKGROUND,
                PreferencesDefaultValues.DEFAULT_DIGITAL_WIDGET_DISPLAY_BACKGROUND)
        }

        /**
         * @return {@code true} if the background corner radius is customizable for the vertical widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isVerticalWidgetBackgroundCornerRadiusCustomizable(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_VERTICAL_WIDGET_CUSTOMIZE_BACKGROUND_CORNER_RADIUS, PreferencesDefaultValues.DEFAULT_WIDGETS_CUSTOMIZE_BACKGROUND_CORNER_RADIUS)
        }

        /**
         * @return a value indicating the vertical widget background corner radius.
         */
        @JvmStatic
        fun getVerticalWidgetBackgroundCornerRadius(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getInt(PreferencesKeys.KEY_VERTICAL_WIDGET_BACKGROUND_CORNER_RADIUS, PreferencesDefaultValues.DEFAULT_WIDGET_BACKGROUND_CORNER_RADIUS)
        }

        /**
         * @return {@code true} if the date is displayed on the vertical widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isDateDisplayedOnVerticalWidget(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_vertical_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_VERTICAL_WIDGET_DISPLAY_DATE, PreferencesDefaultValues.DEFAULT_VERTICAL_WIDGET_DISPLAY_DATE)
        }

        /**
         * @return {@code true} if the next alarm is displayed on the vertical widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isNextAlarmDisplayedOnVerticalWidget(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_vertical_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_VERTICAL_WIDGET_DISPLAY_NEXT_ALARM, PreferencesDefaultValues.DEFAULT_DISPLAY_NEXT_ALARM)
        }

        /**
         * @return {@code true} if horizontal padding should be applied to the vertical widget. {@code false} otherwise.
         */
        @JvmStatic
        fun isVerticalWidgetHorizontalPaddingApplied(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_vertical_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_VERTICAL_WIDGET_APPLY_HORIZONTAL_PADDING, PreferencesDefaultValues.DEFAULT_WIDGETS_APPLY_HORIZONTAL_PADDING)
        }

        /**
         * @return {@code true} if the default color is applied to the background on the vertical widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isVerticalWidgetDefaultBackgroundColor(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_vertical_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_VERTICAL_WIDGET_DEFAULT_BACKGROUND_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_DEFAULT_COLOR)
        }

        /**
         * @return a value indicating the background color on the vertical widget.
         */
        @JvmStatic
        fun getVerticalWidgetBackgroundColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_customize_vertical_widget.xml
            return prefs.getInt(PreferencesKeys.KEY_VERTICAL_WIDGET_CUSTOM_BACKGROUND_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_BACKGROUND_COLOR)
        }

        /**
         * @return {@code true} if the default color is applied to the hours on the vertical widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isVerticalWidgetDefaultHoursColor(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_vertical_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_VERTICAL_WIDGET_DEFAULT_HOURS_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_DEFAULT_COLOR)
        }

        /**
         * @return a value indicating the color of the hours on the vertical widget.
         */
        @JvmStatic
        fun getVerticalWidgetCustomHoursColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_customize_vertical_widget.xml
            return prefs.getInt(PreferencesKeys.KEY_VERTICAL_WIDGET_CUSTOM_HOURS_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_CUSTOM_COLOR)
        }

        /**
         * @return {@code true} if the default color is applied to the minutes on the vertical widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isVerticalWidgetDefaultMinutesColor(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_vertical_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_VERTICAL_WIDGET_DEFAULT_MINUTES_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_DEFAULT_COLOR)
        }

        /**
         * @return a value indicating the color of the minutes on the vertical widget.
         */
        @JvmStatic
        fun getVerticalWidgetCustomMinutesColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_customize_vertical_widget.xml
            return prefs.getInt(PreferencesKeys.KEY_VERTICAL_WIDGET_CUSTOM_MINUTES_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_CUSTOM_COLOR)
        }

        /**
         * @return {@code true} if the default color is applied to the date on the vertical widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isVerticalWidgetDefaultDateColor(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_vertical_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_VERTICAL_WIDGET_DEFAULT_DATE_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_DEFAULT_COLOR)
        }

        /**
         * @return a value indicating the color of the date on the vertical widget.
         */
        @JvmStatic
        fun getVerticalWidgetCustomDateColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_customize_vertical_widget.xml
            return prefs.getInt(PreferencesKeys.KEY_VERTICAL_WIDGET_CUSTOM_DATE_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_CUSTOM_COLOR)
        }

        /**
         * @return {@code true} if the default color is applied to the next alarm on the vertical widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isVerticalWidgetDefaultNextAlarmColor(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_vertical_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_VERTICAL_WIDGET_DEFAULT_NEXT_ALARM_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_DEFAULT_COLOR)
        }

        /**
         * @return a value indicating the color of the next alarm on the vertical widget.
         */
        @JvmStatic
        fun getVerticalWidgetCustomNextAlarmColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_customize_vertical_widget.xml
            return prefs.getInt(PreferencesKeys.KEY_VERTICAL_WIDGET_CUSTOM_NEXT_ALARM_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_CUSTOM_COLOR)
        }

        /**
         * @return the font size applied to the hours on the vertical widget.
         */
        @JvmStatic
        fun getVerticalWidgetMaxClockFontSize(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_customize_vertical_widget.xml
            return prefs.getInt(PreferencesKeys.KEY_VERTICAL_WIDGET_MAXIMUM_CLOCK_FONT_SIZE, PreferencesDefaultValues.DEFAULT_WIDGETS_FONT_SIZE)
        }

        // ***********************
        // ** NEXT ALARM WIDGET **
        // ***********************

        /**
         * @return {@code true} if the text is displayed in uppercase on the Next alarm widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isTextUppercaseDisplayedOnNextAlarmWidget(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_next_alarm_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_NEXT_ALARM_WIDGET_DISPLAY_TEXT_UPPERCASE, PreferencesDefaultValues.DEFAULT_WIDGET_TEXT_UPPERCASE_DISPLAYED)
        }

        /**
         * @return {@code true} if the text shadow is displayed on the Next alarm widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isTextShadowDisplayedOnNextAlarmWidget(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_next_alarm_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_NEXT_ALARM_WIDGET_DISPLAY_TEXT_SHADOW, PreferencesDefaultValues.DEFAULT_WIDGET_TEXT_SHADOW_DISPLAYED)
        }

        /**
         * @return {@code true} if the background is displayed on the Next alarm widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isBackgroundDisplayedOnNextAlarmWidget(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_next_alarm_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_NEXT_ALARM_WIDGET_DISPLAY_BACKGROUND, PreferencesDefaultValues.DEFAULT_DIGITAL_WIDGET_DISPLAY_BACKGROUND)
        }

        /**
         * @return {@code true} if the background corner radius is customizable for the Next alarm widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isNextAlarmWidgetBackgroundCornerRadiusCustomizable(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_NEXT_ALARM_WIDGET_CUSTOMIZE_BACKGROUND_CORNER_RADIUS,
                PreferencesDefaultValues.DEFAULT_WIDGETS_CUSTOMIZE_BACKGROUND_CORNER_RADIUS)
        }

        /**
         * @return a value indicating the Next alarm widget background corner radius.
         */
        @JvmStatic
        fun getNextAlarmWidgetBackgroundCornerRadius(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_customize_digital_widget.xml
            return prefs.getInt(PreferencesKeys.KEY_NEXT_ALARM_WIDGET_BACKGROUND_CORNER_RADIUS, PreferencesDefaultValues.DEFAULT_WIDGET_BACKGROUND_CORNER_RADIUS)
        }

        /**
         * @return {@code true} if horizontal padding should be applied to the Next alarm widget. {@code false} otherwise.
         */
        @JvmStatic
        fun isNextAlarmWidgetHorizontalPaddingApplied(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_next_alarm_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_NEXT_ALARM_WIDGET_APPLY_HORIZONTAL_PADDING, PreferencesDefaultValues.DEFAULT_WIDGETS_APPLY_HORIZONTAL_PADDING)
        }

        /**
         * @return {@code true} if the default color is applied to the background on the Next alarm widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isNextAlarmWidgetDefaultBackgroundColor(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_next_alarm_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_NEXT_ALARM_WIDGET_DEFAULT_BACKGROUND_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_DEFAULT_COLOR)
        }

        /**
         * @return a value indicating the background color on the Next alarm widget.
         */
        @JvmStatic
        fun getNextAlarmWidgetBackgroundColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_customize_next_alarm_widget.xml
            return prefs.getInt(PreferencesKeys.KEY_NEXT_ALARM_WIDGET_CUSTOM_BACKGROUND_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_BACKGROUND_COLOR)
        }

        /**
         * @return {@code true} if the default color is applied to the title on the Next alarm widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isNextAlarmWidgetDefaultTitleColor(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_next_alarm_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_NEXT_ALARM_WIDGET_DEFAULT_TITLE_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_DEFAULT_COLOR)
        }

        /**
         * @return a value indicating the color of the title on the Next alarm widget.
         */
        @JvmStatic
        fun getNextAlarmWidgetCustomTitleColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_customize_next_alarm_widget.xml
            return prefs.getInt(PreferencesKeys.KEY_NEXT_ALARM_WIDGET_CUSTOM_TITLE_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_CUSTOM_COLOR)
        }

        /**
         * @return {@code true} if the default color is applied to the alarm title on the Next alarm widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isNextAlarmWidgetDefaultAlarmTitleColor(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_next_alarm_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_NEXT_ALARM_WIDGET_DEFAULT_ALARM_TITLE_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_DEFAULT_COLOR)
        }

        /**
         * @return a value indicating the color of the alarm title on the Next alarm widget.
         */
        @JvmStatic
        fun getNextAlarmWidgetCustomAlarmTitleColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_customize_next_alarm_widget.xml
            return prefs.getInt(PreferencesKeys.KEY_NEXT_ALARM_WIDGET_CUSTOM_ALARM_TITLE_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_CUSTOM_COLOR)
        }

        /**
         * @return {@code true} if the default color is applied to the alarm on the Next alarm widget; {@code false} otherwise.
         */
        @JvmStatic
        fun isNextAlarmWidgetDefaultAlarmColor(prefs: SharedPreferences): Boolean {
            // Default value must match the one in res/xml/settings_customize_next_alarm_widget.xml
            return prefs.getBoolean(PreferencesKeys.KEY_NEXT_ALARM_WIDGET_DEFAULT_ALARM_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_DEFAULT_COLOR)
        }

        /**
         * @return a value indicating the color of the alarm on the Next alarm widget.
         */
        @JvmStatic
        fun getNextAlarmWidgetCustomAlarmColor(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_customize_next_alarm_widget.xml
            return prefs.getInt(PreferencesKeys.KEY_NEXT_ALARM_WIDGET_CUSTOM_ALARM_COLOR, PreferencesDefaultValues.DEFAULT_WIDGETS_CUSTOM_COLOR)
        }

        /**
         * @return the font size applied to the Next alarm widget.
         */
        @JvmStatic
        fun getNextAlarmWidgetMaxFontSize(prefs: SharedPreferences): Int {
            // Default value must match the one in res/xml/settings_customize_next_alarm_widget.xml
            return prefs.getInt(PreferencesKeys.KEY_NEXT_ALARM_WIDGET_MAXIMUM_FONT_SIZE, PreferencesDefaultValues.DEFAULT_WIDGETS_FONT_SIZE)
        }
    }
}
