// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.dialogfragment

import android.app.Dialog
import android.content.SharedPreferences
import android.graphics.Typeface
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.content.res.AppCompatResources
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import com.anshlabs.clock.DeskClockApplication.Companion.getDefaultSharedPreferences
import androidx.core.util.TypedValueCompat.dpToPx
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_BLUR_INTENSITY
import com.anshlabs.clock.R
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.AlarmBlurIntensityDialogBinding
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils

class BlurIntensityDialogFragment : DialogFragment() {

    companion object {
        /**
         * The tag that identifies instances of [BlurIntensityDialogFragment] in the fragment manager.
         */
        const val TAG = "blur_intensity_dialog"

        const val REQUEST_KEY = "blur_intensity_request_key"
        const val RESULT_BLUR_INTENSITY_VALUE = "result_blur_intensity_value"
        private const val ARG_ALARM_BLUR_INTENSITY_VALUE = "arg_alarm_blur_intensity_value"

        /**
         * Creates a new instance of [BlurIntensityDialogFragment] for use
         * in the alarm editing panel, where the blur intensity value is configured for a specific alarm.
         *
         * @param blurIntensityValue The blur intensity value.
         */
        @JvmStatic
        fun newInstance(blurIntensityValue: Int): BlurIntensityDialogFragment {
            val args = Bundle()
            args.putInt(ARG_ALARM_BLUR_INTENSITY_VALUE, blurIntensityValue)

            val fragment = BlurIntensityDialogFragment()
            fragment.arguments = args
            return fragment
        }

        /**
         * Displays [BlurIntensityDialogFragment].
         */
        @JvmStatic
        fun show(manager: FragmentManager, fragment: BlurIntensityDialogFragment) {
            Utils.showDialogFragment(manager, fragment, TAG)
        }
    }

    private var mBinding: AlarmBlurIntensityDialogBinding? = null
    private var mDialogTitle: TextView? = null
    private var mDefaultButton: Button? = null

