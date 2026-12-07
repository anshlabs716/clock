// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.text.format.DateFormat

import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat

import com.anshlabs.clock.R
import com.anshlabs.clock.base.BaseSettingsScreenFragment
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.data.WidgetDAO
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_APPLY_HORIZONTAL_PADDING
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_BACKGROUND_CORNER_RADIUS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_CUSTOMIZE_BACKGROUND_CORNER_RADIUS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_CUSTOM_CITY_CLOCK_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_CUSTOM_CITY_NAME_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_CUSTOM_CITY_NOTE_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_CUSTOM_CLOCK_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_CUSTOM_DATE_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_CUSTOM_NEXT_ALARM_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_CUSTOM_NEXT_ALARM_TITLE_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_CUSTOM_BACKGROUND_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_DEFAULT_BACKGROUND_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_DEFAULT_CITY_CLOCK_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_DEFAULT_CITY_NAME_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_DEFAULT_CITY_NOTE_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_DEFAULT_CLOCK_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_DEFAULT_DATE_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_DEFAULT_NEXT_ALARM_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_DEFAULT_NEXT_ALARM_TITLE_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_DISPLAY_BACKGROUND
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_DISPLAY_DATE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_DISPLAY_NEXT_ALARM
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_DISPLAY_NEXT_ALARM_TITLE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_DISPLAY_TEXT_SHADOW
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_DISPLAY_TEXT_UPPERCASE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_DISPLAY_TOP_DATE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_ENABLE_CITY_FLAG
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_HIDE_AM_PM
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_MAXIMUM_CLOCK_FONT_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_SECONDS_DISPLAYED
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_WORLD_CITIES_DISPLAYED
import com.anshlabs.clock.settings.custompreference.ColorPickerPreference
import com.anshlabs.clock.settings.custompreference.CustomSliderPreference
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.Utils
import com.anshlabs.clock.utils.WidgetUtils
import com.anshlabs.clock.widgets.DigitalAppWidgetProvider

import android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID
import android.appwidget.AppWidgetManager.INVALID_APPWIDGET_ID

class AppWidgetDigitalSettingsFragment : BaseSettingsScreenFragment(), Preference.OnPreferenceChangeListener {

    private var mAppWidgetId = INVALID_APPWIDGET_ID

    @JvmField
    var mDisplayTextUppercasePref: SwitchPreferenceCompat? = null

    @JvmField
    var mDisplayTextShadowPref: SwitchPreferenceCompat? = null

    @JvmField
    var mDisplaySecondsPref: SwitchPreferenceCompat? = null

    @JvmField
    var mHideAmPmPref: SwitchPreferenceCompat? = null

    @JvmField
    var mShowBackgroundOnDigitalWidgetPref: SwitchPreferenceCompat? = null

    @JvmField
    var mCustomizeBackgroundCornerRadiusPref: SwitchPreferenceCompat? = null

    @JvmField
    var mDisplayDatePref: SwitchPreferenceCompat? = null

    @JvmField
    var mDisplayTopDatePref: SwitchPreferenceCompat? = null

    @JvmField
    var mDisplayNextAlarmPref: SwitchPreferenceCompat? = null

    @JvmField
    var mDisplayNextAlarmTitlePref: SwitchPreferenceCompat? = null

    @JvmField
    var mShowCitiesOnDigitalWidgetPref: SwitchPreferenceCompat? = null

    @JvmField
    var mEnableCityFlagPref: SwitchPreferenceCompat? = null

    @JvmField
    var mApplyHorizontalPaddingPref: SwitchPreferenceCompat? = null

    @JvmField
    var mDefaultBackgroundColorPref: SwitchPreferenceCompat? = null

    @JvmField
    var mCustomBackgroundColorPref: ColorPickerPreference? = null

    @JvmField
    var mDefaultClockColorPref: SwitchPreferenceCompat? = null

    @JvmField
    var mCustomClockColorPref: ColorPickerPreference? = null

