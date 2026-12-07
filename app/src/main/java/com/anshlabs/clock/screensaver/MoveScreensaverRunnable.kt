/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.screensaver

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.view.View
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.Interpolator

import com.anshlabs.clock.utils.AnimatorUtils.Companion.getAlphaAnimator
import com.anshlabs.clock.utils.AnimatorUtils.Companion.getScaleAnimator
import com.anshlabs.clock.uidata.UiDataModel
import com.anshlabs.clock.utils.Utils

/**
 * This runnable chooses a random initial position for [mSaverView] within
 * [mContentView] if [mSaverView] is transparent. It also schedules itself to run
 * each minute, at which time [mSaverView] is faded out, set to a new random location, and
 * faded in.
 */
class MoveScreensaverRunnable(contentView: View, saverView: View, uiDataModel: UiDataModel) : Runnable {

    /**
     * Accelerate the hide animation.
     */
    private val mAcceleration: Interpolator = AccelerateInterpolator()

    /**
     * Decelerate the show animation.
     */
    private val mDeceleration: Interpolator = DecelerateInterpolator()

    /**
     * The container that houses [mSaverView].
     */
    private val mContentView: View = contentView

    /**
     * The display within the [mContentView] that is randomly positioned.
     */
    private val mSaverView: View = saverView

    /**
     * Tracks the currently executing animation if any; used to gracefully stop the animation.
     */
    private var mActiveAnimator: Animator? = null

    private val mUiDataModel: UiDataModel = uiDataModel

    /**
     * Start or restart the random movement of the saver view within the content view.
     */
    fun start() {
        // Stop any existing animations or callbacks.
        stop()

        // Reset the alpha to 0 so saver view will be randomly positioned within the new bounds.
        mSaverView.setAlpha(0f)

        // Execute the position updater runnable to choose the first random position of saver view.
        run()

        // Schedule callbacks every minute to adjust the position of mSaverView.
        mUiDataModel.addHalfMinuteCallback(this, -FADE_TIME)
    }

    /**
     * Stop the random movement of the saver view within the content view.
     */
    fun stop() {
        mUiDataModel.removePeriodicCallback(this)

        // End any animation currently running.
        if (mActiveAnimator != null) {
            mActiveAnimator!!.end()
            mActiveAnimator = null
        }
    }

    override fun run() {
        Utils.enforceMainLooper()

        val selectInitialPosition = mSaverView.getAlpha() == 0f
        if (selectInitialPosition) {
            // When selecting an initial position for the saver view the width and height of
            // mContentView are untrustworthy if this was caused by a configuration change. To
            // combat this, we position the mSaverView randomly within the smallest box that is
            // guaranteed to work.
            val smallestDim = Math.min(mContentView.getWidth(), mContentView.getHeight())
            val newX = getRandomPoint((smallestDim - mSaverView.getWidth()).toFloat())
            val newY = getRandomPoint((smallestDim - mSaverView.getHeight()).toFloat())

            mSaverView.setX(newX)
            mSaverView.setY(newY)
            mActiveAnimator = getAlphaAnimator(mSaverView, 0f, 1f)
            mActiveAnimator!!.setDuration(FADE_TIME)
            mActiveAnimator!!.setInterpolator(mDeceleration)
        } else {
            // Select a new random position anywhere in mContentView that will fit mSaverView.
            val newX = getRandomPoint((mContentView.getWidth() - mSaverView.getWidth()).toFloat())
            val newY = getRandomPoint((mContentView.getHeight() - mSaverView.getHeight()).toFloat())

            // Fade out and shrink the saver view.
            val hide = AnimatorSet()
            hide.setDuration(FADE_TIME)
            hide.setInterpolator(mAcceleration)
            hide.play(getAlphaAnimator(mSaverView, 1f, 0f))
                .with(getScaleAnimator(mSaverView, 1f, 0.85f))

            // Fade in and grow the saver view after altering its position.
            val show = AnimatorSet()
            show.setDuration(FADE_TIME)
            show.setInterpolator(mDeceleration)
            show.play(getAlphaAnimator(mSaverView, 0f, 1f))
                .with(getScaleAnimator(mSaverView, 0.85f, 1f))
            show.addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationStart(animation: Animator) {
                    mSaverView.setX(newX)
                    mSaverView.setY(newY)
                }
            })

            // Execute hide followed by show.
            val all = AnimatorSet()
            all.play(show).after(hide)
            mActiveAnimator = all
        }
        mActiveAnimator!!.start()
    }

    companion object {
        /**
         * The duration over which the fade in/out animations occur.
         */
        private const val FADE_TIME = 3000L

        /**
         * @return a random integer between 0 and the `maximum` exclusive.
         */
        private fun getRandomPoint(maximum: Float): Float {
            return (Math.random() * maximum).toInt().toFloat()
        }
    }
}
