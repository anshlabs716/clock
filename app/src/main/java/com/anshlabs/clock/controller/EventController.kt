/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.controller

import com.anshlabs.clock.events.EventTracker

import androidx.annotation.StringRes

import java.util.ArrayList

internal class EventController {

    private val mEventTrackers: MutableCollection<EventTracker> = ArrayList()

    fun addEventTracker(eventTracker: EventTracker) {
        mEventTrackers.add(eventTracker)
    }

    fun sendEvent(@StringRes category: Int, @StringRes action: Int, @StringRes label: Int) {
        for (eventTracker in mEventTrackers) {
            eventTracker.sendEvent(category, action, label)
        }
    }
}
