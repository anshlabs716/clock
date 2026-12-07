/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.settings.custompreference

import android.content.Context
import android.content.SharedPreferences
import android.database.ContentObserver
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.AttributeSet
import android.view.View
import android.view.View.GONE
import android.widget.ImageView
import android.widget.TextView

import androidx.appcompat.content.res.AppCompatResources
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder

import com.anshlabs.clock.DeskClockApplication
import com.anshlabs.clock.R
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.SettingsPreferenceSliderLayoutBinding
import com.anshlabs.clock.ringtone.RingtonePlayer
import com.anshlabs.clock.ringtone.RingtonePreviewKlaxon
import com.anshlabs.clock.utils.RingtoneUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.google.android.material.slider.Slider

import android.media.AudioManager.STREAM_ALARM

class AlarmVolumePreference(context: Context, attrs: AttributeSet?) : Preference(context, attrs) {

    private var mBinding: SettingsPreferenceSliderLayoutBinding? = null

    private val mPrefs: SharedPreferences
    private val mAudioManager: AudioManager

    private val mMinVolume: Int
    private val mMaxVolume: Int
    private val mRingtoneHandler = Handler(Looper.getMainLooper())
    private var mRingtoneStopRunnable: Runnable? = null
    private var mIsPreviewPlaying = false

