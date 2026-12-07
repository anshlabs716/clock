// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings.custompreference

import android.app.Dialog
import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.util.TypedValue
import android.widget.Button
import android.widget.LinearLayout

import androidx.annotation.DrawableRes
import androidx.appcompat.app.AlertDialog
import androidx.core.util.TypedValueCompat.dpToPx
import androidx.core.widget.TextViewCompat
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.preference.MultiSelectListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat

import com.anshlabs.clock.DeskClockApplication
import com.anshlabs.clock.R
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.DialogMultiListPreferenceCustomBinding
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_ADD_TIME
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_ALARM_FLASH
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_ALARM_VIBRATE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_AUTO_SILENCE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_BACKGROUND_IMAGE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_CRESCENDO_DURATION
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_DELETE_OCCASIONAL_ALARM
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_DELETE_TIMER_AFTER_USE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_DISABLE_DND
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_LOCK
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_MATH_HARDNESS_LEVEL
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_MISSED_ALARM_REPEAT_LIMIT
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_PAUSE_ALARM
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_REMOVE_TIME
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_SCHEDULE_ALARM
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_SNOOZE_DURATION
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TASK
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TIME_ZONE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TIMER_AUTO_SILENCE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TIMER_CRESCENDO_DURATION
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TIMER_FLASH
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TIMER_VIBRATE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TIMER_VIBRATION_PATTERN
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TURN_OFF_MEDIA
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_VIBRATION_PATTERN
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_VOLUME
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_FEATURES_TO_DISPLAY
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_FEATURES_TO_DISPLAY
import com.anshlabs.clock.uicomponents.CustomDialog
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.google.android.material.checkbox.MaterialCheckBox

import java.util.ArrayList
import java.util.Arrays
import java.util.HashSet
import java.util.Objects

/**
 * A dialog fragment that displays the selectable entries of a {@link MultiSelectListPreference} using a custom Material-styled layout.
 *
 * <p>The dialog highlights the currently selected value and updates the associated preference when the user selects a new option.
 * The change listener of the preference is invoked before applying the new value.</p>
 */
class CustomMultiSelectListPreferenceDialogFragment : DialogFragment() {

    private var preference: MultiSelectListPreference? = null

    private val mNewValues: MutableSet<String> = HashSet()

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        outState.putStringArrayList(SAVE_STATE_VALUES, ArrayList(mNewValues))
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val context: Context = requireContext()
        resolvePreferenceIfNeeded()

        val args = requireArguments()
        val key = args.getString(ARG_PREF_KEY)
        val isAlarmFeaturesPref = KEY_ALARM_FEATURES_TO_DISPLAY == key
        val isTimerFeaturesPref = KEY_TIMER_FEATURES_TO_DISPLAY == key
        val isAlarmOrTimerFeaturePref = isAlarmFeaturesPref || isTimerFeaturesPref
        val title: CharSequence? = args.getCharSequence(ARG_TITLE)
        val entries: Array<CharSequence>? = args.getCharSequenceArray(ARG_ENTRIES)
        val entryValues: Array<CharSequence>? = args.getCharSequenceArray(ARG_ENTRY_VALUES)

        mNewValues.clear()

        if (savedInstanceState != null && savedInstanceState.containsKey(SAVE_STATE_VALUES)) {
            // Restoring after screen rotation
            val savedValues = savedInstanceState.getStringArrayList(SAVE_STATE_VALUES)

            if (savedValues != null) {
                mNewValues.addAll(savedValues)
            }
        } else {
            // First opening: take the preference values
            val currentValuesArray = args.getStringArray(ARG_CURRENT_VALUES)

            if (currentValuesArray != null) {
                mNewValues.addAll(Arrays.asList(*currentValuesArray))
            }
        }

