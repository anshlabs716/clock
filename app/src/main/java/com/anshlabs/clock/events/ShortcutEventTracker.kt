/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.events

import android.content.Context
import android.content.pm.ShortcutManager
import android.os.Build
import android.util.ArraySet

import androidx.annotation.RequiresApi
import androidx.annotation.StringRes

import com.anshlabs.clock.DeskClockApplication
import com.anshlabs.clock.R
import com.anshlabs.clock.uidata.UiDataModel

@RequiresApi(Build.VERSION_CODES.N_MR1)
class ShortcutEventTracker : EventTracker {

    private val mShortcutManager: ShortcutManager
    private val shortcuts = ArraySet<String>(5)
    private val mUiDataModel: UiDataModel

    init {
        val appContext: Context = DeskClockApplication.getAppContext()
        mShortcutManager = appContext.getSystemService(ShortcutManager::class.java)
        mUiDataModel = UiDataModel.getUiDataModel()
        shortcuts.add(mUiDataModel.getShortcutId(R.string.category_alarm, R.string.action_create))
        shortcuts.add(mUiDataModel.getShortcutId(R.string.category_timer, R.string.action_create))
        shortcuts.add(mUiDataModel.getShortcutId(R.string.category_stopwatch, R.string.action_pause))
        shortcuts.add(mUiDataModel.getShortcutId(R.string.category_stopwatch, R.string.action_start))
        shortcuts.add(mUiDataModel.getShortcutId(R.string.category_screensaver, R.string.action_show))
    }

    override fun sendEvent(@StringRes category: Int, @StringRes action: Int, @StringRes label: Int) {
        val shortcutId = mUiDataModel.getShortcutId(category, action)
        if (shortcuts.contains(shortcutId)) {
            mShortcutManager.reportShortcutUsed(shortcutId)
        }
    }
}
