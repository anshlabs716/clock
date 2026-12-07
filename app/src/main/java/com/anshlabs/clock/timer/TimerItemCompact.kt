// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.timer

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.TextView

import com.anshlabs.clock.data.Timer
import com.anshlabs.clock.databinding.TimerItemCompactBinding
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.BaseProgressIndicator

class TimerItemCompact : BaseTimerItem {

    private lateinit var mBinding: TimerItemCompactBinding

    constructor(context: Context) : this(context, null)

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)

    override fun onFinishInflate() {
        super.onFinishInflate()

        if (isInEditMode) {
            // Skip logic during Android Studio preview
            return
        }

        mBinding = TimerItemCompactBinding.bind(this)

        onFinishInflateShared()
    }

    fun setButtonPosition(areTimerButtonPositionsInverted: Boolean, isRtl: Boolean) {
        if (areTimerButtonPositionsInverted) {
            mBinding.timerControlsContainer.layoutDirection = if (isRtl)
                View.LAYOUT_DIRECTION_LTR
            else
                View.LAYOUT_DIRECTION_RTL
        } else {
            mBinding.timerControlsContainer.layoutDirection = View.LAYOUT_DIRECTION_LOCALE
        }
    }

    override fun onTimerButtonsUpdated(state: Timer.State) {
        if (mIsAddTimeZero || mIsRemoveTimeZero) {
            mBinding.playPauseButton.visibility = View.VISIBLE
            mBinding.stopButton.visibility = View.GONE
            return
        }

        mBinding.playPauseButton.visibility = if (state == Timer.State.RUNNING ||
            state == Timer.State.PAUSED ||
            state == Timer.State.EXPIRED ||
            state == Timer.State.MISSED
        ) View.GONE else View.VISIBLE

        mBinding.stopButton.visibility =
            if (state == Timer.State.EXPIRED || state == Timer.State.MISSED) View.VISIBLE else View.GONE
    }

    override fun onTimerTopUpdated() {
        if (mIsIndicatorStateDisplayed || !mLastLabel!!.isEmpty()) {
            mBinding.timerTop.visibility = View.VISIBLE
        } else {
            mBinding.timerTop.visibility = View.GONE
        }
    }

    override fun getTimeText(): TextView = mBinding.timerTimeText
    override fun getLabelText(): TextView = mBinding.timerLabel
    override fun getEndTimeText(): TextView = mBinding.timerEndTime
    override fun getAddTimeButton(): MaterialButton = mBinding.timerAddTimeButton
    override fun getRemoveTimeButton(): MaterialButton = mBinding.timerRemoveTimeButton
    override fun getIndicatorState(): View = mBinding.timerIndicatorState
    override fun getProgressIndicator(): BaseProgressIndicator<*> = mBinding.linearProgressIndicator
    override fun getResetButton(): View = mBinding.resetButton
    override fun getDeleteButton(): View = mBinding.deleteTimerButton
    override fun getPlayPauseButton(): MaterialButton = mBinding.playPauseButton
    override fun getRemoveTimeHiddenVisibility(): Int = View.GONE
}
