/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.ringtone

import android.net.Uri
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.utils.RingtoneUtils

abstract class RingtoneHolder(uri: Uri, name: String?) : RingtoneAdapter.RingtoneItem {

    private val mUri: Uri = uri
    private val mName: String? = name
    private var mSelected = false
    private var mPlaying = false

    fun getUri(): Uri {
        return mUri
    }

    fun isSilent(): Boolean {
        return RingtoneUtils.RINGTONE_SILENT == getUri()
    }

    fun isSelected(): Boolean {
        return mSelected
    }

    fun setSelected(selected: Boolean) {
        mSelected = selected
    }

    fun isPlaying(): Boolean {
        return mPlaying
    }

    fun setPlaying(playing: Boolean) {
        mPlaying = playing
    }

    fun isRandom(): Boolean {
        return RingtoneUtils.RANDOM_RINGTONE == mUri || RingtoneUtils.RANDOM_CUSTOM_RINGTONE == mUri
    }

    fun getName(): String {
        return mName ?: DataModel.getDataModel().getRingtoneTitle(getUri())
    }
}
