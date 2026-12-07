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
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_ALARM_NOTIFICATION_REMINDER
import com.anshlabs.clock.R
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.AlarmNotificationReminderDialogBinding
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.google.android.material.color.MaterialColors

/**
 * DialogFragment to set a new notification reminder time for alarms.
 */
class AlarmNotificationReminderDialogFragment : DialogFragment() {

    companion object {
        /**
         * The tag that identifies instances of [AlarmNotificationReminderDialogFragment] in the fragment manager.
         */
        private const val TAG = "alarm_notification_reminder_dialog"

        private const val ALARM_NOTIFICATION_REMINDER_TIME = "alarm_notification_reminder_time_"
        private const val ARG_PREF_KEY = ALARM_NOTIFICATION_REMINDER_TIME + "arg_pref_key"
        private const val ARG_EDIT_HOURS = ALARM_NOTIFICATION_REMINDER_TIME + "arg_edit_alarm_hours"
        private const val ARG_EDIT_MINUTES = ALARM_NOTIFICATION_REMINDER_TIME + "arg_edit_alarm_minutes"
        const val RESULT_PREF_KEY = ALARM_NOTIFICATION_REMINDER_TIME + "result_pref_key"
        const val REQUEST_KEY = ALARM_NOTIFICATION_REMINDER_TIME + "request_key"
        const val ALARM_NOTIFICATION_REMINDER_VALUE = ALARM_NOTIFICATION_REMINDER_TIME + "value"

        /**
         * Creates a new instance of [AlarmNotificationReminderDialogFragment] for use in the settings screen
         *
         * @param key                      The shared preference key used to identify the setting.
         * @param notificationReminderTime The notification reminder time in minutes.
         */
        @JvmStatic
        fun newInstance(key: String, notificationReminderTime: Int): AlarmNotificationReminderDialogFragment {

            val args = Bundle()

            val hours = notificationReminderTime / 60
            val minutes = notificationReminderTime % 60

            args.putString(ARG_PREF_KEY, key)
            args.putInt(ARG_EDIT_HOURS, hours)
            args.putInt(ARG_EDIT_MINUTES, minutes)

            val frag = AlarmNotificationReminderDialogFragment()
            frag.arguments = args
            return frag
        }

        /**
         * Displays [AlarmNotificationReminderDialogFragment].
         */
        @JvmStatic
        fun show(manager: FragmentManager, fragment: AlarmNotificationReminderDialogFragment) {
            Utils.showDialogFragment(manager, fragment, TAG)
        }
    }

    private var mBinding: AlarmNotificationReminderDialogBinding? = null
    private var mOkButton: Button? = null
    private var mDefaultButton: Button? = null
    private var mTypeFace: Typeface? = null
    private val mTextWatcher: TextWatcher = TextChangeListener()
    private var mInput: InputMethodManager? = null

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // As long as this dialog exists, save its state.
        val hoursStr = mBinding!!.editHours.text?.toString() ?: ""
        val minutesStr = mBinding!!.editMinutes.text?.toString() ?: ""

        val hours = if (hoursStr.isEmpty()) 0 else hoursStr.toInt()
        val minutes = if (minutesStr.isEmpty()) 0 else minutesStr.toInt()

