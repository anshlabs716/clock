// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings.custompreference

import android.content.Context
import android.util.AttributeSet

import androidx.preference.DialogPreference

import com.anshlabs.clock.R
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_ALARM_NOTIFICATION_REMINDER

/**
 * A custom {@link DialogPreference} that allows users to select the notification reminder time for alarms.
 *
 * <p>This preference stores the notification reminder time in minutes using Android's shared preferences system.
 * When shown in the preferences UI, it opens a custom dialog where the user can input hours and minutes.</p>
 */
class AlarmNotificationReminderPreference(context: Context, attrs: AttributeSet?) :
    DialogPreference(context, attrs) {

    /**
     * Constructs a new AlarmNotificationReminderPreference instance, used to manage user preferences
     * related to notification reminder time.
     *
     * @param context The application context in which this preference is used.
     * @param attrs   The attribute set from XML that may include custom parameters.
     */
    init {
        isPersistent = true
    }

    override fun getSummary(): CharSequence {
        val minutes = getAlarmNotificationReminderTime()

        val h = minutes / 60
        val m = minutes % 60

        return if (h > 0 && m > 0) {
            val hoursString = context.resources.getQuantityString(R.plurals.hours, h, h)
            val minutesString = context.resources.getQuantityString(R.plurals.minutes, m, m)
            String.format("%s %s", hoursString, minutesString)
        } else if (h > 0) {
            context.resources.getQuantityString(R.plurals.hours, h, h)
        } else {
            context.resources.getQuantityString(R.plurals.minutes, m, m)
        }
    }

    /**
     * Returns the currently persisted notification reminder time in minutes.
     *
     * @return The notification reminder time in minutes, or 30 if no value has been previously persisted.
     */
    fun getAlarmNotificationReminderTime(): Int {
        return getPersistedInt(DEFAULT_ALARM_NOTIFICATION_REMINDER)
    }

    /**
     * Persists the notification reminder time in minutes.
     *
     * @param minutes The notification reminder time to be stored, in minutes.
     */
    fun setAlarmNotificationReminderTime(minutes: Int) {
        persistInt(minutes)
        notifyChanged()
    }
}
