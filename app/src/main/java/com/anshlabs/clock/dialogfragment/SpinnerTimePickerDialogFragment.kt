// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.dialogfragment

import android.app.Dialog
import android.os.Bundle
import android.text.InputType
import android.text.format.DateFormat
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.NumberPicker
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import com.anshlabs.clock.R
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.databinding.AlarmSpinnerTimePickerBinding
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale

/**
 * Custom component to display a time selection dialog using spinners.
 * This custom implementation allows the user to pick the hour and minute
 * (and AM/PM indicator for 12-hour mode) through spinners.
 *
 *
 * The main differences from the default Android TimePicker are:
 *
 *  * The hours do not automatically change when the minutes change from 59 to 0 or from 0 to 59,
 * allowing for more precise control over the time selection;
 *  * Time can be set with the enter key on the keyboard.
 *
 */
class SpinnerTimePickerDialogFragment : DialogFragment() {

    companion object {
        /**
         * The tag that identifies instances of [SpinnerTimePickerDialogFragment] in the fragment manager.
         */
        private const val TAG = "alarm_time_picker_dialog"
        private const val ARG_HOURS = "arg_hours"
        private const val ARG_MINUTES = "arg_minutes"
        private const val ARG_AM_PM = "arg_am_pm"
        const val REQUEST_KEY = "spinner_time_picker_request_key"
        const val BUNDLE_KEY_HOURS = "spinner_time_picker_hours"
        const val BUNDLE_KEY_MINUTES = "spinner_time_picker_minutes"

        /**
         * Creates a new instance of [SpinnerTimePickerDialogFragment] for use
         * in the alarm view, where the time is configured for a specific alarm.
         *
         * @param hours   The alarm hours.
         * @param minutes The alarm minutes.
         */
        @JvmStatic
        fun newInstance(hours: Int, minutes: Int): SpinnerTimePickerDialogFragment {
            val args = Bundle()
            args.putInt(ARG_HOURS, hours)
            args.putInt(ARG_MINUTES, minutes)

            val frag = SpinnerTimePickerDialogFragment()
            frag.arguments = args
            return frag
        }

        /**
         * Displays [SpinnerTimePickerDialogFragment].
         */
        @JvmStatic
        fun show(manager: FragmentManager, fragment: SpinnerTimePickerDialogFragment) {
            Utils.showDialogFragment(manager, fragment, TAG)
        }
    }

    private var mBinding: AlarmSpinnerTimePickerBinding? = null

    private var mLocale: Locale? = null

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        // As long as the dialog exists, save its state.
        outState.putInt(ARG_HOURS, mBinding!!.hourPicker.value)

        outState.putInt(ARG_MINUTES, mBinding!!.minutePicker.value)

        if (!is24HourFormat()) {
            outState.putInt(ARG_AM_PM, mBinding!!.amPmPicker.value)
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val args = requireArguments()
        var hourValue = args.getInt(ARG_HOURS, 0)
        var minuteValue = args.getInt(ARG_MINUTES, 0)
        var amPmValue = if (hourValue >= 12) Calendar.PM else Calendar.AM

        if (savedInstanceState != null) {
            hourValue = savedInstanceState.getInt(ARG_HOURS, hourValue)
            minuteValue = savedInstanceState.getInt(ARG_MINUTES, minuteValue)
            if (!is24HourFormat()) {
                amPmValue = savedInstanceState.getInt(ARG_AM_PM, amPmValue)
            }
        }

        mLocale = Utils.getLocaleFromContext(requireContext())

        mBinding = AlarmSpinnerTimePickerBinding.inflate(layoutInflater)

        setupNumberPickers(hourValue, minuteValue, amPmValue)

        setupEditTextInput(mBinding!!.hourPicker, InputType.TYPE_CLASS_NUMBER, EditorInfo.IME_ACTION_NEXT)
        val imeActionForMinute = if (is24HourFormat()) EditorInfo.IME_ACTION_DONE else EditorInfo.IME_ACTION_NEXT
        setupEditTextInput(mBinding!!.minutePicker, InputType.TYPE_CLASS_NUMBER, imeActionForMinute)
        setupEditTextInput(mBinding!!.amPmPicker, InputType.TYPE_CLASS_TEXT, EditorInfo.IME_ACTION_DONE)

        return CustomDialog.create(
            requireContext(),
            R.style.SpinnerDialogTheme,
            null,
            getString(R.string.time_picker_dialog_title),
            null,
            mBinding!!.root,
            getString(android.R.string.ok),
            { d, w ->
                mBinding!!.hourPicker.clearFocus()
                mBinding!!.minutePicker.clearFocus()
                if (!is24HourFormat()) {
                    mBinding!!.amPmPicker.clearFocus()
                }

                var selectedHour = mBinding!!.hourPicker.value
                val selectedMinute = mBinding!!.minutePicker.value
                val amPm = mBinding!!.amPmPicker.value

                if (!is24HourFormat()) {
                    if (amPm == Calendar.PM && selectedHour < 12) {
                        selectedHour += 12
                    }

                    if (amPm == Calendar.AM && selectedHour == 12) {
                        selectedHour = 0
                    }
                }

                setAlarm(selectedHour, selectedMinute)
            },
            getString(android.R.string.cancel),
            null,
            null,
            null,
            null,
            CustomDialog.SoftInputMode.SHOW_KEYBOARD
        )
    }

