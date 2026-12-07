/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.alarms

import android.content.Context
import android.util.DisplayMetrics
import android.view.View

import androidx.appcompat.app.AppCompatActivity

import com.anshlabs.clock.R
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.data.Weekdays
import com.anshlabs.clock.dialogfragment.AlarmDelayPickerDialogFragment
import com.anshlabs.clock.dialogfragment.MaterialTimePickerDialogFragment
import com.anshlabs.clock.dialogfragment.SpinnerTimePickerDialogFragment
import com.anshlabs.clock.events.Events
import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.provider.AlarmInstance
import com.anshlabs.clock.settings.PreferencesDefaultValues
import com.anshlabs.clock.uicomponents.CustomTooltip
import com.anshlabs.clock.uidata.UiConfig
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.Utils

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Click handler for an alarm time item.
 */
class AlarmTimeClickHandler(alarmFragment: AlarmFragment, alarmUpdateHandler: AlarmUpdateHandler,
                            config: Config, alarmFactory: AlarmFactory) {

    data class Config(val timePickerStyle: String, val fonts: UiConfig.Fonts, val globalIntentId: Int)

    private val mAlarmFragment: AlarmFragment = alarmFragment
    private val mContext: Context = mAlarmFragment.requireContext()
    private val mAlarmUpdateHandler: AlarmUpdateHandler = alarmUpdateHandler
    private val mConfig: Config = config
    private val mAlarmFactory: AlarmFactory = alarmFactory
    private var mSelectedAlarm: Alarm? = null

    fun getSelectedAlarm(): Alarm? {
        return mSelectedAlarm
    }

    fun setSelectedAlarm(selectedAlarm: Alarm?) {
        mSelectedAlarm = selectedAlarm
    }

    fun displayBottomSheetDialog(alarm: Alarm, isNewAlarm: Boolean) {
        val fragment = AlarmEditBottomSheetFragment.newInstance(alarm, alarm.id, isNewAlarm)

        AlarmEditBottomSheetFragment.show(mAlarmFragment.parentFragmentManager, fragment)
        LOGGER.v("Opening BottomSheet to edit alarm: " + alarm.id)
    }

    fun setAlarmEnabled(alarm: Alarm, newState: Boolean) {
        if (newState != alarm.enabled) {
            alarm.enabled = newState

            if (newState) {
                AlarmVisualCache.invalidate(alarm.id)
            }

            // If the alarm is set for a specific date and that date is already in the past,
            // update it to the current date. An alarm cannot be scheduled in the past.
            alarm.fixDateIfPast()

            Events.sendAlarmEvent(if (newState) R.string.action_enable else R.string.action_disable, R.string.label_deskclock)

            // When enabling a synchronized alarm, enable all alarms sharing the same label.
            if (alarm.syncByLabel && newState) {
                mAlarmUpdateHandler.asyncSyncAlarmsWithSameLabel(alarm, true)
                mAlarmUpdateHandler.useSyncToastForLabel(alarm.label)
            }

            if (newState) {
                mAlarmFragment.setSmoothScrollStableId(alarm.id)
            }

            // Update the current alarm instance.
            mAlarmUpdateHandler.asyncUpdateAlarm(alarm, alarm.enabled, false)

            // When disabling a synchronized alarm, disable the entire group only if this alarm
            // is not currently firing or snoozed.
            if (alarm.syncByLabel && !newState) {
                AppExecutors.getDiskIO().execute {
                    val activeInstance = AlarmInstance.getFiredOrSnoozedInstanceForAlarm(mContext.contentResolver, alarm.id)

                    // If the alarm is not active (neither firing nor snoozed), propagate the disabled state to the whole group.
                    if (activeInstance == null) {
                        mAlarmUpdateHandler.asyncSyncAlarmsWithSameLabel(alarm, false)
                    }
                }
            }

            LOGGER.d("Updating alarm enabled state to " + newState)
        }
    }

    fun dismissAlarmInstance(itemHolder: AlarmItemHolder, alarmInstance: AlarmInstance) {
        val alarm = itemHolder.item

        // For occasional alarms, handle in the same way as the Delete button.
        if (alarm.isDeleteAfterUse()) {
            mAlarmFragment.removeItem(itemHolder)

            Events.sendAlarmEvent(R.string.action_delete, R.string.label_deskclock)
            mAlarmUpdateHandler.asyncDeleteAlarm(alarm)
            LOGGER.d("Deleting alarm.")
            return
        }

        // Otherwise, standard behavior: disable the alarm.
        val dismissIntent = AlarmStateManager.createStateChangeIntent(
            mContext, alarmInstance,
            AlarmStateManager.ALARM_DISMISS_TAG,
            AlarmInstance.PREDISMISSED_STATE,
            mConfig.globalIntentId
        )

        mContext.sendBroadcast(dismissIntent)
    }

    fun onClockClicked(alarm: Alarm) {
        if (alarm.lock) {
            displayBottomSheetDialog(alarm, false)
            return
        }

        mSelectedAlarm = alarm

        if (mConfig.timePickerStyle == PreferencesDefaultValues.SPINNER_TIME_PICKER_STYLE) {
            showSpinnerTimePickerDialog(alarm.hour, alarm.minutes)
        } else {
            showMaterialTimePicker(alarm.hour, alarm.minutes)
        }
    }

    fun onClockLongClicked(alarm: Alarm) {
        if (alarm.lock) {
            return
        }

        mSelectedAlarm = alarm
        showAlarmDelayPickerDialog()
    }

    fun onGlobeClicked(alarm: Alarm, view: View, displayMetrics: DisplayMetrics) {
        val timeZone = alarm.getTimeZone()
        val defaultTimeZone = TimeZone.getDefault()
        val now = System.currentTimeMillis()

        val alarmOffset = timeZone.getOffset(now)
        val defaultOffset = defaultTimeZone.getOffset(now)

        if (alarmOffset == defaultOffset) {
            return
        }

        val absoluteOffset = Math.abs(alarmOffset)
        val hour = (absoluteOffset / (1000 * 60 * 60)).toLong()
        val minute = ((absoluteOffset / (1000 * 60)) % 60).toLong()
        val sign = if (alarmOffset < 0) '-' else '+'

        val locale = Utils.getLocaleFromContext(mContext)

        val tooltipText = String.format(locale, "UTC%c%d:%02d", sign, hour, minute)

        CustomTooltip.showBelow(view, mConfig.fonts.general, displayMetrics, tooltipText)
    }

    fun showAlarmDelayPickerDialog() {
        Events.sendAlarmEvent(R.string.action_set_delay, R.string.label_deskclock)

        val fragment = AlarmDelayPickerDialogFragment.newInstance(0, 0)
        AlarmDelayPickerDialogFragment.show(mAlarmFragment.parentFragmentManager, fragment)
    }

    fun showSpinnerTimePickerDialog(hours: Int, minutes: Int) {
        Events.sendAlarmEvent(R.string.action_set_time, R.string.label_deskclock)

        val fragment = SpinnerTimePickerDialogFragment.newInstance(hours, minutes)
        SpinnerTimePickerDialogFragment.show(mAlarmFragment.parentFragmentManager, fragment)
    }

    fun showMaterialTimePicker(hours: Int, minutes: Int) {
        val fragmentManager = (mContext as AppCompatActivity).supportFragmentManager

        // Prevents opening the same dialog twice
        if (fragmentManager.findFragmentByTag(TAG) != null) {
            return
        }

        Events.sendAlarmEvent(R.string.action_set_time, R.string.label_deskclock)

        MaterialTimePickerDialogFragment.show(
            mContext,
            fragmentManager,
            TAG,
            hours,
            minutes,
            mConfig.timePickerStyle,
            mConfig.fonts.alarmClockFont,
            mConfig.fonts.general
        )
    }

    fun setAlarm(hour: Int, minute: Int) {
        if (mSelectedAlarm == null) {
            val newAlarm = mAlarmFactory.createDefaultAlarm(hour, minute)

            AlarmVisualCache.invalidate(newAlarm.id)

            mAlarmUpdateHandler.asyncAddAlarm(newAlarm, false, object : AlarmUpdateHandler.OnAlarmSavedListener {
                override fun onAlarmSaved(addedAlarm: Alarm) {
                    AppExecutors.getMainThread().post {
                        if (mAlarmFragment.isAdded()) {
                            mAlarmFragment.setPendingAlarmToEdit(addedAlarm)
                        }
                    }
                }
            })
        } else {
            updateExistingAlarm(hour, minute, false)
        }
    }

    fun setAlarmWithDelay(hour: Int, minute: Int) {
        val timeZone = if (mSelectedAlarm == null) TimeZone.getDefault() else mSelectedAlarm!!.getTimeZone()

        val alarmTime = Calendar.getInstance(timeZone)
        alarmTime.add(Calendar.HOUR_OF_DAY, hour)
        alarmTime.add(Calendar.MINUTE, minute)

        val h = alarmTime.get(Calendar.HOUR_OF_DAY)
        val m = alarmTime.get(Calendar.MINUTE)

        if (mSelectedAlarm == null) {
            val newAlarm = mAlarmFactory.createDefaultAlarm(h, m)

            AlarmVisualCache.invalidate(newAlarm.id)

            mAlarmUpdateHandler.asyncAddAlarm(newAlarm, false, object : AlarmUpdateHandler.OnAlarmSavedListener {
                override fun onAlarmSaved(addedAlarm: Alarm) {
                    AppExecutors.getMainThread().post {
                        if (mAlarmFragment.isAdded()) {
                            mAlarmFragment.setPendingAlarmToEdit(addedAlarm)
                        }
                    }
                }
            })
        } else {
            updateExistingAlarm(h, m, true)
        }
    }

    private fun updateExistingAlarm(hour: Int, minute: Int, isFromDelay: Boolean) {
        val selectedAlarm = mSelectedAlarm!!
        selectedAlarm.hour = hour
        selectedAlarm.minutes = minute

        if (isFromDelay) {
            selectedAlarm.daysOfWeek = Weekdays.fromBits(0)
        }

        val currentCalendar = Calendar.getInstance(selectedAlarm.getTimeZone())

        // Necessary when an existing alarm has been created in the past, and it is not enabled.
        // Even if the date is not specified, it is saved in AlarmInstance; we need to make
        // sure that the date is not in the past when changing time, in which case we reset
        // to the current date (an alarm cannot be scheduled in the past).
        // This is due to the change in the code made with commit : 6ac23cf.
        // Fix https://github.com/BlackyHawky/Clock/issues/299
        val mustResetDate = selectedAlarm.isDateInThePast() || (isFromDelay && selectedAlarm.isSpecifiedDate())

        if (mustResetDate) {
            selectedAlarm.year = currentCalendar.get(Calendar.YEAR)
            selectedAlarm.month = currentCalendar.get(Calendar.MONTH)
            selectedAlarm.day = currentCalendar.get(Calendar.DAY_OF_MONTH)
        }

        selectedAlarm.enabled = true

        AlarmVisualCache.invalidate(selectedAlarm.id)

        mAlarmUpdateHandler.asyncUpdateAlarm(selectedAlarm, true, false)
        mSelectedAlarm = null
    }

    @Suppress("unused")
    interface AlarmFactory {
        fun createDefaultAlarm(hour: Int, minute: Int): Alarm
    }

    companion object {
        const val TAG = "AlarmTimeClickHandler"
        private val LOGGER = LogUtils.Logger(TAG)
    }
}
