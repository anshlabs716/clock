/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.events;

import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.anshlabs.clock.DeskClockApplication;
import com.anshlabs.clock.utils.LogUtils;

public record LogEventTracker() implements EventTracker {

    private static final LogUtils.Logger LOGGER = new LogUtils.Logger("Events");

    @Override
    public void sendEvent(@StringRes int category, @StringRes int action, @StringRes int label) {
        if (label == 0) {
            LOGGER.d("[%s] [%s]", safeGetString(category), safeGetString(action));
        } else {
            LOGGER.d("[%s] [%s] [%s]", safeGetString(category), safeGetString(action), safeGetString(label));
        }
    }

    /**
     * @return Resource string represented by a given resource id, null if resId is invalid (0).
     */
    @Nullable
    private String safeGetString(@StringRes int resId) {
        return resId == 0 ? null : DeskClockApplication.getAppContext().getString(resId);
    }
}
