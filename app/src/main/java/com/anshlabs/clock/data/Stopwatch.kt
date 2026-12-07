/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.data

import com.anshlabs.clock.utils.Utils

/**
 * A read-only domain object representing a stopwatch.
 *
 * @param mState                  Current state of this stopwatch.
 * @param mLastStartTime          Elapsed time in ms the stopwatch was last started; {@link #UNUSED} if not running.
 * @param mLastStartWallClockTime The time since epoch at which the stopwatch was last started.
 * @param mAccumulatedTime        Elapsed time in ms this stopwatch has accumulated while running.
 */
data class Stopwatch(
    val mState: State,
    val mLastStartTime: Long,
    val mLastStartWallClockTime: Long,
    val mAccumulatedTime: Long
) {

    fun getState(): State {
        return mState
    }

    fun getLastStartTime(): Long {
        return mLastStartTime
    }

    fun getLastWallClockTime(): Long {
        return mLastStartWallClockTime
    }

    fun isReset(): Boolean {
        return mState == State.RESET
    }

    fun isPaused(): Boolean {
        return mState == State.PAUSED
    }

    fun isRunning(): Boolean {
        return mState == State.RUNNING
    }

    /**
     * @return the total amount of time accumulated up to this moment
     */
    fun getTotalTime(): Long {
        if (mState != State.RUNNING) {
            return mAccumulatedTime
        }

        // In practice, "now" can be any value due to device reboots. When the real-time clock
        // is reset, there is no more guarantee that "now" falls after the last start time. To
        // ensure the stopwatch is monotonically increasing, normalize negative time segments to 0,
        val timeSinceStart = Utils.now() - mLastStartTime
        return mAccumulatedTime + Math.max(0, timeSinceStart)
    }

    /**
     * @return the amount of time accumulated up to the last time the stopwatch was started
     */
    fun getAccumulatedTime(): Long {
        return mAccumulatedTime
    }

    /**
     * @return a copy of this stopwatch that is running
     */
    internal fun start(): Stopwatch {
        if (mState == State.RUNNING) {
            return this
        }

        return Stopwatch(State.RUNNING, Utils.now(), Utils.wallClock(), getTotalTime())
    }

    /**
     * @return a copy of this stopwatch that is paused
     */
    internal fun pause(): Stopwatch {
        if (mState != State.RUNNING) {
            return this
        }

        return Stopwatch(State.PAUSED, UNUSED, UNUSED, getTotalTime())
    }

    /**
     * @return a copy of this stopwatch that is reset
     */
    internal fun reset(): Stopwatch {
        return RESET_STOPWATCH
    }

    /**
     * @return this Stopwatch if it is not running or an updated version based on wallclock time.
     * The internals of the stopwatch are updated using the wallclock time which is durable
     * across reboots.
     */
    internal fun updateAfterReboot(): Stopwatch {
        if (mState != State.RUNNING) {
            return this
        }
        val timeSinceBoot = Utils.now()
        val wallClockTime = Utils.wallClock()
        // Avoid negative time deltas. They can happen in practice, but they can't be used. Simply
        // update the recorded times and proceed with no change in accumulated time.
        val delta = Math.max(0, wallClockTime - mLastStartWallClockTime)
        return Stopwatch(mState, timeSinceBoot, wallClockTime, mAccumulatedTime + delta)
    }

    /**
     * @return this Stopwatch if it is not running or an updated version based on the realtime.
     * The internals of the stopwatch are updated using the realtime clock which is accurate
     * across wallclock time adjustments.
     */
    internal fun updateAfterTimeSet(): Stopwatch {
        if (mState != State.RUNNING) {
            return this
        }
        val timeSinceBoot = Utils.now()
        val wallClockTime = Utils.wallClock()
        val delta = timeSinceBoot - mLastStartTime
        if (delta < 0) {
            // Avoid negative time deltas. They typically happen following reboots when TIME_SET is
            // broadcast before BOOT_COMPLETED. Simply ignore the time update and hope
            // updateAfterReboot() can successfully correct the data at a later time.
            return this
        }
        return Stopwatch(mState, timeSinceBoot, wallClockTime, mAccumulatedTime + delta)
    }

    enum class State { RESET, RUNNING, PAUSED }

    companion object {
        internal const val UNUSED: Long = Long.MIN_VALUE

        /**
         * The single, immutable instance of a reset stopwatch.
         */
        private val RESET_STOPWATCH = Stopwatch(State.RESET, UNUSED, UNUSED, 0)
    }
}
