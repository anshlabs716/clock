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
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat

import com.anshlabs.clock.R
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.base.BaseSettingsScreenFragment
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_COMPACT_TIMERS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_TIMER_DELETE_BUTTON
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_TIMER_END_TIME
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_TIMER_RINGTONE_TITLE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_TIMER_STATE_INDICATOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_EXPIRED_TIMER_INDICATOR_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_INVERT_TIMER_BUTTON_POSITIONS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_MISSED_TIMER_INDICATOR_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_PAUSED_TIMER_INDICATOR_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_RUNNING_TIMER_INDICATOR_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_BACKGROUND_IMAGE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_BLUR_INTENSITY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_COLOR_CATEGORY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_DISPLAY_TEXT_SHADOW
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_FONT_CATEGORY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_PREVIEW
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_RINGTONE_TITLE_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_SHADOW_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_SHADOW_OFFSET
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TRANSPARENT_BACKGROUND_FOR_EXPIRED_TIMER
import com.anshlabs.clock.settings.PreferencesKeys.FILE_TIMER_BACKGROUND
import com.anshlabs.clock.settings.custompreference.CustomSliderPreference
import com.anshlabs.clock.uicomponents.toast.CustomToast
import com.anshlabs.clock.utils.FileUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils

class TimerDisplayCustomizationFragment : BaseSettingsScreenFragment(),
    Preference.OnPreferenceChangeListener, Preference.OnPreferenceClickListener {

    @JvmField
    var mDisplayCompactTimersPref: SwitchPreferenceCompat? = null

    @JvmField
    var mDisplayDeleteButtonPref: SwitchPreferenceCompat? = null

    @JvmField
    var mDisplayTimerEndTimePref: SwitchPreferenceCompat? = null

    @JvmField
    var mInvertTimerButtonPositionsPref: SwitchPreferenceCompat? = null

    @JvmField
    var mTransparentBackgroundPref: SwitchPreferenceCompat? = null

    @JvmField
    var mDisplayTimerStateIndicatorPref: SwitchPreferenceCompat? = null

    @JvmField
    var mDisplayRingtoneTitlePref: SwitchPreferenceCompat? = null

    @JvmField
    var mDisplayTextShadowPref: SwitchPreferenceCompat? = null

    @JvmField
    var mTimerBackgroundImagePref: Preference? = null

    @JvmField
    var mTimerBlurIntensityPref: CustomSliderPreference? = null

    @JvmField
    var mTimerPreviewPref: Preference? = null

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

            val safeTitle = FileUtils.toSafeFileName(FILE_TIMER_BACKGROUND)
            val oldImagePath = getPrefs().getString(KEY_TIMER_BACKGROUND_IMAGE, null)

            AppExecutors.getBackgroundPool().execute {
                // Delete the old image if it exists
                FileUtils.clearFile(oldImagePath)

                // Copy the new image to the device's protected storage
                val copiedUri = FileUtils.copyFileToDeviceProtectedStorage(appContext, sourceUri, safeTitle)

                // Save the new path
                if (copiedUri != null) {
                    getPrefs().edit().putString(KEY_TIMER_BACKGROUND_IMAGE, copiedUri.path).apply()
                }

                AppExecutors.getMainThread().post {
                    if (copiedUri != null) {
                        CustomToast.show(appContext, style, font, R.string.background_image_toast_message_selected)
                    } else {
                        CustomToast.show(appContext, style, font, R.string.image_message_error)
                    }

                    if (!isAdded
                        || mTimerBackgroundImagePref == null
                        || mTimerBlurIntensityPref == null) {
                        return@post
                    }

                    if (copiedUri != null) {
                        mTimerBackgroundImagePref!!.setTitle(getString(R.string.background_image_title_variant))
                    } else {
                        mTimerBackgroundImagePref!!.setTitle(getString(R.string.background_image_title))
                    }

                    invalidatePreferencesVisibility()
                }
            }
        }

    override fun getFragmentTitle(): String {
        return getString(R.string.display_settings_title)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        addPreferencesFromResource(R.xml.settings_timer_display)

        mDisplayCompactTimersPref = findPreference(KEY_DISPLAY_COMPACT_TIMERS)
        mDisplayDeleteButtonPref = findPreference(KEY_DISPLAY_TIMER_DELETE_BUTTON)
        mDisplayTimerEndTimePref = findPreference(KEY_DISPLAY_TIMER_END_TIME)
        mInvertTimerButtonPositionsPref = findPreference(KEY_INVERT_TIMER_BUTTON_POSITIONS)
        mTransparentBackgroundPref = findPreference(KEY_TRANSPARENT_BACKGROUND_FOR_EXPIRED_TIMER)
        mDisplayTimerStateIndicatorPref = findPreference(KEY_DISPLAY_TIMER_STATE_INDICATOR)
        mDisplayRingtoneTitlePref = findPreference(KEY_DISPLAY_TIMER_RINGTONE_TITLE)
        mDisplayTextShadowPref = findPreference(KEY_TIMER_DISPLAY_TEXT_SHADOW)
        mTimerBackgroundImagePref = findPreference(KEY_TIMER_BACKGROUND_IMAGE)
        mTimerBlurIntensityPref = findPreference(KEY_TIMER_BLUR_INTENSITY)
        mTimerPreviewPref = findPreference(KEY_TIMER_PREVIEW)

        setupPreferences()

        onRefreshPreferencesState()
    }

    override fun onResume() {
        super.onResume()

        restoreCustomFileDialogIfNeeded(KEY_TIMER_BACKGROUND_IMAGE, mTimerBackgroundImagePref!!, imagePickerLauncher,
            object : OnPreferenceDeleted {
                override fun onDeleted() {
                    invalidatePreferencesVisibility()
                }
            })
    }

    override fun onPreferenceChange(pref: Preference, newValue: Any): Boolean {
        when (pref.key) {
            KEY_DISPLAY_COMPACT_TIMERS, KEY_DISPLAY_TIMER_DELETE_BUTTON, KEY_DISPLAY_TIMER_END_TIME,
            KEY_INVERT_TIMER_BUTTON_POSITIONS, KEY_TRANSPARENT_BACKGROUND_FOR_EXPIRED_TIMER,
            KEY_DISPLAY_TIMER_STATE_INDICATOR, KEY_DISPLAY_TIMER_RINGTONE_TITLE, KEY_TIMER_DISPLAY_TEXT_SHADOW ->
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
            KEY_TIMER_BACKGROUND_IMAGE -> selectCustomFile(mTimerBackgroundImagePref!!, imagePickerLauncher,
                SettingsDAO.getTimerBackgroundImage(getPrefs()), KEY_TIMER_BACKGROUND_IMAGE, false, false,
                object : OnPreferenceDeleted {
                    override fun onDeleted() {
                        invalidatePreferencesVisibility()
                    }
                })

            KEY_TIMER_PREVIEW -> launchPreview()
        }

        return true
    }

    override fun isPreferenceVisible(pref: Preference, key: String): Boolean {
        return when (key) {
            KEY_DISPLAY_COMPACT_TIMERS -> !ThemeUtils.isTablet() && !SettingsDAO.isSingleTimerModeEnabled(getPrefs())

            KEY_DISPLAY_TIMER_DELETE_BUTTON -> !SettingsDAO.isSingleTimerModeEnabled(getPrefs())

            KEY_TIMER_COLOR_CATEGORY -> mDisplayTimerStateIndicatorPref!!.isChecked || mDisplayRingtoneTitlePref!!.isChecked

            KEY_RUNNING_TIMER_INDICATOR_COLOR, KEY_PAUSED_TIMER_INDICATOR_COLOR, KEY_EXPIRED_TIMER_INDICATOR_COLOR,
            KEY_MISSED_TIMER_INDICATOR_COLOR -> mDisplayTimerStateIndicatorPref!!.isChecked

            KEY_TIMER_RINGTONE_TITLE_COLOR, KEY_TIMER_FONT_CATEGORY, KEY_TIMER_DISPLAY_TEXT_SHADOW ->
                mDisplayRingtoneTitlePref!!.isChecked

            KEY_TIMER_SHADOW_COLOR, KEY_TIMER_SHADOW_OFFSET -> mDisplayRingtoneTitlePref!!.isChecked
                && mDisplayTextShadowPref!!.isChecked

            KEY_TIMER_BACKGROUND_IMAGE -> !mTransparentBackgroundPref!!.isChecked

            KEY_TIMER_BLUR_INTENSITY -> SdkUtils.isAtLeastAndroid12()
                && !mTransparentBackgroundPref!!.isChecked
                && SettingsDAO.getTimerBackgroundImage(getPrefs()) != null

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
        mDisplayCompactTimersPref!!.setOnPreferenceChangeListener(this)

        mDisplayDeleteButtonPref!!.setOnPreferenceChangeListener(this)

        mDisplayTimerEndTimePref!!.setOnPreferenceChangeListener(this)

        mInvertTimerButtonPositionsPref!!.setOnPreferenceChangeListener(this)

        mTransparentBackgroundPref!!.setOnPreferenceChangeListener(this)

        mDisplayTimerStateIndicatorPref!!.setOnPreferenceChangeListener(this)

        mDisplayRingtoneTitlePref!!.setOnPreferenceChangeListener(this)

        mDisplayTextShadowPref!!.setOnPreferenceChangeListener(this)

        val isTimerBackgroundImageNull = SettingsDAO.getTimerBackgroundImage(getPrefs()) == null

        mTimerBackgroundImagePref!!.setTitle(getString(
            if (isTimerBackgroundImageNull)
                R.string.background_image_title
            else
                R.string.background_image_title_variant))
        mTimerBackgroundImagePref!!.setOnPreferenceClickListener(this)

        mTimerPreviewPref!!.setOnPreferenceClickListener(this)
    }

    private fun launchPreview() {
        val previewIntent = Intent(requireContext(), TimerDisplayPreviewActivity::class.java)

        ThemeUtils.startActivityWithTransition(requireContext(), previewIntent, SettingsDAO.isFadeTransitionsEnabled(getPrefs()))
    }
}
