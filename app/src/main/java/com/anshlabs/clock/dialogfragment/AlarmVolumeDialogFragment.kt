// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.dialogfragment

import android.app.Dialog
import android.content.DialogInterface
import android.content.SharedPreferences
import android.graphics.Typeface
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.content.res.AppCompatResources
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import com.anshlabs.clock.DeskClockApplication.Companion.getDefaultSharedPreferences
import android.view.View.GONE
import android.view.View.VISIBLE
import androidx.core.util.TypedValueCompat.dpToPx
import com.anshlabs.clock.R
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.AlarmVolumeDialogBinding
import com.anshlabs.clock.ringtone.RingtonePreviewKlaxon
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.utils.RingtoneUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.google.android.material.slider.Slider

/**
 * DialogFragment to set the volume for alarms.
 */
class AlarmVolumeDialogFragment : DialogFragment() {

    companion object {
        /**
         * The tag that identifies instances of [AlarmVolumeDialogFragment] in the fragment manager.
         */
        const val TAG = "set_alarm_volume_dialog"

        const val REQUEST_KEY = "volume_request_key"
        const val RESULT_VOLUME_VALUE = "result_volume_value"
        private const val ARG_ALARM_VOLUME_VALUE = "arg_alarm_volume_value"
        private const val ARG_RINGTONE_URI = "arg_ringtone_uri"

        /**
         * Creates a new instance of [AlarmVolumeDialogFragment] for use
         * in the alarm editing panel, where the volume value is configured for a specific alarm.
         *
         * @param alarmVolumeValue The volume value in step.
         */
        @JvmStatic
        fun newInstance(alarmVolumeValue: Int, ringtoneUri: Uri?): AlarmVolumeDialogFragment {
            val args = Bundle()
            args.putInt(ARG_ALARM_VOLUME_VALUE, alarmVolumeValue)

            if (ringtoneUri != null) {
                args.putString(ARG_RINGTONE_URI, ringtoneUri.toString())
            }

            val fragment = AlarmVolumeDialogFragment()
            fragment.arguments = args
            return fragment
        }

        /**
         * Displays [AlarmVolumeDialogFragment].
         */
        @JvmStatic
        fun show(manager: FragmentManager, fragment: AlarmVolumeDialogFragment) {
            Utils.showDialogFragment(manager, fragment, TAG)
        }
    }

    private var mBinding: AlarmVolumeDialogBinding? = null
    private var mAudioManager: AudioManager? = null
    private var mRingtoneUri: Uri? = null
    private var mDialogTitle: TextView? = null
    private val mRingtoneHandler = Handler(Looper.getMainLooper())
    private var mRingtoneStopRunnable: Runnable? = null
    private var mCurrentIconResId = -1
    private var mMinVolume = 0
    private var mPreviousVolume = -1
    private var mIsPreviewPlaying = false

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        outState.putInt(ARG_ALARM_VOLUME_VALUE, mBinding!!.alarmVolumeSlider.value.toInt() + mMinVolume)

