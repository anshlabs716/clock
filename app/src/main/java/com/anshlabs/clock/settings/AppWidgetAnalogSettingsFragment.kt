// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle

import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat

import com.anshlabs.clock.R
import com.anshlabs.clock.base.BaseSettingsScreenFragment
import com.anshlabs.clock.data.WidgetDAO
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ANALOG_WIDGET_CLOCK_DIAL
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ANALOG_WIDGET_CLOCK_SECOND_HAND
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ANALOG_WIDGET_CUSTOM_DIAL_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ANALOG_WIDGET_CUSTOM_HOUR_HAND_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ANALOG_WIDGET_CUSTOM_MINUTE_HAND_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ANALOG_WIDGET_CUSTOM_SECOND_HAND_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ANALOG_WIDGET_DEFAULT_DIAL_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ANALOG_WIDGET_DEFAULT_HOUR_HAND_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ANALOG_WIDGET_DEFAULT_MINUTE_HAND_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ANALOG_WIDGET_DEFAULT_SECOND_HAND_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ANALOG_WIDGET_WITH_SECOND_HAND
import com.anshlabs.clock.settings.PreferencesKeys.KEY_WIDGET_COLOR_CATEGORY
import com.anshlabs.clock.settings.custompreference.ColorPickerPreference
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.Utils
import com.anshlabs.clock.utils.WidgetUtils
import com.anshlabs.clock.widgets.AnalogAppWidgetProvider

import android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID
import android.appwidget.AppWidgetManager.INVALID_APPWIDGET_ID

class AppWidgetAnalogSettingsFragment : BaseSettingsScreenFragment(), Preference.OnPreferenceChangeListener {

    private var mAppWidgetId = INVALID_APPWIDGET_ID

    @JvmField
    var mClockDialValues: Array<String>? = null

    @JvmField
    var mClockDialSun: String? = null

    @JvmField
    var mClockDialFlower: String? = null

    @JvmField
    var mClockDialPref: ListPreference? = null

    @JvmField
    var mDisplaySecondsPref: SwitchPreferenceCompat? = null

    @JvmField
    var mClockSecondHandPref: ListPreference? = null

    @JvmField
    var mDefaultDialColorPref: SwitchPreferenceCompat? = null

    @JvmField
    var mDialColorPref: ColorPickerPreference? = null

    @JvmField
    var mDefaultHourHandColorPref: SwitchPreferenceCompat? = null

    @JvmField
    var mHourHandColorPref: ColorPickerPreference? = null

    @JvmField
    var mDefaultMinuteHandColorPref: SwitchPreferenceCompat? = null

    @JvmField
    var mMinuteHandColorPref: ColorPickerPreference? = null

    @JvmField
    var mDefaultSecondHandColorPref: SwitchPreferenceCompat? = null

    @JvmField
    var mSecondHandColorPref: ColorPickerPreference? = null

    override fun getFragmentTitle(): String {
        return getString(R.string.analog_widget)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        addPreferencesFromResource(R.xml.settings_customize_analog_widget)

        mClockDialPref = findPreference(KEY_ANALOG_WIDGET_CLOCK_DIAL)
        mDisplaySecondsPref = findPreference(KEY_ANALOG_WIDGET_WITH_SECOND_HAND)
        mClockSecondHandPref = findPreference(KEY_ANALOG_WIDGET_CLOCK_SECOND_HAND)
        mDefaultDialColorPref = findPreference(KEY_ANALOG_WIDGET_DEFAULT_DIAL_COLOR)
        mDialColorPref = findPreference(KEY_ANALOG_WIDGET_CUSTOM_DIAL_COLOR)
        mDefaultHourHandColorPref = findPreference(KEY_ANALOG_WIDGET_DEFAULT_HOUR_HAND_COLOR)
        mHourHandColorPref = findPreference(KEY_ANALOG_WIDGET_CUSTOM_HOUR_HAND_COLOR)
        mDefaultMinuteHandColorPref = findPreference(KEY_ANALOG_WIDGET_DEFAULT_MINUTE_HAND_COLOR)
        mMinuteHandColorPref = findPreference(KEY_ANALOG_WIDGET_CUSTOM_MINUTE_HAND_COLOR)
        mDefaultSecondHandColorPref = findPreference(KEY_ANALOG_WIDGET_DEFAULT_SECOND_HAND_COLOR)
        mSecondHandColorPref = findPreference(KEY_ANALOG_WIDGET_CUSTOM_SECOND_HAND_COLOR)

        mClockDialValues = resources.getStringArray(R.array.analog_widget_clock_dial_values)
        mClockDialSun = mClockDialValues!![4]
        mClockDialFlower = mClockDialValues!![5]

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

        updateAnalogWidget()
    }

