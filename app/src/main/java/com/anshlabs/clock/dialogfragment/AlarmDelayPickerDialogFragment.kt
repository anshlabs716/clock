// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.dialogfragment

import android.app.Dialog
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.NumberPicker
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import com.anshlabs.clock.DeskClockApplication.Companion.getDefaultSharedPreferences
import com.anshlabs.clock.R
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.AlarmSpinnerDelayPickerBinding
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils

/**
 * Custom component to display a delay selection dialog using spinners.
 * This custom implementation allows the user to pick the hour and minute through spinners.
 *
 *
 * Note:
 *
 *  * The hours do not automatically change when the minutes change from 59 to 0 or from 0 to 59,
 * allowing for more precise control over the time selection;
 *  * Time can be set with the enter key on the keyboard.
 *
 */
class AlarmDelayPickerDialogFragment : DialogFragment() {

    companion object {
        /**
         * The tag that identifies instances of [AlarmDelayPickerDialogFragment] in the fragment manager.
         */
        const val TAG = "alarm_delay_dialog"
        private const val ARG_EDIT_HOURS = "arg_edit_hours"
        private const val ARG_EDIT_MINUTES = "arg_edit_minutes"
        const val REQUEST_KEY = "alarm_delay_result"
        const val BUNDLE_KEY_HOURS = "alarm_delay_dialog_hours"
        const val BUNDLE_KEY_MINUTES = "alarm_delay_dialog_minutes"

        /**
         * Creates a new instance of [AlarmDelayPickerDialogFragment] for use
         * in the alarm view, where the volume value is configured for a specific alarm.
         *
         * @param hours   The alarm hours.
         * @param minutes The alarm minutes.
         */
        @JvmStatic
        fun newInstance(hours: Int, minutes: Int): AlarmDelayPickerDialogFragment {
            val args = Bundle()
            args.putInt(ARG_EDIT_HOURS, hours)
            args.putInt(ARG_EDIT_MINUTES, minutes)

            val frag = AlarmDelayPickerDialogFragment()
            frag.arguments = args
            return frag
        }

        /**
         * Displays [AlarmDelayPickerDialogFragment].
         */
        @JvmStatic
        fun show(manager: FragmentManager, fragment: AlarmDelayPickerDialogFragment) {
            Utils.showDialogFragment(manager, fragment, TAG)
        }
    }