    override fun onDestroyView() {
        mBinding = null

        super.onDestroyView()
    }

    private fun setAlarm(hours: Int, minutes: Int) {
        val result = Bundle()
        result.putInt(BUNDLE_KEY_HOURS, hours)
        result.putInt(BUNDLE_KEY_MINUTES, minutes)
        parentFragmentManager.setFragmentResult(REQUEST_KEY, result)
    }

    /**
     * Configure the NumberPickers for the hour, minutes, and optionally the AM/PM format.
     *
     *
     * This method initializes the value ranges, display formats, default values, and specific behaviors
     * depending on the time format (24h or 12h).
     *
     * It also manages the layout of the AM/PM picker and the navigation behavior between fields,
     * as well as the logic to prevent the hour from changing when the minutes change from 59 to 0 or vice versa.
     *
     * Finally, it sets a listener on the NumberPicker to trigger haptic feedback when the value changes.
     */
    private fun setupNumberPickers(hour: Int, minute: Int, amPmValue: Int) {
        // Hours setup
        if (is24HourFormat()) {
            mBinding!!.hourPicker.minValue = 0
            mBinding!!.hourPicker.maxValue = 23
            mBinding!!.hourPicker.setFormatter { value -> String.format(mLocale, "%02d", value) }
            mBinding!!.hourPicker.value = hour
        } else {
            mBinding!!.hourPicker.minValue = 1
            mBinding!!.hourPicker.maxValue = 12
            mBinding!!.hourPicker.value = if (hour % 12 == 0) 12 else hour % 12
        }

        // Minutes setup
        mBinding!!.minutePicker.minValue = 0
        mBinding!!.minutePicker.maxValue = 59
        mBinding!!.minutePicker.setFormatter { value -> String.format(mLocale, "%02d", value) }
        mBinding!!.minutePicker.value = minute

        // AM/PM setup
        if (!is24HourFormat()) {
            // Dynamic positioning of AM/PM
            mBinding!!.timePickerLayout.removeView(mBinding!!.amPmPicker)
            if (isAmPmAtStart()) {
                mBinding!!.timePickerLayout.addView(mBinding!!.amPmPicker, 0)
            } else {
                mBinding!!.timePickerLayout.addView(mBinding!!.amPmPicker)
            }

            mBinding!!.amPmPicker.minValue = Calendar.AM
            mBinding!!.amPmPicker.maxValue = Calendar.PM
            mBinding!!.amPmPicker.displayedValues = getAmPmStrings()
            mBinding!!.amPmPicker.value = amPmValue
            mBinding!!.amPmPicker.visibility = View.VISIBLE
        } else {
            mBinding!!.amPmPicker.visibility = View.GONE
        }

        // Hours listener
        mBinding!!.hourPicker.setOnValueChangedListener { picker, oldVal, newVal ->
            picker.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            if (!is24HourFormat()) {
                // Passage 11→12 ou 12→11 → bascule AM/PM
                if ((oldVal == 11 && newVal == 12) || (oldVal == 12 && newVal == 11)) {
                    val currentAmPm = mBinding!!.amPmPicker.value
                    mBinding!!.amPmPicker.value = if (currentAmPm == Calendar.AM) Calendar.PM else Calendar.AM
                }
            }
        }

        val lastHour = intArrayOf(hour)

        // Minutes listener
        mBinding!!.minutePicker.setOnValueChangedListener { picker, oldVal, newVal ->
            picker.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)

            // Prevent hours from changing when the minutes change from 59 to 0 or from 0 to 59
            if ((oldVal == 59 && newVal == 0) || (oldVal == 0 && newVal == 59)) {
                mBinding!!.hourPicker.value = lastHour[0]
            } else {
                lastHour[0] = mBinding!!.hourPicker.value
            }
        }

