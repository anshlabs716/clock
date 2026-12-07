/*
 * SPDX-License-Identifier: Apache-2.0
 * Source: https://github.com/dipanshukr/Viewpager-Transformation/wiki/Vertical-Flip-Transformation
 * modified
 */

package com.anshlabs.clock.uicomponents.pagetransformers

import android.view.View
import android.view.View.INVISIBLE
import android.view.View.VISIBLE

import androidx.viewpager.widget.ViewPager

class FlipPageTransformer : ViewPager.PageTransformer {
    override fun transformPage(view: View, position: Float) {
        val pageWidth = view.width

        view.translationX = -position * pageWidth
        view.cameraDistance = 12000f

        if (position < 0.5 && position > -0.5) {
            view.visibility = VISIBLE
        } else {
            view.visibility = INVISIBLE
        }

        if (position < -1) { // [-Infinity,-1)
            // This page is way off-screen to the left.
            view.alpha = 0f
        } else if (position <= 0) { // [-1,0]
            view.alpha = 1f
            view.rotationY = 180 * (1 - Math.abs(position) + 1)
        } else if (position <= 1) { // (0,1]
            view.alpha = 1f
            view.rotationY = -180 * (1 - Math.abs(position) + 1)
        } else { // (1,+Infinity]
            // This page is way off-screen to the right.
            view.alpha = 0f
        }
    }
}
