/*
 * Copyright (C) 2012 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.dialogfragment

import android.app.Dialog
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.inputmethod.EditorInfo
import android.view.View.VISIBLE
import android.widget.Button
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.content.res.AppCompatResources
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import com.anshlabs.clock.DeskClockApplication.Companion.getDefaultSharedPreferences
import com.anshlabs.clock.R
import com.anshlabs.clock.data.City
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.data.Timer
import com.anshlabs.clock.databinding.DialogEditTextBinding
import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils

/**
 * DialogFragment to edit either the alarm label, timer label, or city note.
 */
class LabelDialogFragment : DialogFragment() {

    companion object {
        /**
         * The tag that identifies instances of [LabelDialogFragment] in the fragment manager.
         */
        private const val TAG = "label_dialog"

        const val REQUEST_KEY = "label_request_key"
        const val RESULT_LABEL = "result_label"
        const val RESULT_SYNC = "result_sync"

        const val REQUEST_CITY_NOTE = "label_request_city_note"
        const val RESULT_CITY_ID = "result_city_id"
        const val RESULT_CITY_NOTE = "result_city_note"
        private const val ARG_CITY_ID = "city_id"
        private const val ARG_CITY_NAME = "city_name"

        const val REQUEST_TIMER_LABEL = "request_timer_label"
        const val RESULT_TIMER_LABEL = "result_timer_label"
        private const val ARG_TIMER_ID = "arg_timer_id"

        private const val ARG_LABEL = "arg_label"
        private const val ARG_IS_ALARM = "arg_is_alarm"
        private const val ARG_SYNC_ALARM_BY_LABEL = "arg_sync_alarm_by_label"

        /**
         * Creates a new instance of [LabelDialogFragment] to edit the label of the given alarm.
         *
         * @param alarmLabel the current label of the alarm, or an empty string if none
         */
        @JvmStatic
        fun newInstance(alarmLabel: String, syncAlarmByLabel: Boolean): LabelDialogFragment {

            val args = Bundle()
            args.putBoolean(ARG_IS_ALARM, true)
            args.putString(ARG_LABEL, alarmLabel)
            args.putBoolean(ARG_SYNC_ALARM_BY_LABEL, syncAlarmByLabel)

            val frag = LabelDialogFragment()
            frag.arguments = args
            return frag
        }

        /**
         * Creates a new instance of [LabelDialogFragment] to edit the label of the given timer.
         *
         * @param timerId the [Timer] id whose label will be edited.
         */
        @JvmStatic
        fun newInstance(timerId: Int, label: String): LabelDialogFragment {
            val args = Bundle()
            args.putInt(ARG_TIMER_ID, timerId)
            args.putString(ARG_LABEL, label)

            val frag = LabelDialogFragment()
            frag.arguments = args
            return frag
        }

        /**
         * Creates a new instance of [LabelDialogFragment] to edit or add a note for the specified city.
         *
         * @param cityId      the unique identifier of the city
         * @param cityName    the name of the [City] to display in the dialog title
         * @param currentNote the existing note for the city, or an empty string if none
         */
        @JvmStatic
        fun newInstance(cityId: String, cityName: String, currentNote: String?): LabelDialogFragment {

            val fragment = LabelDialogFragment()
            val args = Bundle()
            args.putString(ARG_CITY_ID, cityId)
            args.putString(ARG_CITY_NAME, cityName)
            args.putString(ARG_LABEL, currentNote)

            fragment.arguments = args
            return fragment
        }

        /**
         * Displays [LabelDialogFragment] with the given `fragment`.
         */
        @JvmStatic
        fun show(manager: FragmentManager, fragment: LabelDialogFragment) {
            Utils.showDialogFragment(manager, fragment, TAG)
        }
    }

    private var mBinding: DialogEditTextBinding? = null

    private var mDefaultButton: Button? = null
    private var mIsAlarm = false
    private var mTimerId = 0
    private var mDefaultTimerLabel: String? = null
    private var mCityId: String? = null

    private val mTextWatcher: TextWatcher = TextChangeListener()

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // As long as the label box exists, save its state.
        outState.putString(ARG_LABEL, mBinding!!.edit.text!!.toString())

