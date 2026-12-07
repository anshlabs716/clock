// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.timer

import android.content.Context
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.NumberPicker

import com.anshlabs.clock.DeskClockApplication.Companion.getDefaultSharedPreferences
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.databinding.TimerSpinnerSetupViewBinding
import com.anshlabs.clock.utils.ThemeUtils

/**
 * Custom component to display a time selection view using spinners used when creating timers.
 */
class CustomTimerSpinnerSetupView(context: Context, attrs: AttributeSet?) : LinearLayout(context, attrs) {

    private val mBinding: TimerSpinnerSetupViewBinding

    @JvmField
    var mOnValueChangeListener: OnValueChangeListener? = null

    init {
        val prefs = getDefaultSharedPreferences(context)
        val typeFace = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs))

        mBinding = TimerSpinnerSetupViewBinding.inflate(LayoutInflater.from(context), this, true)

        mBinding.hourTitle.setTypeface(typeFace)
        mBinding.minuteTitle.setTypeface(typeFace)
        mBinding.secondTitle.setTypeface(typeFace)

        setupCustomSpinnerDurationPicker()
    }

    private fun setupCustomSpinnerDurationPicker() {
        mBinding.hourPicker.minValue = 0
        mBinding.hourPicker.maxValue = 99

        mBinding.minutePicker.minValue = 0
        mBinding.minutePicker.maxValue = 99

        mBinding.secondPicker.minValue = 0
        mBinding.secondPicker.maxValue = 99

        val listener = NumberPicker.OnValueChangeListener { picker, oldVal, newVal ->
            picker.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            if (mOnValueChangeListener != null) {
                mOnValueChangeListener!!.onValueChange()
            }
        }

        mBinding.hourPicker.setOnValueChangedListener(listener)
        mBinding.minutePicker.setOnValueChangedListener(listener)
        mBinding.secondPicker.setOnValueChangedListener(listener)
    }

    fun setValue(value: DurationObject) {
        mBinding.hourPicker.value = value.hour
        mBinding.minutePicker.value = value.minute
        mBinding.secondPicker.value = value.second
    }

    fun reset() {
        setValue(DurationObject(0, 0, 0))
    }

    fun getValue(): DurationObject {
        return DurationObject(mBinding.hourPicker.value, mBinding.minutePicker.value, mBinding.secondPicker.value)
    }

    fun setOnChangeListener(onValueChangeListener: OnValueChangeListener?) {
        mOnValueChangeListener = onValueChangeListener
    }

    fun interface OnValueChangeListener {
        fun onValueChange()
    }

    data class DurationObject(val hour: Int, val minute: Int, val second: Int) {
        fun toMillis(): Long {
            return (((hour * 60L) + minute) * 60 + second) * 1000
        }
    }
}