        outState.putInt(ARG_EDIT_HOURS, hours)
        outState.putInt(ARG_EDIT_MINUTES, minutes)
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val prefs: SharedPreferences = getDefaultSharedPreferences(requireContext())
        mTypeFace = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs))

        val args = requireArguments()

        var editHours = args.getInt(ARG_EDIT_HOURS, 0)
        var editMinutes = args.getInt(ARG_EDIT_MINUTES, 0)

        if (savedInstanceState != null) {
            editHours = savedInstanceState.getInt(ARG_EDIT_HOURS, editHours)
            editMinutes = savedInstanceState.getInt(ARG_EDIT_MINUTES, editMinutes)
        }

        mInput = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager

        mBinding = AlarmNotificationReminderDialogBinding.inflate(layoutInflater)

        mBinding!!.editHours.typeface = mTypeFace
        mBinding!!.editHours.setText(editHours.toString())

        updateInputSate()

        mBinding!!.editHours.selectAll()
        mBinding!!.editHours.requestFocus()
        mBinding!!.editHours.addTextChangedListener(mTextWatcher)
        mBinding!!.editHours.setOnFocusChangeListener { v, hasFocus ->
            if (hasFocus) {
                mBinding!!.editHours.selectAll()
            }
        }

        mBinding!!.editMinutes.typeface = mTypeFace
        mBinding!!.editMinutes.setText(editMinutes.toString())
        mBinding!!.editMinutes.selectAll()
        mBinding!!.editMinutes.inputType = InputType.TYPE_CLASS_NUMBER
        mBinding!!.editMinutes.setOnEditorActionListener(ImeDoneListener())
        mBinding!!.editMinutes.addTextChangedListener(mTextWatcher)
        mBinding!!.editMinutes.setOnFocusChangeListener { v, hasFocus ->
            if (hasFocus) {
                mBinding!!.editMinutes.selectAll()
            }
        }

        ThemeUtils.disableAutofill(mBinding!!.editHours, mBinding!!.editMinutes)

        return CustomDialog.create(
            requireContext(),
            null,
            null,
            getString(R.string.alarm_notification_reminder_title),
            null,
            mBinding!!.root,
            getString(android.R.string.ok),
            { d, w -> setAlarmNotificationReminderTime() },
            getString(android.R.string.cancel),
            null,
            getString(R.string.label_default),
            { d, w -> applyAlarmNotificationReminderTimeInMinutes(DEFAULT_ALARM_NOTIFICATION_REMINDER) },
            object : CustomDialog.OnDialogReady {
                override fun onReady(dialog: AlertDialog) {
                    mOkButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    mDefaultButton = dialog.getButton(AlertDialog.BUTTON_NEUTRAL)

                    val inputHoursText = mBinding!!.editHours.text?.toString() ?: ""
                    val inputMinutesText = mBinding!!.editMinutes.text?.toString() ?: ""

                    mOkButton!!.isEnabled = !isInvalidInput(inputHoursText, inputMinutesText)
                    mDefaultButton!!.isEnabled = isNotDefaultNotificationReminderTime(inputHoursText, inputMinutesText)
                }
            },
            CustomDialog.SoftInputMode.SHOW_KEYBOARD
        )
    }

    override fun onResume() {
        super.onResume()

        mBinding!!.editHours.requestFocus()
        mBinding!!.editHours.postDelayed({
            if (dialog != null) {
                Utils.showKeyboard(dialog!!.window, mBinding!!.editHours)
            }
        }, Utils.UI_SETTLE_SHORT_DELAY_MS)
    }

    override fun onDestroyView() {
        // Stop callbacks from the IME since there is no view to process them.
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
     * Updates the enabled state and helper text of the input fields.
     */
    private fun updateInputSate() {
        mBinding!!.textInputLayoutHours.typeface = mTypeFace
        mBinding!!.textInputLayoutMinutes.typeface = mTypeFace

        mBinding!!.textInputLayoutHours.helperText = getString(R.string.alarm_hours_warning_box_text)
        mBinding!!.textInputLayoutMinutes.helperText = getString(R.string.alarm_minutes_warning_box_text)

        val hoursHelper = mBinding!!.textInputLayoutHours
            .findViewById<TextView>(com.google.android.material.R.id.textinput_helper_text)
        hoursHelper.typeface = mTypeFace

        val minutesHelper = mBinding!!.textInputLayoutMinutes
            .findViewById<TextView>(com.google.android.material.R.id.textinput_helper_text)
        minutesHelper.typeface = mTypeFace

        val hoursText = mBinding!!.editHours.text?.toString() ?: ""

        if ("24" == hoursText) {
            mBinding!!.editHours.imeOptions = EditorInfo.IME_ACTION_DONE
            mBinding!!.editHours.setOnEditorActionListener(ImeDoneListener())
            mBinding!!.textInputLayoutMinutes.isEnabled = false
        } else {
            mBinding!!.editHours.imeOptions = EditorInfo.IME_ACTION_NEXT
            mBinding!!.textInputLayoutMinutes.isEnabled = true
        }

        mBinding!!.editHours.inputType = InputType.TYPE_CLASS_NUMBER
    }

    /**
     * Set the alarm notification reminder time in minutes.
     */
    private fun setAlarmNotificationReminderTime() {
        var hours = 0
        var minutes = 0
        var notificationReminderTimeInMinutes: Int

        val hoursText = mBinding!!.editHours.text?.toString() ?: ""
        val minutesText = mBinding!!.editMinutes.text?.toString() ?: ""

        if (hoursText.isNotEmpty()) {
            hours = hoursText.toInt()
        }

        if (minutesText.isNotEmpty()) {
            minutes = minutesText.toInt()
        }

        notificationReminderTimeInMinutes = hours * 60 + minutes

        if (notificationReminderTimeInMinutes == 0) {
            notificationReminderTimeInMinutes = 1
        }

        applyAlarmNotificationReminderTimeInMinutes(notificationReminderTimeInMinutes)
    }

    /**
     * Apply the notification reminder time in minutes.
     */
    private fun applyAlarmNotificationReminderTimeInMinutes(notificationReminderTimeInMinutes: Int) {
        val result = Bundle()
        result.putInt(ALARM_NOTIFICATION_REMINDER_VALUE, notificationReminderTimeInMinutes)
        result.putString(RESULT_PREF_KEY, requireArguments().getString(ARG_PREF_KEY))
        parentFragmentManager.setFragmentResult(REQUEST_KEY, result)
    }

    /**
     * @return `true` if:
     *  * hours are less than 0 or greater than 24
     *  * minutes are less than 0 or greater than 59
     *
     * `false` otherwise.
     */
    private fun isInvalidInput(hoursText: String, minutesText: String): Boolean {
        var hours = 0
        var minutes = 0

        if (hoursText.isNotEmpty()) {
            hours = hoursText.toInt()
        }

        if (minutesText.isNotEmpty()) {
            minutes = minutesText.toInt()
        }

        return hours < 0 || hours > 24 || minutes < 0 || minutes > 59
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

        val hoursText = mBinding!!.editHours.text!!.toString()
        val minutesText = mBinding!!.editMinutes.text!!.toString()
        val hoursInvalid = (hoursText.isNotEmpty() && hoursText.toInt() < 0)
            || (hoursText.isNotEmpty() && hoursText.toInt() > 24)
        val minutesInvalid = (minutesText.isNotEmpty() && minutesText.toInt() < 0)
            || (minutesText.isNotEmpty() && minutesText.toInt() > 59)
        val invalidColor = ContextCompat.getColor(requireContext(), R.color.md_theme_error)

        mBinding!!.textInputLayoutHours.setBoxStrokeColor(invalidColor)
        mBinding!!.textInputLayoutHours.setHintTextColor(ColorStateList.valueOf(invalidColor))
        mBinding!!.textInputLayoutHours.isEnabled = !minutesInvalid

        mBinding!!.textInputLayoutMinutes.setBoxStrokeColor(invalidColor)
        mBinding!!.textInputLayoutMinutes.setHintTextColor(ColorStateList.valueOf(invalidColor))
        mBinding!!.textInputLayoutMinutes.isEnabled = !hoursInvalid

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
            titleText.setCompoundDrawables(null, null, null, null)
            titleText.text = getString(R.string.alarm_notification_reminder_title)
        }

        val validColor = MaterialColors.getColor(requireContext(), androidx.appcompat.R.attr.colorPrimary, Color.BLACK)

        mBinding!!.textInputLayoutHours.setBoxStrokeColor(validColor)
        mBinding!!.textInputLayoutHours.setHintTextColor(ColorStateList.valueOf(validColor))

        mBinding!!.textInputLayoutMinutes.setBoxStrokeColor(validColor)
        mBinding!!.textInputLayoutMinutes.setHintTextColor(ColorStateList.valueOf(validColor))

        if (mOkButton != null) {
            mOkButton!!.isEnabled = true
        }

        if (mDefaultButton != null) {
            val hoursText = mBinding!!.editHours.text?.toString() ?: ""
            val minutesText = mBinding!!.editMinutes.text?.toString() ?: ""
            mDefaultButton!!.isEnabled = isNotDefaultNotificationReminderTime(hoursText, minutesText)
        }
    }

    /**
     * @return `true` if the alarm notification reminder time is not the default value; `false` otherwise.
     */
    private fun isNotDefaultNotificationReminderTime(hoursText: String, minutesText: String): Boolean {
        val hours = if (hoursText.isEmpty()) 0 else hoursText.toInt()
        val minutes = if (minutesText.isEmpty()) 0 else minutesText.toInt()

        val notificationReminderTime = hours * 60 + minutes

        return notificationReminderTime != DEFAULT_ALARM_NOTIFICATION_REMINDER
    }

    /**
     * Alters the UI to indicate when input is valid or invalid.
     *
     *
     * Note: In the hours field, if the hours are equal to 24, the entry can be validated with
     * the enter key, otherwise the enter key will switch to the seconds field.
     */
    private inner class TextChangeListener : TextWatcher {

        override fun onTextChanged(charSequence: CharSequence?, start: Int, before: Int, count: Int) {
            val hoursText = mBinding!!.editHours.text?.toString() ?: ""
            val minutesText = mBinding!!.editMinutes.text?.toString() ?: ""

            if (isInvalidInput(hoursText, minutesText)) {
                updateDialogForInvalidInput()
                return
            }

            updateDialogForValidInput()

            var hours = 0

            if (hoursText.isNotEmpty()) {
                hours = hoursText.toInt()
            }

            if (hours == 24) {
                mBinding!!.editHours.imeOptions = EditorInfo.IME_ACTION_DONE
                mBinding!!.editHours.setOnEditorActionListener(ImeDoneListener())
                mBinding!!.textInputLayoutMinutes.isEnabled = false

                if ("0" != minutesText) {
                    mBinding!!.editMinutes.setText("0")
                }
            } else {
                mBinding!!.editHours.imeOptions = EditorInfo.IME_ACTION_NEXT
                mBinding!!.textInputLayoutMinutes.isEnabled = true
            }

            mBinding!!.editHours.inputType = InputType.TYPE_CLASS_NUMBER
            mInput!!.restartInput(mBinding!!.editHours)
        }

        override fun beforeTextChanged(charSequence: CharSequence?, start: Int, count: Int, after: Int) {
        }

        override fun afterTextChanged(editable: Editable?) {
        }
    }

    /**
     * Handles completing the new alarm notification reminder time from the IME keyboard.
     */
    private inner class ImeDoneListener : TextView.OnEditorActionListener {

        override fun onEditorAction(v: TextView, actionId: Int, event: KeyEvent?): Boolean {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                val inputHoursText = mBinding!!.editHours.text!!.toString()
                val inputMinutesText = mBinding!!.editMinutes.text!!.toString()
                if (isInvalidInput(inputHoursText, inputMinutesText)) {
                    updateDialogForInvalidInput()
                } else {
                    setAlarmNotificationReminderTime()
                    dismiss()
                }
                return true
            }

            return false
        }
    }
}
