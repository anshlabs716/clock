// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.ringtone

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.RingtoneUtils.Companion.IN_CALL_VOLUME
import androidx.media3.common.Player.REPEAT_MODE_ONE
import com.anshlabs.clock.utils.RingtoneUtils
import com.anshlabs.clock.utils.SdkUtils

/**
 * Controls the playback of alarm ringtones with advanced audio routing and volume management.
 *
 *
 * Playback is powered by [ExoPlayer], offering consistent behavior across Android versions
 * and audio scenarios.
 *
 *
 * **Key features:**
 *
 *  * Optional crescendo playback by gradually increasing volume over a configurable duration.
 *  * In-call support with reduced playback volume.
 *  * Automatic fallback to a default ringtone in case of failure.
 *  * Automatic routing to external audio devices (Bluetooth or wired headphones) if connected;
 * otherwise to the speaker.
 *  * Volume control:
 *  * When an external audio device is connected, media volume is increased to 70% if too low.
 *  * When no external audio device is connected, media volume is muted to isolate the alarm.
 *  * Media volume is always restored to its original state on stop or routing change.
 *
 *  * Handles dynamic device changes via [AudioDeviceCallback].
 *  * Note: Unlike [MediaPlayer], ExoPlayer does not introduce a pause or silence
 * between repeat cycles; playback is seamless unless a silent segment is manually inserted.
 *
 */
@OptIn(UnstableApi::class)
class RingtonePlayer(context: Context, config: Config) {

    data class Config(
        val isAutoRoutingEnabled: Boolean,
        val shouldUseCustomMediaVolume: Boolean,
        val externalVolumePercentage: Int // de 0 à 100
    )

    private val mContext: Context
    private var mConfig: Config
    private var mExoPlayer: ExoPlayer? = null
    private val mAudioManager: AudioManager
    private var mAudioDeviceCallback: AudioDeviceCallback? = null

    private var mAudioFocusRequest: android.media.AudioFocusRequest? = null

    private var mCrescendoDuration: Long = 0
    private var mCrescendoStopTime: Long = 0
    private var mOriginalMediaVolume = -1
    private var mMediaVolumeModified = false
    private var mIsCrescendoRunningForSystemMediaVolume = false
    private val mSystemVolumeCrescendoToken = Object()
    private val mVolumeHandler = Handler(Looper.getMainLooper())

    private val mVolumeAdjustmentRunnable: Runnable = object : Runnable {
        override fun run() {
            if (adjustVolume()) {
                mVolumeHandler.postDelayed(this, 50)
            }
        }
    }

    /**
     * Listener attached to the [ExoPlayer] instance to handle playback state changes.
     *
     *
     * Once the player enters `STATE_READY`, this listener begins playback and sets
     * the volume appropriately based on the current context:
     *
     *  * If a phone call is active, volume is reduced to a safe level (12.5%).
     *  * If a crescendo duration is specified, playback starts silently and volume increases gradually.
     *  * Otherwise, volume is immediately set to maximum (100%).
     *
     */
    private val mPlayerListener: Player.Listener = object : Player.Listener {
        override fun onPlaybackStateChanged(state: Int) {
            if (state == Player.STATE_READY) {
                mExoPlayer!!.play()

                if (RingtoneUtils.isInTelephoneCall(mAudioManager)) {
                    mExoPlayer!!.setVolume(IN_CALL_VOLUME)
                } else if (mCrescendoDuration > 0) {
                    mCrescendoStopTime = System.currentTimeMillis() + mCrescendoDuration
                    mExoPlayer!!.setVolume(0f)
                    mVolumeHandler.post(mVolumeAdjustmentRunnable)
                } else {
                    mExoPlayer!!.setVolume(1f)
                }
            }
        }
    }

    init {
        mContext = context

        mAudioManager = context.applicationContext.getSystemService(AudioManager::class.java)

        mConfig = config
    }

