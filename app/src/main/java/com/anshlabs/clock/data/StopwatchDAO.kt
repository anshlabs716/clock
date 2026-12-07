/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.data

import android.content.SharedPreferences

import com.anshlabs.clock.data.Stopwatch.State

import java.util.ArrayList
import java.util.Collections

/**
 * This class encapsulates the transfer of data between {@link Stopwatch} and {@link Lap} domain
 * objects and their permanent storage in {@link SharedPreferences}.
 */
internal class StopwatchDAO private constructor() {

    companion object {

        /**
         * Key to a preference that stores the state of the stopwatch.
         */
        private const val STATE = "sw_state"

        /**
         * Key to a preference that stores the last start time of the stopwatch.
         */
        private const val LAST_START_TIME = "sw_start_time"

        /**
         * Key to a preference that stores the epoch time when the stopwatch last started.
         */
        private const val LAST_WALL_CLOCK_TIME = "sw_wall_clock_time"

        /**
         * Key to a preference that stores the accumulated elapsed time of the stopwatch.
         */
        private const val ACCUMULATED_TIME = "sw_accum_time"

        /**
         * Prefix for a key to a preference that stores the number of recorded laps.
         */
        private const val LAP_COUNT = "sw_lap_num"

        /**
         * Prefix for a key to a preference that stores accumulated time at the end of a lap.
         */
        private const val LAP_ACCUMULATED_TIME = "sw_lap_time_"

        /**
         * @return the stopwatch from permanent storage or a reset stopwatch if none exists
         */
        @JvmStatic
        internal fun getStopwatch(prefs: SharedPreferences): Stopwatch {
            val stateIndex = prefs.getInt(STATE, State.RESET.ordinal)
            val state = State.values()[stateIndex]
            val lastStartTime = prefs.getLong(LAST_START_TIME, Stopwatch.UNUSED)
            val lastWallClockTime = prefs.getLong(LAST_WALL_CLOCK_TIME, Stopwatch.UNUSED)
            val accumulatedTime = prefs.getLong(ACCUMULATED_TIME, 0)
            var s = Stopwatch(state, lastStartTime, lastWallClockTime, accumulatedTime)

            // If the stopwatch reports an illegal (negative) amount of time, remove the bad data.
            if (s.getTotalTime() < 0) {
                s = s.reset()
                setStopwatch(prefs, s)
            }
            return s
        }

        /**
         * @param stopwatch the last state of the stopwatch
         */
        @JvmStatic
        internal fun setStopwatch(prefs: SharedPreferences, stopwatch: Stopwatch) {
            val editor = prefs.edit()

            if (stopwatch.isReset()) {
                editor.remove(STATE)
                    .remove(LAST_START_TIME)
                    .remove(LAST_WALL_CLOCK_TIME)
                    .remove(ACCUMULATED_TIME)
            } else {
                editor.putInt(STATE, stopwatch.getState().ordinal)
                    .putLong(LAST_START_TIME, stopwatch.getLastStartTime())
                    .putLong(LAST_WALL_CLOCK_TIME, stopwatch.getLastWallClockTime())
                    .putLong(ACCUMULATED_TIME, stopwatch.getAccumulatedTime())
            }

            editor.apply()
        }

        /**
         * @return a list of recorded laps for the stopwatch
         */
        @JvmStatic
        internal fun getLaps(prefs: SharedPreferences): MutableList<Lap> {
            // Prepare the container to be filled with laps.
            val lapCount = prefs.getInt(LAP_COUNT, 0)
            val laps: MutableList<Lap> = ArrayList(lapCount)

            var prevAccumulatedTime: Long = 0

            // Lap numbers are 1-based, and so they are corresponding shared preference keys.
            for (lapNumber in 1..lapCount) {
                // Look up the accumulated time for the lap.
                val lapAccumulatedTimeKey = LAP_ACCUMULATED_TIME + lapNumber
                val accumulatedTime = prefs.getLong(lapAccumulatedTimeKey, 0)

                // Lap time is the delta between accumulated time of this lap and prior lap.
                val lapTime = accumulatedTime - prevAccumulatedTime

                // Create the lap instance from the data.
                laps.add(Lap(lapNumber, lapTime, accumulatedTime))

                // Update the accumulated time of the previous lap.
                prevAccumulatedTime = accumulatedTime
            }

            // Laps are stored in the order they were recorded; display order is the reverse.
            Collections.reverse(laps)

            return laps
        }

        /**
         * @param newLapCount     the number of laps including the new lap
         * @param accumulatedTime the amount of time accumulate by the stopwatch at the end of the lap
         */
        @JvmStatic
        internal fun addLap(prefs: SharedPreferences, newLapCount: Int, accumulatedTime: Long) {
            prefs.edit()
                .putInt(LAP_COUNT, newLapCount)
                .putLong(LAP_ACCUMULATED_TIME + newLapCount, accumulatedTime)
                .apply()
        }

        /**
         * Remove the recorded laps for the stopwatch
         */
        @JvmStatic
        internal fun clearLaps(prefs: SharedPreferences) {
            val editor = prefs.edit()

            val lapCount = prefs.getInt(LAP_COUNT, 0)
            for (lapNumber in 1..lapCount) {
                editor.remove(LAP_ACCUMULATED_TIME + lapNumber)
            }
            editor.remove(LAP_COUNT)

            editor.apply()
        }
    }
}
