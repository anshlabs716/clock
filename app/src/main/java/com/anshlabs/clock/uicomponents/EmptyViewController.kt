/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.uicomponents

import android.view.View

import androidx.transition.Fade
import androidx.transition.Transition
import androidx.transition.TransitionSet

/**
 * Controller that displays empty view and handles animation appropriately.
 */
class EmptyViewController(contentView: View, emptyView: View) {

    private val mEmptyViewTransition: Transition
    private val mContentView: View = contentView
    private val mEmptyView: View = emptyView
    private var mIsEmpty = false

    init {
        /**
         * Constructor of the controller.
         *
         * @param contentView The view that should be displayed when empty view is hidden.
         * @param emptyView   The view that should be displayed when main view is empty.
         */
        mEmptyViewTransition = TransitionSet()
            .setOrdering(TransitionSet.ORDERING_SEQUENTIAL)
            .addTarget(contentView)
            .addTarget(emptyView)
            .addTransition(Fade(Fade.OUT))
            .addTransition(Fade(Fade.IN))
    }

    /**
     * Sets the visibility state for the content and empty views.
     *
     * <p>Note: This method only updates visibility immediately. If an animation is desired,
     * a TransitionManager must be triggered by the caller before invoking this method.</p>
     *
     * @param isEmpty Whether the controller should transition into the empty state.
     */
    fun setEmpty(isEmpty: Boolean) {
        if (mIsEmpty == isEmpty) {
            return
        }
        mIsEmpty = isEmpty

        mEmptyView.visibility = if (mIsEmpty) View.VISIBLE else View.GONE
        mContentView.visibility = if (mIsEmpty) View.GONE else View.VISIBLE
    }

    fun isEmpty(): Boolean {
        return mIsEmpty
    }

    fun getTransition(): Transition {
        return mEmptyViewTransition
    }
}
