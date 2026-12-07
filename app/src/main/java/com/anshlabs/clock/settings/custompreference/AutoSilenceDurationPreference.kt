// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings.custompreference

import android.content.Context
import android.util.AttributeSet

import androidx.preference.DialogPreference

import com.anshlabs.clock.R
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_AUTO_SILENCE_DURATION
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_TIMER_AUTO_SILENCE_DURATION
import com.anshlabs.clock.settings.PreferencesDefaultValues.TIMEOUT_END_OF_RINGTONE
import com.anshlabs.clock.settings.PreferencesDefaultValues.TIMEOUT_NEVER
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_AUTO_SILENCE_DURATION

class AutoSilenceDurationPreference(context: Context, attrs: AttributeSet?) :
    DialogPreference(context, attrs) {

    /**
     * Constructs a new AutoSilenceDurationPreference instance, used to manage user preferences
     * related to auto silence duration.
     *
     * @param context The application context in which this preference is used.
     * @param attrs   The attribute set from XML that may include custom parameters.
     */
    init {
        isPersistent = true
    }

    override fun getSummary(): CharSequence {
        val duration = getAutoSilenceDuration()

        if (duration == TIMEOUT_END_OF_RINGTONE) {
            return context.getString(R.string.auto_silence_end_of_ringtone)
        } else if (duration == TIMEOUT_NEVER) {
            return context.getString(R.string.label_never)
        }

        val m = duration / 60
        val s = duration % 60

        return if (m > 0 && s > 0) {
            val minutesString = context.resources.getQuantityString(R.plurals.minutes, m, m)
            val secondsString = context.resources.getQuantityString(R.plurals.seconds, s, s)
            String.format("%s %s", minutesString, secondsString)
        } else if (m > 0) {
            context.resources.getQuantityString(R.plurals.minutes, m, m)
        } else {
            context.resources.getQuantityString(R.plurals.seconds, s, s)
        }
    }

    /**
     * Returns the currently persisted auto silence duration
     * For alarms : in minutes.
     * For timers : in seconds.
     *
     * @return The auto silence duration, or none if no value has been previously persisted.
     */
    fun getAutoSilenceDuration(): Int {
        return getPersistedInt(
            if (isForTimer())
                DEFAULT_TIMER_AUTO_SILENCE_DURATION
            else
                DEFAULT_AUTO_SILENCE_DURATION)
    }

    /**
     * @return {@code true} if this preference is for timers; {@code false} if it is for alarms.
     */
    fun isForTimer(): Boolean {
        return key == KEY_TIMER_AUTO_SILENCE_DURATION
    }

    /**
     * Persists the auto silence duration.
     *
     * @param duration Duration in seconds (for timers) or minutes (for alarms).
     */
    fun setAutoSilenceDuration(duration: Int) {
        persistInt(duration)
        notifyChanged()
    }
}
