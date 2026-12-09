/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.timer

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper

import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat

import com.anshlabs.clock.DeskClockApplication.Companion.getDefaultSharedPreferences
import com.anshlabs.clock.R
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.Timer
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.events.Events
import com.anshlabs.clock.utils.DeviceUtils
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.NotificationUtils
import com.anshlabs.clock.utils.SdkUtils

import java.util.Arrays

/**
 *
 * This service exists solely to allow [android.app.AlarmManager] and timer notifications
 * to alter the state of timers without disturbing the notification shade. If an activity were used
 * instead (even one that is not displayed) the notification manager implicitly closes the
 * notification shade which clashes with the use case of starting/pausing/resetting timers without
 * disturbing the notification shade.
 *
 *
 * The service has a second benefit. It is used to start heads-up notifications for expired
 * timers in the foreground. This keeps the entire application in the foreground and thus prevents
 * the operating system from killing it while expired timers are firing.
 */
class TimerService : Service() {

    private lateinit var mPrefs: SharedPreferences

    private var mCameraManager: CameraManager? = null
    private var mCameraId: String? = null
    private var mFlashState = false
    private var mIsFlashActive = false
    private var mIsUserFlashlightOn = false
    private var mTorchCallback: CameraManager.TorchCallback? = null
    private lateinit var mHandler: Handler
    private lateinit var mFlashRunnable: Runnable

    private var mSensorManager: SensorManager? = null
    private var mIsFlipActionEnabled = false
    private var mIsShakeActionEnabled = false

    private var mAudioManager: AudioManager? = null
    private var mAudioFocusRequest: AudioFocusRequest? = null

    private val mFlipListener: ResettableSensorEventListener = object : ResettableSensorEventListener {

        // Accelerometers are not quite accurate.
        private val GRAVITY_UPPER_THRESHOLD: Float = 1.3f * SensorManager.STANDARD_GRAVITY
        private val GRAVITY_LOWER_THRESHOLD: Float = 0.7f * SensorManager.STANDARD_GRAVITY
        private val SENSOR_SAMPLES = 3
        private val mSamples = BooleanArray(SENSOR_SAMPLES)
        private var mStopped = false
        private var mWasFaceUp = false
        private var mSampleIndex = 0

        override fun onAccuracyChanged(sensor: Sensor, acc: Int) {
        }

        override fun reset() {
            mWasFaceUp = false
            mStopped = false
            Arrays.fill(mSamples, false)
        }

        private fun filterSamples(): Boolean {
            var allPass = true
            for (sample in mSamples) {
                allPass = allPass && sample
            }
            return allPass
        }

        override fun onSensorChanged(event: SensorEvent) {
            // Add a sample overwriting the oldest one. Several samples
            // are used to avoid the erroneous values the sensor sometimes
            // returns.
            val z = event.values[2]

            if (mStopped) {
                return
            }

            if (!mWasFaceUp) {
                // Check if its face up enough.
                mSamples[mSampleIndex] = (z > GRAVITY_LOWER_THRESHOLD) && (z < GRAVITY_UPPER_THRESHOLD)

                // face up
                if (filterSamples()) {
                    mWasFaceUp = true
                    Arrays.fill(mSamples, false)
                }
            } else {
                // Check if its face down enough.
                mSamples[mSampleIndex] = (z < -GRAVITY_LOWER_THRESHOLD) && (z > -GRAVITY_UPPER_THRESHOLD)

                // face down
                if (filterSamples()) {
                    mStopped = true
                    handleAction(mIsFlipActionEnabled)
                }
            }

            mSampleIndex = (mSampleIndex + 1) % SENSOR_SAMPLES
        }
    }