    @JvmField
    var mDefaultDateColorPref: SwitchPreferenceCompat? = null

    @JvmField
    var mCustomDateColorPref: ColorPickerPreference? = null

    @JvmField
    var mDefaultNextAlarmColorPref: SwitchPreferenceCompat? = null

    @JvmField
    var mCustomNextAlarmColorPref: ColorPickerPreference? = null

    @JvmField
    var mDefaultNextAlarmTitleColorPref: SwitchPreferenceCompat? = null

    @JvmField
    var mCustomNextAlarmTitleColorPref: ColorPickerPreference? = null

    @JvmField
    var mDefaultCityClockColorPref: SwitchPreferenceCompat? = null

    @JvmField
    var mCustomCityClockColorPref: ColorPickerPreference? = null

    @JvmField
    var mDefaultCityNameColorPref: SwitchPreferenceCompat? = null

    @JvmField
    var mCustomCityNameColorPref: ColorPickerPreference? = null

    @JvmField
    var mDefaultCityNoteColorPref: SwitchPreferenceCompat? = null

    @JvmField
    var mCustomCityNoteColorPref: ColorPickerPreference? = null

    @JvmField
    var mDigitalWidgetMaxClockFontSizePref: CustomSliderPreference? = null

    private var mCanShowCitiesCategory = false

    override fun getFragmentTitle(): String {
        return getString(R.string.digital_widget)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        addPreferencesFromResource(R.xml.settings_customize_digital_widget)

        mDisplayTextUppercasePref = findPreference(KEY_DIGITAL_WIDGET_DISPLAY_TEXT_UPPERCASE)
        mDisplayTextShadowPref = findPreference(KEY_DIGITAL_WIDGET_DISPLAY_TEXT_SHADOW)
        mDisplaySecondsPref = findPreference(KEY_DIGITAL_WIDGET_SECONDS_DISPLAYED)
        mHideAmPmPref = findPreference(KEY_DIGITAL_WIDGET_HIDE_AM_PM)
        mShowBackgroundOnDigitalWidgetPref = findPreference(KEY_DIGITAL_WIDGET_DISPLAY_BACKGROUND)
        mCustomizeBackgroundCornerRadiusPref = findPreference(KEY_DIGITAL_WIDGET_CUSTOMIZE_BACKGROUND_CORNER_RADIUS)
        mDisplayDatePref = findPreference(KEY_DIGITAL_WIDGET_DISPLAY_DATE)
        mDisplayTopDatePref = findPreference(KEY_DIGITAL_WIDGET_DISPLAY_TOP_DATE)
        mDisplayNextAlarmPref = findPreference(KEY_DIGITAL_WIDGET_DISPLAY_NEXT_ALARM)
        mDisplayNextAlarmTitlePref = findPreference(KEY_DIGITAL_WIDGET_DISPLAY_NEXT_ALARM_TITLE)
        mShowCitiesOnDigitalWidgetPref = findPreference(KEY_DIGITAL_WIDGET_WORLD_CITIES_DISPLAYED)
        mEnableCityFlagPref = findPreference(KEY_DIGITAL_WIDGET_ENABLE_CITY_FLAG)
        mApplyHorizontalPaddingPref = findPreference(KEY_DIGITAL_WIDGET_APPLY_HORIZONTAL_PADDING)
        mDefaultBackgroundColorPref = findPreference(KEY_DIGITAL_WIDGET_DEFAULT_BACKGROUND_COLOR)
        mCustomBackgroundColorPref = findPreference(KEY_DIGITAL_WIDGET_CUSTOM_BACKGROUND_COLOR)
        mDefaultClockColorPref = findPreference(KEY_DIGITAL_WIDGET_DEFAULT_CLOCK_COLOR)
        mCustomClockColorPref = findPreference(KEY_DIGITAL_WIDGET_CUSTOM_CLOCK_COLOR)
        mDefaultDateColorPref = findPreference(KEY_DIGITAL_WIDGET_DEFAULT_DATE_COLOR)
        mCustomDateColorPref = findPreference(KEY_DIGITAL_WIDGET_CUSTOM_DATE_COLOR)
        mDefaultNextAlarmColorPref = findPreference(KEY_DIGITAL_WIDGET_DEFAULT_NEXT_ALARM_COLOR)
        mCustomNextAlarmColorPref = findPreference(KEY_DIGITAL_WIDGET_CUSTOM_NEXT_ALARM_COLOR)
        mDefaultNextAlarmTitleColorPref = findPreference(KEY_DIGITAL_WIDGET_DEFAULT_NEXT_ALARM_TITLE_COLOR)
        mCustomNextAlarmTitleColorPref = findPreference(KEY_DIGITAL_WIDGET_CUSTOM_NEXT_ALARM_TITLE_COLOR)
        mDefaultCityClockColorPref = findPreference(KEY_DIGITAL_WIDGET_DEFAULT_CITY_CLOCK_COLOR)
        mCustomCityClockColorPref = findPreference(KEY_DIGITAL_WIDGET_CUSTOM_CITY_CLOCK_COLOR)
        mDefaultCityNameColorPref = findPreference(KEY_DIGITAL_WIDGET_DEFAULT_CITY_NAME_COLOR)
        mCustomCityNameColorPref = findPreference(KEY_DIGITAL_WIDGET_CUSTOM_CITY_NAME_COLOR)
        mDefaultCityNoteColorPref = findPreference(KEY_DIGITAL_WIDGET_DEFAULT_CITY_NOTE_COLOR)
        mCustomCityNoteColorPref = findPreference(KEY_DIGITAL_WIDGET_CUSTOM_CITY_NOTE_COLOR)
        mDigitalWidgetMaxClockFontSizePref = findPreference(KEY_DIGITAL_WIDGET_MAXIMUM_CLOCK_FONT_SIZE)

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

        updateDigitalWidget()
    }

