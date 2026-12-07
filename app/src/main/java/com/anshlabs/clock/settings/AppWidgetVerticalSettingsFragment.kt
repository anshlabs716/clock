// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle

import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat

import com.anshlabs.clock.R
import com.anshlabs.clock.base.BaseSettingsScreenFragment
import com.anshlabs.clock.data.WidgetDAO
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VERTICAL_WIDGET_APPLY_HORIZONTAL_PADDING
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VERTICAL_WIDGET_BACKGROUND_CORNER_RADIUS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VERTICAL_WIDGET_CUSTOMIZE_BACKGROUND_CORNER_RADIUS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VERTICAL_WIDGET_CUSTOM_BACKGROUND_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VERTICAL_WIDGET_CUSTOM_DATE_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VERTICAL_WIDGET_CUSTOM_HOURS_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VERTICAL_WIDGET_CUSTOM_MINUTES_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VERTICAL_WIDGET_CUSTOM_NEXT_ALARM_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VERTICAL_WIDGET_DEFAULT_BACKGROUND_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VERTICAL_WIDGET_DEFAULT_DATE_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VERTICAL_WIDGET_DEFAULT_HOURS_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VERTICAL_WIDGET_DEFAULT_MINUTES_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VERTICAL_WIDGET_DEFAULT_NEXT_ALARM_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VERTICAL_WIDGET_DISPLAY_BACKGROUND
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VERTICAL_WIDGET_DISPLAY_DATE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VERTICAL_WIDGET_DISPLAY_NEXT_ALARM
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VERTICAL_WIDGET_DISPLAY_TEXT_SHADOW
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VERTICAL_WIDGET_DISPLAY_TEXT_UPPERCASE
import com.anshlabs.clock.settings.custompreference.ColorPickerPreference
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.Utils
import com.anshlabs.clock.utils.WidgetUtils
import com.anshlabs.clock.widgets.VerticalAppWidgetProvider

import android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID
import android.appwidget.AppWidgetManager.INVALID_APPWIDGET_ID

class AppWidgetVerticalSettingsFragment : BaseSettingsScreenFragment(), Preference.OnPreferenceChangeListener {

    private var mAppWidgetId = INVALID_APPWIDGET_ID

    @JvmField
    var mDisplayTextUppercasePref: SwitchPreferenceCompat? = null

    @JvmField
    var mDisplayTextShadowPref: SwitchPreferenceCompat? = null

    @JvmField
    var mShowBackgroundOnDigitalWidgetPref: SwitchPreferenceCompat? = null

    @JvmField
    var mCustomizeBackgroundCornerRadiusPref: SwitchPreferenceCompat? = null

    @JvmField
    var mDisplayDatePref: SwitchPreferenceCompat? = null

    @JvmField
    var mDisplayNextAlarmPref: SwitchPreferenceCompat? = null

    @JvmField
    var mApplyHorizontalPaddingPref: SwitchPreferenceCompat? = null

    @JvmField
    var mDefaultBackgroundColorPref: SwitchPreferenceCompat? = null

    @JvmField
    var mCustomBackgroundColorPref: ColorPickerPreference? = null

    @JvmField
    var mDefaultHoursColorPref: SwitchPreferenceCompat? = null

    @JvmField
    var mCustomHoursColorPref: ColorPickerPreference? = null

    @JvmField
    var mDefaultMinutesColorPref: SwitchPreferenceCompat? = null

    @JvmField
    var mCustomMinutesColorPref: ColorPickerPreference? = null

    @JvmField
    var mDefaultDateColorPref: SwitchPreferenceCompat? = null

    @JvmField
    var mCustomDateColorPref: ColorPickerPreference? = null

    @JvmField
    var mDefaultNextAlarmColorPref: SwitchPreferenceCompat? = null

    @JvmField
    var mCustomNextAlarmColorPref: ColorPickerPreference? = null

