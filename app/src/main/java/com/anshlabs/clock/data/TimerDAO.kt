/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.data

import android.content.SharedPreferences
import android.net.Uri

import com.anshlabs.clock.data.Timer.State

import java.util.ArrayList
import java.util.Collections
import java.util.HashSet

/**
 * This class encapsulates the transfer of data between {@link Timer} domain objects and their
 * permanent storage in {@link SharedPreferences}.
 */
class TimerDAO private constructor() {

    companion object {

        /**
         * Key to a preference that stores the set of timer ids.
         */
        const val TIMER_IDS: String = "timers_list"

        /**
         * Key to a preference that stores the id to assign to the next timer.
         */
        private const val NEXT_TIMER_ID = "next_timer_id"

        /**
         * Prefix for a key to a preference that stores the state of the timer.
         */
        const val STATE: String = "timer_state_"

        /**
         * Prefix for a key to a preference that stores the original timer length at creation.
         */
        private const val LENGTH = "timer_setup_timet_"

        /**
         * Prefix for a key to a preference that stores the total timer length with additions.
         */
        private const val TOTAL_LENGTH = "timer_original_timet_"

        /**
         * Prefix for a key to a preference that stores the last start time of the timer.
         */
        private const val LAST_START_TIME = "timer_start_time_"

        /**
         * Prefix for a key to a preference that stores the epoch time when the timer last started.
         */
        private const val LAST_WALL_CLOCK_TIME = "timer_wall_clock_time_"

        /**
         * Prefix for a key to a preference that stores the remaining time before expiry.
         */
        private const val REMAINING_TIME = "timer_time_left_"

        /**
         * Prefix for a key to a preference that stores the label of the timer.
         */
        private const val LABEL = "timer_label_"

        /**
         * Prefix for a key to a preference that stores the time of the "Add time" button.
         */
        const val BUTTON_TIME: String = "timer_button_time_"

        /**
         * Prefix for a key to a preference that stores the time of the "Remove time" button.
         */
        const val BUTTON_REMOVE_TIME: String = "timer_button_remove_time_"

        /**
         * Prefix for a key to a preference that stores the timer ringtone.
         */
        const val TIMER_RINGTONE: String = "timer_ringtone_"

        /**
         * Prefix for a key to a preference that stores the timer auto silence.
         */
        private const val AUTO_SILENCE = "timer_auto_silence_"

        /**
         * Prefix for a key to a preference that stores the timer auto silence.
         */
        private const val VOLUME_CRESCENDO = "timer_volume_crescendo_"

        /**
         * Prefix for a key to a preference that signals the timer should vibrate when it expires.
         */
        private const val VIBRATE = "timer_vibrate_"

        /**
         * Prefix for a key to a preference that signals the timer should vibrate with a vibration pattern when it expires.
         */
        private const val VIBRATION_PATTERN = "timer_vibration_pattern_"

        /**
         * Prefix for a key to a preference that signals the flash should turn on when timers expire.
         */
        private const val FLASH_ON = "timer_flash_on_"

        /**
         * Prefix for a key to a preference that signals media should stop when timers expire.
         */
        private const val TURN_OFF_MEDIA = "timer_turn_off_media_"

        /**
         * Prefix for a key to a preference that signals the timer should be deleted on first reset.
         */
        const val DELETE_AFTER_USE: String = "timer_delete_after_use_"

        /**
         * @return the timers from permanent storage
         */
        @JvmStatic
        internal fun getTimers(prefs: SharedPreferences, defaultUri: Uri?): MutableList<Timer> {
            // Read the set of timer ids.
            val timerIds = prefs.getStringSet(TIMER_IDS, Collections.emptySet())!!
            val timers: MutableList<Timer> = ArrayList(timerIds.size)
            val defaultVibrateFallback = SettingsDAO.isTimerVibrate(prefs)
            val defaultVibrationPatternFallback = SettingsDAO.getTimerVibrationPattern(prefs)
            val defaultFlashOnFallback = SettingsDAO.shouldTurnOnBackFlashForExpiredTimer(prefs)
            val addTimeButtonValueFallback = SettingsDAO.getDefaultTimeToAddToTimer(prefs).toString()
            val removeTimeButtonValueFallback = SettingsDAO.getDefaultTimeToRemoveToTimer(prefs).toString()
            val ringtoneFallback = SettingsDAO.getTimerRingtoneUri(prefs, defaultUri)
            val autoSilenceDurationFallback = SettingsDAO.getTimerAutoSilenceDuration(prefs)
            val volumeCrescendoDurationFallback = SettingsDAO.getTimerVolumeCrescendoDuration(prefs)

            // Build a timer using the data associated with each timer id.
            for (timerId in timerIds) {
                val id = timerId.toInt()
                val stateValue = prefs.getInt(STATE + id, State.RESET.getValue())
                val state = State.fromValue(stateValue)

                // Timer state may be null when migrating timers from prior releases which defined a
                // "deleted" state. Such a state is no longer required.
                if (state != null) {
                    val length = prefs.getLong(LENGTH + id, Long.MIN_VALUE)
                    val totalLength = prefs.getLong(TOTAL_LENGTH + id, Long.MIN_VALUE)
                    val lastStartTime = prefs.getLong(LAST_START_TIME + id, Timer.UNUSED)
                    val lastWallClockTime = prefs.getLong(LAST_WALL_CLOCK_TIME + id, Timer.UNUSED)
                    val remainingTime = prefs.getLong(REMAINING_TIME + id, totalLength)
                    val label: String? = prefs.getString(LABEL + id, null)
                    val buttonAddTime: String = prefs.getString(BUTTON_TIME + id, addTimeButtonValueFallback)!!
                    val buttonRemoveTime: String = prefs.getString(BUTTON_REMOVE_TIME + id, removeTimeButtonValueFallback)!!

                    var uriString = prefs.getString(TIMER_RINGTONE + id, null)

                    if (uriString == null || uriString.isEmpty() || uriString == "null") {
                        uriString = ringtoneFallback.toString()
                    }

                    val ringtone = Uri.parse(uriString!!)

                    val autoSilenceDuration = prefs.getInt(AUTO_SILENCE + id, autoSilenceDurationFallback)
                    val volumeCrescendoDuration = prefs.getInt(VOLUME_CRESCENDO + id, volumeCrescendoDurationFallback)
                    val vibrate = prefs.getBoolean(VIBRATE + id, defaultVibrateFallback)
                    val vibrationPattern: String = prefs.getString(VIBRATION_PATTERN + id, defaultVibrationPatternFallback)!!
                    val flashOn = prefs.getBoolean(FLASH_ON + id, defaultFlashOnFallback)
                    val turnOffMedia = prefs.getBoolean(TURN_OFF_MEDIA + id, false)
                    val deleteAfterUse = prefs.getBoolean(DELETE_AFTER_USE + id, false)

                    timers.add(
                        Timer(id, state, length, totalLength, lastStartTime, lastWallClockTime, remainingTime, label, buttonAddTime,
                            buttonRemoveTime, ringtone, autoSilenceDuration, volumeCrescendoDuration, vibrate, vibrationPattern, flashOn,
                            turnOffMedia, deleteAfterUse)
                    )
                }
            }

            return timers
        }

        /**
         * @param timer the timer to be added
         */
        @JvmStatic
        internal fun addTimer(prefs: SharedPreferences, timer: Timer): Timer {
            val editor = prefs.edit()

            // Fetch the next timer id.
            val id = prefs.getInt(NEXT_TIMER_ID, 0)
            editor.putInt(NEXT_TIMER_ID, id + 1)

            // Add the new timer id to the set of all timer ids.
            val timerIds: MutableSet<String> = HashSet(getTimerIds(prefs))
            timerIds.add(id.toString())
            editor.putStringSet(TIMER_IDS, timerIds)

            // Record the fields of the timer.
            editor.putInt(STATE + id, timer.getState().getValue())
            editor.putLong(LENGTH + id, timer.getLength())
            editor.putLong(TOTAL_LENGTH + id, timer.getTotalLength())
            editor.putLong(LAST_START_TIME + id, timer.getLastStartTime())
            editor.putLong(LAST_WALL_CLOCK_TIME + id, timer.getLastWallClockTime())
            editor.putLong(REMAINING_TIME + id, timer.getRemainingTime())
            editor.putString(LABEL + id, timer.getLabel())
            editor.putString(BUTTON_TIME + id, timer.getButtonAddTime())
            editor.putString(BUTTON_REMOVE_TIME + id, timer.getButtonRemoveTime())

            val ringtoneString = timer.getRingtoneUri()?.toString() ?: ""
            editor.putString(TIMER_RINGTONE + id, ringtoneString)

            editor.putInt(AUTO_SILENCE + id, timer.getAutoSilence())
            editor.putInt(VOLUME_CRESCENDO + id, timer.getVolumeCrescendoDuration())
            editor.putBoolean(VIBRATE + id, timer.isVibrate())
            editor.putString(VIBRATION_PATTERN + id, timer.getVibrationPattern())
            editor.putBoolean(FLASH_ON + id, timer.isFlashOn())
            editor.putBoolean(TURN_OFF_MEDIA + id, timer.getTurnOffMedia())
            editor.putBoolean(DELETE_AFTER_USE + id, timer.getDeleteAfterUse())

            editor.apply()

            // Return a new timer with the generated timer id present.
            return Timer(id, timer.getState(), timer.getLength(), timer.getTotalLength(), timer.getLastStartTime(),
                timer.getLastWallClockTime(), timer.getRemainingTime(), timer.getLabel(), timer.getButtonAddTime(), timer.getButtonRemoveTime(),
                timer.getRingtoneUri(), timer.getAutoSilence(), timer.getVolumeCrescendoDuration(), timer.isVibrate(),
                timer.getVibrationPattern(), timer.isFlashOn(), timer.getTurnOffMedia(), timer.getDeleteAfterUse()
            )
        }

        /**
         * @param timer the timer to be updated
         */
        @JvmStatic
        internal fun updateTimer(prefs: SharedPreferences, timer: Timer) {
            val editor = prefs.edit()

            // Record the fields of the timer.
            val id = timer.getId()
            editor.putInt(STATE + id, timer.getState().getValue())
            editor.putLong(LENGTH + id, timer.getLength())
            editor.putLong(TOTAL_LENGTH + id, timer.getTotalLength())
            editor.putLong(LAST_START_TIME + id, timer.getLastStartTime())
            editor.putLong(LAST_WALL_CLOCK_TIME + id, timer.getLastWallClockTime())
            editor.putLong(REMAINING_TIME + id, timer.getRemainingTime())
            editor.putString(LABEL + id, timer.getLabel())
            editor.putString(BUTTON_TIME + id, timer.getButtonAddTime())
            editor.putString(BUTTON_REMOVE_TIME + id, timer.getButtonRemoveTime())

            val ringtoneString = timer.getRingtoneUri()?.toString() ?: ""
            editor.putString(TIMER_RINGTONE + id, ringtoneString)

            editor.putInt(AUTO_SILENCE + id, timer.getAutoSilence())
            editor.putInt(VOLUME_CRESCENDO + id, timer.getVolumeCrescendoDuration())
            editor.putBoolean(VIBRATE + id, timer.isVibrate())
            editor.putString(VIBRATION_PATTERN + id, timer.getVibrationPattern())
            editor.putBoolean(FLASH_ON + id, timer.isFlashOn())
            editor.putBoolean(TURN_OFF_MEDIA + id, timer.getTurnOffMedia())
            editor.putBoolean(DELETE_AFTER_USE + id, timer.getDeleteAfterUse())

            editor.apply()
        }

        /**
         * @param timer the timer to be removed
         */
        @JvmStatic
        internal fun removeTimer(prefs: SharedPreferences, timer: Timer) {
            val editor = prefs.edit()

            val id = timer.getId()

            // Remove the timer id from the set of all timer ids.
            val timerIds: MutableSet<String> = HashSet(getTimerIds(prefs))
            timerIds.remove(id.toString())
            if (timerIds.isEmpty()) {
                editor.remove(TIMER_IDS)
                editor.remove(NEXT_TIMER_ID)
            } else {
                editor.putStringSet(TIMER_IDS, timerIds)
            }

            // Record the fields of the timer.
            editor.remove(STATE + id)
            editor.remove(LENGTH + id)
            editor.remove(TOTAL_LENGTH + id)
            editor.remove(LAST_START_TIME + id)
            editor.remove(LAST_WALL_CLOCK_TIME + id)
            editor.remove(REMAINING_TIME + id)
            editor.remove(LABEL + id)
            editor.remove(BUTTON_TIME + id)
            editor.remove(BUTTON_REMOVE_TIME + id)
            editor.remove(TIMER_RINGTONE + id)
            editor.remove(AUTO_SILENCE + id)
            editor.remove(VOLUME_CRESCENDO + id)
            editor.remove(VIBRATE + id)
            editor.remove(VIBRATION_PATTERN + id)
            editor.remove((FLASH_ON + id))
            editor.remove(TURN_OFF_MEDIA + id)
            editor.remove(DELETE_AFTER_USE + id)

            editor.apply()
        }

        @JvmStatic
        private fun getTimerIds(prefs: SharedPreferences): Set<String> {
            return prefs.getStringSet(TIMER_IDS, Collections.emptySet())!!
        }
    }
}
