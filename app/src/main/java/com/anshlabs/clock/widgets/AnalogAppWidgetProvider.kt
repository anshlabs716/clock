/*
 * Copyright (C) 2009 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.SharedPreferences
import android.graphics.drawable.Icon
import androidx.annotation.Keep
import com.anshlabs.clock.R
import com.anshlabs.clock.data.WidgetDAO
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.settings.PreferencesDefaultValues.ANALOG_WIDGET_CLOCK_DIAL_FLOWER
import com.anshlabs.clock.settings.PreferencesDefaultValues.ANALOG_WIDGET_CLOCK_DIAL_SUN
import com.anshlabs.clock.settings.PreferencesDefaultValues.ANALOG_WIDGET_CLOCK_DIAL_WITHOUT_NUMBERS
import com.anshlabs.clock.settings.PreferencesDefaultValues.ANALOG_WIDGET_CLOCK_DIAL_WITH_NUMBERS
import com.anshlabs.clock.settings.PreferencesDefaultValues.ANALOG_WIDGET_CLOCK_DIAL_WITH_ROMAN_NUMBERS
import com.anshlabs.clock.settings.PreferencesDefaultValues.CLOCK_SECOND_HAND_LOLLIPOP
import com.anshlabs.clock.settings.PreferencesDefaultValues.CLOCK_SECOND_HAND_VINTAGE

/**
 * Simple widget to show an analog clock (with or without the second hand for Android12+).
 */
class AnalogAppWidgetProvider : BaseAnalogAppWidgetProvider() {

    override fun getLayoutId(prefs: SharedPreferences): Int {
        if (SdkUtils.isAtLeastAndroid12()) {
            return R.layout.appwidget_analog_default
        }

        return when (WidgetDAO.getAnalogWidgetClockDial(prefs)) {
            ANALOG_WIDGET_CLOCK_DIAL_WITH_NUMBERS -> R.layout.appwidget_analog_dial_with_number
            ANALOG_WIDGET_CLOCK_DIAL_WITHOUT_NUMBERS -> R.layout.appwidget_analog_dial_without_number
            ANALOG_WIDGET_CLOCK_DIAL_WITH_ROMAN_NUMBERS -> R.layout.appwidget_analog_dial_with_roman_numbers
            ANALOG_WIDGET_CLOCK_DIAL_SUN -> R.layout.appwidget_analog_dial_sun
            ANALOG_WIDGET_CLOCK_DIAL_FLOWER -> R.layout.appwidget_analog_dial_flower
            else -> R.layout.appwidget_analog_default
        }
    }

    override fun getWidgetViewId(): Int {
        return R.id.analogAppwidget
    }

    override fun getDialIcon(context: Context, prefs: SharedPreferences): Icon {
        return when (WidgetDAO.getAnalogWidgetClockDial(prefs)) {
            ANALOG_WIDGET_CLOCK_DIAL_WITH_NUMBERS -> Icon.createWithResource(context, R.drawable.analog_clock_dial_with_numbers)
            ANALOG_WIDGET_CLOCK_DIAL_WITHOUT_NUMBERS -> Icon.createWithResource(context, R.drawable.analog_clock_dial_without_numbers)
            ANALOG_WIDGET_CLOCK_DIAL_WITH_ROMAN_NUMBERS -> Icon.createWithResource(context, R.drawable.analog_clock_dial_with_roman_numbers)
            ANALOG_WIDGET_CLOCK_DIAL_SUN -> Icon.createWithResource(context, R.drawable.analog_clock_dial_sun)
            ANALOG_WIDGET_CLOCK_DIAL_FLOWER -> Icon.createWithResource(context, R.drawable.analog_clock_dial_flower)
            else -> Icon.createWithResource(context, R.drawable.analog_clock_dial)
        }
    }

