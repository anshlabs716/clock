/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.controller

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences

import com.anshlabs.clock.events.EventTracker
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.Utils.enforceMainLooper

import androidx.annotation.StringRes

/**
 * Interactions with Android framework components responsible for part of the user experience are
 * handled via this singleton.
 */
class Controller private constructor() {

    /**
     * The controller that dispatches app events to event trackers.
     */
    private var mEventController: EventController? = null

    /**
     * The controller that interacts with voice interaction sessions on M+.
     */
    private var mVoiceController: VoiceController? = null

    /**
     * The controller that creates and updates launcher shortcuts on N MR1+
     */
    private var mShortcutController: ShortcutController? = null

    fun init(context: Context, prefs: SharedPreferences) {
        mEventController = EventController()
        mVoiceController = VoiceController()
        if (SdkUtils.isAtLeastAndroid71()) {
            mShortcutController = ShortcutController(context, prefs)
        }
    }

    //
    // Event Tracking
    //

    /**
     * @param eventTracker to be registered for tracking application events
     */
    fun addEventTracker(eventTracker: EventTracker) {
        enforceMainLooper()
        mEventController!!.addEventTracker(eventTracker)
    }

    /**
     * Tracks an event. Events have a category, action and label. This method can be used to track
     * events such as button presses or other user interactions with your application.
     *
     * @param category resource id of event category
     * @param action   resource id of event action
     * @param label    resource id of event label
     */
    fun sendEvent(@StringRes category: Int, @StringRes action: Int, @StringRes label: Int) {
        mEventController!!.sendEvent(category, action, label)
    }

    //
    // Voice Interaction
    //

    fun notifyVoiceSuccess(activity: Activity, message: String) {
        mVoiceController!!.notifyVoiceSuccess(activity, message)
    }

    fun notifyVoiceFailure(activity: Activity, message: String) {
        mVoiceController!!.notifyVoiceFailure(activity, message)
    }

    //
    // Shortcuts
    //

    fun updateShortcuts() {
        enforceMainLooper()
        if (mShortcutController != null && SdkUtils.isAtLeastAndroid71()) {
            mShortcutController!!.updateShortcuts()
        }
    }

    companion object {
        private val sController = Controller()

        @JvmStatic
        fun getController(): Controller {
            return sController
        }
    }
}
