/*
 * Copyright (C) 2010 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.controller

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Typeface
import android.media.AudioManager
import android.media.AudioManager.STREAM_ALARM
import android.net.Uri
import android.os.Bundle
import android.os.Parcelable
import android.provider.AlarmClock
import android.text.TextUtils
import android.text.format.DateUtils
import android.text.format.DateUtils.SECOND_IN_MILLIS

import com.anshlabs.clock.DeskClock
import com.anshlabs.clock.DeskClockApplication
import com.anshlabs.clock.R
import com.anshlabs.clock.alarms.AlarmFragment
import com.anshlabs.clock.alarms.AlarmStateManager
import com.anshlabs.clock.alarms.AlarmVisualCache
import com.anshlabs.clock.alarms.alarmselection.AlarmSelectionActivity
import com.anshlabs.clock.alarms.alarmselection.AlarmSelectionActivity.Companion.ACTION_DISMISS
import com.anshlabs.clock.alarms.alarmselection.AlarmSelectionActivity.Companion.EXTRA_ACTION
import com.anshlabs.clock.alarms.alarmselection.AlarmSelectionActivity.Companion.EXTRA_ALARMS
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.data.Timer
import com.anshlabs.clock.data.Weekdays
import com.anshlabs.clock.events.Events
import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.provider.AlarmInstance
import com.anshlabs.clock.provider.ClockContract

import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_ALARM_BACKGROUND_IMAGE
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TAB_ALARM
import com.anshlabs.clock.settings.PreferencesDefaultValues.VISIBLE_TAB_TIMER
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VISIBLE_TABS
import com.anshlabs.clock.timer.TimerFragment
import com.anshlabs.clock.timer.TimerService
import com.anshlabs.clock.uidata.UiDataModel
import com.anshlabs.clock.uidata.UiDataModel.Tab.ALARMS
import com.anshlabs.clock.uidata.UiDataModel.Tab.TIMERS
import com.anshlabs.clock.utils.AlarmUtils
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.RingtoneUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils

import java.util.ArrayList
import java.util.Calendar
import java.util.HashSet
import java.util.Iterator

/**
 * This activity is never visible. It processes all public intents defined by {@link AlarmClock}
 * that apply to alarms and timers. Its definition in AndroidManifest.xml requires callers to hold
 * the com.android.alarm.permission.SET_ALARM permission to complete the requested action.
 */
class HandleApiCalls : Activity() {

    private lateinit var mAppContext: Context
    private lateinit var mPrefs: SharedPreferences
    private lateinit var mDataModel: DataModel
    private lateinit var mUiDataModel: UiDataModel

    @SuppressLint("ThreadConstraint")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mAppContext = applicationContext
        mPrefs = DeskClockApplication.getDefaultSharedPreferences(mAppContext)
        mDataModel = DataModel.getDataModel()
        mUiDataModel = UiDataModel.getUiDataModel()