        val prefs: SharedPreferences = DeskClockApplication.getDefaultSharedPreferences(context)
        val typeface = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs))

        val binding = DialogMultiListPreferenceCustomBinding.inflate(layoutInflater)

        val checkBoxes: MutableList<MaterialCheckBox> = ArrayList()

        for (i in Objects.requireNonNull(entries)!!.indices) {
            val checkBox = MaterialCheckBox(context)
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)

            val value: String = Objects.requireNonNull(entryValues)!![i].toString()

            checkBox.layoutParams = params
            checkBox.minimumHeight = dpToPx(48f, resources.displayMetrics).toInt()
            checkBox.text = entries!![i]
            checkBox.setPadding(dpToPx(20f, resources.displayMetrics).toInt(), 0, 0, 0)
            checkBox.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            checkBox.typeface = typeface

            if (isAlarmFeaturesPref) {
                val iconResId = getAlarmIconForFeatureValue(value)
                if (iconResId != 0) {
                    checkBox.setCompoundDrawablesRelativeWithIntrinsicBounds(iconResId, 0, 0, 0)
                    checkBox.compoundDrawablePadding = dpToPx(10f, resources.displayMetrics).toInt()
                    TextViewCompat.setCompoundDrawableTintList(checkBox, checkBox.textColors)
                }
            } else if (isTimerFeaturesPref) {
                val iconResId = getTimerIconForFeatureValue(value)
                if (iconResId != 0) {
                    checkBox.setCompoundDrawablesRelativeWithIntrinsicBounds(iconResId, 0, 0, 0)
                    checkBox.compoundDrawablePadding = dpToPx(10f, resources.displayMetrics).toInt()
                    TextViewCompat.setCompoundDrawableTintList(checkBox, checkBox.textColors)
                }
            }

            checkBox.isChecked = mNewValues.contains(value)
            // Prevent the CheckBox animation on the currently selected item when the Dialog opens.
            checkBox.jumpDrawablesToCurrentState()

            checkBox.tag = value

            checkBox.setOnCheckedChangeListener { buttonView, isChecked ->
                if (isChecked) {
                    mNewValues.add(value)
                } else {
                    mNewValues.remove(value)
                }

                updateCheckBoxesState(checkBoxes, isAlarmOrTimerFeaturePref)
            }

            checkBoxes.add(checkBox)
            binding.multiSelectionListOptions.addView(checkBox)
        }

        updateCheckBoxesState(checkBoxes, isAlarmOrTimerFeaturePref)

        val totalItems = Objects.requireNonNull(entries)!!.size
        val neutralText = if (isAlarmOrTimerFeaturePref)
            getString(if (mNewValues.size == totalItems) R.string.uncheck_all else R.string.check_all)
        else
            null

        return CustomDialog.create(
            context,
            null,
            null,
            title,
            null,
            binding.root,
            getString(android.R.string.ok),
            { d, w ->
                if (preference!!.callChangeListener(mNewValues)) {
                    preference!!.setValues(mNewValues)
                }
            },
            getString(android.R.string.cancel),
            null,
            if (isAlarmOrTimerFeaturePref) neutralText else null,
            null,
            { dialog ->
                if (isAlarmOrTimerFeaturePref) {
                    val neutralButton = dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
                    if (neutralButton != null) {
                        neutralButton.setOnClickListener { v ->
                            val allChecked = mNewValues.size == totalItems

                            for (checkBox in checkBoxes) {
                                checkBox.isChecked = !allChecked
                            }
                        }
                    }
                }
            },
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
        if (pref is MultiSelectListPreference) {
            preference = pref
        }
    }

    /**
     * Locks the last checkbox selected to prevent the user from unchecking it, and unlocks all checkboxes if there is more than one.
     */
    private fun updateCheckBoxesState(checkBoxes: List<MaterialCheckBox>, isAlarmOrTimerFeaturePref: Boolean) {
        val isOnlyOneChecked = mNewValues.size == 1

        for (checkBox in checkBoxes) {
            val value = checkBox.tag as String

            if (isAlarmOrTimerFeaturePref) {
                checkBox.isEnabled = true
            } else {
                checkBox.isEnabled = !isOnlyOneChecked || !mNewValues.contains(value)
            }
        }

        if (isAlarmOrTimerFeaturePref && dialog is AlertDialog) {
            val alertDialog = dialog as AlertDialog
            val neutralButton = alertDialog.getButton(AlertDialog.BUTTON_NEUTRAL)

            if (neutralButton != null) {
                if (mNewValues.size == checkBoxes.size) {
                    neutralButton.setText(R.string.uncheck_all)
                } else {
                    neutralButton.setText(R.string.check_all)
                }
            }
        }
    }

    @DrawableRes
    private fun getAlarmIconForFeatureValue(value: String): Int {
        return when (value) {
            VISIBLE_SCHEDULE_ALARM -> R.drawable.ic_calendar_clock
            VISIBLE_PAUSE_ALARM -> R.drawable.ic_alarm_pause
            VISIBLE_TIME_ZONE -> R.drawable.ic_globe_clock
            VISIBLE_ALARM_VIBRATE -> R.drawable.ic_vibrate
            VISIBLE_VIBRATION_PATTERN -> R.drawable.ic_earthquake
            VISIBLE_ALARM_FLASH -> R.drawable.ic_flash
            VISIBLE_DELETE_OCCASIONAL_ALARM -> R.drawable.ic_clear
            VISIBLE_DISABLE_DND -> R.drawable.ic_bedtime_off
            VISIBLE_AUTO_SILENCE -> R.drawable.ic_ringtone_off
            VISIBLE_SNOOZE_DURATION -> R.drawable.ic_snooze
            VISIBLE_MISSED_ALARM_REPEAT_LIMIT -> R.drawable.ic_repeat
            VISIBLE_MATH_HARDNESS_LEVEL -> R.drawable.ic_calculate
            VISIBLE_CRESCENDO_DURATION -> R.drawable.ic_crescendo
            VISIBLE_VOLUME -> R.drawable.ic_volume_up
            VISIBLE_TASK -> R.drawable.ic_task
            VISIBLE_BACKGROUND_IMAGE -> R.drawable.ic_image
            VISIBLE_LOCK -> R.drawable.ic_lock
            else -> 0
        }
    }

    @DrawableRes
    private fun getTimerIconForFeatureValue(value: String): Int {
        return when (value) {
            VISIBLE_ADD_TIME -> R.drawable.ic_more_time
            VISIBLE_REMOVE_TIME -> R.drawable.ic_less_time
            VISIBLE_TIMER_VIBRATE -> R.drawable.ic_vibrate
            VISIBLE_TIMER_VIBRATION_PATTERN -> R.drawable.ic_earthquake
            VISIBLE_TIMER_FLASH -> R.drawable.ic_flash
            VISIBLE_TURN_OFF_MEDIA -> R.drawable.ic_media_off
            VISIBLE_DELETE_TIMER_AFTER_USE -> R.drawable.ic_clear
            VISIBLE_TIMER_AUTO_SILENCE -> R.drawable.ic_ringtone_off
            VISIBLE_TIMER_CRESCENDO_DURATION -> R.drawable.ic_crescendo
            else -> 0
        }
    }

    companion object {
        private const val TAG = "custom_multi_list_pref_dialog"

        private const val ARG_PREF_KEY = "arg_pref_key"
        private const val ARG_TITLE = "title"
        private const val ARG_ENTRIES = "entries"
        private const val ARG_ENTRY_VALUES = "entry_values"
        private const val ARG_CURRENT_VALUES = "current_values"
        private const val SAVE_STATE_VALUES = "save_state_values"

        /**
         * Creates a new instance of {@link CustomMultiSelectListPreferenceDialogFragment} for use
         * in the settings screen, allowing the user to select a value from a list of options.
         *
         * <p>This method extracts all necessary information from the provided
         * {@link MultiSelectListPreference}, including its key, title, entries, entry values,
         * and currently selected value. These details are then passed to the dialog so it
         * can display the correct options and highlight the active selection.</p>
         *
         * @param pref The {@link MultiSelectListPreference} associated with this dialog.
         *             Its configuration and current value will be used to initialize the dialog.
         * @return A fully configured instance of {@link CustomMultiSelectListPreferenceDialogFragment} ready to be displayed.
         */
        @JvmStatic
        fun newInstance(pref: MultiSelectListPreference): CustomMultiSelectListPreferenceDialogFragment {
            val args = Bundle()
            args.putString(ARG_PREF_KEY, pref.key)
            args.putCharSequence(ARG_TITLE, pref.title)
            args.putCharSequenceArray(ARG_ENTRIES, pref.entries)
            args.putCharSequenceArray(ARG_ENTRY_VALUES, pref.entryValues)
            args.putStringArray(ARG_CURRENT_VALUES, pref.values.toTypedArray())

            val frag = CustomMultiSelectListPreferenceDialogFragment()
            frag.arguments = args
            return frag
        }

        /**
         * Displays {@link CustomMultiSelectListPreferenceDialogFragment}.
         */
        @JvmStatic
        fun show(manager: FragmentManager, fragment: CustomMultiSelectListPreferenceDialogFragment) {
            Utils.showDialogFragment(manager, fragment, TAG)
        }
    }
}