    override fun getFragmentTitle(): String {
        return getString(R.string.vertical_widget)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        addPreferencesFromResource(R.xml.settings_customize_vertical_widget)

        mDisplayTextUppercasePref = findPreference(KEY_VERTICAL_WIDGET_DISPLAY_TEXT_UPPERCASE)
        mDisplayTextShadowPref = findPreference(KEY_VERTICAL_WIDGET_DISPLAY_TEXT_SHADOW)
        mShowBackgroundOnDigitalWidgetPref = findPreference(KEY_VERTICAL_WIDGET_DISPLAY_BACKGROUND)
        mCustomizeBackgroundCornerRadiusPref = findPreference(KEY_VERTICAL_WIDGET_CUSTOMIZE_BACKGROUND_CORNER_RADIUS)
        mDisplayDatePref = findPreference(KEY_VERTICAL_WIDGET_DISPLAY_DATE)
        mDisplayNextAlarmPref = findPreference(KEY_VERTICAL_WIDGET_DISPLAY_NEXT_ALARM)
        mApplyHorizontalPaddingPref = findPreference(KEY_VERTICAL_WIDGET_APPLY_HORIZONTAL_PADDING)
        mDefaultBackgroundColorPref = findPreference(KEY_VERTICAL_WIDGET_DEFAULT_BACKGROUND_COLOR)
        mCustomBackgroundColorPref = findPreference(KEY_VERTICAL_WIDGET_CUSTOM_BACKGROUND_COLOR)
        mDefaultHoursColorPref = findPreference(KEY_VERTICAL_WIDGET_DEFAULT_HOURS_COLOR)
        mCustomHoursColorPref = findPreference(KEY_VERTICAL_WIDGET_CUSTOM_HOURS_COLOR)
        mDefaultMinutesColorPref = findPreference(KEY_VERTICAL_WIDGET_DEFAULT_MINUTES_COLOR)
        mCustomMinutesColorPref = findPreference(KEY_VERTICAL_WIDGET_CUSTOM_MINUTES_COLOR)
        mDefaultDateColorPref = findPreference(KEY_VERTICAL_WIDGET_DEFAULT_DATE_COLOR)
        mCustomDateColorPref = findPreference(KEY_VERTICAL_WIDGET_CUSTOM_DATE_COLOR)
        mDefaultNextAlarmColorPref = findPreference(KEY_VERTICAL_WIDGET_DEFAULT_NEXT_ALARM_COLOR)
        mCustomNextAlarmColorPref = findPreference(KEY_VERTICAL_WIDGET_CUSTOM_NEXT_ALARM_COLOR)

        setupPreferences()

        WidgetUtils.addFinishOnBackPressedIfLaunchedFromWidget(this)

        requireActivity().setResult(Activity.RESULT_CANCELED)

        val intent = requireActivity().intent
        if (intent != null) {
            val extras = intent.extras
            if (extras != null) {
                mAppWidgetId = extras.getInt(EXTRA_APPWIDGET_ID, INVALID_APPWIDGET_ID)
            }
        }

        onRefreshPreferencesState()
    }

    override fun onResume() {
        super.onResume()

        updateVerticalDigitalWidget()
    }

    override fun onPreferenceChange(pref: Preference, newValue: Any): Boolean {
        when (pref.key) {
            KEY_VERTICAL_WIDGET_DISPLAY_BACKGROUND, KEY_VERTICAL_WIDGET_CUSTOMIZE_BACKGROUND_CORNER_RADIUS,
            KEY_VERTICAL_WIDGET_DISPLAY_DATE, KEY_VERTICAL_WIDGET_DISPLAY_NEXT_ALARM, KEY_VERTICAL_WIDGET_DISPLAY_TEXT_UPPERCASE,
            KEY_VERTICAL_WIDGET_DISPLAY_TEXT_SHADOW, KEY_VERTICAL_WIDGET_APPLY_HORIZONTAL_PADDING,
            KEY_VERTICAL_WIDGET_DEFAULT_BACKGROUND_COLOR, KEY_VERTICAL_WIDGET_DEFAULT_HOURS_COLOR,
            KEY_VERTICAL_WIDGET_DEFAULT_MINUTES_COLOR, KEY_VERTICAL_WIDGET_DEFAULT_DATE_COLOR,
            KEY_VERTICAL_WIDGET_DEFAULT_NEXT_ALARM_COLOR ->
                Utils.performHapticFeedback(view, isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)
        }

        WidgetUtils.scheduleWidgetUpdate(requireContext(), VerticalAppWidgetProvider::class.java)

        blockSearchResetForAWhile()

        if (view != null) {
            view!!.post {
                if (isAdded) {
                    invalidatePreferencesVisibility()
                }
            }
        }

        return true
    }

    override fun isPreferenceVisible(pref: Preference, key: String): Boolean {
        return when (key) {
            KEY_VERTICAL_WIDGET_CUSTOMIZE_BACKGROUND_CORNER_RADIUS -> if (SdkUtils.isAtLeastAndroid12())
                mShowBackgroundOnDigitalWidgetPref!!.isChecked
            else
                (mShowBackgroundOnDigitalWidgetPref!!.isChecked && !mDefaultBackgroundColorPref!!.isChecked)

            KEY_VERTICAL_WIDGET_BACKGROUND_CORNER_RADIUS -> if (SdkUtils.isAtLeastAndroid12())
                (mShowBackgroundOnDigitalWidgetPref!!.isChecked && mCustomizeBackgroundCornerRadiusPref!!.isChecked)
            else
                (mShowBackgroundOnDigitalWidgetPref!!.isChecked && !mDefaultBackgroundColorPref!!.isChecked
                    && mCustomizeBackgroundCornerRadiusPref!!.isChecked)

            KEY_VERTICAL_WIDGET_DEFAULT_BACKGROUND_COLOR -> mShowBackgroundOnDigitalWidgetPref!!.isChecked

            KEY_VERTICAL_WIDGET_CUSTOM_BACKGROUND_COLOR -> mShowBackgroundOnDigitalWidgetPref!!.isChecked
                && !mDefaultBackgroundColorPref!!.isChecked

            KEY_VERTICAL_WIDGET_CUSTOM_HOURS_COLOR -> !mDefaultHoursColorPref!!.isChecked

            KEY_VERTICAL_WIDGET_CUSTOM_MINUTES_COLOR -> !mDefaultMinutesColorPref!!.isChecked

            KEY_VERTICAL_WIDGET_DEFAULT_DATE_COLOR -> mDisplayDatePref!!.isChecked

            KEY_VERTICAL_WIDGET_CUSTOM_DATE_COLOR -> mDisplayDatePref!!.isChecked && !mDefaultDateColorPref!!.isChecked

            KEY_VERTICAL_WIDGET_DEFAULT_NEXT_ALARM_COLOR -> mDisplayNextAlarmPref!!.isChecked

            KEY_VERTICAL_WIDGET_CUSTOM_NEXT_ALARM_COLOR -> mDisplayNextAlarmPref!!.isChecked
                && !mDefaultNextAlarmColorPref!!.isChecked

            else -> super.isPreferenceVisible(pref, key)
        }
    }

