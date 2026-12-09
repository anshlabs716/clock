/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.data

import android.app.Service
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.text.format.DateFormat

import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat

import com.anshlabs.clock.DeskClockApplication
import com.anshlabs.clock.R
import com.anshlabs.clock.settings.PreferencesDefaultValues
import com.anshlabs.clock.settings.PreferencesKeys
import com.anshlabs.clock.timer.TimerService
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.Utils

import java.util.ArrayList
import java.util.Calendar

/**
 * All application-wide data is accessible through this singleton.
 */
class DataModel private constructor() {

    private var mHandler: Handler? = null

    /**
     * The model from which city data are fetched.
     */
    private var mCityModel: CityModel? = null

    /**
     * The model from which timer data are fetched.
     */
    private var mTimerModel: TimerModel? = null

    /**
     * The model from which alarm data are fetched.
     */
    private var mAlarmModel: AlarmModel? = null

    /**
     * The model from which data about settings that silence alarms are fetched.
     */
    private var mSilentSettingsModel: SilentSettingsModel? = null

    /**
     * The model from which stopwatch data are fetched.
     */
    private var mStopwatchModel: StopwatchModel? = null

    /**
     * The model from which notification data are fetched.
     */
    private var mNotificationModel: NotificationModel? = null

    /**
     * The model from which ringtone data are fetched.
     */
    private var mRingtoneModel: RingtoneModel? = null

    /**
     * Initializes the data model with the context and shared preferences to be used.
     */
    fun init(prefs: SharedPreferences) {
        val appContext = DeskClockApplication.getAppContext()

        val themeValue = prefs.getString(PreferencesKeys.KEY_THEME, PreferencesDefaultValues.SYSTEM_THEME)
        when (themeValue) {
            PreferencesDefaultValues.SYSTEM_THEME -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
            PreferencesDefaultValues.LIGHT_THEME -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            PreferencesDefaultValues.DARK_THEME -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        }

        mNotificationModel = NotificationModel()
        mRingtoneModel = RingtoneModel(appContext, prefs)
        mCityModel = CityModel(appContext, prefs)
        mAlarmModel = AlarmModel(prefs, mRingtoneModel!!)
        mSilentSettingsModel = SilentSettingsModel(appContext, mNotificationModel!!)
        mStopwatchModel = StopwatchModel(appContext, prefs, mNotificationModel!!)
        mTimerModel = TimerModel(appContext, prefs, mRingtoneModel!!, mNotificationModel!!)
    }

    /**
     * Convenience for {@code run(runnable, 0)}, i.e. waits indefinitely.
     */
    fun run(runnable: Runnable) {
        try {
            run(runnable, 0)
        } catch (ignored: InterruptedException) {
        }
    }

    /**
     * Updates all timers and the stopwatch after the device has shutdown and restarted.
     */
    fun updateAfterReboot() {
        Utils.enforceMainLooper()
        mTimerModel!!.updateTimersAfterReboot()
        mStopwatchModel!!.setStopwatch(getStopwatch().updateAfterReboot())
    }

    /**
     * Updates all timers and the stopwatch after the device's time has changed.
     */
    fun updateAfterTimeSet() {
        Utils.enforceMainLooper()
        mTimerModel!!.updateTimersAfterTimeSet()
        mStopwatchModel!!.setStopwatch(getStopwatch().updateAfterTimeSet())
    }

