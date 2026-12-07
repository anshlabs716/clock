/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.events

import androidx.annotation.StringRes

import com.anshlabs.clock.DeskClockApplication
import com.anshlabs.clock.utils.LogUtils

class LogEventTracker : EventTracker {

    override fun sendEvent(@StringRes category: Int, @StringRes action: Int, @StringRes label: Int) {
        if (label == 0) {
            LOGGER.d("[%s] [%s]", safeGetString(category), safeGetString(action))
        } else {
            LOGGER.d("[%s] [%s] [%s]", safeGetString(category), safeGetString(action), safeGetString(label))
        }
    }

    /**
     * @return Resource string represented by a given resource id, null if resId is invalid (0).
     */
    private fun safeGetString(@StringRes resId: Int): String? {
        return if (resId == 0) null else DeskClockApplication.getAppContext().getString(resId)
    }

    companion object {
        private val LOGGER = LogUtils.Logger("Events")
    }
}
