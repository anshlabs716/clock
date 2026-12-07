// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.dialogfragment

import android.app.Dialog
import android.content.Context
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
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import com.anshlabs.clock.DeskClockApplication.Companion.getDefaultSharedPreferences
import androidx.core.util.TypedValueCompat.dpToPx
import com.anshlabs.clock.settings.PreferencesDefaultValues.ALARM_SNOOZE_DURATION_DISABLED
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_ALARM_SNOOZE_DURATION
import com.anshlabs.clock.R
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.AlarmSnoozeDurationDialogBinding
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.google.android.material.color.MaterialColors

/**
 * DialogFragment to set a new snooze duration for alarms.
 */
class AlarmSnoozeDurationDialogFragment : DialogFragment() {

    companion object {
        /**
         * The tag that identifies instances of [AlarmSnoozeDurationDialogFragment] in the fragment manager.
         */
        private const val TAG = "set_alarm_snooze_duration_dialog"

        private const val ALARM_SNOOZE_DURATION = "alarm_snooze_duration_"
        private const val ARG_PREF_KEY = ALARM_SNOOZE_DURATION + "arg_pref_key"
        private const val ARG_EDIT_ALARM_DAYS = ALARM_SNOOZE_DURATION + "arg_edit_alarm_days"
        private const val ARG_EDIT_ALARM_HOURS = ALARM_SNOOZE_DURATION + "arg_edit_alarm_hours"
        private const val ARG_EDIT_ALARM_MINUTES = ALARM_SNOOZE_DURATION + "arg_edit_alarm_minutes"
        private const val ARG_SNOOZE_DURATION_NONE = ALARM_SNOOZE_DURATION + "arg_crescendo_duration_none"
        const val RESULT_PREF_KEY = ALARM_SNOOZE_DURATION + "result_pref_key"
        const val REQUEST_KEY = ALARM_SNOOZE_DURATION + "request_key"
        const val ALARM_SNOOZE_DURATION_VALUE = ALARM_SNOOZE_DURATION + "value"

        /**
         * Creates a new instance of [AlarmSnoozeDurationDialogFragment] for use
         * in the settings screen, where the snooze duration is configured independently
         * of a specific alarm.
         *
         * @param key            The shared preference key used to identify the setting.
         * @param snoozeDuration The snooze duration in minutes.
         */
        @JvmStatic
        fun newInstance(key: String, snoozeDuration: Int): AlarmSnoozeDurationDialogFragment {

            val args = Bundle()

            val isNone = snoozeDuration == ALARM_SNOOZE_DURATION_DISABLED

            var days = 0
            var hours = 0
            var minutes = 0

            if (!isNone) {
                // 1 day = 24 hours * 60 minutes = 1440 minutes
                days = snoozeDuration / 1440
                hours = (snoozeDuration % 1440) / 60
                minutes = snoozeDuration % 60
            }

            args.putString(ARG_PREF_KEY, key)
            args.putInt(ARG_EDIT_ALARM_DAYS, days)
            args.putInt(ARG_EDIT_ALARM_HOURS, hours)
            args.putInt(ARG_EDIT_ALARM_MINUTES, minutes)
            args.putBoolean(ARG_SNOOZE_DURATION_NONE, isNone)

            val frag = AlarmSnoozeDurationDialogFragment()
            frag.arguments = args
            return frag
        }

        /**
         * Creates a new instance of [AlarmSnoozeDurationDialogFragment] for use
         * in the alarm editing panel, where the snooze duration is configured for a specific alarm.
         *
         * @param snoozeDuration The snooze duration in minutes.
         */
        @JvmStatic
        fun newInstance(snoozeDuration: Int): AlarmSnoozeDurationDialogFragment {
            val args = Bundle()

            val isNone = snoozeDuration == ALARM_SNOOZE_DURATION_DISABLED

            var days = 0
            var hours = 0
            var minutes = 0

            if (!isNone) {
                // 1 day = 24 hours * 60 minutes = 1440 minutes
                days = snoozeDuration / 1440
                hours = (snoozeDuration % 1440) / 60
                minutes = snoozeDuration % 60
            }

            args.putInt(ARG_EDIT_ALARM_DAYS, days)
            args.putInt(ARG_EDIT_ALARM_HOURS, hours)
            args.putInt(ARG_EDIT_ALARM_MINUTES, minutes)
            args.putBoolean(ARG_SNOOZE_DURATION_NONE, isNone)

            val fragment = AlarmSnoozeDurationDialogFragment()
            fragment.arguments = args
            return fragment
        }

        /**
         * Displays [AlarmSnoozeDurationDialogFragment].
         */
        @JvmStatic
        fun show(manager: FragmentManager, fragment: AlarmSnoozeDurationDialogFragment) {
            Utils.showDialogFragment(manager, fragment, TAG)
        }
    }

