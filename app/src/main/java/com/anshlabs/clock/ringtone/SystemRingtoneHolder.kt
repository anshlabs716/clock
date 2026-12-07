/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.ringtone

import android.net.Uri

class SystemRingtoneHolder(uri: Uri, name: String?) : RingtoneHolder(uri, name) {

    override fun getViewType(): Int {
        return RingtoneAdapter.VIEW_TYPE_SYSTEM_SOUND
    }
}