    /**
     * Starts playback of the specified alarm ringtone, handling output routing,
     * volume adjustment, and crescendo effects.
     *
     *
     * This method configures an [ExoPlayer] instance to play the ringtone with
     * appropriate audio attributes based on the current audio environment.
     *
     *
     * **Key behaviors:**
     *
     *  * If an external audio device is connected:
     *  * Audio is routed to the external audio device.
     *  * Media volume is raised to 70% of the max volume (if lower).
     *
     *  * If no external audio device is connected:
     *  * Audio is routed to the built-in speaker (if available).
     *  * Media volume is temporarily muted (set to 0).
     *
     *  * If the device is in a phone call, a fallback ringtone is used at reduced volume.
     *  * The ringtone is played in loop mode, with optional crescendo over a configurable duration.
     *  * The current media volume is saved and restored later in [stop].
     *
     */
    fun play(ringtoneUri: Uri, crescendoDuration: Long) {
        var ringtoneUri = ringtoneUri
        if (mExoPlayer != null) {
            stopSystemMediaVolumeCrescendo()
            stop()
        }

        if (mConfig.isAutoRoutingEnabled && mAudioDeviceCallback == null) {
            initAudioDeviceCallback()
        }

        mCrescendoDuration = crescendoDuration

        var isExternalAudioDevice = false
        var preferredDevice: AudioDeviceInfo? = null

        if (mConfig.isAutoRoutingEnabled) {
            isExternalAudioDevice = RingtoneUtils.hasExternalAudioDeviceConnected(mContext, true)
            preferredDevice = findExternalAudioDevice()
        }

        // If an external audio device is connected, set the media volume;
        // Otherwise, mute the media volume to so that the alarm can be heard properly
        mOriginalMediaVolume = mAudioManager.getStreamVolume(AudioManager.STREAM_MUSIC)

        if (isExternalAudioDevice) {
            if (mConfig.shouldUseCustomMediaVolume) {
                setMediaVolumeForExternalAudioDevices(getExternalAudioDeviceVolumeFromPrefs())
            }
        } else {
            val reducedVolume = 0

            if (mOriginalMediaVolume > reducedVolume) {
                mAudioManager.setStreamVolume(AudioManager.STREAM_MUSIC, reducedVolume, 0)
                mMediaVolumeModified = true
            }
        }

        mExoPlayer = ExoPlayer.Builder(mContext)
            .setAudioAttributes(buildAudioAttributes(isExternalAudioDevice), false)
            .build()

        requestAudioFocus(isExternalAudioDevice)

        val inCall = RingtoneUtils.isInTelephoneCall(mAudioManager)

        if (inCall) {
            ringtoneUri = RingtoneUtils.getInCallRingtoneUri(mContext)
        }

        if (ringtoneUri == RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)) {
            ringtoneUri = RingtoneManager.getActualDefaultRingtoneUri(mContext, RingtoneManager.TYPE_ALARM)
        }

        if (ringtoneUri == null || !RingtoneUtils.isRingtoneUriReadable(mContext, ringtoneUri)) {
            ringtoneUri = RingtoneUtils.getFallbackRingtoneUri(mContext)
        }

        LOGGER.d("RingtonePlayer - Playing ringtone URI: " + ringtoneUri)

        mExoPlayer!!.setMediaItem(MediaItem.fromUri(ringtoneUri))

        mExoPlayer!!.repeatMode = REPEAT_MODE_ONE

        if (preferredDevice == null) {
            preferredDevice = findSpeakerDevice(mAudioManager)
        }

        if (preferredDevice != null) {
            mExoPlayer!!.setPreferredAudioDevice(preferredDevice)
            LOGGER.v("Preferred audio device set at start: " + preferredDevice.type)
        }

        mExoPlayer!!.addListener(mPlayerListener)

