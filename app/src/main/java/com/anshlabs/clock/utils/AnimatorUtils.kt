/*
 * Copyright (C) 2014 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.utils

import android.animation.ArgbEvaluator
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.TypeEvaluator
import android.animation.ValueAnimator
import android.view.View
import android.view.animation.Interpolator

import androidx.interpolator.view.animation.FastOutSlowInInterpolator

class AnimatorUtils {

    companion object {

        @JvmField
        val INTERPOLATOR_FAST_OUT_SLOW_IN: Interpolator = FastOutSlowInInterpolator()

        @JvmField
        @Suppress("UNCHECKED_CAST")
        val ARGB_EVALUATOR: TypeEvaluator<Int> = ArgbEvaluator() as TypeEvaluator<Int>

        const val SHORT_ANIMATION_DURATION = 200L

        const val MEDIUM_ANIMATION_DURATION = 300L

        @JvmStatic
        fun getScaleAnimator(view: View, vararg values: Float): ValueAnimator {
            return ObjectAnimator.ofPropertyValuesHolder(
                view,
                PropertyValuesHolder.ofFloat(View.SCALE_X, *values),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, *values))
        }

        @JvmStatic
        fun getAlphaAnimator(view: View, vararg values: Float): ValueAnimator {
            return ObjectAnimator.ofFloat(view, View.ALPHA, *values)
        }
    }
}
