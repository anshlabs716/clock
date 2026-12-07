/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.data

/**
 * The interface through which interested parties are notified of changes to one of the timers.
 */
interface TimerListener {

    /**
     * @param timer the timer that was added
     */
    fun timerAdded(timer: Timer)

    /**
     * @param before the timer state before the update
     * @param after  the timer state after the update
     */
    fun timerUpdated(before: Timer, after: Timer)

    /**
     * @param timer the timer that was removed
     */
    fun timerRemoved(timer: Timer)
}
