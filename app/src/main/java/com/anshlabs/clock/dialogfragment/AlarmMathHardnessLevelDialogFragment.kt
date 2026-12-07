// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.dialogfragment

import android.app.Dialog
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Typeface
import android.os.Bundle
import android.widget.RadioButton
import androidx.appcompat.content.res.AppCompatResources
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import com.anshlabs.clock.DeskClockApplication.Companion.getDefaultSharedPreferences
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_MATH_HARDNESS_LEVEL
import com.anshlabs.clock.R
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.AlarmMathHardnessLevelDialogBinding
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils

class AlarmMathHardnessLevelDialogFragment : DialogFragment() {

    companion object {
        /**
         * The tag that identifies instances of [AlarmMathHardnessLevelDialogFragment] in the fragment manager.
         */
        private const val TAG = "math_hardness_dialog"

        private const val ARG_PREF_KEY = "arg_pref_key"
        const val REQUEST_KEY = "math_hardness_level_request_key"
        const val RESULT_MATH_HARDNESS_LEVEL = "result_math_hardness_level"
        const val RESULT_PREF_KEY = "result_pref_key"
        private const val MATH_HARDNESS_LEVEL = "math_hardness_level"

        /**
         * Creates a new instance of [AlarmMathHardnessLevelDialogFragment] for use in the settings screen,
         * allowing the user to choose a math hardness.
         *
         * @param key               The shared preference key used to identify the setting.
         * @param mathHardnessLevel The currently selected math hardness key, which will be preselected in the dialog.
         * @return A configured instance of [AlarmMathHardnessLevelDialogFragment].
         */
        @JvmStatic
        fun newInstance(key: String, mathHardnessLevel: String): AlarmMathHardnessLevelDialogFragment {
            val args = Bundle()
            args.putString(ARG_PREF_KEY, key)
            args.putString(MATH_HARDNESS_LEVEL, mathHardnessLevel)

            val frag = AlarmMathHardnessLevelDialogFragment()
            frag.arguments = args
            return frag
        }

        /**
         * Creates a new instance of [AlarmMathHardnessLevelDialogFragment] for use in the alarm editing panel,
         * where the math hardness is configured for a specific alarm.
         *
         * @param mathHardnessLevel The math hardness.
         */
        @JvmStatic
        fun newInstance(mathHardnessLevel: String): AlarmMathHardnessLevelDialogFragment {
            val args = Bundle()

            args.putString(MATH_HARDNESS_LEVEL, mathHardnessLevel)

            val fragment = AlarmMathHardnessLevelDialogFragment()
            fragment.arguments = args
            return fragment
        }

        /**
         * Displays [AlarmMathHardnessLevelDialogFragment].
         */
        @JvmStatic
        fun show(manager: FragmentManager, fragment: AlarmMathHardnessLevelDialogFragment) {
            Utils.showDialogFragment(manager, fragment, TAG)
        }
    }

    @JvmField
    var mBinding: AlarmMathHardnessLevelDialogBinding? = null

    private var mPrefKey: String? = null
    private var mSelectedMathHardnessLevelKey: String? = null

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(MATH_HARDNESS_LEVEL, mSelectedMathHardnessLevelKey)
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val context: Context = requireContext()
        val prefs: SharedPreferences = getDefaultSharedPreferences(context)
        val typeface = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs))

        val args = requireArguments()

        mPrefKey = args.getString(ARG_PREF_KEY, null)

        mSelectedMathHardnessLevelKey = args.getString(MATH_HARDNESS_LEVEL, DEFAULT_MATH_HARDNESS_LEVEL)
        if (savedInstanceState != null) {
            mSelectedMathHardnessLevelKey = savedInstanceState.getString(MATH_HARDNESS_LEVEL, mSelectedMathHardnessLevelKey)
        }

        mBinding = AlarmMathHardnessLevelDialogBinding.inflate(layoutInflater)

        val buttons = arrayOf(
            mBinding!!.mathHardnessLevelOff, mBinding!!.mathHardnessLevelEasy, mBinding!!.mathHardnessLevelNormal, mBinding!!.mathHardnessLevelHard
        )

        val values = context.resources.getStringArray(R.array.math_hardness_level_values)

        for (i in buttons.indices) {
            buttons[i].tag = values[i]
            buttons[i].typeface = typeface

            if (values[i] == mSelectedMathHardnessLevelKey) {
                buttons[i].isChecked = true
            }
        }

        mBinding!!.mathHardnessLevelRadioGroup.setOnCheckedChangeListener { group, checkedId ->
            val rb = group.findViewById<RadioButton>(checkedId)
            if (rb != null) {
                mSelectedMathHardnessLevelKey = rb.tag as String?
                saveMathHardnessLevel(mSelectedMathHardnessLevelKey!!)
                dismiss()
            }
        }

        return CustomDialog.create(
            context,
            null,
            if (mPrefKey != null) null else AppCompatResources.getDrawable(requireContext(), R.drawable.ic_calculate),
            getString(R.string.math_hardness_level_title),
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
     * Saves the selected math hardness level by posting a fragment result.
     *
     * @param mathHardnessLevel The selected math mission hardness.
     */
    private fun saveMathHardnessLevel(mathHardnessLevel: String) {
        val result = Bundle()
        result.putString(RESULT_MATH_HARDNESS_LEVEL, mathHardnessLevel)

        if (mPrefKey != null) {
            result.putString(RESULT_PREF_KEY, mPrefKey)
        }

        parentFragmentManager.setFragmentResult(REQUEST_KEY, result)
    }
}
