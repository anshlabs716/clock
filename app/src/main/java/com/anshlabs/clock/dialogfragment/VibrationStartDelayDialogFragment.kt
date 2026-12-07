// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.dialogfragment

import android.app.Dialog
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import com.anshlabs.clock.DeskClockApplication.Companion.getDefaultSharedPreferences
import androidx.core.util.TypedValueCompat.dpToPx
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_VIBRATION_START_DELAY
import com.anshlabs.clock.R
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.VibrationStartDelayDialogBinding
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.google.android.material.color.MaterialColors

/**
 * DialogFragment to set a new vibration start delay.
 */
class VibrationStartDelayDialogFragment : DialogFragment() {

    companion object {
        /**
         * The tag that identifies instances of [VibrationStartDelayDialogFragment] in the fragment manager.
         */
        private const val TAG = "vibration_start_delay_dialog"

        private const val VIBRATION_START_DELAY = "vibration_start_delay_"
        private const val ARG_PREF_KEY = VIBRATION_START_DELAY + "arg_pref_key"
        private const val ARG_EDIT_MINUTES = VIBRATION_START_DELAY + "arg_edit_minutes"
        private const val ARG_VIBRATION_DELAY_NONE = "arg_vibration_delay_none"
        const val RESULT_PREF_KEY = VIBRATION_START_DELAY + "result_pref_key"
        const val REQUEST_KEY = VIBRATION_START_DELAY + "request_key"
        const val VIBRATION_DELAY_VALUE = VIBRATION_START_DELAY + "value"

        /**
         * Creates a new instance of [VibrationStartDelayDialogFragment] for use
         * in the settings screen, where the crescendo duration is configured independently
         * of a specific alarm.
         *
         * @param key          The shared preference key used to identify the setting.
         * @param totalSeconds The crescendo duration in seconds.
         */
        @JvmStatic
        fun newInstance(key: String, totalSeconds: Int, isNone: Boolean): VibrationStartDelayDialogFragment {
            val args = Bundle()

            val minutes = totalSeconds / 60

            args.putString(ARG_PREF_KEY, key)
            args.putInt(ARG_EDIT_MINUTES, minutes)
            args.putBoolean(ARG_VIBRATION_DELAY_NONE, isNone)

            val frag = VibrationStartDelayDialogFragment()
            frag.arguments = args
            return frag
        }

        /**
         * Displays [VibrationStartDelayDialogFragment].
         */
        @JvmStatic
        fun show(manager: FragmentManager, fragment: VibrationStartDelayDialogFragment) {
            Utils.showDialogFragment(manager, fragment, TAG)
        }
    }

    private var mBinding: VibrationStartDelayDialogBinding? = null

    private var mOkButton: Button? = null
    private var mDefaultButton: Button? = null
    private var mTypeFace: Typeface? = null
    private val mTextWatcher: TextWatcher = TextChangeListener()
    private var isUpdatingCheckboxes = false

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // As long as this dialog exists, save its state.
        val minutesStr = mBinding!!.editMinutes.text?.toString() ?: ""
        val minutes = if (minutesStr.isEmpty()) 0 else minutesStr.toInt()

