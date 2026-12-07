// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings.custompreference

import android.content.Context
import android.util.AttributeSet

import androidx.preference.DialogPreference

import com.anshlabs.clock.R
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_VIBRATION_PATTERN

/**
 * A custom {@link DialogPreference} that allows users to select a vibration pattern.
 * <p>
 * This preference persists the selected pattern as a {@link String}, which can
 * later be retrieved and used to generate a {@link android.os.VibrationEffect}.
 */
class VibrationPatternPreference(context: Context, attrs: AttributeSet?) :
    DialogPreference(context, attrs) {

    /**
     * Creates a new {@link VibrationPatternPreference} instance.
     *
     * @param context The application context.
     * @param attrs   The attribute set containing custom XML attributes.
     */
    init {
        isPersistent = true
    }

    override fun getSummary(): CharSequence? {
        val patternKey = getPattern()

        val entries = context.resources.getStringArray(R.array.vibration_pattern_entries)
        val values = context.resources.getStringArray(R.array.vibration_pattern_values)

        for (i in values.indices) {
            if (values[i] == patternKey) {
                return entries[i]
            }
        }

        return super.getSummary()
    }

    /**
     * Retrieves the currently persisted vibration pattern key.
     *
     * @return The key corresponding to the selected vibration pattern,
     * or a default value if none has been set.
     */
    fun getPattern(): String {
        return getPersistedString(DEFAULT_VIBRATION_PATTERN)
    }

    /**
     * Persists the given vibration pattern key.
     *
     * @param patternKey The key of the vibration pattern to store.
     */
    fun setPattern(patternKey: String) {
        persistString(patternKey)
        notifyChanged()
    }
}
