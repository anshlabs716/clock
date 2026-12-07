// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.dialogfragment

import android.app.Dialog
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.widget.TextView
import androidx.appcompat.content.res.AppCompatResources
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import com.anshlabs.clock.DeskClockApplication.Companion.getDefaultSharedPreferences
import com.anshlabs.clock.R
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.TimerDialogEditNewTimeBinding
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import java.util.concurrent.TimeUnit

/**
 * DialogFragment to set a new duration to the timer.
 */
class TimerSetNewDurationDialogFragment : DialogFragment() {

    companion object {
        /**
         * The tag that identifies instances of [TimerSetNewDurationDialogFragment] in the fragment manager.
         */
        private const val TAG = "new_duration_dialog"

        private const val ARG_EDIT_HOURS = "arg_edit_hours"
        private const val ARG_EDIT_MINUTES = "arg_edit_minutes"
        private const val ARG_EDIT_SECONDS = "arg_edit_seconds"
        private const val ARG_TIMER_ID = "arg_timer_id"
        const val REQUEST_TIMER_DURATION = "request_timer_duration"
        const val RESULT_TIMER_DURATION = "result_timer_duration"

        @JvmStatic
        fun newInstance(timerId: Int, durationMillis: Long): TimerSetNewDurationDialogFragment {
            val args = Bundle()

            val hours = TimeUnit.MILLISECONDS.toHours(durationMillis).toInt()
            val minutes = TimeUnit.MILLISECONDS.toMinutes(durationMillis).toInt() % 60
            val seconds = TimeUnit.MILLISECONDS.toSeconds(durationMillis).toInt() % 60

            args.putInt(ARG_TIMER_ID, timerId)

            args.putInt(ARG_EDIT_HOURS, hours)
            args.putInt(ARG_EDIT_MINUTES, minutes)
            args.putInt(ARG_EDIT_SECONDS, seconds)

            val frag = TimerSetNewDurationDialogFragment()
            frag.arguments = args
            return frag
        }

        /**
         * Displays [TimerSetNewDurationDialogFragment].
         */
        @JvmStatic
        fun show(manager: FragmentManager, fragment: TimerSetNewDurationDialogFragment) {
            Utils.showDialogFragment(manager, fragment, TAG)
        }
    }

    private var mBinding: TimerDialogEditNewTimeBinding? = null

    private var mMaxLengthReduce = false

