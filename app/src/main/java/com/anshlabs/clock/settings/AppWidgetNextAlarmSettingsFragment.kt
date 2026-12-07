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
import com.anshlabs.clock.settings.PreferencesKeys.KEY_NEXT_ALARM_WIDGET_APPLY_HORIZONTAL_PADDING
import com.anshlabs.clock.settings.PreferencesKeys.KEY_NEXT_ALARM_WIDGET_BACKGROUND_CORNER_RADIUS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_NEXT_ALARM_WIDGET_CUSTOMIZE_BACKGROUND_CORNER_RADIUS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_NEXT_ALARM_WIDGET_CUSTOM_ALARM_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_NEXT_ALARM_WIDGET_CUSTOM_ALARM_TITLE_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_NEXT_ALARM_WIDGET_CUSTOM_BACKGROUND_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_NEXT_ALARM_WIDGET_CUSTOM_TITLE_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_NEXT_ALARM_WIDGET_DEFAULT_ALARM_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_NEXT_ALARM_WIDGET_DEFAULT_ALARM_TITLE_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_NEXT_ALARM_WIDGET_DEFAULT_BACKGROUND_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_NEXT_ALARM_WIDGET_DEFAULT_TITLE_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_NEXT_ALARM_WIDGET_DISPLAY_BACKGROUND
import com.anshlabs.clock.settings.PreferencesKeys.KEY_NEXT_ALARM_WIDGET_DISPLAY_TEXT_SHADOW
import com.anshlabs.clock.settings.PreferencesKeys.KEY_NEXT_ALARM_WIDGET_DISPLAY_TEXT_UPPERCASE
import com.anshlabs.clock.settings.custompreference.ColorPickerPreference
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.Utils
import com.anshlabs.clock.utils.WidgetUtils
import com.anshlabs.clock.widgets.NextAlarmAppWidgetProvider

import android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID
import android.appwidget.AppWidgetManager.INVALID_APPWIDGET_ID

class AppWidgetNextAlarmSettingsFragment : BaseSettingsScreenFragment(), Preference.OnPreferenceChangeListener {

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
    var mApplyHorizontalPaddingPref: SwitchPreferenceCompat? = null

    @JvmField
    var mDefaultBackgroundColorPref: SwitchPreferenceCompat? = null

    @JvmField
    var mCustomBackgroundColorPref: ColorPickerPreference? = null

    @JvmField
    var mDefaultTitleColorPref: SwitchPreferenceCompat? = null

    @JvmField
    var mCustomTitleColorPref: ColorPickerPreference? = null

    @JvmField
    var mDefaultAlarmTitleColorPref: SwitchPreferenceCompat? = null

    @JvmField
    var mCustomAlarmTitleColorPref: ColorPickerPreference? = null

    @JvmField
    var mDefaultAlarmColorPref: SwitchPreferenceCompat? = null

    @JvmField
    var mCustomAlarmColorPref: ColorPickerPreference? = null

    override fun getFragmentTitle(): String {
        return getString(R.string.next_alarm_widget)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        addPreferencesFromResource(R.xml.settings_customize_next_alarm_widget)

        mDisplayTextUppercasePref = findPreference(KEY_NEXT_ALARM_WIDGET_DISPLAY_TEXT_UPPERCASE)
        mDisplayTextShadowPref = findPreference(KEY_NEXT_ALARM_WIDGET_DISPLAY_TEXT_SHADOW)
        mShowBackgroundOnDigitalWidgetPref = findPreference(KEY_NEXT_ALARM_WIDGET_DISPLAY_BACKGROUND)
        mCustomizeBackgroundCornerRadiusPref = findPreference(KEY_NEXT_ALARM_WIDGET_CUSTOMIZE_BACKGROUND_CORNER_RADIUS)
        mApplyHorizontalPaddingPref = findPreference(KEY_NEXT_ALARM_WIDGET_APPLY_HORIZONTAL_PADDING)
        mDefaultBackgroundColorPref = findPreference(KEY_NEXT_ALARM_WIDGET_DEFAULT_BACKGROUND_COLOR)
        mCustomBackgroundColorPref = findPreference(KEY_NEXT_ALARM_WIDGET_CUSTOM_BACKGROUND_COLOR)
        mDefaultTitleColorPref = findPreference(KEY_NEXT_ALARM_WIDGET_DEFAULT_TITLE_COLOR)
        mCustomTitleColorPref = findPreference(KEY_NEXT_ALARM_WIDGET_CUSTOM_TITLE_COLOR)
        mDefaultAlarmTitleColorPref = findPreference(KEY_NEXT_ALARM_WIDGET_DEFAULT_ALARM_TITLE_COLOR)
        mCustomAlarmTitleColorPref = findPreference(KEY_NEXT_ALARM_WIDGET_CUSTOM_ALARM_TITLE_COLOR)
        mDefaultAlarmColorPref = findPreference(KEY_NEXT_ALARM_WIDGET_DEFAULT_ALARM_COLOR)
        mCustomAlarmColorPref = findPreference(KEY_NEXT_ALARM_WIDGET_CUSTOM_ALARM_COLOR)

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

        updateNextAlarmWidget()
    }

