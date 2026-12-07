// SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only

package com.anshlabs.clock.ringtone

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.RingtoneUtils
import com.anshlabs.clock.utils.RingtoneUtils.Companion.IN_CALL_VOLUME
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.Utils
import java.util.Objects
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

/**
 * This class controls playback of alarm ringtones using a dedicated background thread.
 * It ensures that all playback operations (start, stop, volume adjustment) are performed off
 * the main thread, avoiding potential ANRs (Application Not Responding errors).
 *
 *
 * Ringtone playback is implemented using [MediaPlayer], which provides greater control
 * over audio playback, such as better error handling, more consistent behavior across devices,
 * and accurate duration retrieval for crescendo effects.
 *
 *
 * Key features:
 *
 *  * Runs all playback logic (including crescendo volume changes) on a background thread.
 *  * Supports in-call playback mode with reduced volume to avoid disturbing phone calls.
 *  * Handles playback failures gracefully by falling back to a built-in ringtone via
 * [RingtoneUtils.getResourceUri].
 *  * Supports optional crescendo playback by progressively increasing the volume over a defined duration.
 *
 *
 * Compared to the previous [Ringtone]-based implementation, this version using [MediaPlayer]
 * allows for more robust playback across a wider range of Android versions and devices.
 * However, it may require permission to read external URIs if the ringtone is not a local resource.
 */
class AsyncRingtonePlayer(context: Context) {

    private val mContext: Context

    /**
     * The executor used to schedule and execute tasks asynchronously in a single thread.
     */
    private val mExecutor: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor()

    /**
     * Represents the future of a scheduled volume adjustment task.
     */
    private var volumeAdjustmentFuture: ScheduledFuture<*>? = null

    private var mPlaybackDelegate: PlaybackDelegate? = null

    init {
        // Use a DirectBoot compatible context if supported
        mContext = Utils.getSafeStorageContext(context)
    }

    /**
     * Plays the ringtone.
     */
    fun play(ringtoneUri: Uri, crescendoDuration: Long) {
        LOGGER.d("Executing play")
        mExecutor.execute {
            if (getPlaybackDelegate().play(mContext, ringtoneUri, crescendoDuration)) {
                scheduleVolumeAdjustment()
            }
        }
    }

    /**
     * Stops playing the ringtone.
     */
    fun stop() {
        LOGGER.d("Executing stop")
        mExecutor.execute {
            getPlaybackDelegate().stop()
            cancelVolumeAdjustment()
        }
    }

    /**
     * Releases the resources associated with the `AsyncRingtonePlayer` by stopping the execution
     * of its `Executor.
     */
    fun shutdown() {
        if (!mExecutor.isShutdown) {
            LOGGER.d("Releasing AsyncRingtonePlayer resources")
            mExecutor.shutdown()
        } else {
            LOGGER.d("No AsyncRingtonePlayer to release")
        }
    }

    /**
     * Schedules an adjustment of the playback volume 50ms in the future.
     */
    private fun scheduleVolumeAdjustment() {
        LOGGER.v("Scheduling volume adjustment")

        cancelVolumeAdjustment()

        volumeAdjustmentFuture = mExecutor.scheduleWithFixedDelay({
            if (!getPlaybackDelegate().adjustVolume()) {
                cancelVolumeAdjustment()
            }
        }, 0, 50, TimeUnit.MILLISECONDS)
    }

    /**
     * Cancels any current task that adjusts the volume, if one is active.
     */
    private fun cancelVolumeAdjustment() {
        if (volumeAdjustmentFuture != null && !volumeAdjustmentFuture!!.isCancelled) {
            volumeAdjustmentFuture!!.cancel(true)
            volumeAdjustmentFuture = null
        }
    }

    /**
     * @return the platform-specific playback delegate to use to play the ringtone.
     */
    private fun getPlaybackDelegate(): PlaybackDelegate {
        if (mPlaybackDelegate == null) {
            mPlaybackDelegate = MediaPlayerPlaybackDelegate()
        }

        return mPlaybackDelegate!!
    }

