/*
 * Copyright (C) 2013 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.alarms

import android.app.AlarmManager
import android.app.AlarmManager.AlarmClockInfo
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Typeface
import android.net.Uri
import android.os.Looper
import android.os.PowerManager.WakeLock
import android.service.quicksettings.TileService
import android.widget.Toast

import androidx.core.content.ContextCompat

import com.anshlabs.clock.DeskClockApplication
import com.anshlabs.clock.R
import com.anshlabs.clock.base.AlarmAlertWakeLock
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.events.Events
import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.provider.AlarmInstance
import com.anshlabs.clock.settings.PreferencesDefaultValues.ALARM_SNOOZE_DURATION_DISABLED
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_MISSED_ALARM_REPEAT_LIMIT
import com.anshlabs.clock.settings.PreferencesDefaultValues.TIMEOUT_NEVER
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_MATH_HARDNESS_LEVEL
import com.anshlabs.clock.tiles.AlarmTileService
import com.anshlabs.clock.uicomponents.toast.CustomToast
import com.anshlabs.clock.utils.AlarmUtils
import com.anshlabs.clock.utils.AlarmUtils.Companion.ACTION_NEXT_ALARM_CHANGED_BY_CLOCK
import com.anshlabs.clock.utils.DeviceUtils
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.RingtoneUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.anshlabs.clock.utils.WidgetUtils

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Collections
import java.util.Locale
import java.util.Objects

/**
 * This class handles all the state changes for alarm instances. You need to
 * register all alarm instances with the state manager if you want them to
 * be activated. If a major time change has occurred (i.e. TIMEZONE_CHANGE, TIMESET_CHANGE),
 * then you must also re-register instances to fix their states.
 * <p>
 * Please see {@link #registerInstance} for special transitions when major time changes occur.
 * <p>
 * Following states:
 * <p>
 * SILENT_STATE:
 * This state is used when the alarm is activated, but doesn't need to display anything. It
 * is in charge of changing the alarm instance state to a NOTIFICATION_STATE.
 * <p>
 * NOTIFICATION_STATE:
 * This state is used to notify the user that the alarm will go off
 * It is in charge of triggering a FIRED_STATE or DISMISS_STATE
 * <p>
 * SNOOZED_STATE:
 * The SNOOZED_STATE behaves like a NOTIFICATION_STATE, but with a different message. It
 * also increments the alarm time in the instance to reflect the new snooze time.
 * <p>
 * FIRED_STATE:
 * The FIRED_STATE is used when the alarm is firing. It will start the AlarmService, and wait
 * until the user interacts with the alarm via SNOOZED_STATE or DISMISS_STATE change. If the user
 * doesn't then it might be changed to MISSED_STATE if auto-silenced was enabled.
 * <p>
 * MISSED_STATE:
 * The MISSED_STATE is used when the alarm already fired, but the user could not interact with
 * it. At this point the alarm instance is dead, and we check the parent alarm to see if we need
 * to disable or schedule a new alarm_instance. There is also a notification shown to the user
 * that he/she missed the alarm and that stays for
 * {@link AlarmInstance#MISSED_TIME_TO_LIVE_HOUR_OFFSET} or until the user acknowledges it.
 * <p>
 * DISMISS_STATE:
 * This is really a transient state that will properly delete the alarm instance. Use this state,
 * whenever you want to get rid of the alarm instance. This state will also check the alarm
 * parent to see if it should disable or schedule a new alarm instance.
 */
