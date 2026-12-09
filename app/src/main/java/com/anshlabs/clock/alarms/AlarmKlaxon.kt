/*
 * Copyright (C) 2013 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.alarms

import android.content.Context
import android.media.AudioManager
import android.os.Vibrator

import com.anshlabs.clock.DeskClockApplication
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.provider.AlarmInstance
import com.anshlabs.clock.ringtone.AsyncRingtonePlayer
import com.anshlabs.clock.ringtone.RingtonePlayer
import com.anshlabs.clock.utils.DeviceUtils
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.RingtoneUtils
import com.anshlabs.clock.utils.Utils

/**
 * Manages playing alarm ringtones and vibrating the device.
 */
class AlarmKlaxon private constructor() {

    private var mStarted = false
    private var mAsyncRingtonePlayer: AsyncRingtonePlayer? = null
    private var mRingtonePlayer: RingtonePlayer? = null
    private var mVibrationRunnable: Runnable? = null
    private var mPreviousAlarmVolume = -1

    data class Config(
        val isAdvancedAudio: Boolean,
        val isPerAlarmVolume: Boolean,
        val vibrationDelay: Int,
        val isPerAlarmVibrationPattern: Boolean,
        val globalVibrationPattern: String,
        val ringtonePlayerConfig: RingtonePlayer.Config
    )

    // MediaPlayer
    private fun getAsyncRingtonePlayer(): AsyncRingtonePlayer {
        if (mAsyncRingtonePlayer == null) {
            mAsyncRingtonePlayer = AsyncRingtonePlayer(DeskClockApplication.getAppContext())
        }

        return mAsyncRingtonePlayer!!
    }

    // ExoPlayer
    private fun getRingtonePlayer(config: RingtonePlayer.Config): RingtonePlayer {
        if (mRingtonePlayer == null) {
            mRingtonePlayer = RingtonePlayer(DeskClockApplication.getAppContext(), config)
        }

        return mRingtonePlayer!!
    }

    companion object {

        private var sInstance: AlarmKlaxon? = null

        private fun getInstance(): AlarmKlaxon {
            synchronized(AlarmKlaxon::class.java) {
                if (sInstance == null) {
                    sInstance = AlarmKlaxon()
                }

                return sInstance!!
            }
        }

        @JvmStatic
        fun stop() {
            val instance = getInstance()
            val appContext: Context = DeskClockApplication.getAppContext()

            val vibrationRunnable = instance.mVibrationRunnable
            if (vibrationRunnable != null) {
                AppExecutors.getMainThread().removeCallbacks(vibrationRunnable)
                instance.mVibrationRunnable = null
            }

            if (instance.mStarted) {
                instance.mStarted = false

                if (instance.mRingtonePlayer != null) {
                    LogUtils.v("AlarmKlaxon.stop() ExoPlayer")
                    instance.mRingtonePlayer!!.stop()
                }

                if (instance.mAsyncRingtonePlayer != null) {
                    LogUtils.v("AlarmKlaxon.stop() MediaPlayer")
                    instance.mAsyncRingtonePlayer!!.stop()
                }

                if (instance.mPreviousAlarmVolume != -1) {
                    val audioManager = appContext.getSystemService(AudioManager::class.java)
                    if (audioManager != null) {
                        val currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
                        // Restore the original alarm volume only if it was changed
                        if (currentVolume != instance.mPreviousAlarmVolume) {
                            audioManager.setStreamVolume(AudioManager.STREAM_ALARM, instance.mPreviousAlarmVolume, 0)
                        }
                    }

                    instance.mPreviousAlarmVolume = -1
                }

                val vibrator = appContext.getSystemService(Vibrator::class.java)
                vibrator?.cancel()
            }
        }

        @JvmStatic
        fun start(config: Config, alarmInstance: AlarmInstance) {
            // Make sure we are stopped before starting
            stop()

            val appContext: Context = DeskClockApplication.getAppContext()
            val instance = getInstance()
            val isRingtoneSilent = RingtoneUtils.RINGTONE_SILENT == alarmInstance.mRingtone

            if (!isRingtoneSilent) {
                // Crescendo duration always in milliseconds
                val crescendoDuration = (alarmInstance.mCrescendoDuration * 1000).toLong()
                if (DeviceUtils.isUserUnlocked(appContext) && config.isAdvancedAudio) {
                    LogUtils.v("AlarmKlaxon.start() with ExoPlayer")

                    instance.getRingtonePlayer(config.ringtonePlayerConfig).play(alarmInstance.mRingtone!!, crescendoDuration)
                } else {
                    LogUtils.v("AlarmKlaxon.start() with MediaPlayer")

                    if (config.isPerAlarmVolume) {
                        val audioManager = appContext.getSystemService(AudioManager::class.java)
                        if (audioManager != null) {
                            if (instance.mPreviousAlarmVolume == -1) {
                                instance.mPreviousAlarmVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
                            }

                            val currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
                            if (currentVolume != alarmInstance.mAlarmVolume) {
                                audioManager.setStreamVolume(AudioManager.STREAM_ALARM, alarmInstance.mAlarmVolume, 0)
                            }
                        }
                    }

                    instance.getAsyncRingtonePlayer().play(alarmInstance.mRingtone!!, crescendoDuration)
                }
            }

            if (alarmInstance.mVibrate) {
                var delayInMillis: Long

                if (isRingtoneSilent) {
                    delayInMillis = 0
                    LogUtils.v("AlarmKlaxon: Ringtone is silent, bypassing vibration delay")
                } else {
                    delayInMillis = config.vibrationDelay * 1000L
                    // Add a small safety margin in case the vibration pattern starts with 0 ms,
                    // to prevent any vibration if the alarm stops right at the delay limit.
                    val SAFETY_MARGIN_MS: Long = 300
                    delayInMillis += SAFETY_MARGIN_MS
                }

                instance.mVibrationRunnable = Runnable {
                    val vibrator = appContext.getSystemService(Vibrator::class.java)

                    val patternKey = if (config.isPerAlarmVibrationPattern)
                        alarmInstance.mVibrationPattern ?: config.globalVibrationPattern
                    else
                        config.globalVibrationPattern
                    val pattern = Utils.getVibrationPatternForKey(patternKey)

                    Utils.executeVibrations(vibrator, pattern, 0)
                }

                if (delayInMillis > 0) {
                    LogUtils.v("AlarmKlaxon: vibration scheduled in " + delayInMillis + "ms")
                    AppExecutors.getMainThread().postDelayed(instance.mVibrationRunnable!!, delayInMillis)
                } else {
                    LogUtils.v("AlarmKlaxon: vibration started immediately")
                    instance.mVibrationRunnable!!.run()
                }
            }

            instance.mStarted = true
        }

        @JvmStatic
        fun setAutoRoutingEnabled(enabled: Boolean) {
            val instance = getInstance()
            if (instance.mRingtonePlayer != null) {
                instance.mRingtonePlayer!!.setAutoRoutingEnabled(enabled)
            }
        }

        @JvmStatic
        fun releaseResources() {
            synchronized(AlarmKlaxon::class.java) {
                if (sInstance != null) {
                    if (sInstance!!.mAsyncRingtonePlayer != null) {
                        sInstance!!.mAsyncRingtonePlayer!!.shutdown()
                        sInstance!!.mAsyncRingtonePlayer = null
                    }

                    if (sInstance!!.mRingtonePlayer != null) {
                        sInstance!!.mRingtonePlayer!!.stop()
                        sInstance!!.mRingtonePlayer = null
                    }
                }
            }
        }
    }
}
