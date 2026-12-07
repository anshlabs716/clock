// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings

import android.os.Bundle

import androidx.preference.Preference

import com.anshlabs.clock.R
import com.anshlabs.clock.base.BaseSettingsScreenFragment
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ANALOG_WIDGET_CUSTOMIZATION
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_WIDGET_CUSTOMIZATION
import com.anshlabs.clock.settings.PreferencesKeys.KEY_NEXT_ALARM_WIDGET_CUSTOMIZATION
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VERTICAL_WIDGET_CUSTOMIZATION

class WidgetSettingsFragment : BaseSettingsScreenFragment(), Preference.OnPreferenceClickListener {

    @JvmField
    var mAnalogWidgetCustomizationPref: Preference? = null

    @JvmField
    var mDigitalWidgetCustomizationPref: Preference? = null

    @JvmField
    var mVerticalWidgetCustomizationPref: Preference? = null

    @JvmField
    var mNextAlarmWidgetCustomizationPref: Preference? = null

    override fun getFragmentTitle(): String {
        return getString(R.string.widgets_settings)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        addPreferencesFromResource(R.xml.settings_widgets)

        mAnalogWidgetCustomizationPref = findPreference(KEY_ANALOG_WIDGET_CUSTOMIZATION)
        mDigitalWidgetCustomizationPref = findPreference(KEY_DIGITAL_WIDGET_CUSTOMIZATION)
        mVerticalWidgetCustomizationPref = findPreference(KEY_VERTICAL_WIDGET_CUSTOMIZATION)
        mNextAlarmWidgetCustomizationPref = findPreference(KEY_NEXT_ALARM_WIDGET_CUSTOMIZATION)

        setupPreferences()

        onRefreshPreferencesState()
    }

    override fun onPreferenceClick(pref: Preference): Boolean {
        when (pref.key) {
            KEY_ANALOG_WIDGET_CUSTOMIZATION -> animateAndShowFragment(AppWidgetAnalogSettingsFragment())

            KEY_DIGITAL_WIDGET_CUSTOMIZATION -> animateAndShowFragment(AppWidgetDigitalSettingsFragment())

            KEY_VERTICAL_WIDGET_CUSTOMIZATION -> animateAndShowFragment(AppWidgetVerticalSettingsFragment())

            KEY_NEXT_ALARM_WIDGET_CUSTOMIZATION -> animateAndShowFragment(AppWidgetNextAlarmSettingsFragment())
        }

        return true
    }

    override fun onRefreshPreferencesState() {
        invalidatePreferencesVisibility()
    }

    private fun setupPreferences() {
        mAnalogWidgetCustomizationPref!!.setOnPreferenceClickListener(this)

        mDigitalWidgetCustomizationPref!!.setOnPreferenceClickListener(this)

        mVerticalWidgetCustomizationPref!!.setOnPreferenceClickListener(this)

        mNextAlarmWidgetCustomizationPref!!.setOnPreferenceClickListener(this)
    }
}
