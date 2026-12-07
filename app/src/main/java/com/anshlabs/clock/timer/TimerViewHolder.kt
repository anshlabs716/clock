/*
 * Copyright (C) 2023 The LineageOS Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.timer

import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.view.View
import android.widget.TextView

import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.recyclerview.widget.RecyclerView

import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.Timer
import com.anshlabs.clock.databinding.TimerItemBinding
import com.anshlabs.clock.databinding.TimerItemCompactBinding
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.utils.Utils
import com.google.android.material.button.MaterialButton

import java.util.Locale

class TimerViewHolder(view: View, timerAdapter: TimerAdapter, viewType: Int) : RecyclerView.ViewHolder(view) {

    private var mTimerId: Int = 0
    private val mAdapter: TimerAdapter
    @JvmField
    val mTimerView: BaseTimerItem
    @JvmField
    val addTimeButton: MaterialButton
    @JvmField
    val removeTimeButton: MaterialButton
    @JvmField
    val circleContainer: View?
    @JvmField
    val timerTimeText: TextView
    private val mViewType: Int

    /**
     * A periodic task that updates the timer display based on its current state.
     *
     *
     * This runnable checks the associated [Timer] and refreshes its visual representation
     * using `updateTimeDisplay(timer)`. It dynamically adjusts its update interval:
     *
     *  * 500 ms if the timer is paused (to enable blinking effect)
     *  * 1000 ms otherwise
     *
     * The task reschedules itself using `postDelayed()` until explicitly stopped.
     */
    private val mUpdateRunnable: Runnable = object : Runnable {
        override fun run() {
            val timer = getTimer()
            if (timer == null || timer.isReset()) {
                return
            }

            // Use a 500 ms delay for paused, expired, or missed timers to ensure
            // more frequent updates needed for smooth blinking (based on a 500 ms interval).
            // For running timers, a 1000 ms delay is sufficient to save resources.
            var delay: Long

            if (timer.isPaused() || timer.isExpired() || timer.isMissed()) {
                delay = 500L
            } else {
                val remainingTime = timer.getRemainingTime()
                delay = remainingTime % 1000
                if (delay == 0L) {
                    delay = 1000L
                }
            }

            mTimerView.updateTimeDisplay(timer, true)
            mTimerView.postDelayed(this, delay)
        }
    }

    init {
        mAdapter = timerAdapter
        mViewType = viewType
        mTimerView = view as BaseTimerItem
        val fonts = mAdapter.getFonts()
        val haptics = mAdapter.getHaptics()
        val timerClickHandler = mAdapter.getTimerClickHandler()

        val playPauseButton: MaterialButton
        val resetButton: MaterialButton
        val stopButton: MaterialButton?
        val deleteButton: View

        mTimerView.setGeneralFonts(fonts.general, fonts.bold)

        when (viewType) {
            TimerAdapter.SINGLE_TIMER, TimerAdapter.MULTIPLE_TIMERS -> {
                val binding = TimerItemBinding.bind(view)
                resetButton = binding.resetButton
                deleteButton = binding.deleteTimerButton
                addTimeButton = binding.timerAddTimeButton
                removeTimeButton = binding.timerRemoveTimeButton
                circleContainer = binding.circleContainer
                timerTimeText = binding.timerTimeText
                playPauseButton = binding.playPauseButton
                stopButton = null
            }
            TimerAdapter.MULTIPLE_TIMERS_COMPACT -> {
                val compactBinding = TimerItemCompactBinding.bind(view)
                resetButton = compactBinding.resetButton
                deleteButton = compactBinding.deleteTimerButton
                addTimeButton = compactBinding.timerAddTimeButton
                removeTimeButton = compactBinding.timerRemoveTimeButton
                timerTimeText = compactBinding.timerTimeText
                playPauseButton = compactBinding.playPauseButton
                stopButton = compactBinding.stopButton
                circleContainer = null
            }
            else -> throw IllegalArgumentException("Unknown ViewType: " + viewType)
        }

        itemView.setOnClickListener { v ->
            val currentTime = SystemClock.elapsedRealtime()
            if (currentTime - mLastClickTime >= Utils.MIN_CLICK_INTERVAL) {
                mLastClickTime = currentTime
                timerClickHandler.displayBottomSheetDialog(getTimer()!!)
            }
        }

        val playPauseListener = View.OnClickListener { v ->
            Utils.performHapticFeedback(v, haptics!!.isVibrationsEnabled, HapticFeedbackConstantsCompat.VIRTUAL_KEY)
            timerClickHandler.onPlayPauseClicked(getTimer()!!)
        }

        resetButton.setOnClickListener { v ->
            Utils.performHapticFeedback(v, haptics!!.isVibrationsEnabled, HapticFeedbackConstantsCompat.VIRTUAL_KEY)
            timerClickHandler.onResetClicked(getTimer()!!)
        }

        deleteButton.setOnClickListener { v ->
            Utils.performHapticFeedback(v, haptics!!.isVibrationsEnabled, HapticFeedbackConstantsCompat.VIRTUAL_KEY)
            timerClickHandler.onDeleteClicked(getTimer()!!)
        }

        addTimeButton.setOnClickListener { v ->
            if (getTimer()!!.isReset()) {
                return@setOnClickListener
            }

            Utils.performHapticFeedback(v, haptics!!.isVibrationsEnabled, HapticFeedbackConstantsCompat.CLOCK_TICK)
            timerClickHandler.onAddTimeClicked(getTimer()!!, v)
        }

        removeTimeButton.setOnClickListener { v ->
            if (getTimer()!!.isReset()) {
                return@setOnClickListener
            }

            Utils.performHapticFeedback(v, haptics!!.isVibrationsEnabled, HapticFeedbackConstantsCompat.CLOCK_TICK)
            timerClickHandler.onRemoveTimeClicked(getTimer()!!, v)
        }

        if (circleContainer != null) {
            circleContainer.setOnClickListener(playPauseListener)
            circleContainer.setOnTouchListener(Utils.CircleTouchListener())
        } else {
            timerTimeText.setOnClickListener(playPauseListener)
        }

        playPauseButton.setOnClickListener(playPauseListener)

        if (stopButton != null) {
            stopButton.setOnClickListener { v ->
                Utils.performHapticFeedback(v, haptics!!.isVibrationsEnabled, HapticFeedbackConstantsCompat.CLOCK_TICK)
                timerClickHandler.onStopClicked(getTimer()!!)
            }
        }
    }

    fun applySettings() {
        val settings = mAdapter.getSettings()
        val fonts = mAdapter.getFonts()
        val screen = mAdapter.getScreen()
        val appLocale = mAdapter.getLocale()
        val typeface = if (fonts.timerFont != null) fonts.timerFont else fonts.bold
        val isSingleTimer = mViewType == TimerAdapter.SINGLE_TIMER

        mTimerView.checkIsLandscapePhone(screen.isLandscape && !screen.isTablet)
        mTimerView.checkIsSingleTimer(isSingleTimer)
        mTimerView.setTimerTimeFont(typeface)
        mTimerView.setLocale(appLocale)
        mTimerView.setTimerEndTimeFormatPattern(settings.timerEndTimeFormatPattern)
        mTimerView.displayDeleteButton(!settings.isSingleTimerMode && settings.isDeleteButtonDisplayed)
        mTimerView.displayTimerEndTime(settings.isTimerEndTimeDisplayed)
        mTimerView.setIndicatorColors(settings.colorPaused, settings.colorRunning, settings.colorExpired, settings.colorMissed)
        mTimerView.setIndicatorStateDisplay(settings.isIndicatorStateDisplay)

        if (mTimerView is TimerItem) {
            mTimerView.setButtonPosition(
                settings.areTimerButtonPositionsInverted, screen.isTablet, screen.isLandscape, isSingleTimer, screen.isRtl
            )
        } else if (mTimerView is TimerItemCompact) {
            mTimerView.setButtonPosition(settings.areTimerButtonPositionsInverted, screen.isRtl)
        }
    }

    fun onBind(timerId: Int, animate: Boolean) {
        mTimerId = timerId

        val timer = getTimer()
        if (timer != null) {
            mTimerView.bindTimer(timer, animate)
        }

        updateBackground()
    }

    fun updateBackground() {
        val position = bindingAdapterPosition

        if (position != RecyclerView.NO_POSITION && mAdapter != null) {
            val totalCount = mAdapter.getItemCount()
            val bgState: Drawable.ConstantState?

            if (mAdapter.getScreen().isTablet || totalCount <= 1) {
                bgState = mAdapter.getBgStandard()
            } else if (position == 0) {
                bgState = mAdapter.getBgStart()
            } else if (position == totalCount - 1) {
                bgState = mAdapter.getBgEnd()
            } else {
                bgState = mAdapter.getBgMiddle()
            }

            if (bgState != null) {
                itemView.background = bgState.newDrawable()
            }
        }
    }

    fun getTimerId(): Int {
        return mTimerId
    }

    fun getTimer(): Timer? {
        return DataModel.getDataModel().getTimer(getTimerId())
    }

    /**
     * Starts the timer update cycle if it is not already running.
     *
     *
     * This method ensures that only one instance of the update runnable is active.
     * and posts the runnable to begin periodic updates.
     */
    fun startUpdating() {
        stopUpdating()
        mTimerView.post(mUpdateRunnable)
    }

    /**
     * Stops the timer update cycle.
     *
     *
     * This method cancels any pending executions of the update runnable.
     */
    fun stopUpdating() {
        mTimerView.removeCallbacks(mUpdateRunnable)
    }

    companion object {
        private var mLastClickTime: Long = 0

        @JvmStatic
        fun getLastClickTime(): Long {
            return mLastClickTime
        }
    }
}
