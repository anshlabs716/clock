// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings.custompreference

import android.content.Context
import android.util.AttributeSet

import androidx.preference.DialogPreference

import com.anshlabs.clock.R
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_MATH_HARDNESS_LEVEL

/**
 * A custom {@link DialogPreference} that allows users to select a math hardness level.
 * <p>This preference persists the selected math hardness as a {@link String}</p>.
 */
class AlarmMathHardnessLevelPreference(context: Context, attrs: AttributeSet?) :
    DialogPreference(context, attrs) {

    init {
        isPersistent = true
    }

    override fun getSummary(): CharSequence? {
        val mathHardnessKey = getMathHardnessLevel()

        val entries = context.resources.getStringArray(R.array.math_hardness_level_entries)
        val values = context.resources.getStringArray(R.array.math_hardness_level_values)

        for (i in values.indices) {
            if (values[i] == mathHardnessKey) {
                return entries[i]
            }
        }

        return super.getSummary()
    }

    /**
     * Retrieves the currently persisted math hardness key.
     *
     * @return The key corresponding to the selected math hardness, or a default value if none has been set.
     */
    fun getMathHardnessLevel(): String {
        return getPersistedString(DEFAULT_MATH_HARDNESS_LEVEL)
    }

    /**
     * Persists the given math hardness key.
     *
     * @param mathHardnessLevelKey The key of the math hardness to store.
     */
    fun setMathHardnessLevel(mathHardnessLevelKey: String) {
        persistString(mathHardnessLevelKey)
        notifyChanged()
    }
}