        // AM/PM listener
        if (!is24HourFormat()) {
            mBinding!!.amPmPicker.setOnValueChangedListener { picker, oldVal, newVal ->
                picker.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
        }

        // Divider setup
        mBinding!!.dividerText.text = getTimeSeparator(is24HourFormat())

        // Set up the correct focus navigation order
        mBinding!!.hourPicker.nextFocusForwardId = R.id.minute_picker
        if (!is24HourFormat()) {
            mBinding!!.minutePicker.nextFocusForwardId = R.id.amPm_picker
            mBinding!!.amPmPicker.nextFocusForwardId = View.NO_ID
        } else {
            mBinding!!.minutePicker.nextFocusForwardId = View.NO_ID
        }

        mBinding!!.dividerText.nextFocusForwardId = View.NO_ID
    }

    /**
     * This method checks the locale configuration of the device and returns an array containing the
     * AM and PM strings in the appropriate format. The method also ensures that narrow representations
     * (if available) are used when applicable. If no narrow forms are available, the standard AM/PM strings
     * are returned.
     */
    private fun getAmPmStrings(): Array<String> {
        val dfs = DateFormatSymbols.getInstance(mLocale)
        val amPm = dfs.amPmStrings

        val result = arrayOf(amPm[0], amPm[1])
        result[0] = if (amPm[0].length > 4) amPm[0].substring(0, 1) else amPm[0]
        result[1] = if (amPm[1].length > 4) amPm[1].substring(0, 1) else amPm[1]
        return result
    }

    /**
     * This method checks the best date-time pattern for the current locale using the
     * "hm" skeleton (hour and minute). If the pattern starts with "a" (representing AM/PM),
     * it indicates that the AM/PM marker should be placed at the start (before the time),
     * otherwise, it will be placed after the time.
     *
     * @return `true` if the AM/PM indicator should appear before the time.
     * `false` if it should appear after.
     */
    private fun isAmPmAtStart(): Boolean {
        val pattern = DateFormat.getBestDateTimePattern(mLocale, "hm")
        return pattern.startsWith("a")
    }

    /**
     * This method checks the appropriate date-time pattern for the current locale and returns
     * the character or string used to separate the hours and minutes. It ensures that the separator
     * matches the format used in the system's locale and time format preferences (24-hour or 12-hour).
     */
    private fun getTimeSeparator(is24Hour: Boolean): String {
        val skeleton = if (is24Hour) "Hm" else "hm"
        val pattern = DateFormat.getBestDateTimePattern(mLocale, skeleton)

        var hourIndex = pattern.lastIndexOf('H')
        if (hourIndex == -1) {
            hourIndex = pattern.lastIndexOf('h')
        }

        return if (hourIndex == -1) {
            ":" // Fallback
        } else {
            val minuteIndex = pattern.indexOf('m', hourIndex + 1)
            if (minuteIndex == -1) {
                pattern[hourIndex + 1].toString()
            } else {
                pattern.substring(hourIndex + 1, minuteIndex)
            }
        }
    }

    /**
     * This method is used to customize the keyboard input handling in a NumberPicker of type EditText for a time picker.
     * It configures the keyboard and validation behavior when the user changes the hour, minute, or AM/PM.
     */
    private fun setupEditTextInput(numberPicker: NumberPicker, inputType: Int, imeOptions: Int) {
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
                editText.inputType = inputType
                editText.imeOptions = imeOptions
                editText.setOnEditorActionListener { v, actionId, event ->
                    if (actionId == EditorInfo.IME_ACTION_DONE) {
                        numberPicker.clearFocus()

                        var selectedHour = mBinding!!.hourPicker.value
                        val selectedMinute = mBinding!!.minutePicker.value

                        if (!is24HourFormat() && numberPicker === mBinding!!.amPmPicker) {
                            val amPm = mBinding!!.amPmPicker.value

                            if (amPm == Calendar.PM && selectedHour < 12) {
                                selectedHour += 12
                            } else if (amPm == Calendar.AM && selectedHour == 12) {
                                selectedHour = 0
                            }
                        }

                        setAlarm(selectedHour, selectedMinute)
                        dismiss()

                        return@setOnEditorActionListener true
                    }

                    return@setOnEditorActionListener false
                }
            }
        }
    }

    private fun is24HourFormat(): Boolean {
        return DataModel.getDataModel().is24HourFormat()
    }
}
