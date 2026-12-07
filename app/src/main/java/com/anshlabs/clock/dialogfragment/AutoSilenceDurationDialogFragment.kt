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
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_AUTO_SILENCE_DURATION
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_TIMER_AUTO_SILENCE_DURATION
import com.anshlabs.clock.settings.PreferencesDefaultValues.TIMEOUT_END_OF_RINGTONE
import com.anshlabs.clock.settings.PreferencesDefaultValues.TIMEOUT_NEVER
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_AUTO_SILENCE_DURATION
import com.anshlabs.clock.R
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.data.Timer
import com.anshlabs.clock.databinding.AlarmAutoSilenceDurationDialogBinding
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.google.android.material.color.MaterialColors

/**
 * DialogFragment to set the auto silence duration for alarms.
 *
 *  * For alarms, the duration is configured in minutes.
 *  * For timers, the duration is configured in minutes and seconds, and stored as total seconds.
 *
 */
class AutoSilenceDurationDialogFragment : DialogFragment() {

    companion object {
        /**
         * The tag that identifies instances of [AutoSilenceDurationDialogFragment] in the fragment manager.
         */
        private const val TAG = "auto_silence_duration_dialog"

        private const val AUTO_SILENCE_DURATION = "auto_silence_duration_"
        private const val ARG_PREF_KEY = AUTO_SILENCE_DURATION + "arg_pref_key"
        private const val ARG_TIMER_ID = "arg_timer_id"
        private const val ARG_EDIT_AUTO_SILENCE_MINUTES = AUTO_SILENCE_DURATION + "arg_edit_auto_silence_minutes"
        private const val ARG_EDIT_AUTO_SILENCE_SECONDS = AUTO_SILENCE_DURATION + "arg_edit_auto_silence_seconds"
        private const val ARG_END_OF_RINGTONE = AUTO_SILENCE_DURATION + "arg_end_of_ringtone"
        private const val ARG_NEVER = AUTO_SILENCE_DURATION + "arg_never"
        const val RESULT_PREF_KEY = AUTO_SILENCE_DURATION + "result_pref_key"
        const val REQUEST_KEY = AUTO_SILENCE_DURATION + "request_key"
        const val AUTO_SILENCE_DURATION_VALUE = AUTO_SILENCE_DURATION + "value"

        /**
         * Creates a new instance of [AutoSilenceDurationDialogFragment] for use
         * in the settings screen, where the auto silence duration is configured independently
         * of a specific alarm or for timers.
         *
         * @param key                 The shared preference key used to identify the setting.
         * @param autoSilenceDuration The auto silence duration, in seconds for timers or in minutes for alarms.
         */
        @JvmStatic
        fun newInstance(key: String, autoSilenceDuration: Int): AutoSilenceDurationDialogFragment {
            val args = Bundle()

            val isNever = autoSilenceDuration == TIMEOUT_NEVER
            val isEndOfRingtone = autoSilenceDuration == TIMEOUT_END_OF_RINGTONE

            var minutes = 0
            var seconds = 0

            if (!isNever && !isEndOfRingtone) {
                minutes = autoSilenceDuration / 60
                seconds = autoSilenceDuration % 60
            }

            args.putString(ARG_PREF_KEY, key)
            args.putInt(ARG_EDIT_AUTO_SILENCE_MINUTES, minutes)
            args.putInt(ARG_EDIT_AUTO_SILENCE_SECONDS, seconds)
            args.putBoolean(ARG_END_OF_RINGTONE, isEndOfRingtone)
            args.putBoolean(ARG_NEVER, isNever)

            val frag = AutoSilenceDurationDialogFragment()
            frag.arguments = args
            return frag
        }

        /**
         * Creates a new instance of [AutoSilenceDurationDialogFragment] for use
         * in the timer editing panel, where the auto silence duration is configured for a specific timer.
         *
         * @param timerId the [Timer] id whose auto silence will be edited.
         * @param autoSilenceDuration The silence duration in minutes.
         */
        @JvmStatic
        fun newInstance(timerId: Int, autoSilenceDuration: Int): AutoSilenceDurationDialogFragment {
            val args = Bundle()

            val isNever = autoSilenceDuration == TIMEOUT_NEVER
            val isEndOfRingtone = autoSilenceDuration == TIMEOUT_END_OF_RINGTONE

            var minutes = 0
            var seconds = 0

            if (!isNever && !isEndOfRingtone) {
                minutes = autoSilenceDuration / 60
                seconds = autoSilenceDuration % 60
            }

            args.putInt(ARG_TIMER_ID, timerId)
            args.putInt(ARG_EDIT_AUTO_SILENCE_MINUTES, minutes)
            args.putInt(ARG_EDIT_AUTO_SILENCE_SECONDS, seconds)
            args.putBoolean(ARG_END_OF_RINGTONE, isEndOfRingtone)
            args.putBoolean(ARG_NEVER, isNever)

            val fragment = AutoSilenceDurationDialogFragment()
            fragment.arguments = args
            return fragment
        }

        /**
         * Creates a new instance of [AutoSilenceDurationDialogFragment] for use
         * in the alarm editing panel, where the auto silence duration is configured for a specific alarm.
         *
         * @param autoSilenceDuration The silence duration in minutes.
         */
        @JvmStatic
        fun newInstance(autoSilenceDuration: Int): AutoSilenceDurationDialogFragment {
            val args = Bundle()

            val isNever = autoSilenceDuration == TIMEOUT_NEVER
            val isEndOfRingtone = autoSilenceDuration == TIMEOUT_END_OF_RINGTONE

            var minutes = 0
            var seconds = 0

            if (!isNever && !isEndOfRingtone) {
                minutes = autoSilenceDuration / 60
                seconds = autoSilenceDuration % 60
            }

            args.putInt(ARG_EDIT_AUTO_SILENCE_MINUTES, minutes)
            args.putInt(ARG_EDIT_AUTO_SILENCE_SECONDS, seconds)
            args.putBoolean(ARG_END_OF_RINGTONE, isEndOfRingtone)
            args.putBoolean(ARG_NEVER, isNever)

            val fragment = AutoSilenceDurationDialogFragment()
            fragment.arguments = args
            return fragment
        }

        /**
         * Displays [AutoSilenceDurationDialogFragment].
         */
        @JvmStatic
        fun show(manager: FragmentManager, fragment: AutoSilenceDurationDialogFragment) {
            Utils.showDialogFragment(manager, fragment, TAG)
        }
    }

