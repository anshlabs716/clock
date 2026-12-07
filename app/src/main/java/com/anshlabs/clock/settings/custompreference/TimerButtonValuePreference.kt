// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings.custompreference

import android.content.Context
import android.util.AttributeSet

import androidx.preference.DialogPreference

import com.anshlabs.clock.R
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_TIMER_TIME_BUTTON_VALUE

class TimerButtonValuePreference(context: Context, attrs: AttributeSet?) :
    DialogPreference(context, attrs) {

    init {
        isPersistent = true
    }

    override fun getSummary(): CharSequence {
        val value = getButtonValue()

        val m = value / 60
        val s = value % 60

        return if (m > 0 && s > 0) {
            val hoursString = context.resources.getQuantityString(R.plurals.minutes, m, m)
            val secondString = context.resources.getQuantityString(R.plurals.seconds, s, s)
            String.format("%s %s", hoursString, secondString)
        } else if (m == 60) {
            context.resources.getQuantityString(R.plurals.hours, 1, 1)
        } else if (m > 0) {
            context.resources.getQuantityString(R.plurals.minutes, m, m)
        } else {
            context.resources.getQuantityString(R.plurals.seconds, s, s)
        }
    }

    fun getButtonValue(): Int {
        return getPersistedInt(DEFAULT_TIMER_TIME_BUTTON_VALUE)
    }

    fun setButtonValue(minutes: Int) {
        persistInt(minutes)
        notifyChanged()
    }
}
