/*
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.anshlabs.clock.dialogfragment

import android.app.Dialog
import android.content.Context
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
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
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_TIMER_TIME_BUTTON_VALUE
import com.anshlabs.clock.R
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.data.Timer
import com.anshlabs.clock.databinding.TimerDialogEditTimerButtonBinding
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.google.android.material.color.MaterialColors

/**
 * DialogFragment to edit timer time buttons.
 */
class TimerButtonDialogFragment : DialogFragment() {

    companion object {
        /**
         * The tag that identifies instances of [TimerButtonDialogFragment] in the fragment manager.
         */
        private const val TAG = "time_button_dialog"

        private const val ARG_EDIT_MINUTES = "arg_edit_minutes"
        private const val ARG_EDIT_SECONDS = "arg_edit_seconds"
        private const val ARG_TIMER_ID = "arg_timer_id"
        private const val ARG_PREF_KEY = "arg_pref_key"
        const val RESULT_PREF_KEY = "result_pref_key"
        const val REQUEST_KEY = "time_button_request_key"
        const val TIME_BUTTON_VALUE = "time_button_value"
        const val REQUEST_ADD_TIME_DURATION = "request_add_time_duration"
        const val REQUEST_REMOVE_TIME_DURATION = "request_remove_time_duration"
        private const val ARG_IS_REMOVE_TYPE = "arg_is_remove_type"

        /**
         * Creates a new instance of [TimerButtonDialogFragment] to be used in the settings screen
         * for configuring the default time added or subtracted by the timer buttons.
         *
         * @param key           The shared preference key used to persist the selected duration.
         * @param totalDuration The default duration in seconds to pre-fill the dialog with.
         * This value is split into minutes and seconds internally.
         */
        @JvmStatic
        fun newInstance(key: String, totalDuration: Int, isRemoveType: Boolean): TimerButtonDialogFragment {
            val args = Bundle()

            val minutesButtonTime = totalDuration / 60
            val secondsButtonTime = totalDuration % 60

            args.putString(ARG_PREF_KEY, key)
            args.putInt(ARG_EDIT_MINUTES, minutesButtonTime)
            args.putInt(ARG_EDIT_SECONDS, secondsButtonTime)
            args.putBoolean(ARG_IS_REMOVE_TYPE, isRemoveType)

            val frag = TimerButtonDialogFragment()
            frag.arguments = args
            return frag
        }

        /**
         * Creates a new instance of [TimerButtonDialogFragment] to be used directly from an existing timer instance,
         * typically when modifying the button time from within the timer UI.
         *
         * @param timerId the [Timer] id whose current button time will be edited.
         */
        @JvmStatic
        fun newInstance(timerId: Int, totalDuration: Int, isRemoveType: Boolean): TimerButtonDialogFragment {
            val args = Bundle()

            val minutesButtonTime = totalDuration / 60
            val secondsButtonTime = totalDuration % 60

            args.putInt(ARG_TIMER_ID, timerId)
            args.putInt(ARG_EDIT_MINUTES, minutesButtonTime)
            args.putInt(ARG_EDIT_SECONDS, secondsButtonTime)
            args.putBoolean(ARG_IS_REMOVE_TYPE, isRemoveType)

            val frag = TimerButtonDialogFragment()
            frag.arguments = args
            return frag
        }

        /**
         * Displays [TimerButtonDialogFragment].
         */
        @JvmStatic
        fun show(manager: FragmentManager, fragment: TimerButtonDialogFragment) {
            Utils.showDialogFragment(manager, fragment, TAG)
        }
    }

    private var mBinding: TimerDialogEditTimerButtonBinding? = null

    private var mPrefKey: String? = null

