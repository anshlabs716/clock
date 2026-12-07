// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.dialogfragment

import android.app.Dialog
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.NumberPicker
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import com.anshlabs.clock.R
import com.anshlabs.clock.databinding.SpinnerDatePickerBinding
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.utils.Utils

/**
 * Custom component to display a date selection dialog using spinners.
 */
class SpinnerDatePickerDialogFragment : DialogFragment() {

    companion object {
        /**
         * The tag that identifies instances of [SpinnerDatePickerDialogFragment] in the fragment manager.
         */
        const val TAG = "spinner_date_picker_dialog"


        const val REQUEST_KEY = "spinner_date_picker_request_key"
        const val BUNDLE_KEY_YEAR = "bundle_key_year"
        const val BUNDLE_KEY_MONTH = "bundle_key_month"
        const val BUNDLE_KEY_DAY = "bundle_key_day"

        private const val ARG_MIN_DATE = "arg_min_date"
        private const val ARG_YEAR = "arg_year"
        private const val ARG_MONTH = "arg_month"
        private const val ARG_DAY = "arg_day"

        /**
         * Creates a new instance of [SpinnerDatePickerDialogFragment] for use in the alarm editing panel.
         *
         * @param year  The selected hours.
         * @param month The selected month.
         * @param day   The selected day.
         */
        @JvmStatic
        fun newInstance(minDate: Long, year: Int, month: Int, day: Int): SpinnerDatePickerDialogFragment {
            val args = Bundle()
            args.putLong(ARG_MIN_DATE, minDate)
            args.putInt(ARG_YEAR, year)
            args.putInt(ARG_MONTH, month)
            args.putInt(ARG_DAY, day)

            val fragment = SpinnerDatePickerDialogFragment()
            fragment.arguments = args
            return fragment
        }

        /**
         * Displays [SpinnerDatePickerDialogFragment].
         */
        @JvmStatic
        fun show(manager: FragmentManager, fragment: SpinnerDatePickerDialogFragment) {
            Utils.showDialogFragment(manager, fragment, TAG)
        }
    }

    private var mBinding: SpinnerDatePickerBinding? = null

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        // As long as the dialog exists, save its state.
        outState.putLong(ARG_MIN_DATE, mBinding!!.spinnerDatePicker.minDate)
        outState.putInt(ARG_YEAR, mBinding!!.spinnerDatePicker.year)
        outState.putInt(ARG_MONTH, mBinding!!.spinnerDatePicker.month)
        outState.putInt(ARG_DAY, mBinding!!.spinnerDatePicker.dayOfMonth)
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val args = requireArguments()
        var minDate = args.getLong(ARG_MIN_DATE)
        var year = args.getInt(ARG_YEAR)
        var month = args.getInt(ARG_MONTH)
        var day = args.getInt(ARG_DAY)

        if (savedInstanceState != null) {
            minDate = savedInstanceState.getLong(ARG_MIN_DATE, minDate)
            year = savedInstanceState.getInt(ARG_YEAR, year)
            month = savedInstanceState.getInt(ARG_MONTH, month)
            day = savedInstanceState.getInt(ARG_DAY, day)
        }

        mBinding = SpinnerDatePickerBinding.inflate(layoutInflater)

        mBinding!!.spinnerDatePicker.minDate = minDate
        mBinding!!.spinnerDatePicker.init(year, month, day, null)

        disableNumberPickerWrap(mBinding!!.spinnerDatePicker)

        return CustomDialog.create(
            requireContext(),
            R.style.SpinnerDialogTheme,
            null,
            getString(R.string.date_picker_dialog_title),
            null,
            mBinding!!.root,
            getString(android.R.string.ok),
            { d, w ->
                setDate(
                    mBinding!!.spinnerDatePicker.year,
                    mBinding!!.spinnerDatePicker.month,
                    mBinding!!.spinnerDatePicker.dayOfMonth
                )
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

    private fun setDate(year: Int, month: Int, dayOfMonth: Int) {
        val result = Bundle()

        result.putInt(BUNDLE_KEY_YEAR, year)
        result.putInt(BUNDLE_KEY_MONTH, month)
        result.putInt(BUNDLE_KEY_DAY, dayOfMonth)

        parentFragmentManager.setFragmentResult(REQUEST_KEY, result)
    }

    private fun disableNumberPickerWrap(viewGroup: ViewGroup) {
        for (i in 0 until viewGroup.childCount) {
            val child = viewGroup.getChildAt(i)

            if (child is NumberPicker) {
                child.wrapSelectorWheel = false
            } else if (child is ViewGroup) {
                disableNumberPickerWrap(child)
            }
        }
    }
}