        if (mIsAlarm) {
            outState.putBoolean(ARG_SYNC_ALARM_BY_LABEL, mBinding!!.syncAlarmByLabelCheckbox.isChecked)
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val generalTypeface = ThemeUtils.loadFont(
            SettingsDAO.getGeneralFont(getDefaultSharedPreferences(requireContext()))
        )
        val args = requireArguments()
        mIsAlarm = args.getBoolean(ARG_IS_ALARM, false)
        var label: String? = args.getString(ARG_LABEL)
        var syncAlarmByLabel = mIsAlarm && args.getBoolean(ARG_SYNC_ALARM_BY_LABEL, false)

        mTimerId = args.getInt(ARG_TIMER_ID, -1)
        if (isTimer()) {
            val timer = getTimer()
            if (timer != null) {
                mDefaultTimerLabel = Utils.buildDefaultTimerLabel(requireContext(), timer.getLength())
            }
        }

        mCityId = requireArguments().getString(ARG_CITY_ID)
        val cityName: String? = requireArguments().getString(ARG_CITY_NAME)

        if (savedInstanceState != null) {
            label = savedInstanceState.getString(ARG_LABEL, label)
            syncAlarmByLabel = savedInstanceState.getBoolean(ARG_SYNC_ALARM_BY_LABEL, syncAlarmByLabel)
        }

        val drawable: Drawable?
        val iconResId: Int
        val title: CharSequence?
        val hint: CharSequence?

        if (mIsAlarm) {
            iconResId = R.drawable.ic_label
            title = getString(R.string.alarm_label_box_title)
            hint = getString(R.string.label_description)
        } else if (isTimer()) {
            iconResId = R.drawable.ic_label
            title = getString(R.string.timer_label_box_title)
            hint = getString(R.string.label_description)
        } else if (isCity()) {
            iconResId = R.drawable.ic_note
            title = getString(R.string.city_note_dialog_title, cityName)
            hint = getString(R.string.city_note_hint)
        } else {
            iconResId = 0
            title = null
            hint = null
        }

        // Load the icon if applicable
        if (iconResId != 0) {
            drawable = AppCompatResources.getDrawable(requireContext(), iconResId)
        } else {
            drawable = null
        }

        mBinding = DialogEditTextBinding.inflate(layoutInflater)

        mBinding!!.textInputLayout.typeface = generalTypeface
        mBinding!!.edit.typeface = generalTypeface

        mBinding!!.textInputLayout.hint = hint

        mBinding!!.edit.setText(label)
        mBinding!!.edit.addTextChangedListener(mTextWatcher)
        mBinding!!.edit.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        mBinding!!.edit.selectAll()
        mBinding!!.edit.requestFocus()
        mBinding!!.edit.maxLines = 5
        mBinding!!.edit.setHorizontallyScrolling(false)
        mBinding!!.edit.imeOptions = EditorInfo.IME_ACTION_DONE
        mBinding!!.edit.setOnEditorActionListener { v, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                setLabel()
                dismiss()
                return@setOnEditorActionListener true
            }
            return@setOnEditorActionListener false
        }

        ThemeUtils.disableAutofill(mBinding!!.edit)

        if (mIsAlarm) {
            mBinding!!.divider.visibility = VISIBLE

            mBinding!!.syncAlarmByLabelCheckbox.typeface = generalTypeface
            mBinding!!.syncAlarmByLabelCheckbox.visibility = VISIBLE
            mBinding!!.syncAlarmByLabelCheckbox.isEnabled = isLabelNotEmpty()
            mBinding!!.syncAlarmByLabelCheckbox.isChecked = syncAlarmByLabel
        }