    private var mBinding: AlarmSpinnerDelayPickerBinding? = null
    private var mOkButton: Button? = null

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // As long as the dialog exists, save its state.
        outState.putInt(ARG_EDIT_HOURS, mBinding!!.hourPicker.value)
        outState.putInt(ARG_EDIT_MINUTES, mBinding!!.minutePicker.value)
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val prefs: SharedPreferences = getDefaultSharedPreferences(requireContext())
        val typeface = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs))

        val args = requireArguments()
        var hourValue = args.getInt(ARG_EDIT_HOURS, 0)
        var minuteValue = args.getInt(ARG_EDIT_MINUTES, 0)

        if (savedInstanceState != null) {
            hourValue = savedInstanceState.getInt(ARG_EDIT_HOURS, hourValue)
            minuteValue = savedInstanceState.getInt(ARG_EDIT_MINUTES, minuteValue)
        }

        mBinding = AlarmSpinnerDelayPickerBinding.inflate(layoutInflater)

        mBinding!!.hourTitle.typeface = typeface
        mBinding!!.minuteTitle.typeface = typeface

        // Hours and minutes setup
        mBinding!!.hourPicker.isHapticFeedbackEnabled = true
        mBinding!!.hourPicker.minValue = 0
        mBinding!!.hourPicker.maxValue = 24
        mBinding!!.hourPicker.nextFocusForwardId = R.id.minute_picker

        mBinding!!.minutePicker.minValue = 0
        mBinding!!.minutePicker.maxValue = 59
        mBinding!!.minutePicker.setFormatter { value ->
            String.format(Utils.getLocaleFromContext(requireContext()), "%02d", value)
        }
        mBinding!!.minutePicker.nextFocusForwardId = View.NO_ID

        // Set default values at start
        mBinding!!.hourPicker.value = hourValue
        mBinding!!.minutePicker.value = minuteValue

        setupEditTextInput(mBinding!!.hourPicker)
        setupEditTextInput(mBinding!!.minutePicker)

        return CustomDialog.create(
            requireContext(),
            R.style.SpinnerDialogTheme,
            null,
            getString(R.string.delay_picker_dialog_title),
            null,
            mBinding!!.root,
            getString(android.R.string.ok),
            { d, w ->
                mBinding!!.hourPicker.clearFocus()
                mBinding!!.minutePicker.clearFocus()
                setAlarmDelay()
            },
            getString(android.R.string.cancel),
            null,
            null,
            null,
            object : CustomDialog.OnDialogReady {
                override fun onReady(dialog: AlertDialog) {
                    mOkButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE)

                    mBinding!!.hourPicker.setOnValueChangedListener { picker, oldVal, newVal ->
                        picker.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        updateUiState()
                    }
                    mBinding!!.minutePicker.setOnValueChangedListener { picker, oldVal, newVal ->
                        picker.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        updateUiState()
                    }

                    // Initial state
                    updateUiState()
                }
            },
            CustomDialog.SoftInputMode.SHOW_KEYBOARD
        )
    }

    override fun onDestroyView() {
        mBinding = null
        mOkButton = null

        super.onDestroyView()
    }

    /**
     * Sets a new alarm based on the values selected in the hour and minute pickers.
     *
     * If the selected hour is 24, minutes are forced to 0.
     * The normalized data is then sent via a FragmentResult to the calling fragment
     * for it to take effect.
     */
    private fun setAlarmDelay() {
        var hours = mBinding!!.hourPicker.value
        var minutes = mBinding!!.minutePicker.value

        if (hours == 24) {
            minutes = 0
        }

        val result = Bundle()
        result.putInt(BUNDLE_KEY_HOURS, hours)
        result.putInt(BUNDLE_KEY_MINUTES, minutes)
        parentFragmentManager.setFragmentResult(REQUEST_KEY, result)
    }

    /**
     * Updates the dialog's user interface state based on the current values
     * selected in the NumberPickers:
     *
     *
     *  * Disables the minute picker and resets its value to zero if the selected hour equals 24.
     *  * Enables or disables the OK button depending on whether the input is considered valid
     * (at least one of the hour or minute values must be non-zero).
     *
     */
    private fun updateUiState() {
        val minutesEnabled = mBinding!!.hourPicker.value != 24

        updateMinutePickerEnabledState(minutesEnabled)

        if (mOkButton != null) {
            mOkButton!!.isEnabled = isAlarmDelayValid()
        }
    }

    /**
     * @return `true` if either the hour or minute picker value is greater than zero.
     * `false` otherwise.
     */
    private fun isAlarmDelayValid(): Boolean {
        return !(mBinding!!.hourPicker.value == 0 && mBinding!!.minutePicker.value == 0)
    }

    /**
     * Enables or disables the minute picker and updates its visual appearance accordingly.
     *
     *
     * If disabling, the minute picker is visually dimmed (by changing text color or alpha)
     * to indicate it is inactive. When enabled, it restores the default enabled appearance.
     */
    private fun updateMinutePickerEnabledState(enabled: Boolean) {
        mBinding!!.minutePicker.isEnabled = enabled

        if (SdkUtils.isAtLeastAndroid10()) {
            mBinding!!.minutePicker.setTextColor(if (enabled)
                mBinding!!.hourPicker.textColor
            else
                ContextCompat.getColor(requireContext(), R.color.colorDisabled))
        } else {
            mBinding!!.minutePicker.alpha = if (enabled) 1f else 0.5f
        }
    }

    /**
     * This method is used to customize the keyboard input handling in a NumberPicker of
     * type EditText for a time picker.
     * It configures the keyboard and validation behavior when the user changes the hour or minute.
     */
    private fun setupEditTextInput(numberPicker: NumberPicker) {
        val count = numberPicker.childCount

        for (i in 0 until count) {
            val child = numberPicker.getChildAt(i)
            if (child is EditText) {
                val editText = child
                ThemeUtils.disableAutofill(editText)
                editText.isFocusable = true
                editText.isFocusableInTouchMode = true
                editText.isClickable = true
                editText.isLongClickable = true
                editText.inputType = InputType.TYPE_CLASS_NUMBER
                if (numberPicker === mBinding!!.hourPicker) {
                    editText.imeOptions = EditorInfo.IME_ACTION_NEXT
                } else if (numberPicker === mBinding!!.minutePicker) {
                    editText.imeOptions = EditorInfo.IME_ACTION_DONE
                }
                editText.addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
                    }

                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                        var hour = mBinding!!.hourPicker.value
                        var minute = mBinding!!.minutePicker.value

                        if (numberPicker === mBinding!!.hourPicker) {
                            if (TextUtils.isEmpty(s)) {
                                hour = 0
                            } else {
                                hour = s.toString().toInt()
                            }

                            editText.imeOptions = if (hour == 24)
                                EditorInfo.IME_ACTION_DONE
                            else
                                EditorInfo.IME_ACTION_NEXT

                            val inputMethodManager =
                                requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                            editText.inputType = InputType.TYPE_CLASS_NUMBER
                            inputMethodManager.restartInput(editText)
                        } else if (numberPicker === mBinding!!.minutePicker) {
                            if (TextUtils.isEmpty(s)) {
                                minute = 0
                            } else {
                                minute = s.toString().toInt()
                            }
                        }

                        updateMinutePickerEnabledState(hour != 24)

                        if (mOkButton != null) {
                            mOkButton!!.isEnabled = !(hour == 0 && minute == 0)
                        }
                    }

                    override fun afterTextChanged(s: Editable?) {
                    }
                })

                editText.setOnEditorActionListener { v, actionId, event ->
                    if (actionId == EditorInfo.IME_ACTION_DONE) {
                        numberPicker.clearFocus()

                        if (isAlarmDelayValid()) {
                            setAlarmDelay()
                        }

                        dismiss()

                        return@setOnEditorActionListener true
                    }

                    return@setOnEditorActionListener false
                }
            }
        }
    }
}
