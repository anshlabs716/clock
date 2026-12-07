// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.dialogfragment

import android.app.Dialog
import android.content.SharedPreferences
import android.graphics.Typeface
import android.os.Bundle
import android.os.Vibrator
import android.widget.Button
import android.widget.RadioButton
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.content.res.AppCompatResources
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import com.anshlabs.clock.DeskClockApplication.Companion.getDefaultSharedPreferences
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_VIBRATION_PATTERN
import com.anshlabs.clock.R
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.data.Timer
import com.anshlabs.clock.databinding.VibrationPatternDialogBinding
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils

/**
 * DialogFragment to set a new vibration pattern for alarms.
 */
class VibrationPatternDialogFragment : DialogFragment() {

    companion object {
        /**
         * The tag that identifies instances of [VibrationPatternDialogFragment] in the fragment manager.
         */
        private const val TAG = "vibration_pattern_dialog"

        private const val ARG_PREF_KEY = "arg_pref_key"
        const val REQUEST_KEY = "vibration_request_key"
        private const val ARG_TIMER_ID = "arg_timer_id"
        const val RESULT_PATTERN_KEY = "result_pattern_key"
        const val RESULT_PREF_KEY = "result_pref_key"
        private const val VIBRATION_PATTERN = "vibration_pattern"

        /**
         * Creates a new instance of [VibrationPatternDialogFragment] for use
         * in the settings screen, allowing the user to choose a vibration pattern.
         *
         * @param key              The shared preference key used to identify the setting.
         * @param vibrationPattern The currently selected vibration pattern key,
         * which will be preselected in the dialog.
         * @return A configured instance of [VibrationPatternDialogFragment].
         */
        @JvmStatic
        fun newInstance(key: String, vibrationPattern: String): VibrationPatternDialogFragment {
            val args = Bundle()
            args.putString(ARG_PREF_KEY, key)
            args.putString(VIBRATION_PATTERN, vibrationPattern)

            val frag = VibrationPatternDialogFragment()
            frag.arguments = args
            return frag
        }

        /**
         * Creates a new instance of [VibrationPatternDialogFragment] for use
         * in the alarm editing panel, where the vibration pattern is configured for a specific alarm.
         *
         * @param vibrationPattern The vibration pattern.
         */
        @JvmStatic
        fun newInstance(vibrationPattern: String): VibrationPatternDialogFragment {
            val args = Bundle()

            args.putString(VIBRATION_PATTERN, vibrationPattern)

            val fragment = VibrationPatternDialogFragment()
            fragment.arguments = args
            return fragment
        }

        /**
         * Creates a new instance of [VibrationPatternDialogFragment] for use
         * in the timer editing panel, where the vibration pattern is configured for a specific timer.
         *
         * @param timerId          The [Timer] id whose vibration pattern will be edited.
         * @param vibrationPattern The vibration pattern.
         */
        @JvmStatic
        fun newInstance(timerId: Int, vibrationPattern: String): VibrationPatternDialogFragment {
            val args = Bundle()

            args.putInt(ARG_TIMER_ID, timerId)
            args.putString(VIBRATION_PATTERN, vibrationPattern)

            val fragment = VibrationPatternDialogFragment()
            fragment.arguments = args
            return fragment
        }

        /**
         * Displays [VibrationPatternDialogFragment].
         */
        @JvmStatic
        fun show(manager: FragmentManager, fragment: VibrationPatternDialogFragment) {
            Utils.showDialogFragment(manager, fragment, TAG)
        }
    }

    private var mPrefKey: String? = null
    private var mSelectedPatternKey: String? = null
    private var mVibrator: Vibrator? = null

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(VIBRATION_PATTERN, mSelectedPatternKey)
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val prefs: SharedPreferences = getDefaultSharedPreferences(requireContext())
        val typeface = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs))

        val args = requireArguments()

        mPrefKey = args.getString(ARG_PREF_KEY, null)

        mVibrator = requireContext().applicationContext.getSystemService(Vibrator::class.java)

        mSelectedPatternKey = args.getString(VIBRATION_PATTERN, DEFAULT_VIBRATION_PATTERN)
        if (savedInstanceState != null) {
            mSelectedPatternKey = savedInstanceState.getString(VIBRATION_PATTERN, mSelectedPatternKey)
        }

        val binding = VibrationPatternDialogBinding.inflate(layoutInflater)

        val buttons = arrayOf(
            binding.vibrationPatternDefaultButton, binding.vibrationPatternSoftButton, binding.vibrationPatternStrongButton,
            binding.vibrationPatternHeartbeatButton, binding.vibrationPatternEscalatingButton, binding.vibrationPatternTickTockButton
        )

        val values = resources.getStringArray(R.array.vibration_pattern_values)

        for (i in buttons.indices) {
            buttons[i].tag = values[i]
            buttons[i].typeface = typeface

            if (values[i] == mSelectedPatternKey) {
                buttons[i].isChecked = true
            }
        }

        binding.vibrationRadioGroup.setOnCheckedChangeListener { group, checkedId ->
            val rb = group.findViewById<RadioButton>(checkedId)
            if (rb != null) {
                mSelectedPatternKey = rb.tag as String?
                mVibrator!!.cancel()
                ThemeUtils.cancelRadioButtonDrawableAnimations(group)
            }
        }

        return CustomDialog.create(
            requireContext(),
            null,
            if (mPrefKey != null) null else AppCompatResources.getDrawable(requireContext(), R.drawable.ic_earthquake),
            getString(R.string.vibration_pattern_title),
            null,
            binding.root,
            getString(android.R.string.ok),
            { d, w ->
                mVibrator!!.cancel()
                savePattern(mSelectedPatternKey!!)
            },
            getString(android.R.string.cancel),
            { d, w -> mVibrator!!.cancel() },
            getString(R.string.preview_title),
            null,
            object : CustomDialog.OnDialogReady {
                override fun onReady(dialog: AlertDialog) {
                    val neutralButton = dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
                    neutralButton.setOnClickListener { v ->
                        if (mSelectedPatternKey != null) {
                            mVibrator!!.cancel()

                            val pattern = Utils.getVibrationPatternForKey(mSelectedPatternKey!!)

                            Utils.executeVibrations(mVibrator!!, pattern, 0)
                        }
                    }
                }
            },
            CustomDialog.SoftInputMode.NONE
        )
    }

    override fun onStop() {
        super.onStop()

        mVibrator!!.cancel()
    }

    override fun onDestroyView() {
        mVibrator = null

        super.onDestroyView()
    }

    /**
     * Saves the selected vibration pattern by posting a fragment result.
     *
     * @param patternKey The key representing the selected vibration pattern.
     */
    private fun savePattern(patternKey: String) {
        val result = Bundle()
        result.putString(RESULT_PATTERN_KEY, patternKey)

        if (mPrefKey != null) {
            result.putString(RESULT_PREF_KEY, mPrefKey)
        }

        parentFragmentManager.setFragmentResult(REQUEST_KEY, result)
    }
}
