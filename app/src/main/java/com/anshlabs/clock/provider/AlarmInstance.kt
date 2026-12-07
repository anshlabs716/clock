/*
 * Copyright (C) 2013 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.provider

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.media.RingtoneManager
import android.net.Uri
import android.provider.BaseColumns
import android.text.TextUtils

import com.anshlabs.clock.R
import com.anshlabs.clock.provider.ClockContract.AlarmSettingColumns
import com.anshlabs.clock.provider.ClockContract.InstancesColumns
import com.anshlabs.clock.settings.PreferencesDefaultValues
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.RingtoneUtils

import java.util.Calendar
import java.util.LinkedList
import java.util.TimeZone

class AlarmInstance : ClockContract.InstancesColumns {

    // Public fields
    @JvmField
    var mId: Long = 0
    @JvmField
    var mYear: Int = 0
    @JvmField
    var mMonth: Int = 0
    @JvmField
    var mDay: Int = 0
    @JvmField
    var mHour: Int = 0
    @JvmField
    var mMinute: Int = 0
    @JvmField
    var mLabel: String? = null
    @JvmField
    var mSyncByLabel: Boolean = false
    @JvmField
    var mVibrate: Boolean = false
    @JvmField
    var mVibrationPattern: String? = null
    @JvmField
    var mFlash: Boolean = false
    @JvmField
    var mRingtone: Uri? = null
    @JvmField
    var mAlarmId: Long? = null
    @JvmField
    var mAlarmState: Int = 0
    @JvmField
    var mAutoSilenceDuration: Int = 0
    @JvmField
    var mSnoozeDuration: Int = 0
    @JvmField
    var mMissedAlarmCurrentCount: Int = 0
    @JvmField
    var mMissedAlarmRepeatLimit: Int = 0
    @JvmField
    var mCrescendoDuration: Int = 0
    // Alarm volume level in steps; not a percentage
    @JvmField
    var mAlarmVolume: Int = 0
    @JvmField
    var mTimeZone: String? = null

    constructor(calendar: Calendar) {
        mId = INVALID_ID
        setAlarmTime(calendar)
        mLabel = ""
        mSyncByLabel = false
        mVibrate = false
        mVibrationPattern = PreferencesDefaultValues.DEFAULT_VIBRATION_PATTERN
        mFlash = false
        mRingtone = null
        mAlarmState = InstancesColumns.SILENT_STATE
        mAutoSilenceDuration = PreferencesDefaultValues.DEFAULT_AUTO_SILENCE_DURATION
        mSnoozeDuration = PreferencesDefaultValues.DEFAULT_ALARM_SNOOZE_DURATION
        mMissedAlarmCurrentCount = 0
        mMissedAlarmRepeatLimit = Integer.parseInt(PreferencesDefaultValues.DEFAULT_MISSED_ALARM_REPEAT_LIMIT)
        mCrescendoDuration = PreferencesDefaultValues.DEFAULT_VOLUME_CRESCENDO_DURATION
        mAlarmVolume = PreferencesDefaultValues.DEFAULT_ALARM_VOLUME
        mTimeZone = ""
    }

    constructor(calendar: Calendar, alarmId: Long?) : this(calendar) {
        mAlarmId = alarmId
    }

    constructor(instance: AlarmInstance) {
        this.mId = instance.mId
        this.mYear = instance.mYear
        this.mMonth = instance.mMonth
        this.mDay = instance.mDay
        this.mHour = instance.mHour
        this.mMinute = instance.mMinute
        this.mLabel = instance.mLabel
        this.mSyncByLabel = instance.mSyncByLabel
        this.mVibrate = instance.mVibrate
        this.mVibrationPattern = instance.mVibrationPattern
        this.mFlash = instance.mFlash
        this.mRingtone = instance.mRingtone
        this.mAlarmId = instance.mAlarmId
        this.mAlarmState = instance.mAlarmState
        this.mAutoSilenceDuration = instance.mAutoSilenceDuration
        this.mSnoozeDuration = instance.mSnoozeDuration
        this.mMissedAlarmCurrentCount = instance.mMissedAlarmCurrentCount
        this.mMissedAlarmRepeatLimit = instance.mMissedAlarmRepeatLimit
        this.mCrescendoDuration = instance.mCrescendoDuration
        this.mAlarmVolume = instance.mAlarmVolume
        this.mTimeZone = instance.mTimeZone
    }

    constructor(c: Cursor, joinedTable: Boolean) {
        if (joinedTable) {
            mId = c.getLong(Alarm.INSTANCE_ID_INDEX)
            mYear = c.getInt(Alarm.INSTANCE_YEAR_INDEX)
            mMonth = c.getInt(Alarm.INSTANCE_MONTH_INDEX)
            mDay = c.getInt(Alarm.INSTANCE_DAY_INDEX)
            mHour = c.getInt(Alarm.INSTANCE_HOUR_INDEX)
            mMinute = c.getInt(Alarm.INSTANCE_MINUTE_INDEX)
            mLabel = c.getString(Alarm.INSTANCE_LABEL_INDEX)
            mSyncByLabel = c.getInt(Alarm.INSTANCE_SYNC_BY_LABEL_INDEX) == 1
            mVibrate = c.getInt(Alarm.INSTANCE_VIBRATE_INDEX) == 1
            mVibrationPattern = c.getString(Alarm.INSTANCE_VIBRATION_PATTERN_INDEX)
            mFlash = c.getInt(Alarm.INSTANCE_FLASH_INDEX) == 1
            mAutoSilenceDuration = c.getInt(Alarm.INSTANCE_AUTO_SILENCE_DURATION_INDEX)
            mSnoozeDuration = c.getInt(Alarm.INSTANCE_SNOOZE_DURATION_INDEX)
            mMissedAlarmCurrentCount = c.getInt(Alarm.INSTANCE_MISSED_ALARM_REPEAT_COUNT_INDEX)
            mMissedAlarmRepeatLimit = c.getInt(Alarm.INSTANCE_MISSED_ALARM_REPEAT_LIMIT_INDEX)
            mCrescendoDuration = c.getInt(Alarm.INSTANCE_CRESCENDO_DURATION_INDEX)
            mAlarmVolume = c.getInt(Alarm.INSTANCE_ALARM_VOLUME_INDEX)
            mTimeZone = c.getString(Alarm.INSTANCE_TIMEZONE_INDEX)
        } else {
            mId = c.getLong(ID_INDEX)
            mYear = c.getInt(YEAR_INDEX)
            mMonth = c.getInt(MONTH_INDEX)
            mDay = c.getInt(DAY_INDEX)
            mHour = c.getInt(HOUR_INDEX)
            mMinute = c.getInt(MINUTES_INDEX)
            mLabel = c.getString(LABEL_INDEX)
            mSyncByLabel = c.getInt(SYNC_BY_LABEL_INDEX) == 1
            mVibrate = c.getInt(VIBRATE_INDEX) == 1
            mVibrationPattern = c.getString(VIBRATION_PATTERN_INDEX)
            mFlash = c.getInt(FLASH_INDEX) == 1
            mAutoSilenceDuration = c.getInt(AUTO_SILENCE_DURATION_INDEX)
            mSnoozeDuration = c.getInt(SNOOZE_DURATION_INDEX)
            mMissedAlarmCurrentCount = c.getInt(MISSED_ALARM_REPEAT_COUNT_INDEX)
            mMissedAlarmRepeatLimit = c.getInt(MISSED_ALARM_MAX_COUNT_INDEX)
            mCrescendoDuration = c.getInt(CRESCENDO_DURATION_INDEX)
            mAlarmVolume = c.getInt(ALARM_VOLUME_INDEX)
            mTimeZone = c.getString(TIMEZONE_INDEX)
        }
        if (c.isNull(RINGTONE_INDEX)) {
            // Should we be saving this with the current ringtone or leave it null
            // so it changes when user changes default ringtone?
            mRingtone = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        } else {
            mRingtone = Uri.parse(c.getString(RINGTONE_INDEX))
        }

        if (!c.isNull(ALARM_ID_INDEX)) {
            mAlarmId = c.getLong(ALARM_ID_INDEX)
        }
        mAlarmState = c.getInt(ALARM_STATE_INDEX)
    }

    fun createContentValues(): ContentValues {
        val values = ContentValues(COLUMN_COUNT)
        if (mId != INVALID_ID) {
            values.put(BaseColumns._ID, mId)
        }

        values.put(InstancesColumns.YEAR, mYear)
        values.put(InstancesColumns.MONTH, mMonth)
        values.put(InstancesColumns.DAY, mDay)
        values.put(InstancesColumns.HOUR, mHour)
        values.put(InstancesColumns.MINUTES, mMinute)
        values.put(AlarmSettingColumns.LABEL, mLabel)
        values.put(AlarmSettingColumns.SYNC_BY_LABEL, if (mSyncByLabel) 1 else 0)
        values.put(AlarmSettingColumns.VIBRATE, if (mVibrate) 1 else 0)
        values.put(AlarmSettingColumns.VIBRATION_PATTERN, mVibrationPattern)
        values.put(AlarmSettingColumns.FLASH, if (mFlash) 1 else 0)
        if (mRingtone == null) {
            // We want to put null in the database, so we'll be able
            // to pick up on changes to the default alarm
            values.putNull(AlarmSettingColumns.RINGTONE)
        } else {
            values.put(AlarmSettingColumns.RINGTONE, mRingtone!!.toString())
        }
        values.put(InstancesColumns.ALARM_ID, mAlarmId)
        values.put(InstancesColumns.ALARM_STATE, mAlarmState)
        values.put(AlarmSettingColumns.AUTO_SILENCE_DURATION, mAutoSilenceDuration)
        values.put(AlarmSettingColumns.SNOOZE_DURATION, mSnoozeDuration)
        values.put(InstancesColumns.MISSED_ALARM_REPEAT_COUNT, mMissedAlarmCurrentCount)
        values.put(AlarmSettingColumns.MISSED_ALARM_REPEAT_LIMIT, mMissedAlarmRepeatLimit)
        values.put(AlarmSettingColumns.CRESCENDO_DURATION, mCrescendoDuration)
        values.put(AlarmSettingColumns.ALARM_VOLUME, mAlarmVolume)
        values.put(AlarmSettingColumns.TIMEZONE, mTimeZone)

        return values
    }

    fun addInstance(contentResolver: ContentResolver) {
        // Make sure we are not adding a duplicate instances. This is not a
        // fix and should never happen. This is only a safeguard against bad code, and you
        // should fix the root issue if you see the error message.
        val dupSelector = InstancesColumns.ALARM_ID + " = " + mAlarmId
        for (otherInstances in getInstances(contentResolver, dupSelector)) {
            if (otherInstances.getAlarmTime() == getAlarmTime()) {
                LogUtils.i("Detected duplicate instance in DB. Updating " + otherInstances + " to " + this)
                // Copy over the new instance values and update the db
                mId = otherInstances.mId
                updateInstance(contentResolver)
                return
            }
        }

        val values = createContentValues()
        val uri = contentResolver.insert(InstancesColumns.CONTENT_URI, values)
        if (uri == null) {
            throw IllegalStateException("Failed to insert alarm into ContentResolver")
        }
        mId = getId(uri)
    }

    fun updateInstance(contentResolver: ContentResolver) {
        if (mId == INVALID_ID) return
        val values = createContentValues()
        contentResolver.update(getContentUri(mId), values, null, null)
    }

    fun getLabelOrDefault(context: Context): String {
        return if (mLabel!!.isEmpty()) context.getString(R.string.default_label) else mLabel!!
    }

    /**
     * Return the time when an alarm should fire.
     *
     * @return the time
     */
    fun getAlarmTime(): Calendar {
        val calendar = Calendar.getInstance(getTimeZone())
        calendar.set(Calendar.YEAR, mYear)
        calendar.set(Calendar.MONTH, mMonth)
        calendar.set(Calendar.DAY_OF_MONTH, mDay)
        calendar.set(Calendar.HOUR_OF_DAY, mHour)
        calendar.set(Calendar.MINUTE, mMinute)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar
    }

    fun setAlarmTime(calendar: Calendar) {
        mYear = calendar.get(Calendar.YEAR)
        mMonth = calendar.get(Calendar.MONTH)
        mDay = calendar.get(Calendar.DAY_OF_MONTH)
        mHour = calendar.get(Calendar.HOUR_OF_DAY)
        mMinute = calendar.get(Calendar.MINUTE)
        mTimeZone = calendar.timeZone.id
    }

    /**
     * Return the time when the notification should be shown.
     *
     * @return the time
     */
    fun getNotificationTime(notificationReminderTime: Int): Calendar {
        val calendar = getAlarmTime()
        calendar.add(Calendar.MINUTE, -notificationReminderTime)
        return calendar
    }

    /**
     * Return the time when a missed notification should be removed.
     *
     * @return the time
     */
    fun getMissedTimeToLive(): Calendar {
        val calendar = getAlarmTime()
        calendar.add(Calendar.HOUR, MISSED_TIME_TO_LIVE_HOUR_OFFSET)
        return calendar
    }

    /**
     * Return the time when the alarm should stop firing and be marked as missed.
     *
     * @return the time when alarm should be silence, or null if never
     */
    fun getTimeout(context: Context, hasMathMission: Boolean): Calendar? {
        val calendar = getAlarmTime()

        if (mAutoSilenceDuration == PreferencesDefaultValues.TIMEOUT_NEVER) {
            // Alarm silence has been set to "Never"
            return null
        }

        var durationSeconds: Int

        if (mAutoSilenceDuration == PreferencesDefaultValues.TIMEOUT_END_OF_RINGTONE) {
            // Alarm silence has been set to "At the end of the ringtone"
            // or "Dismiss alarm when ringtone ends" has been ticked in the alarm editing panel
            durationSeconds = RingtoneUtils.getRingtoneDuration(context, mRingtone!!) / 1000
        } else {
            durationSeconds = mAutoSilenceDuration
        }

        if (hasMathMission) {
            durationSeconds = Math.max(durationSeconds, PreferencesDefaultValues.DEFAULT_AUTO_SILENCE_DURATION)
        }

        calendar.add(Calendar.SECOND, durationSeconds)

        return calendar
    }

    fun getTimeZone(): TimeZone {
        return if (TextUtils.isEmpty(mTimeZone)) TimeZone.getDefault() else TimeZone.getTimeZone(mTimeZone)
    }

    override fun equals(o: Any?): Boolean {
        if (o !is AlarmInstance) return false
        return mId == o.mId
    }

    override fun hashCode(): Int {
        return java.lang.Long.valueOf(mId).hashCode()
    }

    override fun toString(): String {
        return "AlarmInstance{" +
            "mId=" + mId +
            ", mYear=" + mYear +
            ", mMonth=" + mMonth +
            ", mDay=" + mDay +
            ", mHour=" + mHour +
            ", mMinute=" + mMinute +
            ", mLabel=" + mLabel +
            ", mSyncByLabel=" + mSyncByLabel +
            ", mVibrate=" + mVibrate +
            ", mVibrationPattern=" + mVibrationPattern +
            ", mFlash=" + mFlash +
            ", mRingtone=" + mRingtone +
            ", mAlarmId=" + mAlarmId +
            ", mAlarmState=" + mAlarmState +
            ", mAutoSilenceDuration=" + mAutoSilenceDuration +
            ", mSnoozeDuration=" + mSnoozeDuration +
            ", mMissedAlarmCurrentCount=" + mMissedAlarmCurrentCount +
            ", mMissedAlarmRepeatLimit=" + mMissedAlarmRepeatLimit +
            ", mCrescendoDuration=" + mCrescendoDuration +
            ", mAlarmVolume=" + mAlarmVolume +
            ", mTimeZone=" + mTimeZone +
            '}'
    }

    companion object {
        /**
         * AlarmInstances start with an invalid id when it hasn't been saved to the database.
         */
        const val INVALID_ID: Long = -1

        /**
         * Offset from alarm time to stop showing missed notification.
         */
        const val MISSED_TIME_TO_LIVE_HOUR_OFFSET = 12

        // Alarm state constants. In the Java original these were inherited from
        // ClockContract.InstancesColumns; they are re-exposed here so that
        // `AlarmInstance.X_STATE` keeps resolving exactly as before.
        const val SILENT_STATE = InstancesColumns.SILENT_STATE
        const val NOTIFICATION_STATE = InstancesColumns.NOTIFICATION_STATE
        const val SNOOZE_STATE = InstancesColumns.SNOOZE_STATE
        const val FIRED_STATE = InstancesColumns.FIRED_STATE
        const val MISSED_STATE = InstancesColumns.MISSED_STATE
        const val DISMISSED_STATE = InstancesColumns.DISMISSED_STATE
        const val PREDISMISSED_STATE = InstancesColumns.PREDISMISSED_STATE

        private val QUERY_COLUMNS = arrayOf(
            BaseColumns._ID,
            InstancesColumns.YEAR,
            InstancesColumns.MONTH,
            InstancesColumns.DAY,
            InstancesColumns.HOUR,
            InstancesColumns.MINUTES,
            AlarmSettingColumns.LABEL,
            AlarmSettingColumns.SYNC_BY_LABEL,
            AlarmSettingColumns.VIBRATE,
            AlarmSettingColumns.VIBRATION_PATTERN,
            AlarmSettingColumns.FLASH,
            AlarmSettingColumns.RINGTONE,
            InstancesColumns.ALARM_ID,
            InstancesColumns.ALARM_STATE,
            AlarmSettingColumns.AUTO_SILENCE_DURATION,
            AlarmSettingColumns.SNOOZE_DURATION,
            InstancesColumns.MISSED_ALARM_REPEAT_COUNT,
            AlarmSettingColumns.MISSED_ALARM_REPEAT_LIMIT,
            AlarmSettingColumns.CRESCENDO_DURATION,
            AlarmSettingColumns.ALARM_VOLUME,
            AlarmSettingColumns.TIMEZONE
        )

        /**
         * These save calls to cursor.getColumnIndexOrThrow()
         * THEY MUST BE KEPT IN SYNC WITH ABOVE QUERY COLUMNS
         */
        private const val ID_INDEX = 0
        private const val YEAR_INDEX = 1
        private const val MONTH_INDEX = 2
        private const val DAY_INDEX = 3
        private const val HOUR_INDEX = 4
        private const val MINUTES_INDEX = 5
        private const val LABEL_INDEX = 6
        private const val SYNC_BY_LABEL_INDEX = 7
        private const val VIBRATE_INDEX = 8
        private const val VIBRATION_PATTERN_INDEX = 9
        private const val FLASH_INDEX = 10
        private const val RINGTONE_INDEX = 11
        private const val ALARM_ID_INDEX = 12
        private const val ALARM_STATE_INDEX = 13
        private const val AUTO_SILENCE_DURATION_INDEX = 14
        private const val SNOOZE_DURATION_INDEX = 15
        private const val MISSED_ALARM_REPEAT_COUNT_INDEX = 16
        private const val MISSED_ALARM_MAX_COUNT_INDEX = 17
        private const val CRESCENDO_DURATION_INDEX = 18
        private const val ALARM_VOLUME_INDEX = 19
        private const val TIMEZONE_INDEX = 20

        private const val COLUMN_COUNT = TIMEZONE_INDEX + 1

        @JvmStatic
        fun createIntent(context: Context, cls: Class<*>, instanceId: Long): Intent {
            return Intent(context, cls).setData(getContentUri(instanceId))
        }

        @JvmStatic
        fun getId(contentUri: Uri): Long {
            return ContentUris.parseId(contentUri)
        }

        /**
         * @return the [Uri] identifying the alarm instance
         */
        @JvmStatic
        fun getContentUri(instanceId: Long): Uri {
            return ContentUris.withAppendedId(InstancesColumns.CONTENT_URI, instanceId)
        }

        /**
         * Get alarm instance from instanceId.
         *
         * @param cr         provides access to the content model
         * @param instanceId for the desired instance.
         * @return instance if found, null otherwise
         */
        @JvmStatic
        fun getInstance(cr: ContentResolver, instanceId: Long): AlarmInstance? {
            cr.query(getContentUri(instanceId), QUERY_COLUMNS, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    return AlarmInstance(cursor, false)
                }
            }

            return null
        }

        /**
         * Get an alarm instances by alarmId.
         *
         * @param contentResolver provides access to the content model
         * @param alarmId         of instances desired.
         * @return list of alarms instances that are owned by alarmId.
         */
        @JvmStatic
        fun getInstancesByAlarmId(contentResolver: ContentResolver, alarmId: Long): List<AlarmInstance> {
            return getInstances(contentResolver, InstancesColumns.ALARM_ID + "=" + alarmId)
        }

        /**
         * Returns an alarm instance of an alarm that's going to fire next.
         *
         * @param context application context
         * @return an alarm instance that will fire the earliest relative to current time.
         */
        @JvmStatic
        fun getNextFiringAlarm(context: Context): AlarmInstance? {
            val cr = context.contentResolver
            val activeAlarmQuery = InstancesColumns.ALARM_STATE + "<" + InstancesColumns.FIRED_STATE
            val alarmInstances = getInstances(cr, activeAlarmQuery)

            var nextAlarm: AlarmInstance? = null
            for (instance in alarmInstances) {
                if (nextAlarm == null || instance.getAlarmTime().before(nextAlarm.getAlarmTime())) {
                    nextAlarm = instance
                }
            }
            return nextAlarm
        }

        /**
         * Get the next instance of an alarm given its alarmId
         *
         * @param contentResolver provides access to the content model
         * @param alarmId         of instance desired
         * @return the next instance of an alarm by alarmId.
         */
        @JvmStatic
        fun getNextUpcomingInstanceByAlarmId(contentResolver: ContentResolver, alarmId: Long): AlarmInstance? {
            val alarmInstances = getInstancesByAlarmId(contentResolver, alarmId)
            if (alarmInstances.isEmpty()) {
                return null
            }
            var nextAlarmInstance = alarmInstances[0]
            for (instance in alarmInstances) {
                if (instance.getAlarmTime().before(nextAlarmInstance.getAlarmTime())) {
                    nextAlarmInstance = instance
                }
            }
            return nextAlarmInstance
        }

        /**
         * Returns the next active upcoming [AlarmInstance] for the given alarm,
         * excluding dismissed and pre-dismissed instances.
         *
         * @param contentResolver The [ContentResolver] used to query instances.
         * @param alarmId         The ID of the alarm.
         * @return The earliest active [AlarmInstance], or `null` if none exists.
         */
        @JvmStatic
        fun getNextActiveInstanceByAlarmId(contentResolver: ContentResolver, alarmId: Long): AlarmInstance? {
            val alarmInstances = getInstancesByAlarmId(contentResolver, alarmId)
            var nextAlarmInstance: AlarmInstance? = null

            for (instance in alarmInstances) {
                if (instance.mAlarmState == InstancesColumns.PREDISMISSED_STATE || instance.mAlarmState == InstancesColumns.DISMISSED_STATE) {
                    continue
                }

                if (nextAlarmInstance == null || instance.getAlarmTime().before(nextAlarmInstance.getAlarmTime())) {
                    nextAlarmInstance = instance
                }
            }

            return nextAlarmInstance
        }

        /**
         * Returns the next upcoming alarm instance among all stored alarm instances that share the specified label.
         *
         * <p>This method scans all alarm instances in the database, filters them by the given `targetLabel`,
         * and selects the one whose scheduled time is strictly in the future and closest to the current time.
         * If no future instance with the matching label exists, this method returns `null`.</p>
         *
         * @param contentResolver the content resolver used to query alarm instances
         * @param targetLabel     the label used to filter the synchronized alarms
         * @return the next upcoming [AlarmInstance] matching the label, or `null` if none exists
         */
        @JvmStatic
        fun getNextAlarmInstanceByLabel(contentResolver: ContentResolver, targetLabel: String): AlarmInstance? {
            val selection = AlarmSettingColumns.LABEL + "=?"
            val args = arrayOf(targetLabel)
            val instances = getInstances(contentResolver, selection, *args)

            val now = System.currentTimeMillis()
            var next: AlarmInstance? = null

            for (instance in instances) {
                val time = instance.getAlarmTime().timeInMillis
                if (time > now) {
                    if (next == null || time < next.getAlarmTime().timeInMillis) {
                        next = instance
                    }
                }
            }

            return next
        }

        /**
         * Get alarm instances in the specified state.
         */
        @JvmStatic
        fun getInstancesByState(contentResolver: ContentResolver, state: Int): List<AlarmInstance> {
            return getInstances(contentResolver, InstancesColumns.ALARM_STATE + "=" + state)
        }

        /**
         * Returns the alarm instance for the given alarm that is either currently firing
         * or snoozed. If no such instance exists, `null` is returned.
         */
        @JvmStatic
        fun getFiredOrSnoozedInstanceForAlarm(cr: ContentResolver, alarmId: Long): AlarmInstance? {
            val selection = InstancesColumns.ALARM_ID + "=? AND " + InstancesColumns.ALARM_STATE + " IN (?, ?)"
            val args = arrayOf(
                java.lang.String.valueOf(alarmId),
                java.lang.String.valueOf(InstancesColumns.FIRED_STATE),
                java.lang.String.valueOf(InstancesColumns.SNOOZE_STATE)
            )

            val instances = getInstances(cr, selection, *args)

            if (!instances.isEmpty()) {
                return instances[0]
            }

            return null
        }

        /**
         * Get a list of instances given selection.
         *
         * @param cr            provides access to the content model
         * @param selection     A filter declaring which rows to return, formatted as an
         *                      SQL WHERE clause (excluding the WHERE itself). Passing null will
         *                      return all rows for the given URI.
         * @param selectionArgs You may include ?s in selection, which will be
         *                      replaced by the values from selectionArgs, in the order that they
         *                      appear in the selection. The values will be bound as Strings.
         * @return list of alarms matching where clause or empty list if none found.
         */
        @JvmStatic
        fun getInstances(cr: ContentResolver, selection: String?, vararg selectionArgs: String): List<AlarmInstance> {

            val result = LinkedList<AlarmInstance>()
            cr.query(InstancesColumns.CONTENT_URI, QUERY_COLUMNS, selection, selectionArgs, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    do {
                        result.add(AlarmInstance(cursor, false))
                    } while (cursor.moveToNext())
                }
            }

            return result
        }

        @JvmStatic
        fun deleteInstance(contentResolver: ContentResolver, instanceId: Long) {
            if (instanceId == INVALID_ID) return
            contentResolver.delete(getContentUri(instanceId), "", null)
        }
    }
}
