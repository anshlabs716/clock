/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.timer

import android.content.Context
import android.net.Uri
import android.os.Vibrator

import com.anshlabs.clock.DeskClockApplication
import com.anshlabs.clock.R
import com.anshlabs.clock.data.Timer
import com.anshlabs.clock.ringtone.AsyncRingtonePlayer
import com.anshlabs.clock.ringtone.RingtonePlayer
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.RingtoneUtils
import com.anshlabs.clock.utils.Utils

/**
 * Manages playing the timer ringtone and vibrating the device.
 */
class TimerKlaxon private constructor() {

    data class Config(
        val isAdvancedAudioPlaybackEnabled: Boolean,
        val ringtonePlayerConfig: RingtonePlayer.Config
    )

    private var mStarted = false
    private var mAsyncRingtonePlayer: AsyncRingtonePlayer? = null
    private var mRingtonePlayer: RingtonePlayer? = null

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

        private var sInstance: TimerKlaxon? = null

        @Synchronized
        private fun getInstance(): TimerKlaxon {
            if (sInstance == null) {
                sInstance = TimerKlaxon()
            }

            return sInstance!!
        }

        @JvmStatic
        fun stop() {
            val instance = getInstance()
            val appContext: Context = DeskClockApplication.getAppContext()

            if (instance.mStarted) {
                instance.mStarted = false

                if (instance.mRingtonePlayer != null) {
                    LogUtils.v("TimerKlaxon.stop() ExoPlayer")
                    instance.mRingtonePlayer!!.stop()
                }

                if (instance.mAsyncRingtonePlayer != null) {
                    LogUtils.v("TimerKlaxon.stop() MediaPlayer")
                    instance.mAsyncRingtonePlayer!!.stop()
                }

                val vibrator = appContext.getSystemService(Vibrator::class.java)
                vibrator.cancel()
            }
        }

        @JvmStatic
        fun start(timer: Timer, config: Config) {
            // Make sure we are stopped before starting
            stop()
            LogUtils.i("TimerKlaxon.start()")

            val appContext: Context = DeskClockApplication.getAppContext()
            val instance = getInstance()
            var uri = timer.getRingtoneUri()

            if (uri == null) {
                uri = RingtoneUtils.getResourceUri(appContext, R.raw.timer_expire)
            }

            // Look up user-selected timer ringtone.
            if (RingtoneUtils.RINGTONE_SILENT == uri) {
                // Special case: Silent ringtone
                LogUtils.i("Playing silent ringtone for timer")
            } else {
                if (RingtoneUtils.isRandomRingtone(uri)) {
                    uri = RingtoneUtils.getRandomRingtoneUri()
                } else if (RingtoneUtils.isRandomCustomRingtone(uri)) {
                    uri = RingtoneUtils.getRandomCustomRingtoneUri()
                }

                // Crescendo duration always in milliseconds
                val crescendoDuration = (timer.getVolumeCrescendoDuration() * 1000).toLong()

                if (config.isAdvancedAudioPlaybackEnabled) {
                    instance.getRingtonePlayer(config.ringtonePlayerConfig).play(uri, crescendoDuration)
                } else {
                    instance.getAsyncRingtonePlayer().play(uri, crescendoDuration)
                }
            }

            if (timer.isVibrate()) {
                val vibrator = appContext.getSystemService(Vibrator::class.java)

                val patternKey = timer.getVibrationPattern()
                val pattern = Utils.getVibrationPatternForKey(patternKey)

                Utils.executeVibrations(vibrator, pattern, 0)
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
        @Synchronized
        fun releaseResources() {
            val instance = sInstance
            if (instance != null) {
                if (instance.mAsyncRingtonePlayer != null) {
                    instance.mAsyncRingtonePlayer!!.shutdown()
                    instance.mAsyncRingtonePlayer = null
                }

                if (instance.mRingtonePlayer != null) {
                    instance.mRingtonePlayer!!.stop()
                    instance.mRingtonePlayer = null
                }
            }
        }
    }
}