    override fun onPreferenceChange(pref: Preference, newValue: Any): Boolean {
        when (pref.key) {
            KEY_ANALOG_WIDGET_CLOCK_DIAL -> {
                val index = mClockDialPref!!.findIndexOfValue(newValue as String)
                mClockDialPref!!.summary = mClockDialPref!!.entries[index]
            }

            KEY_ANALOG_WIDGET_CLOCK_SECOND_HAND -> {
                val preference = pref as ListPreference
                val index = preference.findIndexOfValue(newValue as String)
                preference.summary = preference.entries[index]
            }

            KEY_ANALOG_WIDGET_WITH_SECOND_HAND, KEY_ANALOG_WIDGET_DEFAULT_DIAL_COLOR,
            KEY_ANALOG_WIDGET_DEFAULT_HOUR_HAND_COLOR, KEY_ANALOG_WIDGET_DEFAULT_MINUTE_HAND_COLOR,
            KEY_ANALOG_WIDGET_DEFAULT_SECOND_HAND_COLOR ->
                Utils.performHapticFeedback(view, isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)
        }

        WidgetUtils.scheduleWidgetUpdate(requireContext(), AnalogAppWidgetProvider::class.java)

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
            KEY_ANALOG_WIDGET_WITH_SECOND_HAND, KEY_WIDGET_COLOR_CATEGORY -> SdkUtils.isAtLeastAndroid12()

            KEY_ANALOG_WIDGET_CLOCK_SECOND_HAND -> {
                val clockDial = mClockDialPref!!.value
                val isSunOrFlowerClockDial = clockDial != null
                    && (clockDial == mClockDialSun || clockDial == mClockDialFlower)

                SdkUtils.isAtLeastAndroid12() && mDisplaySecondsPref!!.isChecked && !isSunOrFlowerClockDial
            }

            KEY_ANALOG_WIDGET_CUSTOM_DIAL_COLOR -> !mDefaultDialColorPref!!.isChecked

            KEY_ANALOG_WIDGET_CUSTOM_HOUR_HAND_COLOR -> !mDefaultHourHandColorPref!!.isChecked

            KEY_ANALOG_WIDGET_CUSTOM_MINUTE_HAND_COLOR -> !mDefaultMinuteHandColorPref!!.isChecked

            KEY_ANALOG_WIDGET_DEFAULT_SECOND_HAND_COLOR -> SdkUtils.isAtLeastAndroid12() && mDisplaySecondsPref!!.isChecked

            KEY_ANALOG_WIDGET_CUSTOM_SECOND_HAND_COLOR -> SdkUtils.isAtLeastAndroid12()
                && mDisplaySecondsPref!!.isChecked
                && !mDefaultSecondHandColorPref!!.isChecked

            else -> super.isPreferenceVisible(pref, key)
        }
    }

    override fun onRefreshPreferencesState() {
        saveCheckedPreferenceStates()
        invalidatePreferencesVisibility()
    }

    private fun setupPreferences() {
        mClockDialPref!!.summary = mClockDialPref!!.entry
        mClockDialPref!!.setOnPreferenceChangeListener(this)

        mDisplaySecondsPref!!.setOnPreferenceChangeListener(this)

        mClockSecondHandPref!!.summary = mClockSecondHandPref!!.entry
        mClockSecondHandPref!!.setOnPreferenceChangeListener(this)

        mDefaultDialColorPref!!.setOnPreferenceChangeListener(this)

        mDialColorPref!!.setOnPreferenceChangeListener(this)

        mDefaultHourHandColorPref!!.setOnPreferenceChangeListener(this)

        mHourHandColorPref!!.setOnPreferenceChangeListener(this)

        mDefaultMinuteHandColorPref!!.setOnPreferenceChangeListener(this)

        mMinuteHandColorPref!!.setOnPreferenceChangeListener(this)

        mDefaultSecondHandColorPref!!.setOnPreferenceChangeListener(this)

        mSecondHandColorPref!!.setOnPreferenceChangeListener(this)
    }

    private fun saveCheckedPreferenceStates() {
        mDisplaySecondsPref!!.isChecked = WidgetDAO.isSecondHandDisplayedOnAnalogWidget(getPrefs())
        mDefaultDialColorPref!!.isChecked = WidgetDAO.isAnalogWidgetDefaultDialColor(getPrefs())
        mDefaultHourHandColorPref!!.isChecked = WidgetDAO.isAnalogWidgetDefaultHourHandColor(getPrefs())
        mDefaultMinuteHandColorPref!!.isChecked = WidgetDAO.isAnalogWidgetDefaultMinuteHandColor(getPrefs())
        mDefaultSecondHandColorPref!!.isChecked = WidgetDAO.isAnalogWidgetDefaultSecondHandColor(getPrefs())
    }

    private fun updateAnalogWidget() {
        val wm = AppWidgetManager.getInstance(requireContext())
        AnalogAppWidgetProvider.updateAppWidget(requireContext(), wm, mAppWidgetId)

        val result = Intent()
        result.putExtra(EXTRA_APPWIDGET_ID, mAppWidgetId)
        requireActivity().setResult(Activity.RESULT_OK, result)
    }
}
