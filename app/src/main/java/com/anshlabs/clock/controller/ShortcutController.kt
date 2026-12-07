/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.controller

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.os.Build
import android.provider.AlarmClock

import androidx.annotation.RequiresApi
import androidx.annotation.StringRes

import com.anshlabs.clock.DeskClock
import com.anshlabs.clock.R
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.data.Stopwatch
import com.anshlabs.clock.data.StopwatchListener
import com.anshlabs.clock.events.Events
import com.anshlabs.clock.events.ShortcutEventTracker
import com.anshlabs.clock.screensaver.ScreensaverActivity
import com.anshlabs.clock.stopwatch.StopwatchReceiver
import com.anshlabs.clock.uidata.UiDataModel
import com.anshlabs.clock.utils.DeviceUtils
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.Utils

import java.util.ArrayList
import java.util.Collections

@RequiresApi(Build.VERSION_CODES.N_MR1)
internal class ShortcutController(context: Context, prefs: SharedPreferences) {

    private val mComponentName: ComponentName
    private val mShortcutManager: ShortcutManager
    private val mContext: Context
    private val mPrefs: SharedPreferences
    private val mDataModel: DataModel
    private val mUiDataModel: UiDataModel

    init {
        mContext = context
        mPrefs = prefs
        mComponentName = ComponentName(context, DeskClock::class.java)
        mShortcutManager = context.getSystemService(ShortcutManager::class.java)
        mDataModel = DataModel.getDataModel()
        mUiDataModel = UiDataModel.getUiDataModel()
        Controller.getController().addEventTracker(ShortcutEventTracker())
        mDataModel.addStopwatchListener(StopwatchWatcher())
    }

    fun updateShortcuts() {
        val localizedContext = Utils.getLocalizedContext(mContext, SettingsDAO.getLanguageCode(mPrefs))

        if (!DeviceUtils.isUserUnlocked(localizedContext)) {
            return
        }

        try {
            val dynamicShortcuts = ArrayList<ShortcutInfo>()
            val disabledShortcutIds = ArrayList<String>()

            if (SettingsDAO.isAlarmTabVisible(mPrefs)) {
                dynamicShortcuts.add(createNewAlarmShortcut())
            } else {
                disabledShortcutIds.add(mUiDataModel.getShortcutId(R.string.category_alarm, R.string.action_create))
            }

            if (SettingsDAO.isTimerTabVisible(mPrefs)) {
                dynamicShortcuts.add(createNewTimerShortcut())
            } else {
                disabledShortcutIds.add(mUiDataModel.getShortcutId(R.string.category_timer, R.string.action_create))
            }

            if (SettingsDAO.isStopwatchTabVisible(mPrefs)) {
                dynamicShortcuts.add(createStopwatchShortcut())
            } else {
                disabledShortcutIds.add(mUiDataModel.getShortcutId(R.string.category_stopwatch, R.string.action_start))
                disabledShortcutIds.add(mUiDataModel.getShortcutId(R.string.category_stopwatch, R.string.action_pause))
            }

            dynamicShortcuts.add(createScreensaverShortcut())

            mShortcutManager.setDynamicShortcuts(dynamicShortcuts)

            if (disabledShortcutIds.isNotEmpty()) {
                mShortcutManager.disableShortcuts(disabledShortcutIds, localizedContext.getString(R.string.shortcut_disabled))
            }

            val enabledShortcutIds = ArrayList<String>()
            for (info in dynamicShortcuts) {
                enabledShortcutIds.add(info.id)
            }

            mShortcutManager.enableShortcuts(enabledShortcutIds)
        } catch (e: IllegalStateException) {
            LogUtils.wtf(e)
        }
    }

