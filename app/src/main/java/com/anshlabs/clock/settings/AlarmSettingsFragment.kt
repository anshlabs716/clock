// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings

import android.app.Activity.RESULT_OK
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Typeface
import android.hardware.Sensor
import android.hardware.SensorManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.provider.BaseColumns
import android.text.TextUtils
import android.view.View

import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.LifecycleOwner
import androidx.preference.ListPreference
import androidx.preference.MultiSelectListPreference
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat

import com.anshlabs.clock.R
import com.anshlabs.clock.alarms.AlarmUpdateHandler
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.base.BaseSettingsScreenFragment
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.data.Weekdays
import com.anshlabs.clock.dialogfragment.AlarmMathHardnessLevelDialogFragment
import com.anshlabs.clock.dialogfragment.AlarmNotificationReminderDialogFragment
import com.anshlabs.clock.dialogfragment.AlarmSnoozeDurationDialogFragment
import com.anshlabs.clock.dialogfragment.AutoSilenceDurationDialogFragment
import com.anshlabs.clock.dialogfragment.VibrationPatternDialogFragment
import com.anshlabs.clock.dialogfragment.VibrationStartDelayDialogFragment
import com.anshlabs.clock.dialogfragment.VolumeCrescendoDurationDialogFragment
import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.provider.ClockContract
import com.anshlabs.clock.provider.ClockContract.AlarmsColumns
import com.anshlabs.clock.ringtone.RingtonePickerActivity
import com.anshlabs.clock.settings.PreferencesDefaultValues.ALARM_SNOOZE_DURATION_DISABLED
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_SHAKE_ACTION
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_VIBRATION_START_DELAY
import com.anshlabs.clock.settings.PreferencesDefaultValues.TIMEOUT_NEVER
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_ALARM_FLASH
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_ALARM_VIBRATE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_AUTO_SILENCE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_BACKGROUND_IMAGE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_CRESCENDO_DURATION
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_DELETE_OCCASIONAL_ALARM
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_DISABLE_DND
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_LOCK
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_MATH_HARDNESS_LEVEL
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_MISSED_ALARM_REPEAT_LIMIT
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_PAUSE_ALARM
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_SCHEDULE_ALARM
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_SNOOZE_DURATION
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TASK
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TIME_ZONE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_VIBRATION_PATTERN
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_VOLUME
import com.anshlabs.clock.settings.PreferencesKeys.FILE_ALARM_FONT
import com.anshlabs.clock.settings.PreferencesKeys.FILE_SPECIFIC_ALARM_BACKGROUND
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_DISPLAY_CUSTOMIZATION
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_FEATURES_TO_DISPLAY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_VIBRATION_CATEGORY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_VOLUME_SETTING
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ADVANCED_AUDIO_PLAYBACK
import com.anshlabs.clock.settings.PreferencesKeys.KEY_AUTO_ROUTING_TO_EXTERNAL_AUDIO_DEVICE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DEFAULT_ALARM_CATEGORY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DEFAULT_ALARM_RINGTONE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DELETE_ALARMS_WITH_CATEGORY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISABLE_DND_FOR_TRIGGERED_ALARM
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_CATEGORY_NAVIGATION_BUTTONS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_DISMISS_BUTTON
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_ENABLED_ALARM_BADGE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_ENABLED_ALARMS_FIRST
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_LOCKED_ALARMS_FIRST
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_LOW_ALARM_VOLUME_WARNING
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_TIME_REMAINING_UNTIL_NEXT_ALARM
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ENABLE_ALARM_FAB_LONG_PRESS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ENABLE_ALARM_PROXIMITY_SENSOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ENABLE_ALARM_SORTING_BY_CATEGORY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ENABLE_ALARM_VIBRATIONS_BY_DEFAULT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ENABLE_DELETE_OCCASIONAL_ALARM_BY_DEFAULT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ENABLE_SNOOZED_OR_DISMISSED_ALARM_VIBRATIONS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_EXTERNAL_AUDIO_DEVICE_VOLUME
import com.anshlabs.clock.settings.PreferencesKeys.KEY_FLIP_ACTION
import com.anshlabs.clock.settings.PreferencesKeys.KEY_HEADPHONES_BUTTON
import com.anshlabs.clock.settings.PreferencesKeys.KEY_MATERIAL_DATE_PICKER_STYLE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_MATERIAL_TIME_PICKER_STYLE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_POWER_BUTTON
import com.anshlabs.clock.settings.PreferencesKeys.KEY_REPEAT_MISSED_ALARM
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SHAKE_ACTION
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SHAKE_INTENSITY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SORT_ALARM
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SWITCH_TO_NEW_CATEGORY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SYSTEM_MEDIA_VOLUME
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TURN_ON_BACK_FLASH_FOR_TRIGGERED_ALARM
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VIBRATION_PATTERN
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VIBRATION_START_DELAY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VOLUME_BUTTONS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_WEEK_START
import com.anshlabs.clock.settings.custompreference.AlarmMathHardnessLevelPreference
import com.anshlabs.clock.settings.custompreference.AlarmNotificationReminderPreference
import com.anshlabs.clock.settings.custompreference.AlarmSnoozeDurationPreference
import com.anshlabs.clock.settings.custompreference.AlarmVolumePreference
import com.anshlabs.clock.settings.custompreference.AutoSilenceDurationPreference
import com.anshlabs.clock.settings.custompreference.CustomSliderPreference
import com.anshlabs.clock.settings.custompreference.VibrationPatternPreference
import com.anshlabs.clock.settings.custompreference.VibrationStartDelayPreference
import com.anshlabs.clock.settings.custompreference.VolumeCrescendoDurationPreference
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.uicomponents.toast.CustomToast
import com.anshlabs.clock.utils.DeviceUtils
import com.anshlabs.clock.utils.FileUtils
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.PermissionUtils
import com.anshlabs.clock.utils.RingtoneUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils

import java.util.ArrayList
import java.util.Calendar
import java.util.Objects