    override fun onPreferenceChange(pref: Preference, newValue: Any): Boolean {
        when (pref.key) {
            KEY_NEXT_ALARM_WIDGET_DISPLAY_BACKGROUND,
            KEY_NEXT_ALARM_WIDGET_CUSTOMIZE_BACKGROUND_CORNER_RADIUS,
            KEY_NEXT_ALARM_WIDGET_DISPLAY_TEXT_UPPERCASE,
            KEY_NEXT_ALARM_WIDGET_DISPLAY_TEXT_SHADOW,
            KEY_NEXT_ALARM_WIDGET_APPLY_HORIZONTAL_PADDING,
            KEY_NEXT_ALARM_WIDGET_DEFAULT_BACKGROUND_COLOR,
            KEY_NEXT_ALARM_WIDGET_DEFAULT_TITLE_COLOR,
            KEY_NEXT_ALARM_WIDGET_DEFAULT_ALARM_TITLE_COLOR,
            KEY_NEXT_ALARM_WIDGET_DEFAULT_ALARM_COLOR ->
                Utils.performHapticFeedback(view, isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)
        }

        WidgetUtils.scheduleWidgetUpdate(requireContext(), NextAlarmAppWidgetProvider::class.java)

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
            KEY_NEXT_ALARM_WIDGET_CUSTOMIZE_BACKGROUND_CORNER_RADIUS -> if (SdkUtils.isAtLeastAndroid12())
                mShowBackgroundOnDigitalWidgetPref!!.isChecked
            else
                (mShowBackgroundOnDigitalWidgetPref!!.isChecked && !mDefaultBackgroundColorPref!!.isChecked)

            KEY_NEXT_ALARM_WIDGET_BACKGROUND_CORNER_RADIUS -> if (SdkUtils.isAtLeastAndroid12())
                (mShowBackgroundOnDigitalWidgetPref!!.isChecked && mCustomizeBackgroundCornerRadiusPref!!.isChecked)
            else
                (mShowBackgroundOnDigitalWidgetPref!!.isChecked && !mDefaultBackgroundColorPref!!.isChecked
                    && mCustomizeBackgroundCornerRadiusPref!!.isChecked)

            KEY_NEXT_ALARM_WIDGET_DEFAULT_BACKGROUND_COLOR -> mShowBackgroundOnDigitalWidgetPref!!.isChecked

            KEY_NEXT_ALARM_WIDGET_CUSTOM_BACKGROUND_COLOR -> mShowBackgroundOnDigitalWidgetPref!!.isChecked
                && !mDefaultBackgroundColorPref!!.isChecked

            KEY_NEXT_ALARM_WIDGET_CUSTOM_TITLE_COLOR -> !mDefaultTitleColorPref!!.isChecked

            KEY_NEXT_ALARM_WIDGET_CUSTOM_ALARM_TITLE_COLOR -> !mDefaultAlarmTitleColorPref!!.isChecked

            KEY_NEXT_ALARM_WIDGET_CUSTOM_ALARM_COLOR -> !mDefaultAlarmColorPref!!.isChecked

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

        mApplyHorizontalPaddingPref!!.setOnPreferenceChangeListener(this)

        mDefaultBackgroundColorPref!!.setOnPreferenceChangeListener(this)

        mCustomBackgroundColorPref!!.setOnPreferenceChangeListener(this)

        mDefaultTitleColorPref!!.setOnPreferenceChangeListener(this)

        mCustomTitleColorPref!!.setOnPreferenceChangeListener(this)

        mDefaultAlarmTitleColorPref!!.setOnPreferenceChangeListener(this)

        mCustomAlarmTitleColorPref!!.setOnPreferenceChangeListener(this)

        mDefaultAlarmColorPref!!.setOnPreferenceChangeListener(this)

        mCustomAlarmColorPref!!.setOnPreferenceChangeListener(this)
    }

    private fun saveCheckedPreferenceStates() {
        mDisplayTextUppercasePref!!.isChecked = WidgetDAO.isTextUppercaseDisplayedOnNextAlarmWidget(getPrefs())
        mDisplayTextShadowPref!!.isChecked = WidgetDAO.isTextShadowDisplayedOnNextAlarmWidget(getPrefs())
        mShowBackgroundOnDigitalWidgetPref!!.isChecked = WidgetDAO.isBackgroundDisplayedOnNextAlarmWidget(getPrefs())
        mCustomizeBackgroundCornerRadiusPref!!.isChecked = WidgetDAO.isNextAlarmWidgetBackgroundCornerRadiusCustomizable(getPrefs())
        mApplyHorizontalPaddingPref!!.isChecked = WidgetDAO.isNextAlarmWidgetHorizontalPaddingApplied(getPrefs())
        mDefaultBackgroundColorPref!!.isChecked = WidgetDAO.isNextAlarmWidgetDefaultBackgroundColor(getPrefs())
        mDefaultTitleColorPref!!.isChecked = WidgetDAO.isNextAlarmWidgetDefaultTitleColor(getPrefs())
        mDefaultAlarmTitleColorPref!!.isChecked = WidgetDAO.isNextAlarmWidgetDefaultAlarmTitleColor(getPrefs())
        mDefaultAlarmColorPref!!.isChecked = WidgetDAO.isNextAlarmWidgetDefaultAlarmColor(getPrefs())
    }

    private fun updateNextAlarmWidget() {
        val wm = AppWidgetManager.getInstance(requireContext())
        NextAlarmAppWidgetProvider.updateAppWidget(requireContext(), wm, mAppWidgetId)

        val result = Intent()
        result.putExtra(EXTRA_APPWIDGET_ID, mAppWidgetId)
        requireActivity().setResult(Activity.RESULT_OK, result)
    }
}
