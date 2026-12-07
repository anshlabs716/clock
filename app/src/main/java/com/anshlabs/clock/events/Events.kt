/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.events

import androidx.annotation.StringRes

import com.anshlabs.clock.R
import com.anshlabs.clock.controller.Controller

/**
 * This thin layer over {@link Controller#sendEvent} eases the API usage.
 */
class Events {

    companion object {

        /**
         * Extra describing the entity responsible for the action being performed.
         */
        const val EXTRA_EVENT_LABEL = "com.anshlabs.clock.extra.EVENT_LABEL"

        /**
         * Tracks an alarm event.
         *
         * @param action resource id of event action
         * @param label  resource id of event label
         */
        @JvmStatic
        fun sendAlarmEvent(@StringRes action: Int, @StringRes label: Int) {
            sendEvent(R.string.category_alarm, action, label)
        }

        /**
         * Tracks a clock event.
         *
         * @param action resource id of event action
         * @param label  resource id of event label
         */
        @JvmStatic
        fun sendClockEvent(@StringRes action: Int, @StringRes label: Int) {
            sendEvent(R.string.category_clock, action, label)
        }

        /**
         * Tracks a timer event.
         *
         * @param action resource id of event action
         * @param label  resource id of event label
         */
        @JvmStatic
        fun sendTimerEvent(@StringRes action: Int, @StringRes label: Int) {
            sendEvent(R.string.category_timer, action, label)
        }

        /**
         * Tracks a stopwatch event.
         *
         * @param action resource id of event action
         * @param label  resource id of event label
         */
        @JvmStatic
        fun sendStopwatchEvent(@StringRes action: Int, @StringRes label: Int) {
            sendEvent(R.string.category_stopwatch, action, label)
        }

        /**
         * Tracks a screensaver event.
         *
         * @param action resource id of event action
         * @param label  resource id of event label
         */
        @JvmStatic
        fun sendScreensaverEvent(@StringRes action: Int, @StringRes label: Int) {
            sendEvent(R.string.category_screensaver, action, label)
        }

        /**
         * Tracks an event. Events have a category, action, label and value. This
         * method can be used to track events such as button presses or other user
         * interactions with your application (value is not used in this app).
         *
         * @param category resource id of event category
         * @param action   resource id of event action
         * @param label    resource id of event label
         */
        @JvmStatic
        fun sendEvent(@StringRes category: Int, @StringRes action: Int, @StringRes label: Int) {
            Controller.getController().sendEvent(category, action, label)
        }
    }
}