    private var mBinding: AlarmSnoozeDurationDialogBinding? = null
    private var mPrefKey: String? = null
    private var mOkButton: Button? = null
    private var mDefaultButton: Button? = null
    private var mTypeFace: Typeface? = null
    private val mTextWatcher: TextWatcher = TextChangeListener()
    private var mInput: InputMethodManager? = null
    private var isUpdatingCheckboxes = false

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // As long as this dialog exists, save its state.
        val daysStr = mBinding!!.editDays.text?.toString() ?: ""
        val hoursStr = mBinding!!.editHours.text?.toString() ?: ""
        val minutesStr = mBinding!!.editMinutes.text?.toString() ?: ""

        val days = if (daysStr.isEmpty()) 0 else daysStr.toInt()
        val hours = if (hoursStr.isEmpty()) 0 else hoursStr.toInt()
        val minutes = if (minutesStr.isEmpty()) 0 else minutesStr.toInt()

        outState.putInt(ARG_EDIT_ALARM_DAYS, days)
        outState.putInt(ARG_EDIT_ALARM_HOURS, hours)
        outState.putInt(ARG_EDIT_ALARM_MINUTES, minutes)

        outState.putBoolean(ARG_SNOOZE_DURATION_NONE, mBinding!!.snoozeDurationNoneCheckbox.isChecked)
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val prefs: SharedPreferences = getDefaultSharedPreferences(requireContext())
        mTypeFace = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs))

        val args = requireArguments()

        mPrefKey = args.getString(ARG_PREF_KEY, null)
        var editDays = args.getInt(ARG_EDIT_ALARM_DAYS, 0)
        var editHours = args.getInt(ARG_EDIT_ALARM_HOURS, 0)
        var editMinutes = args.getInt(ARG_EDIT_ALARM_MINUTES, 0)
        var isNone = args.getBoolean(ARG_SNOOZE_DURATION_NONE, false)

        if (savedInstanceState != null) {
            editDays = savedInstanceState.getInt(ARG_EDIT_ALARM_DAYS, editDays)
            editHours = savedInstanceState.getInt(ARG_EDIT_ALARM_HOURS, editHours)
            editMinutes = savedInstanceState.getInt(ARG_EDIT_ALARM_MINUTES, editMinutes)
            isNone = savedInstanceState.getBoolean(ARG_SNOOZE_DURATION_NONE, isNone)
        }

        mInput = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager

        mBinding = AlarmSnoozeDurationDialogBinding.inflate(layoutInflater)

        mBinding!!.snoozeDurationNoneCheckbox.typeface = mTypeFace
        mBinding!!.snoozeDurationNoneCheckbox.isChecked = isNone

        mBinding!!.editDays.typeface = mTypeFace
        mBinding!!.editDays.setText(editDays.toString())

        updateInputSate()

        mBinding!!.editDays.selectAll()
        mBinding!!.editDays.requestFocus()
        mBinding!!.editDays.inputType = InputType.TYPE_CLASS_NUMBER
        mBinding!!.editDays.addTextChangedListener(mTextWatcher)
        mBinding!!.editDays.setOnFocusChangeListener { v, hasFocus ->
            if (hasFocus) {
                mBinding!!.editDays.selectAll()
            }
        }

        mBinding!!.editHours.typeface = mTypeFace
        if (!isNone) {
            mBinding!!.editHours.setText(editHours.toString())
        }
        mBinding!!.editHours.imeOptions = EditorInfo.IME_ACTION_NEXT
        mBinding!!.editHours.selectAll()
        mBinding!!.editHours.inputType = InputType.TYPE_CLASS_NUMBER
        mBinding!!.editHours.addTextChangedListener(mTextWatcher)
        mBinding!!.editHours.setOnFocusChangeListener { v, hasFocus ->
            if (hasFocus) {
                mBinding!!.editHours.selectAll()
            }
        }

        mBinding!!.editMinutes.typeface = mTypeFace
        if (!isNone) {
            mBinding!!.editMinutes.setText(editMinutes.toString())
        }
        mBinding!!.editMinutes.selectAll()
        mBinding!!.editMinutes.inputType = InputType.TYPE_CLASS_NUMBER
        mBinding!!.editMinutes.setOnEditorActionListener(ImeDoneListener())
        mBinding!!.editMinutes.addTextChangedListener(mTextWatcher)
        mBinding!!.editMinutes.setOnFocusChangeListener { v, hasFocus ->
            if (hasFocus) {
                mBinding!!.editMinutes.selectAll()
            }
        }

        ThemeUtils.disableAutofill(mBinding!!.editDays, mBinding!!.editHours, mBinding!!.editMinutes)

        mBinding!!.snoozeDurationNoneCheckbox.setOnCheckedChangeListener { buttonView, isChecked ->
            if (isUpdatingCheckboxes) {
                return@setOnCheckedChangeListener
            }

            isUpdatingCheckboxes = true
            updateInputSate()
            maybeRequestDaysFocus()
            isUpdatingCheckboxes = false
        }

        return CustomDialog.create(
            requireContext(),
            null,
            if (mPrefKey != null) null else AppCompatResources.getDrawable(requireContext(), R.drawable.ic_snooze),
            getString(R.string.snooze_duration_title),
            null,
            mBinding!!.root,
            getString(android.R.string.ok),
            { d, w -> setAlarmSnoozeDurationInMinutes() },
            getString(android.R.string.cancel),
            null,
            getString(R.string.label_default),
            { d, w -> applySnoozeDurationInMinutes(DEFAULT_ALARM_SNOOZE_DURATION) },
            object : CustomDialog.OnDialogReady {
                override fun onReady(dialog: AlertDialog) {
                    mOkButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    mDefaultButton = dialog.getButton(AlertDialog.BUTTON_NEUTRAL)

                    val inputDaysText = mBinding!!.editDays.text?.toString() ?: ""
                    val inputHoursText = mBinding!!.editHours.text?.toString() ?: ""
                    val inputMinutesText = mBinding!!.editMinutes.text?.toString() ?: ""

                    mOkButton!!.isEnabled = !isInvalidInput(inputDaysText, inputHoursText, inputMinutesText)
                    mDefaultButton!!.isEnabled = isNotDefaultAlarmSnoozeDuration(inputDaysText, inputHoursText, inputMinutesText)
                }
            },
            if (isNone) CustomDialog.SoftInputMode.NONE else CustomDialog.SoftInputMode.SHOW_KEYBOARD
        )
    }

    override fun onResume() {
        super.onResume()

        if (!mBinding!!.snoozeDurationNoneCheckbox.isChecked) {
            mBinding!!.editDays.requestFocus()
            mBinding!!.editDays.postDelayed({
                if (dialog != null) {
                    Utils.showKeyboard(dialog!!.window, mBinding!!.editDays)
                }
            }, Utils.UI_SETTLE_SHORT_DELAY_MS)
        }
    }

    override fun onDestroyView() {
        // Stop callbacks from the IME since there is no view to process them.
        mBinding!!.editDays.setOnEditorActionListener(null)
        mBinding!!.editDays.removeTextChangedListener(mTextWatcher)
        mBinding!!.editDays.setOnFocusChangeListener(null)

        mBinding!!.editHours.setOnEditorActionListener(null)
        mBinding!!.editHours.removeTextChangedListener(mTextWatcher)
        mBinding!!.editHours.setOnFocusChangeListener(null)

        mBinding!!.editMinutes.setOnEditorActionListener(null)
        mBinding!!.editMinutes.removeTextChangedListener(mTextWatcher)
        mBinding!!.editMinutes.setOnFocusChangeListener(null)

        mInput = null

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
        val disable = mBinding!!.snoozeDurationNoneCheckbox.isChecked

        mBinding!!.textInputLayoutDays.typeface = mTypeFace
        mBinding!!.textInputLayoutHours.typeface = mTypeFace
        mBinding!!.textInputLayoutMinutes.typeface = mTypeFace

        mBinding!!.textInputLayoutDays.isEnabled = !disable
        mBinding!!.textInputLayoutHours.isEnabled = !disable
        mBinding!!.textInputLayoutMinutes.isEnabled = !disable

        if (disable) {
            mBinding!!.textInputLayoutDays.helperText = null
            mBinding!!.textInputLayoutHours.helperText = null
            mBinding!!.textInputLayoutMinutes.helperText = null

            mBinding!!.editDays.setText("")
            mBinding!!.editHours.setText("")
            mBinding!!.editMinutes.setText("")
        } else {
            mBinding!!.textInputLayoutDays.helperText = getString(R.string.alarm_days_warning_box_text)
            mBinding!!.textInputLayoutHours.helperText = getString(R.string.alarm_hours_snooze_warning_box_text)
            mBinding!!.textInputLayoutMinutes.helperText = getString(R.string.alarm_minutes_warning_box_text)

            val daysHelper = mBinding!!.textInputLayoutDays
                .findViewById<TextView>(com.google.android.material.R.id.textinput_helper_text)
            daysHelper.typeface = mTypeFace

            val hoursHelper = mBinding!!.textInputLayoutHours
                .findViewById<TextView>(com.google.android.material.R.id.textinput_helper_text)
            hoursHelper.typeface = mTypeFace

            val minutesHelper = mBinding!!.textInputLayoutMinutes
                .findViewById<TextView>(com.google.android.material.R.id.textinput_helper_text)
            minutesHelper.typeface = mTypeFace

            val daysText = mBinding!!.editDays.text?.toString() ?: ""

            if ("31" == daysText) {
                mBinding!!.editDays.imeOptions = EditorInfo.IME_ACTION_DONE
                mBinding!!.editDays.setOnEditorActionListener(ImeDoneListener())
                mBinding!!.textInputLayoutHours.isEnabled = false
                mBinding!!.textInputLayoutMinutes.isEnabled = false
            } else {
                mBinding!!.editDays.imeOptions = EditorInfo.IME_ACTION_NEXT
                mBinding!!.textInputLayoutHours.isEnabled = true
                mBinding!!.textInputLayoutMinutes.isEnabled = true
            }

            mBinding!!.editDays.inputType = InputType.TYPE_CLASS_NUMBER
        }
    }

    /**
     * Requests focus for the days input field and shows the keyboard if the "None" checkbox is not selected.
     *
     *
     * This method ensures that the user can immediately start typing a duration when the dialog is in manual entry mode.
     */
    private fun maybeRequestDaysFocus() {
        if (!mBinding!!.snoozeDurationNoneCheckbox.isChecked) {
            mBinding!!.editDays.requestFocus()

            if (dialog != null) {
                Utils.showKeyboard(dialog!!.window, mBinding!!.editDays)
            }
        }
    }

    /**
     * Set the alarm snooze duration in minutes.
     */
    private fun setAlarmSnoozeDurationInMinutes() {
        var days = 0
        var hours = 0
        var minutes = 0
        var snoozeDurationInMinutes: Int

        if (mBinding!!.snoozeDurationNoneCheckbox.isChecked) {
            snoozeDurationInMinutes = ALARM_SNOOZE_DURATION_DISABLED
        } else {
            val daysText = mBinding!!.editDays.text?.toString() ?: ""
            val hoursText = mBinding!!.editHours.text?.toString() ?: ""
            val minutesText = mBinding!!.editMinutes.text?.toString() ?: ""

            if (daysText.isNotEmpty()) {
                days = daysText.toInt()
            }

            if (hoursText.isNotEmpty()) {
                hours = hoursText.toInt()
            }

            if (minutesText.isNotEmpty()) {
                minutes = minutesText.toInt()
            }

            if (days == 0 && hours == 0 && minutes == 0) {
                mBinding!!.snoozeDurationNoneCheckbox.isChecked = true
                snoozeDurationInMinutes = ALARM_SNOOZE_DURATION_DISABLED
            } else {
                snoozeDurationInMinutes = days * 1440 + hours * 60 + minutes
            }
        }

        applySnoozeDurationInMinutes(snoozeDurationInMinutes)
    }

    /**
     * Apply the snooze duration in minutes.
     */
    private fun applySnoozeDurationInMinutes(snoozeDurationInMinutes: Int) {
        val result = Bundle()
        result.putInt(ALARM_SNOOZE_DURATION_VALUE, snoozeDurationInMinutes)

        if (mPrefKey != null) {
            result.putString(RESULT_PREF_KEY, requireArguments().getString(ARG_PREF_KEY))
        }

        parentFragmentManager.setFragmentResult(REQUEST_KEY, result)
    }

    /**
     * @return `true` if:
     *  * hours are less than 0 or greater than 24
     *  * minutes are less than 0 or greater than 59
     *
     * `false` otherwise.
     */
    private fun isInvalidInput(daysText: String, hoursText: String, minutesText: String): Boolean {
        var days = 0
        var hours = 0
        var minutes = 0

        if (daysText.isNotEmpty()) {
            days = daysText.toInt()
        }

        if (hoursText.isNotEmpty()) {
            hours = hoursText.toInt()
        }

        if (minutesText.isNotEmpty()) {
            minutes = minutesText.toInt()
        }

        return days < 0 || days > 31 || hours < 0 || hours > 23 || minutes < 0 || minutes > 59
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
            if (mPrefKey != null) {
                titleText.compoundDrawablePadding = dpToPx(18f, resources.displayMetrics).toInt()
            }
            titleText.text = getString(R.string.timer_time_warning_box_title)
        }

        val daysText = mBinding!!.editDays.text!!.toString()
        val hoursText = mBinding!!.editHours.text!!.toString()
        val minutesText = mBinding!!.editMinutes.text!!.toString()

        val daysInvalid = daysText.isNotEmpty() && (daysText.toInt() < 0 || daysText.toInt() > 31)
        val hoursInvalid = hoursText.isNotEmpty() && (hoursText.toInt() < 0 || hoursText.toInt() > 23)
        val minutesInvalid = minutesText.isNotEmpty() && (minutesText.toInt() < 0 || minutesText.toInt() > 59)

        val invalidColor = ContextCompat.getColor(requireContext(), R.color.md_theme_error)

        mBinding!!.textInputLayoutDays.setBoxStrokeColor(invalidColor)
        mBinding!!.textInputLayoutDays.setHintTextColor(ColorStateList.valueOf(invalidColor))
        mBinding!!.textInputLayoutDays.isEnabled = !(hoursInvalid || minutesInvalid)

        mBinding!!.textInputLayoutHours.setBoxStrokeColor(invalidColor)
        mBinding!!.textInputLayoutHours.setHintTextColor(ColorStateList.valueOf(invalidColor))
        mBinding!!.textInputLayoutHours.isEnabled = !(daysInvalid || minutesInvalid)

        mBinding!!.textInputLayoutMinutes.setBoxStrokeColor(invalidColor)
        mBinding!!.textInputLayoutMinutes.setHintTextColor(ColorStateList.valueOf(invalidColor))
        mBinding!!.textInputLayoutMinutes.isEnabled = !(daysInvalid || hoursInvalid)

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
            if (mPrefKey != null) {
                titleText.setCompoundDrawables(null, null, null, null)
            } else {
                titleText.setCompoundDrawablesRelativeWithIntrinsicBounds(AppCompatResources.getDrawable(
                    requireContext(), R.drawable.ic_snooze), null, null, null)
            }

            titleText.text = getString(R.string.snooze_duration_title)
        }

        val validColor = MaterialColors.getColor(requireContext(), androidx.appcompat.R.attr.colorPrimary, Color.BLACK)

        mBinding!!.textInputLayoutDays.setBoxStrokeColor(validColor)
        mBinding!!.textInputLayoutDays.setHintTextColor(ColorStateList.valueOf(validColor))
        mBinding!!.textInputLayoutDays.isEnabled = !mBinding!!.snoozeDurationNoneCheckbox.isChecked

        mBinding!!.textInputLayoutHours.setBoxStrokeColor(validColor)
        mBinding!!.textInputLayoutHours.setHintTextColor(ColorStateList.valueOf(validColor))
        mBinding!!.textInputLayoutHours.isEnabled = !mBinding!!.snoozeDurationNoneCheckbox.isChecked

        mBinding!!.textInputLayoutMinutes.setBoxStrokeColor(validColor)
        mBinding!!.textInputLayoutMinutes.setHintTextColor(ColorStateList.valueOf(validColor))
        mBinding!!.textInputLayoutMinutes.isEnabled = !mBinding!!.snoozeDurationNoneCheckbox.isChecked

        if (mOkButton != null) {
            mOkButton!!.isEnabled = true
        }

        if (mDefaultButton != null) {
            val daysText = mBinding!!.editDays.text?.toString() ?: ""
            val hoursText = mBinding!!.editHours.text?.toString() ?: ""
            val minutesText = mBinding!!.editMinutes.text?.toString() ?: ""

            mDefaultButton!!.isEnabled = isNotDefaultAlarmSnoozeDuration(daysText, hoursText, minutesText)
        }
    }

    /**
     * @return `true` if the alarm snooze duration is not the default value;
     * `false` otherwise.
     */
    private fun isNotDefaultAlarmSnoozeDuration(daysText: String, hoursText: String, minutesText: String): Boolean {
        val days = if (daysText.isEmpty()) 0 else daysText.toInt()
        val hours = if (hoursText.isEmpty()) 0 else hoursText.toInt()
        val minutes = if (minutesText.isEmpty()) 0 else minutesText.toInt()

        val snoozeDuration = days * 1440 + hours * 60 + minutes

        return snoozeDuration != DEFAULT_ALARM_SNOOZE_DURATION
    }

    /**
     * Alters the UI to indicate when input is valid or invalid.
     * Note: In the hours field, if the hours are equal to 24, the entry can be validated with
     * the enter key, otherwise the enter key will switch to the seconds field.
     */
    private inner class TextChangeListener : TextWatcher {

        override fun onTextChanged(charSequence: CharSequence?, start: Int, before: Int, count: Int) {
            if (mBinding!!.snoozeDurationNoneCheckbox.isChecked) {
                updateDialogForValidInput()
                return
            }

            val daysText = mBinding!!.editDays.text?.toString() ?: ""
            val hoursText = mBinding!!.editHours.text?.toString() ?: ""
            val minutesText = mBinding!!.editMinutes.text?.toString() ?: ""

            if (isInvalidInput(daysText, hoursText, minutesText)) {
                updateDialogForInvalidInput()
                return
            }

            updateDialogForValidInput()

            var days = 0

            if (daysText.isNotEmpty()) {
                days = daysText.toInt()
            }

            if (days == 31) {
                mBinding!!.editDays.imeOptions = EditorInfo.IME_ACTION_DONE
                mBinding!!.editDays.setOnEditorActionListener(ImeDoneListener())
                mBinding!!.textInputLayoutHours.isEnabled = false
                mBinding!!.textInputLayoutMinutes.isEnabled = false

                if ("0" != hoursText) {
                    mBinding!!.editHours.setText("0")
                }

                if ("0" != minutesText) {
                    mBinding!!.editMinutes.setText("0")
                }
            } else {
                mBinding!!.editDays.imeOptions = EditorInfo.IME_ACTION_NEXT
                mBinding!!.textInputLayoutHours.isEnabled = true
                mBinding!!.textInputLayoutMinutes.isEnabled = true
            }

            mBinding!!.editDays.inputType = InputType.TYPE_CLASS_NUMBER
            mInput!!.restartInput(mBinding!!.editDays)
        }

        override fun beforeTextChanged(charSequence: CharSequence?, start: Int, count: Int, after: Int) {
        }

        override fun afterTextChanged(editable: Editable?) {
        }
    }

    /**
     * Handles completing the new alarm snooze duration from the IME keyboard.
     */
    private inner class ImeDoneListener : TextView.OnEditorActionListener {

        override fun onEditorAction(v: TextView, actionId: Int, event: KeyEvent?): Boolean {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                val inputDaysText = mBinding!!.editDays.text!!.toString()
                val inputHoursText = mBinding!!.editHours.text!!.toString()
                val inputMinutesText = mBinding!!.editMinutes.text!!.toString()

                if (isInvalidInput(inputDaysText, inputHoursText, inputMinutesText)) {
                    updateDialogForInvalidInput()
                } else {
                    setAlarmSnoozeDurationInMinutes()
                    dismiss()
                }

                return true
            }

            return false
        }
    }
}
