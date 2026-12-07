/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.data

import android.net.Uri
import android.text.TextUtils
import android.text.format.DateUtils.SECOND_IN_MILLIS

import com.anshlabs.clock.settings.PreferencesDefaultValues
import com.anshlabs.clock.utils.Utils

import java.util.Arrays
import java.util.Comparator
import java.util.Locale
import java.util.Objects
import java.util.concurrent.TimeUnit

/**
 * A read-only domain object representing a countdown timer.
 *
 * @param mId                     A unique identifier for the timer.
 * @param mState                  The current state of the timer.
 * @param mLength                 The original length of the timer in milliseconds when it was created.
 * @param mTotalLength            The length of the timer in milliseconds including additional time added by the user.
 * @param mLastStartTime          The time at which the timer was last started; {@link #UNUSED} when not running.
 * @param mLastStartWallClockTime The time since epoch at which the timer was last started.
 * @param mRemainingTime          The time at which the timer is scheduled to expire; negative if it is already expired.
 * @param mLabel                  A message describing the meaning of the timer.
 * @param mButtonAddTime          The time indicated in the "Add time" button of the timer.
 * @param mButtonRemoveTime       The time indicated in the "Remove time" button of the timer.
 * @param mRingtoneUri            The timer ringtone.
 * @param mAutoSilence            The auto silence duration.
 * @param mCrescendoDuration      The volume crescendo duration.
 * @param mVibrate                {@code true} to enable vibration upon expiration, {@code false} otherwise.
 * @param mVibrationPattern       The vibration pattern
 * @param mFlashOn                {@code true} to turn on flash upon expiration, {@code false} otherwise.
 * @param mTurnOffMedia           {@code true} to turn off media upon expiration, {@code false} otherwise.
 * @param mDeleteAfterUse         A flag indicating the timer should be deleted when it is reset.
 */
