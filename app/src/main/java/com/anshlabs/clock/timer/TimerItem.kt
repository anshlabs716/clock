/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.timer

import android.content.Context
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.TextView

import com.anshlabs.clock.databinding.TimerItemBinding
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.BaseProgressIndicator

class TimerItem : BaseTimerItem {

    private lateinit var mBinding: TimerItemBinding

    constructor(context: Context) : this(context, null)

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs)

    override fun onFinishInflate() {
        super.onFinishInflate()

        if (isInEditMode) {
            // Skip logic during Android Studio preview
            return
        }

        mBinding = TimerItemBinding.bind(this)

        onFinishInflateShared()
    }

    fun setButtonPosition(areTimerButtonPositionsInverted: Boolean, isTablet: Boolean, isLandscape: Boolean,
                          isSingleTimer: Boolean, isRtl: Boolean) {

        if (areTimerButtonPositionsInverted) {
            mBinding.root.layoutDirection = if (isRtl) View.LAYOUT_DIRECTION_LTR else View.LAYOUT_DIRECTION_RTL
        } else {
            mBinding.root.layoutDirection = View.LAYOUT_DIRECTION_LOCALE
        }

        if (isSingleTimer) {
            mBinding.timerEndTime.gravity = Gravity.CENTER
        } else if (!isTablet && isLandscape) {
            mBinding.timerEndTime.gravity = if (areTimerButtonPositionsInverted)
                Gravity.END or Gravity.CENTER_VERTICAL
            else
                Gravity.START or Gravity.CENTER_VERTICAL
        } else {
            mBinding.timerEndTime.gravity = if (areTimerButtonPositionsInverted)
                Gravity.START or Gravity.CENTER_VERTICAL
            else
                Gravity.END or Gravity.CENTER_VERTICAL
        }

        mBinding.timerLabel.layoutDirection = View.LAYOUT_DIRECTION_LOCALE
        mBinding.timerIndicatorState.layoutDirection = View.LAYOUT_DIRECTION_LOCALE
    }

    override fun getTimeText(): TextView = mBinding.timerTimeText
    override fun getLabelText(): TextView = mBinding.timerLabel
    override fun getEndTimeText(): TextView = mBinding.timerEndTime
    override fun getAddTimeButton(): MaterialButton = mBinding.timerAddTimeButton
    override fun getRemoveTimeButton(): MaterialButton = mBinding.timerRemoveTimeButton
    override fun getIndicatorState(): View = mBinding.timerIndicatorState
    override fun getProgressIndicator(): BaseProgressIndicator<*> = mBinding.circularProgressIndicator!!
    override fun getResetButton(): View = mBinding.resetButton
    override fun getDeleteButton(): View = mBinding.deleteTimerButton
    override fun getPlayPauseButton(): MaterialButton = mBinding.playPauseButton
    override fun getRemoveTimeHiddenVisibility(): Int = View.INVISIBLE
}
