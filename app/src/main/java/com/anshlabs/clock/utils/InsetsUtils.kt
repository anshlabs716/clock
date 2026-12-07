// SPDX-License-Identifier: GPL-3.0-only

// Source: Android Developers, Chris Banes
// https://medium.com/androiddevelopers/windowinsets-listeners-to-layouts-8f9ccc8fa4d1
// Converted to Java and slightly modified

package com.anshlabs.clock.utils

import android.content.Context
import android.os.Build
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.WindowMetrics

import androidx.annotation.RequiresApi
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * Utility class for handling window insets in a consistent and reusable way.
 * <p>
 * This class provides helper methods to apply system window insets
 * (such as status bar, navigation bar, and display cutouts) to views
 * while preserving their initial padding.
 * <p>
 * It ensures that insets are requested when the view is attached to the window,
 * making it safe to call from early lifecycle methods such as onCreate().</p>
 */
class InsetsUtils {

    /**
     * Interface for the inset listener.
     */
    interface OnApplyWindowInsetsListener {
        fun onApply(v: View, insets: WindowInsetsCompat)
    }

    companion object {

        /**
         * Method to apply insets to a view.
         */
        @JvmStatic
        fun doOnApplyWindowInsets(view: View, listener: OnApplyWindowInsetsListener) {
            ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
                listener.onApply(v, insets)
                WindowInsetsCompat.CONSUMED
            }

            requestApplyInsetsWhenAttached(view)
        }

        /**
         * Request insets to be applied when the view is attached.
         */
        private fun requestApplyInsetsWhenAttached(view: View) {
            if (view.isAttachedToWindow) {
                // If the view is already attached, the insets are applied immediately
                ViewCompat.requestApplyInsets(view)
            } else {
                // If the view is not attached, we add a listener to wait for the attachment
                view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                    override fun onViewAttachedToWindow(v: View) {
                        v.removeOnAttachStateChangeListener(this)
                        ViewCompat.requestApplyInsets(v)
                    }

                    override fun onViewDetachedFromWindow(v: View) {
                    }
                })
            }
        }

        /**
         * Some flip phones do not report the cameras of the cover screen in the window insets
         * when the app uses the full cover screen, but the window metrics do.
         *
         * @return the height of the display cutout at the bottom of the window, or 0 if there is none.
         */
        @JvmStatic
        fun getBottomCutoutHeight(context: Context): Int {
            if (!SdkUtils.isAtLeastAndroid11()) {
                return 0
            }

            val windowManager = context.getSystemService(WindowManager::class.java)
                ?: return 0

            return getBottomCutoutHeight(windowManager.currentWindowMetrics)
        }

        /**
         * @return the bottom display cutout inset of the given window metrics, never more than the window height.
         */
        @RequiresApi(Build.VERSION_CODES.R)
        @JvmStatic
        fun getBottomCutoutHeight(windowMetrics: WindowMetrics): Int {
            val cutoutHeight = windowMetrics.windowInsets.getInsets(WindowInsets.Type.displayCutout()).bottom
            return Math.min(cutoutHeight, windowMetrics.bounds.height())
        }
    }
}