        outState.putInt(ARG_EDIT_MINUTES, minutes)
        outState.putBoolean(ARG_VIBRATION_DELAY_NONE, mBinding!!.vibrationStartDelayNoneCheckbox.isChecked)
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val prefs: SharedPreferences = getDefaultSharedPreferences(requireContext())
        mTypeFace = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs))

        val args = requireArguments()
        var editMinutes = args.getInt(ARG_EDIT_MINUTES, 0)
        var isNone = args.getBoolean(ARG_VIBRATION_DELAY_NONE, true)
        if (savedInstanceState != null) {
            editMinutes = savedInstanceState.getInt(ARG_EDIT_MINUTES, editMinutes)
            isNone = savedInstanceState.getBoolean(ARG_VIBRATION_DELAY_NONE, isNone)
        }

        mBinding = VibrationStartDelayDialogBinding.inflate(layoutInflater)

        mBinding!!.vibrationStartDelayNoneCheckbox.typeface = mTypeFace
        mBinding!!.vibrationStartDelayNoneCheckbox.isChecked = isNone

        if (editMinutes == DEFAULT_VIBRATION_START_DELAY) {
            mBinding!!.editMinutes.setText("")
        } else {
            mBinding!!.editMinutes.setText(editMinutes.toString())
        }
        mBinding!!.editMinutes.typeface = mTypeFace

        updateInputSate()

        mBinding!!.editMinutes.selectAll()
        mBinding!!.editMinutes.requestFocus()
        mBinding!!.editMinutes.inputType = InputType.TYPE_CLASS_NUMBER
        mBinding!!.editMinutes.imeOptions = EditorInfo.IME_ACTION_DONE
        mBinding!!.editMinutes.setOnEditorActionListener(ImeDoneListener())
        mBinding!!.editMinutes.addTextChangedListener(mTextWatcher)

        ThemeUtils.disableAutofill(mBinding!!.editMinutes)

        mBinding!!.vibrationStartDelayNoneCheckbox.setOnCheckedChangeListener { buttonView, isChecked ->
            if (isUpdatingCheckboxes) {
                return@setOnCheckedChangeListener
            }

            isUpdatingCheckboxes = true

            updateInputSate()

            maybeRequestMinutesFocus()

            isUpdatingCheckboxes = false
        }

        return CustomDialog.create(
            requireContext(),
            null,
            null,
            getString(R.string.vibration_start_delay_title),
            null,
            mBinding!!.root,
            getString(android.R.string.ok),
            { d, w -> setVibrationStartDelayInSeconds() },
            getString(android.R.string.cancel),
            null,
            getString(R.string.label_default),
            { d, w -> applyVibrationStartDelayInSeconds(DEFAULT_VIBRATION_START_DELAY) },
            object : CustomDialog.OnDialogReady {
                override fun onReady(dialog: AlertDialog) {
                    mOkButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    mDefaultButton = dialog.getButton(AlertDialog.BUTTON_NEUTRAL)

                    val minutesText = mBinding!!.editMinutes.text?.toString() ?: ""

                    mOkButton!!.isEnabled = !isInvalidInput(minutesText)
                    mDefaultButton!!.isEnabled = isNotDefaultVibrationStartDelay(minutesText)
                }
            },
            if (isNone) CustomDialog.SoftInputMode.NONE else CustomDialog.SoftInputMode.SHOW_KEYBOARD
        )
    }

    override fun onResume() {
        super.onResume()

        if (!mBinding!!.vibrationStartDelayNoneCheckbox.isChecked) {
            mBinding!!.editMinutes.requestFocus()
            mBinding!!.editMinutes.postDelayed({
                if (dialog != null) {
                    Utils.showKeyboard(dialog!!.window, mBinding!!.editMinutes)
                }
            }, Utils.UI_SETTLE_SHORT_DELAY_MS)
        }
    }

    override fun onDestroyView() {
        // Stop callbacks from the IME since there is no view to process them.
        mBinding!!.editMinutes.setOnEditorActionListener(null)
        mBinding!!.editMinutes.removeTextChangedListener(mTextWatcher)

        mBinding = null

        mOkButton = null
        mDefaultButton = null

        mTypeFace = null

        super.onDestroyView()
    }

    /**
     * Updates the enabled state and helper text of the input fields based on the state
     * of the "None" checkbox.
     *
     *
     * If the checkbox is checked, the inputs are disabled and their helper texts are cleared.
     * Otherwise, the inputs are enabled and appropriate helper texts are shown.
     */
    private fun updateInputSate() {
        val disable = mBinding!!.vibrationStartDelayNoneCheckbox.isChecked

        mBinding!!.textInputLayoutMinutes.typeface = mTypeFace
        mBinding!!.textInputLayoutMinutes.isEnabled = !disable

        if (disable) {
            mBinding!!.textInputLayoutMinutes.helperText = null
            mBinding!!.editMinutes.setText("")
        } else {
            mBinding!!.textInputLayoutMinutes.helperText = getString(R.string.vibration_start_delay_warning_box_text)
            val minuteHelper = mBinding!!.textInputLayoutMinutes
                .findViewById<TextView>(com.google.android.material.R.id.textinput_helper_text)
            minuteHelper.typeface = mTypeFace
        }
    }

    /**
     * Requests focus for the minutes input field and shows the keyboard
     * if the "None" checkbox is not selected.
     *
     *
     * This method ensures that the user can immediately start typing a duration
     * when the dialog is in manual entry mode.
     */
    private fun maybeRequestMinutesFocus() {
        if (!mBinding!!.vibrationStartDelayNoneCheckbox.isChecked) {
            mBinding!!.editMinutes.requestFocus()

            if (dialog != null) {
                Utils.showKeyboard(dialog!!.window, mBinding!!.editMinutes)
            }
        }
    }

    /**
     * Set the vibration start delay in seconds for alarms.
     */
    private fun setVibrationStartDelayInSeconds() {
        var minutes = 0
        var vibrationStartDelayInSeconds: Int

        if (mBinding!!.vibrationStartDelayNoneCheckbox.isChecked) {
            vibrationStartDelayInSeconds = DEFAULT_VIBRATION_START_DELAY
        } else {
            val minutesText = mBinding!!.editMinutes.text?.toString() ?: ""

            if (minutesText.isNotEmpty()) {
                minutes = minutesText.toInt()
            }

            if (minutes == 0) {
                mBinding!!.vibrationStartDelayNoneCheckbox.isChecked = true
                vibrationStartDelayInSeconds = DEFAULT_VIBRATION_START_DELAY
            } else {
                vibrationStartDelayInSeconds = minutes * 60
            }
        }

        applyVibrationStartDelayInSeconds(vibrationStartDelayInSeconds)
    }

    /**
     * Apply the vibration start delay in seconds for alarms.
     */
    private fun applyVibrationStartDelayInSeconds(vibrationStartDelayInSeconds: Int) {
        val result = Bundle()
        result.putInt(VIBRATION_DELAY_VALUE, vibrationStartDelayInSeconds)
        result.putString(RESULT_PREF_KEY, requireArguments().getString(ARG_PREF_KEY))
        parentFragmentManager.setFragmentResult(REQUEST_KEY, result)
    }

    /**
     * @return `true` if minutes are less than 0 or greater than 10; `false` otherwise.
     */
    private fun isInvalidInput(minutesText: String): Boolean {
        var minutes = 0

        if (minutesText.isNotEmpty()) {
            minutes = minutesText.toInt()
        }

        return minutes < 0 || minutes > 10
    }

    /**
     * Update the dialog icon, title, and OK button for invalid entries.
     * The outline color of the edit box and the hint color are also changed.
     */
    private fun updateDialogForInvalidInput() {
        val alertDialog = requireDialog() as AlertDialog

        val titleText = alertDialog.findViewById<TextView>(R.id.dialog_title)
        if (titleText != null) {
            titleText.setCompoundDrawablesRelativeWithIntrinsicBounds(AppCompatResources.getDrawable(
                requireContext(), R.drawable.ic_error), null, null, null)
            titleText.compoundDrawablePadding = dpToPx(18f, resources.displayMetrics).toInt()
            titleText.text = getString(R.string.timer_time_warning_box_title)
        }

        val invalidColor = ContextCompat.getColor(requireContext(), R.color.md_theme_error)

        mBinding!!.textInputLayoutMinutes.setBoxStrokeColor(invalidColor)
        mBinding!!.textInputLayoutMinutes.setHintTextColor(ColorStateList.valueOf(invalidColor))

        if (mOkButton != null) {
            mOkButton!!.isEnabled = false
        }
    }

    /**
     * Update the dialog icon, title, and OK button for valid entries.
     * The dialog default button is enabled if the typed value is not the default value.
     * The outline color of the edit box and the hint color are also changed.
     */
    private fun updateDialogForValidInput() {
        val alertDialog = requireDialog() as AlertDialog

        val titleText = alertDialog.findViewById<TextView>(R.id.dialog_title)
        if (titleText != null) {
            titleText.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, null, null)
            titleText.text = getString(R.string.vibration_start_delay_title)
        }

        val validColor = MaterialColors.getColor(requireContext(), androidx.appcompat.R.attr.colorPrimary, Color.BLACK)

        mBinding!!.textInputLayoutMinutes.setBoxStrokeColor(validColor)
        mBinding!!.textInputLayoutMinutes.setHintTextColor(ColorStateList.valueOf(validColor))
        mBinding!!.textInputLayoutMinutes.isEnabled = !mBinding!!.vibrationStartDelayNoneCheckbox.isChecked

        if (mOkButton != null) {
            mOkButton!!.isEnabled = true
        }

        if (mDefaultButton != null) {
            val minutesText = mBinding!!.editMinutes.text?.toString() ?: ""
            mDefaultButton!!.isEnabled = isNotDefaultVibrationStartDelay(minutesText)
        }
    }

    /**
     * @return `true` if the alarm vibration start delay is not the default value;
     * `false` otherwise.
     */
    private fun isNotDefaultVibrationStartDelay(minutesText: String): Boolean {
        val minutes = if (minutesText.isEmpty()) 0 else minutesText.toInt()

        val vibrationStartDelay = minutes * 60

        return vibrationStartDelay != DEFAULT_VIBRATION_START_DELAY
    }

    /**
     * Alters the UI to indicate when input is valid or invalid.
     * Note: In the hours field, if the minutes are equal to 10, the entry can be validated with
     * the enter key, otherwise the enter key will switch to the seconds field.
     */
    private inner class TextChangeListener : TextWatcher {

        override fun onTextChanged(charSequence: CharSequence?, start: Int, before: Int, count: Int) {
            if (mBinding!!.vibrationStartDelayNoneCheckbox.isChecked) {
                updateDialogForValidInput()
                return
            }

            val minutesText = mBinding!!.editMinutes.text?.toString() ?: ""

            if (isInvalidInput(minutesText)) {
                updateDialogForInvalidInput()
                return
            }

            updateDialogForValidInput()
        }

        override fun beforeTextChanged(charSequence: CharSequence?, start: Int, count: Int, after: Int) {
        }

        override fun afterTextChanged(editable: Editable?) {
        }
    }

    /**
     * Handles completing the new vibration start delay from the IME keyboard.
     */
    private inner class ImeDoneListener : TextView.OnEditorActionListener {

        override fun onEditorAction(v: TextView, actionId: Int, event: KeyEvent?): Boolean {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                val inputMinutesText = mBinding!!.editMinutes.text!!.toString()
                if (isInvalidInput(inputMinutesText)) {
                    updateDialogForInvalidInput()
                } else {
                    setVibrationStartDelayInSeconds()
                    dismiss()
                }
                return true
            }

            return false
        }
    }
}
