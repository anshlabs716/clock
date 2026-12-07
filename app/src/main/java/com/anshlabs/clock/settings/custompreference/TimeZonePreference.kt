// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.settings.custompreference

import android.content.Context
import android.util.AttributeSet

import androidx.preference.DialogPreference

import com.anshlabs.clock.DeskClockApplication
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.utils.Utils

import java.util.TimeZone

/**
 * A custom {@link DialogPreference} that allows users to select a home time zone.
 * <p>This preference persists the selected home time zone as a {@link String}</p>.
 */
class TimeZonePreference(context: Context, attrs: AttributeSet?) :
    DialogPreference(context, attrs) {

    init {
        isPersistent = true
    }

    override fun getSummary(): CharSequence {
        val tzId = getTimeZone()

        val isFlagEnabled = SettingsDAO.isCityFlagEnabled(DeskClockApplication.getDefaultSharedPreferences(context))
        val currentTime = System.currentTimeMillis()

        val descriptor = SettingsDAO.TimeZoneDescriptor.create(
            context, Utils.getLocaleFromContext(context), tzId, currentTime, isFlagEnabled)

        return descriptor.timeZoneName
    }

    /**
     * Retrieves the currently persisted home time zone key.
     *
     * @return The key corresponding to the selected home time zone, or a default value if none has been set.
     */
    fun getTimeZone(): String {
        return getPersistedString(TimeZone.getDefault().id)
    }

    /**
     * Persists the given home time zone key.
     *
     * @param timeZoneId The key of the home time zone to store.
     */
    fun setTimeZone(timeZoneId: String) {
        persistString(timeZoneId)
        notifyChanged()
    }

    fun refreshSummary() {
        notifyChanged()
    }
}
