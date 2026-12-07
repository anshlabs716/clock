// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings

import android.app.Activity.RESULT_OK
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View

import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.LifecycleOwner
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat

import com.anshlabs.clock.R
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.base.BaseSettingsScreenFragment
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.dialogfragment.TimeZoneDialogFragment
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ANALOG_CLOCK_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_AUTO_HOME_CLOCK
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CITY_ANALOG_CLOCK_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CITY_DIGITAL_CLOCK_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CITY_NAME_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CITY_NOTE_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CITY_TIME_DIFFERENCE_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CLOCK_DIAL
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CLOCK_DIAL_MATERIAL
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CLOCK_SECOND_HAND
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CLOCK_STYLE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DATE_AND_NEXT_ALARM_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DATE_TIME
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_CLOCK_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_CLOCK_FONT_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_CLOCK_SECONDS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_NEXT_ALARM
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_TEXT_UPPERCASE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ENABLE_CITY_FLAG
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ENABLE_CITY_NOTE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_HOME_TIME_ZONE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SORT_CITIES
import com.anshlabs.clock.settings.PreferencesKeys.FILE_DIGITAL_CLOCK_FONT
import com.anshlabs.clock.settings.custompreference.CustomSliderPreference
import com.anshlabs.clock.settings.custompreference.TimeZonePreference
import com.anshlabs.clock.uicomponents.toast.CustomToast
import com.anshlabs.clock.utils.FileUtils
import com.anshlabs.clock.utils.Utils
import com.anshlabs.clock.utils.WidgetUtils
import com.anshlabs.clock.widgets.DigitalAppWidgetProvider

import java.util.TimeZone

