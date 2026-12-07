// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings.custompreference

import android.annotation.SuppressLint
import android.app.Dialog
import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.LinearLayout
import android.widget.RadioGroup

import androidx.core.util.TypedValueCompat.dpToPx
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat

import com.anshlabs.clock.DeskClockApplication
import com.anshlabs.clock.R
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.google.android.material.radiobutton.MaterialRadioButton

import java.util.Objects

/**
 * A dialog fragment that displays the selectable entries of a
 * {@link ListPreference} using a custom Material-styled layout.
 *
 * <p>The dialog highlights the currently selected value and updates the
 * associated preference when the user selects a new option. The change
 * listener of the preference is invoked before applying the new value.</p>
 */
class CustomListPreferenceDialogFragment : DialogFragment() {

    private var preference: ListPreference? = null

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val context: Context = requireContext()

        resolvePreferenceIfNeeded()

        val args = requireArguments()
        val title: CharSequence? = args.getCharSequence(ARG_TITLE)
        val entries: Array<CharSequence>? = args.getCharSequenceArray(ARG_ENTRIES)
        val entryValues: Array<CharSequence>? = args.getCharSequenceArray(ARG_ENTRY_VALUES)
        val currentValue = args.getString(ARG_CURRENT_VALUE)

        val prefs: SharedPreferences = DeskClockApplication.getDefaultSharedPreferences(context)
        val typeface = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs))

        @SuppressLint("InflateParams")
        val listView: View = layoutInflater.inflate(R.layout.dialog_list_preference_custom, null)

        val radioGroup = listView.findViewById<View>(R.id.list_options) as RadioGroup

        var currentIndex = -1
        for (i in Objects.requireNonNull(entryValues)!!.indices) {
            if (entryValues!![i] == currentValue) {
                currentIndex = i
                break
            }
        }

        for (i in Objects.requireNonNull(entries)!!.indices) {
            val radioButton = MaterialRadioButton(context)
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            radioButton.layoutParams = params
            radioButton.text = entries!![i]
            radioButton.tag = i
            radioButton.setPadding(dpToPx(20f, resources.displayMetrics).toInt(), 0, 0, 0)
            radioButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            radioButton.minimumHeight = dpToPx(48f, resources.displayMetrics).toInt()
            radioButton.typeface = typeface

            if (i == currentIndex) {
                radioButton.isChecked = true
                // Prevent the RadioButton animation on the currently selected item when the Dialog opens.
                radioButton.jumpDrawablesToCurrentState()
            }

            radioButton.setOnClickListener { v ->
                val index = v.tag as Int
                val newValue = entryValues!![index].toString()

                if (preference!!.callChangeListener(newValue)) {
                    preference!!.setValue(newValue)
                }

                dismiss()
            }

            radioGroup.addView(radioButton)
        }

        return CustomDialog.create(
            context,
            null,
            null,
            title,
            null,
            listView,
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

    override fun onDestroy() {
        preference = null

        super.onDestroy()
    }

    private fun resolvePreferenceIfNeeded() {
        if (preference != null) {
            return
        }

        val key = requireArguments().getString(ARG_PREF_KEY)
        val parent: Fragment? = parentFragment
        if (parent !is PreferenceFragmentCompat || key == null) {
            return
        }

        val pref = parent.findPreference<Preference>(key)
        if (pref is ListPreference) {
            preference = pref
        }
    }

    companion object {
        private const val TAG = "custom_list_pref_dialog"

        private const val ARG_PREF_KEY = "arg_pref_key"
        private const val ARG_TITLE = "title"
        private const val ARG_ENTRIES = "entries"
        private const val ARG_ENTRY_VALUES = "entry_values"
        private const val ARG_CURRENT_VALUE = "current_value"

        /**
         * Creates a new instance of {@link CustomListPreferenceDialogFragment} for use
         * in the settings screen, allowing the user to select a value from a list of options.
         *
         * <p>This method extracts all necessary information from the provided
         * {@link ListPreference}, including its key, title, entries, entry values,
         * and currently selected value. These details are then passed to the dialog so it
         * can display the correct options and highlight the active selection.</p>
         *
         * @param pref The {@link ListPreference} associated with this dialog.
         *             Its configuration and current value will be used to initialize
         *             the dialog.
         * @return A fully configured instance of {@link CustomListPreferenceDialogFragment}
         * ready to be displayed.
         */
        @JvmStatic
        fun newInstance(pref: ListPreference): CustomListPreferenceDialogFragment {
            val args = Bundle()
            args.putString(ARG_PREF_KEY, pref.key)
            args.putCharSequence(ARG_TITLE, pref.title)
            args.putCharSequenceArray(ARG_ENTRIES, pref.entries)
            args.putCharSequenceArray(ARG_ENTRY_VALUES, pref.entryValues)
            args.putString(ARG_CURRENT_VALUE, pref.value)

            val frag = CustomListPreferenceDialogFragment()
            frag.arguments = args
            return frag
        }

        /**
         * Displays {@link CustomListPreferenceDialogFragment}.
         */
        @JvmStatic
        fun show(manager: FragmentManager, fragment: CustomListPreferenceDialogFragment) {
            Utils.showDialogFragment(manager, fragment, TAG)
        }
    }
}
