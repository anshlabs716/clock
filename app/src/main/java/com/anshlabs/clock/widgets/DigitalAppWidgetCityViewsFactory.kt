// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.widgets

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import com.anshlabs.clock.R
import com.anshlabs.clock.data.WidgetDAO

/**
 * This factory produces entries in the world cities list view displayed at the bottom of the
 * digital widget. Each row is composed of two world cities located side-by-side.
 */
class DigitalAppWidgetCityViewsFactory(context: Context, intent: Intent) :
    BaseDigitalAppWidgetCityViewsFactory(context, intent) {

    override fun getLayoutId(): Int {
        return R.layout.world_clock_remote_list_item
    }

    override fun getCityViewId(): Int {
        return R.id.widgetItem
    }

    override fun getLeftClockWithShadowId(): Int {
        return R.id.leftClock
    }

    override fun getLeftClockForCustomColorId(): Int {
        return R.id.leftClockForCustomColor
    }

    override fun getLeftClockNoShadowId(): Int {
        return R.id.leftClockNoShadow
    }

    override fun getLeftClockNoShadowForCustomColorId(): Int {
        return R.id.leftClockNoShadowForCustomColor
    }

    override fun getLeftCityNameWithShadowId(): Int {
        return R.id.cityNameLeft
    }

    override fun getLeftCityNameForCustomColorId(): Int {
        return R.id.cityNameLeftForCustomColor
    }

    override fun getLeftCityNameNoShadowId(): Int {
        return R.id.cityNameLeftNoShadow
    }

    override fun getLeftCityNameNoShadowForCustomColorId(): Int {
        return R.id.cityNameLeftNoShadowForCustomColor
    }

    override fun getLeftCityDayWithShadowId(): Int {
        return R.id.cityDayLeft
    }

    override fun getLeftCityDayForCustomColorId(): Int {
        return R.id.cityDayLeftForCustomColor
    }

    override fun getLeftCityDayNoShadowId(): Int {
        return R.id.cityDayLeftNoShadow
    }

    override fun getLeftCityDayNoShadowForCustomColorId(): Int {
        return R.id.cityDayLeftNoShadowForCustomColor
    }

    override fun getLeftCityNoteWithShadowId(): Int {
        return R.id.cityNoteLeft
    }

    override fun getLeftCityNoteForCustomColorId(): Int {
        return R.id.cityNoteLeftForCustomColor
    }

    override fun getLeftCityNoteNoShadowId(): Int {
        return R.id.cityNoteLeftNoShadow
    }

    override fun getLeftCityNoteNoShadowForCustomColorId(): Int {
        return R.id.cityNoteLeftNoShadowForCustomColor
    }

    override fun getRightClockWithShadowId(): Int {
        return R.id.rightClock
    }

    override fun getRightClockForCustomColorId(): Int {
        return R.id.rightClockForCustomColor
    }

    override fun getRightClockNoShadowId(): Int {
        return R.id.rightClockNoShadow
    }

    override fun getRightClockNoShadowForCustomColorId(): Int {
        return R.id.rightClockNoShadowForCustomColor
    }

    override fun getRightCityNameWithShadowId(): Int {
        return R.id.cityNameRight
    }

    override fun getRightCityNameForCustomColorId(): Int {
        return R.id.cityNameRightForCustomColor
    }

    override fun getRightCityNameNoShadowId(): Int {
        return R.id.cityNameRightNoShadow
    }

    override fun getRightCityNameNoShadowForCustomColorId(): Int {
        return R.id.cityNameRightNoShadowForCustomColor
    }

    override fun getRightCityDayWithShadowId(): Int {
        return R.id.cityDayRight
    }

    override fun getRightCityDayForCustomColorId(): Int {
        return R.id.cityDayRightForCustomColor
    }

    override fun getRightCityDayNoShadowId(): Int {
        return R.id.cityDayRightNoShadow
    }

    override fun getRightCityDayNoShadowForCustomColorId(): Int {
        return R.id.cityDayRightNoShadowForCustomColor
    }

    override fun getRightCityNoteWithShadowId(): Int {
        return R.id.cityNoteRight
    }

    override fun getRightCityNoteForCustomColorId(): Int {
        return R.id.cityNoteRightForCustomColor
    }

    override fun getRightCityNoteNoShadowId(): Int {
        return R.id.cityNoteRightNoShadow
    }

    override fun getRightCityNoteNoShadowForCustomColorId(): Int {
        return R.id.cityNoteRightNoShadowForCustomColor
    }

    override fun getCitySpacerId(): Int {
        return R.id.citySpacer
    }

    override fun isTextUppercaseDisplayed(prefs: SharedPreferences): Boolean {
        return WidgetDAO.isTextUppercaseDisplayedOnDigitalWidget(prefs)
    }

    override fun isTextShadowDisplayed(prefs: SharedPreferences): Boolean {
        return WidgetDAO.isTextShadowDisplayedOnDigitalWidget(prefs)
    }

    override fun isDefaultCityClockColor(prefs: SharedPreferences): Boolean {
        return WidgetDAO.isDigitalWidgetDefaultCityClockColor(prefs)
    }

    override fun getCityClockColor(prefs: SharedPreferences): Int {
        return WidgetDAO.getDigitalWidgetCustomCityClockColor(prefs)
    }

    override fun isCityFlagEnabled(prefs: SharedPreferences): Boolean {
        return WidgetDAO.isCityFlagEnabled(prefs)
    }

    override fun isDefaultCityNameColor(prefs: SharedPreferences): Boolean {
        return WidgetDAO.isDigitalWidgetDefaultCityNameColor(prefs)
    }

    override fun getCityNameColor(prefs: SharedPreferences): Int {
        return WidgetDAO.getDigitalWidgetCustomCityNameColor(prefs)
    }

    override fun isDefaultCityNoteColor(prefs: SharedPreferences): Boolean {
        return WidgetDAO.isDigitalWidgetDefaultCityNoteColor(prefs)
    }

    override fun getCityNoteColor(prefs: SharedPreferences): Int {
        return WidgetDAO.getDigitalWidgetCustomCityNoteColor(prefs)
    }
}
