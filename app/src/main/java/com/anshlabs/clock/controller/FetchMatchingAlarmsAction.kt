/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.controller

import android.app.Activity
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock

import com.anshlabs.clock.R
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.provider.ClockContract
import com.anshlabs.clock.provider.AlarmInstance
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.Utils

import java.text.DateFormatSymbols
import java.util.ArrayList
import java.util.Calendar

/**
 * Returns a list of alarms that are specified by the intent
 * processed by HandleDeskClockApiCalls
 * if there are more than 1 matching alarms and the SEARCH_MODE is not ALL
 * we show a picker UI dialog
 */
internal class FetchMatchingAlarmsAction(
    context: Context,
    alarms: List<Alarm>,
    private val mIntent: Intent,
    private val mActivity: Activity?
) : Runnable {

    private val mContext: Context = context
    private val mAlarms: List<Alarm>

    // Only enabled alarms are passed
    private val mMatchingAlarms: MutableList<Alarm> = ArrayList()

    init {
        mAlarms = alarms
    }

    override fun run() {
        Utils.enforceNotMainLooper()

        val searchMode = mIntent.getStringExtra(AlarmClock.EXTRA_ALARM_SEARCH_MODE)
        // If search mode isn't specified show all alarms in the UI picker
        if (searchMode == null) {
            mMatchingAlarms.addAll(mAlarms)
            return
        }

        val cr = mContext.contentResolver
        when (searchMode) {
            AlarmClock.ALARM_SEARCH_MODE_TIME -> {
                // At least one of these has to be specified in this search mode.
                val hour = mIntent.getIntExtra(AlarmClock.EXTRA_HOUR, -1)
                // If minutes weren't specified default to 0
                val minutes = mIntent.getIntExtra(AlarmClock.EXTRA_MINUTES, 0)
                val isPm = mIntent.getBooleanExtra(AlarmClock.EXTRA_IS_PM, false)
                var badInput = hour < 0 || hour > 23 || minutes < 0 || minutes > 59
                badInput = badInput or (isPm && hour > 12)
                if (badInput) {
                    val amPm = DateFormatSymbols().amPmStrings
                    val amPmText = if (isPm) amPm[1] else amPm[0]
                    val reason = mContext.getString(R.string.invalid_time, hour, minutes, amPmText)
                    notifyFailureAndLog(reason, mActivity)
                    return
                }
                val hour24 = if (isPm && hour < 12) (hour + 12) else hour

                // There might be multiple alarms at the same time
                for (alarm in mAlarms) {
                    if (alarm.hour == hour24 && alarm.minutes == minutes) {
                        mMatchingAlarms.add(alarm)
                    }
                }
                if (mMatchingAlarms.isEmpty()) {
                    val reason = mContext.getString(R.string.no_alarm_at, hour24, minutes)
                    notifyFailureAndLog(reason, mActivity)
                }
            }
            AlarmClock.ALARM_SEARCH_MODE_NEXT -> {
                // Match currently firing alarms before scheduled alarms.
                for (alarm in mAlarms) {
                    val alarmInstance = AlarmInstance.getNextUpcomingInstanceByAlarmId(cr, alarm.id)
                    if (alarmInstance != null && alarmInstance.mAlarmState == AlarmInstance.FIRED_STATE) {
                        mMatchingAlarms.add(alarm)
                    }
                }
                if (mMatchingAlarms.isNotEmpty()) {
                    // Return the matched firing alarms
                    return
                }
                val nextAlarm = AlarmInstance.getNextFiringAlarm(mContext)
                if (nextAlarm == null) {
                    val reason = mContext.getString(R.string.no_scheduled_alarms)
                    notifyFailureAndLog(reason, mActivity)
                    return
                }

                // Get time from nextAlarm and see if there are any other alarms matching this time
                val nextTime = nextAlarm.getAlarmTime()
                val alarmsFiringAtSameTime = getAlarmsByHourMinutes(
                    nextTime.get(Calendar.HOUR_OF_DAY), nextTime.get(Calendar.MINUTE), cr)
                // There might be multiple alarms firing next
                mMatchingAlarms.addAll(alarmsFiringAtSameTime)
            }
            AlarmClock.ALARM_SEARCH_MODE_ALL -> mMatchingAlarms.addAll(mAlarms)
            AlarmClock.ALARM_SEARCH_MODE_LABEL -> {
                // EXTRA_MESSAGE has to be set in this mode
                val label = mIntent.getStringExtra(AlarmClock.EXTRA_MESSAGE)
                if (label == null) {
                    val reason = mContext.getString(R.string.no_label_specified)
                    notifyFailureAndLog(reason, mActivity)
                    return
                }

                // There might be multiple alarms with this label
                for (alarm in mAlarms) {
                    if (alarm.label!!.contains(label)) {
                        mMatchingAlarms.add(alarm)
                    }
                }
                if (mMatchingAlarms.isEmpty()) {
                    val reason = mContext.getString(R.string.no_alarms_with_label)
                    notifyFailureAndLog(reason, mActivity)
                }
            }
        }
    }

    private fun getAlarmsByHourMinutes(hour24: Int, minutes: Int, cr: ContentResolver): List<Alarm> {
        // If we want to dismiss we should only add enabled alarms
        val selection = String.format("%s=? AND %s=? AND %s=?", ClockContract.AlarmsColumns.HOUR, ClockContract.AlarmsColumns.MINUTES, ClockContract.AlarmsColumns.ENABLED)
        val args = arrayOf(hour24.toString(), minutes.toString(), "1")
        return Alarm.getAlarms(cr, selection, *args)
    }

    fun getMatchingAlarms(): List<Alarm> {
        return mMatchingAlarms
    }

    private fun notifyFailureAndLog(reason: String, activity: Activity?) {
        LogUtils.e(reason)

        if (activity != null) {
            AppExecutors.getMainThread().post {
                if (!activity.isDestroyed) {
                    Controller.getController().notifyVoiceFailure(activity, reason)
                }
            }
        }
    }
}
