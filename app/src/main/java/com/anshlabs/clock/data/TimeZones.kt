/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.data

import android.text.TextUtils

/**
 * A read-only domain object representing the timezones from which to choose a "home" timezone.
 */
data class TimeZones(
    val timeZoneIds: Array<CharSequence>,
    val timeZoneNames: Array<CharSequence>
) {

    /**
     * @param timeZoneId identifies the timezone to locate
     * @return the timezone name with the {@code timeZoneId}; {@code null} if it does not exist
     */
    fun getTimeZoneName(timeZoneId: CharSequence?): CharSequence? {
        for (i in timeZoneIds.indices) {
            if (TextUtils.equals(timeZoneId, timeZoneIds[i])) {
                return timeZoneNames[i]
            }
        }

        return null
    }

    /**
     * @param timeZoneId identifies the timezone to locate
     * @return {@code true} iff the timezone with the given id is present
     */
    internal fun contains(timeZoneId: String?): Boolean {
        return getTimeZoneName(timeZoneId) != null
    }
}
