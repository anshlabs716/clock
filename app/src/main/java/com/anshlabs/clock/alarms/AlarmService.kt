/*
 * Copyright (C) 2013 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.alarms

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraManager
import android.os.Binder
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Vibrator

import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat

import com.anshlabs.clock.DeskClockApplication
import com.anshlabs.clock.R
import com.anshlabs.clock.base.AlarmAlertWakeLock
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.events.Events
import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.provider.AlarmInstance
import com.anshlabs.clock.ringtone.RingtonePlayer
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_MATH_HARDNESS_LEVEL
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_VIBRATION_PATTERN
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_VOLUME
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ADVANCED_AUDIO_PLAYBACK
import com.anshlabs.clock.settings.PreferencesKeys.KEY_AUTO_ROUTING_TO_EXTERNAL_AUDIO_DEVICE
import com.anshlabs.clock.utils.AlarmUtils
import com.anshlabs.clock.utils.DeviceUtils
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.NotificationUtils
import com.anshlabs.clock.utils.PermissionUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.Utils

import java.util.Arrays
import java.util.LinkedList
import java.util.Queue

/**
 * This service is in charge of starting/stopping the alarm. It will bring up and manage the
 * {@link AlarmActivity} as well as {@link AlarmKlaxon}.
 * <p>
 * Registers a broadcast receiver to listen for snooze/dismiss intents. The broadcast receiver
 * exits early if AlarmActivity is bound to prevent double-processing of the snooze/dismiss intents.
 */
class AlarmService : Service() {

    /**
     * Binder given to [AlarmActivity].
     */
    private val mBinder: IBinder = Binder()

    /**
     * Whether the service is currently bound to [AlarmActivity]
     */
    private var mIsBound = false

    /**
     * Whether the internal actions broadcast receiver is currently registered.
     */
    private var mIsRegistered = false

    private var mPrefs: SharedPreferences? = null
    private var mMathHardnessLevel: String? = null
    private var mIsPerAlarmMathHardnessLevelDisabled = false
    private var mVibrator: Vibrator? = null
    private var mCameraManager: CameraManager? = null
    private var mCameraId: String? = null
    private var mFlashState = false
    private var mIsFlashActive = false
    private var mIsUserFlashlightOn = false
    private var mIsTorchStateKnown = false
    private var mTorchCallback: CameraManager.TorchCallback? = null
    private var mHandler: Handler? = null
    private var mFlashRunnable: Runnable? = null

    private val mPendingAlarmIds: Queue<Long> = LinkedList()
    private var mCurrentAlarm: AlarmInstance? = null
    // Cover screen launch still waiting for the hinge angle or display state, null if none.
    private var mCoverScreenLaunch: CoverScreenAlarmLauncher.PendingLaunch? = null

    private val mPrefListener = SharedPreferences.OnSharedPreferenceChangeListener { sharedPreferences, key ->
        if (KEY_ADVANCED_AUDIO_PLAYBACK == key || KEY_AUTO_ROUTING_TO_EXTERNAL_AUDIO_DEVICE == key) {
            val enabled = SettingsDAO.isAutoRoutingToExternalAudioDevice(sharedPreferences)
            AlarmKlaxon.setAutoRoutingEnabled(enabled)
        }
    }

    private val mActionsReceiver: BroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val action = intent.action
            LogUtils.i("AlarmService received intent %s", action)
            if (mCurrentAlarm == null || mCurrentAlarm!!.mAlarmState != AlarmInstance.FIRED_STATE) {
                LogUtils.i("No valid firing alarm")
                return
            }

            if (mIsBound && ALARM_RESET_SENSORS_ACTION != action) {
                LogUtils.i("AlarmActivity bound; AlarmService no-op")
                return
            }

            if ((ALARM_SNOOZE_ACTION == action || ALARM_DISMISS_ACTION == action) &&
                AlarmUtils.hasMathMission(context, mCurrentAlarm, mMathHardnessLevel!!, mIsPerAlarmMathHardnessLevelDisabled)
            ) {
                LogUtils.i("Math challenge required; ignoring %s", action)
                return
            }

