// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.dialogfragment

import android.annotation.SuppressLint
import android.app.Dialog
import android.content.Context
import android.graphics.Typeface
import android.os.Bundle
import android.text.format.DateFormat
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_TIME_PICKER_STYLE

/**
 * Utility class to show a Material Design time picker dialog.
 */
class MaterialTimePickerDialogFragment {

    companion object {
        const val REQUEST_KEY = "material_time_picker_request_key"
        const val BUNDLE_KEY_HOURS = "material_time_picker_hours"
        const val BUNDLE_KEY_MINUTES = "material_time_picker_minutes"

        /**
         * Displays a dialog to select the hour and minutes and AM/PM for 12-hour mode.
         */
        @JvmStatic
        fun show(context: Context, fragmentManager: FragmentManager, tag: String, initialHour: Int,
                 initialMinute: Int, timePickerStyle: String, alarmFont: Typeface?,
                 generalFont: Typeface) {

            val clockFormat: Int
            val isSystem24Hour = DateFormat.is24HourFormat(context)
            clockFormat = if (isSystem24Hour) TimeFormat.CLOCK_24H else TimeFormat.CLOCK_12H

            val inputMode = if (timePickerStyle == DEFAULT_TIME_PICKER_STYLE)
                MaterialTimePicker.INPUT_MODE_CLOCK
            else
                MaterialTimePicker.INPUT_MODE_KEYBOARD

            val picker = MaterialTimePicker.Builder()
                .setTimeFormat(clockFormat)
                .setInputMode(inputMode)
                .setHour(initialHour)
                .setMinute(initialMinute)
                .build()

            picker.addOnPositiveButtonClickListener { dialog ->
                val result = Bundle()
                result.putInt(BUNDLE_KEY_HOURS, picker.hour)
                result.putInt(BUNDLE_KEY_MINUTES, picker.minute)
                fragmentManager.setFragmentResult(REQUEST_KEY, result)
            }

            picker.viewLifecycleOwnerLiveData.observeForever(object : Observer<LifecycleOwner?> {

                override fun onChanged(owner: LifecycleOwner?) {
                    if (owner != null) {
                        val fonts = PickerFonts(alarmFont, generalFont)
                        setupPicker(picker, fonts)
                        picker.viewLifecycleOwnerLiveData.removeObserver(this)
                    }
                }
            })

            picker.show(fragmentManager, tag)
        }

        /**
         * Holds both alarm and general fonts for convenience.
         */
        private data class PickerFonts(
            val alarm: Typeface?,
            val general: Typeface
        )

        /**
         * Applies fonts and installs listeners on the picker once its view is ready.
         *
         * @param picker the MaterialTimePicker instance
         * @param fonts  the loaded custom fonts
         */
        private fun setupPicker(picker: MaterialTimePicker, fonts: PickerFonts) {
            val root = picker.view
            if (root == null) {
                return
            }

            applyFont(root, fonts.alarm,
                com.google.android.material.R.id.header_title,
                com.google.android.material.R.id.material_timepicker_ok_button,
                com.google.android.material.R.id.material_timepicker_cancel_button
            )

            installClockFaceListener(root, fonts.alarm)
            installModeSwitchListener(picker, fonts)
            installDialogFontListener(picker, fonts.general)
        }

        /**
         * Recursively applies a font to all TextViews inside a view hierarchy,
         * excluding specific view IDs.
         *
         * @param root        the root view to scan
         * @param font        the typeface to apply
         * @param excludedIds view IDs that must not receive the font
         */
        private fun applyFont(root: View?, font: Typeface?, vararg excludedIds: Int) {
            if (font == null || root == null) {
                return
            }

            for (id in excludedIds) {
                if (root.id == id)
                    return
            }

            if (root is TextView) {
                root.typeface = font
            } else if (root is ViewGroup) {
                for (i in 0 until root.childCount) {
                    applyFont(root.getChildAt(i), font, *excludedIds)
                }
            }
        }

        /**
         * Reapplies the alarm font whenever the analog clock face is redrawn.
         *
         * @param root      the picker root view
         * @param alarmFont the font used for clock numbers
         */
        private fun installClockFaceListener(root: View, alarmFont: Typeface?) {
            val clockFace = root.findViewById<View>(com.google.android.material.R.id.material_clock_face)
            if (clockFace == null) {
                return
            }

            clockFace.addOnLayoutChangeListener { view, left, top, right, bottom,
                                                 oldLeft, oldTop, oldRight, oldBottom ->
                applyFont(view, alarmFont)
            }

            if (clockFace is ViewGroup) {
                applyFont(clockFace, alarmFont)
            }
        }

        /**
         * Reapplies fonts when switching between clock mode and keyboard mode.
         *
         * @param picker the MaterialTimePicker instance
         * @param fonts  the loaded custom fonts
         */
        @SuppressLint("ClickableViewAccessibility")
        private fun installModeSwitchListener(picker: MaterialTimePicker, fonts: PickerFonts) {
            val root = picker.view
            if (root == null) {
                return
            }

            val modeButton = root.findViewById<View>(com.google.android.material.R.id.material_timepicker_mode_button)
            if (modeButton == null) {
                return
            }

            modeButton.setOnTouchListener { view, event ->
                if (event.action == MotionEvent.ACTION_UP) {
                    view.postDelayed({
                        val newRoot = picker.view
                        if (newRoot != null) {
                            applyFont(newRoot, fonts.alarm,
                                com.google.android.material.R.id.header_title,
                                com.google.android.material.R.id.material_timepicker_ok_button,
                                com.google.android.material.R.id.material_timepicker_cancel_button
                            )

                            installDialogFontListener(picker, fonts.general)
                        }
                    }, 20L)
                }

                false
            }
        }

        /**
         * Applies the general font to dialog buttons and title when the dialog is shown.
         *
         * @param picker      the MaterialTimePicker instance
         * @param generalFont the font used for dialog UI elements
         */
        private fun installDialogFontListener(picker: MaterialTimePicker, generalFont: Typeface) {
            val dialog = picker.dialog
            if (dialog == null) {
                return
            }

            dialog.setOnShowListener { d ->
                val ids = intArrayOf(com.google.android.material.R.id.material_timepicker_ok_button,
                    com.google.android.material.R.id.material_timepicker_cancel_button,
                    com.google.android.material.R.id.header_title
                )

                for (id in ids) {
                    val view = dialog.findViewById<View>(id)

                    if (view is TextView) {
                        view.typeface = generalFont
                    }
                }
            }
        }
    }
}