        mExoPlayer!!.prepare()
    }

    /**
     * Stops ringtone playback, restores previous media volume if it was modified,
     * removes ExoPlayer listeners and callbacks, and unregisters the audio device callback.
     *
     *
     * This method ensures proper cleanup after playback to avoid audio leaks and restores
     * the system state, including volume levels and registered listeners.
     */
    fun stop() {
        stopSystemMediaVolumeCrescendo()

        if (mExoPlayer != null) {
            mExoPlayer!!.stop()
            mExoPlayer!!.removeListener(mPlayerListener)
            mExoPlayer!!.release()
            mExoPlayer = null
        }

        mVolumeHandler.removeCallbacks(mVolumeAdjustmentRunnable)

        mCrescendoDuration = 0
        mCrescendoStopTime = 0

        // Restore the media volume to its original state
        if (mMediaVolumeModified && mOriginalMediaVolume >= 0) {
            val currentVolume = mAudioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            if (currentVolume != mOriginalMediaVolume) {
                mAudioManager.setStreamVolume(AudioManager.STREAM_MUSIC, mOriginalMediaVolume, 0)
            }
            mMediaVolumeModified = false
        }
        mOriginalMediaVolume = -1

        if (mConfig.isAutoRoutingEnabled && mAudioDeviceCallback != null) {
            mAudioManager.unregisterAudioDeviceCallback(mAudioDeviceCallback!!)
            mAudioDeviceCallback = null
        }

        abandonAudioFocus()
    }

    /**
     * @return `true` if volume was adjusted and the crescendo is still ongoing;
     * `false` if the crescendo is complete or playback is not active.
     */
    private fun adjustVolume(): Boolean {
        if (mExoPlayer == null) {
            return false
        }

        val state = mExoPlayer!!.playbackState
        val isPlaying = (state == Player.STATE_READY || state == Player.STATE_BUFFERING) && mExoPlayer!!.playWhenReady

        if (!isPlaying) {
            return false
        }

        val currentTime = System.currentTimeMillis()
        if (currentTime > mCrescendoStopTime) {
            mExoPlayer!!.setVolume(1f)
            return false
        }

        val volume = RingtoneUtils.computeVolume(currentTime, mCrescendoStopTime, mCrescendoDuration)
        mExoPlayer!!.setVolume(volume)

        return true
    }

    /**
     * Registers an [AudioDeviceCallback] to monitor audio output device changes,
     * such as Bluetooth connections or disconnections.
     *
     *
     * When an external audio device is connected, playback is forced to that device,
     * and media volume is increased for proper audibility. If the external audio device is
     * removed, playback is redirected to the built-in speaker, and the media volume is restored.
     */
    private fun initAudioDeviceCallback() {
        if (!mConfig.isAutoRoutingEnabled || mAudioDeviceCallback != null) {
            return
        }

        mAudioDeviceCallback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<AudioDeviceInfo>) {
                for (device in addedDevices) {
                    if (RingtoneUtils.isExternalAudioDevice(device)) {
                        LOGGER.v("External audio device connected: forcing playback to it")
                        if (mExoPlayer != null) {
                            mExoPlayer!!.setPreferredAudioDevice(device)

                            mExoPlayer!!.setAudioAttributes(buildAudioAttributes(true), false)

                            requestAudioFocus(true)

                            // Set the media volume for external audio devices
                            if (mConfig.shouldUseCustomMediaVolume && mAudioManager != null) {
                                setMediaVolumeForExternalAudioDevices(getExternalAudioDeviceVolumeFromPrefs())
                            }
                        }
                    }
                }
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<AudioDeviceInfo>) {
                for (device in removedDevices) {
                    if (RingtoneUtils.isExternalAudioDevice(device)) {
                        LOGGER.v("External audio device disconnected: switching back to speaker")
                        if (mExoPlayer != null) {
                            val speaker = findSpeakerDevice(mAudioManager)

                            if (speaker != null) {
                                mExoPlayer!!.setPreferredAudioDevice(speaker)
                            }

                            mExoPlayer!!.setAudioAttributes(buildAudioAttributes(false), false)

                            // Restore the media volume to its original state
                            if (mMediaVolumeModified && mOriginalMediaVolume >= 0) {
                                val currentVolume = mAudioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                if (currentVolume > mOriginalMediaVolume) {
                                    mAudioManager.setStreamVolume(AudioManager.STREAM_MUSIC, mOriginalMediaVolume, 0)
                                }
                                mMediaVolumeModified = false
                            }
                        }
                    }
                }
            }
        }

        mAudioManager.registerAudioDeviceCallback(mAudioDeviceCallback, null)
    }

    /**
     * Adjusts the media volume when an external audio device is connected.
     *
     *
     * If the current system media volume is lower than the target volume, this method starts
     * a smooth crescendo to the target volume to avoid a brief volume spike.
     * Otherwise, it immediately sets the volume to the target level.
     *
     * @param targetVolume The desired media volume level for external audio devices.
     */
    private fun setMediaVolumeForExternalAudioDevices(targetVolume: Int) {
        if (targetVolume <= 0 || targetVolume > mAudioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)) {
            return
        }

        val currentVolume = mAudioManager.getStreamVolume(AudioManager.STREAM_MUSIC)

        if (mOriginalMediaVolume == -1) {
            mOriginalMediaVolume = currentVolume
        }

        if (currentVolume < targetVolume) {
            startSystemMediaVolumeCrescendo(targetVolume)
        } else {
            mAudioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVolume, 0)
        }

        mMediaVolumeModified = true
    }

    /**
     * Gradually increases the system media volume from the current level up to the specified target volume.
     *
     *
     * The crescendo lasts approximately 2 seconds and increments the volume in discrete steps.
     * If the target volume is less than or equal to the current volume, no action is taken.
     *
     * @param targetVolume The target volume level to reach at the end of the crescendo.
     */
    private fun startSystemMediaVolumeCrescendo(targetVolume: Int) {
        val startVolume = mAudioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val volumeDiff = targetVolume - startVolume
        if (volumeDiff <= 0) {
            return
        }

        val steps = Math.abs(volumeDiff)
        val stepDuration = 2000L / steps
        mIsCrescendoRunningForSystemMediaVolume = true

        for (i in 1..steps) {
            val newVolume = startVolume + i
            mVolumeHandler.postAtTime({
                if (mIsCrescendoRunningForSystemMediaVolume) {
                    mAudioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newVolume, 0)
                }
            }, mSystemVolumeCrescendoToken, SystemClock.uptimeMillis() + (stepDuration * i))
        }
    }

    /**
     * Stops any ongoing system media volume crescendo.
     *
     *
     * After calling this method, scheduled volume increases from a previous
     * call to [startSystemMediaVolumeCrescendo] will be canceled.
     */
    private fun stopSystemMediaVolumeCrescendo() {
        mIsCrescendoRunningForSystemMediaVolume = false

        mVolumeHandler.removeCallbacksAndMessages(mSystemVolumeCrescendoToken)
    }

    /**
     * Builds and returns [AudioAttributes] for the ExoPlayer instance based on output target.
     *
     *
     * If an external audio device is connected, usage is set to [C.USAGE_MEDIA]
     * to enable playback. Otherwise, [C.USAGE_ALARM] is used to ensure the ringtone plays
     * over system alarm audio.
     */
    private fun buildAudioAttributes(externalAudioDeviceConnected: Boolean): AudioAttributes {
        return AudioAttributes.Builder()
            .setUsage(if (externalAudioDeviceConnected) C.USAGE_MEDIA else C.USAGE_ALARM)
            .setContentType(C.AUDIO_CONTENT_TYPE_SONIFICATION)
            .build()
    }

    /**
     * Builds the [android.media.AudioAttributes] used specifically for requesting audio focus,
     * based on whether an external audio device is connected or not.
     *
     * @param externalAudioDeviceConnected `true` if an external audio device is connected;
     * `false` otherwise.
     * @return An [android.media.AudioAttributes] instance configured for audio focus requests.
     */
    private fun buildAudioFocusAttributes(externalAudioDeviceConnected: Boolean): android.media.AudioAttributes {
        val usage = if (externalAudioDeviceConnected)
            android.media.AudioAttributes.USAGE_MEDIA
        else
            android.media.AudioAttributes.USAGE_ALARM

        return android.media.AudioAttributes.Builder()
            .setUsage(usage)
            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }

    /**
     * Requests transient audio focus based on the output device
     * (Bluetooth/wired headphones/headset or speaker).
     * Uses the appropriate stream type and audio attributes for each Android API level.
     *
     * @param isExternalAudioDevice `true` if the output is routed through an external audio device;
     * `false` for speaker.
     */
    private fun requestAudioFocus(isExternalAudioDevice: Boolean) {
        val systemAttributes = buildAudioFocusAttributes(isExternalAudioDevice)

        if (SdkUtils.isAtLeastAndroid8()) {
            mAudioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(systemAttributes)
                .build()

            mAudioManager.requestAudioFocus(mAudioFocusRequest!!)
        } else {
            val streamType = if (isExternalAudioDevice) AudioManager.STREAM_MUSIC else AudioManager.STREAM_ALARM
            //noinspection deprecation
            mAudioManager.requestAudioFocus(null, streamType, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        }
    }

    /**
     * Abandons the previously acquired audio focus.
     */
    private fun abandonAudioFocus() {
        if (SdkUtils.isAtLeastAndroid8() && mAudioFocusRequest != null) {
            mAudioManager.abandonAudioFocusRequest(mAudioFocusRequest!!)
            mAudioFocusRequest = null
        } else {
            //noinspection deprecation
            mAudioManager.abandonAudioFocus(null)
        }
    }

    /**
     * @return the volume value when an external audio device is connected.
     */
    private fun getExternalAudioDeviceVolumeFromPrefs(): Int {
        val maxVolume = mAudioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        return (maxVolume * (mConfig.externalVolumePercentage / 100f)).toInt()
    }

    /**
     * Searches for and returns the first connected external audio output device.
     *
     *
     * Iterates through all available output audio devices to find one that matches
     * known Bluetooth device types (A2DP or SCO).
     */
    private fun findExternalAudioDevice(): AudioDeviceInfo? {
        if (!mConfig.isAutoRoutingEnabled) {
            return null
        }

        for (device in mAudioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
            if (RingtoneUtils.isExternalAudioDevice(device)) {
                return device
            }
        }

        return null
    }

    /**
     * Searches for and returns the built-in speaker output device.
     */
    private fun findSpeakerDevice(audioManager: AudioManager): AudioDeviceInfo? {
        for (device in audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
            if (device.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) {
                return device
            }
        }

        return null
    }

    fun setAutoRoutingEnabled(enabled: Boolean) {
        if (mConfig.isAutoRoutingEnabled == enabled) {
            return
        }

        mConfig = Config(enabled, mConfig.shouldUseCustomMediaVolume, mConfig.externalVolumePercentage)

        if (enabled) {
            if (mAudioDeviceCallback == null) {
                initAudioDeviceCallback()
            }
        } else {
            if (mAudioDeviceCallback != null) {
                mAudioManager.unregisterAudioDeviceCallback(mAudioDeviceCallback!!)
                mAudioDeviceCallback = null
            }
        }
    }

    companion object {
        private val LOGGER = LogUtils.Logger("RingtonePlayer")
    }
}