            if (action != null) {
                when (action) {
                    ALARM_RESET_SENSORS_ACTION -> {
                        LogUtils.i("Resetting sensors because math challenge was cancelled")
                        if (mFlipListener != null) {
                            mFlipListener.reset()
                        }

                        if (mShakeListener != null) {
                            mShakeListener.reset()
                        }
                    }

                    ALARM_SNOOZE_ACTION -> {
                        // Set the alarm state to snooze.
                        // If this broadcast receiver is handling the snooze intent then AlarmActivity
                        // must not be showing, so always show snooze toast.
                        AlarmStateManager.setSnoozeState(context, mPrefs!!, mCurrentAlarm!!, true)
                        Events.sendAlarmEvent(R.string.action_snooze, R.string.label_intent)
                    }

                    ALARM_DISMISS_ACTION -> {
                        // Set the alarm state to dismissed.
                        AlarmStateManager.deleteInstanceAndUpdateParent(context, mPrefs!!, mCurrentAlarm!!, true)
                        Events.sendAlarmEvent(R.string.action_dismiss, R.string.label_intent)

                        val alarmId = mCurrentAlarm?.mAlarmId
                        if (alarmId != null) {
                            val alarm = Alarm.getAlarm(context.contentResolver, alarmId)
                            if (alarm != null) {
                                AlarmUtils.launchTask(context, alarm)
                            }
                        }
                    }

                    ALARM_MUTE_ACTION -> {
                        stopAlarmKlaxon()
                        stopFlash()
                        Events.sendAlarmEvent(R.string.action_mute, R.string.label_intent)
                    }
                }
            }
        }
    }

    private var mSensorManager: SensorManager? = null
    private var mFlipAction = 0
    private val mFlipListener: ResettableSensorEventListener = object : ResettableSensorEventListener {
        // Accelerometers are not quite accurate.
        val GRAVITY_UPPER_THRESHOLD: Float = 1.3f * SensorManager.STANDARD_GRAVITY
        val GRAVITY_LOWER_THRESHOLD: Float = 0.7f * SensorManager.STANDARD_GRAVITY
        val SENSOR_SAMPLES = 3
        val mSamples = BooleanArray(SENSOR_SAMPLES)
        var mStopped = false
        var mWasFaceUp = false
        var mSampleIndex = 0

        override fun onAccuracyChanged(sensor: Sensor, acc: Int) {
        }

        override fun reset() {
            mWasFaceUp = false
            mStopped = false
            Arrays.fill(mSamples, false)
        }

        fun filterSamples(): Boolean {
            var allPass = true
            for (sample in mSamples) {
                allPass = allPass && sample
            }

            return allPass
        }

        override fun onSensorChanged(event: SensorEvent) {
            // Add a sample overwriting the oldest one. Several samples are used to avoid
            // the erroneous values the sensor sometimes returns.
            val z = event.values[2]

            if (mStopped) {
                return
            }

            if (!mWasFaceUp) {
                // Check if its face up enough.
                mSamples[mSampleIndex] = z > GRAVITY_LOWER_THRESHOLD &&
                    z < GRAVITY_UPPER_THRESHOLD

                // Face up
                if (filterSamples()) {
                    mWasFaceUp = true
                    Arrays.fill(mSamples, false)
                }
            } else {
                // Check if its face down enough.
                mSamples[mSampleIndex] = z < -GRAVITY_LOWER_THRESHOLD &&
                    z > -GRAVITY_UPPER_THRESHOLD

                // Face down
                if (filterSamples()) {
                    mStopped = true
                    handleAction(mFlipAction)
                }
            }

            mSampleIndex = (mSampleIndex + 1) % SENSOR_SAMPLES
        }
    }

    private var mShakeAction = 0
    private val mShakeListener: ResettableSensorEventListener = object : ResettableSensorEventListener {
        val BUFFER = 5
        val gravity = FloatArray(3)
        var average = 0f
        var fill = 0
        var mStopped = false
        var mInitialized = false

        override fun onAccuracyChanged(sensor: Sensor, acc: Int) {
        }

        override fun reset() {
            mStopped = false
            mInitialized = false
            average = 0f
            fill = 0
            Arrays.fill(gravity, 0f)
        }

        override fun onSensorChanged(event: SensorEvent) {
            if (mStopped) {
                return
            }

            // On the first pass, capture the actual gravity and ignore the calculation.
            if (!mInitialized) {
                gravity[0] = event.values[0]
                gravity[1] = event.values[1]
                gravity[2] = event.values[2]
                mInitialized = true
                return
            }

            val alpha = 0.8F

            for (i in 0..2) {
                gravity[i] = alpha * gravity[i] + (1 - alpha) * event.values[i]
            }

            val x = event.values[0] - gravity[0]
            val y = event.values[1] - gravity[1]
            val z = event.values[2] - gravity[2]

            val sensitivity = SettingsDAO.getShakeIntensity(mPrefs!!)

            if (fill <= BUFFER) {
                average += Math.abs(x) + Math.abs(y) + Math.abs(z)
                fill++
            } else {
                if (average / BUFFER >= sensitivity) {
                    mStopped = true
                    handleAction(mShakeAction)
                }
                average = 0f
                fill = 0
            }
        }
    }

    override fun onBind(intent: Intent): IBinder? {
        mIsBound = true
        return mBinder
    }

    override fun onUnbind(intent: Intent): Boolean {
        mIsBound = false
        return super.onUnbind(intent)
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    override fun onCreate() {
        super.onCreate()

        sIsRunning = true

        mPrefs = DeskClockApplication.getDefaultSharedPreferences(this)

        mPrefs!!.registerOnSharedPreferenceChangeListener(mPrefListener)

        mMathHardnessLevel = SettingsDAO.getAlarmMathHardnessLevel(mPrefs!!)
        mIsPerAlarmMathHardnessLevelDisabled = !SettingsDAO.getAlarmFeaturesToDisplay(mPrefs!!).contains(VISIBLE_MATH_HARDNESS_LEVEL)

        // Setup for flip and shake actions
        mFlipAction = SettingsDAO.getFlipAction(mPrefs!!)
        mShakeAction = SettingsDAO.getShakeAction(mPrefs!!)

        if (mFlipAction != ALARM_NO_ACTION || mShakeAction != ALARM_NO_ACTION) {
            mSensorManager = applicationContext.getSystemService(SensorManager::class.java)
        }

        // Register the broadcast receiver
        val filter = IntentFilter(ALARM_SNOOZE_ACTION)
        filter.addAction(ALARM_DISMISS_ACTION)
        filter.addAction(ALARM_MUTE_ACTION)
        filter.addAction(ALARM_RESET_SENSORS_ACTION)

        if (SdkUtils.isAtLeastAndroid13()) {
            registerReceiver(mActionsReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(mActionsReceiver, filter)
        }

        mIsRegistered = true

        mVibrator = applicationContext.getSystemService(Vibrator::class.java)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        LogUtils.v("AlarmService.onStartCommand() with %s", intent)

        if (intent == null) {
            if (mCurrentAlarm == null) {
                ensureForegroundThenStop()
            }
            return Service.START_NOT_STICKY
        }

        val dataUri = intent.data
        val action = intent.action

        if (dataUri == null || action == null) {
            LogUtils.e("AlarmService started with missing data URI or action")
            if (mCurrentAlarm == null) {
                AlarmAlertWakeLock.releaseCpuLock()
                ensureForegroundThenStop()
            }
            return Service.START_NOT_STICKY
        }

        val instanceId = AlarmInstance.getId(dataUri)

        run {
            when (action) {
                START_ALARM_ACTION -> {
                    val instance = AlarmInstance.getInstance(contentResolver, instanceId)

                    if (instance == null) {
                        LogUtils.e("No instance found to start alarm: %d", instanceId)

                        if (mCurrentAlarm == null) {
                            AlarmAlertWakeLock.releaseCpuLock()
                            ensureForegroundThenStop()
                        }
                        return@run
                    }

                    if (mCurrentAlarm != null && mCurrentAlarm!!.mId == instanceId) {
                        LogUtils.e("Alarm already started for instance: %d", instanceId)
                        return@run
                    }

                    startAlarm(instance)
                }

                STOP_ALARM_ACTION -> {
                    if (mCurrentAlarm == null) {
                        stopSelf()
                        return@run
                    }

                    if (mCurrentAlarm!!.mId != instanceId) {
                        LogUtils.e("Can't stop alarm for instance: %d because current alarm is: %d", instanceId, mCurrentAlarm!!.mId)
                        return@run
                    }

                    stopCurrentAlarm()
                }

                STOP_ALARM_WITH_DOUBLE_VIBRATION_ACTION -> {
                    if (mCurrentAlarm == null) {
                        stopSelf()
                        return@run
                    }

                    if (mCurrentAlarm!!.mId != instanceId) {
                        LogUtils.e("Can't perform double vibration and stop alarm for instance: %d because current alarm is: %d",
                            instanceId, mCurrentAlarm!!.mId)
                        return@run
                    }

                    LogUtils.v("AlarmService.stop with double vibration")

                    stopCurrentAlarm()

                    // Double vibration
                    Utils.executeVibrations(mVibrator, longArrayOf(300, 200, 100, 500), -1)
                }

                STOP_ALARM_WITH_SINGLE_VIBRATION_ACTION -> {
                    if (mCurrentAlarm == null) {
                        stopSelf()
                        return@run
                    }

                    if (mCurrentAlarm!!.mId != instanceId) {
                        LogUtils.e("Can't perform single vibration and stop alarm for instance: %d because current alarm is: %d",
                            instanceId, mCurrentAlarm!!.mId)
                        return@run
                    }

                    LogUtils.v("AlarmService.stop with single vibration")

                    stopCurrentAlarm()

                    // Single vibration
                    Utils.executeVibrations(mVibrator, longArrayOf(300, 500), -1)
                }

                ALARM_MUTE_ACTION -> {
                    // Stop hardware without changing the alarm state
                    stopAlarmKlaxon()
                    stopFlash()
                }
            }
        }

        return Service.START_NOT_STICKY
    }

    override fun onDestroy() {
        LogUtils.v("AlarmService.onDestroy() called")

        sIsRunning = false

        if (mPrefs != null) {
            mPrefs!!.unregisterOnSharedPreferenceChangeListener(mPrefListener)
        }

        mPendingAlarmIds.clear()

        if (mCurrentAlarm != null) {
            cleanupCurrentAlarm()
        }

        cancelCoverScreenLaunch()

        stopFlash()

        if (mCameraManager != null && mTorchCallback != null) {
            mCameraManager!!.unregisterTorchCallback(mTorchCallback!!)
        }

        if (mIsRegistered) {
            unregisterReceiver(mActionsReceiver)
            mIsRegistered = false
        }

        AlarmAlertWakeLock.releaseCpuLock()

        super.onDestroy()
    }

    private fun ensureForegroundThenStop() {
        if (SdkUtils.isAtLeastAndroid8()) {
            NotificationUtils.createChannel(this, NotificationUtils.FOREGROUND_SERVICE_CHANNEL_ID)
            val notification = NotificationCompat.Builder(this, NotificationUtils.FOREGROUND_SERVICE_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_tab_alarm_static)
                .setContentTitle(getString(R.string.default_label))
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .build()
            val foregroundServiceType = if (SdkUtils.isAtLeastAndroid14()) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED
            } else {
                0
            }
            ServiceCompat.startForeground(this, Int.MAX_VALUE - 4, notification, foregroundServiceType)
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        stopSelf()
    }

    /**
     * @return `true` if the given instance is not the alarm ringing now; `false` otherwise.
     * Used by the delayed cover screen launch. Main thread only.
     */
    internal fun isNotFiring(instanceId: Long): Boolean {
        return mCurrentAlarm == null || mCurrentAlarm!!.mId != instanceId
    }

    private fun startAlarm(instance: AlarmInstance) {
        LogUtils.v("AlarmService.start with instance: " + instance.mId)
        if (mCurrentAlarm != null) {
            if (mCurrentAlarm!!.mId == instance.mId) {
                return
            }

            LogUtils.i("An alarm is already ringing. Adding instance %d to the queue.", instance.mId)
            if (!mPendingAlarmIds.contains(instance.mId)) {
                mPendingAlarmIds.offer(instance.mId)
            }

            return
        }

        AlarmAlertWakeLock.acquireCpuWakeLock(this)

        mCurrentAlarm = instance
        // A snoozed alarm rings again with the same id, so let its alarm screens handle it again.
        AlarmActivity.onInstanceFired(instance.mId)

        disableDNDIfNeeded(this, instance)

        val alarmExists = instance.mAlarmId?.let { Alarm.getAlarm(contentResolver, it) } != null
        if (!alarmExists) {
            LogUtils.e("AlarmService.startAlarm: parent alarm missing for instance %d", instance.mId)
            mCurrentAlarm = null
            ensureForegroundThenStop()
            AlarmAlertWakeLock.releaseCpuLock()
            return
        }

        AlarmNotifications.showAlarmNotification(
            this, mCurrentAlarm!!, SettingsDAO.getLanguageCode(mPrefs!!), SettingsDAO.getGlobalIntentId(mPrefs!!))

        // Experimental: open AlarmActivity on the cover screen of a folded flip phone.
        mCoverScreenLaunch = CoverScreenAlarmLauncher.launchIfFolded(this, mCurrentAlarm!!)

        val playerConfig = RingtonePlayer.Config(
            SettingsDAO.isAutoRoutingToExternalAudioDevice(mPrefs!!),
            SettingsDAO.shouldUseCustomMediaVolume(mPrefs!!),
            SettingsDAO.getExternalAudioDeviceVolumeValue(mPrefs!!)
        )

        val klaxonConfig = AlarmKlaxon.Config(
            SettingsDAO.isAdvancedAudioPlaybackEnabled(mPrefs!!),
            SettingsDAO.getAlarmFeaturesToDisplay(mPrefs!!).contains(VISIBLE_VOLUME),
            SettingsDAO.getVibrationStartDelay(mPrefs!!),
            SettingsDAO.getAlarmFeaturesToDisplay(mPrefs!!).contains(VISIBLE_VIBRATION_PATTERN),
            SettingsDAO.getVibrationPattern(mPrefs!!),
            playerConfig
        )

        AlarmKlaxon.start(klaxonConfig, mCurrentAlarm!!)

        if (mCurrentAlarm!!.mFlash) {
            setupFlashIfNeeded()

            if (mIsTorchStateKnown) {
                if (mIsUserFlashlightOn) {
                    LogUtils.v("Flashlight is already on by user. Bypassing alarm flash.")
                    mIsFlashActive = false
                } else {
                    startFlash()
                }
            }
        } else {
            mIsFlashActive = false
        }

        val intent = Intent(ALARM_ALERT_ACTION)
            .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            .putExtra(EXTRA_ALARM_ID, mCurrentAlarm!!.mAlarmId ?: Alarm.INVALID_ID)
            .putExtra(EXTRA_ALARM_LABEL, mCurrentAlarm!!.mLabel)
        sendBroadcast(intent)

        attachListeners()
    }

    private fun setupFlashIfNeeded() {
        if (!DeviceUtils.hasBackFlash(this)) {
            return
        }

        if (mTorchCallback != null) {
            return
        }

        if (mCameraManager == null) {
            mCameraManager = applicationContext.getSystemService(CameraManager::class.java)
        }

        if (mCameraManager == null) {
            return
        }

        mCameraId = DeviceUtils.getBackCameraId(mCameraManager!!)
        if (mCameraId == null) {
            return
        }

        if (mHandler == null) {
            mHandler = Handler(Looper.getMainLooper())
        }

        mFlashRunnable = object : Runnable {
            override fun run() {
                // Toggle flash state
                mFlashState = !mFlashState
                DeviceUtils.toggleFlash(mCameraManager, mCameraId, mFlashState)

                // Repeat action after 500ms
                mHandler!!.postDelayed(this, 500)
            }
        }

        mTorchCallback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                super.onTorchModeChanged(cameraId, enabled)
                if (mCameraId != null && mCameraId == cameraId) {
                    // Update the initial state if it is not the alarm that is causing the flash to blink.
                    if (!mIsFlashActive) {
                        mIsUserFlashlightOn = enabled
                    }

                    if (!mIsTorchStateKnown) {
                        mIsTorchStateKnown = true

                        if (mCurrentAlarm != null && mCurrentAlarm!!.mFlash && !mIsUserFlashlightOn) {
                            startFlash()
                        }
                    }
                }
            }
        }

        mCameraManager!!.registerTorchCallback(mTorchCallback!!, mHandler)
    }

    private fun startFlash() {
        if (mIsUserFlashlightOn || mIsFlashActive || mCameraId == null || !DeviceUtils.hasBackFlash(this)) {
            return
        }

        mIsFlashActive = true
        mFlashState = false
        mHandler!!.post(mFlashRunnable!!)
    }

    private fun stopCurrentAlarm() {
        if (mCurrentAlarm == null) {
            LogUtils.v("There is no current alarm to stop")
            stopSelf()
            return
        }

        cleanupCurrentAlarm()

        var alarmStarted = false

        while (!mPendingAlarmIds.isEmpty()) {
            val nextId = mPendingAlarmIds.poll()

            if (nextId == null) {
                continue
            }

            val next = AlarmInstance.getInstance(contentResolver, nextId)

            if (next != null && next.mAlarmState == AlarmInstance.FIRED_STATE) {
                LogUtils.i("Launching the pending alarm: " + nextId)
                startAlarm(next)

                alarmStarted = true
                break
            }
        }

        if (!alarmStarted) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            AlarmAlertWakeLock.releaseCpuLock()
            stopSelf()
        }
    }

    private fun cleanupCurrentAlarm() {
        cancelCoverScreenLaunch()

        stopFlash()

        stopAlarmKlaxon()

        // Internal: AlarmActivity is guaranteed to close (RECEIVER_NOT_EXPORTED)
        val internalDoneIntent = Intent(ALARM_DONE_INTERNAL_ACTION)
            .setPackage(packageName)
            .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
        sendBroadcast(internalDoneIntent)

        // Public : for external automation apps (e.g. Tasker, MacroDroid)
        val publicDoneIntent = Intent(ALARM_DONE_ACTION)
            .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
            .putExtra(EXTRA_ALARM_ID, mCurrentAlarm!!.mAlarmId ?: Alarm.INVALID_ID)
            .putExtra(EXTRA_ALARM_LABEL, mCurrentAlarm!!.mLabel)
        sendBroadcast(publicDoneIntent)

        mCurrentAlarm = null
        detachListeners()
    }

    private fun cancelCoverScreenLaunch() {
        if (mCoverScreenLaunch != null) {
            mCoverScreenLaunch!!.cancel()
            mCoverScreenLaunch = null
        }
    }

    private fun stopFlash() {
        if (mHandler != null && mFlashRunnable != null) {
            mHandler!!.removeCallbacks(mFlashRunnable!!)
        }

        if (mIsFlashActive && DeviceUtils.hasBackFlash(this)) {
            DeviceUtils.toggleFlash(mCameraManager, mCameraId, false)
        }

        mIsFlashActive = false
        mFlashState = false
    }

    private fun stopAlarmKlaxon() {
        AlarmKlaxon.stop()
        AlarmKlaxon.releaseResources()
    }

    private fun attachListeners() {
        if (mSensorManager == null) {
            return
        }
        val sensorManager = mSensorManager!!

        if (mFlipAction != ALARM_NO_ACTION) {
            mFlipListener.reset()
            sensorManager.registerListener(mFlipListener,
                sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER),
                SensorManager.SENSOR_DELAY_NORMAL, 0)
        }

        if (mShakeAction != ALARM_NO_ACTION) {
            mShakeListener.reset()
            sensorManager.registerListener(mShakeListener,
                sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER),
                SensorManager.SENSOR_DELAY_GAME, 50 * 1000) // Batch every 50 milliseconds
        }
    }

    private fun detachListeners() {
        if (mSensorManager == null) {
            return
        }
        val sensorManager = mSensorManager!!

        if (mFlipAction != ALARM_NO_ACTION) {
            sensorManager.unregisterListener(mFlipListener)
        }
        if (mShakeAction != ALARM_NO_ACTION) {
            sensorManager.unregisterListener(mShakeListener)
        }
    }

    private fun handleAction(action: Int) {
        if ((action == ALARM_SNOOZE || action == ALARM_DISMISS) &&
            AlarmUtils.hasMathMission(this, mCurrentAlarm, mMathHardnessLevel!!, mIsPerAlarmMathHardnessLevelDisabled)
        ) {

            // If a math challenge is required, flipping or shaking the device should open the Dialog of that challenge
            // before dismissing/snoozing the alarm.
            if (mIsBound) {
                val requestIntent = Intent(if (action == ALARM_SNOOZE) ALARM_SNOOZE_ACTION else ALARM_DISMISS_ACTION)
                requestIntent.setPackage(packageName)
                requestIntent.addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                sendBroadcast(requestIntent)
            } else {
                LogUtils.i("Screen not ready yet. Resetting sensors.")
                mFlipListener.reset()
                mShakeListener.reset()
            }

            return
        }

        when (action) {
            ALARM_SNOOZE -> {
                val snoozeIntent = AlarmStateManager.createStateChangeIntent(
                    this,
                    mCurrentAlarm!!,
                    AlarmStateManager.ALARM_SNOOZE_TAG,
                    AlarmInstance.SNOOZE_STATE,
                    SettingsDAO.getGlobalIntentId(mPrefs!!)
                )

                snoozeIntent.addFlags(Intent.FLAG_RECEIVER_FOREGROUND)

                sendBroadcast(snoozeIntent)
            }

            ALARM_DISMISS -> {
                val dismissIntent = AlarmStateManager.createStateChangeIntent(
                    this,
                    mCurrentAlarm!!,
                    AlarmStateManager.ALARM_DISMISS_TAG,
                    AlarmInstance.DISMISSED_STATE,
                    SettingsDAO.getGlobalIntentId(mPrefs!!)
                )

                dismissIntent.addFlags(Intent.FLAG_RECEIVER_FOREGROUND)

                sendBroadcast(dismissIntent)

                val alarmId = mCurrentAlarm?.mAlarmId
                if (alarmId != null) {
                    val alarm = Alarm.getAlarm(contentResolver, alarmId)
                    if (alarm != null) {
                        AlarmUtils.launchTask(this, alarm)
                    }
                }
            }

            ALARM_MUTE -> {
                stopAlarmKlaxon()
                stopFlash()
            }
        }
    }

    private interface ResettableSensorEventListener : SensorEventListener {
        fun reset()
    }

    companion object {

        /**
         * Internal action used to start firing an alarm in this service.
         */
        const val START_ALARM_ACTION = "com.anshlabs.clock.START_ALARM_ACTION"

        /**
         * Internal broadcast action listened to by [AlarmActivity] and [AlarmService]
         * (when unbound) to snooze the firing alarm.
         */
        const val ALARM_SNOOZE_ACTION = "com.anshlabs.clock.ALARM_SNOOZE"

        /**
         * Internal broadcast action listened to by [AlarmActivity] and [AlarmService]
         * to dismiss the firing alarm.
         */
        const val ALARM_DISMISS_ACTION = "com.anshlabs.clock.ALARM_DISMISS"

        /**
         * Internal broadcast action listened to by [AlarmActivity] and [AlarmService]
         * to mute the firing alarm without changing its state.
         */
        const val ALARM_MUTE_ACTION = "com.anshlabs.clock.ALARM_MUTE"

        /**
         * Public action broadcast by [AlarmService] when an alarm starts firing.
         * Can be intercepted by external automation apps (e.g. Tasker, MacroDroid).
         * Includes [EXTRA_ALARM_ID] and [EXTRA_ALARM_LABEL].
         */
        const val ALARM_ALERT_ACTION = "com.anshlabs.clock.ALARM_ALERT"

        /**
         * Public action broadcast by [AlarmService] when the firing alarm stops for any reason.
         * Can be intercepted by external automation apps (e.g. Tasker, MacroDroid).
         * Includes [EXTRA_ALARM_ID] and [EXTRA_ALARM_LABEL].
         */
        const val ALARM_DONE_ACTION = "com.anshlabs.clock.ALARM_DONE"

        /**
         * Internal broadcast action sent to [AlarmActivity] when the firing alarm stops.
         */
        const val ALARM_DONE_INTERNAL_ACTION = "com.anshlabs.clock.ALARM_DONE_INTERNAL"

        /**
         * Private action used to stop an alarm with this service.
         */
        private const val STOP_ALARM_ACTION = "com.anshlabs.clock.STOP_ALARM"

        /**
         * Private action used to stop an alarm with a double vibrations when the alarm is snoozed with this service.
         */
        private const val STOP_ALARM_WITH_DOUBLE_VIBRATION_ACTION = "com.anshlabs.clock.STOP_ALARM_WITH_DOUBLE_VIBRATION"

        /**
         * Private action used to stop an alarm with a single vibration when the alarm is dismissed with this service.
         */
        private const val STOP_ALARM_WITH_SINGLE_VIBRATION_ACTION = "com.anshlabs.clock.STOP_ALARM_WITH_SINGLE_VIBRATION"

        /**
         * Internal broadcast action used to reset flip/shake sensors when the math challenge is canceled.
         */
        const val ALARM_RESET_SENSORS_ACTION = "com.anshlabs.clock.ALARM_RESET_SENSORS_ACTION"

        /**
         * Extra containing the parent alarm ID (`long`) attached to [ALARM_ALERT_ACTION]
         * and [ALARM_DONE_ACTION] broadcasts.
         */
        const val EXTRA_ALARM_ID = "com.anshlabs.clock.EXTRA_ALARM_ID"

        /**
         * Extra containing the alarm label (`String`) attached to [ALARM_ALERT_ACTION]
         * and [ALARM_DONE_ACTION] broadcasts.
         */
        const val EXTRA_ALARM_LABEL = "com.anshlabs.clock.EXTRA_ALARM_LABEL"

        /**
         * Constant for No action
         */
        private const val ALARM_NO_ACTION = 0

        /**
         * Constant for Snooze
         */
        private const val ALARM_SNOOZE = 1

        /**
         * Constant for Dismiss
         */
        private const val ALARM_DISMISS = 2

        /**
         * Constant for Mute
         */
        private const val ALARM_MUTE = 3

        /**
         * Whether an instance of [AlarmService] is currently running.
         */
        @Volatile
        private var sIsRunning = false

        private fun disableDNDIfNeeded(context: Context, instance: AlarmInstance) {
            val notificationManager = context.applicationContext.getSystemService(NotificationManager::class.java)

            if (notificationManager == null) {
                return
            }

            if (notificationManager.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL) {
                LogUtils.i("DND already disabled by the alarm")
                return
            }

            val alarmId = instance.mAlarmId ?: return
            val alarm = Alarm.getAlarm(context.contentResolver, alarmId)

            if (alarm != null && alarm.disableDND) {
                if (PermissionUtils.isDNDPermissionEnabled(context)) {
                    try {
                        notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
                        LogUtils.i("DND disabled by the alarm")
                    } catch (e: SecurityException) {
                        LogUtils.e("Permission error when disabling DND", e)
                    }
                } else {
                    LogUtils.w("Cannot disable DND: missing ACCESS_NOTIFICATION_POLICY permission")
                }
            }
        }

        /**
         * Utility method to help stop an alarm properly. Nothing will happen, if alarm is not firing
         * or using a different instance.
         *
         * @param context  application context
         * @param instance you are trying to stop
         */
        @JvmStatic
        fun stopAlarm(context: Context, instance: AlarmInstance) {
            if (!sIsRunning) {
                return
            }

            val intent = AlarmInstance.createIntent(context, AlarmService::class.java, instance.mId).setAction(STOP_ALARM_ACTION)

            // We don't need a wake lock here, since we are trying to kill an alarm
            context.startService(intent)
        }

        /**
         * Utility method to help stop an alarm properly and perform a double vibration when the alarm is snoozed.
         * Nothing will happen, if alarm is not firing or using a different instance.
         *
         * @param context  application context
         * @param instance you are trying to stop
         */
        @JvmStatic
        fun stopAlarmWithDoubleVibration(context: Context, instance: AlarmInstance) {
            if (!sIsRunning) {
                return
            }

            val intent = AlarmInstance.createIntent(context, AlarmService::class.java, instance.mId)
            intent.action = STOP_ALARM_WITH_DOUBLE_VIBRATION_ACTION

            // We don't need a wake lock here, since we are trying to kill an alarm
            context.startService(intent)
        }

        /**
         * Utility method to help stop an alarm properly and perform a single vibration when the alarm is dismissed.
         * Nothing will happen, if alarm is not firing or using a different instance.
         *
         * @param context  application context
         * @param instance you are trying to stop
         */
        @JvmStatic
        fun stopAlarmWithSingleVibration(context: Context, instance: AlarmInstance) {
            if (!sIsRunning) {
                return
            }

            val intent = AlarmInstance.createIntent(context, AlarmService::class.java, instance.mId)
            intent.action = STOP_ALARM_WITH_SINGLE_VIBRATION_ACTION

            // We don't need a wake lock here, since we are trying to kill an alarm
            context.startService(intent)
        }
    }
}
