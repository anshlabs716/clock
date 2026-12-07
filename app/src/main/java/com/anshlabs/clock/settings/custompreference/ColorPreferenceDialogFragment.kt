// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings.custompreference

import android.app.Dialog
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Typeface
import android.os.Bundle
import android.widget.EditText

import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat

import com.anshlabs.clock.DeskClockApplication
import com.anshlabs.clock.R
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_BATTERY_COLOR_PICKER
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_CLOCK_COLOR_PICKER
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_DATE_COLOR_PICKER
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_NEXT_ALARM_COLOR_PICKER
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.rarepebble.colorpicker.ColorPickerView

/**
 * DialogFragment related to the {@link ColorPickerPreference} that allows a custom font
 * to be displayed in the dialog box.
 */
class ColorPreferenceDialogFragment : DialogFragment() {

    private var preference: ColorPickerPreference? = null

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val context: Context = requireContext()

        resolvePreferenceIfNeeded()

        val colorPickerView = getColorPickerView(context)

        val prefs: SharedPreferences = DeskClockApplication.getDefaultSharedPreferences(context)
        val typeface = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs))
        val hexEdit = colorPickerView.findViewById<EditText>(com.rarepebble.colorpicker.R.id.hexEdit)

        if (hexEdit != null && typeface != null) {
            hexEdit.typeface = typeface
            ThemeUtils.disableAutofill(hexEdit)
        }

        return CustomDialog.create(
            context,
            null,
            null,
            preference!!.title,
            null,
            colorPickerView,
            getString(android.R.string.ok),
            { d, w ->
                val color = colorPickerView.color
                if (preference!!.callChangeListener(color)) {
                    preference!!.setColor(color)
                }
            },
            getString(android.R.string.cancel),
            null,
            getString(R.string.label_default),
            { d, w ->
                if (preference!!.callChangeListener(null)) {
                    preference!!.setColor(null)
                }
            },
            null,
            CustomDialog.SoftInputMode.NONE
        )
    }

    override fun onDestroy() {
        preference = null

        super.onDestroy()
    }

    private fun getColorPickerView(context: Context): ColorPickerView {
        val colorPickerView = ColorPickerView(context)

        colorPickerView.setColor(preference!!.color)

        // Don't display transparency for the screensaver color settings, as this has no effect.
        colorPickerView.showAlpha(preference!!.key != KEY_SCREENSAVER_CLOCK_COLOR_PICKER
            && preference!!.key != KEY_SCREENSAVER_BATTERY_COLOR_PICKER
            && preference!!.key != KEY_SCREENSAVER_DATE_COLOR_PICKER
            && preference!!.key != KEY_SCREENSAVER_NEXT_ALARM_COLOR_PICKER)

        colorPickerView.showHex(true)

        colorPickerView.showPreview(true)

        return colorPickerView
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
        if (pref is ColorPickerPreference) {
            preference = pref
        }
    }

    companion object {
        /**
         * The tag that identifies instances of ColorPreferenceDialogFragment in the fragment manager.
         */
        private const val TAG = "color_picker_dialog"

        private const val ARG_PREF_KEY = "arg_pref_key"

        @JvmStatic
        fun newInstance(pref: ColorPickerPreference): ColorPreferenceDialogFragment {
            val args = Bundle()
            args.putString(ARG_PREF_KEY, pref.key)

            val frag = ColorPreferenceDialogFragment()
            frag.arguments = args
            return frag
        }

        /**
         * Displays {@link ColorPreferenceDialogFragment}.
         */
        @JvmStatic
        fun show(manager: FragmentManager, fragment: ColorPreferenceDialogFragment) {
            Utils.showDialogFragment(manager, fragment, TAG)
        }
    }
}
