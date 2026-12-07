// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings

import android.app.Activity.RESULT_OK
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
import android.view.View

import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.LifecycleOwner
import androidx.preference.ListPreference
import androidx.preference.MultiSelectListPreference
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat

import com.anshlabs.clock.R
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.base.BaseSettingsScreenFragment
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.data.Timer
import com.anshlabs.clock.dialogfragment.AutoSilenceDurationDialogFragment
import com.anshlabs.clock.dialogfragment.TimerButtonDialogFragment
import com.anshlabs.clock.dialogfragment.VibrationPatternDialogFragment
import com.anshlabs.clock.dialogfragment.VolumeCrescendoDurationDialogFragment
import com.anshlabs.clock.ringtone.RingtonePickerActivity
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_ADD_TIME
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_DELETE_TIMER_AFTER_USE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_REMOVE_TIME
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TIMER_AUTO_SILENCE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TIMER_CRESCENDO_DURATION
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TIMER_FLASH
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TIMER_VIBRATE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TIMER_VIBRATION_PATTERN
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TURN_OFF_MEDIA
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ADVANCED_AUDIO_PLAYBACK
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_VOLUME_SETTING
import com.anshlabs.clock.settings.PreferencesKeys.KEY_AUTO_ROUTING_TO_EXTERNAL_AUDIO_DEVICE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DISPLAY_LOW_ALARM_VOLUME_WARNING
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ENABLE_TIMER_PROXIMITY_SENSOR
import com.anshlabs.clock.settings.PreferencesKeys.KEY_EXTERNAL_AUDIO_DEVICE_VOLUME
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SINGLE_TIMER_MODE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SORT_TIMER
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SYSTEM_MEDIA_VOLUME
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_ADVANCED_AUDIO_PLAYBACK_CATEGORY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_CREATION_VIEW_STYLE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_DISPLAY_CUSTOMIZATION
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_DURATION_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_FEATURES_TO_DISPLAY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_FLIP_ACTION
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_HEADPHONES_BUTTON_ACTION
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_LIVE_UPDATE_NOTIFICATIONS
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_POWER_BUTTON_ACTION
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_REMOVE_TIME_BUTTON_VALUE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_RINGTONE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_SHAKE_ACTION
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_SHAKE_INTENSITY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_VIBRATION_CATEGORY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_VIBRATE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_VIBRATION_PATTERN
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_VOLUME_BUTTONS_ACTION
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TURN_ON_BACK_FLASH_FOR_EXPIRED_TIMER
import com.anshlabs.clock.settings.PreferencesKeys.FILE_TIMER_FONT
import com.anshlabs.clock.settings.custompreference.AlarmVolumePreference
import com.anshlabs.clock.settings.custompreference.AutoSilenceDurationPreference
import com.anshlabs.clock.settings.custompreference.CustomSliderPreference
import com.anshlabs.clock.settings.custompreference.TimerButtonValuePreference
import com.anshlabs.clock.settings.custompreference.VibrationPatternPreference
import com.anshlabs.clock.settings.custompreference.VolumeCrescendoDurationPreference
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.uicomponents.toast.CustomToast
import com.anshlabs.clock.utils.DeviceUtils
import com.anshlabs.clock.utils.FileUtils
import com.anshlabs.clock.utils.RingtoneUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils

import java.util.ArrayList
import java.util.Objects

