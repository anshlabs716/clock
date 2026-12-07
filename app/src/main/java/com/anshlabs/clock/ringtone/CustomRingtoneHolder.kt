/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.ringtone

import com.anshlabs.clock.data.CustomRingtone

class CustomRingtoneHolder(ringtone: CustomRingtone, isReadable: Boolean) :
    RingtoneHolder(ringtone.getUri(), ringtone.getTitle()) {

    private val mIsReadable: Boolean = isReadable

    override fun getViewType(): Int {
        return RingtoneAdapter.VIEW_TYPE_CUSTOM_SOUND
    }

    fun isReadable(): Boolean {
        return mIsReadable
    }
}