class AlarmSettingsFragment : BaseSettingsScreenFragment(),
    Preference.OnPreferenceChangeListener, Preference.OnPreferenceClickListener {

    private var mPendingDialogPrefKey: String? = null

    private var mAudioManager: AudioManager? = null

    private val mAudioDeviceCallback: AudioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<AudioDeviceInfo>) {
            super.onAudioDevicesAdded(addedDevices)
            if (!isAdded) {
                return
            }

            mAlarmVolumePref!!.stopRingtonePreview()

            for (device in addedDevices) {
                if (RingtoneUtils.isExternalAudioDevice(device)) {
                    refreshExternalAudioDeviceState()
                }
            }
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<AudioDeviceInfo>) {
            super.onAudioDevicesRemoved(removedDevices)
            if (!isAdded) {
                return
            }

            mExternalAudioDeviceVolumePref!!.stopRingtonePreviewForExternalAudioDevices()

            for (device in removedDevices) {
                if (RingtoneUtils.isExternalAudioDevice(device)) {
                    refreshExternalAudioDeviceState()
                    break
                }
            }
        }
    }

    private var mHasExternalAudioDeviceConnected = false
    private var mHasVibrator = false
    private var mHasBackFlash = false
    private var mHasAccelerometer = false
    private var mHasProximitySensor = false
    private var mActionNothing: String? = null

    private var mAlarmUpdateHandler: AlarmUpdateHandler? = null

    @JvmField
    var mAlarmDisplayCustomizationPref: Preference? = null

    @JvmField
    var mAlarmFontPref: Preference? = null

    @JvmField
    var mMaterialTimePickerStylePref: ListPreference? = null

    @JvmField
    var mMaterialDatePickerStylePref: ListPreference? = null

    @JvmField
    var mAlarmRingtonePref: Preference? = null

    @JvmField
    var mRepeatMissedAlarmPref: ListPreference? = null

    @JvmField
    var mAlarmVolumePref: AlarmVolumePreference? = null

    @JvmField
    var mAdvancedAudioPlaybackPref: SwitchPreferenceCompat? = null

    @JvmField
    var mAutoRoutingToExternalAudioDevicePref: SwitchPreferenceCompat? = null

    @JvmField
    var mSystemMediaVolumePref: SwitchPreferenceCompat? = null

    @JvmField
    var mExternalAudioDeviceVolumePref: CustomSliderPreference? = null

    @JvmField
    var mVibrationPatternPref: VibrationPatternPreference? = null

    @JvmField
    var mEnableAlarmVibrationsByDefaultPref: SwitchPreferenceCompat? = null

    @JvmField
    var mVibrationStartDelayPref: VibrationStartDelayPreference? = null

    @JvmField
    var mEnableSnoozedOrDismissedAlarmVibrationsPref: SwitchPreferenceCompat? = null

    @JvmField
    var mVolumeButtonsPref: ListPreference? = null

    @JvmField
    var mPowerButtonPref: ListPreference? = null

    @JvmField
    var mHeadphonesButtonPref: ListPreference? = null

    @JvmField
    var mFlipActionPref: ListPreference? = null

    @JvmField
    var mShakeActionPref: ListPreference? = null

    @JvmField
    var mSortAlarmPref: ListPreference? = null

    @JvmField
    var mDisplayEnabledAlarmsFirstPref: SwitchPreferenceCompat? = null

    @JvmField
    var mDisplayLockedAlarmsFirstPref: SwitchPreferenceCompat? = null

    @JvmField
    var mEnableAlarmSortingByCategoryPref: SwitchPreferenceCompat? = null

    @JvmField
    var mDefaultCategoryPref: ListPreference? = null

    @JvmField
    var mShouldSwitchToNewCategoryPref: SwitchPreferenceCompat? = null

    @JvmField
    var mDisplayEnabledAlarmBadgePref: SwitchPreferenceCompat? = null

    @JvmField
    var mDeleteAlarmsWithCategoryPref: SwitchPreferenceCompat? = null

    @JvmField
    var mDisplayCategoryNavigationButtonsPref: SwitchPreferenceCompat? = null

    @JvmField
    var mFeaturesToDisplayPref: MultiSelectListPreference? = null

    @JvmField
    var mEnableAlarmFabLongPressPref: SwitchPreferenceCompat? = null

    @JvmField
    var mWeekStartPref: ListPreference? = null

    @JvmField
    var mDisplayDismissButtonPref: SwitchPreferenceCompat? = null

    @JvmField
    var mDisplayTimeRemainingUntilNextAlarmPref: SwitchPreferenceCompat? = null

    @JvmField
    var mAlarmProximitySensorPref: SwitchPreferenceCompat? = null

    @JvmField
    var mDisableDNDForTriggeredAlarmPref: SwitchPreferenceCompat? = null

    @JvmField
    var mTurnOnBackFlashForTriggeredAlarmPref: SwitchPreferenceCompat? = null

    @JvmField
    var mDeleteOccasionalAlarmByDefaultPref: SwitchPreferenceCompat? = null

    @JvmField
    var mDisplayLowAlarmVolumeWarningPref: SwitchPreferenceCompat? = null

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

            val safeTitle = FileUtils.toSafeFileName(FILE_ALARM_FONT)
            val oldFontPath = prefs.getString(KEY_ALARM_FONT, null)

            AppExecutors.getBackgroundPool().execute {
                // Delete the old font if it exists
                FileUtils.clearFile(oldFontPath)

                // Clear the font cache
                ThemeUtils.removeFontFromCache(oldFontPath)

                // Copy the new font to the device's protected storage
                val copiedUri = FileUtils.copyFileToDeviceProtectedStorage(appContext, sourceUri, safeTitle)

                // Save the new path
                if (copiedUri != null) {
                    prefs.edit().putString(KEY_ALARM_FONT, copiedUri.path).apply()
                }

                AppExecutors.getMainThread().post {
                    if (copiedUri != null) {
                        CustomToast.show(appContext, style, font, R.string.custom_font_toast_message_selected)
                    } else {
                        CustomToast.show(appContext, style, font, R.string.font_message_error)
                    }

                    if (!isAdded || mAlarmFontPref == null) {
                        return@post
                    }

                    if (copiedUri != null) {
                        mAlarmFontPref!!.setTitle(getString(R.string.custom_font_title_variant))
                    } else {
                        mAlarmFontPref!!.setTitle(getString(R.string.custom_font_title))
                    }
                }
            }
        }

    override fun getFragmentTitle(): String {
        return getString(R.string.alarm_settings)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val appContext: Context = requireContext().applicationContext
        mAudioManager = appContext.getSystemService(AudioManager::class.java)
        val sensorManager = appContext.getSystemService(SensorManager::class.java)
        mAlarmUpdateHandler = AlarmUpdateHandler(
            requireContext(), getPrefs(), getGeneralTypeface(), null, null, isVibrationsEnabled())

        mHasVibrator = DeviceUtils.hasVibrator(appContext)
        mHasBackFlash = DeviceUtils.hasBackFlash(appContext)
        mHasAccelerometer = sensorManager != null && sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
        mHasProximitySensor = sensorManager != null && sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY) != null
        mActionNothing = resources.getStringArray(R.array.side_button_setting_values)[3]

        addPreferencesFromResource(R.xml.settings_alarm)

        mAlarmDisplayCustomizationPref = findPreference(KEY_ALARM_DISPLAY_CUSTOMIZATION)
        mAlarmFontPref = findPreference(KEY_ALARM_FONT)
        mMaterialTimePickerStylePref = findPreference(KEY_MATERIAL_TIME_PICKER_STYLE)
        mMaterialDatePickerStylePref = findPreference(KEY_MATERIAL_DATE_PICKER_STYLE)
        mAlarmRingtonePref = findPreference(KEY_DEFAULT_ALARM_RINGTONE)
        mRepeatMissedAlarmPref = findPreference(KEY_REPEAT_MISSED_ALARM)
        mAlarmVolumePref = findPreference(KEY_ALARM_VOLUME_SETTING)
        mAdvancedAudioPlaybackPref = findPreference(KEY_ADVANCED_AUDIO_PLAYBACK)
        mAutoRoutingToExternalAudioDevicePref = findPreference(KEY_AUTO_ROUTING_TO_EXTERNAL_AUDIO_DEVICE)
        mSystemMediaVolumePref = findPreference(KEY_SYSTEM_MEDIA_VOLUME)
        mExternalAudioDeviceVolumePref = findPreference(KEY_EXTERNAL_AUDIO_DEVICE_VOLUME)
        mEnableAlarmVibrationsByDefaultPref = findPreference(KEY_ENABLE_ALARM_VIBRATIONS_BY_DEFAULT)
        mVibrationPatternPref = findPreference(KEY_VIBRATION_PATTERN)
        mVibrationStartDelayPref = findPreference(KEY_VIBRATION_START_DELAY)
        mEnableSnoozedOrDismissedAlarmVibrationsPref = findPreference(KEY_ENABLE_SNOOZED_OR_DISMISSED_ALARM_VIBRATIONS)
        mVolumeButtonsPref = findPreference(KEY_VOLUME_BUTTONS)
        mPowerButtonPref = findPreference(KEY_POWER_BUTTON)
        mHeadphonesButtonPref = findPreference(KEY_HEADPHONES_BUTTON)
        mFlipActionPref = findPreference(KEY_FLIP_ACTION)
        mShakeActionPref = findPreference(KEY_SHAKE_ACTION)
        mSortAlarmPref = findPreference(KEY_SORT_ALARM)
        mDisplayEnabledAlarmsFirstPref = findPreference(KEY_DISPLAY_ENABLED_ALARMS_FIRST)
        mDisplayLockedAlarmsFirstPref = findPreference(KEY_DISPLAY_LOCKED_ALARMS_FIRST)
        mEnableAlarmSortingByCategoryPref = findPreference(KEY_ENABLE_ALARM_SORTING_BY_CATEGORY)
        mDefaultCategoryPref = findPreference(KEY_DEFAULT_ALARM_CATEGORY)
        mShouldSwitchToNewCategoryPref = findPreference(KEY_SWITCH_TO_NEW_CATEGORY)
        mDisplayEnabledAlarmBadgePref = findPreference(KEY_DISPLAY_ENABLED_ALARM_BADGE)
        mDeleteAlarmsWithCategoryPref = findPreference(KEY_DELETE_ALARMS_WITH_CATEGORY)
        mDisplayCategoryNavigationButtonsPref = findPreference(KEY_DISPLAY_CATEGORY_NAVIGATION_BUTTONS)
        mFeaturesToDisplayPref = findPreference(KEY_ALARM_FEATURES_TO_DISPLAY)
        mEnableAlarmFabLongPressPref = findPreference(KEY_ENABLE_ALARM_FAB_LONG_PRESS)
        mWeekStartPref = findPreference(KEY_WEEK_START)
        mDisplayDismissButtonPref = findPreference(KEY_DISPLAY_DISMISS_BUTTON)
        mDisplayTimeRemainingUntilNextAlarmPref = findPreference(KEY_DISPLAY_TIME_REMAINING_UNTIL_NEXT_ALARM)
        mAlarmProximitySensorPref = findPreference(KEY_ENABLE_ALARM_PROXIMITY_SENSOR)
        mDisableDNDForTriggeredAlarmPref = findPreference(KEY_DISABLE_DND_FOR_TRIGGERED_ALARM)
        mTurnOnBackFlashForTriggeredAlarmPref = findPreference(KEY_TURN_ON_BACK_FLASH_FOR_TRIGGERED_ALARM)
        mDeleteOccasionalAlarmByDefaultPref = findPreference(KEY_ENABLE_DELETE_OCCASIONAL_ALARM_BY_DEFAULT)
        mDisplayLowAlarmVolumeWarningPref = findPreference(KEY_DISPLAY_LOW_ALARM_VOLUME_WARNING)

        if (savedInstanceState != null) {
            mPendingDialogPrefKey = savedInstanceState.getString(KEY_PENDING_DIALOG_PREF_KEY, null)
        }

        setupPreferences()

        setupFeaturesPreference(mFeaturesToDisplayPref)

        onRefreshPreferencesState()
    }

    override fun onStart() {
        super.onStart()

        if (mAudioManager != null) {
            mAudioManager!!.registerAudioDeviceCallback(mAudioDeviceCallback, null)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        outState.putString(KEY_PENDING_DIALOG_PREF_KEY, mPendingDialogPrefKey)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupFragmentResultListeners()
    }

    override fun onResume() {
        super.onResume()

        if (mPendingDialogPrefKey != null && (mActiveDialog == null || !mActiveDialog!!.isShowing())) {
            triggerDisableSettingDialog(mPendingDialogPrefKey!!)
        }

        restoreCustomFileDialogIfNeeded(KEY_ALARM_FONT, mAlarmFontPref!!, fontPickerLauncher, null)
    }

    override fun onStop() {
        stopRingtonePreview()

        if (mAudioManager != null) {
            mAudioManager!!.unregisterAudioDeviceCallback(mAudioDeviceCallback)
        }

        super.onStop()
    }

    override fun onDestroy() {
        mAlarmUpdateHandler = null

        super.onDestroy()
    }

    override fun onPreferenceChange(pref: Preference, newValue: Any): Boolean {
        val appContext: Context = requireContext().applicationContext
        val cr: ContentResolver = appContext.contentResolver

        when (pref.key) {
            KEY_DISPLAY_LOW_ALARM_VOLUME_WARNING, KEY_DISPLAY_ENABLED_ALARMS_FIRST, KEY_DISPLAY_LOCKED_ALARMS_FIRST,
            KEY_SWITCH_TO_NEW_CATEGORY, KEY_DISPLAY_ENABLED_ALARM_BADGE, KEY_DELETE_ALARMS_WITH_CATEGORY,
            KEY_DISPLAY_CATEGORY_NAVIGATION_BUTTONS, KEY_ENABLE_ALARM_FAB_LONG_PRESS, KEY_DISPLAY_DISMISS_BUTTON,
            KEY_ENABLE_SNOOZED_OR_DISMISSED_ALARM_VIBRATIONS, KEY_ENABLE_ALARM_SORTING_BY_CATEGORY,
            KEY_DISPLAY_TIME_REMAINING_UNTIL_NEXT_ALARM, KEY_ENABLE_ALARM_PROXIMITY_SENSOR ->
                Utils.performHapticFeedback(view, isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)

            KEY_ADVANCED_AUDIO_PLAYBACK, KEY_AUTO_ROUTING_TO_EXTERNAL_AUDIO_DEVICE, KEY_SYSTEM_MEDIA_VOLUME -> {
                stopRingtonePreview()
                Utils.performHapticFeedback(view, isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)

                if (view != null) {
                    view!!.post {
                        if (isAdded) {
                            refreshExternalAudioDeviceState()
                        }
                    }
                }
            }

            KEY_REPEAT_MISSED_ALARM -> {
                val index = mRepeatMissedAlarmPref!!.findIndexOfValue(newValue as String)
                mRepeatMissedAlarmPref!!.summary = mRepeatMissedAlarmPref!!.entries[index]

                if (!SettingsDAO.getAlarmFeaturesToDisplay(getPrefs()).contains(VISIBLE_MISSED_ALARM_REPEAT_LIMIT)) {
                    val missedAlarmRepeatLimit = (newValue as String).toInt()

                    AppExecutors.getDiskIO().execute {
                        val currentAlarms: List<Alarm> = Alarm.getAlarms(cr, null)
                        for (alarm in currentAlarms) {
                            if (!alarm.lock) {
                                alarm.missedAlarmRepeatLimit = missedAlarmRepeatLimit
                                mAlarmUpdateHandler!!.asyncUpdateAlarm(alarm, false, true)
                            }
                        }
                    }
                }
            }

            KEY_ENABLE_ALARM_VIBRATIONS_BY_DEFAULT -> {
                Utils.performHapticFeedback(view, isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)

                if (newValue as Boolean) {
                    AppExecutors.getDiskIO().execute {
                        val currentAlarms: List<Alarm> = Alarm.getAlarms(cr, null)
                        for (alarm in currentAlarms) {
                            if (!alarm.lock) {
                                alarm.vibrate = true
                                mAlarmUpdateHandler!!.asyncUpdateAlarm(alarm, false, true)
                            }
                        }
                    }
                } else {
                    triggerDisableSettingDialog(KEY_ENABLE_ALARM_VIBRATIONS_BY_DEFAULT)
                    return false
                }
            }

            KEY_VOLUME_BUTTONS, KEY_POWER_BUTTON, KEY_HEADPHONES_BUTTON, KEY_FLIP_ACTION, KEY_MATERIAL_TIME_PICKER_STYLE,
            KEY_MATERIAL_DATE_PICKER_STYLE, KEY_SORT_ALARM, KEY_VIBRATION_PATTERN -> {
                val preference = pref as ListPreference
                val index = preference.findIndexOfValue(newValue as String)
                preference.summary = preference.entries[index]
            }

            KEY_SHAKE_ACTION -> {
                val index = mShakeActionPref!!.findIndexOfValue(newValue as String)
                mShakeActionPref!!.summary = mShakeActionPref!!.entries[index]
            }

            KEY_WEEK_START -> {
                val index = mWeekStartPref!!.findIndexOfValue(newValue as String)
                mWeekStartPref!!.summary = mWeekStartPref!!.entries[index]
            }

            KEY_ALARM_FEATURES_TO_DISPLAY -> {
                @Suppress("UNCHECKED_CAST")
                val newSelectedSecondaryFeatures = newValue as Set<String>
                val oldSelectedSecondaryFeatures = SettingsDAO.getAlarmFeaturesToDisplay(getPrefs())

                val timeZoneHidden = oldSelectedSecondaryFeatures.contains(VISIBLE_TIME_ZONE)
                    && !newSelectedSecondaryFeatures.contains(VISIBLE_TIME_ZONE)

                val scheduleHidden = oldSelectedSecondaryFeatures.contains(VISIBLE_SCHEDULE_ALARM)
                    && !newSelectedSecondaryFeatures.contains(VISIBLE_SCHEDULE_ALARM)

                val pauseHidden = oldSelectedSecondaryFeatures.contains(VISIBLE_PAUSE_ALARM)
                    && !newSelectedSecondaryFeatures.contains(VISIBLE_PAUSE_ALARM)

                val vibrateHidden = oldSelectedSecondaryFeatures.contains(VISIBLE_ALARM_VIBRATE)
                    && !newSelectedSecondaryFeatures.contains(VISIBLE_ALARM_VIBRATE)

                val vibrationPatternHidden = oldSelectedSecondaryFeatures.contains(VISIBLE_VIBRATION_PATTERN)
                    && !newSelectedSecondaryFeatures.contains(VISIBLE_VIBRATION_PATTERN)

                val flashHidden = oldSelectedSecondaryFeatures.contains(VISIBLE_ALARM_FLASH)
                    && !newSelectedSecondaryFeatures.contains(VISIBLE_ALARM_FLASH)

                val deleteOccasionalHidden = oldSelectedSecondaryFeatures.contains(VISIBLE_DELETE_OCCASIONAL_ALARM)
                    && !newSelectedSecondaryFeatures.contains(VISIBLE_DELETE_OCCASIONAL_ALARM)

                val dndHidden = oldSelectedSecondaryFeatures.contains(VISIBLE_DISABLE_DND)
                    && !newSelectedSecondaryFeatures.contains(VISIBLE_DISABLE_DND)

                val autoSilenceHidden = oldSelectedSecondaryFeatures.contains(VISIBLE_AUTO_SILENCE)
                    && !newSelectedSecondaryFeatures.contains(VISIBLE_AUTO_SILENCE)

                val snoozeDurationHidden = oldSelectedSecondaryFeatures.contains(VISIBLE_SNOOZE_DURATION)
                    && !newSelectedSecondaryFeatures.contains(VISIBLE_SNOOZE_DURATION)

                val missedAlarmRepeatLimitHidden = oldSelectedSecondaryFeatures.contains(VISIBLE_MISSED_ALARM_REPEAT_LIMIT)
                    && !newSelectedSecondaryFeatures.contains(VISIBLE_MISSED_ALARM_REPEAT_LIMIT)

                val mathHardnessHidden = oldSelectedSecondaryFeatures.contains(VISIBLE_MATH_HARDNESS_LEVEL)
                    && !newSelectedSecondaryFeatures.contains(VISIBLE_MATH_HARDNESS_LEVEL)

                val crescendoDurationHidden = oldSelectedSecondaryFeatures.contains(VISIBLE_CRESCENDO_DURATION)
                    && !newSelectedSecondaryFeatures.contains(VISIBLE_CRESCENDO_DURATION)

                val volumeHidden = oldSelectedSecondaryFeatures.contains(VISIBLE_VOLUME)
                    && !newSelectedSecondaryFeatures.contains(VISIBLE_VOLUME)

                val taskHidden = oldSelectedSecondaryFeatures.contains(VISIBLE_TASK)
                    && !newSelectedSecondaryFeatures.contains(VISIBLE_TASK)

                val backgroundImageHidden = oldSelectedSecondaryFeatures.contains(VISIBLE_BACKGROUND_IMAGE)
                    && !newSelectedSecondaryFeatures.contains(VISIBLE_BACKGROUND_IMAGE)

                val lockHidden = oldSelectedSecondaryFeatures.contains(VISIBLE_LOCK)
                    && !newSelectedSecondaryFeatures.contains(VISIBLE_LOCK)

                if (timeZoneHidden || scheduleHidden || pauseHidden || vibrateHidden || vibrationPatternHidden || flashHidden
                    || deleteOccasionalHidden || dndHidden || autoSilenceHidden || snoozeDurationHidden
                    || missedAlarmRepeatLimitHidden || mathHardnessHidden || crescendoDurationHidden || volumeHidden || taskHidden
                    || backgroundImageHidden || lockHidden) {

                    val alarmVolume = mAudioManager!!.getStreamVolume(AudioManager.STREAM_ALARM)

                    AppExecutors.getDiskIO().execute {
                        val currentAlarms: List<Alarm> = Alarm.getAlarms(cr, null)

                        var imageDeleted = false

                        for (alarm in currentAlarms) {
                            var alarmChanged = false

                            // First check if the alarm is locked and that the functionality is not hidden.
                            if (alarm.lock) {
                                if (lockHidden) {
                                    alarm.lock = false
                                    alarmChanged = true
                                } else {
                                    continue
                                }
                            }

                            // IMPORTANT: timeZone must be reset BEFORE schedule/date calculations,
                            // because the time zone directly dictates what the "current date" is.
                            if (timeZoneHidden && !Objects.equals("", alarm.timeZone)) {
                                alarm.timeZone = ""
                                alarmChanged = true
                            }

                            if (scheduleHidden && alarm.isSpecifiedDate()) {
                                val currentCalendar = Calendar.getInstance(alarm.getTimeZone())
                                alarm.year = currentCalendar.get(Calendar.YEAR)
                                alarm.month = currentCalendar.get(Calendar.MONTH)
                                alarm.day = currentCalendar.get(Calendar.DAY_OF_MONTH)
                                alarmChanged = true
                            }

                            if (pauseHidden && alarm.isPauseSet()) {
                                alarm.pauseStartDate = 0
                                alarm.pauseEndDate = 0
                                alarmChanged = true
                            }

                            if (vibrateHidden && alarm.vibrate != SettingsDAO.areAlarmVibrationsEnabledByDefault(getPrefs())) {
                                alarm.vibrate = SettingsDAO.areAlarmVibrationsEnabledByDefault(getPrefs())
                                alarmChanged = true
                            }

                            if (vibrationPatternHidden
                                && !Objects.equals(alarm.vibrationPattern, SettingsDAO.getVibrationPattern(getPrefs()))) {
                                alarm.vibrationPattern = SettingsDAO.getVibrationPattern(getPrefs())
                                alarmChanged = true
                            }

                            if (flashHidden && alarm.flash != SettingsDAO.shouldTurnOnBackFlashForTriggeredAlarm(getPrefs())) {
                                alarm.flash = SettingsDAO.shouldTurnOnBackFlashForTriggeredAlarm(getPrefs())
                                alarmChanged = true
                            }

                            if (deleteOccasionalHidden
                                && alarm.deleteAfterUse != SettingsDAO.isOccasionalAlarmDeletedByDefault(getPrefs())) {
                                alarm.deleteAfterUse = SettingsDAO.isOccasionalAlarmDeletedByDefault(getPrefs())
                                alarmChanged = true
                            }

                            if (dndHidden && alarm.disableDND != SettingsDAO.shouldDisableDNDForTriggeredAlarm(getPrefs())) {
                                alarm.disableDND = SettingsDAO.shouldDisableDNDForTriggeredAlarm(getPrefs())
                                alarmChanged = true
                            }

                            if (autoSilenceHidden && alarm.autoSilenceDuration != SettingsDAO.getAlarmTimeout(getPrefs())) {
                                alarm.autoSilenceDuration = SettingsDAO.getAlarmTimeout(getPrefs())
                                alarmChanged = true
                            }

                            if (snoozeDurationHidden && alarm.snoozeDuration != SettingsDAO.getSnoozeLength(getPrefs())) {
                                alarm.snoozeDuration = SettingsDAO.getSnoozeLength(getPrefs())
                                alarmChanged = true
                            }

                            if (missedAlarmRepeatLimitHidden
                                && alarm.missedAlarmRepeatLimit != SettingsDAO.getMissedAlarmRepeatLimit(getPrefs())) {
                                alarm.missedAlarmRepeatLimit = SettingsDAO.getMissedAlarmRepeatLimit(getPrefs())
                                alarmChanged = true
                            }

                            if (mathHardnessHidden
                                && !Objects.equals(alarm.mathHardnessLevel, SettingsDAO.getAlarmMathHardnessLevel(getPrefs()))) {
                                alarm.mathHardnessLevel = SettingsDAO.getAlarmMathHardnessLevel(getPrefs())
                                alarmChanged = true
                            }

                            if (crescendoDurationHidden
                                && alarm.crescendoDuration != SettingsDAO.getAlarmVolumeCrescendoDuration(getPrefs())) {
                                alarm.crescendoDuration = SettingsDAO.getAlarmVolumeCrescendoDuration(getPrefs())
                                alarmChanged = true
                            }

                            if (volumeHidden && alarm.alarmVolume != alarmVolume) {
                                alarm.alarmVolume = alarmVolume
                                alarmChanged = true
                            }

                            if (taskHidden && !TextUtils.isEmpty(alarm.taskUrl)) {
                                alarm.taskName = ""
                                alarm.taskUrl = ""
                                alarmChanged = true
                            }

                            if (backgroundImageHidden
                                && (!Objects.equals(alarm.backgroundImage, SettingsDAO.getAlarmBackgroundImage(getPrefs()))
                                    || alarm.blurIntensity != SettingsDAO.getAlarmBlurIntensity(getPrefs()))) {
                                // Delete only specific background images
                                if (!TextUtils.isEmpty(alarm.backgroundImage)
                                    && alarm.backgroundImage!!.contains(FILE_SPECIFIC_ALARM_BACKGROUND)) {
                                    FileUtils.clearFile(alarm.backgroundImage)
                                    imageDeleted = true
                                }

                                alarm.backgroundImage = SettingsDAO.getAlarmBackgroundImage(getPrefs())
                                alarm.blurIntensity = SettingsDAO.getAlarmBlurIntensity(getPrefs())
                                alarmChanged = true
                            }

                            if (alarmChanged) {
                                mAlarmUpdateHandler!!.asyncUpdateAlarm(alarm, false, false)
                            }
                        }

                        if (imageDeleted) {
                            AppExecutors.getMainThread().post {
                                CustomToast.show(
                                    appContext, getAccentStyle(), getGeneralTypeface(), R.string.background_image_toast_message_deleted)
                            }
                        }
                    }
                }

                updateFeaturesSummaries(newSelectedSecondaryFeatures)
            }

            KEY_DISABLE_DND_FOR_TRIGGERED_ALARM -> {
                Utils.performHapticFeedback(view, isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)

                if (newValue as Boolean) {
                    AppExecutors.getDiskIO().execute {
                        val currentAlarms: List<Alarm> = Alarm.getAlarms(cr, null)
                        for (alarm in currentAlarms) {
                            if (!alarm.lock) {
                                alarm.disableDND = true
                                mAlarmUpdateHandler!!.asyncUpdateAlarm(alarm, false, true)
                            }
                        }
                    }
                } else {
                    triggerDisableSettingDialog(KEY_DISABLE_DND_FOR_TRIGGERED_ALARM)
                    return false
                }
            }

            KEY_TURN_ON_BACK_FLASH_FOR_TRIGGERED_ALARM -> {
                Utils.performHapticFeedback(view, isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)

                if (newValue as Boolean) {
                    AppExecutors.getDiskIO().execute {
                        val currentAlarms: List<Alarm> = Alarm.getAlarms(cr, null)
                        for (alarm in currentAlarms) {
                            if (!alarm.lock) {
                                alarm.flash = true
                                mAlarmUpdateHandler!!.asyncUpdateAlarm(alarm, false, true)
                            }
                        }
                    }
                } else {
                    triggerDisableSettingDialog(KEY_TURN_ON_BACK_FLASH_FOR_TRIGGERED_ALARM)
                    return false
                }
            }

            KEY_ENABLE_DELETE_OCCASIONAL_ALARM_BY_DEFAULT -> {
                Utils.performHapticFeedback(view, isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)

                if (newValue as Boolean) {
                    AppExecutors.getDiskIO().execute {
                        val currentAlarms: List<Alarm> = Alarm.getAlarms(cr, null)
                        for (alarm in currentAlarms) {
                            if (!alarm.lock) {
                                alarm.deleteAfterUse = true
                                mAlarmUpdateHandler!!.asyncUpdateAlarm(alarm, false, true)
                            }
                        }
                    }
                } else {
                    triggerDisableSettingDialog(KEY_ENABLE_DELETE_OCCASIONAL_ALARM_BY_DEFAULT)
                    return false
                }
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
            KEY_ALARM_DISPLAY_CUSTOMIZATION -> animateAndShowFragment(AlarmDisplayCustomizationFragment())

            KEY_ALARM_FONT -> selectCustomFile(mAlarmFontPref!!, fontPickerLauncher, SettingsDAO.getAlarmFont(getPrefs()),
                KEY_ALARM_FONT, true, false, null)

            KEY_DEFAULT_ALARM_RINGTONE ->
                startActivity(RingtonePickerActivity.createAlarmRingtonePickerIntentForSettings(requireContext()))
        }

        return true
    }

    override fun onDisplayPreferenceDialog(pref: Preference) {
        if (pref is AutoSilenceDurationPreference) {
            val currentValue = pref.getAutoSilenceDuration()
            val dialogFragment = AutoSilenceDurationDialogFragment.newInstance(pref.key, currentValue)
            AutoSilenceDurationDialogFragment.show(parentFragmentManager, dialogFragment)
        } else if (pref is AlarmSnoozeDurationPreference) {
            val currentValue = pref.getSnoozeDuration()
            val dialogFragment = AlarmSnoozeDurationDialogFragment.newInstance(pref.key, currentValue)
            AlarmSnoozeDurationDialogFragment.show(parentFragmentManager, dialogFragment)
        } else if (pref is VolumeCrescendoDurationPreference) {
            val currentValue = pref.getVolumeCrescendoDuration()
            val dialogFragment =
                VolumeCrescendoDurationDialogFragment.newInstance(pref.key, currentValue)
            VolumeCrescendoDurationDialogFragment.show(parentFragmentManager, dialogFragment)
        } else if (pref is VibrationPatternPreference) {
            val currentValue = pref.getPattern()
            val dialogFragment = VibrationPatternDialogFragment.newInstance(pref.key, currentValue)
            VibrationPatternDialogFragment.show(parentFragmentManager, dialogFragment)
        } else if (pref is VibrationStartDelayPreference) {
            val currentValue = pref.getVibrationStartDelay()
            val dialogFragment = VibrationStartDelayDialogFragment.newInstance(pref.key, currentValue,
                currentValue == DEFAULT_VIBRATION_START_DELAY)
            VibrationStartDelayDialogFragment.show(parentFragmentManager, dialogFragment)
        } else if (pref is AlarmMathHardnessLevelPreference) {
            val currentValue = pref.getMathHardnessLevel()
            val dialogFragment =
                AlarmMathHardnessLevelDialogFragment.newInstance(pref.key, currentValue)
            AlarmMathHardnessLevelDialogFragment.show(parentFragmentManager, dialogFragment)
        } else if (pref is AlarmNotificationReminderPreference) {
            val currentValue = pref.getAlarmNotificationReminderTime()
            val dialogFragment =
                AlarmNotificationReminderDialogFragment.newInstance(pref.key, currentValue)
            AlarmNotificationReminderDialogFragment.show(parentFragmentManager, dialogFragment)
        } else {
            super.onDisplayPreferenceDialog(pref)
        }
    }

    override fun isPreferenceVisible(pref: Preference, key: String): Boolean {
        return when (key) {
            KEY_AUTO_ROUTING_TO_EXTERNAL_AUDIO_DEVICE -> mAdvancedAudioPlaybackPref!!.isChecked

            KEY_SYSTEM_MEDIA_VOLUME, KEY_HEADPHONES_BUTTON -> mAdvancedAudioPlaybackPref!!.isChecked
                && mAutoRoutingToExternalAudioDevicePref!!.isChecked

            KEY_EXTERNAL_AUDIO_DEVICE_VOLUME -> mAdvancedAudioPlaybackPref!!.isChecked
                && mAutoRoutingToExternalAudioDevicePref!!.isChecked
                && mSystemMediaVolumePref!!.isChecked == false

            KEY_ALARM_VIBRATION_CATEGORY -> mHasVibrator

            KEY_VIBRATION_PATTERN, KEY_VIBRATION_START_DELAY -> mEnableAlarmVibrationsByDefaultPref!!.isChecked

            KEY_FLIP_ACTION, KEY_SHAKE_ACTION -> mHasAccelerometer

            KEY_SHAKE_INTENSITY -> mHasAccelerometer && mShakeActionPref!!.value != mActionNothing

            KEY_DEFAULT_ALARM_CATEGORY -> {
                val hasCustomCategories = mDefaultCategoryPref != null
                    && mDefaultCategoryPref!!.entries != null
                    && mDefaultCategoryPref!!.entries.size > 1
                mEnableAlarmSortingByCategoryPref!!.isChecked && hasCustomCategories
            }

            KEY_SWITCH_TO_NEW_CATEGORY, KEY_DISPLAY_ENABLED_ALARM_BADGE, KEY_DELETE_ALARMS_WITH_CATEGORY,
            KEY_DISPLAY_CATEGORY_NAVIGATION_BUTTONS -> mEnableAlarmSortingByCategoryPref!!.isChecked

            KEY_REPEAT_MISSED_ALARM -> SettingsDAO.getAlarmTimeout(getPrefs()) != TIMEOUT_NEVER
                && SettingsDAO.getSnoozeLength(getPrefs()) != ALARM_SNOOZE_DURATION_DISABLED

            KEY_ENABLE_ALARM_PROXIMITY_SENSOR -> mHasProximitySensor

            KEY_DISABLE_DND_FOR_TRIGGERED_ALARM -> PermissionUtils.isDNDPermissionEnabled(requireContext())

            KEY_TURN_ON_BACK_FLASH_FOR_TRIGGERED_ALARM -> mHasBackFlash

            else -> super.isPreferenceVisible(pref, key)
        }
    }

    override fun onRefreshPreferencesState() {
        updateRingtonePreferences()
        refreshExternalAudioDeviceState()
        invalidatePreferencesVisibility()
    }

    private fun refreshExternalAudioDeviceState() {
        mHasExternalAudioDeviceConnected = RingtoneUtils.hasExternalAudioDeviceConnected(
            requireContext(), SettingsDAO.isAutoRoutingToExternalAudioDevice(getPrefs())
        )

        mAlarmVolumePref!!.isEnabled = !mHasExternalAudioDeviceConnected
        mExternalAudioDeviceVolumePref!!.isEnabled = mHasExternalAudioDeviceConnected

        if (mHasExternalAudioDeviceConnected) {
            mAlarmVolumePref!!.setTitle(R.string.disconnect_external_audio_device_title)
            mExternalAudioDeviceVolumePref!!.setTitle(R.string.external_audio_device_volume_title)
        } else {
            mAlarmVolumePref!!.setTitle(R.string.alarm_volume_title)
            mExternalAudioDeviceVolumePref!!.setTitle(R.string.connect_external_audio_device_title)
        }
    }

    private fun setupPreferences() {
        mAlarmDisplayCustomizationPref!!.setOnPreferenceClickListener(this)

        mAlarmFontPref!!.setTitle(getString(
            if (SettingsDAO.getAlarmFont(getPrefs()) == null)
                R.string.custom_font_title
            else
                R.string.custom_font_title_variant))
        mAlarmFontPref!!.setOnPreferenceClickListener(this)

        mMaterialTimePickerStylePref!!.setOnPreferenceChangeListener(this)
        mMaterialTimePickerStylePref!!.summary = mMaterialTimePickerStylePref!!.entry

        mMaterialDatePickerStylePref!!.setOnPreferenceChangeListener(this)
        mMaterialDatePickerStylePref!!.summary = mMaterialDatePickerStylePref!!.entry

        mAlarmRingtonePref!!.setOnPreferenceClickListener(this)

        mRepeatMissedAlarmPref!!.setOnPreferenceChangeListener(this)
        mRepeatMissedAlarmPref!!.summary = mRepeatMissedAlarmPref!!.entry

        mAdvancedAudioPlaybackPref!!.setOnPreferenceChangeListener(this)

        mAutoRoutingToExternalAudioDevicePref!!.setOnPreferenceChangeListener(this)

        mSystemMediaVolumePref!!.setOnPreferenceChangeListener(this)

        mEnableAlarmVibrationsByDefaultPref!!.setOnPreferenceChangeListener(this)

        mEnableSnoozedOrDismissedAlarmVibrationsPref!!.setOnPreferenceChangeListener(this)

        mVolumeButtonsPref!!.setOnPreferenceChangeListener(this)
        mVolumeButtonsPref!!.summary = mVolumeButtonsPref!!.entry

        mPowerButtonPref!!.setOnPreferenceChangeListener(this)
        mPowerButtonPref!!.summary = mPowerButtonPref!!.entry

        mHeadphonesButtonPref!!.setOnPreferenceChangeListener(this)
        mHeadphonesButtonPref!!.summary = mHeadphonesButtonPref!!.entry

        if (!mHasAccelerometer) {
            // DEFAULT_SHAKE_ACTION --> Nothing
            mFlipActionPref!!.value = DEFAULT_SHAKE_ACTION
            mShakeActionPref!!.value = DEFAULT_SHAKE_ACTION
        } else {
            mFlipActionPref!!.summary = mFlipActionPref!!.entry
            mFlipActionPref!!.setOnPreferenceChangeListener(this)
            mShakeActionPref!!.summary = mShakeActionPref!!.entry
            mShakeActionPref!!.setOnPreferenceChangeListener(this)
        }

        mSortAlarmPref!!.setOnPreferenceChangeListener(this)
        mSortAlarmPref!!.summary = mSortAlarmPref!!.entry

        mDisplayEnabledAlarmsFirstPref!!.setOnPreferenceChangeListener(this)

        mDisplayLockedAlarmsFirstPref!!.setOnPreferenceChangeListener(this)

        mEnableAlarmSortingByCategoryPref!!.setOnPreferenceChangeListener(this)

        setupDefaultCategoryPref()

        mShouldSwitchToNewCategoryPref!!.setOnPreferenceChangeListener(this)

        mDisplayEnabledAlarmBadgePref!!.setOnPreferenceChangeListener(this)

        mDeleteAlarmsWithCategoryPref!!.setOnPreferenceChangeListener(this)

        mDisplayCategoryNavigationButtonsPref!!.setOnPreferenceChangeListener(this)

        mFeaturesToDisplayPref!!.setOnPreferenceChangeListener(this)

        mEnableAlarmFabLongPressPref!!.setOnPreferenceChangeListener(this)

        // Set the default first day of the week programmatically
        val weekdayOrder: Weekdays.Order = SettingsDAO.getWeekdayOrder(getPrefs())
        val firstDay = weekdayOrder.getCalendarDays().get(0)
        val value = firstDay.toString()
        val index = mWeekStartPref!!.findIndexOfValue(value)
        mWeekStartPref!!.setValueIndex(index)
        mWeekStartPref!!.summary = mWeekStartPref!!.entries[index]
        mWeekStartPref!!.setOnPreferenceChangeListener(this)

        mDisplayDismissButtonPref!!.setOnPreferenceChangeListener(this)

        mDisplayTimeRemainingUntilNextAlarmPref!!.setOnPreferenceChangeListener(this)

        mAlarmProximitySensorPref!!.setOnPreferenceChangeListener(this)

        mDisableDNDForTriggeredAlarmPref!!.setOnPreferenceChangeListener(this)

        mTurnOnBackFlashForTriggeredAlarmPref!!.setOnPreferenceChangeListener(this)

        mDeleteOccasionalAlarmByDefaultPref!!.setOnPreferenceChangeListener(this)

        mDisplayLowAlarmVolumeWarningPref!!.setOnPreferenceChangeListener(this)

        updateFeaturesSummaries(SettingsDAO.getAlarmFeaturesToDisplay(getPrefs()))
    }

    private fun setupDefaultCategoryPref() {
        mDefaultCategoryPref!!.summaryProvider = ListPreference.SimpleSummaryProvider.getInstance()

        val appContext: Context = requireContext().applicationContext
        val cr: ContentResolver = appContext.contentResolver

        AppExecutors.getDiskIO().execute {
            val entriesList: MutableList<CharSequence> = ArrayList()
            val valuesList: MutableList<CharSequence> = ArrayList()

            // Add the "Default" category in the first position
            entriesList.add(appContext.getString(R.string.label_default))
            valuesList.add(Alarm.DEFAULT_CATEGORY_ID.toString())

            // Retrieve custom categories
            cr.query(
                ClockContract.CategoryColumns.CONTENT_URI,
                arrayOf(BaseColumns._ID, ClockContract.CategoryColumns.NAME),
                null,
                null,
                ClockContract.CategoryColumns.SORT_ORDER + " ASC"
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idIndex = cursor.getColumnIndexOrThrow(BaseColumns._ID)
                    val nameIndex = cursor.getColumnIndexOrThrow(ClockContract.CategoryColumns.NAME)

                    do {
                        entriesList.add(cursor.getString(nameIndex))
                        valuesList.add(cursor.getLong(idIndex).toString())
                    } while (cursor.moveToNext())
                }
            }

            AppExecutors.getMainThread().post {
                if (isAdded && entriesList.size > 1) {
                    val entries: Array<CharSequence> = entriesList.toTypedArray()
                    val entryValues: Array<CharSequence> = valuesList.toTypedArray()

                    mDefaultCategoryPref!!.setEntries(entries)
                    mDefaultCategoryPref!!.setEntryValues(entryValues)

                    // If the category no longer exists, it reverts to "Default".
                    val currentValue = mDefaultCategoryPref!!.value
                    var valueExists = false
                    for (value in entryValues) {
                        if (value.toString() == currentValue) {
                            valueExists = true
                            break
                        }
                    }

                    if (!valueExists) {
                        mDefaultCategoryPref!!.value = Alarm.DEFAULT_CATEGORY_ID.toString()
                    }

                    if (mEnableAlarmSortingByCategoryPref!!.isChecked) {
                        invalidatePreferencesVisibility()
                    }
                }
            }
        }
    }

    private fun updateFeaturesSummaries(selectedFeatures: Set<String>) {
        val generalSummary = getString(R.string.alarm_settings_general_summary)

        mEnableAlarmVibrationsByDefaultPref!!.summary =
            if (selectedFeatures.contains(VISIBLE_ALARM_VIBRATE)) generalSummary else null

        mTurnOnBackFlashForTriggeredAlarmPref!!.summary =
            if (selectedFeatures.contains(VISIBLE_ALARM_FLASH)) generalSummary else null

        mDeleteOccasionalAlarmByDefaultPref!!.summary =
            if (selectedFeatures.contains(VISIBLE_DELETE_OCCASIONAL_ALARM)) generalSummary else null

        mDisableDNDForTriggeredAlarmPref!!.summary =
            if (selectedFeatures.contains(VISIBLE_DISABLE_DND)) generalSummary else null
    }

    private fun setupFragmentResultListeners() {
        val parentFragmentManager: FragmentManager = getParentFragmentManager()
        val viewLifecycleOwner: LifecycleOwner = getViewLifecycleOwner()
        val appContext: Context = requireContext().applicationContext
        val cr: ContentResolver = appContext.contentResolver

        // Alarm auto silence duration preference
        parentFragmentManager.setFragmentResultListener(AutoSilenceDurationDialogFragment.REQUEST_KEY, viewLifecycleOwner,
            { requestKey, bundle ->
                val key = bundle.getString(AutoSilenceDurationDialogFragment.RESULT_PREF_KEY)
                val newValue = bundle.getInt(AutoSilenceDurationDialogFragment.AUTO_SILENCE_DURATION_VALUE)

                if (key != null) {
                    val pref = findPreference<AutoSilenceDurationPreference>(key)
                    if (pref != null) {
                        pref.setAutoSilenceDuration(newValue)

                        blockSearchResetForAWhile()

                        if (view != null) {
                            view!!.post(this::invalidatePreferencesVisibility)
                        }

                        if (!SettingsDAO.getAlarmFeaturesToDisplay(getPrefs()).contains(VISIBLE_AUTO_SILENCE)) {
                            AppExecutors.getDiskIO().execute {
                                val currentAlarms: List<Alarm> = Alarm.getAlarms(cr, null)
                                for (alarm in currentAlarms) {
                                    if (!alarm.lock) {
                                        alarm.autoSilenceDuration = newValue
                                        mAlarmUpdateHandler!!.asyncUpdateAlarm(alarm, false, true)
                                    }
                                }
                            }
                        }
                    }
                }
            })

        // Alarm snooze duration preference
        parentFragmentManager.setFragmentResultListener(AlarmSnoozeDurationDialogFragment.REQUEST_KEY, viewLifecycleOwner,
            { requestKey, bundle ->
                val key = bundle.getString(AlarmSnoozeDurationDialogFragment.RESULT_PREF_KEY)
                val newValue = bundle.getInt(AlarmSnoozeDurationDialogFragment.ALARM_SNOOZE_DURATION_VALUE)

                if (key != null) {
                    val pref = findPreference<AlarmSnoozeDurationPreference>(key)
                    if (pref != null) {
                        pref.setSnoozeDuration(newValue)

                        blockSearchResetForAWhile()

                        if (view != null) {
                            view!!.post(this::invalidatePreferencesVisibility)
                        }

                        if (!SettingsDAO.getAlarmFeaturesToDisplay(getPrefs()).contains(VISIBLE_SNOOZE_DURATION)) {
                            AppExecutors.getDiskIO().execute {
                                val currentAlarms: List<Alarm> = Alarm.getAlarms(cr, null)
                                for (alarm in currentAlarms) {
                                    if (!alarm.lock) {
                                        alarm.snoozeDuration = newValue
                                        mAlarmUpdateHandler!!.asyncUpdateAlarm(alarm, false, true)
                                    }
                                }
                            }
                        }
                    }
                }
            })

        // Alarm volume crescendo duration preference
        parentFragmentManager.setFragmentResultListener(VolumeCrescendoDurationDialogFragment.REQUEST_KEY, viewLifecycleOwner,
            { requestKey, bundle ->
                val key = bundle.getString(VolumeCrescendoDurationDialogFragment.RESULT_PREF_KEY)
                val newValue = bundle.getInt(VolumeCrescendoDurationDialogFragment.VOLUME_CRESCENDO_DURATION_VALUE)

                if (key != null) {
                    val pref = findPreference<VolumeCrescendoDurationPreference>(key)
                    if (pref != null) {
                        pref.setVolumeCrescendoDuration(newValue)

                        if (!SettingsDAO.getAlarmFeaturesToDisplay(getPrefs()).contains(VISIBLE_CRESCENDO_DURATION)) {
                            AppExecutors.getDiskIO().execute {
                                val currentAlarms: List<Alarm> = Alarm.getAlarms(cr, null)
                                for (alarm in currentAlarms) {
                                    if (!alarm.lock) {
                                        alarm.crescendoDuration = newValue
                                        mAlarmUpdateHandler!!.asyncUpdateAlarm(alarm, false, true)
                                    }
                                }
                            }
                        }
                    }
                }
            })

        // Vibration pattern preference
        parentFragmentManager.setFragmentResultListener(VibrationPatternDialogFragment.REQUEST_KEY, viewLifecycleOwner,
            { requestKey, bundle ->
                val key = bundle.getString(VibrationPatternDialogFragment.RESULT_PREF_KEY)
                val newValue = bundle.getString(VibrationPatternDialogFragment.RESULT_PATTERN_KEY)

                if (key != null && newValue != null) {
                    val pref = findPreference<VibrationPatternPreference>(key)
                    if (pref != null) {
                        pref.setPattern(newValue)

                        if (!SettingsDAO.getAlarmFeaturesToDisplay(getPrefs()).contains(VISIBLE_VIBRATION_PATTERN)) {
                            AppExecutors.getDiskIO().execute {
                                val currentAlarms: List<Alarm> = Alarm.getAlarms(cr, null)
                                for (alarm in currentAlarms) {
                                    if (!alarm.lock) {
                                        alarm.vibrationPattern = newValue
                                        mAlarmUpdateHandler!!.asyncUpdateAlarm(alarm, false, true)
                                    }
                                }
                            }
                        }
                    }
                }
            })

        // Vibration start delay preference
        parentFragmentManager.setFragmentResultListener(VibrationStartDelayDialogFragment.REQUEST_KEY, viewLifecycleOwner,
            { requestKey, bundle ->
                val key = bundle.getString(VibrationStartDelayDialogFragment.RESULT_PREF_KEY)
                val newValue = bundle.getInt(VibrationStartDelayDialogFragment.VIBRATION_DELAY_VALUE)

                if (key != null) {
                    val pref = findPreference<VibrationStartDelayPreference>(key)
                    if (pref != null) {
                        pref.setVibrationStartDelay(newValue)
                    }
                }
            })

        // Math hardness preference
        parentFragmentManager.setFragmentResultListener(AlarmMathHardnessLevelDialogFragment.REQUEST_KEY, viewLifecycleOwner,
            { requestKey, bundle ->
                val key = bundle.getString(AlarmMathHardnessLevelDialogFragment.RESULT_PREF_KEY)
                val newValue = bundle.getString(AlarmMathHardnessLevelDialogFragment.RESULT_MATH_HARDNESS_LEVEL)

                if (key != null && newValue != null) {
                    val pref = findPreference<AlarmMathHardnessLevelPreference>(key)
                    if (pref != null) {
                        pref.setMathHardnessLevel(newValue)
                    }

                    if (!SettingsDAO.getAlarmFeaturesToDisplay(getPrefs()).contains(VISIBLE_MATH_HARDNESS_LEVEL)) {
                        AppExecutors.getDiskIO().execute {
                            val currentAlarms: List<Alarm> = Alarm.getAlarms(cr, null)
                            for (alarm in currentAlarms) {
                                if (!alarm.lock) {
                                    alarm.mathHardnessLevel = newValue
                                    mAlarmUpdateHandler!!.asyncUpdateAlarm(alarm, false, true)
                                }
                            }
                        }
                    }
                }
            })

        // Notification reminder preference
        parentFragmentManager.setFragmentResultListener(AlarmNotificationReminderDialogFragment.REQUEST_KEY, viewLifecycleOwner,
            { requestKey, bundle ->
                val key = bundle.getString(AlarmNotificationReminderDialogFragment.RESULT_PREF_KEY)
                val newValue = bundle.getInt(AlarmNotificationReminderDialogFragment.ALARM_NOTIFICATION_REMINDER_VALUE)

                if (key != null) {
                    val pref = findPreference<AlarmNotificationReminderPreference>(key)
                    if (pref != null) {
                        pref.setAlarmNotificationReminderTime(newValue)

                        AppExecutors.getDiskIO().execute {
                            val currentAlarms: List<Alarm> = Alarm.getAlarms(cr, null)
                            for (alarm in currentAlarms) {
                                if (alarm.enabled) {
                                    mAlarmUpdateHandler!!.asyncUpdateAlarm(alarm, false, false)
                                }
                            }
                        }
                    }
                }
            })
    }

    private fun triggerDisableSettingDialog(prefKey: String) {
        val appContext: Context = requireContext().applicationContext
        val cr: ContentResolver = appContext.contentResolver

        AppExecutors.getDiskIO().execute {
            var hasAlarms = false

            try {
                val cursor = cr.query(
                    AlarmsColumns.CONTENT_URI,
                    arrayOf(BaseColumns._ID),
                    null,
                    null,
                    null)

                hasAlarms = cursor != null && cursor!!.count > 0

                cursor?.close()
            } catch (e: Exception) {
                LogUtils.e("Error checking for the presence of alarms", e)
            }

            val finalHasAlarms = hasAlarms

            AppExecutors.getMainThread().post {
                if (!isAdded || isDetached) {
                    return@post
                }

                if (finalHasAlarms) {
                    mPendingDialogPrefKey = prefKey

                    when (prefKey) {
                        KEY_ENABLE_ALARM_VIBRATIONS_BY_DEFAULT ->
                            showDisablePerAlarmSettingDialog(R.string.enable_alarm_vibrations_by_default_dialog_message,
                                KEY_ENABLE_ALARM_VIBRATIONS_BY_DEFAULT, mEnableAlarmVibrationsByDefaultPref!!,
                                { alarm -> alarm.vibrate = false })

                        KEY_ENABLE_DELETE_OCCASIONAL_ALARM_BY_DEFAULT ->
                            showDisablePerAlarmSettingDialog(R.string.enable_delete_occasional_alarm_by_default_dialog_message,
                                KEY_ENABLE_DELETE_OCCASIONAL_ALARM_BY_DEFAULT, mDeleteOccasionalAlarmByDefaultPref!!,
                                { alarm -> alarm.deleteAfterUse = false })

                        KEY_DISABLE_DND_FOR_TRIGGERED_ALARM ->
                            showDisablePerAlarmSettingDialog(R.string.disable_dnd_for_triggered_alarm_dialog_message,
                                KEY_DISABLE_DND_FOR_TRIGGERED_ALARM, mDisableDNDForTriggeredAlarmPref!!,
                                { alarm -> alarm.disableDND = false })

                        KEY_TURN_ON_BACK_FLASH_FOR_TRIGGERED_ALARM ->
                            showDisablePerAlarmSettingDialog(R.string.turn_on_back_flash_for_triggered_alarm_dialog_message,
                                KEY_TURN_ON_BACK_FLASH_FOR_TRIGGERED_ALARM, mTurnOnBackFlashForTriggeredAlarmPref!!,
                                { alarm -> alarm.flash = false })
                    }
                } else {
                    getPrefs().edit().putBoolean(prefKey, false).apply()

                    val pref = findPreference<Preference>(prefKey)
                    if (pref is SwitchPreferenceCompat) {
                        pref.isChecked = false
                    }
                }
            }
        }
    }

    private fun showDisablePerAlarmSettingDialog(@StringRes messageResId: Int, prefKey: String,
                                                 switchPref: SwitchPreferenceCompat, alarmUpdater: AlarmUpdater) {

        val confirmAction = getString(R.string.confirm_action_prompt)

        mActiveDialog = CustomDialog.create(
            requireContext(),
            null,
            AppCompatResources.getDrawable(requireContext(), R.drawable.ic_error),
            getString(R.string.warning),
            getString(messageResId, confirmAction),
            null,
            getString(android.R.string.ok),
            { d, w ->
                val appContext: Context = requireContext().applicationContext
                val cr: ContentResolver = appContext.contentResolver

                AppExecutors.getDiskIO().execute {
                    val currentAlarms: List<Alarm> = Alarm.getAlarms(cr, null)
                    for (alarm in currentAlarms) {
                        if (!alarm.lock) {
                            alarmUpdater.update(alarm)
                            mAlarmUpdateHandler!!.asyncUpdateAlarm(alarm, false, true)
                        }
                    }
                }

                getPrefs().edit().putBoolean(prefKey, false).apply()

                switchPref.isChecked = false

                if (KEY_ENABLE_ALARM_VIBRATIONS_BY_DEFAULT == prefKey) {
                    mVibrationPatternPref!!.isVisible = false
                    mVibrationStartDelayPref!!.isVisible = false
                }
            },
            getString(android.R.string.cancel),
            null,
            null,
            null,
            { alertDialog -> alertDialog.setOnDismissListener { d -> mPendingDialogPrefKey = null } },
            CustomDialog.SoftInputMode.NONE
        )

        mActiveDialog!!.show()
    }

    private fun stopRingtonePreview() {
        if (mHasExternalAudioDeviceConnected) {
            mExternalAudioDeviceVolumePref!!.stopRingtonePreviewForExternalAudioDevices()
        } else {
            mAlarmVolumePref!!.stopRingtonePreview()
        }
    }

    private fun updateRingtonePreferences() {
        mAlarmRingtonePref!!.summary = getDataModel().getAlarmRingtoneTitle()
        mAlarmRingtonePref!!.intent = RingtonePickerActivity.createAlarmRingtonePickerIntentForSettings(requireContext())
    }

    /**
     * Interface for updating alarm properties when pressing the OK button in the dialog box
     * that appears when the "per alarm" settings are disabled.
     */
    private fun interface AlarmUpdater {
        fun update(alarm: Alarm)
    }

    companion object {
        private const val KEY_PENDING_DIALOG_PREF_KEY = "pending_dialog_pref_key"
    }
}