        return CustomDialog.create(
            requireContext(),
            null,
            drawable,
            title,
            null,
            mBinding!!.root,
            getString(android.R.string.ok),
            { d, w -> setLabel() },
            getString(android.R.string.cancel),
            null,
            getString(if (isTimer()) R.string.reset else R.string.delete),
            { d, w ->
                if (isTimer()) {
                    applyLabel(mDefaultTimerLabel!!)
                } else {
                    mBinding!!.syncAlarmByLabelCheckbox.isChecked = false

                    applyLabel("")
                }
            },
            object : CustomDialog.OnDialogReady {
                override fun onReady(dialog: AlertDialog) {
                    mDefaultButton = dialog.getButton(AlertDialog.BUTTON_NEUTRAL)

                    mDefaultButton!!.isEnabled = isDefaultButtonEnabled()
                }
            },
            CustomDialog.SoftInputMode.SHOW_KEYBOARD
        )
    }

    override fun onResume() {
        super.onResume()

        mBinding!!.edit.requestFocus()
        mBinding!!.edit.postDelayed({
            if (dialog != null) {
                Utils.showKeyboard(dialog!!.window, mBinding!!.edit)
            }
        }, Utils.UI_SETTLE_SHORT_DELAY_MS)
    }

    override fun onDestroyView() {
        // Stop callbacks from the IME since there is no view to process them.
        mBinding!!.edit.setOnEditorActionListener(null)
        mBinding!!.edit.removeTextChangedListener(mTextWatcher)

        mBinding = null

        mDefaultButton = null

        super.onDestroyView()
    }

    /**
     * Set the label or note entered by the user to the appropriate target:
     * an [Alarm], a [Timer], or a [City].
     *
     *
     * If the input is only whitespace, it will be treated as an empty label.
     */
    private fun setLabel() {
        var label = mBinding!!.edit.text!!.toString()
        if (label.trim().isEmpty()) {
            // Don't allow user to input label with only whitespace.
            label = ""
        }

        applyLabel(label)
    }

    /**
     * Apply the label.
     */
    private fun applyLabel(label: String) {
        val trimmedLabel = label.trim()

        if (isTimer()) {
            val result = Bundle()
            result.putString(RESULT_TIMER_LABEL, trimmedLabel)
            parentFragmentManager.setFragmentResult(REQUEST_TIMER_LABEL, result)
        } else if (isCity()) {
            val result = Bundle()
            result.putString(RESULT_CITY_ID, mCityId)
            result.putString(RESULT_CITY_NOTE, trimmedLabel)
            parentFragmentManager.setFragmentResult(REQUEST_CITY_NOTE, result)
        } else {
            val result = Bundle()
            result.putString(RESULT_LABEL, trimmedLabel)
            result.putBoolean(RESULT_SYNC, mBinding!!.syncAlarmByLabelCheckbox.isChecked)
            parentFragmentManager.setFragmentResult(REQUEST_KEY, result)
        }
    }

    /**
     * @return `true` if the dialog is editing a timer label.
     */
    private fun isTimer(): Boolean {
        return mTimerId >= 0
    }

    /**
     * @return `true` if the dialog is editing a city note.
     */
    private fun isCity(): Boolean {
        return mCityId != null
    }

    /**
     * @return `true` if the label text field is not empty; `false` otherwise.
     */
    private fun isLabelNotEmpty(): Boolean {
        return !TextUtils.isEmpty(mBinding!!.edit.text!!.toString())
    }

    /**
     * @return `true` if this is not the timer's default label. `false` otherwise.
     */
    private fun isNotDefaultTimerLabel(): Boolean {
        if (mDefaultTimerLabel == null) {
            // Fallback
            return true
        }

        val currentInput = mBinding!!.edit.text!!.toString()
        return currentInput != mDefaultTimerLabel
    }

    /**
     * @return `true` if the "Default" button is enabled. `false` otherwise.
     */
    private fun isDefaultButtonEnabled(): Boolean {
        return if (isTimer()) {
            isNotDefaultTimerLabel()
        } else {
            isLabelNotEmpty()
        }
    }

    /**
     * @return the timer for which the label is being edited.
     */
    private fun getTimer(): Timer? {
        if (mTimerId < 0) {
            return null
        }

        return DataModel.getDataModel().getTimer(mTimerId)
    }

    /**
     * A listener that reacts to text changes in the label field.
     *
     * Enables or disables the default button depending on whether the label text is empty.
     */
    private inner class TextChangeListener : TextWatcher {

        override fun onTextChanged(charSequence: CharSequence?, start: Int, before: Int, count: Int) {
            mBinding!!.syncAlarmByLabelCheckbox.isEnabled = isLabelNotEmpty()

            if (!isLabelNotEmpty()) {
                mBinding!!.syncAlarmByLabelCheckbox.isChecked = false
            }

            if (mDefaultButton != null) {
                mDefaultButton!!.isEnabled = isDefaultButtonEnabled()
            }
        }

        override fun beforeTextChanged(charSequence: CharSequence?, start: Int, count: Int, after: Int) {
        }

        override fun afterTextChanged(editable: Editable?) {
        }
    }
}
