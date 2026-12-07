/*
 * Copyright (C) 2009 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.settings

import android.app.Activity.RESULT_OK
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils

import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat

import com.anshlabs.clock.R
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.base.BaseSettingsScreenFragment
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.screensaver.ScreensaverActivity
import com.anshlabs.clock.settings.PreferencesKeys.FILE_SCREENSAVER_BACKGROUND
import com.anshlabs.clock.settings.PreferencesKeys.FILE_SCREENSAVER_DIGITAL_CLOCK_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_SCREENSAVER_BATTERY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_SCREENSAVER_CLOCK_SECONDS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_ANALOG_CLOCK_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_BATTERY_COLOR_PICKER
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_BATTERY_IN_BOLD
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_BATTERY_IN_ITALIC
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_BACKGROUND_IMAGE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_BLUR_INTENSITY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_CLOCK_COLOR_PICKER
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_CLOCK_DIAL
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_CLOCK_DIAL_MATERIAL
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_CLOCK_DYNAMIC_COLORS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_CLOCK_SECOND_HAND
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_CLOCK_STYLE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_DATE_COLOR_PICKER
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_DATE_IN_BOLD
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_DATE_IN_ITALIC
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_DIGITAL_CLOCK_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_DIGITAL_CLOCK_FONT_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_DIGITAL_CLOCK_IN_BOLD
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_DIGITAL_CLOCK_IN_ITALIC
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_DISPLAY_NEXT_ALARM
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_DISPLAY_TEXT_UPPERCASE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_DAYDREAM_SETTINGS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_KEEP_SCREEN_ON
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_NEXT_ALARM_COLOR_PICKER
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_NEXT_ALARM_IN_BOLD
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_NEXT_ALARM_IN_ITALIC
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_PREVIEW
import com.anshlabs.clock.settings.custompreference.CustomSliderPreference
import com.anshlabs.clock.uicomponents.CollapsingToolbarBaseActivity
import com.anshlabs.clock.uicomponents.toast.CustomToast
import com.anshlabs.clock.utils.FileUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils

/**
 * Settings for Clock screensaver
 */
class ScreensaverSettingsActivity : CollapsingToolbarBaseActivity() {

