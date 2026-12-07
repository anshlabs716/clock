// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings.custompreference

import android.content.Context
import android.util.AttributeSet

import androidx.preference.DialogPreference

import com.anshlabs.clock.R
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_VOLUME_CRESCENDO_DURATION

class VolumeCrescendoDurationPreference(context: Context, attrs: AttributeSet?) :
    DialogPreference(context, attrs) {

    /**
     * Constructs a new VolumeCrescendoDurationPreference instance, used to manage user preferences
     * related to volume crescendo duration.
     *
     * @param context The application context in which this preference is used.
     * @param attrs   The attribute set from XML that may include custom parameters.
     */
    init {
        isPersistent = true
    }

    override fun getSummary(): CharSequence {
        val seconds = getVolumeCrescendoDuration()

        if (seconds == DEFAULT_VOLUME_CRESCENDO_DURATION) {
            return context.getString(R.string.label_off)
        }

        val m = seconds / 60
        val s = seconds % 60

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
     * Returns the currently persisted volume crescendo duration in seconds.
     *
     * @return The crescendo duration in seconds, or none if no value has been previously persisted.
     */
    fun getVolumeCrescendoDuration(): Int {
        return getPersistedInt(DEFAULT_VOLUME_CRESCENDO_DURATION)
    }

    /**
     * Persists the volume crescendo duration in seconds.
     *
     * @param seconds The volume crescendo duration to be stored, in seconds.
     */
    fun setVolumeCrescendoDuration(seconds: Int) {
        persistInt(seconds)
        notifyChanged()
    }
}