    private var mBinding: AlarmAutoSilenceDurationDialogBinding? = null
    private var mPrefKey: String? = null
    private var mTimerId = 0
    private var mOkButton: Button? = null
    private var mDefaultButton: Button? = null
    private var mTypeFace: Typeface? = null
    private val mTextWatcher: TextWatcher = TextChangeListener()
    private var mInput: InputMethodManager? = null
    private var isUpdatingCheckboxes = false

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // As long as this dialog exists, save its state.
        val minutesStr = mBinding!!.editMinutes.text?.toString() ?: ""
        val secondsStr = mBinding!!.editSeconds.text?.toString() ?: ""

        val minutes = if (minutesStr.isEmpty()) 0 else minutesStr.toInt()
        val seconds = if (secondsStr.isEmpty()) 0 else secondsStr.toInt()

        outState.putInt(ARG_EDIT_AUTO_SILENCE_MINUTES, minutes)
        outState.putInt(ARG_EDIT_AUTO_SILENCE_SECONDS, seconds)

        outState.putBoolean(ARG_END_OF_RINGTONE, mBinding!!.endOfRingtoneCheckbox.isChecked)
        outState.putBoolean(ARG_NEVER, mBinding!!.autoSilenceNeverCheckbox.isChecked)
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val prefs: SharedPreferences = getDefaultSharedPreferences(requireContext())
        mTypeFace = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs))

        val args = requireArguments()

        mPrefKey = args.getString(ARG_PREF_KEY, null)
        mTimerId = args.getInt(ARG_TIMER_ID, -1)
        var editMinutes = args.getInt(ARG_EDIT_AUTO_SILENCE_MINUTES, 0)
        var editSeconds = args.getInt(ARG_EDIT_AUTO_SILENCE_SECONDS, 0)
        var isEndOfRingtone = args.getBoolean(ARG_END_OF_RINGTONE, false)
        var isNever = args.getBoolean(ARG_NEVER, false)

        if (savedInstanceState != null) {
            editMinutes = savedInstanceState.getInt(ARG_EDIT_AUTO_SILENCE_MINUTES, editMinutes)
            editSeconds = savedInstanceState.getInt(ARG_EDIT_AUTO_SILENCE_SECONDS, editSeconds)
            isEndOfRingtone = savedInstanceState.getBoolean(ARG_END_OF_RINGTONE, isEndOfRingtone)
            isNever = savedInstanceState.getBoolean(ARG_NEVER, isNever)
        }

        mInput = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager

        mBinding = AlarmAutoSilenceDurationDialogBinding.inflate(layoutInflater)

        mBinding!!.endOfRingtoneCheckbox.typeface = mTypeFace
        mBinding!!.autoSilenceNeverCheckbox.typeface = mTypeFace

        mBinding!!.endOfRingtoneCheckbox.isChecked = isEndOfRingtone
        mBinding!!.autoSilenceNeverCheckbox.isChecked = isNever

        mBinding!!.editMinutes.setText(editMinutes.toString())
        mBinding!!.editMinutes.typeface = mTypeFace

        updateInputSate()

        mBinding!!.editMinutes.selectAll()
        mBinding!!.editMinutes.requestFocus()
        mBinding!!.editMinutes.setOnEditorActionListener(ImeDoneListener())
        mBinding!!.editMinutes.addTextChangedListener(mTextWatcher)
        mBinding!!.editMinutes.setOnFocusChangeListener { v, hasFocus ->
            if (hasFocus) {
                mBinding!!.editMinutes.selectAll()
            }
        }

        mBinding!!.editSeconds.typeface = mTypeFace

        if (!isNever && !isEndOfRingtone) {
            mBinding!!.editSeconds.setText(editSeconds.toString())
        }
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

        mBinding!!.endOfRingtoneCheckbox.setOnCheckedChangeListener { buttonView, isChecked ->
            if (isUpdatingCheckboxes) {
                return@setOnCheckedChangeListener
            }

            isUpdatingCheckboxes = true

            if (isChecked && mBinding!!.autoSilenceNeverCheckbox.isChecked) {
                mBinding!!.autoSilenceNeverCheckbox.isChecked = false
            }

            updateInputSate()
            maybeRequestMinutesFocus()
            isUpdatingCheckboxes = false
        }

        mBinding!!.autoSilenceNeverCheckbox.setOnCheckedChangeListener { buttonView, isChecked ->
            if (isUpdatingCheckboxes) {
                return@setOnCheckedChangeListener
            }

            isUpdatingCheckboxes = true

            if (isChecked && mBinding!!.endOfRingtoneCheckbox.isChecked) {
                mBinding!!.endOfRingtoneCheckbox.isChecked = false
            }

            updateInputSate()
            maybeRequestMinutesFocus()
            isUpdatingCheckboxes = false
        }

        return CustomDialog.create(
            requireContext(),
            null,
            if (mPrefKey != null) null else AppCompatResources.getDrawable(requireContext(), R.drawable.ic_ringtone_off),
            getString(R.string.auto_silence_title),
            null,
            mBinding!!.root,
            getString(android.R.string.ok),
            { d, w -> setAutoSilenceDurationInSeconds() },
            getString(android.R.string.cancel),
            null,
            getString(R.string.label_default),
            { d, w ->
                applyAutoSilenceDurationInSeconds(if (isForTimer())
                    DEFAULT_TIMER_AUTO_SILENCE_DURATION
                else
                    DEFAULT_AUTO_SILENCE_DURATION)
            },
            object : CustomDialog.OnDialogReady {
                override fun onReady(dialog: AlertDialog) {
                    mOkButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    mDefaultButton = dialog.getButton(AlertDialog.BUTTON_NEUTRAL)

                    val inputMinutesText = mBinding!!.editMinutes.text?.toString() ?: ""
                    val inputSecondsText = mBinding!!.editSeconds.text?.toString() ?: ""

                    mOkButton!!.isEnabled = !isInvalidInput(inputMinutesText, inputSecondsText)
                    mDefaultButton!!.isEnabled = isNotDefaultAutoSilenceDuration(inputMinutesText, inputSecondsText)
                }
            },
            if (isNever || isEndOfRingtone) CustomDialog.SoftInputMode.NONE else CustomDialog.SoftInputMode.SHOW_KEYBOARD
        )
    }

    override fun onResume() {
        super.onResume()

        if (!mBinding!!.endOfRingtoneCheckbox.isChecked && !mBinding!!.autoSilenceNeverCheckbox.isChecked) {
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
        mBinding!!.editMinutes.setOnFocusChangeListener(null)

        mBinding!!.editSeconds.setOnEditorActionListener(null)
        mBinding!!.editSeconds.removeTextChangedListener(mTextWatcher)
        mBinding!!.editSeconds.setOnFocusChangeListener(null)

        mBinding!!.endOfRingtoneCheckbox.setOnCheckedChangeListener(null)
        mBinding!!.autoSilenceNeverCheckbox.setOnCheckedChangeListener(null)

        mInput = null

        mBinding = null

        mOkButton = null
        mDefaultButton = null

        mTypeFace = null

        super.onDestroyView()
    }

    /**
     * Updates the enabled state, visibility, and helper text of the input fields
     * based on the state of the "End of Ringtone" and "Never" checkboxes.
     *
     *
     * If either checkbox is checked, the inputs are disabled and their helper texts are cleared.
     * Otherwise, the inputs are enabled and appropriate helper texts are shown.
     * Additionally, seconds input visibility is toggled depending on whether this dialog is for a timer.
     */
    private fun updateInputSate() {
        val disable = mBinding!!.endOfRingtoneCheckbox.isChecked || mBinding!!.autoSilenceNeverCheckbox.isChecked

        mBinding!!.textInputLayoutMinutes.typeface = mTypeFace
        mBinding!!.textInputLayoutSeconds.typeface = mTypeFace

        mBinding!!.textInputLayoutMinutes.isEnabled = !disable
        mBinding!!.textInputLayoutSeconds.isEnabled = !disable

        if (disable) {
            mBinding!!.textInputLayoutMinutes.helperText = null
            mBinding!!.textInputLayoutSeconds.helperText = null
            mBinding!!.editMinutes.setText("")
            mBinding!!.editSeconds.setText("")
        } else {
            mBinding!!.textInputLayoutMinutes.helperText = getString(R.string.timer_button_time_minutes_warning_box_text)
            mBinding!!.textInputLayoutSeconds.helperText = getString(R.string.timer_button_time_seconds_warning_box_text)

            val minutesHelper = mBinding!!.textInputLayoutMinutes
                .findViewById<TextView>(com.google.android.material.R.id.textinput_helper_text)
            minutesHelper.typeface = mTypeFace

            val secondsHelper = mBinding!!.textInputLayoutSeconds
                .findViewById<TextView>(com.google.android.material.R.id.textinput_helper_text)
            secondsHelper.typeface = mTypeFace

            val minutesText = mBinding!!.editMinutes.text?.toString() ?: ""

            if ("60" == minutesText) {
                mBinding!!.editMinutes.imeOptions = EditorInfo.IME_ACTION_DONE
                mBinding!!.editMinutes.setOnEditorActionListener(ImeDoneListener())
                mBinding!!.textInputLayoutSeconds.isEnabled = false
            } else {
                mBinding!!.editMinutes.imeOptions = EditorInfo.IME_ACTION_NEXT
                mBinding!!.textInputLayoutSeconds.isEnabled = true
            }

            mBinding!!.editMinutes.inputType = InputType.TYPE_CLASS_NUMBER
        }
    }

    /**
     * Requests focus for the minutes input field and shows the keyboard
     * if neither the "End of Ringtone" nor the "Never" checkboxes are selected.
     *
     *
     * This method ensures that the user can immediately start typing a duration
     * when the dialog is in manual entry mode.
     */
    private fun maybeRequestMinutesFocus() {
        if (!mBinding!!.endOfRingtoneCheckbox.isChecked && !mBinding!!.autoSilenceNeverCheckbox.isChecked) {
            mBinding!!.editMinutes.requestFocus()

            if (dialog != null) {
                Utils.showKeyboard(dialog!!.window, mBinding!!.editMinutes)
            }
        }
    }

    /**
     * Set the auto silence duration in seconds for alarms or timers.
     */
    private fun setAutoSilenceDurationInSeconds() {
        var minutes = 0
        var seconds = 0
        var autoSilenceDurationInSeconds: Int

        if (mBinding!!.endOfRingtoneCheckbox.isChecked) {
            autoSilenceDurationInSeconds = TIMEOUT_END_OF_RINGTONE
        } else if (mBinding!!.autoSilenceNeverCheckbox.isChecked) {
            autoSilenceDurationInSeconds = TIMEOUT_NEVER
        } else {
            val minutesText = mBinding!!.editMinutes.text?.toString() ?: ""
            val secondsText = mBinding!!.editSeconds.text?.toString() ?: ""

            if (minutesText.isNotEmpty()) {
                minutes = minutesText.toInt()
            }

            if (secondsText.isNotEmpty()) {
                seconds = secondsText.toInt()
            }

            if (minutes == 0 && seconds == 0) {
                mBinding!!.autoSilenceNeverCheckbox.isChecked = true
                autoSilenceDurationInSeconds = TIMEOUT_NEVER
            } else {
                autoSilenceDurationInSeconds = minutes * 60 + seconds
            }
        }

        applyAutoSilenceDurationInSeconds(autoSilenceDurationInSeconds)
    }

    /**
     * Apply the auto silence duration in seconds for alarms or timers.
     */
    private fun applyAutoSilenceDurationInSeconds(autoSilenceDurationInSeconds: Int) {
        val result = Bundle()
        result.putInt(AUTO_SILENCE_DURATION_VALUE, autoSilenceDurationInSeconds)

        if (mPrefKey != null) {
            result.putString(RESULT_PREF_KEY, requireArguments().getString(ARG_PREF_KEY))
        }

        parentFragmentManager.setFragmentResult(REQUEST_KEY, result)
    }

    /**
     * @return `true` if:
     *  * minutes are less than 0 or greater than 60
     *  * seconds are less than 0 or greater than 59 for timers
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

        mBinding!!.textInputLayoutMinutes.setBoxStrokeColor(invalidColor)
        mBinding!!.textInputLayoutMinutes.setHintTextColor(ColorStateList.valueOf(invalidColor))
        mBinding!!.textInputLayoutMinutes.isEnabled = !secondsInvalid

        mBinding!!.textInputLayoutSeconds.setBoxStrokeColor(invalidColor)
        mBinding!!.textInputLayoutSeconds.setHintTextColor(ColorStateList.valueOf(invalidColor))
        mBinding!!.textInputLayoutSeconds.isEnabled = !minutesInvalid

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
            } else {
                titleText.setCompoundDrawablesRelativeWithIntrinsicBounds(AppCompatResources.getDrawable(
                    requireContext(), R.drawable.ic_ringtone_off), null, null, null)
            }

            titleText.text = getString(R.string.auto_silence_title)
        }

        val validColor = MaterialColors.getColor(requireContext(), androidx.appcompat.R.attr.colorPrimary, Color.BLACK)

        mBinding!!.textInputLayoutMinutes.setBoxStrokeColor(validColor)
        mBinding!!.textInputLayoutMinutes.setHintTextColor(ColorStateList.valueOf(validColor))
        mBinding!!.textInputLayoutMinutes.isEnabled = !mBinding!!.endOfRingtoneCheckbox.isChecked
            && !mBinding!!.autoSilenceNeverCheckbox.isChecked

        mBinding!!.textInputLayoutSeconds.setBoxStrokeColor(validColor)
        mBinding!!.textInputLayoutSeconds.setHintTextColor(ColorStateList.valueOf(validColor))
        mBinding!!.textInputLayoutSeconds.isEnabled = !mBinding!!.endOfRingtoneCheckbox.isChecked
            && !mBinding!!.autoSilenceNeverCheckbox.isChecked

        if (mOkButton != null) {
            mOkButton!!.isEnabled = true
        }

        if (mDefaultButton != null) {
            val minutesText = mBinding!!.editMinutes.text?.toString() ?: ""
            val secondsText = mBinding!!.editSeconds.text?.toString() ?: ""
            mDefaultButton!!.isEnabled = isNotDefaultAutoSilenceDuration(minutesText, secondsText)
        }
    }

    /**
     * @return `true` if the alarm snooze duration or the timer snooze duration is not the default value;
     * `false` otherwise.
     */
    private fun isNotDefaultAutoSilenceDuration(minutesText: String, secondsText: String): Boolean {
        val minutes = if (minutesText.isEmpty()) 0 else minutesText.toInt()
        val seconds = if (secondsText.isEmpty()) 0 else secondsText.toInt()

        val snoozeDuration = minutes * 60 + seconds

        return if (isForTimer())
            snoozeDuration != DEFAULT_TIMER_AUTO_SILENCE_DURATION
        else
            snoozeDuration != DEFAULT_AUTO_SILENCE_DURATION
    }

    /**
     * @return `true` if the dialog is for timers; `false` if it is for alarms.
     */
    private fun isForTimer(): Boolean {
        val prefKey = requireArguments().getString(ARG_PREF_KEY)
        return KEY_TIMER_AUTO_SILENCE_DURATION == prefKey || mTimerId >= 0
    }

    /**
     * Alters the UI to indicate when input is valid or invalid.
     */
    private inner class TextChangeListener : TextWatcher {

        override fun onTextChanged(charSequence: CharSequence?, start: Int, before: Int, count: Int) {
            if (mBinding!!.endOfRingtoneCheckbox.isChecked || mBinding!!.autoSilenceNeverCheckbox.isChecked) {
                updateDialogForValidInput()
                return
            }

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

                mBinding!!.textInputLayoutSeconds.isEnabled = false

                if ("0" != secondsText) {
                    mBinding!!.editSeconds.setText("0")
                }
            } else {
                mBinding!!.editMinutes.imeOptions = EditorInfo.IME_ACTION_NEXT
                mBinding!!.textInputLayoutSeconds.isEnabled = true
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
     * Handles completing the new auto silence duration from the IME keyboard.
     */
    private inner class ImeDoneListener : TextView.OnEditorActionListener {

        override fun onEditorAction(v: TextView, actionId: Int, event: KeyEvent?): Boolean {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                val inputMinutesText = mBinding!!.editMinutes.text!!.toString()
                val inputSecondsText = mBinding!!.editSeconds.text!!.toString()
                if (isInvalidInput(inputMinutesText, inputSecondsText)) {
                    updateDialogForInvalidInput()
                } else {
                    setAutoSilenceDurationInSeconds()
                    dismiss()
                }
                return true
            }

            return false
        }
    }
}