    private var mOkButton: Button? = null
    private var mDefaultButton: Button? = null
    private var mTimerId = 0
    private var mIsRemoveType = false
    private val mTextWatcher: TextWatcher = TextChangeListener()
    private var mInput: InputMethodManager? = null

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // As long as this dialog exists, save its state.
        outState.putString(ARG_EDIT_MINUTES, mBinding!!.editMinutes.text!!.toString())
        outState.putString(ARG_EDIT_SECONDS, mBinding!!.editSeconds.text!!.toString())
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val prefs: SharedPreferences = getDefaultSharedPreferences(requireContext())
        val typeFace = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs))

        val args: Bundle = if (arguments == null) Bundle.EMPTY else arguments!!
        mTimerId = args.getInt(ARG_TIMER_ID, -1)

        mPrefKey = args.getString(ARG_PREF_KEY, null)
        mIsRemoveType = args.getBoolean(ARG_IS_REMOVE_TYPE, false)
        var editMinutes = args.getInt(ARG_EDIT_MINUTES, 0)
        var editSeconds = args.getInt(ARG_EDIT_SECONDS, 0)

        if (savedInstanceState != null) {
            editMinutes = savedInstanceState.getInt(ARG_EDIT_MINUTES, editMinutes)
            editSeconds = savedInstanceState.getInt(ARG_EDIT_SECONDS, editSeconds)
        }

        mInput = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager

        mBinding = TimerDialogEditTimerButtonBinding.inflate(layoutInflater)

        mBinding!!.dialogInputLayoutMinutes.typeface = typeFace
        mBinding!!.dialogInputLayoutMinutes.helperText = getString(R.string.timer_button_time_minutes_warning_box_text)
        val minutesHelper = mBinding!!.dialogInputLayoutMinutes
            .findViewById<TextView>(com.google.android.material.R.id.textinput_helper_text)
        minutesHelper.typeface = typeFace

        mBinding!!.dialogInputLayoutSeconds.typeface = typeFace
        mBinding!!.dialogInputLayoutSeconds.helperText = getString(R.string.timer_button_time_seconds_warning_box_text)
        val secondsHelper = mBinding!!.dialogInputLayoutSeconds
            .findViewById<TextView>(com.google.android.material.R.id.textinput_helper_text)
        secondsHelper.typeface = typeFace

        mBinding!!.editMinutes.setText(editMinutes.toString())
        mBinding!!.editMinutes.typeface = typeFace
        if (editMinutes == 60) {
            mBinding!!.editMinutes.imeOptions = EditorInfo.IME_ACTION_DONE
            mBinding!!.editMinutes.setOnEditorActionListener(ImeDoneListener())
            mBinding!!.dialogInputLayoutSeconds.isEnabled = false
        } else {
            mBinding!!.editMinutes.imeOptions = EditorInfo.IME_ACTION_NEXT
            mBinding!!.dialogInputLayoutSeconds.isEnabled = true
        }
        mBinding!!.editMinutes.inputType = InputType.TYPE_CLASS_NUMBER
        mBinding!!.editMinutes.selectAll()
        mBinding!!.editMinutes.requestFocus()
        mBinding!!.editMinutes.addTextChangedListener(mTextWatcher)
        mBinding!!.editMinutes.setOnFocusChangeListener { v, hasFocus ->
            if (hasFocus) {
                mBinding!!.editMinutes.selectAll()
            }
        }

        mBinding!!.editSeconds.setText(editSeconds.toString())
        mBinding!!.editSeconds.typeface = typeFace
        mBinding!!.editSeconds.selectAll()
        mBinding!!.editSeconds.inputType = InputType.TYPE_CLASS_NUMBER
        mBinding!!.editSeconds.setOnEditorActionListener(ImeDoneListener())
        mBinding!!.editSeconds.addTextChangedListener(mTextWatcher)
        mBinding!!.editSeconds.setOnFocusChangeListener { v, hasFocus ->
            if (hasFocus) {
                mBinding!!.editSeconds.selectAll()
            }
        }

        ThemeUtils.disableAutofill(mBinding!!.editMinutes, mBinding!!.editSeconds)

        mBinding!!.buttonTimeNote.setTypeface(typeFace, Typeface.ITALIC)

        val inputMinutesText = mBinding!!.editMinutes.text!!.toString()
        val inputSecondsText = mBinding!!.editSeconds.text!!.toString()

        val icon = AppCompatResources.getDrawable(
            requireContext(),
            if (mIsRemoveType) R.drawable.ic_less_time else R.drawable.ic_more_time
        )

        val titleResId: Int
        if (mPrefKey != null) {
            titleResId = if (mIsRemoveType)
                R.string.timer_button_remove_time_box_title
            else
                R.string.timer_button_time_box_title
        } else {
            titleResId = if (mIsRemoveType)
                R.string.remove_time_button_title
            else
                R.string.add_time_button_title
        }

        return CustomDialog.create(
            requireContext(),
            null,
            icon,
            getString(titleResId),
            null,
            mBinding!!.root,
            getString(android.R.string.ok),
            { d, w -> setDurationInSeconds() },
            getString(android.R.string.cancel),
            null,
            getString(R.string.label_default),
            { d, w -> applyDurationInSeconds(DEFAULT_TIMER_TIME_BUTTON_VALUE) },
            object : CustomDialog.OnDialogReady {
                override fun onReady(dialog: AlertDialog) {
                    mOkButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    mDefaultButton = dialog.getButton(AlertDialog.BUTTON_NEUTRAL)

                    mOkButton!!.isEnabled = !isInvalidInput(inputMinutesText, inputSecondsText)
                    mDefaultButton!!.isEnabled = isNotDefaultDuration(inputMinutesText, inputSecondsText)
                }
            },
            CustomDialog.SoftInputMode.SHOW_KEYBOARD
        )
    }

    override fun onResume() {
        super.onResume()

        mBinding!!.editMinutes.requestFocus()
        mBinding!!.editMinutes.postDelayed({
            if (dialog != null) {
                Utils.showKeyboard(dialog!!.window, mBinding!!.editMinutes)
            }
        }, Utils.UI_SETTLE_SHORT_DELAY_MS)
    }

    override fun onDestroyView() {
        // Stop callbacks from the IME since there is no view to process them.
        mBinding!!.editMinutes.setOnEditorActionListener(null)
        mBinding!!.editMinutes.removeTextChangedListener(mTextWatcher)
        mBinding!!.editMinutes.setOnFocusChangeListener(null)

        mBinding!!.editSeconds.setOnEditorActionListener(null)
        mBinding!!.editSeconds.removeTextChangedListener(mTextWatcher)
        mBinding!!.editSeconds.setOnFocusChangeListener(null)

        mInput = null

        mBinding = null

        mOkButton = null
        mDefaultButton = null

        super.onDestroyView()
    }

    /**
     * Sets the duration in seconds into the timer "Add time" or "Remove time" button.
     */
    private fun setDurationInSeconds() {
        val minutesText = mBinding!!.editMinutes.text!!.toString()
        val secondsText = mBinding!!.editSeconds.text!!.toString()

        var minutes = 0
        var seconds = 0

        if (minutesText.isNotEmpty()) {
            minutes = minutesText.toInt()
        }

        if (secondsText.isNotEmpty()) {
            seconds = secondsText.toInt()
        }

        val totalSeconds = minutes * 60 + seconds

        applyDurationInSeconds(totalSeconds)
    }

    /**
     * Apply the duration in seconds.
     */
    private fun applyDurationInSeconds(totalSeconds: Int) {
        val result = Bundle()

        result.putInt(TIME_BUTTON_VALUE, totalSeconds)

        if (mTimerId >= 0) {
            parentFragmentManager.setFragmentResult(
                if (mIsRemoveType) REQUEST_REMOVE_TIME_DURATION else REQUEST_ADD_TIME_DURATION, result)
        } else {
            result.putString(RESULT_PREF_KEY, requireArguments().getString(ARG_PREF_KEY))
            parentFragmentManager.setFragmentResult(REQUEST_KEY, result)
        }
    }

    /**
     * @return `true` if:
     *  * minutes are less than 0 or greater than 60
     *  * seconds are less than 0 or greater than 59
     *
     * `false` otherwise.
     */
    private fun isInvalidInput(minutesText: String, secondsText: String): Boolean {
        var minutes = 0
        var seconds = 0

        if (minutesText.isNotEmpty()) {
            minutes = minutesText.toInt()
        }

        if (secondsText.isNotEmpty()) {
            seconds = secondsText.toInt()
        }

        return minutes < 0 || minutes > 60 || seconds < 0 || seconds > 59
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

        val minutesText = mBinding!!.editMinutes.text!!.toString()
        val secondsText = mBinding!!.editSeconds.text!!.toString()
        val minutesInvalid = (minutesText.isNotEmpty() && minutesText.toInt() < 0)
            || (minutesText.isNotEmpty() && minutesText.toInt() > 60)
        val secondsInvalid = (secondsText.isNotEmpty() && secondsText.toInt() < 0)
            || (secondsText.isNotEmpty() && secondsText.toInt() > 59)
        val invalidColor = ContextCompat.getColor(requireContext(), R.color.md_theme_error)

        mBinding!!.dialogInputLayoutMinutes.setBoxStrokeColor(invalidColor)
        mBinding!!.dialogInputLayoutMinutes.setHintTextColor(ColorStateList.valueOf(invalidColor))
        mBinding!!.dialogInputLayoutMinutes.isEnabled = !secondsInvalid

        mBinding!!.dialogInputLayoutSeconds.setBoxStrokeColor(invalidColor)
        mBinding!!.dialogInputLayoutSeconds.setHintTextColor(ColorStateList.valueOf(invalidColor))
        mBinding!!.dialogInputLayoutSeconds.isEnabled = !minutesInvalid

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
                titleText.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, null, null)
                titleText.text = getString(
                    if (mIsRemoveType)
                        R.string.timer_button_remove_time_box_title
                    else
                        R.string.timer_button_time_box_title
                )
            } else {
                titleText.setCompoundDrawablesRelativeWithIntrinsicBounds(AppCompatResources.getDrawable(
                    requireContext(), if (mIsRemoveType) R.drawable.ic_less_time else R.drawable.ic_more_time), null, null, null)
                titleText.text = getString(if (mIsRemoveType) R.string.remove_time_button_title else R.string.add_time_button_title)
            }
        }

        val validColor = MaterialColors.getColor(requireContext(), androidx.appcompat.R.attr.colorPrimary, Color.BLACK)

        mBinding!!.dialogInputLayoutMinutes.setBoxStrokeColor(validColor)
        mBinding!!.dialogInputLayoutMinutes.setHintTextColor(ColorStateList.valueOf(validColor))
        mBinding!!.dialogInputLayoutMinutes.isEnabled = true

        mBinding!!.dialogInputLayoutSeconds.setBoxStrokeColor(validColor)
        mBinding!!.dialogInputLayoutSeconds.setHintTextColor(ColorStateList.valueOf(validColor))
        mBinding!!.dialogInputLayoutSeconds.isEnabled = true

        if (mOkButton != null) {
            mOkButton!!.isEnabled = true
        }

        if (mDefaultButton != null) {
            val minutesText = mBinding!!.editMinutes.text?.toString() ?: ""
            val secondsText = mBinding!!.editSeconds.text?.toString() ?: ""
            mDefaultButton!!.isEnabled = isNotDefaultDuration(minutesText, secondsText)
        }
    }

    /**
     * @return `true` if the duration in the timer add button is not the default value;
     * `false` otherwise.
     */
    private fun isNotDefaultDuration(minutesText: String, secondsText: String): Boolean {
        val minutes = if (minutesText.isEmpty()) 0 else minutesText.toInt()
        val seconds = if (secondsText.isEmpty()) 0 else secondsText.toInt()

        val totalSeconds = minutes * 60 + seconds

        return totalSeconds != DEFAULT_TIMER_TIME_BUTTON_VALUE
    }

    /**
     * Alters the UI to indicate when input is valid or invalid.
     * Note: In the minutes field, if the minutes are equal to 60, the entry can be validated with
     * the enter key, otherwise the enter key will switch to the seconds field.
     */
    private inner class TextChangeListener : TextWatcher {

        override fun onTextChanged(charSequence: CharSequence?, start: Int, before: Int, count: Int) {
            val minutesText = mBinding!!.editMinutes.text?.toString() ?: ""
            val secondsText = mBinding!!.editSeconds.text?.toString() ?: ""

            if (isInvalidInput(minutesText, secondsText)) {
                updateDialogForInvalidInput()
                return
            }

            updateDialogForValidInput()

            var minutes = 0

            if (minutesText.isNotEmpty()) {
                minutes = minutesText.toInt()
            }

            if (minutes == 60) {
                mBinding!!.editMinutes.imeOptions = EditorInfo.IME_ACTION_DONE
                mBinding!!.editMinutes.setOnEditorActionListener(ImeDoneListener())
                mBinding!!.dialogInputLayoutSeconds.isEnabled = false

                if ("0" != secondsText) {
                    mBinding!!.editSeconds.setText("0")
                }
            } else {
                mBinding!!.editMinutes.imeOptions = EditorInfo.IME_ACTION_NEXT
                mBinding!!.dialogInputLayoutSeconds.isEnabled = true
            }

            mBinding!!.editMinutes.inputType = InputType.TYPE_CLASS_NUMBER
            mInput!!.restartInput(mBinding!!.editMinutes)
        }

        override fun beforeTextChanged(charSequence: CharSequence?, start: Int, count: Int, after: Int) {
        }

        override fun afterTextChanged(editable: Editable?) {
        }
    }

    /**
     * Handles completing the "Add time" or "Remove time" button edit from the IME keyboard.
     */
    private inner class ImeDoneListener : TextView.OnEditorActionListener {

        override fun onEditorAction(v: TextView, actionId: Int, event: KeyEvent?): Boolean {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                val inputMinutesText = mBinding!!.editMinutes.text!!.toString()
                val inputSecondsText = mBinding!!.editSeconds.text!!.toString()
                if (isInvalidInput(inputMinutesText, inputSecondsText)) {
                    updateDialogForInvalidInput()
                } else {
                    setDurationInSeconds()
                    dismiss()
                }
                return true
            }

            return false
        }
    }
}