    override fun onRefreshPreferencesState() {
        saveCheckedPreferenceStates()
        invalidatePreferencesVisibility()
    }

    private fun setupPreferences() {
        mDisplayTextUppercasePref!!.setOnPreferenceChangeListener(this)

        mDisplayTextShadowPref!!.setOnPreferenceChangeListener(this)

        mShowBackgroundOnDigitalWidgetPref!!.setOnPreferenceChangeListener(this)

        mCustomizeBackgroundCornerRadiusPref!!.setOnPreferenceChangeListener(this)

        mDisplayDatePref!!.setOnPreferenceChangeListener(this)

        mDisplayNextAlarmPref!!.setOnPreferenceChangeListener(this)

        mApplyHorizontalPaddingPref!!.setOnPreferenceChangeListener(this)

        mDefaultBackgroundColorPref!!.setOnPreferenceChangeListener(this)

        mCustomBackgroundColorPref!!.setOnPreferenceChangeListener(this)

        mDefaultHoursColorPref!!.setOnPreferenceChangeListener(this)

        mCustomHoursColorPref!!.setOnPreferenceChangeListener(this)

        mDefaultMinutesColorPref!!.setOnPreferenceChangeListener(this)

        mCustomMinutesColorPref!!.setOnPreferenceChangeListener(this)

        mDefaultDateColorPref!!.setOnPreferenceChangeListener(this)

        mCustomDateColorPref!!.setOnPreferenceChangeListener(this)

        mDefaultNextAlarmColorPref!!.setOnPreferenceChangeListener(this)

        mCustomNextAlarmColorPref!!.setOnPreferenceChangeListener(this)
    }

    private fun saveCheckedPreferenceStates() {
        mDisplayTextUppercasePref!!.isChecked = WidgetDAO.isTextUppercaseDisplayedOnVerticalWidget(getPrefs())
        mDisplayTextShadowPref!!.isChecked = WidgetDAO.isTextShadowDisplayedOnVerticalWidget(getPrefs())
        mShowBackgroundOnDigitalWidgetPref!!.isChecked = WidgetDAO.isBackgroundDisplayedOnVerticalWidget(getPrefs())
        mCustomizeBackgroundCornerRadiusPref!!.isChecked = WidgetDAO.isVerticalWidgetBackgroundCornerRadiusCustomizable(getPrefs())
        mDisplayDatePref!!.isChecked = WidgetDAO.isDateDisplayedOnVerticalWidget(getPrefs())
        mDisplayNextAlarmPref!!.isChecked = WidgetDAO.isNextAlarmDisplayedOnVerticalWidget(getPrefs())
        mApplyHorizontalPaddingPref!!.isChecked = WidgetDAO.isVerticalWidgetHorizontalPaddingApplied(getPrefs())
        mDefaultBackgroundColorPref!!.isChecked = WidgetDAO.isVerticalWidgetDefaultBackgroundColor(getPrefs())
        mDefaultHoursColorPref!!.isChecked = WidgetDAO.isVerticalWidgetDefaultHoursColor(getPrefs())
        mDefaultMinutesColorPref!!.isChecked = WidgetDAO.isVerticalWidgetDefaultMinutesColor(getPrefs())
        mDefaultDateColorPref!!.isChecked = WidgetDAO.isVerticalWidgetDefaultDateColor(getPrefs())
        mDefaultNextAlarmColorPref!!.isChecked = WidgetDAO.isVerticalWidgetDefaultNextAlarmColor(getPrefs())
    }

    private fun updateVerticalDigitalWidget() {
        val wm = AppWidgetManager.getInstance(requireContext())
        VerticalAppWidgetProvider.updateAppWidget(requireContext(), wm, mAppWidgetId)

        val result = Intent()
        result.putExtra(EXTRA_APPWIDGET_ID, mAppWidgetId)
        requireActivity().setResult(Activity.RESULT_OK, result)
    }
}
