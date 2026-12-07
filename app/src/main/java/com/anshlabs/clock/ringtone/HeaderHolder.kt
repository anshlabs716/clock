/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.ringtone

import androidx.annotation.StringRes

data class HeaderHolder(@StringRes @get:StringRes val mTextResId: Int) : RingtoneAdapter.RingtoneItem {

    @StringRes
    fun getTextResId(): Int {
        return mTextResId
    }

    override fun getViewType(): Int {
        return RingtoneAdapter.VIEW_TYPE_HEADER
    }
}
