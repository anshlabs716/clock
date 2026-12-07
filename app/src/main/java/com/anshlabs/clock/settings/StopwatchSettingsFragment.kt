// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings

import android.app.Activity.RESULT_OK
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle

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
import com.anshlabs.clock.settings.PreferencesKeys.FILE_STOPWATCH_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SW_DISPLAY_MILLISECONDS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SW_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SW_LIVE_UPDATE_NOTIFICATIONS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SW_MISCELLANEOUS_CATEGORY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SW_VOLUME_DOWN_ACTION
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SW_VOLUME_DOWN_ACTION_AFTER_LONG_PRESS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SW_VOLUME_UP_ACTION
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SW_VOLUME_UP_ACTION_AFTER_LONG_PRESS
import com.anshlabs.clock.uicomponents.toast.CustomToast
import com.anshlabs.clock.utils.FileUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils

class StopwatchSettingsFragment : BaseSettingsScreenFragment(),
    Preference.OnPreferenceChangeListener, Preference.OnPreferenceClickListener {

    @JvmField
    var mStopwatchFontPref: Preference? = null

    @JvmField
    var mDisplayMillisecondsPref: SwitchPreferenceCompat? = null

    @JvmField
    var mVolumeUpActionPref: ListPreference? = null

    @JvmField
    var mVolumeUpActionAfterLongPressPref: ListPreference? = null

    @JvmField
    var mVolumeDownActionPref: ListPreference? = null

    @JvmField
    var mVolumeDownActionAfterLongPressPref: ListPreference? = null

    @JvmField
    var mLiveUpdateNotificationsPref: SwitchPreferenceCompat? = null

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

            val safeTitle = FileUtils.toSafeFileName(FILE_STOPWATCH_FONT)
            val oldFontPath = getPrefs().getString(KEY_SW_FONT, null)

            AppExecutors.getBackgroundPool().execute {
                // Delete the old font if it exists
                FileUtils.clearFile(oldFontPath)

                // Clear the font cache
                ThemeUtils.removeFontFromCache(oldFontPath)

                // Copy the new font to the device's protected storage
                val copiedUri = FileUtils.copyFileToDeviceProtectedStorage(appContext, sourceUri, safeTitle)

                // Save the new path
                if (copiedUri != null) {
                    getPrefs().edit().putString(KEY_SW_FONT, copiedUri.path).apply()
                }

                AppExecutors.getMainThread().post {
                    if (copiedUri != null) {
                        CustomToast.show(appContext, style, font, R.string.custom_font_toast_message_selected)
                    } else {
                        CustomToast.show(appContext, style, font, R.string.font_message_error)
                    }

                    if (!isAdded || mStopwatchFontPref == null) {
                        return@post
                    }

                    if (copiedUri != null) {
                        mStopwatchFontPref!!.setTitle(getString(R.string.custom_font_title_variant))
                    } else {
                        mStopwatchFontPref!!.setTitle(getString(R.string.custom_font_title))
                    }
                }
            }
        }

    override fun getFragmentTitle(): String {
        return getString(R.string.stopwatch_channel)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        addPreferencesFromResource(R.xml.settings_stopwatch)

        mStopwatchFontPref = findPreference(KEY_SW_FONT)
        mDisplayMillisecondsPref = findPreference(KEY_SW_DISPLAY_MILLISECONDS)
        mVolumeUpActionPref = findPreference(KEY_SW_VOLUME_UP_ACTION)
        mVolumeUpActionAfterLongPressPref = findPreference(KEY_SW_VOLUME_UP_ACTION_AFTER_LONG_PRESS)
        mVolumeDownActionPref = findPreference(KEY_SW_VOLUME_DOWN_ACTION)
        mVolumeDownActionAfterLongPressPref = findPreference(KEY_SW_VOLUME_DOWN_ACTION_AFTER_LONG_PRESS)
        mLiveUpdateNotificationsPref = findPreference(KEY_SW_LIVE_UPDATE_NOTIFICATIONS)

        setupPreferences()

        invalidatePreferencesVisibility()
    }

    override fun onResume() {
        super.onResume()

        restoreCustomFileDialogIfNeeded(KEY_SW_FONT, mStopwatchFontPref!!, fontPickerLauncher, null)
    }

    override fun onPreferenceChange(pref: Preference, newValue: Any): Boolean {
        when (pref.key) {
            KEY_SW_DISPLAY_MILLISECONDS, KEY_SW_LIVE_UPDATE_NOTIFICATIONS ->
                Utils.performHapticFeedback(view, isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)

            KEY_SW_VOLUME_UP_ACTION, KEY_SW_VOLUME_UP_ACTION_AFTER_LONG_PRESS, KEY_SW_VOLUME_DOWN_ACTION,
            KEY_SW_VOLUME_DOWN_ACTION_AFTER_LONG_PRESS -> {
                val preference = pref as ListPreference
                val index = preference.findIndexOfValue(newValue as String)
                preference.summary = preference.entries[index]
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
        if (pref.key == KEY_SW_FONT) {
            selectCustomFile(mStopwatchFontPref!!, fontPickerLauncher,
                SettingsDAO.getStopwatchFont(getPrefs()), KEY_SW_FONT, true, false, null)
        }

        return true
    }

    override fun isPreferenceVisible(pref: Preference, key: String): Boolean {
        return when (key) {
            KEY_SW_MISCELLANEOUS_CATEGORY, KEY_SW_LIVE_UPDATE_NOTIFICATIONS -> SdkUtils.isAtLeastAndroid16()
            else -> super.isPreferenceVisible(pref, key)
        }
    }

    private fun setupPreferences() {
        mStopwatchFontPref!!.setTitle(getString(
            if (SettingsDAO.getStopwatchFont(getPrefs()) == null)
                R.string.custom_font_title
            else
                R.string.custom_font_title_variant))
        mStopwatchFontPref!!.setOnPreferenceClickListener(this)

        mDisplayMillisecondsPref!!.setOnPreferenceChangeListener(this)

        mVolumeUpActionPref!!.setOnPreferenceChangeListener(this)
        mVolumeUpActionPref!!.summary = mVolumeUpActionPref!!.entry

        mVolumeUpActionAfterLongPressPref!!.setOnPreferenceChangeListener(this)
        mVolumeUpActionAfterLongPressPref!!.summary = mVolumeUpActionAfterLongPressPref!!.entry

        mVolumeDownActionPref!!.setOnPreferenceChangeListener(this)
        mVolumeDownActionPref!!.summary = mVolumeDownActionPref!!.entry

        mVolumeDownActionAfterLongPressPref!!.setOnPreferenceChangeListener(this)
        mVolumeDownActionAfterLongPressPref!!.summary = mVolumeDownActionAfterLongPressPref!!.entry

        mLiveUpdateNotificationsPref!!.setOnPreferenceChangeListener(this)
    }
}