data class Timer(
    val mId: Int,
    val mState: State,
    val mLength: Long,
    val mTotalLength: Long,
    val mLastStartTime: Long,
    val mLastStartWallClockTime: Long,
    val mRemainingTime: Long,
    val mLabel: String?,
    val mButtonAddTime: String,
    val mButtonRemoveTime: String,
    val mRingtoneUri: Uri?,
    val mAutoSilence: Int,
    val mCrescendoDuration: Int,
    val mVibrate: Boolean,
    val mVibrationPattern: String,
    val mFlashOn: Boolean,
    val mTurnOffMedia: Boolean,
    val mDeleteAfterUse: Boolean
) {

    fun getId(): Int {
        return mId
    }

    fun getState(): State {
        return mState
    }

    fun getLabel(): String? {
        return mLabel
    }

    fun getButtonAddTime(): String {
        return mButtonAddTime
    }

    fun getButtonRemoveTime(): String {
        return mButtonRemoveTime
    }

    fun getVibrationPattern(): String {
        return mVibrationPattern
    }

    fun getRingtoneUri(): Uri? {
        return mRingtoneUri
    }

    fun getAutoSilence(): Int {
        return mAutoSilence
    }

    fun getVolumeCrescendoDuration(): Int {
        return mCrescendoDuration
    }

    /**
     * @return a copy of this timer with the given {@code label}
     */
    internal fun setLabel(label: String?): Timer {
        if (TextUtils.equals(mLabel, label)) {
            return this
        }

        return Timer(mId, mState, mLength, mTotalLength, mLastStartTime, mLastStartWallClockTime, mRemainingTime, label, mButtonAddTime,
            mButtonRemoveTime, mRingtoneUri, mAutoSilence, mCrescendoDuration, mVibrate, mVibrationPattern, mFlashOn, mTurnOffMedia, mDeleteAfterUse)
    }

    /**
     * @return a copy of this timer with the given {@code newLength}
     */
    internal fun setNewDuration(newLength: Long): Timer {
        if (mLength == newLength) {
            return this
        }

        return Timer(mId, State.RESET, newLength, newLength, UNUSED, UNUSED, newLength, mLabel, mButtonAddTime, mButtonRemoveTime,
            mRingtoneUri, mAutoSilence, mCrescendoDuration, mVibrate, mVibrationPattern, mFlashOn, mTurnOffMedia, mDeleteAfterUse)
    }

    /**
     * @return a copy of this timer with the given "Add time" button
     */
    internal fun setButtonAddTime(buttonTime: String): Timer {
        if (TextUtils.equals(mButtonAddTime, buttonTime)) {
            return this
        }

        return Timer(mId, mState, mLength, mTotalLength, mLastStartTime, mLastStartWallClockTime, mRemainingTime, mLabel, buttonTime,
            mButtonRemoveTime, mRingtoneUri, mAutoSilence, mCrescendoDuration, mVibrate, mVibrationPattern, mFlashOn, mTurnOffMedia,
            mDeleteAfterUse)
    }

    /**
     * @return a copy of this timer with the given "Remove time" button
     */
    internal fun setButtonRemoveTime(buttonTime: String): Timer {
        if (TextUtils.equals(mButtonRemoveTime, buttonTime)) {
            return this
        }

        return Timer(mId, mState, mLength, mTotalLength, mLastStartTime, mLastStartWallClockTime, mRemainingTime, mLabel,
            mButtonAddTime, buttonTime, mRingtoneUri, mAutoSilence, mCrescendoDuration, mVibrate, mVibrationPattern, mFlashOn,
            mTurnOffMedia, mDeleteAfterUse)
    }

    /**
     * @return a copy of this timer with the given ringtone
     */
    internal fun setRingtone(ringtone: Uri?): Timer {
        if (Objects.equals(ringtone, mRingtoneUri)) {
            return this
        }

        return Timer(mId, mState, mLength, mTotalLength, mLastStartTime, mLastStartWallClockTime, mRemainingTime, mLabel,
            mButtonAddTime, mButtonRemoveTime, ringtone, mAutoSilence, mCrescendoDuration, mVibrate, mVibrationPattern, mFlashOn,
            mTurnOffMedia, mDeleteAfterUse)
    }

    /**
     * @return a copy of this timer with the given auto silence duration
     */
    internal fun setAutoSilence(autoSilence: Int): Timer {
        if (mAutoSilence == autoSilence) {
            return this
        }

        return Timer(mId, mState, mLength, mTotalLength, mLastStartTime, mLastStartWallClockTime, mRemainingTime, mLabel,
            mButtonAddTime, mButtonRemoveTime, mRingtoneUri, autoSilence, mCrescendoDuration, mVibrate, mVibrationPattern, mFlashOn,
            mTurnOffMedia, mDeleteAfterUse)
    }

    /**
     * @return a copy of this timer with the given volume crescendo duration
     */
    internal fun setCrescendoDuration(crescendoDuration: Int): Timer {
        if (mCrescendoDuration == crescendoDuration) {
            return this
        }

        return Timer(mId, mState, mLength, mTotalLength, mLastStartTime, mLastStartWallClockTime, mRemainingTime, mLabel,
            mButtonAddTime, mButtonRemoveTime, mRingtoneUri, mAutoSilence, crescendoDuration, mVibrate, mVibrationPattern, mFlashOn,
            mTurnOffMedia, mDeleteAfterUse)
    }

    /**
     * @return a copy of this timer with the given {@code isVibrate}
     */
    internal fun setIsVibrate(isVibrate: Boolean): Timer {
        if (mVibrate == isVibrate) {
            return this
        }

        return Timer(mId, mState, mLength, mTotalLength, mLastStartTime, mLastStartWallClockTime, mRemainingTime, mLabel,
            mButtonAddTime, mButtonRemoveTime, mRingtoneUri, mAutoSilence, mCrescendoDuration, isVibrate, mVibrationPattern, mFlashOn,
            mTurnOffMedia, mDeleteAfterUse)
    }

    /**
     * @return a copy of this timer with the given {@code vibrationPattern}
     */
    internal fun setVibrationPattern(vibrationPattern: String): Timer {
        if (TextUtils.equals(mVibrationPattern, vibrationPattern)) {
            return this
        }

        return Timer(mId, mState, mLength, mTotalLength, mLastStartTime, mLastStartWallClockTime, mRemainingTime, mLabel,
            mButtonAddTime, mButtonRemoveTime, mRingtoneUri, mAutoSilence, mCrescendoDuration, mVibrate, vibrationPattern, mFlashOn,
            mTurnOffMedia, mDeleteAfterUse)
    }

    /**
     * @return a copy of this timer with the given {@code isFlashOn}
     */
    internal fun setFlashOn(isFlashOn: Boolean): Timer {
        if (mFlashOn == isFlashOn) {
            return this
        }

        return Timer(mId, mState, mLength, mTotalLength, mLastStartTime, mLastStartWallClockTime, mRemainingTime, mLabel,
            mButtonAddTime, mButtonRemoveTime, mRingtoneUri, mAutoSilence, mCrescendoDuration, mVibrate, mVibrationPattern, isFlashOn,
            mTurnOffMedia, mDeleteAfterUse)
    }

    /**
     * @return a copy of this timer with the given {@code deleteAfterUse}
     */
    internal fun setDeleteAfterUse(deleteAfterUse: Boolean): Timer {
        if (mDeleteAfterUse == deleteAfterUse) {
            return this
        }

        return Timer(mId, mState, mLength, mTotalLength, mLastStartTime, mLastStartWallClockTime, mRemainingTime, mLabel,
            mButtonAddTime, mButtonRemoveTime, mRingtoneUri, mAutoSilence, mCrescendoDuration, mVibrate, mVibrationPattern, mFlashOn,
            mTurnOffMedia, deleteAfterUse)
    }

    /**
     * @return a copy of this timer with the given {@code turnOffMedia}
     */
    internal fun setTurnOffMedia(turnOffMedia: Boolean): Timer {
        if (mTurnOffMedia == turnOffMedia) {
            return this
        }

        return Timer(mId, mState, mLength, mTotalLength, mLastStartTime, mLastStartWallClockTime, mRemainingTime, mLabel,
            mButtonAddTime, mButtonRemoveTime, mRingtoneUri, mAutoSilence, mCrescendoDuration, mVibrate, mVibrationPattern, mFlashOn,
            turnOffMedia, mDeleteAfterUse)
    }

    fun getLength(): Long {
        return mLength
    }

    fun getTotalLength(): Long {
        return mTotalLength
    }

    fun isVibrate(): Boolean {
        return mVibrate
    }

    fun isFlashOn(): Boolean {
        return mFlashOn
    }

    fun getTurnOffMedia(): Boolean {
        return mTurnOffMedia
    }

    fun getDeleteAfterUse(): Boolean {
        return mDeleteAfterUse
    }

    fun isReset(): Boolean {
        return mState == State.RESET
    }

    fun isRunning(): Boolean {
        return mState == State.RUNNING
    }

    fun isPaused(): Boolean {
        return mState == State.PAUSED
    }

    fun isExpired(): Boolean {
        return mState == State.EXPIRED
    }

    fun isMissed(): Boolean {
        return mState == State.MISSED
    }

    /**
     * @return the total amount of time remaining up to this moment; expired and missed timers will
     * return a negative amount
     */
    fun getRemainingTime(): Long {
        if (mState == State.PAUSED || mState == State.RESET) {
            return mRemainingTime
        }

        // In practice, "now" can be any value due to device reboots. When the real-time clock
        // is reset, there is no more guarantee that "now" falls after the last start time. To
        // ensure the timer is monotonically decreasing, normalize negative time segments to 0,
        val timeSinceStart = Utils.now() - mLastStartTime
        return mRemainingTime - Math.max(0, timeSinceStart)
    }

    /**
     * Returns the total duration of the timer as a formatted string.
     *
     * <ul>
     *     <li>If the duration is less than one hour, the format is {@code MM:SS}.</li>
     *     <li>If the duration is one hour or more, the format is {@code HH:MM:SS}.</li>
     * </ul>
     *
     * @return the formatted duration string
     */
    fun getTotalDuration(): String {
        val length = getLength()

        val HH = TimeUnit.MILLISECONDS.toHours(length)
        val MM = TimeUnit.MILLISECONDS.toMinutes(length) % 60
        val SS = TimeUnit.MILLISECONDS.toSeconds(length) % 60

        return if (HH == 0L) {
            String.format(Locale.US, "%02d:%02d", MM, SS)
        } else {
            String.format(Locale.US, "%02d:%02d:%02d", HH, MM, SS)
        }
    }

    /**
     * @return a copy of this timer with the given {@code remainingTime} or this timer if the
     * remaining time could not be legally adjusted
     */
    internal fun setRemainingTime(remainingTime: Long): Timer {
        var remainingTime = remainingTime

        // Do not change the remaining time of a reset timer.
        if (mRemainingTime == remainingTime || mState == State.RESET) {
            return this
        }

        val totalLength = getTotalLength(remainingTime)

        val lastStartTime: Long
        val lastWallClockTime: Long
        val state: State

        if (remainingTime <= 0 && (mState == State.RUNNING || mState == State.PAUSED)) {
            // If subtracting time causes the timer to enter the expired state, align the expiration time
            // with the present time so that the expiration countdown starts from 0
            state = State.EXPIRED
            remainingTime = 0
            lastStartTime = Utils.now()
            lastWallClockTime = Utils.wallClock()
        } else if (remainingTime > 0 && (mState == State.EXPIRED || mState == State.MISSED)) {
            state = State.RUNNING
            lastStartTime = Utils.now()
            lastWallClockTime = Utils.wallClock()
        } else {
            state = mState
            lastStartTime = mLastStartTime
            lastWallClockTime = mLastStartWallClockTime
        }

        return Timer(mId, state, mLength, totalLength, lastStartTime, lastWallClockTime, remainingTime, mLabel, mButtonAddTime,
            mButtonRemoveTime, mRingtoneUri, mAutoSilence, mCrescendoDuration, mVibrate, mVibrationPattern, mFlashOn, mTurnOffMedia,
            mDeleteAfterUse)
    }

    private fun getTotalLength(remainingTime: Long): Long {
        val delta = remainingTime - mRemainingTime
        val totalLength: Long

        if (delta > 0) {
            // If time is added:
            // - If the new time remains less than the initial time: base it on the initial time
            // - If the new time is greater than or equal to the initial time: progression reset.
            totalLength = Math.max(remainingTime, mLength)
        } else {
            // If time is removed: the total duration remains fixed
            totalLength = mTotalLength
        }

        return totalLength
    }

    /**
     * @return the elapsed realtime at which this timer will or did expire
     */
    fun getExpirationTime(): Long {
        if (mState != State.RUNNING && mState != State.EXPIRED && mState != State.MISSED) {
            throw IllegalStateException("cannot compute expiration time in state $mState")
        }

        return mLastStartTime + mRemainingTime
    }

    /**
     * @return the wall clock time at which this timer will or did expire
     */
    fun getWallClockExpirationTime(): Long {
        if (mState != State.RUNNING && mState != State.EXPIRED && mState != State.MISSED) {
            throw IllegalStateException("cannot compute expiration time in state $mState")
        }

        return mLastStartWallClockTime + mRemainingTime
    }

    internal fun getLastStartTime(): Long {
        return mLastStartTime
    }

    internal fun getLastWallClockTime(): Long {
        return mLastStartWallClockTime
    }

    /**
     * @return a copy of this timer that is running, expired or missed
     */
    internal fun start(): Timer {
        if (mState == State.RUNNING || mState == State.EXPIRED || mState == State.MISSED) {
            return this
        }

        return Timer(mId, State.RUNNING, mLength, mTotalLength, Utils.now(), Utils.wallClock(), mRemainingTime, mLabel, mButtonAddTime, mButtonRemoveTime,
            mRingtoneUri, mAutoSilence, mCrescendoDuration, mVibrate, mVibrationPattern, mFlashOn, mTurnOffMedia, mDeleteAfterUse)
    }

    /**
     * @return a copy of this timer that is paused or reset
     */
    internal fun pause(): Timer {
        if (mState == State.PAUSED || mState == State.RESET) {
            return this
        } else if (mState == State.EXPIRED || mState == State.MISSED) {
            return reset()
        }

        val remainingTime = getRemainingTime()
        return Timer(mId, State.PAUSED, mLength, mTotalLength, UNUSED, UNUSED, remainingTime, mLabel, mButtonAddTime, mButtonRemoveTime,
            mRingtoneUri, mAutoSilence, mCrescendoDuration, mVibrate, mVibrationPattern, mFlashOn, mTurnOffMedia, mDeleteAfterUse)
    }

    /**
     * @return a copy of this timer that is expired, missed or reset
     */
    internal fun expire(): Timer {
        if (mState == State.EXPIRED || mState == State.RESET || mState == State.MISSED) {
            return this
        }

        val remainingTime = Math.min(0L, getRemainingTime())
        return Timer(mId, State.EXPIRED, mLength, 0L, Utils.now(), Utils.wallClock(), remainingTime, mLabel, mButtonAddTime,
            mButtonRemoveTime, mRingtoneUri, mAutoSilence, mCrescendoDuration, mVibrate, mVibrationPattern, mFlashOn, mTurnOffMedia,
            mDeleteAfterUse)
    }

    /**
     * @return a copy of this timer that is missed or reset
     */
    internal fun miss(): Timer {
        if (mState == State.RESET || mState == State.MISSED) {
            return this
        }

        val remainingTime = Math.min(0L, getRemainingTime())
        return Timer(mId, State.MISSED, mLength, 0L, Utils.now(), Utils.wallClock(), remainingTime, mLabel, mButtonAddTime, mButtonRemoveTime,
            mRingtoneUri, mAutoSilence, mCrescendoDuration, mVibrate, mVibrationPattern, mFlashOn, mTurnOffMedia, mDeleteAfterUse)
    }

    /**
     * @return a copy of this timer that is reset
     */
    internal fun reset(): Timer {
        if (mState == State.RESET) {
            return this
        }

        return Timer(mId, State.RESET, mLength, mLength, UNUSED, UNUSED, mLength, mLabel, mButtonAddTime, mButtonRemoveTime, mRingtoneUri,
            mAutoSilence, mCrescendoDuration, mVibrate, mVibrationPattern, mFlashOn, mTurnOffMedia, mDeleteAfterUse)
    }

    /**
     * @return a copy of this timer that has its times adjusted after a reboot
     */
    internal fun updateAfterReboot(): Timer {
        if (mState == State.RESET || mState == State.PAUSED) {
            return this
        }

        val timeSinceBoot = Utils.now()
        val wallClockTime = Utils.wallClock()
        // Avoid negative time deltas. They can happen in practice, but they can't be used. Simply
        // update the recorded times and proceed with no change in accumulated time.
        val delta = Math.max(0, wallClockTime - mLastStartWallClockTime)
        val remainingTime = mRemainingTime - delta

        return Timer(mId, mState, mLength, mTotalLength, timeSinceBoot, wallClockTime, remainingTime, mLabel, mButtonAddTime,
            mButtonRemoveTime, mRingtoneUri, mAutoSilence, mCrescendoDuration, mVibrate, mVibrationPattern, mFlashOn, mTurnOffMedia,
            mDeleteAfterUse)
    }

    /**
     * @return a copy of this timer that has its times adjusted after time has been set
     */
    internal fun updateAfterTimeSet(): Timer {
        if (mState == State.RESET || mState == State.PAUSED) {
            return this
        }

        val timeSinceBoot = Utils.now()
        val wallClockTime = Utils.wallClock()
        val delta = timeSinceBoot - mLastStartTime
        val remainingTime = mRemainingTime - delta
        if (delta < 0) {
            // Avoid negative time deltas. They typically happen following reboots when TIME_SET is
            // broadcast before BOOT_COMPLETED. Simply ignore the time update and hope
            // updateAfterReboot() can successfully correct the data at a later time.
            return this
        }

        return Timer(mId, mState, mLength, mTotalLength, timeSinceBoot, wallClockTime, remainingTime, mLabel, mButtonAddTime,
            mButtonRemoveTime, mRingtoneUri, mAutoSilence, mCrescendoDuration, mVibrate, mVibrationPattern, mFlashOn, mTurnOffMedia,
            mDeleteAfterUse)
    }

    /**
     * @return a copy of this timer with additional minutes added to the remaining time and total
     * length, or this Timer if the minutes could not be added
     */
    internal fun addCustomTime(): Timer {
        // Expired and missed timers restart with the time indicated on the add time button.
        if (mState == State.EXPIRED || mState == State.MISSED) {
            return setRemainingTime(mButtonAddTime.toInt() * SECOND_IN_MILLIS)
        }

        // Otherwise try to add time indicated on the add time button to the remaining time.
        return setRemainingTime(mRemainingTime + mButtonAddTime.toInt() * SECOND_IN_MILLIS)
    }

    /**
     * @return a copy of this timer with minutes subtracted from the remaining time and total
     * length, or this Timer if the minutes could not be subtracted
     */
    internal fun removeCustomTime(): Timer {
        if (mState == State.EXPIRED || mState == State.MISSED || mState == State.RESET) {
            return this
        }

        val removeSecondsMillis = mButtonRemoveTime.toInt() * SECOND_IN_MILLIS
        val newRemainingTime = mRemainingTime - removeSecondsMillis

        if (newRemainingTime <= 0) {
            return setRemainingTime(0)
        }

        return setRemainingTime(newRemainingTime)
    }

    override fun equals(o: Any?): Boolean {
        if (this === o) return true
        if (o == null || this.javaClass != o.javaClass) return false

        val timer = o as Timer

        if (mId != timer.mId) return false
        if (mLength != timer.mLength) return false
        if (mTotalLength != timer.mTotalLength) return false
        if (mLastStartTime != timer.mLastStartTime) return false
        if (mLastStartWallClockTime != timer.mLastStartWallClockTime) return false
        if (mRemainingTime != timer.mRemainingTime) return false
        if (!Objects.equals(mRingtoneUri, timer.mRingtoneUri)) return false
        if (mAutoSilence != timer.mAutoSilence) return false
        if (mCrescendoDuration != timer.mCrescendoDuration) return false
        if (mVibrate != timer.mVibrate) return false
        if (mFlashOn != timer.mFlashOn) return false
        if (mTurnOffMedia != timer.mTurnOffMedia) return false
        if (mDeleteAfterUse != timer.mDeleteAfterUse) return false
        if (mState != timer.mState) return false
        if (!TextUtils.equals(mLabel, timer.mLabel)) return false
        if (!TextUtils.equals(mVibrationPattern, timer.mVibrationPattern)) return false
        if (!TextUtils.equals(mButtonRemoveTime, timer.mButtonRemoveTime)) return false

        return TextUtils.equals(mButtonAddTime, timer.mButtonAddTime)
    }

    override fun hashCode(): Int {
        return Objects.hash(
            mId, mState, mLength, mTotalLength, mLastStartTime, mLastStartWallClockTime, mRemainingTime, mLabel, mButtonAddTime,
            mButtonRemoveTime, mRingtoneUri, mAutoSilence, mCrescendoDuration, mVibrate, mVibrationPattern, mFlashOn, mTurnOffMedia,
            mDeleteAfterUse
        )
    }

    enum class State(private val mValue: Int) {
        RUNNING(1), PAUSED(2), EXPIRED(3), RESET(4), MISSED(5);

        /**
         * @return the numeric value assigned to this state
         */
        fun getValue(): Int {
            return mValue
        }

        companion object {
            /**
             * @return the state corresponding to the given {@code value}
             */
            @JvmStatic
            fun fromValue(value: Int): State? {
                for (state in values()) {
                    if (state.getValue() == value) {
                        return state
                    }
                }

                return null
            }
        }
    }

    companion object {

        /**
         * The minimum duration of a timer.
         */
        @JvmField
        val MIN_LENGTH: Long = SECOND_IN_MILLIS

        internal const val UNUSED: Long = Long.MIN_VALUE

        /**
         * Sorts timers by their expected/actual expiration time. The general sorting is:
         *
         * <ol>
         *     <li>{@link State#MISSED MISSED} timers; ties broken by {@link #getRemainingTime()}</li>
         *     <li>{@link State#EXPIRED EXPIRED} timers; ties broken by {@link #getRemainingTime()}</li>
         *     <li>{@link State#RUNNING RUNNING} timers; ties broken by {@link #getRemainingTime()}</li>
         *     <li>{@link State#PAUSED PAUSED} timers; ties broken by {@link #getRemainingTime()}</li>
         *     <li>{@link State#RESET RESET} timers; ties broken by {@link #getLength()}</li>
         * </ol>
         * <p>
         * For reset timers, sorting is based on the setting selected in timer settings.
         */
        @JvmStatic
        fun createTimerStateComparator(timerSortingPreference: String): Comparator<Timer> {
            return object : Comparator<Timer> {
                private val sortingStatus: List<State> = Arrays.asList(State.MISSED, State.EXPIRED, State.RUNNING, State.PAUSED, State.RESET)

                override fun compare(timer1: Timer, timer2: Timer): Int {
                    val stateIndex1 = sortingStatus.indexOf(timer1.getState())
                    val stateIndex2 = sortingStatus.indexOf(timer2.getState())
                    var sorting = Integer.compare(stateIndex1, stateIndex2)

                    if (sorting == 0) {
                        val state = timer1.getState()

                        if (state == State.RESET) {
                            when (timerSortingPreference) {
                                PreferencesDefaultValues.SORT_TIMER_BY_ASCENDING_DURATION -> sorting = java.lang.Long.compare(-timer2.getLength(), -timer1.getLength())
                                PreferencesDefaultValues.SORT_TIMER_BY_DESCENDING_DURATION -> sorting = java.lang.Long.compare(timer2.getLength(), timer1.getLength())
                                PreferencesDefaultValues.SORT_TIMER_BY_NAME -> {
                                    val label1 = timer1.getLabel() ?: ""
                                    val label2 = timer2.getLabel() ?: ""
                                    sorting = label1.lowercase(Locale.ROOT).compareTo(label2.lowercase(Locale.ROOT))
                                }
                            }
                        } else {
                            sorting = java.lang.Long.compare(timer1.getRemainingTime(), timer2.getRemainingTime())
                        }
                    }

                    return sorting
                }
            }
        }
    }
}
