/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.data

/**
 * A read-only domain object representing a stopwatch lap.
 *
 * @param mLapNumber       The 1-based position of the lap.
 * @param mLapTime         Elapsed time in ms since the lap was last started.
 * @param mAccumulatedTime Elapsed time in ms accumulated for all laps up to and including this one.
 */
data class Lap(
    val mLapNumber: Int,
    val mLapTime: Long,
    val mAccumulatedTime: Long
) {

    fun getLapNumber(): Int {
        return mLapNumber
    }

    fun getLapTime(): Long {
        return mLapTime
    }

    fun getAccumulatedTime(): Long {
        return mAccumulatedTime
    }
}
