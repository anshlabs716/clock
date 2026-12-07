// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings

import android.app.Activity.RESULT_OK
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.TextUtils

import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat

import com.anshlabs.clock.R
import com.anshlabs.clock.alarms.AlarmUpdateHandler
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.base.BaseSettingsScreenFragment
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.settings.PreferencesDefaultValues.AMOLED_DARK_MODE
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_ALARM_BACKGROUND_IMAGE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_BACKGROUND_IMAGE
import com.anshlabs.clock.settings.PreferencesKeys.FILE_ALARM_BACKGROUND
import com.anshlabs.clock.settings.PreferencesKeys.FILE_SPECIFIC_ALARM_BACKGROUND
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_ANALOG_CLOCK_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_BACKGROUND_AMOLED_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_BACKGROUND_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_BACKGROUND_IMAGE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_BLUR_INTENSITY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_BUTTON_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_CLOCK_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_CLOCK_DIAL
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_CLOCK_DIAL_MATERIAL
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_CLOCK_SECOND_HAND
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_CLOCK_STYLE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_DIGITAL_CLOCK_FONT_SIZE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_DISPLAY_TEXT_SHADOW
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_PREVIEW
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_SECOND_HAND_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_SHADOW_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_SHADOW_OFFSET
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_ALARM_ACTION_MESSAGE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_ALARM_SECOND_HAND
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_ALARM_TITLE_ON_SINGLE_LINE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_RINGTONE_TITLE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_SNOOZE_SELECTOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISMISS_BUTTON_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_RINGTONE_TITLE_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SLIDE_ZONE_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SLIDE_ZONE_HEIGHT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SNOOZE_BUTTON_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SNOOZE_MINUS_BUTTON_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SNOOZE_MINUS_SYMBOL_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SNOOZE_PLUS_BUTTON_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SNOOZE_PLUS_SYMBOL_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SNOOZE_SELECTOR_TEXT_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SNOOZE_ZONE_COLOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SWIPE_ACTION
import com.anshlabs.clock.settings.custompreference.ColorPickerPreference
import com.anshlabs.clock.settings.custompreference.CustomSliderPreference
import com.anshlabs.clock.uicomponents.toast.CustomToast
import com.anshlabs.clock.utils.AlarmUtils
import com.anshlabs.clock.utils.FileUtils
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.google.android.material.color.MaterialColors

import java.util.Calendar