        try {
            val intent = this.intent
            val action = if (intent == null) null else intent.action
            if (action == null) {
                return
            }
            LOGGER.i("onCreate: " + intent)

            when (action) {
                AlarmClock.ACTION_SET_ALARM -> {
                    ensureTabIsVisible(VISIBLE_TAB_ALARM)
                    handleSetAlarm(intent)
                }
                AlarmClock.ACTION_SHOW_ALARMS -> {
                    ensureTabIsVisible(VISIBLE_TAB_ALARM)
                    handleShowAlarms()
                }
                AlarmClock.ACTION_SET_TIMER -> {
                    ensureTabIsVisible(VISIBLE_TAB_TIMER)
                    handleSetTimer(intent)
                }
                AlarmClock.ACTION_SHOW_TIMERS -> {
                    ensureTabIsVisible(VISIBLE_TAB_TIMER)
                    handleShowTimers()
                }
                AlarmClock.ACTION_DISMISS_ALARM -> {
                    ensureTabIsVisible(VISIBLE_TAB_ALARM)
                    handleDismissAlarm(intent)
                }
                AlarmClock.ACTION_SNOOZE_ALARM -> {
                    ensureTabIsVisible(VISIBLE_TAB_ALARM)
                    handleSnoozeAlarm()
                }
                AlarmClock.ACTION_DISMISS_TIMER -> {
                    ensureTabIsVisible(VISIBLE_TAB_TIMER)
                    handleDismissTimer(intent)
                }
            }
        } catch (e: Exception) {
            LOGGER.wtf(e)
        } finally {
            finish()
        }
    }

    private fun ensureTabIsVisible(requiredTabStr: String) {
        val visibleTabs = SettingsDAO.getVisibleTabs(mPrefs)

        if (!visibleTabs.contains(requiredTabStr)) {
            // The requested tab is hidden; re-enable it
            val newTabs = HashSet(visibleTabs)
            newTabs.add(requiredTabStr)
            mPrefs.edit().putStringSet(KEY_VISIBLE_TABS, newTabs).apply()

            // Update shortcuts in the background
            Controller.getController().updateShortcuts()
        }
    }

    private fun handleDismissAlarm(intent: Intent) {
        // Change to the alarms tab.
        mUiDataModel.setSelectedTab(ALARMS)

        // Open DeskClock which is now positioned on the alarms tab.
        startActivity(Intent(mAppContext, DeskClock::class.java))

        DismissAlarmAsync(this, mAppContext, mPrefs, intent).execute()
    }

    private fun handleSnoozeAlarm() {
        val cr = mAppContext.contentResolver

        AppExecutors.getDiskIO().execute {
            val alarmInstances = AlarmInstance.getInstancesByState(cr, AlarmInstance.FIRED_STATE)
            if (alarmInstances.isEmpty()) {
                val reason = mAppContext.getString(R.string.no_firing_alarms)
                safeNotifyVoiceFailure(this, reason)
                LOGGER.i("No firing alarms")
                return@execute
            }

            for (firingAlarmInstance in alarmInstances) {
                snoozeAlarm(this, mPrefs, firingAlarmInstance)
            }
        }
    }

    /***
     * Processes the SET_ALARM intent
     * @param intent Intent passed to the app
     */
    private fun handleSetAlarm(intent: Intent) {
        // Validate the hour, if one was given.
        var hour = -1
        if (intent.hasExtra(AlarmClock.EXTRA_HOUR)) {
            hour = intent.getIntExtra(AlarmClock.EXTRA_HOUR, hour)
            if (hour < 0 || hour > 23) {
                val mins = intent.getIntExtra(AlarmClock.EXTRA_MINUTES, 0)
                val voiceMessage = getString(R.string.invalid_time, hour, mins, " ")
                Controller.getController().notifyVoiceFailure(this, voiceMessage)
                LOGGER.i("Illegal hour: " + hour)
                return
            }
        }

        // Validate the minute, if one was given.
        val minutes = intent.getIntExtra(AlarmClock.EXTRA_MINUTES, 0)
        if (minutes < 0 || minutes > 59) {
            val voiceMessage = getString(R.string.invalid_time, hour, minutes, " ")
            Controller.getController().notifyVoiceFailure(this, voiceMessage)
            LOGGER.i("Illegal minute: " + minutes)
            return
        }

        val skipUi = intent.getBooleanExtra(AlarmClock.EXTRA_SKIP_UI, false)

        // If time information was not provided an existing alarm cannot be located and a new one
        // cannot be created so show the UI for creating the alarm from scratch per spec.
        if (hour == -1) {
            // Change to the alarms tab.
            mUiDataModel.setSelectedTab(ALARMS)

            // Intent has no time or an invalid time, open the alarm creation UI.
            val createAlarm = Alarm.createIntent(this, DeskClock::class.java, Alarm.INVALID_ID)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(AlarmFragment.ALARM_CREATE_NEW_INTENT_EXTRA, true)

            // Open DeskClock which is now positioned on the alarms tab.
            startActivity(createAlarm)
            val voiceMessage = getString(R.string.invalid_time, hour, minutes, " ")
            Controller.getController().notifyVoiceFailure(this, voiceMessage)
            LOGGER.i("Missing alarm time; opening UI")
            return
        }

        val selection = StringBuilder()
        val argsList = ArrayList<String>()
        setSelectionFromIntent(intent, hour, minutes, selection, argsList)

        // Try to locate an existing alarm using the intent data.
        val cr = contentResolver
        val args = argsList.toTypedArray()
        val alarms = Alarm.getAlarms(cr, selection.toString(), *args)

        val alarm: Alarm
        if (alarms.isNotEmpty()) {
            // Enable the first matching alarm.
            alarm = alarms[0]
            alarm.enabled = true
            AlarmVisualCache.invalidate(alarm.id)
            alarm.updateAlarm(cr)

            // Delete all old instances.
            AlarmStateManager.deleteAllInstances(this, mPrefs, alarm.id)

            Events.sendAlarmEvent(R.string.action_update, R.string.label_intent)
            LOGGER.i("Updated alarm: " + alarm)
        } else {
            // No existing alarm could be located; create one using the intent data.
            alarm = Alarm()
            updateAlarmFromIntent(alarm, intent)
            applyAlarmSettings(mAppContext, mPrefs, alarm)

            // Save the new alarm.
            alarm.addAlarm(cr)

            Events.sendAlarmEvent(R.string.action_create, R.string.label_intent)
            LOGGER.i("Created new alarm: " + alarm)
        }

        // Schedule the next instance.
        val now = mDataModel.getCalendar()
        val alarmInstance = alarm.createInstanceAfter(now)
        setupInstance(alarmInstance, skipUi)

        val timeFormat: java.text.DateFormat = android.text.format.DateFormat.getTimeFormat(this)
        timeFormat.timeZone = alarmInstance.getTimeZone()

        val time = timeFormat.format(alarmInstance.getAlarmTime().time)

        Controller.getController().notifyVoiceSuccess(this, getString(R.string.alarm_is_set, time))
    }

    private fun handleDismissTimer(intent: Intent) {
        val dataUri = intent.data
        if (dataUri != null) {
            val selectedTimer = getSelectedTimer(dataUri)
            if (selectedTimer != null) {
                if (selectedTimer.getDeleteAfterUse()) {
                    mDataModel.removeTimer(selectedTimer, R.string.label_intent)
                } else {
                    mDataModel.resetTimer(selectedTimer, R.string.label_intent)
                }

                Controller.getController().notifyVoiceSuccess(
                    this, resources.getQuantityString(R.plurals.expired_timers_dismissed, 1))
                LOGGER.i("Timer dismissed: " + selectedTimer)
            } else {
                Controller.getController().notifyVoiceFailure(this, getString(R.string.invalid_timer))
                LOGGER.e("Could not dismiss timer: invalid URI")
            }
        } else {
            val expiredTimers = mDataModel.getExpiredTimers()
            if (expiredTimers.isNotEmpty()) {
                val numberOfTimers = expiredTimers.size
                var allDeleted = true

                for (timer in expiredTimers) {
                    if (!timer.getDeleteAfterUse()) {
                        allDeleted = false
                        break
                    }
                }

                mDataModel.resetOrDeleteExpiredTimers(R.string.label_intent)

                val pluralResId = if (allDeleted) R.plurals.expired_timers_deleted else R.plurals.expired_timers_dismissed
                val timersDismissedMessage = resources.getQuantityString(pluralResId, numberOfTimers, numberOfTimers)

                Controller.getController().notifyVoiceSuccess(this, timersDismissedMessage)
                LOGGER.i(timersDismissedMessage)
            } else {
                Controller.getController().notifyVoiceFailure(this, getString(R.string.no_expired_timers))
                LOGGER.e("Could not dismiss timer: no expired timers")
            }
        }
    }

    private fun getSelectedTimer(dataUri: Uri): Timer? {
        return try {
            val timerId = ContentUris.parseId(dataUri).toInt()
            mDataModel.getTimer(timerId)
        } catch (e: NumberFormatException) {
            null
        }
    }

    private fun handleShowAlarms() {
        Events.sendAlarmEvent(R.string.action_show, R.string.label_intent)

        mUiDataModel.setSelectedTab(ALARMS)

        startActivity(Intent(this, DeskClock::class.java))
    }

    private fun handleShowTimers() {
        val showTimersIntent = Intent(this, DeskClock::class.java)
            .setAction(TimerService.ACTION_SHOW_TIMER)

        val timers = mDataModel.getTimers()
        if (timers.isNotEmpty()) {
            val newestTimer = timers[timers.size - 1]
            showTimersIntent.putExtra(TimerService.EXTRA_TIMER_ID, newestTimer.getId())
        }

        // Open DeskClock positioned on the timers tab.
        mUiDataModel.setSelectedTab(TIMERS)
        startActivity(showTimersIntent)
    }

    private fun handleSetTimer(intent: Intent) {
        // If no length is supplied, show the timer setup view.
        if (!intent.hasExtra(AlarmClock.EXTRA_LENGTH)) {
            // Change to the timers tab.
            mUiDataModel.setSelectedTab(TIMERS)

            // Open DeskClock which is now positioned on the timers tab and show the timer setup.
            startActivity(TimerFragment.createTimerSetupIntent(this))
            LOGGER.i("Showing timer setup")
            return
        }

        // Verify that the timer length is between one second and one day.
        val lengthMillis = SECOND_IN_MILLIS * intent.getIntExtra(AlarmClock.EXTRA_LENGTH, 0)
        if (lengthMillis < Timer.MIN_LENGTH) {
            val voiceMessage = getString(R.string.invalid_timer_length)
            Controller.getController().notifyVoiceFailure(this, voiceMessage)
            LOGGER.i("Invalid timer length requested: " + lengthMillis)
            return
        }

        val label = getLabelFromIntent(intent, "")
        val skipUi = intent.getBooleanExtra(AlarmClock.EXTRA_SKIP_UI, false)

        // Attempt to reuse an existing timer that is Reset with the same length and label.
        var timer: Timer? = null
        for (t in mDataModel.getTimers()) {
            if (!t.isReset()) {
                continue
            }
            if (t.getLength() != lengthMillis) {
                continue
            }
            if (!TextUtils.equals(label, t.getLabel())) {
                continue
            }

            timer = t
            break
        }

        // Create a new timer if one could not be reused.
        if (timer == null) {
            val defaultTimeToAddToTimer = SettingsDAO.getDefaultTimeToAddToTimer(mPrefs).toString()
            val defaultTimeToRemoveToTimer = SettingsDAO.getDefaultTimeToRemoveToTimer(mPrefs).toString()
            val vibrationPattern = SettingsDAO.getTimerVibrationPattern(mPrefs)
            val ringtoneUri = mDataModel.getTimerRingtoneUri()
            val autoSilenceDuration = SettingsDAO.getTimerAutoSilenceDuration(mPrefs)
            val volumeCrescendoDuration = SettingsDAO.getTimerVolumeCrescendoDuration(mPrefs)
            val isVibrate = SettingsDAO.isTimerVibrate(mPrefs)
            val isFlashOn = SettingsDAO.shouldTurnOnBackFlashForExpiredTimer(mPrefs)

            timer = mDataModel.addTimer(
                lengthMillis,
                label,
                defaultTimeToAddToTimer,
                defaultTimeToRemoveToTimer,
                ringtoneUri,
                autoSilenceDuration,
                volumeCrescendoDuration,
                isVibrate,
                vibrationPattern,
                isFlashOn,
                false,
                skipUi
            )

            Events.sendTimerEvent(R.string.action_create, R.string.label_intent)
        }

        // Start the selected timer.
        mDataModel.startTimer(timer)
        Events.sendTimerEvent(R.string.action_start, R.string.label_intent)
        Controller.getController().notifyVoiceSuccess(this, getString(R.string.timer_created))

        // If not instructed to skip the UI, display the running timer.
        if (!skipUi) {
            // Change to the timers tab.
            mUiDataModel.setSelectedTab(TIMERS)

            // Open DeskClock which is now positioned on the timers tab.
            startActivity(Intent(this, DeskClock::class.java)
                .setAction(TimerService.ACTION_SHOW_TIMER)
                .putExtra(TimerService.EXTRA_TIMER_ID, timer.getId()))
        }
    }

    private fun setupInstance(instance: AlarmInstance, skipUi: Boolean) {
        instance.addInstance(contentResolver)
        AlarmStateManager.registerInstance(this, mPrefs, instance, true)

        val style = ThemeUtils.getAccentStyle(this,
            SettingsDAO.isAutoNightAccentColorEnabled(mPrefs),
            SettingsDAO.getAccentColor(mPrefs),
            SettingsDAO.getNightAccentColor(mPrefs))
        val font = ThemeUtils.loadFont(SettingsDAO.getGeneralFont(mPrefs))

        AlarmUtils.popAlarmSetToast(this, style, font, instance.getAlarmTime().timeInMillis)
        if (!skipUi) {
            // Change to the alarms tab.
            mUiDataModel.setSelectedTab(ALARMS)

            // Open DeskClock which is now positioned on the alarms tab.
            val showAlarm = Alarm.createIntent(this, DeskClock::class.java, instance.mAlarmId!!)
                .putExtra(AlarmFragment.SCROLL_TO_ALARM_INTENT_EXTRA, instance.mAlarmId!!)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(showAlarm)
        }
    }

    /**
     * Assemble a database where clause to search for an alarm matching the given {@code hour} and
     * {@code minutes} as well as all the optional information within the {@code intent}
     * including:
     *
     * <ul>
     *     <li>alarm message</li>
     *     <li>repeat days</li>
     *     <li>vibration setting</li>
     *     <li>ringtone uri</li>
     * </ul>
     *
     * @param intent    contains details of the alarm to be located
     * @param hour      the hour of the day of the alarm
     * @param minutes   the minute of the hour of the alarm
     * @param selection an out parameter containing a SQL where clause
     * @param args      an out parameter containing the values to substitute into the {@code selection}
     */
    private fun setSelectionFromIntent(
        intent: Intent, hour: Int, minutes: Int, selection: StringBuilder,
        args: MutableList<String>
    ) {

        selection.append(ClockContract.AlarmsColumns.HOUR).append("=?")
        args.add(hour.toString())
        selection.append(" AND ").append(ClockContract.AlarmsColumns.MINUTES).append("=?")
        args.add(minutes.toString())

        if (intent.hasExtra(AlarmClock.EXTRA_MESSAGE)) {
            selection.append(" AND ").append(ClockContract.AlarmSettingColumns.LABEL).append("=?")
            args.add(getLabelFromIntent(intent, ""))
        }

        // Days is treated differently than other fields because if days is not specified, it
        // explicitly means "not recurring".
        selection.append(" AND ").append(ClockContract.AlarmsColumns.DAYS_OF_WEEK).append("=?")
        args.add(getDaysFromIntent(intent, Weekdays.NONE)!!.getBits().toString())

        if (intent.hasExtra(AlarmClock.EXTRA_VIBRATE)) {
            selection.append(" AND ").append(ClockContract.AlarmSettingColumns.VIBRATE).append("=?")
            args.add(if (intent.getBooleanExtra(AlarmClock.EXTRA_VIBRATE, false)) "1" else "0")
        }

        if (intent.hasExtra(AlarmClock.EXTRA_RINGTONE)) {
            selection.append(" AND ").append(ClockContract.AlarmSettingColumns.RINGTONE).append("=?")

            // If the intent explicitly specified a NULL ringtone, treat it as the default ringtone.
            val defaultRingtone = mDataModel.getDefaultAlarmRingtoneUriFromSettings()
            val ringtone = getAlertFromIntent(intent, defaultRingtone)
            args.add(ringtone.toString())
        }
    }

    /**
     * A record that asynchronously dismisses the alarms selected by the given intent.
     */
    private data class DismissAlarmAsync(
        val mActivity: Activity?,
        val mContext: Context,
        val mPrefs: SharedPreferences,
        val mIntent: Intent
    ) {
        fun execute() {
            val appContext = mContext.applicationContext
            val cr = appContext.contentResolver

            AppExecutors.getDiskIO().execute {
                val alarms = Alarm.getEnabledAlarms(appContext)
                if (alarms.isEmpty()) {
                    val reason = appContext.getString(R.string.no_scheduled_alarms)
                    safeNotifyVoiceFailure(mActivity, reason)
                    LOGGER.i("No scheduled alarms")
                    return@execute
                }

                // Remove Alarms in MISSED, DISMISSED, and PRE-DISMISSED states
                val i = (alarms as MutableList<Alarm>).iterator()
                while (i.hasNext()) {
                    val instance = AlarmInstance.getNextUpcomingInstanceByAlarmId(cr, i.next().id)
                    if (instance == null || instance.mAlarmState > AlarmInstance.FIRED_STATE) {
                        i.remove()
                    }
                }

                val searchMode = mIntent.getStringExtra(AlarmClock.EXTRA_ALARM_SEARCH_MODE)
                if (searchMode == null && alarms.size > 1) {
                    // Shows the UI where user picks which alarm they want to DISMISS
                    val pickSelectionIntent = Intent(mContext,
                        AlarmSelectionActivity::class.java)
                        .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        .putExtra(EXTRA_ACTION, ACTION_DISMISS)
                        .putExtra(EXTRA_ALARMS, alarms.toTypedArray())
                    appContext.startActivity(pickSelectionIntent)
                    val voiceMessage = appContext.getString(R.string.pick_alarm_to_dismiss)
                    safeNotifyVoiceSuccess(mActivity, voiceMessage)
                    return@execute
                }

                // Fetch the alarms that are specified by the intent
                val fetchMatchingAlarmsAction = FetchMatchingAlarmsAction(mContext, alarms, mIntent, mActivity)
                fetchMatchingAlarmsAction.run()
                val matchingAlarms = fetchMatchingAlarmsAction.getMatchingAlarms()

                // If there are multiple matching alarms, and it wasn't expected disambiguate what the user meant
                if (AlarmClock.ALARM_SEARCH_MODE_ALL != searchMode && matchingAlarms.size > 1) {
                    val pickSelectionIntent = Intent(mContext,
                        AlarmSelectionActivity::class.java)
                        .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        .putExtra(EXTRA_ACTION, ACTION_DISMISS)
                        .putExtra(EXTRA_ALARMS, matchingAlarms.toTypedArray())
                    mContext.startActivity(pickSelectionIntent)
                    val voiceMessage = mContext.getString(R.string.pick_alarm_to_dismiss)
                    safeNotifyVoiceSuccess(mActivity, voiceMessage)
                    return@execute
                }

                // Apply the action to the matching alarms
                for (alarm in matchingAlarms) {
                    val bestContext = if (mActivity != null && !mActivity.isDestroyed) mActivity else appContext
                    dismissAlarm(bestContext, mPrefs, alarm)
                    LOGGER.i("Alarm dismissed: " + alarm)
                }
            }
        }
    }

    companion object {
        private val LOGGER = LogUtils.Logger("HandleApiCalls")

        @JvmStatic
        fun dismissAlarm(context: Context, prefs: SharedPreferences, alarm: Alarm) {
            val instance = AlarmInstance.getNextUpcomingInstanceByAlarmId(context.contentResolver, alarm.id)
            if (instance == null) {
                val reason = context.getString(R.string.no_alarm_scheduled_for_this_time)
                if (context is Activity) {
                    Controller.getController().notifyVoiceFailure(context, reason)
                }
                LOGGER.i("No alarm instance to dismiss")
                return
            }

            dismissAlarmInstance(context, prefs, instance)
        }

        @JvmStatic
        fun dismissAlarmInstance(context: Context, prefs: SharedPreferences, instance: AlarmInstance) {
            Utils.enforceNotMainLooper()

            val appContext = context.applicationContext
            val timeFormat: java.text.DateFormat = android.text.format.DateFormat.getTimeFormat(appContext)
            timeFormat.timeZone = instance.getTimeZone()

            val time = timeFormat.format(instance.getAlarmTime().time)

            if (instance.mAlarmState == AlarmInstance.FIRED_STATE || instance.mAlarmState == AlarmInstance.SNOOZE_STATE) {
                // Always dismiss alarms that are fired or snoozed.
                AlarmStateManager.deleteInstanceAndUpdateParent(appContext, prefs, instance, true)
            } else if (isAlarmWithin24Hours(instance)) {
                // Upcoming alarms are always pre-dismissed.
                AlarmStateManager.setPreDismissState(appContext, prefs, instance, true)
            } else {
                // Otherwise the alarm cannot be dismissed at this time.
                val reason = context.getString(R.string.alarm_cant_be_dismissed_still_more_than_24_hours_away, time)
                if (context is Activity) {
                    Controller.getController().notifyVoiceFailure(context, reason)
                }
                LOGGER.i("Can't dismiss alarm more than 24 hours in advance")
                return
            }

            // Log the successful dismissal.
            val reason = appContext.getString(R.string.alarm_is_dismissed, time)
            if (context is Activity) {
                Controller.getController().notifyVoiceSuccess(context, reason)
            }
            LOGGER.i("Alarm dismissed: " + instance)
            Events.sendAlarmEvent(R.string.action_dismiss, R.string.label_intent)
        }

        private fun isAlarmWithin24Hours(alarmInstance: AlarmInstance): Boolean {
            val nextAlarmTime = alarmInstance.getAlarmTime()
            val nextAlarmTimeMillis = nextAlarmTime.timeInMillis
            return nextAlarmTimeMillis - System.currentTimeMillis() <= DateUtils.DAY_IN_MILLIS
        }

        private fun snoozeAlarm(activity: Activity, prefs: SharedPreferences, alarmInstance: AlarmInstance) {
            Utils.enforceNotMainLooper()

            val timeFormat: java.text.DateFormat = android.text.format.DateFormat.getTimeFormat(activity)
            timeFormat.timeZone = alarmInstance.getTimeZone()

            val time = timeFormat.format(alarmInstance.getAlarmTime().time)
            val reason = activity.getString(R.string.alarm_is_snoozed, time)
            AlarmStateManager.setSnoozeState(activity, prefs, alarmInstance, true)

            Controller.getController().notifyVoiceSuccess(activity, reason)
            LOGGER.i("Alarm snoozed: " + alarmInstance)
            Events.sendAlarmEvent(R.string.action_snooze, R.string.label_intent)
        }

        /**
         * @param alarm  the alarm to be updated
         * @param intent the intent containing new alarm field values to merge into the {@code alarm}
         */
        private fun updateAlarmFromIntent(alarm: Alarm, intent: Intent) {
            alarm.label = getLabelFromIntent(intent, alarm.label)
            alarm.hour = intent.getIntExtra(AlarmClock.EXTRA_HOUR, alarm.hour)
            alarm.minutes = intent.getIntExtra(AlarmClock.EXTRA_MINUTES, alarm.minutes)
            alarm.alert = getAlertFromIntent(intent, alarm.alert)
            alarm.daysOfWeek = getDaysFromIntent(intent, alarm.daysOfWeek)
        }

        /**
         * Applies default application-level settings to the given {@link Alarm} instance.
         *
         * <p>This method sets the alarm's behavior based on user preferences stored in
         * {@link SharedPreferences}. It is typically used when creating a new alarm to ensure
         * consistency with global settings such as vibration, flash, ringtone timeout,
         * auto-deletion after use,the auto silence duration, the snooze duration and
         * the crescendo duration.</p>
         *
         * @param alarm the {@link Alarm} object to which default settings will be applied
         * @param prefs the {@link SharedPreferences} containing the user's default alarm preferences
         */
        private fun applyAlarmSettings(context: Context, prefs: SharedPreferences, alarm: Alarm) {
            val audioManager = context.applicationContext.getSystemService(AudioManager::class.java)

            alarm.enabled = true
            alarm.vibrate = SettingsDAO.areAlarmVibrationsEnabledByDefault(prefs)
            alarm.vibrationPattern = SettingsDAO.getVibrationPattern(prefs)
            alarm.flash = SettingsDAO.shouldTurnOnBackFlashForTriggeredAlarm(prefs)
            alarm.deleteAfterUse = SettingsDAO.isOccasionalAlarmDeletedByDefault(prefs)
            alarm.autoSilenceDuration = SettingsDAO.getAlarmTimeout(prefs)
            alarm.snoozeDuration = SettingsDAO.getSnoozeLength(prefs)
            alarm.missedAlarmRepeatLimit = SettingsDAO.getMissedAlarmRepeatLimit(prefs)
            alarm.crescendoDuration = SettingsDAO.getAlarmVolumeCrescendoDuration(prefs)
            alarm.alarmVolume = audioManager.getStreamVolume(STREAM_ALARM)
            alarm.backgroundImage = DEFAULT_ALARM_BACKGROUND_IMAGE
            alarm.blurIntensity = SettingsDAO.getAlarmBlurIntensity(prefs)
            alarm.mathHardnessLevel = SettingsDAO.getAlarmMathHardnessLevel(prefs)
            alarm.lock = false
            alarm.timeZone = ""
            alarm.categoryIds = longArrayOf(Alarm.DEFAULT_CATEGORY_ID)
            alarm.taskName = ""
            alarm.taskUrl = ""
            alarm.disableDND = SettingsDAO.shouldDisableDNDForTriggeredAlarm(prefs)
        }

        private fun getLabelFromIntent(intent: Intent, defaultLabel: String?): String {
            val message = intent.getStringExtra(AlarmClock.EXTRA_MESSAGE)
            return if (message != null) message else (defaultLabel ?: "")
        }

        private fun getDaysFromIntent(intent: Intent, defaultWeekdays: Weekdays?): Weekdays? {
            if (!intent.hasExtra(AlarmClock.EXTRA_DAYS)) {
                return defaultWeekdays
            }

            val days = intent.getIntegerArrayListExtra(AlarmClock.EXTRA_DAYS)
            if (days != null) {
                val daysArray = IntArray(days.size)
                for (i in days.indices) {
                    daysArray[i] = days[i]
                }
                return Weekdays.fromCalendarDays(*daysArray)
            } else {
                // API says to use an ArrayList<Integer> but we allow the user to use an int[] too.
                val daysArray = intent.getIntArrayExtra(AlarmClock.EXTRA_DAYS)
                if (daysArray != null) {
                    return Weekdays.fromCalendarDays(*daysArray)
                }
            }
            return defaultWeekdays
        }

        private fun getAlertFromIntent(intent: Intent, defaultUri: Uri?): Uri? {
            val alert = intent.getStringExtra(AlarmClock.EXTRA_RINGTONE)
            if (alert == null) {
                return defaultUri
            } else if (AlarmClock.VALUE_RINGTONE_SILENT == alert || alert.isEmpty()) {
                return RingtoneUtils.RINGTONE_SILENT
            }

            return Uri.parse(alert)
        }

        private fun safeNotifyVoiceSuccess(activity: Activity?, message: String) {
            if (activity == null) {
                return
            }

            AppExecutors.getMainThread().post {
                if (!activity.isFinishing && !activity.isDestroyed) {
                    Controller.getController().notifyVoiceSuccess(activity, message)
                }
            }
        }

        private fun safeNotifyVoiceFailure(activity: Activity?, message: String) {
            if (activity == null) {
                return
            }

            AppExecutors.getMainThread().post {
                if (!activity.isFinishing && !activity.isDestroyed) {
                    Controller.getController().notifyVoiceFailure(activity, message)
                }
            }
        }
    }
}
