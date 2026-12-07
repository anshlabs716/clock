/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.ringtone

import android.net.Uri
import com.anshlabs.clock.DeskClockApplication
import com.anshlabs.clock.utils.LogUtils

class RingtonePreviewKlaxon private constructor() {

    data class Config(
        val isAdvancedAudioPlaybackEnabled: Boolean,
        val ringtonePlayerConfig: RingtonePlayer.Config
    )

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
        private var sInstance: RingtonePreviewKlaxon? = null

        @JvmStatic
        @Synchronized
        private fun getInstance(): RingtonePreviewKlaxon {
            if (sInstance == null) {
                sInstance = RingtonePreviewKlaxon()
            }
            return sInstance!!
        }

        @JvmStatic
        fun stop(isAdvancedAudioPlaybackEnabled: Boolean) {
            LogUtils.i("RingtonePreviewKlaxon.stop()")

            if (isAdvancedAudioPlaybackEnabled) {
                if (getInstance().mRingtonePlayer != null) {
                    getInstance().mRingtonePlayer!!.stop()
                }
            } else {
                if (getInstance().mAsyncRingtonePlayer != null) {
                    getInstance().mAsyncRingtonePlayer!!.stop()
                }
            }
        }

        @JvmStatic
        fun stopPreviewFromSpeakers() {
            LogUtils.i("RingtonePreviewKlaxon.stop()")
            if (getInstance().mAsyncRingtonePlayer != null) {
                getInstance().mAsyncRingtonePlayer!!.stop()
            }
        }

        @JvmStatic
        fun start(uri: Uri, config: Config) {
            stop(config.isAdvancedAudioPlaybackEnabled)
            LogUtils.i("RingtonePreviewKlaxon.start()")

            if (config.isAdvancedAudioPlaybackEnabled) {
                getInstance().getRingtonePlayer(config.ringtonePlayerConfig).play(uri, 0)
            } else {
                getInstance().getAsyncRingtonePlayer().play(uri, 0)
            }
        }

        @JvmStatic
        fun startPreviewOnlyFromSpeakers(uri: Uri) {
            stopPreviewFromSpeakers()
            LogUtils.i("RingtonePreviewKlaxon.start()")
            getInstance().getAsyncRingtonePlayer().play(uri, 0)
        }

        @JvmStatic
        @Synchronized
        fun releaseResources() {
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
