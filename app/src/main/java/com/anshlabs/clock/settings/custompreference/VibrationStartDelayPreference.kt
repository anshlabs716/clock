// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings.custompreference

import android.content.Context
import android.util.AttributeSet

import androidx.preference.DialogPreference

import com.anshlabs.clock.R
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_VIBRATION_START_DELAY

/**
 * A custom {@link DialogPreference} that allows users to select a vibration start delay.
 */
class VibrationStartDelayPreference(context: Context, attrs: AttributeSet?) :
    DialogPreference(context, attrs) {

    /**
     * Constructs a new {@link VibrationStartDelayPreference} instance, used to manage user preferences
     * related to vibration start delay.
     *
     * @param context The application context in which this preference is used.
     * @param attrs   The attribute set from XML that may include custom parameters.
     */
    init {
        isPersistent = true
    }

    /**
     * Returns the currently persisted vibration start delay in seconds.
     *
     * @return The vibration start delay in seconds, or none if no value has been previously persisted.
     */
    fun getVibrationStartDelay(): Int {
        return getPersistedInt(DEFAULT_VIBRATION_START_DELAY)
    }

    /**
     * Persists the vibration start delay in seconds.
     *
     * @param seconds The vibration start delay to be stored, in seconds.
     */
    fun setVibrationStartDelay(seconds: Int) {
        persistInt(seconds)
        notifyChanged()
    }

    override fun getSummary(): CharSequence {
        val seconds = getVibrationStartDelay()

        return if (seconds == DEFAULT_VIBRATION_START_DELAY) {
            context.getString(R.string.label_none)
        } else {
            val minutes = seconds / 60
            context.resources.getQuantityString(R.plurals.minutes, minutes, minutes)
        }
    }
}
