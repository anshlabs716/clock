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
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_VOLUME_CRESCENDO_DURATION
import com.anshlabs.clock.R
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.data.Timer
import com.anshlabs.clock.databinding.VolumeCrescendoDurationDialogBinding
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.google.android.material.color.MaterialColors

/**
 * DialogFragment to set the volume crescendo duration for alarms and timers.
 */
class VolumeCrescendoDurationDialogFragment : DialogFragment() {

    companion object {
        /**
         * The tag that identifies instances of [VolumeCrescendoDurationDialogFragment] in the fragment manager.
         */
        private const val TAG = "volume_crescendo_duration_dialog"

        private const val VOLUME_CRESCENDO_DURATION = "volume_crescendo_duration_"
        private const val ARG_PREF_KEY = VOLUME_CRESCENDO_DURATION + "arg_pref_key"
        private const val ARG_TIMER_ID = "arg_timer_id"
        private const val ARG_EDIT_VOLUME_CRESCENDO_MINUTES =
            VOLUME_CRESCENDO_DURATION + "arg_edit_volume_crescendo_minutes"
        private const val ARG_EDIT_VOLUME_CRESCENDO_SECONDS =
            VOLUME_CRESCENDO_DURATION + "arg_edit_volume_crescendo_seconds"
        private const val ARG_CRESCENDO_OFF = "arg_crescendo_off"
        const val RESULT_PREF_KEY = VOLUME_CRESCENDO_DURATION + "result_pref_key"
        const val REQUEST_KEY = VOLUME_CRESCENDO_DURATION + "request_key"
        const val VOLUME_CRESCENDO_DURATION_VALUE = VOLUME_CRESCENDO_DURATION + "value"

        /**
         * Creates a new instance of [VolumeCrescendoDurationDialogFragment] for use
         * in the settings screen, where the crescendo duration is configured independently
         * of a specific alarm.
         *
         * @param key               The shared preference key used to identify the setting.
         * @param crescendoDuration The crescendo duration in seconds.
         */
        @JvmStatic
        fun newInstance(key: String, crescendoDuration: Int): VolumeCrescendoDurationDialogFragment {
            val args = Bundle()

            val isOff = crescendoDuration == DEFAULT_VOLUME_CRESCENDO_DURATION

            var minutes = 0
            var seconds = 0

            if (!isOff) {
                minutes = crescendoDuration / 60
                seconds = crescendoDuration % 60
            }

            args.putString(ARG_PREF_KEY, key)
            args.putInt(ARG_EDIT_VOLUME_CRESCENDO_MINUTES, minutes)
            args.putInt(ARG_EDIT_VOLUME_CRESCENDO_SECONDS, seconds)
            args.putBoolean(ARG_CRESCENDO_OFF, isOff)

            val frag = VolumeCrescendoDurationDialogFragment()
            frag.arguments = args
            return frag
        }

        /**
         * Creates a new instance of [VolumeCrescendoDurationDialogFragment] for use
         * in the alarm editing panel, where the crescendo duration is configured for a specific alarm.
         *
         * @param crescendoDuration The crescendo duration in seconds.
         */
        @JvmStatic
        fun newInstance(crescendoDuration: Int): VolumeCrescendoDurationDialogFragment {

            val args = Bundle()

            val isOff = crescendoDuration == DEFAULT_VOLUME_CRESCENDO_DURATION

            var minutes = 0
            var seconds = 0

            if (!isOff) {
                minutes = crescendoDuration / 60
                seconds = crescendoDuration % 60
            }

            args.putInt(ARG_EDIT_VOLUME_CRESCENDO_MINUTES, minutes)
            args.putInt(ARG_EDIT_VOLUME_CRESCENDO_SECONDS, seconds)
            args.putBoolean(ARG_CRESCENDO_OFF, isOff)

            val fragment = VolumeCrescendoDurationDialogFragment()
            fragment.arguments = args
            return fragment
        }

        /**
         * Creates a new instance of [VolumeCrescendoDurationDialogFragment] for use
         * in the timer editing panel, where the crescendo duration is configured for a specific timer.
         *
         * @param timerId the [Timer] id whose volume crescendo duration will be edited.
         * @param crescendoDuration The crescendo duration in seconds.
         */
        @JvmStatic
        fun newInstance(timerId: Int, crescendoDuration: Int): VolumeCrescendoDurationDialogFragment {

            val args = Bundle()

            val isOff = crescendoDuration == DEFAULT_VOLUME_CRESCENDO_DURATION

            var minutes = 0
            var seconds = 0

            if (!isOff) {
                minutes = crescendoDuration / 60
                seconds = crescendoDuration % 60
            }

            args.putInt(ARG_TIMER_ID, timerId)
            args.putInt(ARG_EDIT_VOLUME_CRESCENDO_MINUTES, minutes)
            args.putInt(ARG_EDIT_VOLUME_CRESCENDO_SECONDS, seconds)
            args.putBoolean(ARG_CRESCENDO_OFF, isOff)

            val fragment = VolumeCrescendoDurationDialogFragment()
            fragment.arguments = args
            return fragment
        }

        /**
         * Displays [VolumeCrescendoDurationDialogFragment].
         */
        @JvmStatic
        fun show(manager: FragmentManager, fragment: VolumeCrescendoDurationDialogFragment) {
            Utils.showDialogFragment(manager, fragment, TAG)
        }
    }