    private val mTextWatcher: TextWatcher = TextChangeListener()

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // As long as this dialog exists, save its state.
        outState.putString(ARG_EDIT_HOURS, mBinding!!.editHours.text!!.toString())
        outState.putString(ARG_EDIT_MINUTES, mBinding!!.editMinutes.text!!.toString())
        outState.putString(ARG_EDIT_SECONDS, mBinding!!.editSeconds.text!!.toString())
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val context: Context = requireContext()
        val prefs: SharedPreferences = getDefaultSharedPreferences(context)
        val typeFace = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs))

        val args: Bundle = if (arguments == null) Bundle.EMPTY else arguments!!

        var editHours = args.getInt(ARG_EDIT_HOURS, 0)
        var editMinutes = args.getInt(ARG_EDIT_MINUTES, 0)
        var editSeconds = args.getInt(ARG_EDIT_SECONDS, 0)
        if (savedInstanceState != null) {
            editHours = savedInstanceState.getInt(ARG_EDIT_HOURS, editHours)
            editMinutes = savedInstanceState.getInt(ARG_EDIT_MINUTES, editMinutes)
            editSeconds = savedInstanceState.getInt(ARG_EDIT_SECONDS, editSeconds)
        }

        mBinding = TimerDialogEditNewTimeBinding.inflate(layoutInflater)

        mBinding!!.textInputLayoutHours.typeface = typeFace
        mBinding!!.textInputLayoutMinutes.typeface = typeFace
        mBinding!!.textInputLayoutSeconds.typeface = typeFace

        mBinding!!.editHours.imeOptions = EditorInfo.IME_ACTION_NEXT
        mBinding!!.editHours.setText(editHours.toString())
        mBinding!!.editHours.typeface = typeFace
        mBinding!!.editHours.inputType = InputType.TYPE_CLASS_NUMBER
        mBinding!!.editHours.filters = arrayOf(InputFilter.LengthFilter(3))
        mBinding!!.editHours.selectAll()
        mBinding!!.editHours.requestFocus()
        mBinding!!.editHours.addTextChangedListener(mTextWatcher)
        mBinding!!.editHours.setOnFocusChangeListener { v, hasFocus ->
            if (hasFocus) {
                mBinding!!.editHours.selectAll()
            }
        }

        mBinding!!.editMinutes.imeOptions = EditorInfo.IME_ACTION_NEXT
        mBinding!!.editMinutes.setText(editMinutes.toString())
        mBinding!!.editMinutes.typeface = typeFace
        mBinding!!.editMinutes.selectAll()
        mBinding!!.editMinutes.inputType = InputType.TYPE_CLASS_NUMBER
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

        ThemeUtils.disableAutofill(mBinding!!.editHours, mBinding!!.editMinutes, mBinding!!.editSeconds)

        return CustomDialog.create(
            context,
            null,
            AppCompatResources.getDrawable(context, R.drawable.ic_tab_timer_static),
            getString(R.string.timer_time_box_title),
            null,
            mBinding!!.root,
            getString(android.R.string.ok),
            { d, w -> setNewDuration() },
            getString(android.R.string.cancel),
            null,
            null,
            null,
            null,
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

        mBinding!!.editSeconds.setOnEditorActionListener(null)
        mBinding!!.editSeconds.removeTextChangedListener(mTextWatcher)
        mBinding!!.editSeconds.setOnFocusChangeListener(null)

        mBinding = null

        super.onDestroyView()
    }

    /**
     * Sets the new duration to the timer.
     */
    private fun setNewDuration() {
        val hoursText = mBinding!!.editHours.text!!.toString()
        val minutesText = mBinding!!.editMinutes.text!!.toString()
        val secondsText = mBinding!!.editSeconds.text!!.toString()

        var hours = if (hoursText.isEmpty()) 0 else hoursText.toInt()
        var minutes = if (minutesText.isEmpty()) 0 else minutesText.toInt()
        var seconds = if (secondsText.isEmpty()) 0 else secondsText.toInt()

        if (hours == 0 && minutes == 0 && seconds == 0) {
            seconds = 1
        }

        val newLengthMillis = (hours * 3600L + minutes * 60L + seconds) * 1000L

        val result = Bundle()
        result.putLong(RESULT_TIMER_DURATION, newLengthMillis)
        parentFragmentManager.setFragmentResult(REQUEST_TIMER_DURATION, result)
    }

    /**
     * Alters the UI to indicate when input is valid or invalid.
     * Note: In the hours field, if the hours are equal to 24, the entry can be validated with
     * the enter key, otherwise the enter key will switch to the seconds field.
     */
    private inner class TextChangeListener : TextWatcher {

        override fun onTextChanged(charSequence: CharSequence?, start: Int, before: Int, count: Int) {
            if (!mMaxLengthReduce) {
                mBinding!!.editHours.filters = arrayOf(InputFilter.LengthFilter(2))

                mMaxLengthReduce = true
            }

            val hoursText = mBinding!!.editHours.text?.toString() ?: ""
            if ("100" == hoursText) {
                mBinding!!.editHours.setText(99.toString())
            }
        }

        override fun beforeTextChanged(charSequence: CharSequence?, start: Int, count: Int, after: Int) {
        }

        override fun afterTextChanged(editable: Editable?) {
        }
    }

    /**
     * Handles completing the new duration from the IME keyboard.
     */
    private inner class ImeDoneListener : TextView.OnEditorActionListener {

        override fun onEditorAction(v: TextView, actionId: Int, event: KeyEvent?): Boolean {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                setNewDuration()
                dismiss()

                return true
            }

            return false
        }
    }
}