    override fun getHourHandIcon(context: Context, prefs: SharedPreferences): Icon {
        return when (WidgetDAO.getAnalogWidgetClockDial(prefs)) {
            ANALOG_WIDGET_CLOCK_DIAL_SUN, ANALOG_WIDGET_CLOCK_DIAL_FLOWER ->
                Icon.createWithResource(context, R.drawable.analog_clock_hour_rounded)
            ANALOG_WIDGET_CLOCK_DIAL_WITH_ROMAN_NUMBERS -> Icon.createWithResource(context, R.drawable.analog_clock_roman_hour)
            else -> Icon.createWithResource(context, R.drawable.analog_clock_hour)
        }
    }

    override fun getMinuteHandIcon(context: Context, prefs: SharedPreferences): Icon {
        return when (WidgetDAO.getAnalogWidgetClockDial(prefs)) {
            ANALOG_WIDGET_CLOCK_DIAL_SUN, ANALOG_WIDGET_CLOCK_DIAL_FLOWER ->
                Icon.createWithResource(context, R.drawable.analog_clock_minute_rounded)
            ANALOG_WIDGET_CLOCK_DIAL_WITH_ROMAN_NUMBERS -> Icon.createWithResource(context, R.drawable.analog_clock_roman_minute)
            else -> Icon.createWithResource(context, R.drawable.analog_clock_minute)
        }
    }

    override fun getSecondHandIcon(context: Context, prefs: SharedPreferences): Icon {
        val clockDial = WidgetDAO.getAnalogWidgetClockDial(prefs)

        if (clockDial == ANALOG_WIDGET_CLOCK_DIAL_SUN || clockDial == ANALOG_WIDGET_CLOCK_DIAL_FLOWER) {
            return Icon.createWithResource(context, R.drawable.analog_clock_second_circle)
        } else {
            return when (WidgetDAO.getAnalogWidgetClockSecondHand(prefs)) {
                CLOCK_SECOND_HAND_VINTAGE -> Icon.createWithResource(context, R.drawable.analog_clock_second_vintage)
                CLOCK_SECOND_HAND_LOLLIPOP -> Icon.createWithResource(context, R.drawable.analog_clock_second_lollipop)
                else -> Icon.createWithResource(context, R.drawable.analog_clock_second)
            }
        }
    }

    override fun isSecondHandDisplayed(prefs: SharedPreferences): Boolean {
        return WidgetDAO.isSecondHandDisplayedOnAnalogWidget(prefs)
    }

    override fun applyDialColor(dialIcon: Icon, prefs: SharedPreferences) {
        if (!WidgetDAO.isAnalogWidgetDefaultDialColor(prefs)) {
            dialIcon.setTint(WidgetDAO.getAnalogWidgetDialColor(prefs))
        }
    }

    override fun applyHourHandColor(hourHandIcon: Icon, prefs: SharedPreferences) {
        if (!WidgetDAO.isAnalogWidgetDefaultHourHandColor(prefs)) {
            hourHandIcon.setTint(WidgetDAO.getAnalogWidgetHourHandColor(prefs))
        }
    }

    override fun applyMinuteHandColor(minuteHandIcon: Icon, prefs: SharedPreferences) {
        if (!WidgetDAO.isAnalogWidgetDefaultMinuteHandColor(prefs)) {
            minuteHandIcon.setTint(WidgetDAO.getAnalogWidgetMinuteHandColor(prefs))
        }
    }

    override fun applySecondHandColor(secondHandIcon: Icon, prefs: SharedPreferences) {
        if (!WidgetDAO.isAnalogWidgetDefaultSecondHandColor(prefs)) {
            secondHandIcon.setTint(WidgetDAO.getAnalogWidgetSecondHandColor(prefs))
        }
    }

    companion object {
        @Keep
        @JvmStatic
        fun updateAppWidget(context: Context, wm: AppWidgetManager, widgetId: Int) {
            AnalogAppWidgetProvider().updateAnalogWidget(context, wm, widgetId)
        }
    }
}
