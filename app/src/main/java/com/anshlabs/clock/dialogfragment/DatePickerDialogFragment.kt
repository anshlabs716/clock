// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.dialogfragment

import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.core.util.Pair
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import com.anshlabs.clock.R
import com.anshlabs.clock.events.Events
import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_DATE_PICKER_STYLE
import com.anshlabs.clock.settings.PreferencesDefaultValues.SPINNER_DATE_PICKER_STYLE
import com.anshlabs.clock.uicomponents.RepeatingDayDecorator
import com.anshlabs.clock.utils.ThemeUtils
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointForward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.textfield.TextInputLayout
import java.util.Calendar
import java.util.TimeZone

class DatePickerDialogFragment {

    companion object {
        const val TAG_DATE_PICKER = "DatePickerDialog"
        const val TAG_DATE_RANGE_PICKER = "DateRangePickerDialog"

        @JvmStatic
        fun show(fragmentManager: FragmentManager, alarm: Alarm, datePickerStyle: String,
                 firstDayOfWeek: Int, generalFont: Typeface, listener: OnDateSelectedListener) {

            if (datePickerStyle == SPINNER_DATE_PICKER_STYLE) {
                showSpinnerDatePicker(fragmentManager, alarm)
            } else {
                showMaterialDatePicker(fragmentManager, alarm, datePickerStyle, firstDayOfWeek, generalFont, listener)
            }
        }

        private fun showSpinnerDatePicker(fragmentManager: FragmentManager, alarm: Alarm) {
            if (fragmentManager.findFragmentByTag(SpinnerDatePickerDialogFragment.TAG) != null) {
                return
            }

            Events.sendAlarmEvent(R.string.action_set_date, R.string.label_deskclock)

            val now = Calendar.getInstance(alarm.getTimeZone())
            val selectionDate = now.clone() as Calendar
            val minDate = now.clone() as Calendar

            // Date selection and minimum date to display
            val timePassed = alarm.isTimeBeforeOrEqual(now)
            val isTomorrow = alarm.isTomorrow(now)

            // Date not specified
            if (!alarm.isSpecifiedDate()) {
                // Case 1: today or tomorrow depending on isTomorrow()
                if (isTomorrow) {
                    selectionDate.add(Calendar.DAY_OF_MONTH, 1)
                    minDate.add(Calendar.DAY_OF_MONTH, 1)
                }
                // else: keep today as selection and minDate
            } else {
                // Alarm has specified date
                if (alarm.isDateInThePast() || alarm.isScheduledForToday(now)) {
                    // Case 2.1: date in the past or today
                    if (timePassed) {
                        selectionDate.add(Calendar.DAY_OF_MONTH, 1)
                        minDate.add(Calendar.DAY_OF_MONTH, 1)
                    }
                    // else: today is valid
                } else {
                    // Case 2.2: future date
                    selectionDate.set(alarm.year, alarm.month, alarm.day)

                    if (timePassed) {
                        minDate.add(Calendar.DAY_OF_MONTH, 1)
                    }
                }
            }

            val fragment = SpinnerDatePickerDialogFragment.newInstance(
                minDate.timeInMillis,
                selectionDate.get(Calendar.YEAR),
                selectionDate.get(Calendar.MONTH),
                selectionDate.get(Calendar.DAY_OF_MONTH)
            )

            SpinnerDatePickerDialogFragment.show(fragmentManager, fragment)
        }

        private fun showMaterialDatePicker(fragmentManager: FragmentManager, alarm: Alarm,
                                           datePickerStyle: String, firstDayOfWeek: Int, generalFont: Typeface?,
                                           listener: OnDateSelectedListener?) {

            if (fragmentManager.findFragmentByTag(TAG_DATE_PICKER) != null) {
                return
            }

            Events.sendAlarmEvent(R.string.action_set_date, R.string.label_deskclock)

            val builder: MaterialDatePicker.Builder<Long> = MaterialDatePicker.Builder.datePicker()

            // Set date picker style
            builder.setInputMode(if (datePickerStyle == DEFAULT_DATE_PICKER_STYLE)
                MaterialDatePicker.INPUT_MODE_CALENDAR
            else
                MaterialDatePicker.INPUT_MODE_TEXT)

            val now = Calendar.getInstance(alarm.getTimeZone())
            val selectionDate = now.clone() as Calendar

            // Date selection
            val timePassed = alarm.isTimeBeforeOrEqual(now)

            // Date not specified
            if (!alarm.isSpecifiedDate()) {
                // Case 1: today or tomorrow depending on isTomorrow()
                if (alarm.isTomorrow(now)) {
                    selectionDate.add(Calendar.DAY_OF_MONTH, 1)
                }
            } else {
                // Alarm has specified date
                if (alarm.isDateInThePast() || alarm.isScheduledForToday(now)) {
                    // Case 2.1: Date in the past or today's date
                    if (timePassed) {
                        selectionDate.add(Calendar.DAY_OF_MONTH, 1)
                    }
                } else {
                    // Case 2.2: Date in the future
                    selectionDate.set(alarm.year, alarm.month, alarm.day)
                }
            }

            val utcNow = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
            utcNow.clear()
            utcNow.set(
                now.get(Calendar.YEAR),
                now.get(Calendar.MONTH),
                now.get(Calendar.DAY_OF_MONTH)
            )

            val utcSelection = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
            utcSelection.clear()
            utcSelection.set(
                selectionDate.get(Calendar.YEAR),
                selectionDate.get(Calendar.MONTH),
                selectionDate.get(Calendar.DAY_OF_MONTH)
            )

            val constraintsBuilder = CalendarConstraints.Builder()

            // Respect the "Start week on" setting or use the device's regional settings if the setting has never been changed
            constraintsBuilder.setFirstDayOfWeek(firstDayOfWeek)

            // Prevents navigation to past months
            constraintsBuilder.setStart(utcNow.timeInMillis)

            val minAllowedTimestamp: Long
            if (timePassed) {
                // The time has passed : "Today" is invalid, is must be set to "Tomorrow"
                val utcTomorrow = utcNow.clone() as Calendar
                utcTomorrow.add(Calendar.DAY_OF_MONTH, 1)
                minAllowedTimestamp = utcTomorrow.timeInMillis
            } else {
                // The time hasn't passed: "Today" is still valid
                minAllowedTimestamp = utcNow.timeInMillis
            }

            // Set validator depending on whether the alarm time has passed or not
            constraintsBuilder.setValidator(DateValidatorPointForward.from(minAllowedTimestamp))

            builder.setSelection(utcSelection.timeInMillis)
            builder.setCalendarConstraints(constraintsBuilder.build())

            val materialDatePicker: MaterialDatePicker<Long> = builder.build()

            applyCustomFontToDatePicker(materialDatePicker, generalFont)

            materialDatePicker.show(fragmentManager, TAG_DATE_PICKER)

            materialDatePicker.addOnPositiveButtonClickListener { selection ->
                // Selection contains the selected date as a timestamp (long)
                val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
                calendar.timeInMillis = selection

                val year = calendar.get(Calendar.YEAR)
                val month = calendar.get(Calendar.MONTH)
                val dayOfMonth = calendar.get(Calendar.DAY_OF_MONTH)

                if (listener != null) {
                    listener.onDateSet(year, month, dayOfMonth)
                }
            }
        }

        @JvmStatic
        fun showMaterialDateRangePicker(fragmentManager: FragmentManager, alarm: Alarm, firstDayOfWeek: Int,
                                        generalFont: Typeface?, listener: OnDateRangeSelectedListener) {

            if (fragmentManager.findFragmentByTag(TAG_DATE_RANGE_PICKER) != null) {
                return
            }

            val builder: MaterialDatePicker.Builder<Pair<Long, Long>> = MaterialDatePicker.Builder.dateRangePicker()

            builder.setTheme(R.style.AppMaterialCalendarTheme)

            val now = Calendar.getInstance(alarm.getTimeZone())
            val timePassed = alarm.isTimeBeforeOrEqual(now)

            val utcNow = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
            utcNow.clear()
            utcNow.set(
                now.get(Calendar.YEAR),
                now.get(Calendar.MONTH),
                now.get(Calendar.DAY_OF_MONTH)
            )

            val constraintsBuilder = CalendarConstraints.Builder()

            // Respect the "Start week on" setting or use the device's regional settings if the setting has never been changed.
            constraintsBuilder.setFirstDayOfWeek(firstDayOfWeek)

            val minAllowedTimestamp: Long
            if (timePassed) {
                // The time has passed : "Today" is invalid, is must be set to "Tomorrow".
                val utcTomorrow = utcNow.clone() as Calendar
                utcTomorrow.add(Calendar.DAY_OF_MONTH, 1)
                minAllowedTimestamp = utcTomorrow.timeInMillis
            } else {
                // The time hasn't passed: "Today" is still valid.
                minAllowedTimestamp = utcNow.timeInMillis
            }

            // If a pause is already in progress (started yesterday or earlier), the validator must approve it to prevent
            // the selection screen from crashing.
            var validatorMin = minAllowedTimestamp
            if (alarm.pauseStartDate > 0 && alarm.pauseStartDate < minAllowedTimestamp) {
                validatorMin = alarm.pauseStartDate
            }

            constraintsBuilder.setStart(validatorMin)
            constraintsBuilder.setValidator(DateValidatorPointForward.from(validatorMin))

            // Apply the selection, if there is one.
            if (alarm.isPauseSet()) {
                builder.setSelection(Pair(alarm.pauseStartDate, alarm.pauseEndDate))
            }

            builder.setCalendarConstraints(constraintsBuilder.build())

            builder.setDayViewDecorator(RepeatingDayDecorator(alarm.daysOfWeek!!.getBits()))

            val materialDatePicker: MaterialDatePicker<Pair<Long, Long>> = builder.build()

            applyCustomFontToDatePicker(materialDatePicker, generalFont)

            materialDatePicker.addOnPositiveButtonClickListener { selection ->
                if (selection.first != null && selection.second != null) {
                    listener.onDateRangeSet(selection.first, selection.second)
                }
            }

            materialDatePicker.show(fragmentManager, TAG_DATE_RANGE_PICKER)
        }

        private fun applyCustomFontToDatePicker(picker: MaterialDatePicker<*>, generalFont: Typeface?) {
            picker.viewLifecycleOwnerLiveData.observeForever(object : Observer<LifecycleOwner?> {
                override fun onChanged(owner: LifecycleOwner?) {
                    if (owner == null) {
                        return
                    }

                    val root: View? = picker.view
                    if (root == null) {
                        return
                    }

                    picker.childFragmentManager.registerFragmentLifecycleCallbacks(
                        object : FragmentManager.FragmentLifecycleCallbacks() {
                            override fun onFragmentViewCreated(fm: FragmentManager, f: Fragment, v: View,
                                                               savedInstanceState: Bundle?) {

                                super.onFragmentViewCreated(fm, f, v, savedInstanceState)

                                if (generalFont != null) {
                                    ThemeUtils.applyFontToTextViews(v, generalFont)
                                }

                                val textInputLayoutIds = intArrayOf(
                                    com.google.android.material.R.id.mtrl_picker_text_input_date,
                                    com.google.android.material.R.id.mtrl_picker_text_input_range_start,
                                    com.google.android.material.R.id.mtrl_picker_text_input_range_end
                                )

                                for (id in textInputLayoutIds) {
                                    val textInputLayout = v.findViewById<TextInputLayout>(id)

                                    if (textInputLayout != null) {
                                        if (generalFont != null) {
                                            textInputLayout.typeface = generalFont
                                        }

                                        val editText = textInputLayout.editText
                                        if (editText != null) {
                                            ThemeUtils.disableAutofill(editText)
                                        }
                                    }
                                }
                            }
                        },
                        true
                    )

                    if (generalFont == null) {
                        picker.viewLifecycleOwnerLiveData.removeObserver(this)
                        return
                    }

                    val textViewIds = intArrayOf(
                        com.google.android.material.R.id.confirm_button,
                        com.google.android.material.R.id.cancel_button,
                        com.google.android.material.R.id.mtrl_picker_title_text,
                        com.google.android.material.R.id.mtrl_picker_header_selection_text
                    )

                    for (id in textViewIds) {
                        val textView = root.findViewById<TextView>(id)
                        if (textView != null) {
                            textView.typeface = generalFont
                        }
                    }

                    // Unsubscribe
                    picker.viewLifecycleOwnerLiveData.removeObserver(this)
                }
            })
        }
    }

    fun interface OnDateSelectedListener {
        @SuppressWarnings("unused")
        fun onDateSet(year: Int, month: Int, day: Int)
    }

    fun interface OnDateRangeSelectedListener {
        fun onDateRangeSet(startDateUtc: Long, endDateUtc: Long)
    }
}