    override fun getActivityTitle(): String {
        // Already defined in the fragment.
        return ""
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.content_frame, ScreensaverSettingsFragment())
                .disallowAddToBackStack()
                .commit()
        }
    }

    class ScreensaverSettingsFragment : BaseSettingsScreenFragment(),
        Preference.OnPreferenceChangeListener, Preference.OnPreferenceClickListener {

        @JvmField
        var mClockStylePref: ListPreference? = null

        @JvmField
        var mClockDialPref: ListPreference? = null

        @JvmField
        var mClockDialMaterialPref: ListPreference? = null

        @JvmField
        var mClockSecondHandPref: ListPreference? = null

        @JvmField
        var mDisplaySecondsPref: SwitchPreferenceCompat? = null

        @JvmField
        var mDisplayNextAlarmPref: SwitchPreferenceCompat? = null

        @JvmField
        var mDisplayBatteryPref: SwitchPreferenceCompat? = null

        @JvmField
        var mDisplayTextUppercasePref: SwitchPreferenceCompat? = null

        @JvmField
        var mBoldDigitalClockPref: SwitchPreferenceCompat? = null

        @JvmField
        var mClockDynamicColorPref: SwitchPreferenceCompat? = null

        @JvmField
        var mItalicDigitalClockPref: SwitchPreferenceCompat? = null

        @JvmField
        var mBoldBatteryPref: SwitchPreferenceCompat? = null

        @JvmField
        var mItalicBatteryPref: SwitchPreferenceCompat? = null

        @JvmField
        var mBoldDatePref: SwitchPreferenceCompat? = null

        @JvmField
        var mItalicDatePref: SwitchPreferenceCompat? = null

        @JvmField
        var mBoldNextAlarmPref: SwitchPreferenceCompat? = null

        @JvmField
        var mItalicNextAlarmPref: SwitchPreferenceCompat? = null

        @JvmField
        var mDigitalClockFontPref: Preference? = null

        @JvmField
        var mKeepScreenOnPref: SwitchPreferenceCompat? = null

        @JvmField
        var mScreensaverBackgroundImagePref: Preference? = null

        @JvmField
        var mScreensaverBlurIntensityPref: CustomSliderPreference? = null

        @JvmField
        var mScreensaverPreviewPref: Preference? = null

        @JvmField
        var mScreensaverMainSettingsPref: Preference? = null

        @JvmField
        var mClockStyleValues: Array<String>? = null

        @JvmField
        var mAnalogClock: String? = null

        @JvmField
        var mMaterialAnalogClock: String? = null

        @JvmField
        var mDigitalClock: String? = null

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

                val safeTitle = FileUtils.toSafeFileName(FILE_SCREENSAVER_DIGITAL_CLOCK_FONT)
                val oldFontPath = getPrefs().getString(KEY_SCREENSAVER_DIGITAL_CLOCK_FONT, null)

                AppExecutors.getBackgroundPool().execute {
                    // Delete the old font if it exists
                    FileUtils.clearFile(oldFontPath)

                    // Clear the font cache
                    ThemeUtils.removeFontFromCache(oldFontPath)

                    // Copy the new font to the device's protected storage
                    val copiedUri = FileUtils.copyFileToDeviceProtectedStorage(appContext, sourceUri, safeTitle)

                    // Save the new path
                    if (copiedUri != null) {
                        getPrefs().edit().putString(KEY_SCREENSAVER_DIGITAL_CLOCK_FONT, copiedUri.path).apply()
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

        private val imagePickerLauncher: ActivityResultLauncher<Intent> =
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

                val safeTitle = FileUtils.toSafeFileName(FILE_SCREENSAVER_BACKGROUND)
                val oldImagePath = getPrefs().getString(KEY_SCREENSAVER_BACKGROUND_IMAGE, null)

                AppExecutors.getBackgroundPool().execute {
                    // Delete the old image if it exists
                    FileUtils.clearFile(oldImagePath)

                    // Copy the new image to the device's protected storage
                    val copiedUri = FileUtils.copyFileToDeviceProtectedStorage(appContext, sourceUri, safeTitle)

                    AppExecutors.getMainThread().post {
                        if (!isAdded
                            || mScreensaverBackgroundImagePref == null
                            || mScreensaverBlurIntensityPref == null) {
                            return@post
                        }

                        // Save the new path
                        if (copiedUri != null) {
                            getPrefs().edit().putString(KEY_SCREENSAVER_BACKGROUND_IMAGE, copiedUri.path).apply()
                            mScreensaverBackgroundImagePref!!.setTitle(getString(R.string.background_image_title_variant))
                            CustomToast.show(appContext, style, font, R.string.background_image_toast_message_selected)
                        } else {
                            CustomToast.show(appContext, style, font, R.string.image_message_error)
                            mScreensaverBackgroundImagePref!!.setTitle(getString(R.string.background_image_title))
                        }

                        invalidatePreferencesVisibility()
                    }
                }
            }

        override fun getFragmentTitle(): String {
            return getString(R.string.screensaver_settings_title)
        }

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)

            addPreferencesFromResource(R.xml.settings_screensaver)

            mClockStylePref = findPreference(KEY_SCREENSAVER_CLOCK_STYLE)
            mClockDialPref = findPreference(KEY_SCREENSAVER_CLOCK_DIAL)
            mClockDialMaterialPref = findPreference(KEY_SCREENSAVER_CLOCK_DIAL_MATERIAL)
            mDigitalClockFontPref = findPreference(KEY_SCREENSAVER_DIGITAL_CLOCK_FONT)
            mDisplaySecondsPref = findPreference(KEY_DISPLAY_SCREENSAVER_CLOCK_SECONDS)
            mClockSecondHandPref = findPreference(KEY_SCREENSAVER_CLOCK_SECOND_HAND)
            mDisplayNextAlarmPref = findPreference(KEY_SCREENSAVER_DISPLAY_NEXT_ALARM)
            mDisplayBatteryPref = findPreference(KEY_DISPLAY_SCREENSAVER_BATTERY)
            mClockDynamicColorPref = findPreference(KEY_SCREENSAVER_CLOCK_DYNAMIC_COLORS)
            mDisplayTextUppercasePref = findPreference(KEY_SCREENSAVER_DISPLAY_TEXT_UPPERCASE)
            mBoldDigitalClockPref = findPreference(KEY_SCREENSAVER_DIGITAL_CLOCK_IN_BOLD)
            mItalicDigitalClockPref = findPreference(KEY_SCREENSAVER_DIGITAL_CLOCK_IN_ITALIC)
            mBoldBatteryPref = findPreference(KEY_SCREENSAVER_BATTERY_IN_BOLD)
            mItalicBatteryPref = findPreference(KEY_SCREENSAVER_BATTERY_IN_ITALIC)
            mBoldDatePref = findPreference(KEY_SCREENSAVER_DATE_IN_BOLD)
            mItalicDatePref = findPreference(KEY_SCREENSAVER_DATE_IN_ITALIC)
            mBoldNextAlarmPref = findPreference(KEY_SCREENSAVER_NEXT_ALARM_IN_BOLD)
            mItalicNextAlarmPref = findPreference(KEY_SCREENSAVER_NEXT_ALARM_IN_ITALIC)
            mKeepScreenOnPref = findPreference(KEY_SCREENSAVER_KEEP_SCREEN_ON)
            mScreensaverBackgroundImagePref = findPreference(KEY_SCREENSAVER_BACKGROUND_IMAGE)
            mScreensaverBlurIntensityPref = findPreference(KEY_SCREENSAVER_BLUR_INTENSITY)
            mScreensaverPreviewPref = findPreference(KEY_SCREENSAVER_PREVIEW)
            mScreensaverMainSettingsPref = findPreference(KEY_SCREENSAVER_DAYDREAM_SETTINGS)

            mClockStyleValues = resources.getStringArray(R.array.clock_style_values)
            mAnalogClock = mClockStyleValues!![0]
            mMaterialAnalogClock = mClockStyleValues!![1]
            mDigitalClock = mClockStyleValues!![2]

            setupPreferences()

            onRefreshPreferencesState()
        }

        override fun onResume() {
            super.onResume()

            restoreCustomFileDialogIfNeeded(KEY_SCREENSAVER_DIGITAL_CLOCK_FONT, mDigitalClockFontPref!!, fontPickerLauncher, null)

            restoreCustomFileDialogIfNeeded(KEY_SCREENSAVER_BACKGROUND_IMAGE, mScreensaverBackgroundImagePref!!, imagePickerLauncher,
                object : OnPreferenceDeleted {
                    override fun onDeleted() {
                        invalidatePreferencesVisibility()
                    }
                })
        }

        override fun onPreferenceChange(pref: Preference, newValue: Any): Boolean {
            when (pref.key) {
                KEY_SCREENSAVER_CLOCK_STYLE, KEY_SCREENSAVER_CLOCK_DIAL, KEY_SCREENSAVER_CLOCK_DIAL_MATERIAL,
                KEY_SCREENSAVER_CLOCK_SECOND_HAND -> {
                    val preference = pref as ListPreference
                    val index = preference.findIndexOfValue(newValue as String)
                    preference.summary = preference.entries[index]
                }

                KEY_SCREENSAVER_DISPLAY_NEXT_ALARM, KEY_DISPLAY_SCREENSAVER_BATTERY, KEY_DISPLAY_SCREENSAVER_CLOCK_SECONDS,
                KEY_SCREENSAVER_DISPLAY_TEXT_UPPERCASE, KEY_SCREENSAVER_DIGITAL_CLOCK_IN_BOLD, KEY_SCREENSAVER_DIGITAL_CLOCK_IN_ITALIC,
                KEY_SCREENSAVER_BATTERY_IN_BOLD, KEY_SCREENSAVER_BATTERY_IN_ITALIC, KEY_SCREENSAVER_DATE_IN_BOLD,
                KEY_SCREENSAVER_DATE_IN_ITALIC, KEY_SCREENSAVER_NEXT_ALARM_IN_BOLD, KEY_SCREENSAVER_NEXT_ALARM_IN_ITALIC,
                KEY_SCREENSAVER_KEEP_SCREEN_ON, KEY_SCREENSAVER_CLOCK_DYNAMIC_COLORS ->
                    Utils.performHapticFeedback(view, isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)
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
                KEY_SCREENSAVER_PREVIEW -> launchPreview()

                KEY_SCREENSAVER_DAYDREAM_SETTINGS -> {
                    val dialogSSMainSettingsIntent = Intent(Settings.ACTION_DREAM_SETTINGS)
                    dialogSSMainSettingsIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(dialogSSMainSettingsIntent)
                }

                KEY_SCREENSAVER_DIGITAL_CLOCK_FONT -> selectCustomFile(mDigitalClockFontPref!!, fontPickerLauncher,
                    SettingsDAO.getScreensaverDigitalClockFont(getPrefs()), KEY_SCREENSAVER_DIGITAL_CLOCK_FONT, true, false, null)

                KEY_SCREENSAVER_BACKGROUND_IMAGE -> selectCustomFile(mScreensaverBackgroundImagePref!!, imagePickerLauncher,
                    SettingsDAO.getScreensaverBackgroundImage(getPrefs()), KEY_SCREENSAVER_BACKGROUND_IMAGE, false, false,
                    object : OnPreferenceDeleted {
                        override fun onDeleted() {
                            invalidatePreferencesVisibility()
                        }
                    })
            }

            return true
        }

        override fun isPreferenceVisible(pref: Preference, key: String): Boolean {
            return when (key) {
                KEY_SCREENSAVER_CLOCK_DYNAMIC_COLORS -> SdkUtils.isAtLeastAndroid12()
                    && mClockStylePref!!.value != mMaterialAnalogClock

                KEY_SCREENSAVER_CLOCK_COLOR_PICKER -> mClockStylePref!!.value != mMaterialAnalogClock
                    && areCustomColorsEnabled()

                KEY_SCREENSAVER_DATE_COLOR_PICKER -> shouldDisplayGeneralColors()

                KEY_SCREENSAVER_NEXT_ALARM_COLOR_PICKER -> mDisplayNextAlarmPref!!.isChecked && shouldDisplayGeneralColors()

                KEY_SCREENSAVER_BATTERY_COLOR_PICKER -> mDisplayBatteryPref!!.isChecked && shouldDisplayGeneralColors()

                KEY_SCREENSAVER_CLOCK_DIAL -> mClockStylePref!!.value == mAnalogClock

                KEY_SCREENSAVER_CLOCK_DIAL_MATERIAL -> mClockStylePref!!.value == mMaterialAnalogClock

                KEY_SCREENSAVER_ANALOG_CLOCK_SIZE -> mClockStylePref!!.value != mDigitalClock

                KEY_SCREENSAVER_CLOCK_SECOND_HAND -> mClockStylePref!!.value == mAnalogClock
                    && mDisplaySecondsPref!!.isChecked

                KEY_SCREENSAVER_DIGITAL_CLOCK_FONT, KEY_SCREENSAVER_DIGITAL_CLOCK_FONT_SIZE, KEY_SCREENSAVER_DIGITAL_CLOCK_IN_BOLD,
                KEY_SCREENSAVER_DIGITAL_CLOCK_IN_ITALIC -> mClockStylePref!!.value == mDigitalClock

                KEY_SCREENSAVER_NEXT_ALARM_IN_BOLD, KEY_SCREENSAVER_NEXT_ALARM_IN_ITALIC -> mDisplayNextAlarmPref!!.isChecked

                KEY_SCREENSAVER_BATTERY_IN_BOLD, KEY_SCREENSAVER_BATTERY_IN_ITALIC -> mDisplayBatteryPref!!.isChecked

                KEY_SCREENSAVER_BLUR_INTENSITY -> SdkUtils.isAtLeastAndroid12()
                    && !TextUtils.isEmpty(SettingsDAO.getScreensaverBackgroundImage(getPrefs()))

                else -> super.isPreferenceVisible(pref, key)
            }
        }

        override fun shouldShowPreviewMenu(): Boolean {
            return true
        }

        override fun onPreviewMenuClicked() {
            launchPreview()
        }

        override fun onRefreshPreferencesState() {
            invalidatePreferencesVisibility()
        }

        private fun setupPreferences() {
            mClockStylePref!!.summary = mClockStylePref!!.entry
            mClockStylePref!!.setOnPreferenceChangeListener(this)

            mClockDialPref!!.summary = mClockDialPref!!.entry
            mClockDialPref!!.setOnPreferenceChangeListener(this)

            mClockDialMaterialPref!!.summary = mClockDialMaterialPref!!.entry
            mClockDialMaterialPref!!.setOnPreferenceChangeListener(this)

            mDigitalClockFontPref!!.setTitle(getString(
                if (SettingsDAO.getScreensaverDigitalClockFont(getPrefs()) == null)
                    R.string.custom_font_title
                else
                    R.string.custom_font_title_variant))
            mDigitalClockFontPref!!.setOnPreferenceClickListener(this)

            mDisplayTextUppercasePref!!.setOnPreferenceChangeListener(this)
            mDisplaySecondsPref!!.setOnPreferenceChangeListener(this)

            mClockSecondHandPref!!.summary = mClockSecondHandPref!!.entry
            mClockSecondHandPref!!.setOnPreferenceChangeListener(this)

            mDisplayNextAlarmPref!!.setOnPreferenceChangeListener(this)
            mDisplayBatteryPref!!.setOnPreferenceChangeListener(this)

            if (SdkUtils.isAtLeastAndroid12()) {
                mClockDynamicColorPref!!.setOnPreferenceChangeListener(this)
            }

            mBoldDigitalClockPref!!.setOnPreferenceChangeListener(this)

            mItalicBatteryPref!!.setOnPreferenceChangeListener(this)

            mBoldBatteryPref!!.setOnPreferenceChangeListener(this)

            mItalicDigitalClockPref!!.setOnPreferenceChangeListener(this)

            mBoldDatePref!!.setOnPreferenceChangeListener(this)

            mItalicDatePref!!.setOnPreferenceChangeListener(this)

            mBoldNextAlarmPref!!.setOnPreferenceChangeListener(this)

            mItalicNextAlarmPref!!.setOnPreferenceChangeListener(this)

            mKeepScreenOnPref!!.setOnPreferenceChangeListener(this)

            val screensaverBackgroundImage = SettingsDAO.getScreensaverBackgroundImage(getPrefs())
            mScreensaverBackgroundImagePref!!.setTitle(getString(
                if (screensaverBackgroundImage == null)
                    R.string.background_image_title
                else
                    R.string.background_image_title_variant))
            mScreensaverBackgroundImagePref!!.setOnPreferenceClickListener(this)

            mScreensaverPreviewPref!!.setOnPreferenceClickListener(this)

            mScreensaverMainSettingsPref!!.setOnPreferenceClickListener(this)
        }

        private fun launchPreview() {
            val previewIntent = Intent(requireContext(), ScreensaverActivity::class.java)

            ThemeUtils.startActivityWithTransition(requireContext(), previewIntent, SettingsDAO.isFadeTransitionsEnabled(getPrefs()))
        }

        private fun areCustomColorsEnabled(): Boolean {
            return !SdkUtils.isAtLeastAndroid12()
                || mClockDynamicColorPref == null
                || mClockDynamicColorPref!!.isChecked == false
        }

        private fun shouldDisplayGeneralColors(): Boolean {
            return areCustomColorsEnabled() || mClockStylePref!!.value == mMaterialAnalogClock
        }
    }
}