    /**
     * Loops playback of a ringtone using [MediaPlayer].
     */
    private class MediaPlayerPlaybackDelegate : PlaybackDelegate {

        private var mAudioManager: AudioManager? = null
        private var mMediaPlayer: MediaPlayer? = null
        private var mAudioFocusRequest: AudioFocusRequest? = null

        private var mCrescendoDuration: Long = 0
        private var mCrescendoStopTime: Long = 0

        override fun play(context: Context, ringtoneUri: Uri, crescendoDuration: Long): Boolean {
            var ringtoneUri = ringtoneUri
            mCrescendoDuration = crescendoDuration

            mAudioManager = context.applicationContext.getSystemService(AudioManager::class.java)
            val inCall = RingtoneUtils.isInTelephoneCall(mAudioManager!!)

            if (inCall) {
                ringtoneUri = RingtoneUtils.getInCallRingtoneUri(context)
            }

            val defaultAlarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            if (Objects.equals(defaultAlarmUri, ringtoneUri)) {
                val actualDefault = RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_ALARM)
                if (actualDefault != null) {
                    ringtoneUri = actualDefault
                }
            }

            LOGGER.d("AsyncRingtonePlayer - Playing ringtone URI: " + ringtoneUri)

            mMediaPlayer = RingtoneUtils.createPreparedMediaPlayer(
                context,
                ringtoneUri,
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                RingtoneUtils.getFallbackRingtoneUri(context)
            )

            if (mMediaPlayer == null) {
                LOGGER.e("Unable to prepare MediaPlayer for ringtone.")
                return false
            }

            mMediaPlayer!!.isLooping = true

            if (inCall) {
                mMediaPlayer!!.setVolume(IN_CALL_VOLUME, IN_CALL_VOLUME)
            } else if (crescendoDuration > 0) {
                mMediaPlayer!!.setVolume(0f, 0f)
                mCrescendoStopTime = Utils.now() + crescendoDuration
            } else {
                mMediaPlayer!!.setVolume(1f, 1f)
            }

            requestAudioFocus()
            mMediaPlayer!!.start()

            return crescendoDuration > 0
        }

        override fun stop() {
            if (mMediaPlayer != null) {
                if (mMediaPlayer!!.isPlaying) {
                    mMediaPlayer!!.stop()
                }
                mMediaPlayer!!.release()
                mMediaPlayer = null
            }

            mCrescendoDuration = 0
            mCrescendoStopTime = 0

            abandonAudioFocus()
        }

        override fun adjustVolume(): Boolean {
            if (mMediaPlayer == null || !mMediaPlayer!!.isPlaying) {
                return false
            }

            val currentTime = Utils.now()
            if (currentTime > mCrescendoStopTime) {
                mMediaPlayer!!.setVolume(1f, 1f)
                return false
            }

            val volume = RingtoneUtils.computeVolume(currentTime, mCrescendoStopTime, mCrescendoDuration)
            mMediaPlayer!!.setVolume(volume, volume)

            return true
        }

        private fun requestAudioFocus() {
            if (SdkUtils.isAtLeastAndroid8()) {
                mAudioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                    .build()

                mAudioManager!!.requestAudioFocus(mAudioFocusRequest!!)
            } else {
                //noinspection deprecation
                mAudioManager!!.requestAudioFocus(null, AudioManager.STREAM_ALARM, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            }
        }

        private fun abandonAudioFocus() {
            if (mAudioManager != null) {
                if (SdkUtils.isAtLeastAndroid8()) {
                    if (mAudioFocusRequest != null) {
                        mAudioManager!!.abandonAudioFocusRequest(mAudioFocusRequest!!)
                        mAudioFocusRequest = null
                    }
                } else {
                    //noinspection deprecation
                    mAudioManager!!.abandonAudioFocus(null)
                }
            }
        }
    }

    companion object {
        private val LOGGER = LogUtils.Logger("AsyncRingtonePlayer")
    }
}