    private var mBinding: VolumeCrescendoDurationDialogBinding? = null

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
        val minutesStr = mBinding!!.editMinutes.text?.toString() ?: ""
        val secondsStr = mBinding!!.editSeconds.text?.toString() ?: ""

        val minutes = if (minutesStr.isEmpty()) 0 else minutesStr.toInt()
        val seconds = if (secondsStr.isEmpty()) 0 else secondsStr.toInt()

        outState.putInt(ARG_EDIT_VOLUME_CRESCENDO_MINUTES, minutes)
        outState.putInt(ARG_EDIT_VOLUME_CRESCENDO_SECONDS, seconds)

        outState.putBoolean(ARG_CRESCENDO_OFF, mBinding!!.crescendoOffButton.isChecked)
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val prefs: SharedPreferences = getDefaultSharedPreferences(requireContext())
        mTypeFace = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs))

        val args = requireArguments()

        mPrefKey = args.getString(ARG_PREF_KEY, null)
        var editMinutes = args.getInt(ARG_EDIT_VOLUME_CRESCENDO_MINUTES, 0)
        var editSeconds = args.getInt(ARG_EDIT_VOLUME_CRESCENDO_SECONDS, 0)
        var isOff = args.getBoolean(ARG_CRESCENDO_OFF, true)
        if (savedInstanceState != null) {
            editMinutes = savedInstanceState.getInt(ARG_EDIT_VOLUME_CRESCENDO_MINUTES, editMinutes)
            editSeconds = savedInstanceState.getInt(ARG_EDIT_VOLUME_CRESCENDO_SECONDS, editSeconds)
            isOff = savedInstanceState.getBoolean(ARG_CRESCENDO_OFF, isOff)
        }

        mInput = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager

        mBinding = VolumeCrescendoDurationDialogBinding.inflate(layoutInflater)

        mBinding!!.crescendoOffButton.typeface = mTypeFace
        mBinding!!.crescendoOffButton.isChecked = isOff

        mBinding!!.editMinutes.setText(editMinutes.toString())
        mBinding!!.editMinutes.typeface = mTypeFace

        updateInputSate()

        mBinding!!.editMinutes.selectAll()
        mBinding!!.editMinutes.requestFocus()
        mBinding!!.editMinutes.addTextChangedListener(mTextWatcher)
        mBinding!!.editMinutes.setOnFocusChangeListener { v, hasFocus ->
            if (hasFocus) {
                mBinding!!.editMinutes.selectAll()
            }
        }

        if (!isOff) {
            mBinding!!.editSeconds.setText(editSeconds.toString())
        }
        mBinding!!.editSeconds.typeface = mTypeFace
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

        mBinding!!.crescendoOffButton.setOnCheckedChangeListener { buttonView, isChecked ->
            if (isUpdatingCheckboxes) {
                return@setOnCheckedChangeListener
            }

            isUpdatingCheckboxes = true

            updateInputSate()

            maybeRequestHoursFocus()

            isUpdatingCheckboxes = false
        }

        return CustomDialog.create(
            requireContext(),
            null,
            if (mPrefKey != null) null else AppCompatResources.getDrawable(requireContext(), R.drawable.ic_crescendo),
            getString(R.string.crescendo_duration_title),
            null,
            mBinding!!.root,
            getString(android.R.string.ok),
            { d, w -> setVolumeCrescendoDurationInSeconds() },
            getString(android.R.string.cancel),
            null,
            getString(R.string.label_default),
            { d, w -> applyVolumeCrescendoDurationInSeconds(DEFAULT_VOLUME_CRESCENDO_DURATION) },
            object : CustomDialog.OnDialogReady {
                override fun onReady(dialog: AlertDialog) {
                    mOkButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    mDefaultButton = dialog.getButton(AlertDialog.BUTTON_NEUTRAL)

                    val inputMinutesText = mBinding!!.editMinutes.text?.toString() ?: ""
                    val inputSecondsText = mBinding!!.editSeconds.text?.toString() ?: ""

                    mOkButton!!.isEnabled = !isInvalidInput(inputMinutesText, inputSecondsText)
                    mDefaultButton!!.isEnabled = isNotDefaultVolumeCrescendoDuration(inputMinutesText, inputSecondsText)
                }
            },
            if (isOff) CustomDialog.SoftInputMode.NONE else CustomDialog.SoftInputMode.SHOW_KEYBOARD
        )
    }

    override fun onResume() {
        super.onResume()

        if (!mBinding!!.crescendoOffButton.isChecked) {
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
        mBinding!!.editMinutes.setOnFocusChangeListener(null) // Ne pas oublier le focus !

        mBinding!!.editSeconds.setOnEditorActionListener(null)
        mBinding!!.editSeconds.removeTextChangedListener(mTextWatcher)
        mBinding!!.editSeconds.setOnFocusChangeListener(null)

        mBinding!!.crescendoOffButton.setOnCheckedChangeListener(null)

        mInput = null

        mBinding = null

        mOkButton = null
        mDefaultButton = null

        mTypeFace = null

        super.onDestroyView()
    }

    /**
     * Updates the enabled state and helper text of the input fields based on the state
     * of the "Off" checkbox.
     *
     *
     * If the checkbox is checked, the inputs are disabled and their helper texts are cleared.
     * Otherwise, the inputs are enabled and appropriate helper texts are shown.
     */
    private fun updateInputSate() {
        val disable = mBinding!!.crescendoOffButton.isChecked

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
     * Requests focus for the hours input field and shows the keyboard
     * if the "None" checkbox is not selected.
     *
     *
     * This method ensures that the user can immediately start typing a duration
     * when the dialog is in manual entry mode.
     */
    private fun maybeRequestHoursFocus() {
        if (!mBinding!!.crescendoOffButton.isChecked) {
            mBinding!!.editMinutes.requestFocus()

            if (dialog != null) {
                Utils.showKeyboard(dialog!!.window, mBinding!!.editMinutes)
            }
        }
    }

    /**
     * Set the volume crescendo duration in seconds for alarms or timers.
     */
    private fun setVolumeCrescendoDurationInSeconds() {
        var minutes = 0
        var seconds = 0
        var crescendoDurationInSeconds: Int

        if (mBinding!!.crescendoOffButton.isChecked) {
            crescendoDurationInSeconds = DEFAULT_VOLUME_CRESCENDO_DURATION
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
                mBinding!!.crescendoOffButton.isChecked = true
                crescendoDurationInSeconds = DEFAULT_VOLUME_CRESCENDO_DURATION
            } else {
                crescendoDurationInSeconds = minutes * 60 + seconds
            }
        }

        applyVolumeCrescendoDurationInSeconds(crescendoDurationInSeconds)
    }

    /**
     * Apply the volume crescendo duration in seconds for alarms or timers.
     */
    private fun applyVolumeCrescendoDurationInSeconds(crescendoDurationInSeconds: Int) {
        val result = Bundle()
        result.putInt(VOLUME_CRESCENDO_DURATION_VALUE, crescendoDurationInSeconds)

        if (mPrefKey != null) {
            result.putString(RESULT_PREF_KEY, requireArguments().getString(ARG_PREF_KEY))
        }

        parentFragmentManager.setFragmentResult(REQUEST_KEY, result)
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
                titleText.setCompoundDrawables(null, null, null, null)
            } else {
                titleText.setCompoundDrawablesRelativeWithIntrinsicBounds(AppCompatResources.getDrawable(
                    requireContext(), R.drawable.ic_crescendo), null, null, null)
            }
            titleText.text = getString(R.string.crescendo_duration_title)
        }

        val validColor = MaterialColors.getColor(requireContext(), androidx.appcompat.R.attr.colorPrimary, Color.BLACK)

        mBinding!!.textInputLayoutMinutes.setBoxStrokeColor(validColor)
        mBinding!!.textInputLayoutMinutes.setHintTextColor(ColorStateList.valueOf(validColor))
        mBinding!!.textInputLayoutMinutes.isEnabled = !mBinding!!.crescendoOffButton.isChecked

        mBinding!!.textInputLayoutSeconds.setBoxStrokeColor(validColor)
        mBinding!!.textInputLayoutSeconds.setHintTextColor(ColorStateList.valueOf(validColor))
        mBinding!!.textInputLayoutSeconds.isEnabled = !mBinding!!.crescendoOffButton.isChecked

        if (mOkButton != null) {
            mOkButton!!.isEnabled = true
        }

        if (mDefaultButton != null) {
            val minutesText = mBinding!!.editMinutes.text?.toString() ?: ""
            val secondsText = mBinding!!.editSeconds.text?.toString() ?: ""
            mDefaultButton!!.isEnabled = isNotDefaultVolumeCrescendoDuration(minutesText, secondsText)
        }
    }

    /**
     * @return `true` if the alarm volume crescendo duration or the timer volume crescendo
     * duration is not the default value; `false` otherwise.
     */
    private fun isNotDefaultVolumeCrescendoDuration(minutesText: String, secondsText: String): Boolean {
        val minutes = if (minutesText.isEmpty()) 0 else minutesText.toInt()
        val seconds = if (secondsText.isEmpty()) 0 else secondsText.toInt()

        val crescendoDuration = minutes * 60 + seconds

        return crescendoDuration != DEFAULT_VOLUME_CRESCENDO_DURATION
    }

    /**
     * Alters the UI to indicate when input is valid or invalid.
     * Note: In the hours field, if the hours are equal to 24, the entry can be validated with
     * the enter key, otherwise the enter key will switch to the seconds field.
     */
    private inner class TextChangeListener : TextWatcher {

        override fun onTextChanged(charSequence: CharSequence?, start: Int, before: Int, count: Int) {
            if (mBinding!!.crescendoOffButton.isChecked) {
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
     * Handles completing the new alarm snooze duration from the IME keyboard.
     */
    private inner class ImeDoneListener : TextView.OnEditorActionListener {

        override fun onEditorAction(v: TextView, actionId: Int, event: KeyEvent?): Boolean {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                val inputMinutesText = mBinding!!.editMinutes.text!!.toString()
                val inputSecondsText = mBinding!!.editSeconds.text!!.toString()
                if (isInvalidInput(inputMinutesText, inputSecondsText)) {
                    updateDialogForInvalidInput()
                } else {
                    setVolumeCrescendoDurationInSeconds()
                    dismiss()
                }
                return true
            }

            return false
        }
    }
}
