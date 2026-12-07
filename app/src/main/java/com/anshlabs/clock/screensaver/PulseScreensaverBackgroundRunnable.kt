// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.screensaver

import android.animation.Animator
import android.animation.AnimatorSet
import android.view.View
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.Interpolator

import com.anshlabs.clock.utils.AnimatorUtils.Companion.getAlphaAnimator
import com.anshlabs.clock.uidata.UiDataModel
import com.anshlabs.clock.utils.Utils

/**
 * Runnable responsible for animating the screensaver background to prevent burn-in.
 *
 *
 * This animation performs a subtle fade-out / fade-in.
 * This creates a gentle "breathing" effect that periodically refreshes the pixels.
 *
 *
 * The animation is triggered periodically using UiDataModel's half-minute callbacks,
 * keeping it synchronized with the clock movement animation.
 */
class PulseScreensaverBackgroundRunnable(backgroundView: View, uiDataModel: UiDataModel) : Runnable {

    /**
     * Accelerate the hide animation.
     */
    private val mAcceleration: Interpolator = AccelerateInterpolator()

    /**
     * Decelerate the show animation.
     */
    private val mDeceleration: Interpolator = DecelerateInterpolator()

    private val mBackgroundView: View = backgroundView
    private var mActiveAnimator: Animator? = null
    private val mUiDataModel: UiDataModel = uiDataModel

    fun start() {
        stop()
        mUiDataModel.addHalfMinuteCallback(this, -FADE_TIME)
    }

    fun stop() {
        mUiDataModel.removePeriodicCallback(this)
        if (mActiveAnimator != null) {
            mActiveAnimator!!.end()
            mActiveAnimator = null
        }
    }

    override fun run() {
        Utils.enforceMainLooper()

        // Fade out + slight zoom out
        val hide = AnimatorSet()
        hide.setDuration(FADE_TIME)
        hide.setInterpolator(mAcceleration)
        hide.play(getAlphaAnimator(mBackgroundView, 1f, 0f))

        // Fade in + zoom in
        val show = AnimatorSet()
        show.setDuration(FADE_TIME)
        show.setInterpolator(mDeceleration)
        show.play(getAlphaAnimator(mBackgroundView, 0f, 1f))

        val all = AnimatorSet()
        all.play(show).after(hide)

        mActiveAnimator = all
        mActiveAnimator!!.start()
    }

    companion object {
        /**
         * The duration over which the fade in/out animations occur.
         */
        private const val FADE_TIME = 3000L
    }
}
