/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.data

import android.net.Uri

/**
 * A read-only domain object representing a custom ringtone chosen from the file system.
 *
 * @param mId             The unique identifier of the custom ringtone.
 * @param mUri            The uri that allows playback of the ringtone.
 * @param mTitle          The title describing the file at the given uri; typically the file name.
 */
data class CustomRingtone(
    val mId: Long,
    val mUri: Uri,
    val mTitle: String
) : Comparable<CustomRingtone> {

    fun getId(): Long {
        return mId
    }

    fun getUri(): Uri {
        return mUri
    }

    fun getTitle(): String {
        return mTitle
    }

    override fun compareTo(other: CustomRingtone): Int {
        return String.CASE_INSENSITIVE_ORDER.compare(getTitle(), other.getTitle())
    }
}