class ClockSettingsFragment : BaseSettingsScreenFragment(),
    Preference.OnPreferenceChangeListener, Preference.OnPreferenceClickListener {

    @JvmField
    var mClockStyleValues: Array<String>? = null

    @JvmField
    var mAnalogClock: String? = null

    @JvmField
    var mMaterialAnalogClock: String? = null

    @JvmField
    var mDigitalClock: String? = null

    @JvmField
    var mClockStylePref: ListPreference? = null

    @JvmField
    var mClockDialPref: ListPreference? = null

    @JvmField
    var mClockDialMaterialPref: ListPreference? = null

    @JvmField
    var mDisplayClockSecondsPref: SwitchPreferenceCompat? = null

    @JvmField
    var mDigitalClockFontPref: Preference? = null

    @JvmField
    var mClockSecondHandPref: ListPreference? = null

    @JvmField
    var mDisplayNextAlarmPref: SwitchPreferenceCompat? = null

    @JvmField
    var mDisplayTextUppercasePref: SwitchPreferenceCompat? = null

    @JvmField
    var mDateAndNextAlarmSizePref: CustomSliderPreference? = null

    @JvmField
    var mSortCitiesPref: ListPreference? = null

    @JvmField
    var mEnableCityFlagPref: SwitchPreferenceCompat? = null

    @JvmField
    var mEnableCityNotePref: SwitchPreferenceCompat? = null

    @JvmField
    var mAutoHomeClockPref: SwitchPreferenceCompat? = null

    @JvmField
    var mHomeTimeZonePref: TimeZonePreference? = null

    @JvmField
    var mDateTimePref: Preference? = null

    private val fontPickerLauncher: ActivityResultLauncher<Intent> =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (isAdded && mIsSearchMode) {
                blockSearchResetForAWhile()
            }

            if (result.resultCode != RESULT_OK) {
                return@registerForActivityResult
            }

            val intent = result.data
            val sourceUri: Uri? = if (intent == null) null else intent.data
            if (sourceUri == null) {
                return@registerForActivityResult
            }

            val appContext: Context = requireContext().applicationContext
            val style = getAccentStyle()
            val font = getGeneralTypeface()
            val prefs: SharedPreferences = getPrefs()

            // Take persistent permission
            appContext.contentResolver.takePersistableUriPermission(sourceUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)

            val safeTitle = FileUtils.toSafeFileName(FILE_DIGITAL_CLOCK_FONT)
            val oldFontPath = getPrefs().getString(KEY_DIGITAL_CLOCK_FONT, null)

            AppExecutors.getBackgroundPool().execute {
                // Delete the old font if it exists
                FileUtils.clearFile(oldFontPath)

                // Copy the new font to the device's protected storage
                val copiedUri = FileUtils.copyFileToDeviceProtectedStorage(appContext, sourceUri, safeTitle)

                // Save the new path
                if (copiedUri != null) {
                    getPrefs().edit().putString(KEY_DIGITAL_CLOCK_FONT, copiedUri.path).apply()
                }

                AppExecutors.getMainThread().post {
                    if (copiedUri != null) {
                        CustomToast.show(appContext, style, font, R.string.custom_font_toast_message_selected)
                    } else {
                        CustomToast.show(appContext, style, font, R.string.font_message_error)
                    }

                    if (!isAdded || mDigitalClockFontPref == null) {
                        return@post
                    }

                    if (copiedUri != null) {
                        mDigitalClockFontPref!!.setTitle(getString(R.string.custom_font_title_variant))
                    } else {
                        mDigitalClockFontPref!!.setTitle(getString(R.string.custom_font_title))
                    }
                }
            }
        }

    private var mSelectedCitiesCount = 0

    override fun getFragmentTitle(): String {
        return getString(R.string.clock_settings)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        addPreferencesFromResource(R.xml.settings_clock)

        mClockStylePref = findPreference(KEY_CLOCK_STYLE)
        mClockDialPref = findPreference(KEY_CLOCK_DIAL)
        mClockDialMaterialPref = findPreference(KEY_CLOCK_DIAL_MATERIAL)
        mDisplayClockSecondsPref = findPreference(KEY_DISPLAY_CLOCK_SECONDS)
        mClockSecondHandPref = findPreference(KEY_CLOCK_SECOND_HAND)
        mDisplayNextAlarmPref = findPreference(KEY_DISPLAY_NEXT_ALARM)
        mDigitalClockFontPref = findPreference(KEY_DIGITAL_CLOCK_FONT)
        mDisplayTextUppercasePref = findPreference(KEY_DISPLAY_TEXT_UPPERCASE)
        mDateAndNextAlarmSizePref = findPreference(KEY_DATE_AND_NEXT_ALARM_SIZE)
        mSortCitiesPref = findPreference(KEY_SORT_CITIES)
        mEnableCityFlagPref = findPreference(KEY_ENABLE_CITY_FLAG)
        mEnableCityNotePref = findPreference(KEY_ENABLE_CITY_NOTE)
        mAutoHomeClockPref = findPreference(KEY_AUTO_HOME_CLOCK)
        mHomeTimeZonePref = findPreference(KEY_HOME_TIME_ZONE)
        mDateTimePref = findPreference(KEY_DATE_TIME)

        mClockStyleValues = resources.getStringArray(R.array.clock_style_values)
        mAnalogClock = mClockStyleValues!![0]
        mMaterialAnalogClock = mClockStyleValues!![1]
        mDigitalClock = mClockStyleValues!![2]

        setupPreferences()

        onRefreshPreferencesState()
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupFragmentResultListeners()
    }

    override fun onResume() {
        super.onResume()

        restoreCustomFileDialogIfNeeded(KEY_DIGITAL_CLOCK_FONT, mDigitalClockFontPref!!, fontPickerLauncher, null)
    }

    override fun onPreferenceChange(pref: Preference, newValue: Any): Boolean {
        when (pref.key) {
            KEY_CLOCK_STYLE -> {
                val clockIndex = mClockStylePref!!.findIndexOfValue(newValue as String)
                mClockStylePref!!.summary = mClockStylePref!!.entries[clockIndex]
            }

            KEY_CLOCK_DIAL, KEY_CLOCK_DIAL_MATERIAL, KEY_CLOCK_SECOND_HAND, KEY_HOME_TIME_ZONE,
            KEY_SORT_CITIES -> {
                val preference = pref as ListPreference
                val index = preference.findIndexOfValue(newValue as String)
                preference.summary = preference.entries[index]
            }

            KEY_DISPLAY_CLOCK_SECONDS, KEY_DISPLAY_TEXT_UPPERCASE ->
                Utils.performHapticFeedback(view, isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)

            KEY_DISPLAY_NEXT_ALARM -> {
                Utils.performHapticFeedback(view, isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)

                val isNextAlarmDisplayed = newValue as Boolean
                mDisplayTextUppercasePref!!.setTitle(getString(
                    if (isNextAlarmDisplayed)
                        R.string.display_date_and_next_alarm_uppercase_title
                    else
                        R.string.display_date_uppercase_title)
                )

                mDateAndNextAlarmSizePref!!.setTitle(getString(
                    if (isNextAlarmDisplayed)
                        R.string.date_and_next_alarm_size_title
                    else
                        R.string.date_size_title)
                )
            }

            KEY_AUTO_HOME_CLOCK -> {
                Utils.performHapticFeedback(view, isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)
                mHomeTimeZonePref!!.isEnabled = newValue as Boolean
            }

            KEY_ENABLE_CITY_FLAG -> {
                Utils.performHapticFeedback(view, isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)

                mHomeTimeZonePref!!.refreshSummary()
            }

            KEY_ENABLE_CITY_NOTE -> {
                Utils.performHapticFeedback(view, isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)

                WidgetUtils.scheduleWidgetUpdate(requireContext(), DigitalAppWidgetProvider::class.java)
            }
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

    override fun onPreferenceClick(pref: Preference): Boolean {
        when (pref.key) {
            KEY_DATE_TIME -> {
                val dialogIntent = Intent(Settings.ACTION_DATE_SETTINGS)
                dialogIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(dialogIntent)
            }

            KEY_DIGITAL_CLOCK_FONT -> selectCustomFile(
                mDigitalClockFontPref!!, fontPickerLauncher, SettingsDAO.getDigitalClockFont(getPrefs()), KEY_DIGITAL_CLOCK_FONT, true,
                false, null)
        }

        return true
    }

    override fun onDisplayPreferenceDialog(pref: Preference) {
        if (pref is TimeZonePreference) {
            val currentValue = pref.getTimeZone()
            val dialogFragment = TimeZoneDialogFragment.newInstance(pref.key, currentValue)
            TimeZoneDialogFragment.show(parentFragmentManager, dialogFragment)
        } else {
            super.onDisplayPreferenceDialog(pref)
        }
    }

    override fun isPreferenceVisible(pref: Preference, key: String): Boolean {
        return when (key) {
            KEY_CLOCK_DIAL -> mClockStylePref!!.value == mAnalogClock
            KEY_CLOCK_DIAL_MATERIAL -> mClockStylePref!!.value == mMaterialAnalogClock
            KEY_ANALOG_CLOCK_SIZE -> mClockStylePref!!.value != mDigitalClock
            KEY_CLOCK_SECOND_HAND -> mClockStylePref!!.value == mAnalogClock && mDisplayClockSecondsPref!!.isChecked
            KEY_DIGITAL_CLOCK_FONT, KEY_DIGITAL_CLOCK_FONT_SIZE -> mClockStylePref!!.value == mDigitalClock
            KEY_CITY_NAME_SIZE, KEY_CITY_TIME_DIFFERENCE_SIZE, KEY_ENABLE_CITY_NOTE -> hasDisplayedCities()
            KEY_CITY_NOTE_SIZE -> hasDisplayedCities() && mEnableCityNotePref!!.isChecked
            KEY_CITY_DIGITAL_CLOCK_SIZE -> mClockStylePref!!.value == mDigitalClock && hasDisplayedCities()
            KEY_CITY_ANALOG_CLOCK_SIZE -> mClockStylePref!!.value != mDigitalClock && hasDisplayedCities()
            KEY_SORT_CITIES -> mSelectedCitiesCount > 1
            else -> super.isPreferenceVisible(pref, key)
        }
    }

    override fun onRefreshPreferencesState() {
        mSelectedCitiesCount = getDataModel().getSelectedCities().size

        invalidatePreferencesVisibility()
    }

    private fun setupPreferences() {
        val isNextAlarmDisplayed = SettingsDAO.isNextAlarmDisplayed(getPrefs())

        mClockStylePref!!.summary = mClockStylePref!!.entry
        mClockStylePref!!.setOnPreferenceChangeListener(this)

        mClockDialPref!!.summary = mClockDialPref!!.entry
        mClockDialPref!!.setOnPreferenceChangeListener(this)

        mClockDialMaterialPref!!.summary = mClockDialMaterialPref!!.entry
        mClockDialMaterialPref!!.setOnPreferenceChangeListener(this)

        mDisplayClockSecondsPref!!.setOnPreferenceChangeListener(this)

        mClockSecondHandPref!!.summary = mClockSecondHandPref!!.entry
        mClockSecondHandPref!!.setOnPreferenceChangeListener(this)

        mDisplayNextAlarmPref!!.setOnPreferenceChangeListener(this)

        mDigitalClockFontPref!!.setTitle(getString(
            if (SettingsDAO.getDigitalClockFont(getPrefs()) == null)
                R.string.custom_font_title
            else
                R.string.custom_font_title_variant))
        mDigitalClockFontPref!!.setOnPreferenceClickListener(this)

        mDisplayTextUppercasePref!!.setTitle(getString(
            if (isNextAlarmDisplayed)
                R.string.display_date_and_next_alarm_uppercase_title
            else
                R.string.display_date_uppercase_title)
        )
        mDisplayTextUppercasePref!!.setOnPreferenceChangeListener(this)

        mDateAndNextAlarmSizePref!!.setTitle(getString(
            if (isNextAlarmDisplayed)
                R.string.date_and_next_alarm_size_title
            else
                R.string.date_size_title)
        )

        mSortCitiesPref!!.summary = mSortCitiesPref!!.entry
        mSortCitiesPref!!.setOnPreferenceChangeListener(this)

        mEnableCityFlagPref!!.setOnPreferenceChangeListener(this)

        mEnableCityNotePref!!.setOnPreferenceChangeListener(this)

        mAutoHomeClockPref!!.setOnPreferenceChangeListener(this)

        mHomeTimeZonePref!!.isEnabled = SettingsDAO.getAutoShowHomeClock(getPrefs())

        mDateTimePref!!.setOnPreferenceClickListener(this)
    }

    private fun setupFragmentResultListeners() {
        val parentFragmentManager: FragmentManager = getParentFragmentManager()
        val viewLifecycleOwner: LifecycleOwner = getViewLifecycleOwner()

        // Home time zone preference
        parentFragmentManager.setFragmentResultListener(TimeZoneDialogFragment.REQUEST_KEY, viewLifecycleOwner,
            { requestKey, bundle ->
                val key = bundle.getString(TimeZoneDialogFragment.RESULT_PREF_KEY)
                val newValue = bundle.getString(TimeZoneDialogFragment.RESULT_TIMEZONE)

                if (key != null && newValue != null) {
                    val pref = findPreference<TimeZonePreference>(key)
                    if (pref != null) {
                        pref.setTimeZone(newValue)
                        invalidatePreferencesVisibility()
                    }
                }
            })
    }

    private fun hasDisplayedCities(): Boolean {
        if (mSelectedCitiesCount > 0) {
            return true
        }

        if (mAutoHomeClockPref!!.isChecked == false) {
            return false
        }

        val now = System.currentTimeMillis()
        val homeTZ = TimeZone.getTimeZone(mHomeTimeZonePref!!.getTimeZone())
        return homeTZ.getOffset(now) != TimeZone.getDefault().getOffset(now)
    }
}