    init {
        mPrefs = DeskClockApplication.getDefaultSharedPreferences(context)

        mAudioManager = context.applicationContext.getSystemService(AudioManager::class.java)

        // Minimum volume for alarm is not 0, calculate it.
        mMinVolume = RingtoneUtils.getAlarmMinVolume(mAudioManager)
        mMaxVolume = mAudioManager.getStreamMaxVolume(STREAM_ALARM) - mMinVolume
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        if (holder.itemView.isInEditMode) {
            // Skip logic during Android Studio preview
            return
        }

        super.onBindViewHolder(holder)

        mBinding = SettingsPreferenceSliderLayoutBinding.bind(holder.itemView)
        val mBinding = mBinding!!

        // Disable click feedback for this preference.
        holder.itemView.isClickable = false

        mBinding.slider.valueTo = mMaxVolume.toFloat()
        mBinding.slider.valueFrom = 0f
        mBinding.slider.stepSize = 1f
        mBinding.slider.value = (mAudioManager.getStreamVolume(STREAM_ALARM) - mMinVolume).toFloat()

        updateSliderSummary(mBinding.summary)

        mBinding.sliderMinusIcon.setImageDrawable(AppCompatResources.getDrawable(context, R.drawable.ic_volume_down))

        mBinding.sliderPlusIcon.setImageDrawable(AppCompatResources.getDrawable(context, R.drawable.ic_volume_up))

        setupVolumeSliderButton(mBinding.sliderMinusIcon, -1)
        setupVolumeSliderButton(mBinding.sliderPlusIcon, +1)
        updateSliderButtonStates()

        mBinding.resetSliderValue.visibility = GONE

        val volumeObserver: ContentObserver = object : ContentObserver(mBinding.slider.handler) {
            override fun onChange(selfChange: Boolean) {
                // Volume was changed elsewhere, update our slider.
                val currentVolume = (mAudioManager.getStreamVolume(STREAM_ALARM) - mMinVolume).toFloat()
                mBinding.slider.value = currentVolume
                updateSliderSummary(mBinding.summary)
            }
        }

        mBinding.slider.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                context.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, volumeObserver)
            }

            override fun onViewDetachedFromWindow(v: View) {
                context.contentResolver.unregisterContentObserver(volumeObserver)
            }
        })

        mBinding.slider.addOnChangeListener { slider, progress, fromUser ->
            if (fromUser) {
                val newVolume = progress.toInt() + mMinVolume
                mAudioManager.setStreamVolume(STREAM_ALARM, newVolume, 0)
                updateSliderSummary(mBinding.summary)
                updateSliderButtonStates()
            }
        }

        mBinding.slider.addOnSliderTouchListener(object : Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: Slider) {
                startRingtonePreview()
            }

            override fun onStopTrackingTouch(slider: Slider) {
            }
        })
    }

    /**
     * Updates the summary text view to show the current alarm volume as a percentage.
     */
    private fun updateSliderSummary(sliderSummary: TextView) {
        val currentVolume = mAudioManager.getStreamVolume(STREAM_ALARM)
        val maxVolume = mAudioManager.getStreamMaxVolume(STREAM_ALARM)
        val volumePercentage = ((currentVolume.toFloat() / maxVolume) * 100).toInt()

        val formattedText = String.format(Utils.getLocaleFromContext(context), "%d%%", volumePercentage)
        sliderSummary.post { sliderSummary.text = formattedText }
    }

    /**
     * Configures the minus or plus button to adjust the alarm volume when clicked.
     *
     * @param button the ImageView button (minus or plus)
     * @param delta  +1 to increase volume, -1 to decrease
     */
    private fun setupVolumeSliderButton(button: ImageView, delta: Int) {
        button.setOnClickListener { v ->
            val current = mBinding!!.slider.value.toInt()
            val max = mBinding!!.slider.valueTo.toInt()

            val newValue = Math.min(Math.max(current + delta, 0), max)
            if (newValue != current) {
                mBinding!!.slider.value = newValue.toFloat()
                updateVolume(mAudioManager)
                startRingtonePreview()
                updateSliderButtonStates()
            }
        }
    }

    /**
     * Enables or disables the minus and plus buttons based on the current slider value
     * and the enabled state of the preference.
     */
    private fun updateSliderButtonStates() {
        val isPrefEnabled = isEnabled
        val progress = mBinding!!.slider.value.toInt()
        val max = mBinding!!.slider.valueTo.toInt()
        val hasExternalAudioDevice = RingtoneUtils.hasExternalAudioDeviceConnected(
            context, SettingsDAO.isAutoRoutingToExternalAudioDevice(mPrefs))

        ThemeUtils.updateSliderButtonEnabledState(context, mBinding!!.sliderMinusIcon, isPrefEnabled
            && progress > 0
            && !hasExternalAudioDevice)

        ThemeUtils.updateSliderButtonEnabledState(context, mBinding!!.sliderPlusIcon, isPrefEnabled
            && progress < max
            && !hasExternalAudioDevice)
    }

    private fun updateVolume(audioManager: AudioManager) {
        val newVolume = mBinding!!.slider.value.toInt() + mMinVolume
        audioManager.setStreamVolume(STREAM_ALARM, newVolume, 0)
    }

    private fun startRingtonePreview() {
        if (mRingtoneStopRunnable != null) {
            mRingtoneHandler.removeCallbacks(mRingtoneStopRunnable!!)
        }

        // If we are not currently playing, start.
        var ringtoneUri: Uri = DataModel.getDataModel().getAlarmRingtoneUriFromSettings()
        if (RingtoneUtils.isRandomRingtone(ringtoneUri)) {
            ringtoneUri = RingtoneUtils.getRandomRingtoneUri()
        } else if (RingtoneUtils.isRandomCustomRingtone(ringtoneUri)) {
            ringtoneUri = RingtoneUtils.getRandomCustomRingtoneUri()
        }

        val playerConfig = RingtonePlayer.Config(
            SettingsDAO.isAutoRoutingToExternalAudioDevice(mPrefs),
            SettingsDAO.shouldUseCustomMediaVolume(mPrefs),
            SettingsDAO.getExternalAudioDeviceVolumeValue(mPrefs)
        )

        val klaxonConfig = RingtonePreviewKlaxon.Config(
            SettingsDAO.isAdvancedAudioPlaybackEnabled(mPrefs),
            playerConfig
        )

        RingtonePreviewKlaxon.start(ringtoneUri, klaxonConfig)

        mIsPreviewPlaying = true

        mRingtoneStopRunnable = Runnable { stopRingtonePreview() }
        // Stop the preview after 5 seconds
        mRingtoneHandler.postDelayed(mRingtoneStopRunnable!!, RingtoneUtils.ALARM_PREVIEW_DURATION_MS)
    }

    fun stopRingtonePreview() {
        if (!mIsPreviewPlaying) {
            return
        }

        if (mRingtoneStopRunnable != null) {
            mRingtoneHandler.removeCallbacks(mRingtoneStopRunnable!!)
        }

        RingtonePreviewKlaxon.stop(SettingsDAO.isAdvancedAudioPlaybackEnabled(mPrefs))
        RingtonePreviewKlaxon.releaseResources()

        mIsPreviewPlaying = false
    }
}
