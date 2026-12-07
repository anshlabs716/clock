/*
 * Copyright (C) 2023 The LineageOS Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.timer

import android.content.Context
import android.view.View

import androidx.core.view.ViewCompat

import com.anshlabs.clock.R
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.Timer
import com.anshlabs.clock.data.TimerStringFormatter
import com.anshlabs.clock.events.Events
import com.anshlabs.clock.utils.LogUtils

/**
 * Click handler for a timer item.
 */
data class TimerClickHandler(val mTimerFragment: TimerFragment, val mDataModel: DataModel) {

    fun onPlayPauseClicked(timer: Timer) {
        if (timer.isPaused() || timer.isReset()) {
            Events.sendTimerEvent(R.string.action_start, R.string.label_deskclock)
            mDataModel.startTimer(timer)
        } else if (timer.isRunning()) {
            Events.sendTimerEvent(R.string.action_pause, R.string.label_deskclock)
            mDataModel.pauseTimer(timer)
        } else {
            onStopClicked(timer)
        }
    }

    fun onStopClicked(timer: Timer) {
        if (timer.isExpired()) {
            val isDeleteAfterUse = timer.getDeleteAfterUse()

            Events.sendTimerEvent(if (isDeleteAfterUse) R.string.action_delete else R.string.action_reset, R.string.label_deskclock)

            if (isDeleteAfterUse) {
                mDataModel.removeTimer(timer, R.string.label_deskclock)
            } else {
                mDataModel.resetOrDeleteExpiredTimers(R.string.label_deskclock)
            }
        } else if (timer.isMissed()) {
            Events.sendTimerEvent(R.string.action_reset, R.string.label_deskclock)
            mDataModel.resetOrDeleteMissedTimers(R.string.label_deskclock)
        }
    }

    fun onResetClicked(timer: Timer) {
        Events.sendTimerEvent(R.string.action_reset, R.string.label_deskclock)
        mDataModel.resetTimer(timer, R.string.label_deskclock)
    }

    fun onDeleteClicked(timer: Timer) {
        Events.sendTimerEvent(R.string.action_delete, R.string.label_deskclock)
        mDataModel.removeTimer(timer, R.string.label_deskclock)
    }

    fun onAddTimeClicked(timer: Timer, v: View) {
        Events.sendTimerEvent(R.string.action_add_custom_time_to_timer, R.string.label_deskclock)
        mDataModel.addCustomTimeToTimer(timer)

        val context: Context = mTimerFragment.requireContext()

        val currentTime = timer.getRemainingTime()
        val buttonTime = timer.getButtonAddTime()

        if (currentTime > 0) {
            ViewCompat.setStateDescription(v, TimerStringFormatter.formatString(
                context, R.string.timer_accessibility_custom_time_added, buttonTime, currentTime, true)
            )
        }
    }

    fun onRemoveTimeClicked(timer: Timer, v: View) {
        if (timer.isReset()) {
            return
        }

        Events.sendTimerEvent(R.string.action_remove_custom_time_to_timer, R.string.label_deskclock)
        mDataModel.removeCustomTimeFromTimer(timer)

        val context: Context = mTimerFragment.requireContext()
        val currentTime = timer.getRemainingTime()
        val buttonTime = timer.getButtonRemoveTime()

        if (currentTime > 0) {
            ViewCompat.setStateDescription(v, TimerStringFormatter.formatString(
                context, R.string.timer_accessibility_custom_time_removed, buttonTime, currentTime, true)
            )
        }
    }

    fun displayBottomSheetDialog(timer: Timer) {
        val fragment = TimerEditBottomSheetFragment.newInstance(timer.getId(), mTimerFragment.tag)

        TimerEditBottomSheetFragment.show(mTimerFragment.parentFragmentManager, fragment)
        LOGGER.v("Opening BottomSheet to edit timer: " + timer.getId())
    }

    companion object {
        const val TAG = "TimerClickHandler"
        private val LOGGER = LogUtils.Logger(TAG)
    }
}