class AlarmStateManager : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (INDICATOR_ACTION == intent.action) {
            return
        }

        val appContext = context.applicationContext
        val result = goAsync()
        val wl: WakeLock = AlarmAlertWakeLock.createPartialWakeLock(appContext)
        wl.acquire(60_000L)

        AppExecutors.getDiskIO().execute {
            try {
                handleIntent(appContext, DeskClockApplication.getDefaultSharedPreferences(appContext), intent)
            } finally {
                result.finish()
                if (wl.isHeld) {
                    wl.release()
                }
            }
        }
    }

    /**
     * Schedules state change callbacks within the AlarmManager.
     */
    private class AlarmManagerStateChangeScheduler : StateChangeScheduler {
        override fun scheduleInstanceStateChange(context: Context, prefs: SharedPreferences, time: Calendar,
                                                 instance: AlarmInstance, newState: Int) {

            val timeInMillis = time.timeInMillis
            val logFormat = SimpleDateFormat("MM/dd/yyyy HH:mm:ss", Locale.US)

            LogUtils.i("Scheduling state change %d to instance %d at %s (%d)", newState, instance.mId,
                logFormat.format(time.time), timeInMillis)

            val stateChangeIntent = createStateChangeIntent(
                context, instance, ALARM_MANAGER_TAG, newState, SettingsDAO.getGlobalIntentId(prefs))
            // Treat alarm state change as high priority, use foreground broadcasts
            stateChangeIntent.addFlags(Intent.FLAG_RECEIVER_FOREGROUND)

            cancelLegacyServicePendingIntent(context, instance)

            val pendingIntent = PendingIntent.getBroadcast(context, instance.hashCode(),
                stateChangeIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

            val am = context.applicationContext.getSystemService(AlarmManager::class.java)

            if (newState == AlarmInstance.FIRED_STATE) {
                val viewIntent = PendingIntent.getActivity(context, instance.hashCode(),
                    AlarmNotifications.createViewAlarmIntent(context, instance),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

                val info = AlarmClockInfo(timeInMillis, viewIntent)
                am.setAlarmClock(info, pendingIntent)
            } else {
                // Ensure non-firing state changes (notification, timeout) fire even if the device is dozing.
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeInMillis, pendingIntent)
            }
        }

        override fun cancelScheduledInstanceStateChange(context: Context, prefs: SharedPreferences,
                                                        instance: AlarmInstance) {

            LogUtils.v("Canceling instance " + instance.mId + " timers")

            // Create a PendingIntent that will match any one set for this instance
            val intent = createStateChangeIntent(context, instance, ALARM_MANAGER_TAG, null, SettingsDAO.getGlobalIntentId(prefs))

            cancelLegacyServicePendingIntent(context, instance)

            val pendingIntent = PendingIntent.getBroadcast(context, instance.hashCode(), intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)

            if (pendingIntent != null) {
                val am = context.applicationContext.getSystemService(AlarmManager::class.java)
                am.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }

        private fun cancelLegacyServicePendingIntent(context: Context, instance: AlarmInstance) {
            val legacyIntent = AlarmInstance.createIntent(context, AlarmService::class.java, instance.mId)
            legacyIntent.action = CHANGE_STATE_ACTION
            legacyIntent.addCategory(ALARM_MANAGER_TAG)

            val legacyPendingIntent = PendingIntent.getService(context, instance.hashCode(),
                legacyIntent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)

            if (legacyPendingIntent != null) {
                val am = context.applicationContext.getSystemService(AlarmManager::class.java)
                am.cancel(legacyPendingIntent)
                legacyPendingIntent.cancel()
            }
        }
    }

    /**
     * Abstracts away how state changes are scheduled. The {@link AlarmManagerStateChangeScheduler}
     * implementation schedules callbacks within the system AlarmManager. Alternate
     * implementations, such as test case mocks can subvert this behavior.
     */
    interface StateChangeScheduler {
        fun scheduleInstanceStateChange(context: Context, prefs: SharedPreferences, time: Calendar,
                                        instance: AlarmInstance, newState: Int)

        fun cancelScheduledInstanceStateChange(context: Context, prefs: SharedPreferences,
                                               instance: AlarmInstance)
    }

    companion object {

        // Intent action to trigger an instance state change.
        const val CHANGE_STATE_ACTION = "change_state"

        // Extra key to set the desired state change.
        const val ALARM_STATE_EXTRA = "intent.extra.alarm.state"

        // Extra key to indicate the state change was launched from a notification.
        const val FROM_NOTIFICATION_EXTRA = "intent.extra.from.notification"

        // Intent category tags used to dismiss or snooze an alarm
        const val ALARM_DISMISS_TAG = "DISMISS_TAG"
        const val ALARM_SNOOZE_TAG = "SNOOZE_TAG"

        const val ACTION_DISMISS_MISSED_ALARM = "dismiss_missed_alarm"

        // Buffer time in seconds to fire alarm instead of marking it missed.
        const val ALARM_FIRE_BUFFER = 15

        // Intent action for an AlarmManager alarm serving only to set the next alarm indicators
        private const val INDICATOR_ACTION = "indicator"

        // Extra key to set the global broadcast id.
        private const val ALARM_GLOBAL_ID_EXTRA = "intent.extra.alarm.global.id"

        // Intent category tag used when schedule state change intents in alarm manager.
        private const val ALARM_MANAGER_TAG = "ALARM_MANAGER"
        private const val ACTION_SET_POWEROFF_ALARM = "org.codeaurora.poweroffalarm.action.SET_ALARM"
        private const val ACTION_CANCEL_POWEROFF_ALARM = "org.codeaurora.poweroffalarm.action.CANCEL_ALARM"
        private const val POWER_OFF_ALARM_PACKAGE = "com.qualcomm.qti.poweroffalarm"
        private const val TIME = "time"

        // Schedules alarm state transitions; can be mocked for testing purposes.
        private val sStateChangeScheduler: StateChangeScheduler = AlarmManagerStateChangeScheduler()

        private fun getCurrentTime(): Calendar {
            return DataModel.getDataModel().getCalendar()
        }

        /**
         * Update the next alarm stored in framework.
         * This value is displayed:
         * <ul>
         *     <li>in the Clock app (alarm tab and screensaver)</li>
         *     <li>in the app's digital widgets (if accessible)</li>
         * </ul>
         * <p>
         * Note: This method performs operations that require access to credential-protected storage.
         * Therefore, if the user is currently locked (i.e., the device is in Direct Boot mode),
         * the update will be skipped to avoid runtime exceptions when accessing system services
         * like `AppWidgetManager`.</p>
         */
        @JvmStatic
        fun updateNextAlarm(context: Context) {
            val safeContext = context.applicationContext

            if (Looper.myLooper() == Looper.getMainLooper()) {
                // If called from the Main Thread (e.g., UI interaction), execute in the background
                // to prevent freezing the UI.
                AppExecutors.getDiskIO().execute { performUpdateNextAlarm(safeContext) }
            } else {
                // If called from a background thread (e.g., PackageReplacedReceiver or AlarmStateManager),
                // execute synchronously to ensure any active WakeLock is maintained until completion.
                performUpdateNextAlarm(safeContext)
            }
        }

        private fun performUpdateNextAlarm(context: Context) {
            val storageContext = Utils.getSafeStorageContext(context)

            val nextAlarm = AlarmInstance.getNextFiringAlarm(context)

            if (nextAlarm != null) {
                setPowerOffAlarm(context, nextAlarm)
            }

            updateNextAlarmInAlarmManager(context, nextAlarm)

            // Important: Do not proceed if the user is locked (direct boot mode).
            // Updating widgets may fail because credential-protected storage
            // is not yet accessible, and AppWidgetManager.getAppWidgetIds() will throw an exception.
            // Fix https://github.com/BlackyHawky/Clock/issues/369#issuecomment-3344303993
            if (!DeviceUtils.isUserUnlocked(storageContext)) {
                return
            }

            if (SdkUtils.isAtLeastAndroid7()) {
                TileService.requestListeningState(context, ComponentName(context, AlarmTileService::class.java))
            }

            AppExecutors.getMainThread().post {
                val nextAlarmChangedIntent = Intent(ACTION_NEXT_ALARM_CHANGED_BY_CLOCK)
                nextAlarmChangedIntent.setPackage(context.packageName)
                context.sendBroadcast(nextAlarmChangedIntent)

                WidgetUtils.updateAllDigitalWidgets(context)
            }
        }

        /**
         * Used in L and later devices where "next alarm" is stored in the Alarm Manager.
         */
        private fun updateNextAlarmInAlarmManager(context: Context, nextAlarm: AlarmInstance?) {
            // Sets a surrogate alarm with alarm manager that provides the AlarmClockInfo for the
            // alarm that is going to fire next. The operation is constructed such that it is ignored
            // by AlarmStateManager.

            val alarmManager = context.applicationContext.getSystemService(AlarmManager::class.java)

            val flags = (if (nextAlarm == null) PendingIntent.FLAG_NO_CREATE else 0) or PendingIntent.FLAG_IMMUTABLE
            val operation = PendingIntent.getBroadcast(context, 0, createIndicatorIntent(context), flags)

            if (nextAlarm != null) {
                LogUtils.i("Setting upcoming AlarmClockInfo for alarm: " + nextAlarm.mId)
                val alarmTime = nextAlarm.getAlarmTime().timeInMillis

                // Create an intent that can be used to show or edit details of the next alarm.
                val viewIntent = PendingIntent.getActivity(context, nextAlarm.hashCode(),
                    AlarmNotifications.createViewAlarmIntent(context, nextAlarm),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

                val info = AlarmClockInfo(alarmTime, viewIntent)
                updateNextAlarm(alarmManager, info, operation!!)
            } else if (operation != null) {
                LogUtils.i("Canceling upcoming AlarmClockInfo")
                alarmManager.cancel(operation)
            }
        }

        private fun updateNextAlarm(alarmManager: AlarmManager, info: AlarmClockInfo,
                                    pendingIntent: PendingIntent) {

            alarmManager.setAlarmClock(info, pendingIntent)
        }

        /**
         * Used by dismissed and missed states, to update parent alarm. This will either
         * disable, delete or reschedule parent alarm.
         *
         * @param context  application context
         * @param prefs    the [SharedPreferences] containing the user settings
         * @param instance to update parent for
         */
        private fun updateParentAlarm(context: Context, prefs: SharedPreferences, instance: AlarmInstance) {
            val cr = context.contentResolver
            val alarm = Alarm.getAlarm(cr, instance.mAlarmId!!)
            if (alarm == null) {
                LogUtils.e("Parent has been deleted with instance: " + instance)
                return
            }

            if (!alarm.daysOfWeek!!.isRepeating()) {
                if (alarm.deleteAfterUse) {
                    LogUtils.i("Deleting parent alarm: " + alarm.id)
                    Alarm.deleteAlarm(cr, alarm.id)
                } else {
                    LogUtils.i("Disabling parent alarm: " + alarm.id)
                    alarm.enabled = false
                    alarm.updateAlarm(cr)
                }
            } else {
                val nextRepeatedInstance: AlarmInstance

                if (SettingsDAO.isDismissButtonDisplayedWhenAlarmEnabled(prefs)) {
                    // If the Dismiss button is permanently displayed, create the next instance only from the current instance.
                    nextRepeatedInstance = alarm.createInstanceAfter(instance.getAlarmTime())
                } else {
                    // Schedule the next repeating instance which may be before the current instance if a
                    // time jump has occurred. Otherwise, if the current instance is the next instance
                    // and has already been fired, schedule the subsequent instance.
                    val candidate = alarm.createInstanceAfter(getCurrentTime())
                    nextRepeatedInstance = if (instance.mAlarmState > AlarmInstance.FIRED_STATE &&
                        candidate.getAlarmTime() == instance.getAlarmTime()
                    ) {
                        alarm.createInstanceAfter(instance.getAlarmTime())
                    } else {
                        candidate
                    }
                }

                val logFormat = SimpleDateFormat("MM/dd/yyyy HH:mm:ss", Locale.US)
                val logTime = logFormat.format(nextRepeatedInstance.getAlarmTime().time)

                LogUtils.i("Creating new instance for repeating alarm " + alarm.id + " at " + logTime)

                nextRepeatedInstance.addInstance(cr)
                registerInstance(context, prefs, nextRepeatedInstance, true)
            }
        }

        /**
         * Utility method to create a proper change state intent.
         *
         * @param context        the application context.
         * @param instance       the alarm instance.
         * @param tag            used to make intent differ from other state change intents.
         * @param state          the state to transition to.
         * @param globalIntentId the id used to discriminate relevant AlarmManager callbacks from defunct ones.
         * @return intent that can be used to change an alarm instance state.
         */
        @JvmStatic
        fun createStateChangeIntent(context: Context, instance: AlarmInstance, tag: String,
                                    state: Int?, globalIntentId: Int): Intent {

            val intent = AlarmInstance.createIntent(context, AlarmStateManager::class.java, instance.mId)
            intent.action = CHANGE_STATE_ACTION
            intent.addCategory(tag)
            intent.putExtra(ALARM_GLOBAL_ID_EXTRA, globalIntentId)
            if (state != null) {
                intent.putExtra(ALARM_STATE_EXTRA, state)
            }
            return intent
        }

        /**
         * Schedule alarm instance state changes with {@link AlarmManager}.
         *
         * @param context  application context
         * @param prefs    the [SharedPreferences] containing the user settings
         * @param time     to trigger state change
         * @param instance to change state to
         * @param newState to change to
         */
        private fun scheduleInstanceStateChange(context: Context, prefs: SharedPreferences, time: Calendar,
                                                instance: AlarmInstance, newState: Int) {

            sStateChangeScheduler.scheduleInstanceStateChange(context, prefs, time, instance, newState)
        }

        /**
         * Cancel all {@link AlarmManager} timers for instance.
         *
         * @param context  application context
         * @param prefs    the [SharedPreferences] containing the user settings
         * @param instance to disable all {@link AlarmManager} timers
         */
        private fun cancelScheduledInstanceStateChange(context: Context, prefs: SharedPreferences,
                                                       instance: AlarmInstance) {

            sStateChangeScheduler.cancelScheduledInstanceStateChange(context, prefs, instance)
        }

        /**
         * This will set the alarm instance to the SILENT_STATE and update
         * the application notifications and schedule any state changes that need
         * to occur in the future.
         *
         * @param context  application context
         * @param prefs    the [SharedPreferences] containing the user settings
         * @param instance to set state to
         */
        @JvmStatic
        fun setSilentState(context: Context, prefs: SharedPreferences, instance: AlarmInstance) {
            LogUtils.i("Setting silent state to instance " + instance.mId)

            // Update alarm in db
            val contentResolver = context.contentResolver
            instance.mAlarmState = AlarmInstance.SILENT_STATE
            instance.updateInstance(contentResolver)

            // Setup instance notification and scheduling timers
            AlarmNotifications.clearNotification(context, instance)
            val notificationReminderTimer = SettingsDAO.getAlarmNotificationReminderTime(prefs)
            scheduleInstanceStateChange(
                context, prefs, instance.getNotificationTime(notificationReminderTimer), instance, AlarmInstance.NOTIFICATION_STATE)
        }

        /**
         * This will set the alarm instance to the NOTIFICATION_STATE and update
         * the application notifications and schedule any state changes that need
         * to occur in the future.
         *
         * @param context  application context
         * @param prefs    the [SharedPreferences] containing the user settings
         * @param instance to set state to
         */
        @JvmStatic
        fun setNotificationState(context: Context, prefs: SharedPreferences, instance: AlarmInstance) {
            LogUtils.i("Setting notification state to instance " + instance.mId)

            // Update alarm state in db
            val contentResolver = context.contentResolver
            instance.mAlarmState = AlarmInstance.NOTIFICATION_STATE
            instance.updateInstance(contentResolver)

            if (instance.mAlarmId != null) {
                AlarmVisualCache.invalidate(instance.mAlarmId!!)
            }

            // Setup instance notification and scheduling timers
            AlarmNotifications.showUpcomingNotification(
                context, instance, SettingsDAO.getLanguageCode(prefs), SettingsDAO.getGlobalIntentId(prefs))
            scheduleInstanceStateChange(context, prefs, instance.getAlarmTime(), instance, AlarmInstance.FIRED_STATE)
        }

        /**
         * This will set the alarm instance to the FIRED_STATE and update
         * the application notifications and schedule any state changes that need
         * to occur in the future.
         *
         * @param context  application context
         * @param prefs    the [SharedPreferences] containing the user settings
         * @param instance to set state to
         */
        @JvmStatic
        fun setFiredState(context: Context, prefs: SharedPreferences, instance: AlarmInstance) {
            LogUtils.i("Setting fire state to instance " + instance.mId)

            // Update alarm state in db
            val contentResolver = context.contentResolver
            instance.mAlarmState = AlarmInstance.FIRED_STATE

            // If the alarm ringtone is set to "Random", assign a random ringtone uri to the alarm.
            val alarm = Alarm.getAlarm(context.contentResolver, instance.mAlarmId!!)
            if (alarm != null) {
                val alert = alarm.alert
                if (alert != null && RingtoneUtils.isRandomRingtone(alert)) {
                    instance.mRingtone = RingtoneUtils.getRandomRingtoneUri()
                } else if (alert != null && RingtoneUtils.isRandomCustomRingtone(alert)) {
                    instance.mRingtone = RingtoneUtils.getRandomCustomRingtoneUri()
                }
            }

            instance.updateInstance(contentResolver)

            if (instance.mAlarmId != null) {
                AlarmVisualCache.invalidate(instance.mAlarmId!!)

                // if the time changed *backward* and pushed an instance from missed back to fired,
                // remove any other scheduled instances that may exist
                deleteOtherInstances(context, prefs, instance.mAlarmId!!, instance.mId)
            }

            Events.sendAlarmEvent(R.string.action_fire, 0)

            val hasMathMission = AlarmUtils.hasMathMission(
                alarm,
                SettingsDAO.getAlarmMathHardnessLevel(prefs),
                !SettingsDAO.getAlarmFeaturesToDisplay(prefs).contains(VISIBLE_MATH_HARDNESS_LEVEL)
            )

            val timeout = instance.getTimeout(context, hasMathMission)
            if (timeout != null) {
                scheduleInstanceStateChange(context, prefs, timeout, instance, AlarmInstance.MISSED_STATE)
            }

            // Instance not valid anymore, so find next alarm that will fire and notify system
            updateNextAlarm(context)

            AlarmAlertWakeLock.acquireCpuWakeLock(context)

            val serviceIntent = AlarmInstance.createIntent(context, AlarmService::class.java, instance.mId)
            serviceIntent.action = AlarmService.START_ALARM_ACTION
            try {
                ContextCompat.startForegroundService(context, serviceIntent)
            } catch (e: RuntimeException) {
                LogUtils.e("Failed to start AlarmService for instance " + instance.mId, e)
                AlarmAlertWakeLock.releaseCpuLock()
            }
        }

        /**
         * This will set the alarm instance to the SNOOZE_STATE and update
         * the application notifications and schedule any state changes that need
         * to occur in the future.
         *
         * @param context  application context
         * @param prefs    the [SharedPreferences] containing the user settings
         * @param instance to set state to
         */
        @JvmStatic
        fun setSnoozeState(context: Context, prefs: SharedPreferences, instance: AlarmInstance,
                           showToast: Boolean) {

            val snoozeMinutes = instance.mSnoozeDuration
            val newAlarmTime = Calendar.getInstance(instance.getTimeZone())
            // If the "Snooze duration" setting has been set to "None" simply dismiss the alarm.
            if (snoozeMinutes == ALARM_SNOOZE_DURATION_DISABLED) {
                deleteInstanceAndUpdateParent(context, prefs, instance, true)
                return
            }

            // Stop alarm if this instance is firing it; a double vibration will be performed if enabled in settings
            // to indicate that the alarm is correctly snoozed.
            if (SettingsDAO.areSnoozedOrDismissedAlarmVibrationsEnabled(prefs)) {
                AlarmService.stopAlarmWithDoubleVibration(context, instance)
            } else {
                AlarmService.stopAlarm(context, instance)
            }

            // Calculate the new snooze alarm time
            newAlarmTime.add(Calendar.MINUTE, snoozeMinutes)

            // Update alarm state and new alarm time in db.
            val logFormat = SimpleDateFormat("MM/dd/yyyy HH:mm:ss", Locale.US)
            LogUtils.i("Setting snoozed state to instance " + instance.mId + " for " + logFormat.format(newAlarmTime.time))
            instance.setAlarmTime(newAlarmTime)
            instance.mAlarmState = AlarmInstance.SNOOZE_STATE
            instance.updateInstance(context.contentResolver)

            if (instance.mAlarmId != null) {
                AlarmVisualCache.cacheSnoozedAlarm(instance.mAlarmId!!, instance)
            }

            // Setup instance notification and scheduling timers
            AlarmNotifications.showSnoozeNotification(
                context, instance, SettingsDAO.getLanguageCode(prefs), SettingsDAO.getGlobalIntentId(prefs))
            scheduleInstanceStateChange(context, prefs, instance.getAlarmTime(), instance, AlarmInstance.FIRED_STATE)

            // Display the snooze minutes in a toast.
            if (showToast) {
                AppExecutors.getMainThread().post {
                    val durationText = AlarmUtils.getSnoozeText(context, snoozeMinutes, true)
                    val displayTime = context.getString(R.string.alarm_alert_snooze_duration_message, durationText)

                    if (DataModel.getDataModel().isApplicationInForeground()) {
                        val style = ThemeUtils.getAccentStyle(context,
                            SettingsDAO.isAutoNightAccentColorEnabled(prefs),
                            SettingsDAO.getAccentColor(prefs),
                            SettingsDAO.getNightAccentColor(prefs))

                        val font = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs))
                        CustomToast.showLong(context, style, font, displayTime)
                    } else {
                        Toast.makeText(context, displayTime, Toast.LENGTH_LONG).show()
                    }
                }
            }

            // Instance time changed, so find next alarm that will fire and notify system
            updateNextAlarm(context)
        }

        /**
         * This will set the alarm instance to the MISSED_STATE and update
         * the application notifications and schedule any state changes that need
         * to occur in the future.
         *
         * @param context  application context
         * @param prefs    the [SharedPreferences] containing the user settings
         * @param instance to set state to
         */
        @JvmStatic
        fun setMissedState(context: Context, prefs: SharedPreferences, instance: AlarmInstance) {
            LogUtils.i("Setting missed state to instance " + instance.mId)

            val contentResolver = context.contentResolver

            val maxMissedAlarmRepeatCount = instance.mMissedAlarmRepeatLimit

            if (instance.mSnoozeDuration != ALARM_SNOOZE_DURATION_DISABLED) {
                // If the "Silence after" or the "Repeat missed alarms" feature has been set to "Never"
                // in Settings or in the alarm editing panel, the alarm is snoozed instead of marked as missed.
                if (instance.mAutoSilenceDuration == TIMEOUT_NEVER ||
                    maxMissedAlarmRepeatCount == Integer.parseInt(DEFAULT_MISSED_ALARM_REPEAT_LIMIT)
                ) {

                    LogUtils.i("Alarm auto-silenced. Snoozing")
                    setSnoozeState(context, prefs, instance, true)
                    return
                }

                instance.mMissedAlarmCurrentCount += 1

                // Snooze the alarm until the missed alarm repeat limit is reached.
                if (instance.mMissedAlarmCurrentCount < maxMissedAlarmRepeatCount + 1) {
                    LogUtils.i("Alarm auto-silenced. Snoozing (missedAlarmCurrentCount = " + instance.mMissedAlarmCurrentCount + ")")
                    setSnoozeState(context, prefs, instance, true)
                    return
                }
            }

            LogUtils.i("Max count reached. Marking instance as MISSED: " + instance.mId)

            // Stop alarm if this instance is firing it
            AlarmService.stopAlarm(context, instance)

            // Check parent if it needs to reschedule, disable or delete itself
            if (instance.mAlarmId != null) {
                updateParentAlarm(context, prefs, instance)
            }

            // Update alarm state
            instance.mAlarmState = AlarmInstance.MISSED_STATE
            instance.updateInstance(contentResolver)

            // Setup instance notification and scheduling timers
            AlarmNotifications.showMissedNotification(context, instance, SettingsDAO.getLanguageCode(prefs))
            scheduleInstanceStateChange(context, prefs, instance.getMissedTimeToLive(), instance, AlarmInstance.DISMISSED_STATE)

            cancelPowerOffAlarm(context, instance)
            // Instance is not valid anymore, so find next alarm that will fire and notify system
            updateNextAlarm(context)
        }

        /**
         * This will set the alarm instance to the PREDISMISSED_STATE and schedule an instance state
         * change to DISMISSED_STATE at the regularly scheduled firing time.
         *
         * @param context  application context
         * @param prefs    the [SharedPreferences] containing the user settings
         * @param instance to set state to
         */
        @JvmStatic
        fun setPreDismissState(context: Context, prefs: SharedPreferences, instance: AlarmInstance,
                               showToast: Boolean) {

            LogUtils.i("Setting pre-dismissed state to instance " + instance.mId)

            val alreadyPreDismissed = instance.mAlarmState == AlarmInstance.PREDISMISSED_STATE

            // Stop alarm if this instance is firing it; a single vibration will be performed if enabled in settings
            // to indicate that the alarm is correctly dismissed.
            if (!alreadyPreDismissed &&
                SettingsDAO.areSnoozedOrDismissedAlarmVibrationsEnabled(prefs)
            ) {
                AlarmService.stopAlarmWithSingleVibration(context, instance)
            }

            // Update alarm in database
            val contentResolver = context.contentResolver
            instance.mMissedAlarmCurrentCount = 0
            instance.mAlarmState = AlarmInstance.PREDISMISSED_STATE
            instance.updateInstance(contentResolver)

            // Setup instance notification and scheduling timers
            AlarmNotifications.clearNotification(context, instance)
            scheduleInstanceStateChange(context, prefs, instance.getAlarmTime(), instance, AlarmInstance.DISMISSED_STATE)

            val alarm = Alarm.getAlarm(contentResolver, instance.mAlarmId!!)

            // Display the alarm dismissal warning in a toast
            if (alarm != null && showToast && !alreadyPreDismissed) {
                val customLang = SettingsDAO.getLanguageCode(prefs)
                val style = ThemeUtils.getAccentStyle(context,
                    SettingsDAO.isAutoNightAccentColorEnabled(prefs),
                    SettingsDAO.getAccentColor(prefs),
                    SettingsDAO.getNightAccentColor(prefs))
                val font = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs))

                AppExecutors.getMainThread().post { AlarmUtils.showDismissToast(context, customLang, style, font, alarm, instance) }
            }

            // Already pre-dismissed instances are only being re-registered. Their parent was
            // rescheduled when the user originally dismissed them.
            if (instance.mAlarmId != null && !alreadyPreDismissed) {
                updateParentAlarm(context, prefs, instance)

                val nextInstance = AlarmInstance.getNextActiveInstanceByAlarmId(contentResolver, instance.mAlarmId!!)
                AlarmVisualCache.cacheDismissedAlarm(instance.mAlarmId, nextInstance)
            }

            // When the alarm is dismissed from the notification and all days of the week are selected,
            // correctly display the next occurrence in the alarm item.
            if (alarm != null && !alreadyPreDismissed && !SettingsDAO.isRepeatDayStyleEnabled(prefs, alarm.id)) {
                SettingsDAO.enableRepeatDayStyleIfAllDaysSelected(prefs, alarm.id)
            }

            cancelPowerOffAlarm(context, instance)
            updateNextAlarm(context)
        }

        /**
         * This just sets the alarm instance to DISMISSED_STATE.
         */
        @JvmStatic
        fun setDismissState(context: Context, prefs: SharedPreferences, instance: AlarmInstance) {
            LogUtils.i("Setting dismissed state to instance " + instance.mId)
            instance.mMissedAlarmCurrentCount = 0
            instance.mAlarmState = AlarmInstance.DISMISSED_STATE
            val contentResolver = context.contentResolver
            instance.updateInstance(contentResolver)

            // Clean up styled repeat day if needed
            val alarm = Alarm.getAlarm(contentResolver, instance.mAlarmId!!)
            if (alarm != null && SettingsDAO.isRepeatDayStyleEnabled(prefs, alarm.id)) {
                SettingsDAO.removeRepeatDayStyle(prefs, alarm.id)
            }

            cancelPowerOffAlarm(context, instance)
        }

        /**
         * This will delete the alarm instance, update the application notifications, and schedule
         * any state changes that need to occur in the future.
         *
         * @param context  application context
         * @param prefs    the [SharedPreferences] containing the user settings
         * @param instance to set state to
         */
        @JvmStatic
        fun deleteInstanceAndUpdateParent(context: Context, prefs: SharedPreferences,
                                          instance: AlarmInstance, showToast: Boolean) {

            val wasPreDismissed = instance.mAlarmState == AlarmInstance.PREDISMISSED_STATE
            LogUtils.i("Deleting instance " + instance.mId +
                (if (wasPreDismissed) " without updating parent alarm." else " and updating parent alarm."))

            // Stop alarm if this instance is firing it; a single vibration will be performed if enabled in settings
            // to indicate that the alarm is correctly dismissed.
            if (SettingsDAO.areSnoozedOrDismissedAlarmVibrationsEnabled(prefs)) {
                AlarmService.stopAlarmWithSingleVibration(context, instance)
            } else {
                // Stop alarm if this instance is firing it
                AlarmService.stopAlarm(context, instance)
            }

            // Remove all other timers and notifications associated to it
            unregisterInstance(context, prefs, instance)

            val contentResolver = context.contentResolver
            val alarm = Alarm.getAlarm(contentResolver, instance.mAlarmId!!)
            // Display the alarm dismissal warning in a toast
            if (alarm != null && showToast && !wasPreDismissed) {
                val customLang = SettingsDAO.getLanguageCode(prefs)
                val style = ThemeUtils.getAccentStyle(context,
                    SettingsDAO.isAutoNightAccentColorEnabled(prefs),
                    SettingsDAO.getAccentColor(prefs),
                    SettingsDAO.getNightAccentColor(prefs))
                val font = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(prefs))

                AppExecutors.getMainThread().post { AlarmUtils.showDismissToast(context, customLang, style, font, alarm, instance) }
            }

            // Pre-dismissed instances reschedule their parent when they enter PREDISMISSED_STATE.
            // When their original firing time arrives, only retire the skipped instance. Rescheduling
            // again can recreate the already skipped next occurrence as a normal active instance.
            if (instance.mAlarmId != null && !wasPreDismissed) {
                updateParentAlarm(context, prefs, instance)
            }

            // Delete instance as it is not needed anymore
            AlarmInstance.deleteInstance(contentResolver, instance.mId)

            if (instance.mAlarmId != null && !wasPreDismissed) {
                val nextInstance = AlarmInstance.getNextActiveInstanceByAlarmId(contentResolver, instance.mAlarmId!!)
                AlarmVisualCache.cacheDismissedAlarm(instance.mAlarmId, nextInstance)
            }

            // Instance is not valid anymore, so find next alarm that will fire and notify system
            updateNextAlarm(context)
        }

        /**
         * Unregisters and deletes all scheduled instances associated with a specific alarm, except for the currently active instance.
         *
         * <p>This is primarily used as a cleanup mechanism (e.g., when the system time changes backward, pushing a missed instance
         * back to a fired state) to ensure no duplicate or "ghost" instances remain scheduled for the same alarm.</p>
         *
         * @param context    The application context.
         * @param prefs      The SharedPreferences used to unregister the alarm states.
         * @param alarmId    The ID of the parent alarm whose instances are being cleaned up.
         * @param instanceId The ID of the current active instance that must be kept.
         */
        private fun deleteOtherInstances(context: Context, prefs: SharedPreferences, alarmId: Long, instanceId: Long) {
            val contentResolver = context.contentResolver
            val instances = AlarmInstance.getInstancesByAlarmId(contentResolver, alarmId)

            for (instance in instances) {
                if (instance.mId != instanceId) {
                    unregisterInstance(context, prefs, instance)
                    AlarmInstance.deleteInstance(contentResolver, instance.mId)
                }
            }
        }

        /**
         * This will set the instance state to DISMISSED_STATE and remove its notifications and
         * alarm timers.
         *
         * @param context  application context
         * @param prefs    the [SharedPreferences] containing the user settings
         * @param instance to unregister
         */
        @JvmStatic
        fun unregisterInstance(context: Context, prefs: SharedPreferences, instance: AlarmInstance) {
            LogUtils.i("Unregistering instance " + instance.mId)

            if (SettingsDAO.areSnoozedOrDismissedAlarmVibrationsEnabled(prefs)) {
                // Stop alarm if this instance is firing it; a single vibration will be performed
                // if enabled in settings to indicate that the alarm is correctly dismissed.
                AlarmService.stopAlarmWithSingleVibration(context, instance)
            } else {
                // Otherwise, stop alarm if this instance is firing it without vibration.
                AlarmService.stopAlarm(context, instance)
            }

            AlarmNotifications.clearNotification(context, instance)
            cancelScheduledInstanceStateChange(context, prefs, instance)
            setDismissState(context, prefs, instance)
        }

        /**
         * This registers the AlarmInstance to the state manager. This will look at the instance
         * and choose the most appropriate state to put it in. This is primarily used by new
         * alarms, but it can also be called when the system time changes.
         * <p>
         * Most state changes are handled by the states themselves, but during major time changes we
         * have to correct the alarm instance state. This means we have to handle special cases as
         * describe below:
         *
         * <ul>
         *     <li>Make sure all dismissed alarms are never re-activated</li>
         *     <li>Make sure pre-dismissed alarms stay pre-dismissed</li>
         *     <li>Make sure firing alarms stayed fired unless they should be auto-silenced</li>
         *     <li>Missed instance that have parents should be re-enabled if we went back in time</li>
         *     <li>If alarm was SNOOZED, then show the notification but don't update time</li>
         *     <li>If low priority notification was hidden, then make sure it stays hidden</li>
         * </ul>
         * <p>
         * If none of these special case are found, then we just check the time and see what is the
         * proper state for the instance.
         *
         * @param context  application context
         * @param prefs    the [SharedPreferences] containing the user settings
         * @param instance to register
         */
        @JvmStatic
        fun registerInstance(context: Context, prefs: SharedPreferences, instance: AlarmInstance,
                             updateNextAlarm: Boolean) {

            LogUtils.i("Registering instance: " + instance.mId)
            val cr = context.contentResolver
            val alarm = Alarm.getAlarm(cr, instance.mAlarmId!!)
            val currentTime = getCurrentTime()
            val alarmTime = instance.getAlarmTime()

            val hasMathMission = AlarmUtils.hasMathMission(
                alarm,
                SettingsDAO.getAlarmMathHardnessLevel(prefs),
                !SettingsDAO.getAlarmFeaturesToDisplay(prefs).contains(VISIBLE_MATH_HARDNESS_LEVEL)
            )

            val timeoutTime = instance.getTimeout(context, hasMathMission)
            val notificationReminderTime = SettingsDAO.getAlarmNotificationReminderTime(prefs)
            val notificationTime = instance.getNotificationTime(notificationReminderTime)
            val missedTTL = instance.getMissedTimeToLive()

            // Handle special use cases here
            if (instance.mAlarmState == AlarmInstance.DISMISSED_STATE) {
                // This should never happen, but add a quick check here
                LogUtils.e("Alarm Instance is dismissed, but never deleted")
                deleteInstanceAndUpdateParent(context, prefs, instance, false)
                return
            } else if (instance.mAlarmState == AlarmInstance.FIRED_STATE) {
                // Keep alarm firing, unless it should be timed out
                val hasTimeout = timeoutTime != null && currentTime.after(timeoutTime)
                if (!hasTimeout) {
                    setFiredState(context, prefs, instance)
                    return
                }
            } else if (instance.mAlarmState == AlarmInstance.MISSED_STATE) {
                if (currentTime.before(alarmTime)) {
                    if (instance.mAlarmId == null) {
                        LogUtils.i("Cannot restore missed instance for one-time alarm")
                        // This instance parent got deleted (i.e. deleteAfterUse), so we should not re-activate it.
                        deleteInstanceAndUpdateParent(context, prefs, instance, false)
                        return
                    }

                    // Make sure we re-enable the parent alarm of the instance because it will get activated by the below code
                    val nonNullAlarm = Objects.requireNonNull(alarm)
                    nonNullAlarm!!.enabled = true
                    AlarmVisualCache.invalidate(nonNullAlarm.id)
                    nonNullAlarm.updateAlarm(cr)

                    // If the hours and minutes of the instance differ from those of the parent alarm, it is a Snooze.
                    val wasSnoozed = alarmTime.get(Calendar.HOUR_OF_DAY) != nonNullAlarm.hour ||
                        alarmTime.get(Calendar.MINUTE) != nonNullAlarm.minutes

                    if (wasSnoozed) {
                        // We explicitly restore the SNOOZE_STATE to the database.
                        instance.mAlarmState = AlarmInstance.SNOOZE_STATE
                        instance.updateInstance(cr)
                        LogUtils.i("Restored missed snoozed alarm to SNOOZE_STATE")
                    }
                }
            } else if (instance.mAlarmState == AlarmInstance.PREDISMISSED_STATE) {
                if (currentTime.before(alarmTime)) {
                    setPreDismissState(context, prefs, instance, false)
                } else {
                    deleteInstanceAndUpdateParent(context, prefs, instance, false)
                }
                return
            }

            // Fix states that are time-sensitive
            if (currentTime.after(missedTTL)) {
                // Alarm is so old, just dismiss it
                deleteInstanceAndUpdateParent(context, prefs, instance, false)
            } else if (currentTime.after(alarmTime)) {
                // There is a chance that the TIME_SET occurred right when the alarm should go off, so
                // we need to add a check to see if we should fire the alarm instead of marking it missed.
                val alarmBuffer = Calendar.getInstance(instance.getTimeZone())
                alarmBuffer.time = alarmTime.time
                alarmBuffer.add(Calendar.SECOND, ALARM_FIRE_BUFFER)

                if (currentTime.before(alarmBuffer)) {
                    setFiredState(context, prefs, instance)
                } else {
                    setMissedState(context, prefs, instance)
                }
            } else if (instance.mAlarmState == AlarmInstance.SNOOZE_STATE) {
                // We only want to display snooze notification and not update the time,
                // so handle showing the notification directly
                AlarmNotifications.showSnoozeNotification(
                    context, instance, SettingsDAO.getLanguageCode(prefs), SettingsDAO.getGlobalIntentId(prefs))
                scheduleInstanceStateChange(context, prefs, instance.getAlarmTime(), instance, AlarmInstance.FIRED_STATE)
            } else if (currentTime.after(notificationTime)) {
                setNotificationState(context, prefs, instance)
            } else {
                // Alarm is still active, so initialize as a silent alarm
                setSilentState(context, prefs, instance)
            }

            // The caller prefers to handle updateNextAlarm for optimization
            if (updateNextAlarm) {
                AlarmStateManager.updateNextAlarm(context)
            }
        }

        /**
         * This will delete and unregister all instances associated with alarmId, without affect
         * the alarm itself. This should be used whenever modifying or deleting an alarm.
         *
         * @param context application context
         * @param prefs   the [SharedPreferences] containing the user settings
         * @param alarmId to find instances to delete.
         */
        @JvmStatic
        fun deleteAllInstances(context: Context, prefs: SharedPreferences, alarmId: Long) {
            LogUtils.i("Deleting all instances of alarm: " + alarmId)

            val cr = context.contentResolver
            val instances = AlarmInstance.getInstancesByAlarmId(cr, alarmId)

            for (instance in instances) {
                unregisterInstance(context, prefs, instance)
                AlarmInstance.deleteInstance(context.contentResolver, instance.mId)
            }

            updateNextAlarm(context)
        }

        /**
         * Fix and update all alarm instance when a time change event occurs.
         *
         * @param context application context
         * @param prefs   the [SharedPreferences] containing the user settings
         */
        @JvmStatic
        fun fixAlarmInstances(context: Context, prefs: SharedPreferences) {
            LogUtils.i("Fixing alarm instances")
            // Register all instances after major time changes or when phone restarts
            val contentResolver = context.contentResolver
            val currentTime = getCurrentTime()

            // Sort the instances in reverse chronological order so that later instances are fixed or deleted
            // before re-scheduling prior instances (which may re-create or update the later instances).
            val instances = AlarmInstance.getInstances(contentResolver, null)
            Collections.sort(instances as MutableList<AlarmInstance>) { lhs, rhs -> rhs.getAlarmTime().compareTo(lhs.getAlarmTime()) }

            for (instance in instances) {
                val alarm = Alarm.getAlarm(contentResolver, instance.mAlarmId!!)
                if (alarm == null) {
                    unregisterInstance(context, prefs, instance)
                    AlarmInstance.deleteInstance(contentResolver, instance.mId)
                    LogUtils.e("Found instance without matching alarm; deleting instance %s", instance)
                    continue
                }
                val priorAlarmTime = alarm.getPreviousAlarmTime()
                val missedTTLTime = instance.getMissedTimeToLive()
                // Note: Calendar.before(Object) returns false for null, matching the Java original.
                if (currentTime.before(priorAlarmTime) || currentTime.after(missedTTLTime)) {
                    val oldAlarmTime = instance.getAlarmTime()
                    val newAlarmTime = alarm.getNextAlarmTime(currentTime)
                    val logFormat = SimpleDateFormat("MM/dd/yyyy hh:mm a", Locale.US)
                    val oldTime = logFormat.format(oldAlarmTime.time)
                    val newTime = logFormat.format(newAlarmTime.time)

                    LogUtils.i("A time change has caused an existing alarm scheduled to fire at %s to" +
                        " be replaced by a new alarm scheduled to fire at %s", oldTime, newTime)

                    // The time change is so dramatic the AlarmInstance doesn't make any sense;
                    // remove it and schedule the new appropriate instance.
                    deleteInstanceAndUpdateParent(context, prefs, instance, false)
                } else {
                    registerInstance(context, prefs, instance, false)
                }
            }

            updateNextAlarm(context)
        }

        /**
         * Utility method to set alarm instance state via constants.
         *
         * @param context  application context
         * @param prefs    the [SharedPreferences] containing the user settings
         * @param instance to change state on
         * @param state    to change to
         */
        private fun setAlarmState(context: Context, prefs: SharedPreferences, instance: AlarmInstance?,
                                  state: Int) {

            if (instance == null) {
                LogUtils.e("Null alarm instance while setting state to %d", state)
                return
            }
            when (state) {
                AlarmInstance.SILENT_STATE -> setSilentState(context, prefs, instance)
                AlarmInstance.NOTIFICATION_STATE -> setNotificationState(context, prefs, instance)
                AlarmInstance.FIRED_STATE -> setFiredState(context, prefs, instance)
                AlarmInstance.SNOOZE_STATE -> setSnoozeState(context, prefs, instance, true)
                AlarmInstance.MISSED_STATE -> setMissedState(context, prefs, instance)
                AlarmInstance.PREDISMISSED_STATE -> setPreDismissState(context, prefs, instance, true)
                AlarmInstance.DISMISSED_STATE -> deleteInstanceAndUpdateParent(context, prefs, instance, true)
                else -> LogUtils.e("Trying to change to unknown alarm state: " + state)
            }
        }

        @JvmStatic
        fun handleIntent(context: Context, prefs: SharedPreferences, intent: Intent) {
            val action = intent.action
            LogUtils.v("AlarmStateManager received intent " + intent)
            if (CHANGE_STATE_ACTION == action) {
                val uri = intent.data

                if (uri == null) {
                    LogUtils.e("Cannot change state: intent data URI is null")
                    return
                }

                val instance = AlarmInstance.getInstance(context.contentResolver, AlarmInstance.getId(uri))
                if (instance == null) {
                    LogUtils.e("Can not change state for unknown instance: " + uri)
                    return
                }

                val globalId = SettingsDAO.getGlobalIntentId(prefs)
                val intentId = intent.getIntExtra(ALARM_GLOBAL_ID_EXTRA, -1)
                val alarmState = intent.getIntExtra(ALARM_STATE_EXTRA, -1)
                if (intentId != globalId) {
                    LogUtils.i("IntentId: " + intentId + " GlobalId: " + globalId + " AlarmState: " + alarmState)
                    // Allows to dismiss/snooze requests to go through
                    if (!intent.hasCategory(ALARM_DISMISS_TAG) && !intent.hasCategory(ALARM_SNOOZE_TAG)) {
                        LogUtils.i("Ignoring old Intent")
                        return
                    }
                }

                if (intent.getBooleanExtra(FROM_NOTIFICATION_EXTRA, false)) {
                    if (intent.hasCategory(ALARM_DISMISS_TAG)) {
                        Events.sendAlarmEvent(R.string.action_dismiss, R.string.label_notification)
                    } else if (intent.hasCategory(ALARM_SNOOZE_TAG)) {
                        Events.sendAlarmEvent(R.string.action_snooze, R.string.label_notification)
                    }
                }

                if (alarmState >= 0) {
                    setAlarmState(context, prefs, instance, alarmState)
                } else {
                    registerInstance(context, prefs, instance, true)
                }
            } else if (ACTION_DISMISS_MISSED_ALARM == action) {
                val notificationId = intent.getIntExtra(AlarmNotifications.EXTRA_NOTIFICATION_ID, -1)
                val instanceId = intent.getLongExtra(AlarmNotifications.EXTRA_MISSED_ALARM_INSTANCE_ID, -1)

                // Update the missed alarm notifications group
                AlarmNotifications.updateMissedAlarmGroupNotification(context, notificationId, null)

                // Clean instance
                if (instanceId != -1L) {
                    val instance = AlarmInstance.getInstance(context.contentResolver, instanceId)
                    if (instance != null) {
                        deleteInstanceAndUpdateParent(context, prefs, instance, false)
                    }
                }
            }
        }

        /**
         * Creates an intent that can be used to set an AlarmManager alarm to set the next alarm
         * indicators.
         */
        @JvmStatic
        fun createIndicatorIntent(context: Context): Intent {
            return Intent(context, AlarmStateManager::class.java).setAction(INDICATOR_ACTION)
        }

        /**
         * Attempts to set a power-off alarm on supported devices.
         * <p>
         * On certain models (e.g., ZTE Libero 5G II), this action is blocked by the system.
         * This method performs a compatibility check before sending the broadcast.</p>
         */
        private fun setPowerOffAlarm(context: Context, instance: AlarmInstance) {
            try {
                LogUtils.i("Set next Power-off alarm : instance id " + instance.mId)
                val intent = Intent(ACTION_SET_POWEROFF_ALARM)
                intent.addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                intent.setPackage(POWER_OFF_ALARM_PACKAGE)
                intent.putExtra(TIME, instance.getAlarmTime().timeInMillis)
                context.sendBroadcast(intent)
            } catch (ignored: Exception) {
                // Power-off alarm feature is unsupported or blocked.
            }
        }

        /**
         * Attempts to cancel a previously set power-off alarm on supported devices.
         * <p>
         * Some manufacturers (e.g., ZTE Libero 5G II) do not support this broadcast,
         * in which case the method safely aborts and logs a warning.
         */
        private fun cancelPowerOffAlarm(context: Context, instance: AlarmInstance) {
            try {
                LogUtils.i("Cancel Power-off alarm : instance id " + instance.mId)
                val intent = Intent(ACTION_CANCEL_POWEROFF_ALARM)
                intent.addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                intent.putExtra(TIME, instance.getAlarmTime().timeInMillis)
                intent.setPackage(POWER_OFF_ALARM_PACKAGE)
                context.sendBroadcast(intent)
            } catch (ignored: Exception) {
                // Power-off alarm feature is unsupported or blocked.
            }
        }
    }
}