class TimerSettingsFragment : BaseSettingsScreenFragment(),
    Preference.OnPreferenceChangeListener, Preference.OnPreferenceClickListener {

    private var mShowSingleTimerWarning = false
    private var mPendingSingleModeValue = false
    private var mPendingDialogPrefKey: String? = null

    private var mAudioManager: AudioManager? = null
    private var mAudioDeviceCallback: AudioDeviceCallback? = null

    private var mHasExternalAudioDeviceConnected = false
    private var mHasVibrator = false
    private var mHasBackFlash = false
    private var mHasAccelerometer = false
    private var mHasProximitySensor = false
    private var mIsAlarmTabHidden = false

    @JvmField
    var mTimerDisplayCustomizationPref: Preference? = null

    @JvmField
    var mTimerDurationFontPref: Preference? = null

    @JvmField
    var mTimerCreationViewStylePref: ListPreference? = null

    @JvmField
    var mTimerRingtonePref: Preference? = null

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
    var mTimerVibratePref: SwitchPreferenceCompat? = null

    @JvmField
    var mTimerVolumeButtonsActionPref: SwitchPreferenceCompat? = null

    @JvmField
    var mTimerPowerButtonActionPref: SwitchPreferenceCompat? = null

    @JvmField
    var mTimerHeadphonesButtonActionPref: SwitchPreferenceCompat? = null

    @JvmField
    var mTimerFlipActionPref: SwitchPreferenceCompat? = null

    @JvmField
    var mTimerShakeActionPref: SwitchPreferenceCompat? = null

    @JvmField
    var mFeaturesToDisplayPref: MultiSelectListPreference? = null

    @JvmField
    var mSingleTimerModePref: SwitchPreferenceCompat? = null

    @JvmField
    var mSortTimerPref: ListPreference? = null

    @JvmField
    var mTurnOnBackFlashForExpiredTimerPref: SwitchPreferenceCompat? = null

    @JvmField
    var mTimerProximitySensorPref: SwitchPreferenceCompat? = null

    @JvmField
    var mLiveUpdateNotificationsPref: SwitchPreferenceCompat? = null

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

            val safeTitle = FileUtils.toSafeFileName(FILE_TIMER_FONT)
            val oldFontPath = prefs.getString(KEY_TIMER_DURATION_FONT, null)

            AppExecutors.getBackgroundPool().execute {
                // Delete the old font if it exists
                FileUtils.clearFile(oldFontPath)

                // Clear the font cache
                ThemeUtils.removeFontFromCache(oldFontPath)

                // Copy the new font to the device's protected storage
                val copiedUri = FileUtils.copyFileToDeviceProtectedStorage(appContext, sourceUri, safeTitle)

                // Save the new path
                if (copiedUri != null) {
                    prefs.edit().putString(KEY_TIMER_DURATION_FONT, copiedUri.path).apply()
                }

                AppExecutors.getMainThread().post {
                    if (copiedUri != null) {
                        CustomToast.show(appContext, style, font, R.string.custom_font_toast_message_selected)
                    } else {
                        CustomToast.show(appContext, style, font, R.string.font_message_error)
                    }

                    if (!isAdded || mTimerDurationFontPref == null) {
                        return@post
                    }

                    if (copiedUri != null) {
                        mTimerDurationFontPref!!.setTitle(getString(R.string.custom_font_title_variant))
                    } else {
                        mTimerDurationFontPref!!.setTitle(getString(R.string.custom_font_title))
                    }
                }
            }
        }

    override fun getFragmentTitle(): String {
        return getString(R.string.timer_settings)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val appContext: Context = requireContext().applicationContext
        val sensorManager = appContext.getSystemService(SensorManager::class.java)

        mHasVibrator = DeviceUtils.hasVibrator(appContext)
        mHasBackFlash = DeviceUtils.hasBackFlash(appContext)
        mHasAccelerometer = sensorManager != null && sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
        mHasProximitySensor = sensorManager != null && sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY) != null

        addPreferencesFromResource(R.xml.settings_timer)

        mTimerDisplayCustomizationPref = findPreference(KEY_TIMER_DISPLAY_CUSTOMIZATION)
        mTimerDurationFontPref = findPreference(KEY_TIMER_DURATION_FONT)
        mTimerCreationViewStylePref = findPreference(KEY_TIMER_CREATION_VIEW_STYLE)
        mTimerRingtonePref = findPreference(KEY_TIMER_RINGTONE)
        mAlarmVolumePref = findPreference(KEY_ALARM_VOLUME_SETTING)
        mAdvancedAudioPlaybackPref = findPreference(KEY_ADVANCED_AUDIO_PLAYBACK)
        mAutoRoutingToExternalAudioDevicePref = findPreference(KEY_AUTO_ROUTING_TO_EXTERNAL_AUDIO_DEVICE)
        mSystemMediaVolumePref = findPreference(KEY_SYSTEM_MEDIA_VOLUME)
        mExternalAudioDeviceVolumePref = findPreference(KEY_EXTERNAL_AUDIO_DEVICE_VOLUME)
        mTimerVibratePref = findPreference(KEY_TIMER_VIBRATE)
        mTimerVolumeButtonsActionPref = findPreference(KEY_TIMER_VOLUME_BUTTONS_ACTION)
        mTimerPowerButtonActionPref = findPreference(KEY_TIMER_POWER_BUTTON_ACTION)
        mTimerHeadphonesButtonActionPref = findPreference(KEY_TIMER_HEADPHONES_BUTTON_ACTION)
        mTimerFlipActionPref = findPreference(KEY_TIMER_FLIP_ACTION)
        mTimerShakeActionPref = findPreference(KEY_TIMER_SHAKE_ACTION)
        mFeaturesToDisplayPref = findPreference(KEY_TIMER_FEATURES_TO_DISPLAY)
        mSingleTimerModePref = findPreference(KEY_SINGLE_TIMER_MODE)
        mSortTimerPref = findPreference(KEY_SORT_TIMER)
        mTurnOnBackFlashForExpiredTimerPref = findPreference(KEY_TURN_ON_BACK_FLASH_FOR_EXPIRED_TIMER)
        mTimerProximitySensorPref = findPreference(KEY_ENABLE_TIMER_PROXIMITY_SENSOR)
        mLiveUpdateNotificationsPref = findPreference(KEY_TIMER_LIVE_UPDATE_NOTIFICATIONS)
        mDisplayLowAlarmVolumeWarningPref = findPreference(KEY_DISPLAY_LOW_ALARM_VOLUME_WARNING)

        mIsAlarmTabHidden = !SettingsDAO.isAlarmTabVisible(getPrefs())

        if (mIsAlarmTabHidden) {
            mAudioManager = requireContext().applicationContext.getSystemService(AudioManager::class.java)

            mAudioDeviceCallback = object : AudioDeviceCallback() {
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
                        }
                    }
                }
            }
        }

        if (savedInstanceState != null) {
            mShowSingleTimerWarning = savedInstanceState.getBoolean(KEY_SHOW_SINGLE_TIMER_WARNING, false)
            mPendingSingleModeValue = savedInstanceState.getBoolean(KEY_PENDING_SINGLE_MODE_VALUE, false)
            mPendingDialogPrefKey = savedInstanceState.getString(KEY_PENDING_DIALOG_PREF_KEY, null)
        }

        setupPreferences()

        setupFeaturesPreference(mFeaturesToDisplayPref)

        onRefreshPreferencesState()
    }

    override fun onStart() {
        super.onStart()

        if (mIsAlarmTabHidden && mAudioManager != null && mAudioDeviceCallback != null) {
            mAudioManager!!.registerAudioDeviceCallback(mAudioDeviceCallback, null)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        outState.putBoolean(KEY_SHOW_SINGLE_TIMER_WARNING, mShowSingleTimerWarning)
        outState.putBoolean(KEY_PENDING_SINGLE_MODE_VALUE, mPendingSingleModeValue)
        outState.putString(KEY_PENDING_DIALOG_PREF_KEY, mPendingDialogPrefKey)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupFragmentResultListeners()
    }

    override fun onResume() {
        super.onResume()

        if (mActiveDialog == null || !mActiveDialog!!.isShowing()) {
            if (mShowSingleTimerWarning) {
                mActiveDialog = singleModeWarningDialog(mPendingSingleModeValue)
                mActiveDialog!!.show()
            } else if (mPendingDialogPrefKey != null) {
                triggerDisableSettingDialog(mPendingDialogPrefKey!!)
            }
        }

        restoreCustomFileDialogIfNeeded(KEY_TIMER_DURATION_FONT, mTimerDurationFontPref!!, fontPickerLauncher, null)
    }

    override fun onStop() {
        stopRingtonePreview()

        if (mIsAlarmTabHidden && mAudioManager != null && mAudioDeviceCallback != null) {
            mAudioManager!!.unregisterAudioDeviceCallback(mAudioDeviceCallback!!)
        }

        super.onStop()
    }

    override fun onPreferenceChange(pref: Preference, newValue: Any): Boolean {
        when (pref.key) {
            KEY_TIMER_CREATION_VIEW_STYLE, KEY_TIMER_VIBRATION_PATTERN, KEY_SORT_TIMER -> {
                val preference = pref as ListPreference
                val index = preference.findIndexOfValue(newValue as String)
                preference.summary = preference.entries[index]
            }

            KEY_TIMER_RINGTONE -> mTimerRingtonePref!!.summary = getDataModel().getTimerRingtoneTitle()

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

            KEY_TIMER_VIBRATE -> {
                Utils.performHapticFeedback(view, isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)

                val timerList: List<Timer> = getDataModel().getTimers()

                if (newValue as Boolean) {
                    for (timer in timerList) {
                        getDataModel().updateAllTimerSettings(
                            timer,
                            timer.getLabel(),
                            timer.getButtonAddTime(),
                            timer.getButtonRemoveTime(),
                            timer.getRingtoneUri(),
                            timer.getAutoSilence(),
                            timer.getVolumeCrescendoDuration(),
                            true,
                            timer.getVibrationPattern(),
                            timer.isFlashOn(),
                            timer.getTurnOffMedia(),
                            timer.getDeleteAfterUse()
                        )
                    }
                } else {
                    triggerDisableSettingDialog(KEY_TIMER_VIBRATE)
                    return false
                }
            }

            KEY_SINGLE_TIMER_MODE -> {
                Utils.performHapticFeedback(view, isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)

                val isSingleTimerMode = newValue as Boolean

                if (!getDataModel().getTimers().isEmpty()) {
                    mShowSingleTimerWarning = true
                    mPendingSingleModeValue = isSingleTimerMode

                    mActiveDialog = singleModeWarningDialog(isSingleTimerMode)
                    mActiveDialog!!.show()

                    return false
                }
            }

            KEY_TURN_ON_BACK_FLASH_FOR_EXPIRED_TIMER -> {
                Utils.performHapticFeedback(view, isVibrationsEnabled(), HapticFeedbackConstantsCompat.VIRTUAL_KEY)

                val timerList: List<Timer> = getDataModel().getTimers()

                if (newValue as Boolean) {
                    for (timer in timerList) {
                        getDataModel().updateAllTimerSettings(
                            timer,
                            timer.getLabel(),
                            timer.getButtonAddTime(),
                            timer.getButtonRemoveTime(),
                            timer.getRingtoneUri(),
                            timer.getAutoSilence(),
                            timer.getVolumeCrescendoDuration(),
                            timer.isVibrate(),
                            timer.getVibrationPattern(),
                            true,
                            timer.getTurnOffMedia(),
                            timer.getDeleteAfterUse()
                        )
                    }
                } else {
                    triggerDisableSettingDialog(KEY_TURN_ON_BACK_FLASH_FOR_EXPIRED_TIMER)
                    return false
                }
            }

            KEY_TIMER_FEATURES_TO_DISPLAY -> {
                @Suppress("UNCHECKED_CAST")
                val newSelectedSecondaryFeatures = newValue as Set<String>
                val oldSelectedSecondaryFeatures = SettingsDAO.getTimerFeaturesToDisplay(getPrefs())

                val addTimeHidden = oldSelectedSecondaryFeatures.contains(VISIBLE_ADD_TIME)
                    && !newSelectedSecondaryFeatures.contains(VISIBLE_ADD_TIME)

                val removeTimeHidden = oldSelectedSecondaryFeatures.contains(VISIBLE_REMOVE_TIME)
                    && !newSelectedSecondaryFeatures.contains(VISIBLE_REMOVE_TIME)

                val vibrateHidden = oldSelectedSecondaryFeatures.contains(VISIBLE_TIMER_VIBRATE)
                    && !newSelectedSecondaryFeatures.contains(VISIBLE_TIMER_VIBRATE)

                val vibrationPatternHidden = oldSelectedSecondaryFeatures.contains(VISIBLE_TIMER_VIBRATION_PATTERN)
                    && !newSelectedSecondaryFeatures.contains(VISIBLE_TIMER_VIBRATION_PATTERN)

                val flashHidden = oldSelectedSecondaryFeatures.contains(VISIBLE_TIMER_FLASH)
                    && !newSelectedSecondaryFeatures.contains(VISIBLE_TIMER_FLASH)

                val deleteOccasionalHidden = oldSelectedSecondaryFeatures.contains(VISIBLE_DELETE_TIMER_AFTER_USE)
                    && !newSelectedSecondaryFeatures.contains(VISIBLE_DELETE_TIMER_AFTER_USE)

                val turnOffMediaHidden = oldSelectedSecondaryFeatures.contains(VISIBLE_TURN_OFF_MEDIA)
                    && !newSelectedSecondaryFeatures.contains(VISIBLE_TURN_OFF_MEDIA)

                val autoSilenceHidden = oldSelectedSecondaryFeatures.contains(VISIBLE_TIMER_AUTO_SILENCE)
                    && !newSelectedSecondaryFeatures.contains(VISIBLE_TIMER_AUTO_SILENCE)

                val crescendoDurationHidden = oldSelectedSecondaryFeatures.contains(VISIBLE_TIMER_CRESCENDO_DURATION)
                    && !newSelectedSecondaryFeatures.contains(VISIBLE_TIMER_CRESCENDO_DURATION)

                if (addTimeHidden || removeTimeHidden || vibrateHidden || vibrationPatternHidden || flashHidden || turnOffMediaHidden
                    || deleteOccasionalHidden || autoSilenceHidden || crescendoDurationHidden) {
                    val timerList: List<Timer> = getDataModel().getTimers()

                    for (timer in timerList) {
                        var timerChanged = false

                        var newAddTime = timer.getButtonAddTime()
                        var newRemoveTime = timer.getButtonRemoveTime()
                        var newVibrate = timer.isVibrate()
                        var newVibrationPattern = timer.getVibrationPattern()
                        var newFlash = timer.isFlashOn()
                        var newTurnOffMedia = timer.getTurnOffMedia()
                        var newDeleteOccasional = timer.getDeleteAfterUse()
                        var newAutoSilence = timer.getAutoSilence()
                        var newCrescendo = timer.getVolumeCrescendoDuration()

                        if (addTimeHidden
                            && timer.getButtonAddTime() != SettingsDAO.getDefaultTimeToAddToTimer(getPrefs()).toString()) {
                            newAddTime = SettingsDAO.getDefaultTimeToAddToTimer(getPrefs()).toString()
                            timerChanged = true
                        }

                        if (removeTimeHidden
                            && timer.getButtonRemoveTime() != SettingsDAO.getDefaultTimeToRemoveToTimer(getPrefs()).toString()) {
                            newRemoveTime = SettingsDAO.getDefaultTimeToRemoveToTimer(getPrefs()).toString()
                            timerChanged = true
                        }

                        if (vibrateHidden && timer.isVibrate() != SettingsDAO.isTimerVibrate(getPrefs())) {
                            newVibrate = SettingsDAO.isTimerVibrate(getPrefs())
                            timerChanged = true
                        }

                        if (vibrationPatternHidden
                            && !Objects.equals(timer.getVibrationPattern(), SettingsDAO.getTimerVibrationPattern(getPrefs()))) {
                            newVibrationPattern = SettingsDAO.getTimerVibrationPattern(getPrefs())
                            timerChanged = true
                        }

                        if (flashHidden && timer.isFlashOn() != SettingsDAO.shouldTurnOnBackFlashForExpiredTimer(getPrefs())) {
                            newFlash = SettingsDAO.shouldTurnOnBackFlashForExpiredTimer(getPrefs())
                            timerChanged = true
                        }

                        if (turnOffMediaHidden && timer.getTurnOffMedia()) {
                            newTurnOffMedia = false
                            timerChanged = true
                        }

                        if (deleteOccasionalHidden && timer.getDeleteAfterUse()) {
                            newDeleteOccasional = false
                            timerChanged = true
                        }

                        if (autoSilenceHidden && timer.getAutoSilence() != SettingsDAO.getTimerAutoSilenceDuration(getPrefs())) {
                            newAutoSilence = SettingsDAO.getTimerAutoSilenceDuration(getPrefs())
                            timerChanged = true
                        }

                        if (crescendoDurationHidden
                            && timer.getVolumeCrescendoDuration() != SettingsDAO.getTimerVolumeCrescendoDuration(getPrefs())) {
                            newCrescendo = SettingsDAO.getTimerVolumeCrescendoDuration(getPrefs())
                            timerChanged = true
                        }

                        if (timerChanged) {
                            getDataModel().updateAllTimerSettings(
                                timer,
                                timer.getLabel(),
                                newAddTime,
                                newRemoveTime,
                                timer.getRingtoneUri(),
                                newAutoSilence,
                                newCrescendo,
                                newVibrate,
                                newVibrationPattern,
                                newFlash,
                                newTurnOffMedia,
                                newDeleteOccasional
                            )
                        }
                    }
                }

                updateFeaturesSummaries(newSelectedSecondaryFeatures)
            }

            KEY_TIMER_SHAKE_ACTION, KEY_TIMER_VOLUME_BUTTONS_ACTION, KEY_TIMER_POWER_BUTTON_ACTION, KEY_TIMER_HEADPHONES_BUTTON_ACTION,
            KEY_TIMER_FLIP_ACTION, KEY_ENABLE_TIMER_PROXIMITY_SENSOR, KEY_TIMER_LIVE_UPDATE_NOTIFICATIONS,
            KEY_DISPLAY_LOW_ALARM_VOLUME_WARNING ->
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
        val context: Context? = activity
        if (context == null) {
            return false
        }

        when (pref.key) {
            KEY_TIMER_DISPLAY_CUSTOMIZATION -> animateAndShowFragment(TimerDisplayCustomizationFragment())

            KEY_TIMER_DURATION_FONT -> selectCustomFile(mTimerDurationFontPref!!, fontPickerLauncher,
                SettingsDAO.getTimerDurationFont(getPrefs()), KEY_TIMER_DURATION_FONT, true, false, null)

            KEY_TIMER_RINGTONE -> startActivity(RingtonePickerActivity.createTimerRingtonePickerIntentForSettings(context))
        }

        return true
    }

    override fun onDisplayPreferenceDialog(pref: Preference) {
        if (pref is AutoSilenceDurationPreference) {
            val currentValue = pref.getAutoSilenceDuration()
            val dialogFragment = AutoSilenceDurationDialogFragment.newInstance(pref.key, currentValue)
            AutoSilenceDurationDialogFragment.show(parentFragmentManager, dialogFragment)
        } else if (pref is VolumeCrescendoDurationPreference) {
            val currentDelay = pref.getVolumeCrescendoDuration()
            val dialogFragment =
                VolumeCrescendoDurationDialogFragment.newInstance(pref.key, currentDelay)
            VolumeCrescendoDurationDialogFragment.show(parentFragmentManager, dialogFragment)
        } else if (pref is VibrationPatternPreference) {
            val currentValue = pref.getPattern()
            val dialogFragment = VibrationPatternDialogFragment.newInstance(pref.key, currentValue)
            VibrationPatternDialogFragment.show(parentFragmentManager, dialogFragment)
        } else if (pref is TimerButtonValuePreference) {
            val currentValue = pref.getButtonValue()
            val isRemoveType = pref.key == KEY_TIMER_REMOVE_TIME_BUTTON_VALUE
            val dialogFragment = TimerButtonDialogFragment.newInstance(pref.key, currentValue, isRemoveType)
            TimerButtonDialogFragment.show(parentFragmentManager, dialogFragment)
        } else {
            super.onDisplayPreferenceDialog(pref)
        }
    }

    override fun isPreferenceVisible(pref: Preference, key: String): Boolean {
        return when (key) {
            KEY_ALARM_VOLUME_SETTING, KEY_TIMER_ADVANCED_AUDIO_PLAYBACK_CATEGORY -> mIsAlarmTabHidden

            KEY_AUTO_ROUTING_TO_EXTERNAL_AUDIO_DEVICE -> mAdvancedAudioPlaybackPref!!.isChecked

            KEY_SYSTEM_MEDIA_VOLUME, KEY_TIMER_HEADPHONES_BUTTON_ACTION ->
                mAdvancedAudioPlaybackPref!!.isChecked && mAutoRoutingToExternalAudioDevicePref!!.isChecked

            KEY_EXTERNAL_AUDIO_DEVICE_VOLUME -> mAdvancedAudioPlaybackPref!!.isChecked
                && mAutoRoutingToExternalAudioDevicePref!!.isChecked
                && mSystemMediaVolumePref!!.isChecked == false

            KEY_TIMER_VIBRATION_CATEGORY -> mHasVibrator

            KEY_TIMER_FLIP_ACTION, KEY_TIMER_SHAKE_ACTION -> mHasAccelerometer

            KEY_TIMER_SHAKE_INTENSITY -> mHasAccelerometer && mTimerShakeActionPref!!.isChecked

            KEY_SORT_TIMER -> mSingleTimerModePref!!.isChecked == false

            KEY_TURN_ON_BACK_FLASH_FOR_EXPIRED_TIMER -> mHasBackFlash

            KEY_ENABLE_TIMER_PROXIMITY_SENSOR -> mHasProximitySensor

            KEY_TIMER_LIVE_UPDATE_NOTIFICATIONS -> SdkUtils.isAtLeastAndroid16()

            else -> super.isPreferenceVisible(pref, key)
        }
    }

    override fun onRefreshPreferencesState() {
        updateRingtonePreferences()
        refreshExternalAudioDeviceState()
        invalidatePreferencesVisibility()
    }

    private fun refreshExternalAudioDeviceState() {
        if (!mIsAlarmTabHidden) {
            return
        }

        mHasExternalAudioDeviceConnected = RingtoneUtils.hasExternalAudioDeviceConnected(
            requireContext(), SettingsDAO.isAutoRoutingToExternalAudioDevice(getPrefs())
        )

        if (mHasExternalAudioDeviceConnected) {
            mAlarmVolumePref!!.isEnabled = false
            mAlarmVolumePref!!.setTitle(R.string.disconnect_external_audio_device_title)
            mExternalAudioDeviceVolumePref!!.isEnabled = true
            mExternalAudioDeviceVolumePref!!.setTitle(R.string.external_audio_device_volume_title)
        } else {
            mAlarmVolumePref!!.isEnabled = true
            mAlarmVolumePref!!.setTitle(R.string.alarm_volume_title)
            mExternalAudioDeviceVolumePref!!.isEnabled = false
            mExternalAudioDeviceVolumePref!!.setTitle(R.string.connect_external_audio_device_title)
        }
    }

    private fun setupPreferences() {
        mTimerDisplayCustomizationPref!!.setOnPreferenceClickListener(this)

        mTimerDurationFontPref!!.setTitle(getString(
            if (SettingsDAO.getTimerDurationFont(getPrefs()) == null)
                R.string.custom_font_title
            else
                R.string.custom_font_title_variant))
        mTimerDurationFontPref!!.setOnPreferenceClickListener(this)

        mTimerCreationViewStylePref!!.setOnPreferenceChangeListener(this)
        mTimerCreationViewStylePref!!.summary = mTimerCreationViewStylePref!!.entry

        mTimerRingtonePref!!.setOnPreferenceClickListener(this)

        mAdvancedAudioPlaybackPref!!.setOnPreferenceChangeListener(this)

        mAutoRoutingToExternalAudioDevicePref!!.setOnPreferenceChangeListener(this)

        mSystemMediaVolumePref!!.setOnPreferenceChangeListener(this)

        mTimerVibratePref!!.setOnPreferenceChangeListener(this)

        mTimerVolumeButtonsActionPref!!.setOnPreferenceChangeListener(this)

        mTimerPowerButtonActionPref!!.setOnPreferenceChangeListener(this)

        mTimerHeadphonesButtonActionPref!!.setOnPreferenceChangeListener(this)

        if (mHasAccelerometer) {
            mTimerFlipActionPref!!.setOnPreferenceChangeListener(this)
            mTimerShakeActionPref!!.setOnPreferenceChangeListener(this)
        } else {
            mTimerFlipActionPref!!.isChecked = false
            mTimerShakeActionPref!!.isChecked = false
        }

        mFeaturesToDisplayPref!!.setOnPreferenceChangeListener(this)

        mSingleTimerModePref!!.setOnPreferenceChangeListener(this)

        mSortTimerPref!!.setOnPreferenceChangeListener(this)
        mSortTimerPref!!.summary = mSortTimerPref!!.entry

        mTurnOnBackFlashForExpiredTimerPref!!.setOnPreferenceChangeListener(this)

        mTimerProximitySensorPref!!.setOnPreferenceChangeListener(this)

        mLiveUpdateNotificationsPref!!.setOnPreferenceChangeListener(this)

        mDisplayLowAlarmVolumeWarningPref!!.setOnPreferenceChangeListener(this)

        updateFeaturesSummaries(SettingsDAO.getTimerFeaturesToDisplay(getPrefs()))
    }

    private fun updateFeaturesSummaries(selectedFeatures: Set<String>) {
        val generalSummary = getString(R.string.timer_settings_general_summary)

        mTimerVibratePref!!.summary =
            if (selectedFeatures.contains(VISIBLE_TIMER_VIBRATE)) generalSummary else null

        mTurnOnBackFlashForExpiredTimerPref!!.summary =
            if (selectedFeatures.contains(VISIBLE_TIMER_FLASH)) generalSummary else null
    }

    private fun setupFragmentResultListeners() {
        val parentFragmentManager: FragmentManager = getParentFragmentManager()
        val viewLifecycleOwner: LifecycleOwner = getViewLifecycleOwner()

        // Timer auto silence duration preference
        parentFragmentManager.setFragmentResultListener(AutoSilenceDurationDialogFragment.REQUEST_KEY, viewLifecycleOwner,
            { requestKey, bundle ->
                val key = bundle.getString(AutoSilenceDurationDialogFragment.RESULT_PREF_KEY)
                val newValue = bundle.getInt(AutoSilenceDurationDialogFragment.AUTO_SILENCE_DURATION_VALUE)

                if (key != null) {
                    val pref = findPreference<AutoSilenceDurationPreference>(key)
                    if (pref != null) {
                        pref.setAutoSilenceDuration(newValue)

                        if (!SettingsDAO.getTimerFeaturesToDisplay(getPrefs()).contains(VISIBLE_TIMER_AUTO_SILENCE)) {
                            val timerList: List<Timer> = getDataModel().getTimers()

                            for (timer in timerList) {
                                getDataModel().updateAllTimerSettings(
                                    timer,
                                    timer.getLabel(),
                                    timer.getButtonAddTime(),
                                    timer.getButtonRemoveTime(),
                                    timer.getRingtoneUri(),
                                    newValue,
                                    timer.getVolumeCrescendoDuration(),
                                    timer.isVibrate(),
                                    timer.getVibrationPattern(),
                                    timer.isFlashOn(),
                                    timer.getTurnOffMedia(),
                                    timer.getDeleteAfterUse()
                                )
                            }
                        }
                    }
                }
            })

        // Timer volume crescendo duration preference
        parentFragmentManager.setFragmentResultListener(VolumeCrescendoDurationDialogFragment.REQUEST_KEY, viewLifecycleOwner,
            { requestKey, bundle ->
                val key = bundle.getString(VolumeCrescendoDurationDialogFragment.RESULT_PREF_KEY)
                val newValue = bundle.getInt(VolumeCrescendoDurationDialogFragment.VOLUME_CRESCENDO_DURATION_VALUE)

                if (key != null) {
                    val pref = findPreference<VolumeCrescendoDurationPreference>(key)
                    if (pref != null) {
                        pref.setVolumeCrescendoDuration(newValue)

                        if (!SettingsDAO.getTimerFeaturesToDisplay(getPrefs()).contains(VISIBLE_TIMER_CRESCENDO_DURATION)) {
                            val timerList: List<Timer> = getDataModel().getTimers()

                            for (timer in timerList) {
                                getDataModel().updateAllTimerSettings(
                                    timer,
                                    timer.getLabel(),
                                    timer.getButtonAddTime(),
                                    timer.getButtonRemoveTime(),
                                    timer.getRingtoneUri(),
                                    timer.getAutoSilence(),
                                    newValue,
                                    timer.isVibrate(),
                                    timer.getVibrationPattern(),
                                    timer.isFlashOn(),
                                    timer.getTurnOffMedia(),
                                    timer.getDeleteAfterUse()
                                )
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

                        if (!SettingsDAO.getTimerFeaturesToDisplay(getPrefs()).contains(VISIBLE_TIMER_VIBRATION_PATTERN)) {
                            val timerList: List<Timer> = getDataModel().getTimers()

                            for (timer in timerList) {
                                getDataModel().updateAllTimerSettings(
                                    timer,
                                    timer.getLabel(),
                                    timer.getButtonAddTime(),
                                    timer.getButtonRemoveTime(),
                                    timer.getRingtoneUri(),
                                    timer.getAutoSilence(),
                                    timer.getVolumeCrescendoDuration(),
                                    timer.isVibrate(),
                                    newValue,
                                    timer.isFlashOn(),
                                    timer.getTurnOffMedia(),
                                    timer.getDeleteAfterUse()
                                )
                            }
                        }
                    }
                }
            })

        // "Add time" and "Remove time" button value preferences
        parentFragmentManager.setFragmentResultListener(TimerButtonDialogFragment.REQUEST_KEY, viewLifecycleOwner,
            { requestKey, bundle ->
                val key = bundle.getString(TimerButtonDialogFragment.RESULT_PREF_KEY)
                val newValue = bundle.getInt(TimerButtonDialogFragment.TIME_BUTTON_VALUE)

                if (key != null) {
                    val pref = findPreference<TimerButtonValuePreference>(key)
                    if (pref != null) {
                        pref.setButtonValue(newValue)
                    }
                }
            })
    }

    private fun triggerDisableSettingDialog(prefKey: String) {
        if (!isAdded || isDetached) {
            return
        }

        val timerList: List<Timer> = getDataModel().getTimers()

        mPendingDialogPrefKey = prefKey

        if (!timerList.isEmpty()) {
            when (prefKey) {
                KEY_TIMER_VIBRATE -> showDisablePerTimerSettingDialog(R.string.timer_vibrate_dialog_message, KEY_TIMER_VIBRATE,
                    mTimerVibratePref!!, object : TimerUpdater {
                        override fun update(timer: Timer) {
                            getDataModel().updateAllTimerSettings(
                                timer,
                                timer.getLabel(),
                                timer.getButtonAddTime(),
                                timer.getButtonRemoveTime(),
                                timer.getRingtoneUri(),
                                timer.getAutoSilence(),
                                timer.getVolumeCrescendoDuration(),
                                false,
                                timer.getVibrationPattern(),
                                timer.isFlashOn(),
                                timer.getTurnOffMedia(),
                                timer.getDeleteAfterUse()
                            )
                        }
                    })

                KEY_TURN_ON_BACK_FLASH_FOR_EXPIRED_TIMER -> showDisablePerTimerSettingDialog(
                    R.string.turn_on_back_flash_for_expired_timer_dialog_message, KEY_TURN_ON_BACK_FLASH_FOR_EXPIRED_TIMER,
                    mTurnOnBackFlashForExpiredTimerPref!!, object : TimerUpdater {
                        override fun update(timer: Timer) {
                            getDataModel().updateAllTimerSettings(
                                timer,
                                timer.getLabel(),
                                timer.getButtonAddTime(),
                                timer.getButtonRemoveTime(),
                                timer.getRingtoneUri(),
                                timer.getAutoSilence(),
                                timer.getVolumeCrescendoDuration(),
                                timer.isVibrate(),
                                timer.getVibrationPattern(),
                                false,
                                timer.getTurnOffMedia(),
                                timer.getDeleteAfterUse()
                            )
                        }
                    })
            }
        } else {
            getPrefs().edit().putBoolean(prefKey, false).apply()

            val pref = findPreference<Preference>(prefKey)
            if (pref is SwitchPreferenceCompat) {
                pref.isChecked = false
            }
        }
    }

    private fun showDisablePerTimerSettingDialog(@StringRes messageResId: Int, prefKey: String,
                                                 switchPref: SwitchPreferenceCompat, timerUpdater: TimerUpdater) {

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
                val timerList: List<Timer> = getDataModel().getTimers()

                for (timer in timerList) {
                    timerUpdater.update(timer)
                }

                getPrefs().edit().putBoolean(prefKey, false).apply()
                switchPref.isChecked = false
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

    private fun singleModeWarningDialog(newValue: Boolean): AlertDialog {
        val confirmAction = getString(R.string.confirm_action_prompt)

        return CustomDialog.create(
            requireContext(),
            null,
            AppCompatResources.getDrawable(requireContext(), R.drawable.ic_error),
            getString(R.string.warning),
            getString(R.string.single_timer_mode_warning_message, confirmAction),
            null,
            getString(android.R.string.ok),
            { d, w ->
                val timersToDelete: List<Timer> = ArrayList(getDataModel().getTimers())

                for (timer in timersToDelete) {
                    getDataModel().removeTimer(timer, R.string.label_deskclock)
                }

                getPrefs().edit().putBoolean(KEY_SINGLE_TIMER_MODE, newValue).apply()
                mSingleTimerModePref!!.isChecked = newValue

                mShowSingleTimerWarning = false
            },
            getString(android.R.string.cancel),
            null,
            null,
            null,
            { alertDialog -> alertDialog.setOnDismissListener { d -> mShowSingleTimerWarning = false } },
            CustomDialog.SoftInputMode.NONE
        )
    }

    private fun stopRingtonePreview() {
        if (!mIsAlarmTabHidden) {
            return
        }

        if (mHasExternalAudioDeviceConnected) {
            mExternalAudioDeviceVolumePref!!.stopRingtonePreviewForExternalAudioDevices()
        } else {
            mAlarmVolumePref!!.stopRingtonePreview()
        }
    }

    private fun updateRingtonePreferences() {
        mTimerRingtonePref!!.summary = getDataModel().getTimerRingtoneTitle()
        mTimerRingtonePref!!.intent = RingtonePickerActivity.createTimerRingtonePickerIntentForSettings(requireContext())
    }

    /**
     * Interface for updating timer properties when pressing the OK button in the dialog box
     * that appears when the "per timer" settings are disabled.
     */
    private fun interface TimerUpdater {
        fun update(timer: Timer)
    }

    companion object {
        private const val KEY_SHOW_SINGLE_TIMER_WARNING = "show_single_timer_warning"
        private const val KEY_PENDING_SINGLE_MODE_VALUE = "pending_single_mode_value"
        private const val KEY_PENDING_DIALOG_PREF_KEY = "pending_dialog_pref_key"
    }
}
