/*
 * SPDX-License-Identifier: Apache-2.0
 * Source: https://github.com/dipanshukr/Viewpager-Transformation/wiki/Gate-Transformation
 * modified
 */

package com.anshlabs.clock.uicomponents.pagetransformers

import android.view.View
import android.view.View.INVISIBLE
import android.view.View.VISIBLE

import androidx.viewpager.widget.ViewPager

class GatePageTransformer : ViewPager.PageTransformer {
    override fun transformPage(view: View, position: Float) {
        val pageWidth = view.width

        view.translationX = -position * pageWidth

        if (position < -1) { // [-Infinity,-1)
            // This page is way off-screen to the left.
            view.alpha = 0f
            view.visibility = INVISIBLE
        } else if (position <= 0) { // [-1,0]
            view.visibility = VISIBLE
            view.alpha = 1f
            view.pivotX = 0f
            view.rotationY = 90 * Math.abs(position)
        } else if (position <= 1) { // (0,1]
            view.visibility = VISIBLE
            view.alpha = 1f
            view.pivotX = pageWidth.toFloat()
            view.rotationY = -90 * Math.abs(position)
        } else { // (1,+Infinity]
            // This page is way off-screen to the right.
            view.alpha = 0f
            view.visibility = INVISIBLE
        }
    }
}