    /**
     * Posts a runnable to the main thread and blocks until the runnable executes. Used to access
     * the data model from the main thread.
     *
     * @noinspection SynchronizationOnLocalVariableOrMethodParameter
     */
    @Throws(InterruptedException::class)
    fun run(runnable: Runnable, waitMillis: Long) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            runnable.run()
            return
        }

        val er = ExecutedRunnable(runnable)
        getHandler().post(er)

        // Wait for the data to arrive, if it has not.
        synchronized(er) {
            if (!er.isExecuted()) {
                (er as Object).wait(waitMillis)
            }
        }
    }

    /**
     * @return a handler associated with the main thread
     */
    @Synchronized
    private fun getHandler(): Handler {
        if (mHandler == null) {
            mHandler = Handler(Looper.getMainLooper())
        }
        return mHandler!!
    }

    /**
     * @return {@code true} when the application is open in the foreground; {@code false} otherwise
     */
    fun isApplicationInForeground(): Boolean {
        Utils.enforceMainLooper()
        return mNotificationModel!!.isApplicationInForeground()
    }

    /**
     * @param inForeground {@code true} to indicate the application is open in the foreground
     */
    fun setApplicationInForeground(inForeground: Boolean) {
        Utils.enforceMainLooper()

        if (mNotificationModel!!.isApplicationInForeground() != inForeground) {
            mNotificationModel!!.setApplicationInForeground(inForeground)

            // Refresh all notifications in response to a change in app open state.
            mTimerModel!!.updateNotification()
            mTimerModel!!.updateMissedNotification()
            mTimerModel!!.updateHeadsUpNotification()
            mStopwatchModel!!.updateNotification()
            mSilentSettingsModel!!.updateSilentState()
        }
    }

    /**
     * Called when the notifications may be stale or absent from the notification manager and must
     * be rebuilt. e.g. after upgrading the application
     */
    fun updateAllNotifications() {
        Utils.enforceMainLooper()
        mTimerModel!!.updateNotification()
        mTimerModel!!.updateMissedNotification()
        mTimerModel!!.updateHeadsUpNotification()
        mStopwatchModel!!.updateNotification()
    }

    /**
     * @return a list of all cities in their display order
     */
    fun getAllCities(): List<City> {
        Utils.enforceMainLooper()
        return mCityModel!!.getAllCities()
    }

    /**
     * @return a city representing the user's home timezone
     */
    fun getHomeCity(): City {
        Utils.enforceMainLooper()
        return mCityModel!!.getHomeCity()
    }

    /**
     * @return a list of cities not selected for display
     */
    fun getUnselectedCities(): List<City> {
        Utils.enforceMainLooper()
        return mCityModel!!.getUnselectedCities()
    }

    /**
     * @return a list of cities selected for display
     */
    fun getSelectedCities(): List<City> {
        Utils.enforceMainLooper()
        return mCityModel!!.getSelectedCities()
    }

    /**
     * @param cities the new collection of cities selected for display by the user
     */
    fun setSelectedCities(cities: Collection<City>) {
        Utils.enforceMainLooper()
        mCityModel!!.setSelectedCities(cities)
    }

    /**
     * Updates the order of selected cities and persists it to SharedPreferences.
     *
     * @param newOrder the new list of selected cities, in the desired order
     */
    fun updateSelectedCitiesOrder(newOrder: List<City>) {
        Utils.enforceMainLooper()
        mCityModel!!.updateSelectedCitiesOrder(newOrder)
    }

    /**
     * @return a comparator used to locate index positions
     */
    fun getCityIndexComparator(): Comparator<City> {
        Utils.enforceMainLooper()
        return mCityModel!!.getCityIndexComparator()
    }

    /**
     * Adjust the order in which cities are sorted.
     */
    fun toggleCitySort() {
        Utils.enforceMainLooper()
        mCityModel!!.toggleCitySort()
    }

    /**
     * @param cityListener listener to be notified when the world city list changes
     */
    fun addCityListener(cityListener: CityListener) {
        Utils.enforceMainLooper()
        mCityModel!!.addCityListener(cityListener)
    }

    /**
     * @param cityListener listener that no longer needs to be notified of world city list changes
     */
    fun removeCityListener(cityListener: CityListener) {
        Utils.enforceMainLooper()
        mCityModel!!.removeCityListener(cityListener)
    }

    /**
     * @param timerListener to be notified when timers are added, updated and removed
     */
    fun addTimerListener(timerListener: TimerListener) {
        Utils.enforceMainLooper()
        mTimerModel!!.addTimerListener(timerListener)
    }

    /**
     * @param timerListener to no longer be notified when timers are added, updated and removed
     */
    fun removeTimerListener(timerListener: TimerListener) {
        Utils.enforceMainLooper()
        mTimerModel!!.removeTimerListener(timerListener)
    }

    /**
     * @return a list of timers for display
     */
    fun getTimers(): List<Timer> {
        Utils.enforceMainLooper()
        return mTimerModel!!.getTimers()
    }

    /**
     * @return {@code true} if at least one timer is running, paused, has expired or has been missed.
     * {@code false} otherwise.
     */
    fun hasActiveTimer(): Boolean {
        for (timer in getTimers()) {
            if (!timer.isReset()) {
                return true
            }
        }
        return false
    }

    /**
     * @return {@code true} if at least one timer is running or paused.
     * {@code false} otherwise.
     */
    fun hasRunningTimer(): Boolean {
        for (timer in getTimers()) {
            if (!timer.isReset() && !timer.isMissed() && !timer.isExpired()) {
                return true
            }
        }
        return false
    }

    /**
     * Load timers from SharedPreferences after a restore or reset of settings
     */
    fun loadTimers() {
        mTimerModel!!.loadTimers()
    }

    /**
     * @return a list of expired timers for display
     */
    fun getExpiredTimers(): List<Timer> {
        Utils.enforceMainLooper()
        return mTimerModel!!.getExpiredTimers()
    }

    /**
     * @param timerId identifies the timer to return
     * @return the timer with the given {@code timerId}
     */
    fun getTimer(timerId: Int): Timer? {
        Utils.enforceMainLooper()
        return mTimerModel!!.getTimer(timerId)
    }

    /**
     * @param length            the length of the timer in milliseconds
     * @param label             describes the purpose of the timer
     * @param buttonAddTime     the time indicated in the "Add time" button
     * @param buttonRemoveTime  the time indicated in the "Remove time" button
     * @param ringtone          the timer ringtone
     * @param autoSilence       the auto silence duration
     * @param crescendoDuration the volume crescendo duration
     * @param isVibrate         {@code true} to enable vibration upon expiration, {@code false} otherwise
     * @param vibrationPattern  the vibration pattern
     * @param isFlashOn         {@code true} tu turn on the flash upon expiration, {@code false} otherwise
     * @param turnOffMedia      {@code true} to turn off media upon expiration, {@code false} otherwise.
     * @param deleteAfterUse    {@code true} indicates the timer should be deleted when it is reset
     * @return the newly added timer
     */
    fun addTimer(length: Long, label: String?, buttonAddTime: String, buttonRemoveTime: String,
                 ringtone: Uri?, autoSilence: Int, crescendoDuration: Int, isVibrate: Boolean,
                 vibrationPattern: String, isFlashOn: Boolean, turnOffMedia: Boolean, deleteAfterUse: Boolean): Timer {

        Utils.enforceMainLooper()

        return mTimerModel!!.addTimer(length, label, buttonAddTime, buttonRemoveTime, ringtone, autoSilence, crescendoDuration, isVibrate,
            vibrationPattern, isFlashOn, turnOffMedia, deleteAfterUse
        )
    }

    /**
     * Deletes a given timer.
     *
     * @param timer the timer to be removed
     */
    fun removeTimer(timer: Timer, @StringRes eventLabelId: Int) {
        Utils.enforceMainLooper()
        mTimerModel!!.removeTimer(timer, eventLabelId)
    }

    /**
     * @param timer the timer to be started
     */
    fun startTimer(timer: Timer) {
        Utils.enforceMainLooper()
        val started = timer.start()
        mTimerModel!!.updateTimer(started)
        if (timer.getRemainingTime() <= 0) {
            val context = DeskClockApplication.getAppContext()
            val intent = TimerService.createTimerExpiredIntent(context, started)
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: RuntimeException) {
                LogUtils.e("Failed to start TimerService in startTimer", e)
            }
        }
    }

    /**
     * @param timer the timer to be paused
     */
    fun pauseTimer(timer: Timer) {
        Utils.enforceMainLooper()
        mTimerModel!!.updateTimer(timer.pause())
    }

    /**
     * @param service used to start foreground notifications for expired timers
     * @param timer   the timer to be expired
     */
    fun expireTimer(service: Service?, timer: Timer) {
        Utils.enforceMainLooper()
        mTimerModel!!.expireTimer(service, timer)
    }

    /**
     * Resets a given timer.
     *
     * @param timer        the timer to be reset
     * @param eventLabelId the label of the timer event to send; 0 if no event should be sent
     */
    fun resetTimer(timer: Timer, @StringRes eventLabelId: Int) {
        Utils.enforceMainLooper()
        mTimerModel!!.resetTimer(timer, eventLabelId)
    }

    /**
     * Resets or deletes all expired timers.
     *
     * @param eventLabelId the label of the timer event to send; 0 if no event should be sent
     */
    fun resetOrDeleteExpiredTimers(@StringRes eventLabelId: Int) {
        Utils.enforceMainLooper()
        mTimerModel!!.resetOrDeleteExpiredTimers(eventLabelId)
    }

    /**
     * Resets or deletes all missed timers.
     *
     * @param eventLabelId the label of the timer event to send; 0 if no event should be sent
     */
    fun resetOrDeleteMissedTimers(@StringRes eventLabelId: Int) {
        Utils.enforceMainLooper()
        mTimerModel!!.resetOrDeleteMissedTimers(eventLabelId)
    }

    /**
     * @param timer the timer to which minutes or hours should be added to the remaining time
     */
    fun addCustomTimeToTimer(timer: Timer) {
        Utils.enforceMainLooper()
        mTimerModel!!.updateTimer(timer.addCustomTime())
    }

    /**
     * @param timer the timer from which to remove time
     */
    fun removeCustomTimeFromTimer(timer: Timer) {
        Utils.enforceMainLooper()
        val updatedTimer = timer.removeCustomTime()

        if (updatedTimer.isExpired() && !timer.isExpired()) {
            val context = DeskClockApplication.getAppContext()
            val intent = TimerService.createTimerExpiredIntent(context, updatedTimer)

            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: RuntimeException) {
                LogUtils.e("Failed to start TimerService in removeCustomTimeFromTimer", e)
                mTimerModel!!.updateTimer(updatedTimer)
            }
        } else {
            mTimerModel!!.updateTimer(updatedTimer)
        }
    }

    /**
     * @param timer     the timer to which the new {@code newLength} belongs
     * @param newLength the new duration to store for the {@code timer}
     */
    fun setNewTimerDuration(timer: Timer, newLength: Long) {
        Utils.enforceMainLooper()

        if (timer.getLength() == newLength) {
            return
        }

        mTimerModel!!.updateTimer(timer.setNewDuration(newLength))
    }

    /**
     * Updates all customizable settings of a given timer at once.
     * If no changes are detected, the update is ignored to optimize performance.
     *
     * @param timer             the original timer to update
     * @param label             the new label for the timer
     * @param buttonAddTime     the new custom duration for the "Add time" button
     * @param buttonRemoveTime  the new custom duration for the "Remove time" button
     * @param ringtone          the new timer ringtone
     * @param autoSilence       the new custom auto silence duration
     * @param crescendoDuration the new custom volume crescendo duration
     * @param isVibrate         {@code true} to enable vibration upon expiration, {@code false} otherwise
     * @param vibrationPattern  the vibration pattern
     * @param isFlashOn         {@code true} tu turn on the flash upon expiration, {@code false} otherwise
     * @param turnOffMedia      {@code true} to turn off media upon expiration, {@code false} otherwise.
     * @param deleteAfterUse    {@code true} to automatically delete the timer after use, {@code false} otherwise
     */
    fun updateAllTimerSettings(timer: Timer, label: String?, buttonAddTime: String,
                               buttonRemoveTime: String, ringtone: Uri?, autoSilence: Int, crescendoDuration: Int,
                               isVibrate: Boolean, vibrationPattern: String, isFlashOn: Boolean, turnOffMedia: Boolean,
                               deleteAfterUse: Boolean) {

        Utils.enforceMainLooper()

        val updatedTimer = timer.setLabel(label)
            .setButtonAddTime(buttonAddTime)
            .setButtonRemoveTime(buttonRemoveTime)
            .setRingtone(ringtone)
            .setAutoSilence(autoSilence)
            .setCrescendoDuration(crescendoDuration)
            .setIsVibrate(isVibrate)
            .setVibrationPattern(vibrationPattern)
            .setFlashOn(isFlashOn)
            .setTurnOffMedia(turnOffMedia)
            .setDeleteAfterUse(deleteAfterUse)

        if (updatedTimer === timer) {
            return
        }

        mTimerModel!!.updateTimer(updatedTimer)
    }

    /**
     * Updates the timer notifications to be current.
     */
    fun updateTimerNotification() {
        Utils.enforceMainLooper()
        mTimerModel!!.updateNotification()
    }

    /**
     * @return the uri of the default ringtone to play for all timers when no user selection exists
     */
    fun getDefaultTimerRingtoneUri(): Uri {
        Utils.enforceMainLooper()
        return mTimerModel!!.getDefaultTimerRingtoneUri()
    }

    /**
     * @return the uri of the ringtone to play for all timers
     */
    fun getTimerRingtoneUri(): Uri {
        Utils.enforceMainLooper()
        return mTimerModel!!.getTimerRingtoneUri()
    }

    /**
     * @param uri the uri of the ringtone to play for all timers
     */
    fun setTimerRingtoneUri(uri: Uri) {
        Utils.enforceMainLooper()
        mTimerModel!!.setTimerRingtoneUri(uri)
    }

    /**
     * @return the title of the ringtone that is played for all timers
     */
    fun getTimerRingtoneTitle(): String {
        Utils.enforceMainLooper()
        return mTimerModel!!.getTimerRingtoneTitle()
    }

    /**
     * @return the uri of the default ringtone from the settings to play for all alarms when no user selection exists
     */
    fun getDefaultAlarmRingtoneUriFromSettings(): Uri {
        Utils.enforceMainLooper()
        return mAlarmModel!!.getDefaultAlarmRingtoneUriFromSettings()
    }

    /**
     * @return the uri of the ringtone from the settings to play for all alarms
     */
    fun getAlarmRingtoneUriFromSettings(): Uri {
        Utils.enforceMainLooper()
        return mAlarmModel!!.getAlarmRingtoneUriFromSettings()
    }

    /**
     * @return the title of the ringtone that is played for all alarms
     */
    fun getAlarmRingtoneTitle(): String {
        Utils.enforceMainLooper()
        return mAlarmModel!!.getAlarmRingtoneTitle()
    }

    /**
     * @param uri the uri of the ringtone from the settings to play for all alarms
     */
    fun setAlarmRingtoneUriFromSettings(uri: Uri) {
        Utils.enforceMainLooper()
        mAlarmModel!!.setAlarmRingtoneUriFromSettings(uri)
    }

    /**
     * @param stopwatchListener to be notified when stopwatch changes or laps are added
     */
    fun addStopwatchListener(stopwatchListener: StopwatchListener) {
        Utils.enforceMainLooper()
        mStopwatchModel!!.addStopwatchListener(stopwatchListener)
    }

    /**
     * @param stopwatchListener to no longer be notified when stopwatch changes or laps are added
     */
    fun removeStopwatchListener(stopwatchListener: StopwatchListener) {
        Utils.enforceMainLooper()
        mStopwatchModel!!.removeStopwatchListener(stopwatchListener)
    }

    /**
     * @return the current state of the stopwatch
     */
    fun getStopwatch(): Stopwatch {
        Utils.enforceMainLooper()
        return mStopwatchModel!!.getStopwatch()
    }

    /**
     *
     */
    fun startStopwatch() {
        Utils.enforceMainLooper()
        mStopwatchModel!!.setStopwatch(getStopwatch().start())
    }

    /**
     *
     */
    fun pauseStopwatch() {
        Utils.enforceMainLooper()
        mStopwatchModel!!.setStopwatch(getStopwatch().pause())
    }

    /**
     *
     */
    fun resetStopwatch() {
        Utils.enforceMainLooper()
        mStopwatchModel!!.setStopwatch(getStopwatch().reset())
    }

    /**
     * @return the laps recorded for this stopwatch
     */
    fun getLaps(): List<Lap> {
        Utils.enforceMainLooper()
        return if (mStopwatchModel != null) mStopwatchModel!!.getLaps() else ArrayList()
    }

    /**
     * @return a newly recorded lap completed now; {@code null} if no more laps can be added
     */
    fun addLap(): Lap? {
        Utils.enforceMainLooper()
        return mStopwatchModel!!.addLap()
    }

    /**
     * @return {@code true} iff more laps can be recorded
     */
    fun canAddMoreLaps(): Boolean {
        Utils.enforceMainLooper()
        return mStopwatchModel!!.canAddMoreLaps()
    }

    /**
     * @return the longest lap time of all recorded laps and the current lap
     */
    fun getLongestLapTime(): Long {
        Utils.enforceMainLooper()
        return mStopwatchModel!!.getLongestLapTime()
    }

    /**
     * @param time a point in time after the end of the last lap
     * @return the elapsed time between the given {@code time} and the end of the previous lap
     */
    fun getCurrentLapTime(time: Long): Long {
        Utils.enforceMainLooper()
        return mStopwatchModel!!.getCurrentLapTime(time)
    }

    /**
     * @return the current time in milliseconds
     */
    fun currentTimeMillis(): Long {
        return System.currentTimeMillis()
    }

    /**
     * @return milliseconds since boot, including time spent in sleep
     */
    fun elapsedRealtime(): Long {
        return SystemClock.elapsedRealtime()
    }

    /**
     * @return {@code true} if 24-hour time format is selected; {@code false} otherwise
     */
    fun is24HourFormat(): Boolean {
        return DateFormat.is24HourFormat(DeskClockApplication.getAppContext())
    }

    /**
     * @return a new calendar object initialized to the {@link #currentTimeMillis()}
     */
    fun getCalendar(): Calendar {
        val calendar = Calendar.getInstance()
        calendar.setTimeInMillis(System.currentTimeMillis())
        return calendar
    }

    /**
     * Ringtone titles are cached because loading them is expensive. This method
     * <strong>must</strong> be called on a background thread and is responsible for priming the
     * cache of ringtone titles to avoid later fetching titles on the main thread.
     */
    fun loadRingtoneTitles() {
        Utils.enforceNotMainLooper()
        mRingtoneModel!!.loadRingtoneTitles()
    }

    /**
     * @param uri the uri of a ringtone
     * @return the title of the ringtone with the {@code uri}; {@code null} if it cannot be fetched
     */
    fun getRingtoneTitle(uri: Uri): String {
        Utils.enforceMainLooper()
        return mRingtoneModel!!.getRingtoneTitle(uri)
    }

    /**
     * @param uri   the uri of an audio file to use as a ringtone
     * @param title the title of the audio content at the given {@code uri}
     */
    fun customRingtoneToAdd(uri: Uri, title: String): Uri {
        Utils.enforceMainLooper()
        return mRingtoneModel!!.customRingtoneToAdd(uri, title)
    }

    /**
     * @param uri identifies the ringtone to remove
     */
    fun removeCustomRingtone(uri: Uri) {
        Utils.enforceMainLooper()
        mRingtoneModel!!.removeCustomRingtone(uri)
    }

    /**
     * @return {@code true} if a custom ringtone with a given name and size is already present
     * to avoid adding duplicates. {@code false} otherwise.
     */
    fun isCustomRingtoneAlreadyAdded(name: String, size: Long): Boolean {
        return mRingtoneModel!!.customRingtoneAlreadyAdded(name, size) != null
    }

    /**
     * @return all available custom ringtones
     */
    fun getCustomRingtones(): List<CustomRingtone> {
        Utils.enforceMainLooper()
        return mRingtoneModel!!.getCustomRingtones()
    }


    /**
     * @param silentSettingsListener to be notified when alarm-silencing settings change
     */
    fun addSilentSettingsListener(silentSettingsListener: OnSilentSettingsListener) {
        Utils.enforceMainLooper()
        mSilentSettingsModel!!.addSilentSettingsListener(silentSettingsListener)
    }

    /**
     * @param silentSettingsListener to no longer be notified when alarm-silencing settings change
     */
    fun removeSilentSettingsListener(silentSettingsListener: OnSilentSettingsListener) {
        Utils.enforceMainLooper()
        mSilentSettingsModel!!.removeSilentSettingsListener(silentSettingsListener)
    }

    /**
     * Used to execute a delegate runnable and track its completion.
     */
    // Java allowed the enclosing class to touch private members of this nested class; Kotlin
    // does not, so the constructor and isExecuted() are left with default (class-private) access.
    private class ExecutedRunnable(val mDelegate: Runnable) : Runnable {

        private var mExecuted = false

        override fun run() {
            mDelegate.run()

            synchronized(this) {
                mExecuted = true
                (this as Object).notifyAll()
            }
        }

        fun isExecuted(): Boolean {
            return mExecuted
        }
    }

    /**
     * Indicates the display style of clocks.
     */
    enum class ClockStyle { ANALOG, ANALOG_MATERIAL, DIGITAL }

    /**
     * Indicates the preferred sort order of cities.
     */
    enum class CitySort { NAME, UTC_OFFSET }

    /**
     * Indicates the preferred behavior of power button when firing alarms.
     */
    enum class PowerButtonBehavior { NOTHING, SNOOZE, DISMISS, MUTE }

    /**
     * Indicates the preferred behavior of volume button when firing alarms.
     */
    enum class VolumeButtonBehavior { CHANGE_VOLUME, SNOOZE, DISMISS, MUTE, NOTHING }

    /**
     * Indicates the preferred behavior of external device buttons when firing alarms.
     */
    enum class HeadphonesButtonBehavior { NOTHING, SNOOZE, DISMISS, MUTE }

    /**
     * Indicates the reason alarms may not fire or may fire silently.
     */
    enum class SilentSetting(private val mLabelResId: Int, private val mActionResId: Int) {
        DO_NOT_DISTURB(R.string.alarms_blocked_by_dnd, 0),
        SILENT_RINGTONE(R.string.silent_default_alarm_ringtone, R.string.change_setting_action);

        @StringRes
        fun getLabelResId(): Int {
            return mLabelResId
        }

        @StringRes
        fun getActionResId(): Int {
            return mActionResId
        }

        fun isActionEnabled(): Boolean {
            return mActionResId != 0
        }

        fun executeAction(context: Context): Boolean {
            if (this == SILENT_RINGTONE) {
                try {
                    context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    return true
                } catch (ex: ActivityNotFoundException) {
                    return false
                }
            }

            return true
        }
    }

    companion object {

        /**
         * The single instance of this data model that exists for the life of the application.
         */
        private val sDataModel = DataModel()

        @JvmStatic
        fun getDataModel(): DataModel {
            return sDataModel
        }
    }
}
