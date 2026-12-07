/*
 * Copyright (C) 2015 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.data

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.service.quicksettings.TileService
import android.text.format.DateUtils.MINUTE_IN_MILLIS
import android.util.ArraySet

import androidx.annotation.StringRes
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

import com.anshlabs.clock.R
import com.anshlabs.clock.base.AlarmAlertWakeLock
import com.anshlabs.clock.data.Timer.State
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.events.Events
import com.anshlabs.clock.ringtone.RingtonePlayer
import com.anshlabs.clock.settings.PreferencesDefaultValues
import com.anshlabs.clock.settings.PreferencesKeys
import com.anshlabs.clock.tiles.TimerTileService
import com.anshlabs.clock.timer.TimerAlertReceiver
import com.anshlabs.clock.timer.TimerKlaxon
import com.anshlabs.clock.timer.TimerService
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.RingtoneUtils
import com.anshlabs.clock.utils.SdkUtils

import java.util.ArrayList
import java.util.Collections

/**
 * All {@link Timer} data is accessed via this model.
 */
class TimerModel internal constructor(context: Context, prefs: SharedPreferences, ringtoneModel: RingtoneModel,
                                      notificationModel: NotificationModel) {

    private val mContext: Context = context.applicationContext

    private val mPrefs: SharedPreferences = prefs
    private var mCpuWakeLock: PowerManager.WakeLock? = null
    private val mMainHandler: Handler = Handler(Looper.getMainLooper())
    private var mAutoSilenceRunnable: Runnable? = null

    @SuppressWarnings("FieldCanBeLocal")
    private val mPrefListener: SharedPreferences.OnSharedPreferenceChangeListener =
        SharedPreferences.OnSharedPreferenceChangeListener { sharedPreferences, key ->
            if (PreferencesKeys.KEY_ADVANCED_AUDIO_PLAYBACK == key || PreferencesKeys.KEY_AUTO_ROUTING_TO_EXTERNAL_AUDIO_DEVICE == key) {
                val enabled = SettingsDAO.isAutoRoutingToExternalAudioDevice(sharedPreferences)
                TimerKlaxon.setAutoRoutingEnabled(enabled)
            }
        }

    /**
     * The alarm manager system service that calls back when timers expire.
     */
    private val mAlarmManager: AlarmManager = mContext.getSystemService(AlarmManager::class.java)

    /**
     * The model from which notification data are fetched.
     */
    private val mNotificationModel: NotificationModel = notificationModel

    /**
     * The model from which ringtone data are fetched.
     */
    private val mRingtoneModel: RingtoneModel = ringtoneModel

    /**
     * Used to create and destroy system notifications related to timers.
     */
    private val mNotificationManager: NotificationManagerCompat = NotificationManagerCompat.from(context)

    /**
     * Update timer notification when locale changes.
     */
    @SuppressWarnings("FieldCanBeLocal")
    private val mLocaleChangedReceiver: BroadcastReceiver = LocaleChangedReceiver()

    /**
     * The listeners to notify when a timer is added, updated or removed.
     */
    private val mTimerListeners: MutableList<TimerListener> = ArrayList()

    /**
     * Delegate that builds platform-specific timer notifications.
     */
    private val mNotificationBuilder: TimerNotificationBuilder = TimerNotificationBuilder()

    /**
     * The ids of expired timers for which the ringer is ringing. Not all expired timers have their
     * ids in this collection. If a timer was already expired when the app was started its id will
     * be absent from this collection.
     */
    @SuppressLint("NewApi")
    private val mRingingIds: MutableSet<Int> = ArraySet()

    /**
     * The uri of the default ringtone to use for timers until the user explicitly chooses one.
     */
    private var mDefaultTimerRingtoneUri: Uri? = null

    /**
     * The uri of the ringtone to play for timers.
     */
    private var mTimerRingtoneUri: Uri? = null

    /**
     * The title of the ringtone to play for timers.
     */
    private var mTimerRingtoneTitle: String? = null

    /**
     * A mutable copy of the timers.
     */
    private var mTimers: MutableList<Timer>? = null

    /**
     * A mutable copy of the expired timers.
     */
    private var mExpiredTimers: MutableList<Timer>? = null

    /**
     * A mutable copy of the missed timers.
     */
    private var mMissedTimers: MutableList<Timer>? = null

    /**
     * The service that keeps this application in the foreground while a heads-up timer
     * notification is displayed. Marking the service as foreground prevents the operating system
     * from killing this application while expired timers are actively firing.
     */
    private var mService: Service? = null

    init {
        prefs.registerOnSharedPreferenceChangeListener(mPrefListener)

        // Update timer notification when locale changes.
        val localeBroadcastFilter = IntentFilter()
        localeBroadcastFilter.addAction(Intent.ACTION_LOCALE_CHANGED)

        if (SdkUtils.isAtLeastAndroid13()) {
            localeBroadcastFilter.addAction(Intent.ACTION_APPLICATION_LOCALE_CHANGED)
        }

        if (SdkUtils.isAtLeastAndroid13()) {
            mContext.registerReceiver(mLocaleChangedReceiver, localeBroadcastFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            mContext.registerReceiver(mLocaleChangedReceiver, localeBroadcastFilter)
        }
    }

    /**
     * @param timerListener to be notified when timers are added, updated and removed
     */
    internal fun addTimerListener(timerListener: TimerListener) {
        mTimerListeners.add(timerListener)
    }

    /**
     * @param timerListener to no longer be notified when timers are added, updated and removed
     */
    internal fun removeTimerListener(timerListener: TimerListener) {
        mTimerListeners.remove(timerListener)
    }

    /**
     * @return all defined timers in their creation order
     */
    internal fun getTimers(): List<Timer> {
        return getMutableTimers()
    }

    /**
     * @return all expired timers in their expiration order
     */
    internal fun getExpiredTimers(): List<Timer> {
        return getMutableExpiredTimers()
    }

    /**
     * @return all missed timers in their expiration order
     */
    private fun getMissedTimers(): List<Timer> {
        return getMutableMissedTimers()
    }

    /**
     * @param timerId identifies the timer to return
     * @return the timer with the given {@code timerId}
     */
    internal fun getTimer(timerId: Int): Timer? {
        for (timer in getMutableTimers()) {
            if (timer.getId() == timerId) {
                return timer
            }
        }

        return null
    }

    /**
     * @param length            the length of the timer in milliseconds
     * @param label             describes the purpose of the timer
     * @param buttonAddTime     the time indicated in the timer "Add time" button
     * @param buttonRemoveTime  the time indicated in the timer "Remove time" button
     * @param ringtone          the timer ringtone
     * @param autoSilence       the auto silence duration
     * @param crescendoDuration the volume crescendo duration
     * @param isVibrate         {@code true} indicates the timer should vibrate when it is expired
     * @param vibrationPattern  the vibration pattern
     * @param isFlashOn         {@code true} indicates the flash should turn on when the timer is expired
     * @param turnOffMedia      {@code true} indicates the media should turn off when the timer is expired
     * @param deleteAfterUse    {@code true} indicates the timer should be deleted when it is reset
     * @return the newly added timer
     */
    internal fun addTimer(length: Long, label: String?, buttonAddTime: String, buttonRemoveTime: String,
                          ringtone: Uri?, autoSilence: Int, crescendoDuration: Int, isVibrate: Boolean, vibrationPattern: String,
                          isFlashOn: Boolean, turnOffMedia: Boolean, deleteAfterUse: Boolean): Timer {

        // Create the timer instance.
        var timer = Timer(-1, State.RESET, length, length, Timer.UNUSED, Timer.UNUSED, length, label, buttonAddTime, buttonRemoveTime,
            ringtone, autoSilence, crescendoDuration, isVibrate, vibrationPattern, isFlashOn, turnOffMedia, deleteAfterUse)

        // Add the timer to permanent storage.
        timer = TimerDAO.addTimer(mPrefs, timer)

        // Add the timer to the cache.
        getMutableTimers().add(0, timer)

        // Update the timer notification (Heads-Up notification is unaffected by this change).
        updateNotification()

        // Update the timer tile.
        updateQuickSettingsTile()

        // Notify listeners of the change.
        for (timerListener in mTimerListeners) {
            timerListener.timerAdded(timer)
        }

        return timer
    }

    /**
     * @param service used to start foreground notifications related to expired timers
     * @param timer   the timer to be expired
     */
    internal fun expireTimer(service: Service?, timer: Timer) {
        if (mService == null) {
            // If this is the first expired timer, retain the service that will be used to start
            // the heads-up notification in the foreground.
            mService = service
        } else if (mService !== service) {
            // If this is not the first expired timer, the service should match the one given when
            // the first timer expired.
            LogUtils.wtf("Expected TimerServices to be identical")
        }

        updateTimer(timer.expire())
    }

    /**
     * Updates a given timer.
     *
     * @param timer an updated timer to store
     */
    internal fun updateTimer(timer: Timer) {
        val before = doUpdateTimer(timer)

        updateNotificationProgressBar(timer)

        // Update the notification after updating the timer data.
        updateNotification()

        // If the timer started or stopped being expired, update the heads-up notification.
        if (before.getState() != timer.getState()) {
            if (before.isExpired() || timer.isExpired()) {
                updateHeadsUpNotification()
            }
        }

        // Update the timer tile.
        updateQuickSettingsTile()
    }

    /**
     * Deletes a given timer.
     *
     * @param timer        the timer to be deleted
     * @param eventLabelId the label of the timer event to send; 0 if no event should be sent
     */
    internal fun removeTimer(timer: Timer, @StringRes eventLabelId: Int) {
        doRemoveTimer(timer, eventLabelId)

        // Update the timer notifications after removing the timer data.
        if (timer.isMissed()) {
            updateMissedNotification()
        } else if (timer.isExpired()) {
            updateHeadsUpNotification()
        } else {
            updateNotification()
        }

        cancelNotificationProgressBar(timer)

        // Update the timer tile after removing the timer data.
        updateQuickSettingsTile()
    }

    /**
     * Resets a given timer.
     *
     * @param timer        the timer to be reset
     * @param eventLabelId the label of the timer event to send; 0 if no event should be sent
     */
    fun resetTimer(timer: Timer, @StringRes eventLabelId: Int) {
        doResetTimer(timer, eventLabelId)

        // Update the notification after updating the timer data.
        if (timer.isMissed()) {
            updateMissedNotification()
        } else if (timer.isExpired()) {
            updateHeadsUpNotification()
        } else {
            updateNotification()
        }

        cancelNotificationProgressBar(timer)

        // Update the timer tile after updating the timer data.
        updateQuickSettingsTile()
    }

    /**
     * Update timers after system reboot.
     */
    internal fun updateTimersAfterReboot() {
        val timers: MutableList<Timer> = ArrayList(getTimers())
        for (timer in timers) {
            doUpdateAfterRebootTimer(timer)

            updateNotificationProgressBar(timer)
        }

        // Update the notifications once after all timers are updated.
        updateNotification()
        updateMissedNotification()
        updateHeadsUpNotification()

        // Update the timer tile once after all timers are updated.
        updateQuickSettingsTile()
    }

    /**
     * Update timers after time set.
     */
    internal fun updateTimersAfterTimeSet() {
        val timers: MutableList<Timer> = ArrayList(getTimers())
        for (timer in timers) {
            doUpdateAfterTimeSetTimer(timer)

            updateNotificationProgressBar(timer)
        }

        // Update the notifications once after all timers are updated.
        updateNotification()
        updateMissedNotification()
        updateHeadsUpNotification()

        // Update the timer tile once after all timers are updated.
        updateQuickSettingsTile()
    }

    /**
     * Resets or deletes all expired timers.
     *
     * @param eventLabelId the label of the timer event to send; 0 if no event should be sent
     */
    internal fun resetOrDeleteExpiredTimers(@StringRes eventLabelId: Int) {
        val timers: MutableList<Timer> = ArrayList(getTimers())
        var hasChanged = false

        for (timer in timers) {
            if (timer.isExpired()) {
                if (timer.getDeleteAfterUse()) {
                    doRemoveTimer(timer, eventLabelId)
                } else {
                    doResetTimer(timer, eventLabelId)
                }

                hasChanged = true
            }
        }

        if (hasChanged) {
            // Update the notifications once after all timers are updated.
            updateHeadsUpNotification()

            // Update the timer tile once after all timers are updated.
            updateQuickSettingsTile()
        }
    }

    /**
     * Resets or deletes all missed timers.
     *
     * @param eventLabelId the label of the timer event to send; 0 if no event should be sent
     */
    internal fun resetOrDeleteMissedTimers(@StringRes eventLabelId: Int) {
        val timers: MutableList<Timer> = ArrayList(getTimers())
        for (timer in timers) {
            if (timer.isMissed()) {
                if (timer.getDeleteAfterUse()) {
                    doRemoveTimer(timer, eventLabelId)
                } else {
                    doResetTimer(timer, eventLabelId)
                }
            }
        }

        // Update the notifications once after all timers are updated.
        updateMissedNotification()

        // Update the timer tile once after all timers are updated.
        updateQuickSettingsTile()
    }

    /**
     * @return the uri of the default ringtone to play for all timers when no user selection exists
     */
    internal fun getDefaultTimerRingtoneUri(): Uri {
        if (mDefaultTimerRingtoneUri == null) {
            mDefaultTimerRingtoneUri = RingtoneUtils.getResourceUri(mContext, R.raw.timer_expire)
        }

        return mDefaultTimerRingtoneUri!!
    }

    /**
     * @return the uri of the ringtone to play for all timers
     */
    internal fun getTimerRingtoneUri(): Uri {
        if (mTimerRingtoneUri == null) {
            mTimerRingtoneUri = SettingsDAO.getTimerRingtoneUri(mPrefs, getDefaultTimerRingtoneUri())
        }

        return mTimerRingtoneUri!!
    }

    /**
     * @param uri the uri of the ringtone to play for all timers
     */
    internal fun setTimerRingtoneUri(uri: Uri) {
        SettingsDAO.setTimerRingtoneUri(mPrefs, uri)

        mTimerRingtoneUri = null
        mTimerRingtoneTitle = null
    }

    /**
     * @return the title of the ringtone that is played for all timers
     */
    internal fun getTimerRingtoneTitle(): String {
        if (mTimerRingtoneTitle == null) {
            if (RingtoneUtils.RINGTONE_SILENT == getTimerRingtoneUri()) {
                // Special case: no ringtone has a title of "Silent".
                mTimerRingtoneTitle = mContext.getString(R.string.silent_ringtone_title)
            } else {
                val defaultUri = getDefaultTimerRingtoneUri()
                val uri = getTimerRingtoneUri()

                if (defaultUri == uri) {
                    // Special case: default ringtone has a title of "Timer Expired".
                    mTimerRingtoneTitle = mContext.getString(R.string.default_timer_ringtone_title)
                } else {
                    mTimerRingtoneTitle = mRingtoneModel.getRingtoneTitle(uri)
                }
            }
        }

        return mTimerRingtoneTitle!!
    }

    /**
     * @return the duration for which a timer can ring before expiring and being reset
     */
    internal fun getTimerAutoSilenceDuration(timer: Timer): Long {
        return timer.getAutoSilence().toLong()
    }

    private fun getMutableTimers(): MutableList<Timer> {
        if (mTimers == null) {
            mTimers = TimerDAO.getTimers(mPrefs, getDefaultTimerRingtoneUri())
        }

        return mTimers!!
    }

    /**
     * Load timers from SharedPreferences after a restore or reset of settings
     */
    fun loadTimers() {
        mTimers = TimerDAO.getTimers(mPrefs, getDefaultTimerRingtoneUri())
    }

    private fun getMutableExpiredTimers(): MutableList<Timer> {
        if (mExpiredTimers == null) {
            mExpiredTimers = ArrayList()

            for (timer in getMutableTimers()) {
                if (timer.isExpired()) {
                    mExpiredTimers!!.add(timer)
                }
            }

            Collections.sort(mExpiredTimers, Timer.createTimerStateComparator(SettingsDAO.getTimerSortingPreference(mPrefs)))
        }

        return mExpiredTimers!!
    }

    private fun getMutableMissedTimers(): MutableList<Timer> {
        if (mMissedTimers == null) {
            mMissedTimers = ArrayList()

            for (timer in getMutableTimers()) {
                if (timer.isMissed()) {
                    mMissedTimers!!.add(timer)
                }
            }

            Collections.sort(mMissedTimers, Timer.createTimerStateComparator(SettingsDAO.getTimerSortingPreference(mPrefs)))
        }

        return mMissedTimers!!
    }

    /**
     * This method updates timer data without updating notifications. This is useful in bulk-update
     * scenarios so the notifications are only rebuilt once.
     *
     * @param timer an updated timer to store
     * @return the state of the timer prior to the update
     */
    private fun doUpdateTimer(timer: Timer): Timer {
        // Retrieve the cached form of the timer.
        val timers = getMutableTimers()

        var index = -1
        for (i in timers.indices) {
            if (timers[i].getId() == timer.getId()) {
                index = i
                break
            }
        }

        if (index == -1) {
            return timer
        }

        val before = timers[index]

        // If no change occurred, ignore this update.
        if (timer == before) {
            return timer
        }

        // Update the timer in permanent storage.
        TimerDAO.updateTimer(mPrefs, timer)

        // Update the timer in the cache.
        val oldTimer = timers.set(index, timer)

        // Clear the cache of expired timers if the timer changed to/from expired.
        if (before.isExpired() || timer.isExpired()) {
            mExpiredTimers = null
        }
        // Clear the cache of missed timers if the timer changed to/from missed.
        if (before.isMissed() || timer.isMissed()) {
            mMissedTimers = null
        }

        // Update the timer expiration callback.
        updateAlarmManager()

        // Update the timer ringer.
        updateRinger(before, timer)

        // Notify listeners of the change.
        for (timerListener in mTimerListeners) {
            timerListener.timerUpdated(before, timer)
        }

        return oldTimer
    }

    /**
     * Removes timer data without updating notifications. This is useful in bulk-remove
     * scenarios so the notifications are only rebuilt once.
     *
     * @param timer an existing timer to be removed
     */
    private fun doRemoveTimer(timer: Timer, @StringRes eventLabelId: Int) {
        var timer = timer

        if (eventLabelId != 0) {
            Events.sendTimerEvent(R.string.action_delete, eventLabelId)
        }

        // Cancel the specific notification before clearing the timer from memory.
        val notificationId = mNotificationModel.getUnexpiredTimerNotificationId(timer.getId())
        mNotificationManager.cancel(notificationId)

        // Remove the timer from permanent storage.
        TimerDAO.removeTimer(mPrefs, timer)

        // Remove the timer from the cache.
        val timers = getMutableTimers()

        var index = -1
        for (i in timers.indices) {
            if (timers[i].getId() == timer.getId()) {
                index = i
                break
            }
        }

        // If the timer cannot be located there is nothing to remove.
        if (index == -1) {
            return
        }

        timer = timers.removeAt(index)

        // Clear the cache of expired timers if a new expired timer was added.
        if (timer.isExpired()) {
            mExpiredTimers = null
        }

        // Clear the cache of missed timers if a new missed timer was added.
        if (timer.isMissed()) {
            mMissedTimers = null
        }

        // Update the timer expiration callback.
        updateAlarmManager()

        // Update the timer ringer.
        updateRinger(timer, null)

        // Notify listeners of the change.
        for (timerListener in mTimerListeners) {
            timerListener.timerRemoved(timer)
        }
    }

    /**
     * Resets timer data without updating notifications.
     *
     * @param timer an existing timer to be reset
     */
    private fun doResetTimer(timer: Timer, @StringRes eventLabelId: Int) {
        if (!timer.isReset()) {
            val reset = timer.reset()
            doUpdateTimer(reset)
            if (eventLabelId != 0) {
                Events.sendTimerEvent(R.string.action_reset, eventLabelId)
            }
        }
    }

    /**
     * This method updates/removes timer data after a reboot without updating notifications.
     *
     * @param timer the timer to be updated
     */
    private fun doUpdateAfterRebootTimer(timer: Timer) {
        var updated = timer.updateAfterReboot()
        if (updated.getRemainingTime() < MISSED_THRESHOLD && updated.isRunning()) {
            updated = updated.miss()
        }
        doUpdateTimer(updated)
    }

    private fun doUpdateAfterTimeSetTimer(timer: Timer) {
        val updated = timer.updateAfterTimeSet()
        doUpdateTimer(updated)
    }

    /**
     * Updates the callback given to this application from the {@link AlarmManager} that signals the
     * expiration of the next timer. If no timers are currently set to expire (i.e. no running
     * timers exist) then this method clears the expiration callback from AlarmManager.
     */
    private fun updateAlarmManager() {
        // Locate the next firing timer if one exists.
        var nextExpiringTimer: Timer? = null
        for (timer in getMutableTimers()) {
            if (timer.isRunning()) {
                if (nextExpiringTimer == null) {
                    nextExpiringTimer = timer
                } else if (timer.getExpirationTime() < nextExpiringTimer.getExpirationTime()) {
                    nextExpiringTimer = timer
                }
            }
        }

        // Build the intent that signals the timer expiration.
        val intent = TimerService.createTimerExpiredIntent(mContext, nextExpiringTimer)

        if (nextExpiringTimer == null) {
            // Cancel the existing timer expiration callback.
            intent.setClass(mContext, TimerAlertReceiver::class.java)
            val pi = PendingIntent.getBroadcast(mContext, 0, intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)

            if (pi != null) {
                mAlarmManager.cancel(pi)
                pi.cancel()
            }
            return
        }

        val remainingTime = nextExpiringTimer.getRemainingTime()

        if (remainingTime <= 0) {
            try {
                ContextCompat.startForegroundService(mContext, intent)
                return
            } catch (e: Exception) {
                // Fallback: let AlarmManager -> TimerAlertReceiver handle it
                LogUtils.e("Failed to start TimerService directly, falling back to AlarmManager", e)
            }
        }

        // Update the existing timer expiration callback.
        intent.setClass(mContext, TimerAlertReceiver::class.java)
        val pi = PendingIntent.getBroadcast(mContext, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        if (remainingTime > 0 && remainingTime <= WAKELOCK_THRESHOLD_MS) {
            val wl: PowerManager.WakeLock = AlarmAlertWakeLock.createPartialWakeLock(mContext)
            wl.acquire(remainingTime + 1500L)
            AppExecutors.getMainThread().postDelayed(Runnable { updateAlarmManager() }, remainingTime)
        }

        schedulePendingIntent(mAlarmManager, nextExpiringTimer.getExpirationTime(), pi)
    }

    /**
     * Starts and stops the ringer for timers if the change to the timer demands it.
     *
     * @param before the state of the timer before the change; {@code null} indicates added
     * @param after  the state of the timer after the change; {@code null} indicates delete
     */
    private fun updateRinger(before: Timer?, after: Timer?) {
        // Retrieve the states before and after the change.
        val beforeState: State? = before?.getState()
        val afterState: State? = after?.getState()

        // If the timer state did not change, the ringer state is unchanged.
        if (beforeState == afterState) {
            return
        }

        // If the timer is the first to expire, start ringing.
        if (afterState == State.EXPIRED && after != null && mRingingIds.add(after.getId())) {
            if (mRingingIds.size == 1) {
                acquireTimerWakeLock()
            }

            val playerConfig = RingtonePlayer.Config(
                SettingsDAO.isAutoRoutingToExternalAudioDevice(mPrefs),
                SettingsDAO.shouldUseCustomMediaVolume(mPrefs),
                SettingsDAO.getExternalAudioDeviceVolumeValue(mPrefs)
            )

            val klaxonConfig = TimerKlaxon.Config(
                SettingsDAO.isAdvancedAudioPlaybackEnabled(mPrefs),
                playerConfig
            )

            TimerKlaxon.start(after, klaxonConfig)

            stopRingtoneAfterDelay(after)
        }

        // If the expired timer was the last to reset, stop ringing.
        if (beforeState == State.EXPIRED && before != null && mRingingIds.remove(before.getId()) && mRingingIds.isEmpty()) {
            TimerKlaxon.stop()
            TimerKlaxon.releaseResources()
            releaseTimerWakeLock()

            if (mAutoSilenceRunnable != null) {
                mMainHandler.removeCallbacks(mAutoSilenceRunnable!!)
                mAutoSilenceRunnable = null
            }
        }
    }

    /**
     * Stop timer ringing after a duration selected in Timers settings.
     */
    private fun stopRingtoneAfterDelay(timer: Timer) {
        val duration: Long

        // Timer silence has been set to "Never"
        if (getTimerAutoSilenceDuration(timer) == PreferencesDefaultValues.TIMEOUT_NEVER.toLong()) {
            return
        }

        // Timer silence has been set to "At the end of the ringtone"
        if (getTimerAutoSilenceDuration(timer) == PreferencesDefaultValues.TIMEOUT_END_OF_RINGTONE.toLong()) {
            duration = RingtoneUtils.getRingtoneDuration(mContext, mTimerRingtoneUri!!).toLong()
        } else {
            duration = getTimerAutoSilenceDuration(timer) * 1000L
        }

        if (mAutoSilenceRunnable != null) {
            mMainHandler.removeCallbacks(mAutoSilenceRunnable!!)
        }

        mAutoSilenceRunnable = Runnable {
            TimerKlaxon.stop()
            TimerKlaxon.releaseResources()
            markExpiredTimersAsMissed()
            releaseTimerWakeLock()
        }

        mMainHandler.postDelayed(mAutoSilenceRunnable!!, duration)
    }

    internal fun markExpiredTimersAsMissed() {
        val timers: MutableList<Timer> = ArrayList(getTimers())
        for (timer in timers) {
            if (timer.isExpired()) {
                doUpdateTimer(timer.miss())
            }
        }

        updateMissedNotification()

        updateHeadsUpNotification()

        updateQuickSettingsTile()
    }

    @SuppressLint("WakelockTimeout")
    private fun acquireTimerWakeLock() {
        if (mCpuWakeLock == null) {
            mCpuWakeLock = AlarmAlertWakeLock.createPartialWakeLock(mContext)
            mCpuWakeLock!!.setReferenceCounted(false)
        }

        if (!mCpuWakeLock!!.isHeld) {
            mCpuWakeLock!!.acquire()
        }
    }

    private fun releaseTimerWakeLock() {
        if (mCpuWakeLock != null && mCpuWakeLock!!.isHeld) {
            mCpuWakeLock!!.release()
        }
    }

    /**
     * Updates the notification controlling unexpired timers. This notification is only displayed
     * when the application is not open.
     */
    internal fun updateNotification() {
        if (ContextCompat.checkSelfPermission(mContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            // Always false, because notification activation is always checked when the application is started.
            return
        }

        val inForeground = mNotificationModel.isApplicationInForeground()

        val primaryTimer = getPrimaryTimer(inForeground)

        for (timer in getMutableTimers()) {
            val notificationId = mNotificationModel.getUnexpiredTimerNotificationId(timer.getId())

            // Notifications should be displayed if the app is not open and the timer is unexpired.
            if (!inForeground && (timer.isRunning() || timer.isPaused())) {
                val languageCode = SettingsDAO.getLanguageCode(mPrefs)
                val notification: Notification

                if (SdkUtils.isAtLeastAndroid16() && SettingsDAO.areTimerLiveUpdateNotificationsEnabled(mPrefs)) {
                    val isPrimary = primaryTimer != null && timer.getId() == primaryTimer.getId()

                    notification = mNotificationBuilder.buildLiveUpdateNotification(
                        mContext, mNotificationModel, timer, languageCode, isPrimary)
                } else {
                    notification = mNotificationBuilder.build(mContext, mNotificationModel, timer, languageCode)
                }

                mNotificationManager.notify(notificationId, notification)
            } else {
                mNotificationManager.cancel(notificationId)
            }
        }

        // Display or delete the summary notification
        updateSummaryNotification()
    }

    /**
     * Retrieves the most relevant active timer to display when the application is in the background.
     *
     * <p>Priority is given to running timers over paused ones. If multiple timers share
     * the same state, the one with the shortest remaining time is selected.</p>
     *
     * @param inForeground {@code true} if the application is currently in the foreground
     * @return the primary {@link Timer}, or {@code null} if the app is in the foreground or if no active timers exist
     */
    fun getPrimaryTimer(inForeground: Boolean): Timer? {
        var primaryTimer: Timer? = null

        if (!inForeground) {
            for (timer in getMutableTimers()) {
                if (timer.isRunning() || timer.isPaused()) {
                    if (primaryTimer == null) {
                        primaryTimer = timer
                    } else if (timer.isRunning() && primaryTimer.isPaused()) {
                        // A running timer always takes priority over a paused timer.
                        primaryTimer = timer
                    } else if (timer.isRunning() == primaryTimer.isRunning()
                        && timer.getRemainingTime() < primaryTimer.getRemainingTime()) {
                        // For the same status, select the timer with the shortest remaining time.
                        primaryTimer = timer
                    }
                }
            }
        }

        return primaryTimer
    }

    /**
     * Updates the notification controlling missed timers. This notification is only displayed when
     * the application is not open.
     */
    internal fun updateMissedNotification() {
        if (ContextCompat.checkSelfPermission(mContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            // Always false, because notification activation is always checked when the application is started.
            return
        }

        val inForeground = mNotificationModel.isApplicationInForeground()

        for (timer in getMutableTimers()) {
            val notificationId = mNotificationModel.getMissedTimerNotificationId(timer.getId())

            // Notifications should be displayed if the app is not open and the timer is missed.
            if (!inForeground && timer.isMissed()) {
                val notification = mNotificationBuilder.buildMissed(
                    mContext, mNotificationModel, timer, SettingsDAO.getLanguageCode(mPrefs), SettingsDAO.isSingleTimerModeEnabled(mPrefs))
                mNotificationManager.notify(notificationId, notification)
            } else {
                mNotificationManager.cancel(notificationId)
            }
        }

        updateSummaryNotification()
    }

    private fun updateSummaryNotification() {
        var hasActiveTimers = false
        for (timer in getMutableTimers()) {
            if (timer.isRunning() || timer.isPaused()) {
                hasActiveTimers = true
                break
            }
        }

        val hasMissedTimers = !getMissedTimers().isEmpty()

        if ((hasActiveTimers || hasMissedTimers) && !mNotificationModel.isApplicationInForeground()) {
            val summary = mNotificationBuilder.buildSummaryNotification(mContext, mNotificationModel)
            mNotificationManager.notify(mNotificationModel.getSummaryNotificationId(), summary)
        } else {
            mNotificationManager.cancel(mNotificationModel.getSummaryNotificationId())
        }
    }

    /**
     * Updates the heads-up notification controlling expired timers. This heads-up notification is
     * displayed whether the application is open or not.
     */
    internal fun updateHeadsUpNotification() {
        // Nothing can be done with the heads-up notification without a valid service reference.
        if (mService == null) {
            return
        }

        val expired = getExpiredTimers()

        // If no expired timers exist, stop the service (which cancels the foreground notification).
        if (expired.isEmpty()) {
            mService!!.stopSelf()
            mService = null
            return
        }

        // Otherwise build and post a foreground notification reflecting the latest expired timers.
        val inForeground = mNotificationModel.isApplicationInForeground()

        val notification = mNotificationBuilder.buildHeadsUp(
            mContext,
            expired,
            SettingsDAO.getLanguageCode(mPrefs),
            mNotificationModel,
            SettingsDAO.isSingleTimerModeEnabled(mPrefs),
            inForeground
        )
        val notificationId = mNotificationModel.getExpiredTimerNotificationId()
        var foregroundServiceType = 0

        if (SdkUtils.isAtLeastAndroid14()) {
            foregroundServiceType = ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED
        }

        ServiceCompat.startForeground(mService!!, notificationId, notification, foregroundServiceType)
    }

    /**
     * Schedules background alarms to update the notification progress bar at specific
     * milestones (25%, 50%, and 75% of the total duration).
     *
     * <p>This feature is only applicable for devices running Android 16 and above.
     * Any existing progress bar updates for this timer are canceled before scheduling new ones.</p>
     *
     * @param timer the timer for which to schedule progress bar updates
     */
    private fun updateNotificationProgressBar(timer: Timer) {
        if (!SdkUtils.isAtLeastAndroid16() || !SettingsDAO.areTimerLiveUpdateNotificationsEnabled(mPrefs)) {
            return
        }

        cancelNotificationProgressBar(timer)

        if (!timer.isRunning()) {
            return
        }

        val totalLength = timer.getTotalLength()
        if (totalLength <= 0) {
            return
        }

        val currentElapsedTime = totalLength - timer.getRemainingTime()
        val milestones = doubleArrayOf(0.25, 0.50, 0.75)

        for (i in milestones.indices) {
            val targetElapsedTime = (totalLength * milestones[i]).toLong()

            if (targetElapsedTime > currentElapsedTime) {
                val timeUntilTrigger = targetElapsedTime - currentElapsedTime
                val triggerTime = SystemClock.elapsedRealtime() + timeUntilTrigger

                val intent = TimerService.createUpdateNotificationIntent(mContext)
                intent.setClass(mContext, TimerAlertReceiver::class.java)

                val requestCode = (timer.getId() * 10) + i
                val pi = PendingIntent.getBroadcast(mContext, requestCode, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

                schedulePendingIntent(mAlarmManager, triggerTime, pi)
            }
        }
    }

    /**
     * Cancels any previously scheduled background alarms responsible for updating the notification progress bar
     * of the specified timer.
     *
     * <p>This method has no effect on devices running below Android 16.</p>
     *
     * @param timer the timer whose progress bar updates should be canceled
     */
    private fun cancelNotificationProgressBar(timer: Timer) {
        if (!SdkUtils.isAtLeastAndroid16() || !SettingsDAO.areTimerLiveUpdateNotificationsEnabled(mPrefs)) {
            return
        }

        for (i in 0 until 3) {
            val intent = TimerService.createUpdateNotificationIntent(mContext)
            intent.setClass(mContext, TimerAlertReceiver::class.java)

            val requestCode = (timer.getId() * 10) + i
            val pi = PendingIntent.getBroadcast(mContext, requestCode, intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)

            if (pi != null) {
                mAlarmManager.cancel(pi)
                pi.cancel()
            }
        }
    }

    /**
     * Update the timer tile in the quick settings panel.
     */
    private fun updateQuickSettingsTile() {
        if (SdkUtils.isAtLeastAndroid7()) {
            TileService.requestListeningState(mContext, ComponentName(mContext, TimerTileService::class.java))
        }
    }

    /**
     * Update the timer notification in response to a locale change.
     */
    private inner class LocaleChangedReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            mTimerRingtoneTitle = null
            updateNotification()
            updateMissedNotification()
            updateHeadsUpNotification()
        }
    }

    companion object {

        /**
         * AlarmManager enforces a 5-second minimum futurity (MIN_FUTURITY) on scheduled alarms.
         * Timers with less remaining time use a short wakelock + Handler callback to fire on time.
         */
        private const val WAKELOCK_THRESHOLD_MS = 5000L

        /**
         * Running timers less than this threshold are left running/expired; greater than this
         * threshold are considered missed.
         */
        private val MISSED_THRESHOLD: Long = -MINUTE_IN_MILLIS

        @JvmStatic
        internal fun schedulePendingIntent(alarmManager: AlarmManager, triggerTime: Long, pendingIntent: PendingIntent) {
            // Ensure the timer fires even if the device is dozing.
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerTime, pendingIntent)
        }
    }
}