class AlarmDisplayCustomizationFragment : BaseSettingsScreenFragment(),
    Preference.OnPreferenceChangeListener, Preference.OnPreferenceClickListener {

    private var mAlarmUpdateHandler: AlarmUpdateHandler? = null

    private var mHasSpecificImages = false

    @JvmField
    var mAlarmClockStyleValues: Array<String>? = null

    @JvmField
    var mAnalogClock: String? = null

    @JvmField
    var mMaterialAnalogClock: String? = null

    @JvmField
    var mDigitalClock: String? = null

    @JvmField
    var mAlarmClockStylePref: ListPreference? = null

    @JvmField
    var mAlarmClockDialPref: ListPreference? = null

    @JvmField
    var mAlarmClockDialMaterialPref: ListPreference? = null

    @JvmField
    var mAlarmClockSecondHandPref: ListPreference? = null

    @JvmField
    var mDisplaySecondsPref: SwitchPreferenceCompat? = null

    @JvmField
    var mSwipeActionPref: SwitchPreferenceCompat? = null

    @JvmField
    var mDisplaySnoozeSelectorPref: SwitchPreferenceCompat? = null

    @JvmField
    var mBackgroundColorPref: ColorPickerPreference? = null

    @JvmField
    var mAlarmSecondHandColorPref: ColorPickerPreference? = null

    @JvmField
    var mAlarmButtonColorPref: ColorPickerPreference? = null

    @JvmField
    var mSnoozeButtonColorPref: ColorPickerPreference? = null

    @JvmField
    var mDismissButtonColorPref: ColorPickerPreference? = null

    @JvmField
    var mDisplayTextShadowPref: SwitchPreferenceCompat? = null

    @JvmField
    var mDisplayAlarmActionMessagePref: SwitchPreferenceCompat? = null

    @JvmField
    var mDisplayAlarmTitleOnSingleLinePref: SwitchPreferenceCompat? = null

    @JvmField
    var mDisplayRingtoneTitlePref: SwitchPreferenceCompat? = null

    @JvmField
    var mAlarmBackgroundImagePref: Preference? = null

    @JvmField
    var mAlarmBlurIntensityPref: CustomSliderPreference? = null

    @JvmField
    var mAlarmPreviewPref: Preference? = null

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

            val safeTitle = FileUtils.toSafeFileName(FILE_ALARM_BACKGROUND)
            val oldImagePath = prefs.getString(KEY_ALARM_BACKGROUND_IMAGE, null)

            AppExecutors.getBackgroundPool().execute {
                // Delete the old image if it exists
                FileUtils.clearFile(oldImagePath)

                // Copy the new image to the device's protected storage
                val copiedUri = FileUtils.copyFileToDeviceProtectedStorage(appContext, sourceUri, safeTitle)

                // Save the new path
                if (copiedUri != null) {
                    prefs.edit().putString(KEY_ALARM_BACKGROUND_IMAGE, copiedUri.path).apply()
                }

                AppExecutors.getMainThread().post {
                    if (copiedUri != null) {
                        CustomToast.show(appContext, style, font, R.string.background_image_toast_message_selected)
                    } else {
                        CustomToast.show(appContext, style, font, R.string.image_message_error)
                    }

                    if (!isAdded
                        || mAlarmBackgroundImagePref == null
                        || mAlarmBlurIntensityPref == null) {
                        return@post
                    }

                    if (copiedUri != null) {
                        mAlarmBackgroundImagePref!!.setTitle(getString(R.string.background_image_title_variant))
                        invalidatePreferencesVisibility()
                    } else {
                        mAlarmBackgroundImagePref!!.setTitle(getString(R.string.background_image_title))
                        checkSpecificImagesState()
                    }
                }
            }
        }

    override fun getFragmentTitle(): String {
        return getString(R.string.display_settings_title)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mAlarmUpdateHandler = AlarmUpdateHandler(
            requireContext(), getPrefs(), getGeneralTypeface(), null, null, isVibrationsEnabled())

        addPreferencesFromResource(R.xml.settings_alarm_display)

        mAlarmClockStylePref = findPreference(KEY_ALARM_CLOCK_STYLE)
        mAlarmClockDialPref = findPreference(KEY_ALARM_CLOCK_DIAL)
        mAlarmClockDialMaterialPref = findPreference(KEY_ALARM_CLOCK_DIAL_MATERIAL)
        mDisplaySecondsPref = findPreference(KEY_DISPLAY_ALARM_SECOND_HAND)
        mAlarmClockSecondHandPref = findPreference(KEY_ALARM_CLOCK_SECOND_HAND)
        mSwipeActionPref = findPreference(KEY_SWIPE_ACTION)
        mDisplaySnoozeSelectorPref = findPreference(KEY_DISPLAY_SNOOZE_SELECTOR)
        mBackgroundColorPref = findPreference(KEY_ALARM_BACKGROUND_COLOR)
        mAlarmSecondHandColorPref = findPreference(KEY_ALARM_SECOND_HAND_COLOR)
        mAlarmButtonColorPref = findPreference(KEY_ALARM_BUTTON_COLOR)
        mSnoozeButtonColorPref = findPreference(KEY_SNOOZE_BUTTON_COLOR)
        mDismissButtonColorPref = findPreference(KEY_DISMISS_BUTTON_COLOR)
        mDisplayTextShadowPref = findPreference(KEY_ALARM_DISPLAY_TEXT_SHADOW)
        mDisplayAlarmActionMessagePref = findPreference(KEY_DISPLAY_ALARM_ACTION_MESSAGE)
        mDisplayAlarmTitleOnSingleLinePref = findPreference(KEY_DISPLAY_ALARM_TITLE_ON_SINGLE_LINE)
        mDisplayRingtoneTitlePref = findPreference(KEY_DISPLAY_RINGTONE_TITLE)
        mAlarmBackgroundImagePref = findPreference(KEY_ALARM_BACKGROUND_IMAGE)
        mAlarmBlurIntensityPref = findPreference(KEY_ALARM_BLUR_INTENSITY)
        mAlarmPreviewPref = findPreference(KEY_ALARM_PREVIEW)

        mAlarmClockStyleValues = resources.getStringArray(R.array.clock_style_values)
        mAnalogClock = mAlarmClockStyleValues!![0]
        mMaterialAnalogClock = mAlarmClockStyleValues!![1]
        mDigitalClock = mAlarmClockStyleValues!![2]

        setupPreferences()

        checkSpecificImagesState()

        onRefreshPreferencesState()
    }

    override fun onResume() {
        super.onResume()

        restoreCustomFileDialogIfNeeded(
            KEY_ALARM_BACKGROUND_IMAGE, mAlarmBackgroundImagePref!!, imagePickerLauncher,
            object : OnPreferenceDeleted {
                override fun onDeleted() {
                    onBackgroundImageDeleted()
                }
            })
    }

    override fun onDestroy() {
        mAlarmUpdateHandler = null

        super.onDestroy()
    }

    override fun onPreferenceChange(pref: Preference, newValue: Any): Boolean {
        when (pref.key) {
            KEY_ALARM_CLOCK_STYLE -> {
                val clockIndex = mAlarmClockStylePref!!.findIndexOfValue(newValue as String)
                mAlarmClockStylePref!!.summary = mAlarmClockStylePref!!.entries[clockIndex]
            }

            KEY_ALARM_CLOCK_DIAL, KEY_ALARM_CLOCK_DIAL_MATERIAL, KEY_ALARM_CLOCK_SECOND_HAND -> {
                val preference = pref as ListPreference
                val index = preference.findIndexOfValue(newValue as String)
                preference.summary = preference.entries[index]
            }

            KEY_DISPLAY_ALARM_SECOND_HAND, KEY_SWIPE_ACTION, KEY_DISPLAY_SNOOZE_SELECTOR,
            KEY_ALARM_DISPLAY_TEXT_SHADOW, KEY_DISPLAY_RINGTONE_TITLE,
            KEY_DISPLAY_ALARM_ACTION_MESSAGE, KEY_DISPLAY_ALARM_TITLE_ON_SINGLE_LINE ->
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
            KEY_ALARM_BACKGROUND_IMAGE -> selectCustomFile(mAlarmBackgroundImagePref!!, imagePickerLauncher,
                SettingsDAO.getAlarmBackgroundImage(getPrefs()), KEY_ALARM_BACKGROUND_IMAGE, false, false,
                object : OnPreferenceDeleted {
                    override fun onDeleted() {
                        onBackgroundImageDeleted()
                    }
                })

            KEY_ALARM_PREVIEW -> launchPreview()
        }

        return true
    }

    override fun isPreferenceVisible(pref: Preference, key: String): Boolean {
        return when (key) {
            KEY_ALARM_CLOCK_DIAL -> mAlarmClockStylePref!!.value == mAnalogClock
            KEY_ALARM_CLOCK_DIAL_MATERIAL -> mAlarmClockStylePref!!.value == mMaterialAnalogClock
            KEY_ALARM_BACKGROUND_AMOLED_COLOR -> isAmoledMode()
            KEY_ALARM_BACKGROUND_COLOR -> !isAmoledMode()
            KEY_ALARM_CLOCK_COLOR -> mAlarmClockStylePref!!.value != mMaterialAnalogClock
            KEY_ALARM_ANALOG_CLOCK_SIZE, KEY_DISPLAY_ALARM_SECOND_HAND -> mAlarmClockStylePref!!.value != mDigitalClock
            KEY_ALARM_CLOCK_SECOND_HAND, KEY_ALARM_SECOND_HAND_COLOR -> mAlarmClockStylePref!!.value == mAnalogClock
                && mDisplaySecondsPref!!.isChecked
            KEY_SLIDE_ZONE_HEIGHT, KEY_SLIDE_ZONE_COLOR, KEY_ALARM_BUTTON_COLOR -> mSwipeActionPref!!.isChecked
            KEY_SNOOZE_BUTTON_COLOR, KEY_DISMISS_BUTTON_COLOR -> mSwipeActionPref!!.isChecked == false
            KEY_SNOOZE_ZONE_COLOR, KEY_SNOOZE_MINUS_BUTTON_COLOR, KEY_SNOOZE_PLUS_BUTTON_COLOR, KEY_SNOOZE_SELECTOR_TEXT_COLOR,
            KEY_SNOOZE_MINUS_SYMBOL_COLOR, KEY_SNOOZE_PLUS_SYMBOL_COLOR -> mDisplaySnoozeSelectorPref!!.isChecked
            KEY_ALARM_DIGITAL_CLOCK_FONT_SIZE -> mAlarmClockStylePref!!.value == mDigitalClock
            KEY_ALARM_SHADOW_COLOR, KEY_ALARM_SHADOW_OFFSET -> mDisplayTextShadowPref!!.isChecked
            KEY_RINGTONE_TITLE_COLOR -> mDisplayRingtoneTitlePref!!.isChecked
            KEY_ALARM_BLUR_INTENSITY -> {
                if (SdkUtils.isBeforeAndroid12()) {
                    return false
                }

                if (!TextUtils.isEmpty(SettingsDAO.getAlarmBackgroundImage(getPrefs()))) {
                    return true
                }

                mHasSpecificImages
            }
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
        mAlarmClockStylePref!!.summary = mAlarmClockStylePref!!.entry
        mAlarmClockStylePref!!.setOnPreferenceChangeListener(this)

        mAlarmClockDialPref!!.summary = mAlarmClockDialPref!!.entry
        mAlarmClockDialPref!!.setOnPreferenceChangeListener(this)

        mAlarmClockDialMaterialPref!!.summary = mAlarmClockDialMaterialPref!!.entry
        mAlarmClockDialMaterialPref!!.setOnPreferenceChangeListener(this)

        val activeAccentColor = ThemeUtils.getActiveAccentColor(
            requireContext(),
            SettingsDAO.isAutoNightAccentColorEnabled(getPrefs()),
            SettingsDAO.getNightAccentColor(getPrefs()),
            SettingsDAO.getAccentColor(getPrefs())
        )
        val defaultBackgroundColor = ThemeUtils.getNightBackgroundColor(requireContext(), activeAccentColor)
        mBackgroundColorPref!!.setDefaultValue(defaultBackgroundColor)

        mDisplaySecondsPref!!.setOnPreferenceChangeListener(this)

        mAlarmClockSecondHandPref!!.summary = mAlarmClockSecondHandPref!!.entry
        mAlarmClockSecondHandPref!!.setOnPreferenceChangeListener(this)

        mSwipeActionPref!!.setOnPreferenceChangeListener(this)
        mDisplaySnoozeSelectorPref!!.setOnPreferenceChangeListener(this)

        val color = MaterialColors.getColor(requireContext(), com.google.android.material.R.attr.colorPrimaryInverse, Color.BLACK)
        mAlarmSecondHandColorPref!!.setDefaultValue(color)
        mAlarmButtonColorPref!!.setDefaultValue(color)
        mSnoozeButtonColorPref!!.setDefaultValue(color)
        mDismissButtonColorPref!!.setDefaultValue(color)

        mDisplayTextShadowPref!!.setOnPreferenceChangeListener(this)
        mDisplayAlarmActionMessagePref!!.setOnPreferenceChangeListener(this)
        mDisplayAlarmTitleOnSingleLinePref!!.setOnPreferenceChangeListener(this)
        mDisplayRingtoneTitlePref!!.setOnPreferenceChangeListener(this)

        if (SettingsDAO.getAlarmBackgroundImage(getPrefs()) == null) {
            mAlarmBackgroundImagePref!!.setTitle(getString(R.string.background_image_title))
        } else {
            mAlarmBackgroundImagePref!!.setTitle(getString(R.string.background_image_title_variant))
        }

        mAlarmBackgroundImagePref!!.setOnPreferenceClickListener(this)

        mAlarmPreviewPref!!.setOnPreferenceClickListener(this)
    }

    private fun launchPreview() {
        val previewIntent = Intent(requireContext(), AlarmDisplayPreviewActivity::class.java)
        val now = Calendar.getInstance()

        previewIntent.putExtra(AlarmUtils.EXTRA_PREVIEW_HOUR, now.get(Calendar.HOUR_OF_DAY))
        previewIntent.putExtra(AlarmUtils.EXTRA_PREVIEW_MINUTE, now.get(Calendar.MINUTE))

        ThemeUtils.startActivityWithTransition(requireContext(), previewIntent, SettingsDAO.isFadeTransitionsEnabled(getPrefs()))
    }

    private fun isAmoledMode(): Boolean {
        return ThemeUtils.isNight(resources) && SettingsDAO.getDarkMode(getPrefs()) == AMOLED_DARK_MODE
    }

    private fun checkSpecificImagesState() {
        val prefs: SharedPreferences = getPrefs()

        if (SdkUtils.isBeforeAndroid12() || !TextUtils.isEmpty(SettingsDAO.getAlarmBackgroundImage(prefs))) {
            return
        }

        val appContext: Context = requireContext().applicationContext

        AppExecutors.getDiskIO().execute {
            val state = getAlarmCustomizationsState(appContext, prefs)
            val finalHasSpecificImages = state.hasSpecificImages

            AppExecutors.getMainThread().post {
                if (!isAdded || isDetached || mAlarmBlurIntensityPref == null) {
                    return@post
                }

                if (mHasSpecificImages != finalHasSpecificImages) {
                    mHasSpecificImages = finalHasSpecificImages
                    invalidatePreferencesVisibility()
                }
            }
        }
    }

    private fun onBackgroundImageDeleted() {
        // If the global image is deleted, the specific alarm images are deleted only if the
        // "Use a custom background image for each alarm" setting is disabled.
        if (!SettingsDAO.getAlarmFeaturesToDisplay(getPrefs()).contains(VISIBLE_BACKGROUND_IMAGE)) {
            mHasSpecificImages = false

            invalidatePreferencesVisibility()

            val appContext: Context = requireContext().applicationContext
            val cr: ContentResolver = appContext.contentResolver

            AppExecutors.getDiskIO().execute {
                val currentAlarms: List<Alarm> = Alarm.getAlarms(cr, null)

                for (alarm in currentAlarms) {
                    if (!TextUtils.isEmpty(alarm.backgroundImage)
                        && alarm.backgroundImage!!.contains(FILE_SPECIFIC_ALARM_BACKGROUND)) {
                        FileUtils.clearFile(alarm.backgroundImage)
                    }
                    alarm.backgroundImage = DEFAULT_ALARM_BACKGROUND_IMAGE
                    mAlarmUpdateHandler!!.asyncUpdateAlarm(alarm, false, true)
                }
            }
        } else {
            checkSpecificImagesState()
        }
    }

    /**
     * Checks which specific customizations are applied to the alarms background images and the blur intensity.
     */
    private fun getAlarmCustomizationsState(context: Context, prefs: SharedPreferences): CustomizationState {
        val state = CustomizationState()

        try {
            val currentAlarms: List<Alarm> = Alarm.getAlarms(context.contentResolver, null)
            val globalBlur = SettingsDAO.getAlarmBlurIntensity(prefs)

            for (alarm in currentAlarms) {
                if (!state.hasSpecificImages
                    && !TextUtils.isEmpty(alarm.backgroundImage)
                    && alarm.backgroundImage!!.contains(FILE_SPECIFIC_ALARM_BACKGROUND)) {
                    state.hasSpecificImages = true
                }

                if (!state.hasSpecificBlur && alarm.blurIntensity != globalBlur) {
                    state.hasSpecificBlur = true
                }

                if (state.hasSpecificImages && state.hasSpecificBlur) {
                    break
                }
            }
        } catch (e: Exception) {
            LogUtils.e("Error checking for specific alarm customizations", e)
        }

        return state
    }

    /**
     * Utility class for storing the state of background image customizations and blur intensity.
     */
    private class CustomizationState {
        @JvmField
        var hasSpecificImages: Boolean = false

        @JvmField
        var hasSpecificBlur: Boolean = false
    }
}