    private val mShakeListener: ResettableSensorEventListener = object : ResettableSensorEventListener {
        private val BUFFER = 5
        private val gravity = FloatArray(3)
        private var average = 0f
        private var fill = 0
        private var mStopped = false
        private var mInitialized = false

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

            for (i in 0 until 3) {
                gravity[i] = alpha * gravity[i] + (1 - alpha) * event.values[i]
            }

            val x = event.values[0] - gravity[0]
            val y = event.values[1] - gravity[1]
            val z = event.values[2] - gravity[2]

            val sensitivity = SettingsDAO.getTimerShakeIntensity(mPrefs)

            if (fill <= BUFFER) {
                average += Math.abs(x) + Math.abs(y) + Math.abs(z)
                fill++
            } else {
                if (average / BUFFER >= sensitivity) {
                    mStopped = true
                    handleAction(mIsShakeActionEnabled)
                }
                average = 0f
                fill = 0
            }
        }
    }

    override fun onBind(intent: Intent): IBinder? {
        return null
    }

    override fun onCreate() {
        super.onCreate()

        mPrefs = getDefaultSharedPreferences(this)
        // Set up for flip and shake actions
        mIsFlipActionEnabled = SettingsDAO.isFlipActionForTimersEnabled(mPrefs)
        mIsShakeActionEnabled = SettingsDAO.isShakeActionForTimersEnabled(mPrefs)

        if (mIsFlipActionEnabled || mIsShakeActionEnabled) {
            mSensorManager = applicationContext.getSystemService(SensorManager::class.java)
        }

        mAudioManager = applicationContext.getSystemService(AudioManager::class.java)

        mCameraManager = applicationContext.getSystemService(CameraManager::class.java)
        mHandler = Handler(Looper.getMainLooper())

        getBackCameraId()

        mTorchCallback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                super.onTorchModeChanged(cameraId, enabled)
                if (mCameraId != null && mCameraId == cameraId) {
                    // Update the initial state if it is not the alarm that is causing the flash to blink.
                    if (!mIsFlashActive) {
                        mIsUserFlashlightOn = enabled
                    }
                }
            }
        }

        if (mCameraManager != null) {
            mCameraManager!!.registerTorchCallback(mTorchCallback!!, mHandler)
        }

        mFlashRunnable = object : Runnable {
            override fun run() {
                // Toggle flash state
                mFlashState = !mFlashState
                toggleFlash(mFlashState)

                // Repeat action after 500ms
                mHandler.postDelayed(this, 500L)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val dataModel = DataModel.getDataModel()

        try {
            if (intent == null || !ACTION_TIMER_EXPIRED.equals(intent.action)) {
                return Service.START_NOT_STICKY
            }

            // Look up the timer in question.
            val timerId = intent.getIntExtra(EXTRA_TIMER_ID, -1)
            val timer = dataModel.getTimer(timerId)

            // If the timer cannot be located, ignore the action.
            if (timer == null) {
                return Service.START_NOT_STICKY
            }

            val label = intent.getIntExtra(Events.EXTRA_EVENT_LABEL, R.string.label_intent)
            Events.sendTimerEvent(R.string.action_fire, label)
            dataModel.expireTimer(this, timer)
            turnOnFlash(timer)
            stopMedia(timer)
            attachListeners()
        } finally {
            // This service is foreground when expired timers exist and stopped when none exist.
            val expiredTimers = dataModel.getExpiredTimers()

            if (expiredTimers.isEmpty()) {
                ensureForegroundThenStop()
            } else {
                val currentActiveTimer = expiredTimers[expiredTimers.size - 1]

                if (currentActiveTimer.isFlashOn()) {
                    if (!mIsUserFlashlightOn && !mIsFlashActive) {
                        mIsFlashActive = true
                        mHandler.post(mFlashRunnable)
                    }
                } else {
                    stopFlash()
                }
            }
        }

        return Service.START_NOT_STICKY
    }

    private fun ensureForegroundThenStop() {
        if (SdkUtils.isAtLeastAndroid8()) {
            NotificationUtils.createChannel(this, NotificationUtils.FOREGROUND_SERVICE_CHANNEL_ID)
            val notification = NotificationCompat.Builder(this, NotificationUtils.FOREGROUND_SERVICE_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_tab_timer_static)
                .setContentTitle(getString(R.string.timer_notification_label))
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .build()
            val foregroundServiceType = if (SdkUtils.isAtLeastAndroid14()) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED
            } else {
                0
            }
            ServiceCompat.startForeground(this, Int.MAX_VALUE - 3, notification, foregroundServiceType)
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        stopSelf()
    }

    override fun onDestroy() {
        LogUtils.v("TimerService.onDestroy() called")
        super.onDestroy()

        detachListeners()

        stopFlash()

        if (mCameraManager != null && mTorchCallback != null) {
            mCameraManager!!.unregisterTorchCallback(mTorchCallback!!)
        }

        if (mAudioManager != null) {
            try {
                if (SdkUtils.isAtLeastAndroid8() && mAudioFocusRequest != null) {
                    mAudioManager!!.abandonAudioFocusRequest(mAudioFocusRequest!!)
                    mAudioFocusRequest = null
                } else {
                    //noinspection deprecation
                    @Suppress("DEPRECATION")
                    mAudioManager!!.abandonAudioFocus(null)
                }
            } catch (e: Exception) {
                LogUtils.e("TimerService - Failed to abandon audio focus", e)
            }
        }
    }

    private fun turnOnFlash(timer: Timer) {
        if (!timer.isFlashOn()) {
            // If the last timer added to the list of expired timers does not have the flash enabled
            // while another timer is triggered with the flash on, stop the flash.
            stopFlash()
            return
        }

        if (mIsUserFlashlightOn) {
            LogUtils.v("Flashlight is already on by user. Bypassing timer flash.")
        } else if (!mIsFlashActive) {
            mIsFlashActive = true
            mHandler.post(mFlashRunnable)
        }
    }

    private fun stopFlash() {
        mHandler.removeCallbacks(mFlashRunnable)

        if (mIsFlashActive && DeviceUtils.hasBackFlash(this)) {
            toggleFlash(false)
        }

        mIsFlashActive = false
    }

    private fun getBackCameraId() {
        val cameraManager = mCameraManager ?: return
        try {
            for (id in cameraManager.getCameraIdList()) {
                val characteristics = cameraManager.getCameraCharacteristics(id)
                val lensFacing = characteristics.get(CameraCharacteristics.LENS_FACING)
                // Check if it is the rear camera
                if (lensFacing != null && lensFacing == CameraCharacteristics.LENS_FACING_BACK) {
                    mCameraId = id
                    break
                }
            }

            if (mCameraId == null) {
                LogUtils.e("mCameraId is null")
            }
        } catch (e: CameraAccessException) {
            LogUtils.e("TimerService.onCreate - Failed to access the flash unit", e)
        }
    }

    private fun toggleFlash(state: Boolean) {
        val cameraManager = mCameraManager ?: return
        try {
            if (DeviceUtils.hasBackFlash(this) && mCameraId != null) {
                cameraManager.setTorchMode(mCameraId!!, state)
            }
        } catch (e: CameraAccessException) {
            LogUtils.e("TimerService.toggleFlash - Failed to access the flash unit", e)
        }
    }

    private fun stopMedia(timer: Timer) {
        if (mAudioManager == null || !timer.getTurnOffMedia()) {
            return
        }

        LogUtils.i("TimerService - Media paused for sleep timer")

        try {
            // Requesting audio focus ensures that media is paused.
            if (SdkUtils.isAtLeastAndroid8()) {
                mAudioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build())
                    .build()
                mAudioManager!!.requestAudioFocus(mAudioFocusRequest!!)
            } else {
                //noinspection deprecation
                @Suppress("DEPRECATION")
                mAudioManager!!.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
            }
        } catch (e: Exception) {
            LogUtils.e("TimerService - Failed to dispatch media pause or request audio focus", e)
        }
    }

    private fun attachListeners() {
        if (mSensorManager == null) {
            return
        }

        if (mIsFlipActionEnabled) {
            mFlipListener.reset()
            mSensorManager!!.registerListener(mFlipListener,
                mSensorManager!!.getDefaultSensor(Sensor.TYPE_ACCELEROMETER),
                SensorManager.SENSOR_DELAY_NORMAL, 0)
        }

        if (mIsShakeActionEnabled) {
            mShakeListener.reset()
            mSensorManager!!.registerListener(mShakeListener,
                mSensorManager!!.getDefaultSensor(Sensor.TYPE_ACCELEROMETER),
                SensorManager.SENSOR_DELAY_GAME, 50 * 1000) // Batch every 50 milliseconds
        }
    }

    private fun detachListeners() {
        if (mSensorManager == null) {
            return
        }

        if (mIsFlipActionEnabled) {
            mSensorManager!!.unregisterListener(mFlipListener)
        }

        if (mIsShakeActionEnabled) {
            mSensorManager!!.unregisterListener(mShakeListener)
        }
    }

    private fun handleAction(actionIsEnabled: Boolean) {
        if (actionIsEnabled) {
            DataModel.getDataModel().resetOrDeleteExpiredTimers(R.string.label_intent)
        }
    }

    private interface ResettableSensorEventListener : SensorEventListener {
        fun reset()
    }

    companion object {
        /**
         * Extra for many actions specific to a given timer.
         */
        const val EXTRA_TIMER_ID = "com.anshlabs.clock.extra.TIMER_ID"
        private const val ACTION_PREFIX = "com.anshlabs.clock.action."

        /**
         * Shows the tab with timers; scrolls to a specific timer.
         */
        const val ACTION_SHOW_TIMER = ACTION_PREFIX + "SHOW_TIMER"

        /**
         * Pauses running timers; resets expired timers.
         */
        const val ACTION_PAUSE_TIMER = ACTION_PREFIX + "PAUSE_TIMER"

        /**
         * Starts the sole timer.
         */
        const val ACTION_START_TIMER = ACTION_PREFIX + "START_TIMER"

        /**
         * Resets the timer.
         */
        const val ACTION_RESET_TIMER = ACTION_PREFIX + "RESET_TIMER"

        /**
         * Adds minutes or hour to the timer.
         */
        const val ACTION_ADD_CUSTOM_TIME_TO_TIMER = ACTION_PREFIX + "ADD_CUSTOM_TIME_TO_TIMER"
        const val ACTION_REMOVE_CUSTOM_TIME_TO_TIMER = ACTION_PREFIX + "REMOVE_CUSTOM_TIME_TO_TIMER"
        const val ACTION_TIMER_EXPIRED = ACTION_PREFIX + "TIMER_EXPIRED"
        const val ACTION_UPDATE_NOTIFICATION = ACTION_PREFIX + "UPDATE_NOTIFICATION"
        const val ACTION_RESET_EXPIRED_TIMERS = ACTION_PREFIX + "RESET_EXPIRED_TIMERS"
        const val ACTION_RESET_MISSED_TIMERS = ACTION_PREFIX + "RESET_MISSED_TIMERS"

        @JvmStatic
        fun createTimerExpiredIntent(context: Context, timer: Timer?): Intent {
            val timerId = if (timer == null) -1 else timer.getId()
            return Intent(context, TimerService::class.java)
                .setAction(ACTION_TIMER_EXPIRED)
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                .putExtra(EXTRA_TIMER_ID, timerId)
        }

        @JvmStatic
        fun createResetExpiredTimersIntent(context: Context): Intent {
            return Intent(context, TimerAlertReceiver::class.java)
                .setAction(ACTION_RESET_EXPIRED_TIMERS)
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
        }

        @JvmStatic
        fun createAddCustomTimeToTimerIntent(context: Context, timerId: Int): Intent {
            return Intent(context, TimerAlertReceiver::class.java)
                .setAction(ACTION_ADD_CUSTOM_TIME_TO_TIMER)
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                .putExtra(EXTRA_TIMER_ID, timerId)
        }

        @JvmStatic
        fun createUpdateNotificationIntent(context: Context): Intent {
            return Intent(context, TimerAlertReceiver::class.java)
                .setAction(ACTION_UPDATE_NOTIFICATION)
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
        }
    }
}
