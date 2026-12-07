// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.dialogfragment

import android.app.Dialog
import android.content.SharedPreferences
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.RadioButton
import androidx.appcompat.content.res.AppCompatResources
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import com.anshlabs.clock.DeskClockApplication.Companion.getDefaultSharedPreferences
import com.anshlabs.clock.R
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.AlarmMissedRepeatLimitDialogBinding
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils

/**
 * DialogFragment to set a new repeat limit for missed alarms.
 */
class AlarmMissedRepeatLimitDialogFragment : DialogFragment() {

    companion object {
        /**
         * The tag that identifies instances of [AlarmMissedRepeatLimitDialogFragment] in the fragment manager.
         */
        private const val TAG = "alarm_missed_repeat_count_dialog"

        const val REQUEST_KEY = "missed_repeat_limit_request_key"
        const val RESULT_MISSED_REPEAT_LIMIT = "result_missed_repeat_limit"

        private const val ARG_SELECTED_COUNT = "selected_count"

        /**
         * Creates a new instance of [AlarmMissedRepeatLimitDialogFragment] for use
         * in the alarm editing panel, where the number of times a missed alarm can be repeated is
         * configured for a specific alarm.
         *
         * @param missedRepeatLimit The number of times a missed alarm can be repeated.
         */
        @JvmStatic
        fun newInstance(missedRepeatLimit: Int): AlarmMissedRepeatLimitDialogFragment {
            val args = Bundle()

            args.putInt(ARG_SELECTED_COUNT, missedRepeatLimit)

            val fragment = AlarmMissedRepeatLimitDialogFragment()
            fragment.arguments = args
            return fragment
        }

        /**
         * Displays [AlarmMissedRepeatLimitDialogFragment].
         */
        @JvmStatic
        fun show(manager: FragmentManager, fragment: AlarmMissedRepeatLimitDialogFragment) {
            Utils.showDialogFragment(manager, fragment, TAG)
        }
    }

    private var mBinding: AlarmMissedRepeatLimitDialogBinding? = null

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // As long as this dialog exists, save its state.
        val selectedCount = getLimitFromSelectedRadioButton()
        outState.putInt(ARG_SELECTED_COUNT, selectedCount)
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val prefs: SharedPreferences = getDefaultSharedPreferences(requireContext())
        val typeface = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs))

        var selectedCount = requireArguments().getInt(ARG_SELECTED_COUNT, 0)
        if (savedInstanceState != null) {
            selectedCount = savedInstanceState.getInt(ARG_SELECTED_COUNT, selectedCount)
        }

        mBinding = AlarmMissedRepeatLimitDialogBinding.inflate(layoutInflater)

        for (i in 0 until mBinding!!.repeatLimitRadioGroup.childCount) {
            val child = mBinding!!.repeatLimitRadioGroup.getChildAt(i)
            if (child is RadioButton) {
                child.typeface = typeface
            }
        }

        selectRadioButtonForLimit(selectedCount)

        mBinding!!.repeatLimitRadioGroup.setOnCheckedChangeListener { group, checkedId ->
            setMissedAlarmRepeatLimit()
            dismiss()
        }

        return CustomDialog.create(
            requireContext(),
            null,
            AppCompatResources.getDrawable(requireContext(), R.drawable.ic_repeat),
            getString(R.string.missed_alarm_repeat_limit_title),
            null,
            mBinding!!.root,
            null,
            null,
            getString(android.R.string.cancel),
            null,
            null,
            null,
            null,
            CustomDialog.SoftInputMode.NONE
        )
    }

    override fun onDestroyView() {
        mBinding = null

        super.onDestroyView()
    }

    /**
     * Set the repeat limit.
     */
    private fun setMissedAlarmRepeatLimit() {
        val missedAlarmRepeatLimit = getLimitFromSelectedRadioButton()

        val result = Bundle()
        result.putInt(RESULT_MISSED_REPEAT_LIMIT, missedAlarmRepeatLimit)

        parentFragmentManager.setFragmentResult(REQUEST_KEY, result)
    }

    private fun getLimitFromSelectedRadioButton(): Int {
        val id = mBinding!!.repeatLimitRadioGroup.checkedRadioButtonId
        if (id == R.id.rb_never) {
            return 0
        }
        if (id == R.id.rb_1_time) {
            return 1
        } else if (id == R.id.rb_3_times) {
            return 3
        } else if (id == R.id.rb_5_times) {
            return 5
        } else if (id == R.id.rb_10_times) {
            return 10
        } else {
            // Indefinitely
            return -1
        }
    }

    private fun selectRadioButtonForLimit(limit: Int) {
        val id = when (limit) {
            0 -> R.id.rb_never
            1 -> R.id.rb_1_time
            3 -> R.id.rb_3_times
            5 -> R.id.rb_5_times
            10 -> R.id.rb_10_times
            else -> R.id.rb_indefinitely
        }

        mBinding!!.repeatLimitRadioGroup.check(id)
    }
}
