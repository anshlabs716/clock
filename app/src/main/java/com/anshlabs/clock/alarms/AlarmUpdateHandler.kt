/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.alarms

import android.content.ContentResolver
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Typeface
import android.text.TextUtils
import android.view.View
import android.view.ViewGroup

import androidx.core.view.HapticFeedbackConstantsCompat

import com.anshlabs.clock.R
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.events.Events
import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.provider.AlarmInstance
import com.anshlabs.clock.uicomponents.toast.SnackbarManager
import com.anshlabs.clock.utils.AlarmUtils
import com.anshlabs.clock.utils.FileUtils
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.Utils
import com.google.android.material.snackbar.Snackbar

import java.util.Calendar
import java.util.concurrent.atomic.AtomicBoolean

/**
 * API for asynchronously mutating a single alarm.
 */
class AlarmUpdateHandler(context: Context, prefs: SharedPreferences, font: Typeface,
                         scrollHandler: ScrollHandler?, snackbarAnchor: ViewGroup?, isVibrationsEnabled: Boolean) {

    private val mAppContext: Context = context.applicationContext
    private val mPrefs: SharedPreferences = prefs
    private val mFont: Typeface = font
    private val mScrollHandler: ScrollHandler? = scrollHandler
    private val mSnackbarAnchor: ViewGroup? = snackbarAnchor
    private val mIsVibrationsEnabled: Boolean = isVibrationsEnabled

    private var mDeletedAlarm: Alarm? = null

    private var mSyncToastLabel: String? = null

    /**
     * Adds a new alarm on the background.
     *
     * @param alarm The alarm to be added.
     */
    fun asyncAddAlarm(alarm: Alarm) {
        asyncAddAlarm(alarm, true, null)
    }

    /**
     * Adds a new alarm on the background.
     *
     * @param alarm The alarm to be added.
     * @param listener A callback invoked on the main thread once the alarm has been successfully saved, providing the newly created alarm
     *                 with its generated database ID. Can be null.
     */
    fun asyncAddAlarm(alarm: Alarm?, showSnackbar: Boolean, listener: OnAlarmSavedListener?) {
        AppExecutors.getDiskIO().execute {
            var instance: AlarmInstance? = null
            var newAlarm: Alarm? = null

            if (alarm != null) {
                Events.sendAlarmEvent(R.string.action_create, R.string.label_deskclock)
                val cr = mAppContext.contentResolver

                // Add alarm to db
                newAlarm = alarm.addAlarm(cr)

                // Be ready to scroll to this alarm on UI later.
                if (mScrollHandler != null) {
                    mScrollHandler.setSmoothScrollStableId(newAlarm.id)
                }

                // Create and add instance to db
                if (newAlarm.enabled) {
                    instance = setupAlarmInstance(newAlarm)
                }
            }

            val finalInstance = instance
            val finalNewAlarm = newAlarm

            AppExecutors.getMainThread().post {
                if (showSnackbar && finalInstance != null && mSnackbarAnchor != null) {
                    LogUtils.v("Alarm created: " + finalInstance)
                    AlarmUtils.popAlarmSetSnackbar(mSnackbarAnchor!!, mFont, finalInstance.getAlarmTime().timeInMillis)
                }

                if (listener != null && finalNewAlarm != null) {
                    listener.onAlarmSaved(finalNewAlarm)
                }
            }
        }
    }

    /**
     * Modifies an alarm on the background, and optionally show a toast when done.
     *
     * @param alarm       The alarm to be modified.
     * @param popToast    whether a toast should be displayed when done.
     * @param minorUpdate if true, don't affect any currently snoozed instances.
     */
    fun asyncUpdateAlarm(alarm: Alarm, popToast: Boolean, minorUpdate: Boolean) {
        AppExecutors.getDiskIO().execute {
            val cr = mAppContext.contentResolver

            // Update alarm
            alarm.updateAlarm(cr)

            if (minorUpdate) {
                // Just update the instance in the database and update notifications.
                // Display a toast message for newly created alarms if the user took the opportunity to edit minor fields.
                val instanceList = AlarmInstance.getInstancesByAlarmId(cr, alarm.id)

                var tempTime: Long? = null

                for (instance in instanceList) {
                    // Make a copy of the existing instance
                    val newInstance = AlarmInstance(instance)
                    // Copy over minor change data to the instance; we don't know
                    // exactly which minor field changed, so just copy them all.
                    newInstance.mLabel = alarm.label
                    newInstance.mSyncByLabel = alarm.syncByLabel
                    newInstance.mVibrate = alarm.vibrate
                    newInstance.mVibrationPattern = alarm.vibrationPattern
                    newInstance.mFlash = alarm.flash
                    newInstance.mRingtone = alarm.alert
                    newInstance.mAutoSilenceDuration = alarm.autoSilenceDuration
                    newInstance.mSnoozeDuration = alarm.snoozeDuration
                    newInstance.mMissedAlarmRepeatLimit = alarm.missedAlarmRepeatLimit
                    newInstance.mCrescendoDuration = alarm.crescendoDuration
                    newInstance.mAlarmVolume = alarm.alarmVolume
                    newInstance.mTimeZone = alarm.timeZone

                    // If the alarm is in Missed state, mark it as Dismissed and clear its notification.
                    if (newInstance.mAlarmState == AlarmInstance.MISSED_STATE) {
                        LogUtils.i("Minor update: resetting missed alarm " + instance.mId)
                        newInstance.mAlarmState = AlarmInstance.DISMISSED_STATE
                        AlarmNotifications.clearNotification(mAppContext, newInstance)
                    }
                    // Since we copied the mId of the old instance and the mId is used
                    // as the primary key in the AlarmInstance table, this will replace
                    // the existing instance.
                    newInstance.updateInstance(cr)
                    // Update the notification for this instance.
                    val languageCode = SettingsDAO.getLanguageCode(mPrefs)
                    val globalIntentId = SettingsDAO.getGlobalIntentId(mPrefs)

                    AlarmNotifications.updateNotification(mAppContext, newInstance, languageCode, globalIntentId)

                    if (popToast && tempTime == null) {
                        tempTime = newInstance.getAlarmTime().timeInMillis
                    }
                }

                if (popToast && tempTime != null && mSnackbarAnchor != null) {
                    val timeToDisplay = tempTime
                    AppExecutors.getMainThread().post {
                        AlarmUtils.popAlarmSetSnackbar(mSnackbarAnchor!!, mFont, timeToDisplay!!)
                    }
                }

                return@execute
            }

            // Otherwise, this is a major update and we're going to re-create the alarm.
            AlarmStateManager.deleteAllInstances(mAppContext, mPrefs, alarm.id)

            val finalInstance = if (alarm.enabled) setupAlarmInstance(alarm) else null
            var tempTime: Long? = null

            if (popToast && finalInstance != null) {
                if (mSyncToastLabel != null) {
                    val labelToSearch = mSyncToastLabel
                    mSyncToastLabel = null
                    val next = AlarmInstance.getNextAlarmInstanceByLabel(cr, labelToSearch!!)
                    if (next != null) {
                        tempTime = next.getAlarmTime().timeInMillis
                    }
                } else {
                    tempTime = finalInstance.getAlarmTime().timeInMillis
                }
            }

            val timeToDisplay = tempTime

            if (timeToDisplay != null && mSnackbarAnchor != null) {
                AppExecutors.getMainThread().post {
                    AlarmUtils.popAlarmSetSnackbar(mSnackbarAnchor!!, mFont, timeToDisplay!!)
                }
            }
        }
    }

    /**
     * Deletes an alarm on the background.
     *
     * @param alarm The alarm to be deleted.
     */
    fun asyncDeleteAlarm(alarm: Alarm?) {
        AppExecutors.getDiskIO().execute {
            // Activity may be closed at this point , make sure data is still valid
            if (alarm == null) {
                // Nothing to do here, just return.
                return@execute
            }
            AlarmStateManager.deleteAllInstances(mAppContext, mPrefs, alarm.id)
            val deleted = Alarm.deleteAlarm(mAppContext.contentResolver, alarm.id)

            AppExecutors.getMainThread().post {
                if (deleted) {
                    mDeletedAlarm = alarm
                    showUndoBar()
                }
            }
        }
    }

    /**
     * Synchronizes the enabled state of all alarms sharing the same label and
     * synchronization setting as the given source alarm.
     *
     * @param sourceAlarm the alarm whose label and sync settings define the group
     * @param newState    the enabled state to apply to all matching alarms
     */
    fun asyncSyncAlarmsWithSameLabel(sourceAlarm: Alarm, newState: Boolean) {
        if (sourceAlarm.label == null || sourceAlarm.label!!.trim { it <= ' ' }.isEmpty()) {
            // No label: nothing to synchronize
            return
        }

        AppExecutors.getDiskIO().execute {
            val cr = mAppContext.contentResolver
            val alarms = Alarm.getAlarms(cr, null)

            for (alarm in alarms) {
                if (alarm.id != sourceAlarm.id &&
                    sourceAlarm.label == alarm.label &&
                    sourceAlarm.syncByLabel == alarm.syncByLabel
                ) {

                    if (alarm.enabled != newState) {
                        alarm.enabled = newState

                        alarm.fixDateIfPast()

                        // We reuse the existing method to update the DB and reschedule timers
                        asyncUpdateAlarm(alarm, false, false)
                        LogUtils.d("Sync alarm " + alarm.id + " with label " + alarm.label)
                    }
                }
            }
        }
    }

    /**
     * Instructs the next alarm update operation to display a toast based on the earliest upcoming
     * alarm instance that shares the specified label, rather than the specific instance being updated.
     *
     * <p>This label is consumed once during the next call to `asyncUpdateAlarm()`
     * where `popToast` is `true`. It is used when enabling a group of synchronized
     * alarms to ensure that only one toast is shown, corresponding to the earliest upcoming alarm
     * within that specific synchronized group.</p>
     *
     * @param label the label of the synchronized alarm group to calculate the next upcoming time for
     */
    fun useSyncToastForLabel(label: String?) {
        mSyncToastLabel = label
    }

    /**
     * Hides any undo toast.
     */
    fun hideUndoBar() {
        mDeletedAlarm = null
        SnackbarManager.dismiss()
    }

    private fun showUndoBar() {
        if (mSnackbarAnchor == null) {
            return
        }

        val alarmBeingDeleted = mDeletedAlarm
        val isUndone = AtomicBoolean(false)

        val localizedContext = Utils.getLocalizedContext(mAppContext, SettingsDAO.getLanguageCode(mPrefs))
        val snackbar = Snackbar.make(mSnackbarAnchor!!, localizedContext.getString(R.string.alarm_deleted),
            Snackbar.LENGTH_LONG).setAction(R.string.alarm_undo) { v ->
            isUndone.set(true)

            if (mDeletedAlarm != null) {
                Utils.performHapticFeedback(v, mIsVibrationsEnabled, HapticFeedbackConstantsCompat.VIRTUAL_KEY)

                val alarmToRestore = mDeletedAlarm

                mDeletedAlarm = null

                asyncAddAlarm(alarmToRestore!!)
            }
        }

        // Remove the alarm background image if the alarm is deleted and not restored using the Undo button.
        snackbar.addCallback(object : Snackbar.Callback() {
            override fun onDismissed(transientBottomBar: Snackbar, event: Int) {
                // Permanently delete the background image of the deleted alarm if the user does not click the Undo button.
                if (!isUndone.get()) {
                    if (alarmBeingDeleted != null && !TextUtils.isEmpty(alarmBeingDeleted.backgroundImage)) {
                        val imagePath = alarmBeingDeleted.backgroundImage

                        // Delete the file in the background to avoid blocking the interface.
                        AppExecutors.getDiskIO().execute {
                            FileUtils.clearFile(imagePath)
                            LogUtils.i("Background image file permanently deleted : " + imagePath)
                        }
                    }
                }
            }
        })

        SnackbarManager.show(snackbar, mFont)
    }

    private fun setupAlarmInstance(alarm: Alarm): AlarmInstance {
        val cr = mAppContext.contentResolver
        val newInstance = alarm.createInstanceAfter(Calendar.getInstance(alarm.getTimeZone()))
        newInstance.addInstance(cr)
        // Register instance to state manager
        AlarmStateManager.registerInstance(mAppContext, mPrefs, newInstance, true)
        return newInstance
    }

    /**
     * Callback interface used to listen for the completion of an alarm save operation.
     */
    interface OnAlarmSavedListener {

        /**
         * Invoked when the alarm has been successfully saved to the database.
         *
         * @param savedAlarm The newly saved alarm, including its generated database ID.
         */
        fun onAlarmSaved(savedAlarm: Alarm)
    }

}