    private var mCurrentIconResId = -1

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        outState.putInt(ARG_ALARM_BLUR_INTENSITY_VALUE, mBinding!!.alarmBlurIntensitySlider.value.toInt())
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val prefs: SharedPreferences = getDefaultSharedPreferences(requireContext())
        val typeface = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs))

        val args = requireArguments()
        var blurIntensityValue = args.getInt(ARG_ALARM_BLUR_INTENSITY_VALUE, DEFAULT_BLUR_INTENSITY)

        if (savedInstanceState != null) {
            blurIntensityValue = savedInstanceState.getInt(ARG_ALARM_BLUR_INTENSITY_VALUE, blurIntensityValue)
        }

        mBinding = AlarmBlurIntensityDialogBinding.inflate(layoutInflater)

        mBinding!!.alarmBlurIntensityValue.typeface = typeface

        mBinding!!.alarmBlurIntensitySlider.valueTo = 100f
        mBinding!!.alarmBlurIntensitySlider.valueFrom = 0f
        mBinding!!.alarmBlurIntensitySlider.stepSize = 1f
        mBinding!!.alarmBlurIntensitySlider.value = blurIntensityValue.toFloat()

        updateBlurIntensityText(blurIntensityValue)
        updateBlurIntensityButtonStates(blurIntensityValue)

        mBinding!!.sliderMinusIcon.setOnClickListener { v ->
            val currentValue = mBinding!!.alarmBlurIntensitySlider.value
            val minValue = mBinding!!.alarmBlurIntensitySlider.valueFrom
            val newValue = Math.max(minValue, currentValue - 5f)

            mBinding!!.alarmBlurIntensitySlider.value = newValue
        }

        mBinding!!.sliderPlusIcon.setOnClickListener { v ->
            val currentValue = mBinding!!.alarmBlurIntensitySlider.value
            val maxValue = mBinding!!.alarmBlurIntensitySlider.valueTo
            val newValue = Math.min(maxValue, currentValue + 5f)

            mBinding!!.alarmBlurIntensitySlider.value = newValue
        }

        mBinding!!.alarmBlurIntensitySlider.addOnChangeListener { slider, progress, fromUser ->
            updateDialogIcon(progress.toInt())
            updateBlurIntensityText(progress.toInt())
            updateBlurIntensityButtonStates(progress.toInt())
            updateDefaultButtonState(progress.toInt())
        }

        val initialIconResId = if (blurIntensityValue < 50)
            R.drawable.ic_blur_decrease
        else
            R.drawable.ic_blur_increase

        mCurrentIconResId = initialIconResId

        return CustomDialog.create(
            requireContext(),
            null,
            AppCompatResources.getDrawable(requireContext(), initialIconResId),
            getString(R.string.blur_intensity_title),
            null,
            mBinding!!.root,
            getString(android.R.string.ok),
            { d, w ->
                val blurIntensity = mBinding!!.alarmBlurIntensitySlider.value.toInt()
                setBlurIntensityValue(blurIntensity)
            },
            getString(android.R.string.cancel),
            null,
            getString(R.string.label_default),
            { d, w -> setBlurIntensityValue(DEFAULT_BLUR_INTENSITY) },
            object : CustomDialog.OnDialogReady {
                override fun onReady(dialog: AlertDialog) {
                    mDialogTitle = dialog.findViewById(R.id.dialog_title)
                    mDefaultButton = dialog.getButton(AlertDialog.BUTTON_NEUTRAL)

                    val blurIntensity = mBinding!!.alarmBlurIntensitySlider.value.toInt()

                    updateDefaultButtonState(blurIntensity)
                }
            },
            CustomDialog.SoftInputMode.NONE
        )
    }

    override fun onDestroyView() {
        mBinding!!.alarmBlurIntensitySlider.clearOnChangeListeners()
        mBinding!!.alarmBlurIntensitySlider.clearOnSliderTouchListeners()

        mBinding!!.sliderMinusIcon.setOnClickListener(null)
        mBinding!!.sliderPlusIcon.setOnClickListener(null)

        mBinding = null

        mDialogTitle = null
        mDefaultButton = null

        mCurrentIconResId = -1

        super.onDestroyView()
    }

    /**
     * Updates the text view displaying the current blur intensity value.
     *
     * @param currentBlurIntensity The current blur intensity value.
     */
    private fun updateBlurIntensityText(currentBlurIntensity: Int) {
        if (currentBlurIntensity == DEFAULT_BLUR_INTENSITY) {
            mBinding!!.alarmBlurIntensityValue.setText(R.string.label_none)
        } else {
            mBinding!!.alarmBlurIntensityValue.text = currentBlurIntensity.toString()
        }
    }

    /**
     * Enables or disables the plus/minus buttons based on the current slider progress.
     *
     * @param progress The current progress of the slider.
     */
    private fun updateBlurIntensityButtonStates(progress: Int) {
        ThemeUtils.updateSliderButtonEnabledState(requireContext(), mBinding!!.sliderMinusIcon, progress > DEFAULT_BLUR_INTENSITY)
        ThemeUtils.updateSliderButtonEnabledState(requireContext(), mBinding!!.sliderPlusIcon, progress < 100)
    }

    /**
     * Updates the dialog icon based on the set blur intensity.
     *
     * @param currentBlurIntensity The current blur intensity value.
     */
    private fun updateDialogIcon(currentBlurIntensity: Int) {
        val targetIconResId = if (currentBlurIntensity < 50)
            R.drawable.ic_blur_decrease
        else
            R.drawable.ic_blur_increase

        if (targetIconResId != mCurrentIconResId) {
            mCurrentIconResId = targetIconResId

            mDialogTitle!!.setCompoundDrawablesRelativeWithIntrinsicBounds(
                AppCompatResources.getDrawable(requireContext(), targetIconResId), null, null, null)
            mDialogTitle!!.compoundDrawablePadding = dpToPx(18f, resources.displayMetrics).toInt()
        }
    }

    /**
     * Updates the dialog "Default" button based on the set blur intensity.
     *
     * @param currentBlurIntensity The current blur intensity value.
     */
    private fun updateDefaultButtonState(currentBlurIntensity: Int) {
        if (mDefaultButton != null) {
            mDefaultButton!!.isEnabled = currentBlurIntensity != DEFAULT_BLUR_INTENSITY
        }
    }

    /**
     * Set the blur intensity.
     */
    private fun setBlurIntensityValue(blurIntensityValue: Int) {
        val result = Bundle()
        result.putInt(RESULT_BLUR_INTENSITY_VALUE, blurIntensityValue)

        parentFragmentManager.setFragmentResult(REQUEST_KEY, result)
    }
}
