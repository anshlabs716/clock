// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings.custompreference

import android.content.Context
import android.util.AttributeSet

import androidx.preference.DialogPreference

import com.anshlabs.clock.R
import com.anshlabs.clock.settings.PreferencesDefaultValues.ALARM_SNOOZE_DURATION_DISABLED
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_ALARM_SNOOZE_DURATION
import com.anshlabs.clock.utils.AlarmUtils

/**
 * A custom {@link DialogPreference} that allows users to select the snooze duration for alarms.
 * <p>
 * This preference stores the snooze duration in minutes using Android's SharedPreferences system.
 * When shown in the preferences UI, it opens a custom dialog where the user can input hours and minutes.
 * </p>
 */
class AlarmSnoozeDurationPreference(context: Context, attrs: AttributeSet?) :
    DialogPreference(context, attrs) {

    /**
     * Constructs a new AlarmSnoozeDurationPreference instance, used to manage user preferences
     * related to alarm snooze duration.
     *
     * @param context The application context in which this preference is used.
     * @param attrs   The attribute set from XML that may include custom parameters.
     */
    init {
        isPersistent = true
    }

    override fun getSummary(): CharSequence {
        return if (getSnoozeDuration() == ALARM_SNOOZE_DURATION_DISABLED) {
            context.getString(R.string.snooze_duration_none)
        } else {
            AlarmUtils.getSnoozeText(context, getSnoozeDuration(), false)
        }
    }

    /**
     * Returns the currently persisted snooze delay duration in minutes.
     *
     * @return The snooze delay in minutes, or 10 if no value has been previously persisted.
     */
    fun getSnoozeDuration(): Int {
        return getPersistedInt(DEFAULT_ALARM_SNOOZE_DURATION)
    }

    /**
     * Persists the snooze delay duration in minutes.
     *
     * @param minutes The snooze duration to be stored, in minutes.
     */
    fun setSnoozeDuration(minutes: Int) {
        persistInt(minutes)
        notifyChanged()
    }
}