        if (mRingtoneUri != null) {
            outState.putString(ARG_RINGTONE_URI, mRingtoneUri.toString())
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val prefs: SharedPreferences = getDefaultSharedPreferences(requireContext())
        val typeface = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs))

        val args = requireArguments()
        var uriString: String? = args.getString(ARG_RINGTONE_URI)
        var volumeValue = args.getInt(ARG_ALARM_VOLUME_VALUE, 0)

        if (savedInstanceState != null) {
            uriString = savedInstanceState.getString(ARG_RINGTONE_URI, uriString)
            volumeValue = savedInstanceState.getInt(ARG_ALARM_VOLUME_VALUE, volumeValue)
        }

        if (uriString != null) {
            mRingtoneUri = Uri.parse(uriString)
        } else {
            mRingtoneUri = RingtoneUtils.getFallbackRingtoneUri(requireContext())
        }

        mAudioManager = requireContext().applicationContext.getSystemService(AudioManager::class.java)

        val maxVolume = mAudioManager!!.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        mMinVolume = RingtoneUtils.getAlarmMinVolume(mAudioManager!!)
        val clampedVolume = Math.max(mMinVolume, Math.min(volumeValue, maxVolume))
        val currentVolume = clampedVolume - mMinVolume

        mBinding = AlarmVolumeDialogBinding.inflate(layoutInflater)

        mBinding!!.alarmVolumeValue.typeface = typeface

        mBinding!!.alarmVolumeWarning.setTypeface(typeface, Typeface.ITALIC)

        val maxRange = Math.max(1f, (maxVolume - mMinVolume).toFloat())
        mBinding!!.alarmVolumeSlider.valueTo = maxRange
        mBinding!!.alarmVolumeSlider.valueFrom = 0f
        mBinding!!.alarmVolumeSlider.stepSize = 1f
        mBinding!!.alarmVolumeSlider.value = currentVolume.toFloat()

        updateVolumeText(clampedVolume, maxVolume)
        updateVolumeButtonStates(currentVolume, maxVolume - mMinVolume)
        updateWarningVisibility(mBinding!!.alarmVolumeWarning, currentVolume)

        mBinding!!.sliderMinusIcon.setOnClickListener { v ->
            val newValue = mBinding!!.alarmVolumeSlider.value - 1f
            if (newValue >= mBinding!!.alarmVolumeSlider.valueFrom) {
                mBinding!!.alarmVolumeSlider.value = newValue

                val newVolume = newValue.toInt() + mMinVolume
                startRingtonePreview(newVolume)
            }
        }

        mBinding!!.sliderPlusIcon.setOnClickListener { v ->
            val newValue = mBinding!!.alarmVolumeSlider.value + 1f
            if (newValue <= mBinding!!.alarmVolumeSlider.valueTo) {
                mBinding!!.alarmVolumeSlider.value = newValue

                val newVolume = newValue.toInt() + mMinVolume
                startRingtonePreview(newVolume)
            }
        }

        mBinding!!.alarmVolumeSlider.addOnChangeListener { slider, progress, fromUser ->
            val intProgress = progress.toInt()
            val newVolume = intProgress + mMinVolume

            updateDialogIcon(newVolume, maxVolume)
            updateVolumeText(newVolume, maxVolume)
            updateVolumeButtonStates(intProgress, slider.valueTo.toInt())
            updateWarningVisibility(mBinding!!.alarmVolumeWarning, intProgress)

            if (fromUser) {
                if (mIsPreviewPlaying) {
                    mAudioManager!!.setStreamVolume(AudioManager.STREAM_ALARM, newVolume, 0)
                }
            }
        }

        mBinding!!.alarmVolumeSlider.addOnSliderTouchListener(object : Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: Slider) {
                val newVolume = slider.value.toInt() + mMinVolume
                startRingtonePreview(newVolume)
            }

            override fun onStopTrackingTouch(slider: Slider) {
            }
        })

        val initialPercent = ((clampedVolume.toFloat() / maxVolume) * 100).toInt()
        val initialIconResId = if (initialPercent < 50)
            R.drawable.ic_volume_down
        else
            R.drawable.ic_volume_up

        mCurrentIconResId = initialIconResId

        return CustomDialog.create(
            requireContext(),
            null,
            AppCompatResources.getDrawable(requireContext(), initialIconResId),
            getString(R.string.alarm_volume_title),
            null,
            mBinding!!.root,
            getString(android.R.string.ok),
            { d, w ->
                stopRingtonePreview()
                setVolumeValue()
            },
            getString(android.R.string.cancel),
            { d, w -> stopRingtonePreview() },
            null,
            null,
            object : CustomDialog.OnDialogReady {
                override fun onReady(dialog: AlertDialog) {
                    mDialogTitle = dialog.findViewById(R.id.dialog_title)
                }
            },
            CustomDialog.SoftInputMode.NONE
        )
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)

        stopRingtonePreview()
    }

    override fun onStop() {
        super.onStop()

        stopRingtonePreview()
    }

    override fun onDestroyView() {
        stopRingtonePreview()

        mRingtoneHandler.removeCallbacksAndMessages(null)

        mBinding!!.alarmVolumeSlider.clearOnChangeListeners()
        mBinding!!.alarmVolumeSlider.clearOnSliderTouchListeners()

        mBinding!!.sliderMinusIcon.setOnClickListener(null)
        mBinding!!.sliderPlusIcon.setOnClickListener(null)

        mAudioManager = null

        mBinding = null

        mDialogTitle = null
        mRingtoneStopRunnable = null
        mRingtoneUri = null

        mCurrentIconResId = -1

        super.onDestroyView()
    }

    /**
     * Set the alarm volume.
     */
    private fun setVolumeValue() {
        val result = Bundle()
        val volumeValue = mBinding!!.alarmVolumeSlider.value.toInt() + mMinVolume
        result.putInt(RESULT_VOLUME_VALUE, volumeValue)

        parentFragmentManager.setFragmentResult(REQUEST_KEY, result)
    }

    /**
     * Updates the dialog icon based on the set volume.
     *
     * @param currentVolume The current volume value (in steps).
     * @param maxVolume     The maximum possible volume (in steps).
     */
    private fun updateDialogIcon(currentVolume: Int, maxVolume: Int) {
        val percent = ((currentVolume.toFloat() / maxVolume) * 100).toInt()

        val targetIconResId = if (percent < 50)
            R.drawable.ic_volume_down
        else
            R.drawable.ic_volume_up

        if (targetIconResId != mCurrentIconResId) {
            mCurrentIconResId = targetIconResId

            mDialogTitle!!.setCompoundDrawablesRelativeWithIntrinsicBounds(
                AppCompatResources.getDrawable(requireContext(), targetIconResId), null, null, null)
            mDialogTitle!!.compoundDrawablePadding = dpToPx(18f, resources.displayMetrics).toInt()
        }
    }

    /**
     * Updates the text view displaying the current alarm volume as a percentage.
     *
     * @param currentVolume The current volume value (in steps).
     * @param maxVolume     The maximum possible volume (in steps).
     */
    private fun updateVolumeText(currentVolume: Int, maxVolume: Int) {
        val percent = ((currentVolume.toFloat() / maxVolume) * 100).toInt()
        mBinding!!.alarmVolumeValue.text = String.format(Utils.getLocaleFromContext(requireContext()), "%d%%", percent)
    }

    /**
     * Enables or disables the volume plus/minus buttons based on the current slider progress.
     *
     * @param progress    The current progress of the slider (volume level in steps).
     * @param maxProgress The maximum progress of the slider.
     */
    private fun updateVolumeButtonStates(progress: Int, maxProgress: Int) {
        ThemeUtils.updateSliderButtonEnabledState(requireContext(), mBinding!!.sliderMinusIcon, progress > 0)
        ThemeUtils.updateSliderButtonEnabledState(requireContext(), mBinding!!.sliderPlusIcon, progress < maxProgress)
    }

    /**
     * Shows or hides the low volume warning text based on the slider's progress.
     * The warning becomes visible when the volume reaches the minimum allowed level.
     *
     * @param warningText The TextView used for the warning message.
     * @param progress    The current slider value.
     */
    private fun updateWarningVisibility(warningText: TextView, progress: Int) {
        warningText.visibility = if (progress <= 0) VISIBLE else GONE
    }

    /**
     * Starts a preview of the alarm ringtone at the given volume level.
     * Temporarily sets the alarm stream volume and restores it after a short delay.
     *
     * @param newVolume The volume level (in steps) to apply during the preview.
     */
    fun startRingtonePreview(newVolume: Int) {
        if (mRingtoneStopRunnable != null) {
            mRingtoneHandler.removeCallbacks(mRingtoneStopRunnable!!)
        }

        // Save the current system volume
        if (mPreviousVolume == -1) {
            mPreviousVolume = mAudioManager!!.getStreamVolume(AudioManager.STREAM_ALARM)
        }

        // Temporarily apply the new volume
        mAudioManager!!.setStreamVolume(AudioManager.STREAM_ALARM, newVolume, 0)

        var ringtoneUri = mRingtoneUri
        if (RingtoneUtils.isRandomRingtone(ringtoneUri!!)) {
            ringtoneUri = RingtoneUtils.getRandomRingtoneUri()
        } else if (RingtoneUtils.isRandomCustomRingtone(ringtoneUri)) {
            ringtoneUri = RingtoneUtils.getRandomCustomRingtoneUri()
        }

        // Start ringtone with volume applied
        RingtonePreviewKlaxon.startPreviewOnlyFromSpeakers(ringtoneUri!!)

        mIsPreviewPlaying = true

        mRingtoneStopRunnable = Runnable { stopRingtonePreview() }

        // Schedule volume shutdown and restore after 5 seconds
        mRingtoneHandler.postDelayed(mRingtoneStopRunnable!!, RingtoneUtils.ALARM_PREVIEW_DURATION_MS)
    }

    /**
     * Stops the ringtone preview and restores the original alarm volume level.
     */
    fun stopRingtonePreview() {
        if (!mIsPreviewPlaying) {
            return
        }

        if (mRingtoneStopRunnable != null) {
            mRingtoneHandler.removeCallbacks(mRingtoneStopRunnable!!)
        }

        RingtonePreviewKlaxon.stopPreviewFromSpeakers()

        RingtonePreviewKlaxon.releaseResources()

        // Restore the system volume
        if (mPreviousVolume != -1) {
            mAudioManager!!.setStreamVolume(AudioManager.STREAM_ALARM, mPreviousVolume, 0)
            mPreviousVolume = -1
        }

        mIsPreviewPlaying = false
    }
}