    private fun createNewAlarmShortcut(): ShortcutInfo {
        val localizedContext = Utils.getLocalizedContext(mContext, SettingsDAO.getLanguageCode(mPrefs))

        val intent = Intent(AlarmClock.ACTION_SET_ALARM)
            .setClass(localizedContext, HandleApiCalls::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(Events.EXTRA_EVENT_LABEL, R.string.label_shortcut)
        val setAlarmShortcut = mUiDataModel.getShortcutId(R.string.category_alarm, R.string.action_create)

        return ShortcutInfo.Builder(localizedContext, setAlarmShortcut)
            .setIcon(Icon.createWithResource(localizedContext, R.drawable.shortcut_new_alarm))
            .setActivity(mComponentName)
            .setShortLabel(localizedContext.getString(R.string.shortcut_new_alarm_short))
            .setLongLabel(localizedContext.getString(R.string.shortcut_new_alarm_long))
            .setIntent(intent)
            .setRank(0)
            .build()
    }

    private fun createNewTimerShortcut(): ShortcutInfo {
        val localizedContext = Utils.getLocalizedContext(mContext, SettingsDAO.getLanguageCode(mPrefs))

        val intent = Intent(AlarmClock.ACTION_SET_TIMER)
            .setClass(localizedContext, HandleApiCalls::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(Events.EXTRA_EVENT_LABEL, R.string.label_shortcut)
        val setTimerShortcut = mUiDataModel.getShortcutId(R.string.category_timer, R.string.action_create)

        return ShortcutInfo.Builder(localizedContext, setTimerShortcut)
            .setIcon(Icon.createWithResource(localizedContext, R.drawable.shortcut_new_timer))
            .setActivity(mComponentName)
            .setShortLabel(localizedContext.getString(R.string.shortcut_new_timer_short))
            .setLongLabel(localizedContext.getString(R.string.shortcut_new_timer_long))
            .setIntent(intent)
            .setRank(1)
            .build()
    }

    private fun createStopwatchShortcut(): ShortcutInfo {
        val localizedContext = Utils.getLocalizedContext(mContext, SettingsDAO.getLanguageCode(mPrefs))

        @StringRes val action = if (mDataModel.getStopwatch().isRunning()) R.string.action_pause
        else R.string.action_start
        val shortcutId = mUiDataModel.getShortcutId(R.string.category_stopwatch, action)
        val shortcut = ShortcutInfo.Builder(localizedContext, shortcutId)
            .setIcon(Icon.createWithResource(localizedContext, R.drawable.shortcut_stopwatch))
            .setActivity(mComponentName)
            .setRank(2)
        val intent: Intent

        if (mDataModel.getStopwatch().isRunning()) {
            intent = Intent(StopwatchReceiver.ACTION_PAUSE_STOPWATCH).putExtra(Events.EXTRA_EVENT_LABEL, R.string.label_shortcut)
            shortcut.setShortLabel(localizedContext.getString(R.string.shortcut_pause_stopwatch_short)).setLongLabel(localizedContext.getString(R.string.shortcut_pause_stopwatch_long))
        } else {
            intent = Intent(StopwatchReceiver.ACTION_START_STOPWATCH).putExtra(Events.EXTRA_EVENT_LABEL, R.string.label_shortcut)
            shortcut.setShortLabel(localizedContext.getString(R.string.shortcut_start_stopwatch_short)).setLongLabel(localizedContext.getString(R.string.shortcut_start_stopwatch_long))
        }

        intent.setClass(localizedContext, HandleShortcuts::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        return shortcut.setIntent(intent).build()
    }

    private fun createScreensaverShortcut(): ShortcutInfo {
        val localizedContext = Utils.getLocalizedContext(mContext, SettingsDAO.getLanguageCode(mPrefs))

        val intent = Intent(Intent.ACTION_MAIN)
            .setClass(localizedContext, ScreensaverActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(Events.EXTRA_EVENT_LABEL, R.string.label_shortcut)
        val screensaverShortcut = mUiDataModel.getShortcutId(R.string.category_screensaver, R.string.action_show)

        return ShortcutInfo.Builder(localizedContext, screensaverShortcut)
            .setIcon(Icon.createWithResource(localizedContext, R.drawable.shortcut_screensaver))
            .setActivity(mComponentName)
            .setShortLabel(localizedContext.getString(R.string.shortcut_start_screensaver_short))
            .setLongLabel(localizedContext.getString(R.string.shortcut_start_screensaver_long))
            .setIntent(intent)
            .setRank(3)
            .build()
    }

    private inner class StopwatchWatcher : StopwatchListener {
        override fun stopwatchUpdated(after: Stopwatch) {
            if (!DeviceUtils.isUserUnlocked(mContext)) {
                return
            }

            try {
                mShortcutManager.updateShortcuts(Collections.singletonList(createStopwatchShortcut()))
            } catch (e: IllegalStateException) {
                LogUtils.wtf(e)
            }
        }
    }
}