    override fun onPreferenceChange(pref: Preference, newValue: Any): Boolean {
        when (pref.key) {
            KEY_DIGITAL_WIDGET_DISPLAY_TEXT_UPPERCASE, KEY_DIGITAL_WIDGET_DISPLAY_TEXT_SHADOW,
            KEY_DIGITAL_WIDGET_SECONDS_DISPLAYED, KEY_DIGITAL_WIDGET_HIDE_AM_PM, KEY_DIGITAL_WIDGET_DISPLAY_TOP_DATE,
            KEY_DIGITAL_WIDGET_ENABLE_CITY_FLAG, KEY_DIGITAL_WIDGET_APPLY_HORIZONTAL_PADDING,
            KEY_DIGITAL_WIDGET_DISPLAY_BACKGROUND, KEY_DIGITAL_WIDGET_CUSTOMIZE_BACKGROUND_CORNER_RADIUS,
            KEY_DIGITAL_WIDGET_DISPLAY_DATE, KEY_DIGITAL_WIDGET_DISPLAY_NEXT_ALARM,
            KEY_DIGITAL_WIDGET_DISPLAY_NEXT_ALARM_TITLE, KEY_DIGITAL_WIDGET_WORLD_CITIES_DISPLAYED,
            KEY_DIGITAL_WIDGET_DEFAULT_BACKGROUND_COLOR, KEY_DIGITAL_WIDGET_DEFAULT_CLOCK_COLOR,
            KEY_DIGITAL_WIDGET_DEFAULT_DATE_COLOR, KEY_DIGITAL_WIDGET_DEFAULT_NEXT_ALARM_COLOR,
            KEY_DIGITAL_WIDGET_DEFAULT_NEXT_ALARM_TITLE_COLOR, KEY_DIGITAL_WIDGET_DEFAULT_CITY_CLOCK_COLOR,
            KEY_DIGITAL_WIDGET_DEFAULT_CITY_NAME_COLOR, KEY_DIGITAL_WIDGET_DEFAULT_CITY_NOTE_COLOR ->
                Utils.performHapticFeedback(view, isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)
        }

        WidgetUtils.scheduleWidgetUpdate(requireContext(), DigitalAppWidgetProvider::class.java)

        if (KEY_DIGITAL_WIDGET_WORLD_CITIES_DISPLAYED == pref.key) {
            updateMaxClockFontSizeState()
        }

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
            KEY_DIGITAL_WIDGET_HIDE_AM_PM -> !DateFormat.is24HourFormat(requireContext())

            KEY_DIGITAL_WIDGET_CUSTOMIZE_BACKGROUND_CORNER_RADIUS -> mShowBackgroundOnDigitalWidgetPref!!.isChecked
                && (SdkUtils.isAtLeastAndroid12() || !mDefaultBackgroundColorPref!!.isChecked)

            KEY_DIGITAL_WIDGET_BACKGROUND_CORNER_RADIUS -> mShowBackgroundOnDigitalWidgetPref!!.isChecked
                && mCustomizeBackgroundCornerRadiusPref!!.isChecked
                && (SdkUtils.isAtLeastAndroid12() || !mDefaultBackgroundColorPref!!.isChecked)

            KEY_DIGITAL_WIDGET_DEFAULT_BACKGROUND_COLOR -> mShowBackgroundOnDigitalWidgetPref!!.isChecked

            KEY_DIGITAL_WIDGET_CUSTOM_BACKGROUND_COLOR -> mShowBackgroundOnDigitalWidgetPref!!.isChecked
                && !mDefaultBackgroundColorPref!!.isChecked

            KEY_DIGITAL_WIDGET_DISPLAY_TOP_DATE, KEY_DIGITAL_WIDGET_DEFAULT_DATE_COLOR -> mDisplayDatePref!!.isChecked

            KEY_DIGITAL_WIDGET_CUSTOM_DATE_COLOR -> mDisplayDatePref!!.isChecked && !mDefaultDateColorPref!!.isChecked

            KEY_DIGITAL_WIDGET_DISPLAY_NEXT_ALARM_TITLE, KEY_DIGITAL_WIDGET_DEFAULT_NEXT_ALARM_COLOR ->
                mDisplayNextAlarmPref!!.isChecked

            KEY_DIGITAL_WIDGET_CUSTOM_NEXT_ALARM_COLOR -> mDisplayNextAlarmPref!!.isChecked && !mDefaultNextAlarmColorPref!!.isChecked

            KEY_DIGITAL_WIDGET_DEFAULT_NEXT_ALARM_TITLE_COLOR -> mDisplayNextAlarmPref!!.isChecked
                && mDisplayNextAlarmTitlePref!!.isChecked

            KEY_DIGITAL_WIDGET_CUSTOM_NEXT_ALARM_TITLE_COLOR -> mDisplayNextAlarmPref!!.isChecked
                && mDisplayNextAlarmTitlePref!!.isChecked
                && !mDefaultNextAlarmTitleColorPref!!.isChecked

            KEY_DIGITAL_WIDGET_WORLD_CITIES_DISPLAYED -> mCanShowCitiesCategory

            KEY_DIGITAL_WIDGET_ENABLE_CITY_FLAG, KEY_DIGITAL_WIDGET_DEFAULT_CITY_CLOCK_COLOR,
            KEY_DIGITAL_WIDGET_DEFAULT_CITY_NAME_COLOR -> mCanShowCitiesCategory && mShowCitiesOnDigitalWidgetPref!!.isChecked

            KEY_DIGITAL_WIDGET_CUSTOM_CITY_CLOCK_COLOR -> mCanShowCitiesCategory
                && mShowCitiesOnDigitalWidgetPref!!.isChecked
                && !mDefaultCityClockColorPref!!.isChecked

            KEY_DIGITAL_WIDGET_CUSTOM_CITY_NAME_COLOR -> mCanShowCitiesCategory
                && mShowCitiesOnDigitalWidgetPref!!.isChecked
                && !mDefaultCityNameColorPref!!.isChecked

            KEY_DIGITAL_WIDGET_DEFAULT_CITY_NOTE_COLOR -> mCanShowCitiesCategory
                && mShowCitiesOnDigitalWidgetPref!!.isChecked
                && SettingsDAO.isCityNoteEnabled(getPrefs())

            KEY_DIGITAL_WIDGET_CUSTOM_CITY_NOTE_COLOR -> mCanShowCitiesCategory
                && mShowCitiesOnDigitalWidgetPref!!.isChecked
                && SettingsDAO.isCityNoteEnabled(getPrefs())
                && !mDefaultCityNoteColorPref!!.isChecked

            KEY_DIGITAL_WIDGET_CUSTOM_CLOCK_COLOR -> !mDefaultClockColorPref!!.isChecked

            else -> super.isPreferenceVisible(pref, key)
        }
    }

    private fun updateMaxClockFontSizeState() {
        val areWorldCitiesDisplayed = mCanShowCitiesCategory && mShowCitiesOnDigitalWidgetPref!!.isChecked

        if (areWorldCitiesDisplayed) {
            mDigitalWidgetMaxClockFontSizePref!!.isEnabled = false
            mDigitalWidgetMaxClockFontSizePref!!.setTitle(R.string.digital_widget_message_summary)
        } else {
            mDigitalWidgetMaxClockFontSizePref!!.isEnabled = true
            mDigitalWidgetMaxClockFontSizePref!!.setTitle(R.string.max_clock_font_size_title)
        }
    }

    private fun setupPreferences() {
        mDisplayTextUppercasePref!!.setOnPreferenceChangeListener(this)

        mDisplayTextShadowPref!!.setOnPreferenceChangeListener(this)

        mDisplaySecondsPref!!.setOnPreferenceChangeListener(this)

        mHideAmPmPref!!.setOnPreferenceChangeListener(this)

        mShowBackgroundOnDigitalWidgetPref!!.setOnPreferenceChangeListener(this)

        mCustomizeBackgroundCornerRadiusPref!!.setOnPreferenceChangeListener(this)

        mDefaultBackgroundColorPref!!.setOnPreferenceChangeListener(this)

        mCustomBackgroundColorPref!!.setOnPreferenceChangeListener(this)

        mDisplayDatePref!!.setOnPreferenceChangeListener(this)

        mDisplayTopDatePref!!.setOnPreferenceChangeListener(this)

        mDefaultDateColorPref!!.setOnPreferenceChangeListener(this)

        mCustomDateColorPref!!.setOnPreferenceChangeListener(this)

        mDisplayNextAlarmPref!!.setOnPreferenceChangeListener(this)

        mDisplayNextAlarmTitlePref!!.setOnPreferenceChangeListener(this)

        mDefaultNextAlarmColorPref!!.setOnPreferenceChangeListener(this)

        mCustomNextAlarmColorPref!!.setOnPreferenceChangeListener(this)

        mDefaultNextAlarmTitleColorPref!!.setOnPreferenceChangeListener(this)

        mCustomNextAlarmTitleColorPref!!.setOnPreferenceChangeListener(this)

        mShowCitiesOnDigitalWidgetPref!!.setOnPreferenceChangeListener(this)

        mEnableCityFlagPref!!.setOnPreferenceChangeListener(this)

        mApplyHorizontalPaddingPref!!.setOnPreferenceChangeListener(this)

        mDefaultClockColorPref!!.setOnPreferenceChangeListener(this)

        mCustomClockColorPref!!.setOnPreferenceChangeListener(this)

        mDefaultCityClockColorPref!!.setOnPreferenceChangeListener(this)

        mCustomCityClockColorPref!!.setOnPreferenceChangeListener(this)

        mDefaultCityNameColorPref!!.setOnPreferenceChangeListener(this)

        mCustomCityNameColorPref!!.setOnPreferenceChangeListener(this)

        mDefaultCityNoteColorPref!!.setOnPreferenceChangeListener(this)

        mCustomCityNoteColorPref!!.setOnPreferenceChangeListener(this)
    }

    override fun onRefreshPreferencesState() {
        mCanShowCitiesCategory = SettingsDAO.isClockTabVisible(getPrefs())
            && (!getDataModel().getSelectedCities().isEmpty() || SettingsDAO.getShowHomeClock(requireContext(), getPrefs()))

        saveCheckedPreferenceStates()
        updateMaxClockFontSizeState()
        invalidatePreferencesVisibility()
    }

    private fun saveCheckedPreferenceStates() {
        mDisplayTextUppercasePref!!.isChecked = WidgetDAO.isTextUppercaseDisplayedOnDigitalWidget(getPrefs())
        mDisplayTextShadowPref!!.isChecked = WidgetDAO.isTextShadowDisplayedOnDigitalWidget(getPrefs())
        mDisplaySecondsPref!!.isChecked = WidgetDAO.areSecondsDisplayedOnDigitalWidget(getPrefs())
        mHideAmPmPref!!.isChecked = WidgetDAO.isAmPmHiddenOnDigitalWidget(getPrefs())
        mShowBackgroundOnDigitalWidgetPref!!.isChecked = WidgetDAO.isBackgroundDisplayedOnDigitalWidget(getPrefs())
        mCustomizeBackgroundCornerRadiusPref!!.isChecked = WidgetDAO.isDigitalWidgetBackgroundCornerRadiusCustomizable(getPrefs())
        mDisplayDatePref!!.isChecked = WidgetDAO.isDateDisplayedOnDigitalWidget(getPrefs())
        mDisplayTopDatePref!!.isChecked = WidgetDAO.isTopDateDisplayedOnDigitalWidget(getPrefs())
        mDisplayNextAlarmPref!!.isChecked = WidgetDAO.isNextAlarmDisplayedOnDigitalWidget(getPrefs())
        mDisplayNextAlarmTitlePref!!.isChecked = WidgetDAO.isNextAlarmTitleDisplayedOnDigitalWidget(getPrefs())
        mShowCitiesOnDigitalWidgetPref!!.isChecked = WidgetDAO.areWorldCitiesDisplayedOnDigitalWidget(getPrefs())
        mApplyHorizontalPaddingPref!!.isChecked = WidgetDAO.isDigitalWidgetHorizontalPaddingApplied(getPrefs())
        mDefaultBackgroundColorPref!!.isChecked = WidgetDAO.isDigitalWidgetDefaultBackgroundColor(getPrefs())
        mDefaultClockColorPref!!.isChecked = WidgetDAO.isDigitalWidgetDefaultClockColor(getPrefs())
        mDefaultDateColorPref!!.isChecked = WidgetDAO.isDigitalWidgetDefaultDateColor(getPrefs())
        mDefaultNextAlarmColorPref!!.isChecked = WidgetDAO.isDigitalWidgetDefaultNextAlarmColor(getPrefs())
        mDefaultNextAlarmTitleColorPref!!.isChecked = WidgetDAO.isDigitalWidgetDefaultNextAlarmTitleColor(getPrefs())
        mDefaultCityClockColorPref!!.isChecked = WidgetDAO.isDigitalWidgetDefaultCityClockColor(getPrefs())
        mDefaultCityNameColorPref!!.isChecked = WidgetDAO.isDigitalWidgetDefaultCityNameColor(getPrefs())
        mDefaultCityNoteColorPref!!.isChecked = WidgetDAO.isDigitalWidgetDefaultCityNoteColor(getPrefs())
    }

    private fun updateDigitalWidget() {
        val wm = AppWidgetManager.getInstance(requireContext())
        DigitalAppWidgetProvider.updateAppWidget(requireContext(), wm, mAppWidgetId)

        val result = Intent()
        result.putExtra(EXTRA_APPWIDGET_ID, mAppWidgetId)
        requireActivity().setResult(Activity.RESULT_OK, result)
    }
}
