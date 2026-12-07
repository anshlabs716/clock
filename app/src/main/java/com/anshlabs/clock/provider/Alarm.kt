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
import android.os.Parcel
import android.provider.BaseColumns
import android.os.Parcelable
import android.text.TextUtils

import androidx.core.os.ParcelCompat
import androidx.loader.content.CursorLoader

import com.anshlabs.clock.R
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.Weekdays
import com.anshlabs.clock.provider.ClockContract.AlarmSettingColumns
import com.anshlabs.clock.provider.ClockContract.AlarmsColumns
import com.anshlabs.clock.settings.PreferencesDefaultValues
import com.anshlabs.clock.utils.AlarmUtils
import com.anshlabs.clock.utils.RingtoneUtils

import java.util.Arrays
import java.util.Calendar
import java.util.LinkedList
import java.util.Objects
import java.util.TimeZone

class Alarm : Parcelable, ClockContract.AlarmsColumns {

    // Public fields
    @JvmField
    var id: Long = 0
    @JvmField
    var enabled: Boolean = false
    @JvmField
    var year: Int = 0
    @JvmField
    var month: Int = 0
    @JvmField
    var day: Int = 0
    @JvmField
    var hour: Int = 0
    @JvmField
    var minutes: Int = 0
    @JvmField
    var daysOfWeek: Weekdays? = null
    @JvmField
    var vibrate: Boolean = false
    @JvmField
    var vibrationPattern: String? = null
    @JvmField
    var flash: Boolean = false
    @JvmField
    var label: String? = null
    @JvmField
    var syncByLabel: Boolean = false
    @JvmField
    var alert: Uri? = null
    @JvmField
    var deleteAfterUse: Boolean = false
    @JvmField
    var autoSilenceDuration: Int = 0
    @JvmField
    var snoozeDuration: Int = 0
    @JvmField
    var missedAlarmRepeatLimit: Int = 0
    @JvmField
    var crescendoDuration: Int = 0
    // Alarm volume level in steps; not a percentage
    @JvmField
    var alarmVolume: Int = 0
    @JvmField
    var manualSortOrder: Int = 0
    @JvmField
    var pauseStartDate: Long = 0
    @JvmField
    var pauseEndDate: Long = 0
    @JvmField
    var instanceState: Int = 0
    @JvmField
    var backgroundImage: String? = null
    @JvmField
    var blurIntensity: Int = 0
    @JvmField
    var mathHardnessLevel: String? = null
    @JvmField
    var lock: Boolean = false
    @JvmField
    var timeZone: String? = null
    @JvmField
    var categoryIds: LongArray? = null
    @JvmField
    var taskName: String? = null
    @JvmField
    var taskUrl: String? = null
    @JvmField
    var disableDND: Boolean = false

    // Creates a default alarm at the current time.
    constructor() : this(
        Calendar.getInstance().get(Calendar.YEAR),
        Calendar.getInstance().get(Calendar.MONTH),
        Calendar.getInstance().get(Calendar.DAY_OF_MONTH),
        0,
        0)

    constructor(year: Int, month: Int, day: Int, hour: Int, minutes: Int) {
        this.id = INVALID_ID
        this.year = year
        this.month = month
        this.day = day
        this.hour = hour
        this.minutes = minutes
        this.vibrate = true
        this.vibrationPattern = PreferencesDefaultValues.DEFAULT_VIBRATION_PATTERN
        this.flash = true
        this.daysOfWeek = Weekdays.NONE
        this.label = ""
        this.syncByLabel = false
        this.alert = DataModel.getDataModel().getAlarmRingtoneUriFromSettings()
        this.deleteAfterUse = PreferencesDefaultValues.DEFAULT_ENABLE_DELETE_OCCASIONAL_ALARM_BY_DEFAULT
        this.autoSilenceDuration = PreferencesDefaultValues.DEFAULT_AUTO_SILENCE_DURATION
        this.snoozeDuration = PreferencesDefaultValues.DEFAULT_ALARM_SNOOZE_DURATION
        this.missedAlarmRepeatLimit = Integer.parseInt(PreferencesDefaultValues.DEFAULT_MISSED_ALARM_REPEAT_LIMIT)
        this.crescendoDuration = PreferencesDefaultValues.DEFAULT_VOLUME_CRESCENDO_DURATION
        this.alarmVolume = PreferencesDefaultValues.DEFAULT_ALARM_VOLUME
        this.manualSortOrder = 0
        this.pauseStartDate = 0
        this.pauseEndDate = 0
        this.backgroundImage = PreferencesDefaultValues.DEFAULT_ALARM_BACKGROUND_IMAGE
        this.blurIntensity = PreferencesDefaultValues.DEFAULT_BLUR_INTENSITY
        this.mathHardnessLevel = PreferencesDefaultValues.DEFAULT_MATH_HARDNESS_LEVEL
        this.lock = false
        this.timeZone = ""
        this.categoryIds = longArrayOf(DEFAULT_CATEGORY_ID)
        this.taskName = ""
        this.taskUrl = ""
        this.disableDND = false
    }

    // Used to back up/restore the alarm
    constructor(id: Long, enabled: Boolean, year: Int, month: Int, day: Int, hour: Int, minutes: Int, vibrate: Boolean,
                vibrationPattern: String, flash: Boolean, daysOfWeek: Weekdays, label: String, syncByLabel: Boolean,
                alert: String, deleteAfterUse: Boolean, autoSilenceDuration: Int, snoozeDuration: Int, missedAlarmRepeatLimit: Int,
                crescendoDuration: Int, alarmVolume: Int, manualSortOrder: Int, pauseStartDate: Long, pauseEndDate: Long,
                backgroundImage: String, blurIntensity: Int, mathHardnessLevel: String, lock: Boolean,
                timeZone: String, categoryIds: LongArray?, taskName: String, taskUrl: String, disableDND: Boolean) {

        this.id = id
        this.enabled = enabled
        this.year = year
        this.month = month
        this.day = day
        this.hour = hour
        this.minutes = minutes
        this.vibrate = vibrate
        this.vibrationPattern = vibrationPattern
        this.flash = flash
        this.daysOfWeek = daysOfWeek
        this.label = label
        this.syncByLabel = syncByLabel
        this.alert = Uri.parse(alert)
        this.deleteAfterUse = deleteAfterUse
        this.autoSilenceDuration = autoSilenceDuration
        this.snoozeDuration = snoozeDuration
        this.missedAlarmRepeatLimit = missedAlarmRepeatLimit
        this.crescendoDuration = crescendoDuration
        this.alarmVolume = alarmVolume
        this.manualSortOrder = manualSortOrder
        this.pauseStartDate = pauseStartDate
        this.pauseEndDate = pauseEndDate
        this.backgroundImage = backgroundImage
        this.blurIntensity = blurIntensity
        this.mathHardnessLevel = mathHardnessLevel
        this.lock = lock
        this.timeZone = timeZone
        this.categoryIds = categoryIds
        this.taskName = taskName
        this.taskUrl = taskUrl
        this.disableDND = disableDND
    }

    // Used to create a clone of the given alarm
    constructor(original: Alarm) {
        this.id = original.id
        this.enabled = original.enabled
        this.year = original.year
        this.month = original.month
        this.day = original.day
        this.hour = original.hour
        this.minutes = original.minutes
        this.vibrate = original.vibrate
        this.vibrationPattern = original.vibrationPattern
        this.flash = original.flash
        this.daysOfWeek = Weekdays.fromBits(original.daysOfWeek!!.getBits())
        this.label = original.label
        this.syncByLabel = original.syncByLabel
        this.alert = original.alert
        this.deleteAfterUse = original.deleteAfterUse
        this.autoSilenceDuration = original.autoSilenceDuration
        this.snoozeDuration = original.snoozeDuration
        this.missedAlarmRepeatLimit = original.missedAlarmRepeatLimit
        this.crescendoDuration = original.crescendoDuration
        this.alarmVolume = original.alarmVolume
        this.instanceState = original.instanceState
        this.manualSortOrder = original.manualSortOrder
        this.pauseStartDate = original.pauseStartDate
        this.pauseEndDate = original.pauseEndDate
        this.backgroundImage = original.backgroundImage
        this.blurIntensity = original.blurIntensity
        this.mathHardnessLevel = original.mathHardnessLevel
        this.lock = original.lock
        this.timeZone = original.timeZone
        this.categoryIds = original.categoryIds
        this.taskName = original.taskName
        this.taskUrl = original.taskUrl
        this.disableDND = original.disableDND
    }

    constructor(c: Cursor) {
        id = c.getLong(ID_INDEX)
        enabled = c.getInt(ENABLED_INDEX) == 1
        year = c.getInt(YEAR_INDEX)
        month = c.getInt(MONTH_INDEX)
        day = c.getInt(DAY_INDEX)
        hour = c.getInt(HOUR_INDEX)
        minutes = c.getInt(MINUTES_INDEX)
        daysOfWeek = Weekdays.fromBits(c.getInt(DAYS_OF_WEEK_INDEX))
        vibrate = c.getInt(VIBRATE_INDEX) == 1
        vibrationPattern = c.getString(VIBRATION_PATTERN_INDEX)
        flash = c.getInt(FLASH_INDEX) == 1
        label = c.getString(LABEL_INDEX)
        syncByLabel = c.getInt(SYNC_BY_LABEL_INDEX) == 1
        deleteAfterUse = c.getInt(DELETE_AFTER_USE_INDEX) == 1
        autoSilenceDuration = c.getInt(AUTO_SILENCE_DURATION_INDEX)
        snoozeDuration = c.getInt(SNOOZE_DURATION_INDEX)
        missedAlarmRepeatLimit = c.getInt(MISSED_ALARM_REPEAT_LIMIT_INDEX)
        crescendoDuration = c.getInt(CRESCENDO_DURATION_INDEX)
        alarmVolume = c.getInt(ALARM_VOLUME_INDEX)
        manualSortOrder = c.getInt(MANUAL_SORT_ORDER_INDEX)
        pauseStartDate = c.getLong(PAUSE_START_DATE_INDEX)
        pauseEndDate = c.getLong(PAUSE_END_DATE_INDEX)
        backgroundImage = c.getString(BACKGROUND_IMAGE_INDEX)
        blurIntensity = c.getInt(BLUR_INTENSITY_INDEX)
        mathHardnessLevel = c.getString(MATH_HARDNESS_LEVEL_INDEX)
        lock = c.getInt(LOCK_INDEX) == 1
        timeZone = c.getString(TIMEZONE_INDEX)
        val categoriesStr = c.getString(CATEGORY_ID_INDEX)
        categoryIds = parseCategoryIds(categoriesStr)
        taskName = c.getString(TASK_NAME_INDEX)
        taskUrl = c.getString(TASK_URL_INDEX)
        disableDND = c.getInt(DISABLE_DND_INDEX) == 1

        if (c.columnCount == ALARM_JOIN_INSTANCE_COLUMN_COUNT) {
            instanceState = c.getInt(INSTANCE_STATE_INDEX)
        }

        if (c.isNull(RINGTONE_INDEX)) {
            // Should we be saving this with the current ringtone or leave it null
            // so it changes when user changes default ringtone?
            alert = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        } else {
            alert = Uri.parse(c.getString(RINGTONE_INDEX))
        }
    }

    internal constructor(p: Parcel) {
        id = p.readLong()
        enabled = p.readInt() == 1
        year = p.readInt()
        month = p.readInt()
        day = p.readInt()
        hour = p.readInt()
        minutes = p.readInt()
        daysOfWeek = Weekdays.fromBits(p.readInt())
        vibrate = p.readInt() == 1
        vibrationPattern = p.readString()
        flash = p.readInt() == 1
        label = p.readString()
        syncByLabel = p.readInt() == 1
        alert = ParcelCompat.readParcelable(p, javaClass.classLoader, Uri::class.java)
        deleteAfterUse = p.readInt() == 1
        autoSilenceDuration = p.readInt()
        snoozeDuration = p.readInt()
        missedAlarmRepeatLimit = p.readInt()
        crescendoDuration = p.readInt()
        alarmVolume = p.readInt()
        manualSortOrder = p.readInt()
        pauseStartDate = p.readLong()
        pauseEndDate = p.readLong()
        backgroundImage = p.readString()
        blurIntensity = p.readInt()
        mathHardnessLevel = p.readString()
        lock = p.readInt() == 1
        timeZone = p.readString()
        categoryIds = p.createLongArray()
        taskName = p.readString()
        taskUrl = p.readString()
        disableDND = p.readInt() == 1
    }

    fun createContentValues(): ContentValues {
        val values = ContentValues(COLUMN_COUNT)
        if (id != INVALID_ID) {
            values.put(BaseColumns._ID, id)
        }

        values.put(AlarmsColumns.ENABLED, if (enabled) 1 else 0)
        values.put(AlarmsColumns.YEAR, year)
        values.put(AlarmsColumns.MONTH, month)
        values.put(AlarmsColumns.DAY, day)
        values.put(AlarmsColumns.HOUR, hour)
        values.put(AlarmsColumns.MINUTES, minutes)
        values.put(AlarmsColumns.DAYS_OF_WEEK, daysOfWeek!!.getBits())
        values.put(AlarmSettingColumns.VIBRATE, if (vibrate) 1 else 0)
        values.put(AlarmSettingColumns.VIBRATION_PATTERN, vibrationPattern)
        values.put(AlarmSettingColumns.FLASH, if (flash) 1 else 0)
        values.put(AlarmSettingColumns.LABEL, label)
        values.put(AlarmSettingColumns.SYNC_BY_LABEL, if (syncByLabel) 1 else 0)
        values.put(AlarmsColumns.DELETE_AFTER_USE, if (deleteAfterUse) 1 else 0)
        values.put(AlarmSettingColumns.AUTO_SILENCE_DURATION, autoSilenceDuration)
        values.put(AlarmSettingColumns.SNOOZE_DURATION, snoozeDuration)
        values.put(AlarmSettingColumns.MISSED_ALARM_REPEAT_LIMIT, missedAlarmRepeatLimit)
        values.put(AlarmSettingColumns.CRESCENDO_DURATION, crescendoDuration)
        values.put(AlarmSettingColumns.ALARM_VOLUME, alarmVolume)
        values.put(AlarmsColumns.MANUAL_SORT_ORDER, manualSortOrder)
        values.put(AlarmsColumns.PAUSE_START_DATE, pauseStartDate)
        values.put(AlarmsColumns.PAUSE_END_DATE, pauseEndDate)
        values.put(AlarmsColumns.BACKGROUND_IMAGE, backgroundImage)
        values.put(AlarmsColumns.BLUR_INTENSITY, blurIntensity)
        values.put(AlarmsColumns.MATH_HARDNESS_LEVEL, mathHardnessLevel)
        values.put(AlarmsColumns.LOCK, if (lock) 1 else 0)
        values.put(AlarmSettingColumns.TIMEZONE, timeZone)
        values.put(AlarmsColumns.CATEGORY_IDS, formatCategoryIds(categoryIds))
        values.put(AlarmsColumns.TASK_NAME, taskName)
        values.put(AlarmsColumns.TASK_URL, taskUrl)
        values.put(AlarmsColumns.DISABLE_DND, if (disableDND) 1 else 0)

        if (alert == null) {
            // We want to put null, so default alarm changes
            values.putNull(AlarmSettingColumns.RINGTONE)
        } else {
            values.put(AlarmSettingColumns.RINGTONE, alert!!.toString())
        }

        return values
    }

    override fun writeToParcel(p: Parcel, flags: Int) {
        p.writeLong(id)
        p.writeInt(if (enabled) 1 else 0)
        p.writeInt(year)
        p.writeInt(month)
        p.writeInt(day)
        p.writeInt(hour)
        p.writeInt(minutes)
        p.writeInt(daysOfWeek!!.getBits())
        p.writeInt(if (vibrate) 1 else 0)
        p.writeString(vibrationPattern)
        p.writeInt(if (flash) 1 else 0)
        p.writeString(label)
        p.writeInt(if (syncByLabel) 1 else 0)
        p.writeParcelable(alert, flags)
        p.writeInt(if (deleteAfterUse) 1 else 0)
        p.writeInt(autoSilenceDuration)
        p.writeInt(snoozeDuration)
        p.writeInt(missedAlarmRepeatLimit)
        p.writeInt(crescendoDuration)
        p.writeInt(alarmVolume)
        p.writeInt(manualSortOrder)
        p.writeLong(pauseStartDate)
        p.writeLong(pauseEndDate)
        p.writeString(backgroundImage)
        p.writeInt(blurIntensity)
        p.writeString(mathHardnessLevel)
        p.writeInt(if (lock) 1 else 0)
        p.writeString(timeZone)
        p.writeLongArray(categoryIds)
        p.writeString(taskName)
        p.writeString(taskUrl)
        p.writeInt(if (disableDND) 1 else 0)
    }

    override fun describeContents(): Int {
        return 0
    }

    fun addAlarm(contentResolver: ContentResolver): Alarm {
        val values = createContentValues()
        val uri = contentResolver.insert(AlarmsColumns.CONTENT_URI, values)

        if (uri == null) {
            throw IllegalStateException("Failed to insert alarm into ContentResolver")
        }

        id = getId(uri)
        return this
    }

    fun updateAlarm(contentResolver: ContentResolver) {
        if (id == INVALID_ID) {
            return
        }
        val values = createContentValues()
        contentResolver.update(getContentUri(id), values, null, null)
    }

    fun isDeleteAfterUse(): Boolean {
        return !daysOfWeek!!.isRepeating() && deleteAfterUse
    }

    fun getLabelOrDefault(context: Context): String {
        return if (label!!.isEmpty()) context.getString(R.string.default_label) else label!!
    }

    /**
     * Determines whether the alarm is eligible to show a preemptive dismiss button.
     * <p>
     * The behavior depends on user settings and the current alarm state:</p>
     * <ul>
     * <li>If the dismiss button is configured to be shown when the alarm is enabled,
     * the method returns `true` if the alarm is enabled or currently snoozed.</li>
     * <li>Otherwise, it returns true only if the alarm is in SNOOZE_STATE or NOTIFICATION_STATE.</li>
     * </ul>
     *
     * @param isDismissButtonDisplayed `true` if the "Dismiss" button is displayed; `false` otherwise.
     * @return `true` if the alarm can show a preemptive dismiss button; `false` otherwise.
     */
    fun canPreemptivelyDismiss(isDismissButtonDisplayed: Boolean): Boolean {
        return if (isDismissButtonDisplayed) {
            enabled || instanceState == AlarmInstance.SNOOZE_STATE
        } else {
            instanceState == AlarmInstance.SNOOZE_STATE || instanceState == AlarmInstance.NOTIFICATION_STATE
        }
    }

    /**
     * Checks if the user has modified the time, date, or repeat days.
     * These changes are considered "major" because they require recalculating and recreating
     * the alarm instance.
     *
     * @param other The original alarm to compare against.
     * @return `true` if a major time-related field has changed, `false` otherwise.
     */
    fun hasTimeChanged(other: Alarm?): Boolean {
        if (other == null) {
            return false
        }

        return year != other.year ||
            month != other.month ||
            day != other.day ||
            hour != other.hour ||
            minutes != other.minutes ||
            daysOfWeek!!.getBits() != other.daysOfWeek!!.getBits() ||
            pauseStartDate != other.pauseStartDate ||
            pauseEndDate != other.pauseEndDate ||
            !Objects.equals(timeZone, other.timeZone)
    }

    /**
     * Checks if the user has modified the alarm's behavior settings.
     * These changes are considered "minor" because they can be applied directly to the existing
     * instance without having to cancel and recreate the schedule in the `AlarmManager`.
     *
     * @param other The original alarm to compare against.
     * @return `true` if a minor behavior-related field has changed, `false` otherwise.
     */
    fun hasMinorFieldsChanged(other: Alarm?): Boolean {
        if (other == null) return false

        return !Objects.equals(label, other.label) ||
            syncByLabel != other.syncByLabel ||
            vibrate != other.vibrate ||
            !Objects.equals(vibrationPattern, other.vibrationPattern) ||
            flash != other.flash ||
            !Objects.equals(alert, other.alert) ||
            deleteAfterUse != other.deleteAfterUse ||
            autoSilenceDuration != other.autoSilenceDuration ||
            snoozeDuration != other.snoozeDuration ||
            missedAlarmRepeatLimit != other.missedAlarmRepeatLimit ||
            crescendoDuration != other.crescendoDuration ||
            alarmVolume != other.alarmVolume ||
            !Objects.equals(backgroundImage, other.backgroundImage) ||
            blurIntensity != other.blurIntensity ||
            !Objects.equals(mathHardnessLevel, other.mathHardnessLevel) ||
            lock != other.lock ||
            categoryIds != other.categoryIds ||
            !Objects.equals(taskName, other.taskName) ||
            !Objects.equals(taskUrl, other.taskUrl) ||
            disableDND != other.disableDND
    }

    fun isTomorrow(now: Calendar): Boolean {
        if (instanceState == AlarmInstance.SNOOZE_STATE) {
            return false
        }

        val totalAlarmMinutes = hour * 60 + minutes
        val totalNowMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)

        return totalAlarmMinutes <= totalNowMinutes
    }

    fun isDateInThePast(): Boolean {
        val alarmDate = Calendar.getInstance(getTimeZone())
        alarmDate.clear()
        alarmDate.set(year, month, day)

        val today = Calendar.getInstance(getTimeZone())
        today.set(Calendar.HOUR_OF_DAY, 0)
        today.set(Calendar.MINUTE, 0)
        today.set(Calendar.SECOND, 0)
        today.set(Calendar.MILLISECOND, 0)

        return alarmDate.before(today)
    }

    fun isSpecifiedDate(): Boolean {
        val now = Calendar.getInstance(getTimeZone())
        // Set this variable to avoid lint warning
        val currentMonth = now.get(Calendar.MONTH)

        return year != now.get(Calendar.YEAR) ||
            month != currentMonth ||
            day != now.get(Calendar.DAY_OF_MONTH)
    }

    fun isSpecifiedDateTomorrow(): Boolean {
        val today = Calendar.getInstance(getTimeZone())
        val tomorrow = today.clone() as Calendar

        tomorrow.add(Calendar.DAY_OF_YEAR, 1)

        // Set this variable to avoid lint warning
        val nextDayMonth = tomorrow.get(Calendar.MONTH)

        return year == tomorrow.get(Calendar.YEAR) &&
            month == nextDayMonth &&
            day == tomorrow.get(Calendar.DAY_OF_MONTH)
    }

    fun isTimeBeforeOrEqual(referenceTime: Calendar): Boolean {
        val currentHour = referenceTime.get(Calendar.HOUR_OF_DAY)
        val currentMinute = referenceTime.get(Calendar.MINUTE)

        return hour < currentHour || (hour == currentHour && minutes <= currentMinute)
    }

    fun isScheduledForToday(reference: Calendar): Boolean {
        val currentMonth = reference.get(Calendar.MONTH)
        return year == reference.get(Calendar.YEAR) &&
            month == currentMonth &&
            day == reference.get(Calendar.DAY_OF_MONTH)
    }

    fun isPauseSet(): Boolean {
        return pauseStartDate > 0 && pauseEndDate > 0
    }

    private fun isDatePaused(instanceTime: Calendar): Boolean {
        if (!isPauseSet()) {
            return false
        }

        // Convert the local alarm time to UTC midnight to compare it exactly with the output from the DatePicker.
        val utcTime = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        utcTime.clear()
        utcTime.set(
            instanceTime.get(Calendar.YEAR),
            instanceTime.get(Calendar.MONTH),
            instanceTime.get(Calendar.DAY_OF_MONTH)
        )

        val timeMillis = utcTime.timeInMillis
        return timeMillis >= pauseStartDate && timeMillis <= pauseEndDate
    }

    fun clearPauseIfExpired() {
        if (isPauseSet() && AlarmUtils.isPauseExpired(pauseEndDate)) {
            pauseStartDate = 0
            pauseEndDate = 0
        }
    }

    /**
     * Ensures that an alarm scheduled for a specific date is not set in the past.
     * If it is, the date is reset to today.
     */
    fun fixDateIfPast() {
        if (daysOfWeek!!.isRepeating()) {
            return
        }

        if (this.isDateInThePast()) {
            val currentCalendar = Calendar.getInstance(getTimeZone())
            year = currentCalendar.get(Calendar.YEAR)
            month = currentCalendar.get(Calendar.MONTH)
            day = currentCalendar.get(Calendar.DAY_OF_MONTH)
        }
    }

    fun createInstanceAfter(time: Calendar): AlarmInstance {
        val nextInstanceTime = getNextAlarmTime(time)
        val result = AlarmInstance(nextInstanceTime, id)
        result.mVibrate = vibrate
        result.mVibrationPattern = vibrationPattern
        result.mFlash = flash
        result.mLabel = label
        result.mSyncByLabel = syncByLabel
        val alertUri = alert
        result.mRingtone = if (alertUri != null && RingtoneUtils.isRandomRingtone(alertUri))
            RingtoneUtils.getRandomRingtoneUri()
        else if (alertUri != null && RingtoneUtils.isRandomCustomRingtone(alertUri))
            RingtoneUtils.getRandomCustomRingtoneUri()
        else
            alertUri
        result.mAutoSilenceDuration = autoSilenceDuration
        result.mSnoozeDuration = snoozeDuration
        result.mMissedAlarmRepeatLimit = missedAlarmRepeatLimit
        result.mCrescendoDuration = crescendoDuration
        result.mAlarmVolume = alarmVolume
        result.mTimeZone = timeZone
        return result
    }

    /**
     * @return previous firing time, or null if this is a one-time alarm.
     */
    fun getPreviousAlarmTime(): Calendar? {
        val previousInstanceTime = Calendar.getInstance(getTimeZone())
        previousInstanceTime.set(Calendar.YEAR, year)
        previousInstanceTime.set(Calendar.MONTH, month)
        previousInstanceTime.set(Calendar.DAY_OF_MONTH, day)
        previousInstanceTime.set(Calendar.HOUR_OF_DAY, hour)
        previousInstanceTime.set(Calendar.MINUTE, minutes)
        previousInstanceTime.set(Calendar.SECOND, 0)
        previousInstanceTime.set(Calendar.MILLISECOND, 0)

        val subtractDays = daysOfWeek!!.getDistanceToPreviousDay(previousInstanceTime)
        return if (subtractDays > 0) {
            previousInstanceTime.add(Calendar.DAY_OF_WEEK, -subtractDays)
            previousInstanceTime
        } else {
            null
        }
    }

    /**
     * Calculates the next scheduled occurrence time.
     *
     * <p>This method determines when the alarm should trigger again based on its
     * configuration. It handles both repeating alarms (with specific days of the week)
     * and one-time alarms (with a fixed date). Daylight Savings Time (DST) adjustments
     * are also taken into account by resetting the hour and minute after shifting days.
     *
     * @return a [Calendar] instance representing the next valid alarm time.
     * <p>- For repeating alarms: the next valid day of the week at the configured hour/minute.</p>
     * <p>- For one-time alarms: the configured date and time, or the following day if the
     * specified time has already passed relative to `currentTime`.</p>
     */
    fun getNextAlarmTime(currentTime: Calendar): Calendar {
        val nextInstanceTime = Calendar.getInstance(getTimeZone())
        nextInstanceTime.set(Calendar.SECOND, 0)
        nextInstanceTime.set(Calendar.MILLISECOND, 0)

        if (daysOfWeek!!.isRepeating()) {
            nextInstanceTime.timeInMillis = currentTime.timeInMillis
            nextInstanceTime.set(Calendar.HOUR_OF_DAY, hour)
            nextInstanceTime.set(Calendar.MINUTE, minutes)
            nextInstanceTime.set(Calendar.SECOND, 0)
            nextInstanceTime.set(Calendar.MILLISECOND, 0)

            // If we are still behind the passed in currentTime, then add a day
            if (nextInstanceTime.timeInMillis <= currentTime.timeInMillis) {
                nextInstanceTime.add(Calendar.DAY_OF_YEAR, 1)
            }

            // The day of the week might be invalid, so find next valid one
            val addDays = daysOfWeek!!.getDistanceToNextDay(nextInstanceTime)
            if (addDays > 0) {
                nextInstanceTime.add(Calendar.DAY_OF_WEEK, addDays)
            }

            // Daylight Savings Time can alter the hours and minutes when adjusting the day above.
            // Reset the desired hour and minute now that the correct day has been chosen.
            nextInstanceTime.set(Calendar.HOUR_OF_DAY, hour)
            nextInstanceTime.set(Calendar.MINUTE, minutes)

            if (isDatePaused(nextInstanceTime)) {
                // The alarm goes off during the pause: retrieve the end time of the pause
                val endOfPauseUtc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
                endOfPauseUtc.timeInMillis = pauseEndDate

                // Create a fake local "current date" that corresponds to the very end of the pause, exactly at the scheduled alarm time.
                val localEndOfPause = Calendar.getInstance(currentTime.timeZone)
                localEndOfPause.clear()
                localEndOfPause.set(Calendar.YEAR, endOfPauseUtc.get(Calendar.YEAR))
                localEndOfPause.set(Calendar.MONTH, endOfPauseUtc.get(Calendar.MONTH))
                localEndOfPause.set(Calendar.DAY_OF_MONTH, endOfPauseUtc.get(Calendar.DAY_OF_MONTH))
                localEndOfPause.set(Calendar.HOUR_OF_DAY, hour)
                localEndOfPause.set(Calendar.MINUTE, minutes)

                // Restart the search. The system will see that the alarm time has “already passed or is equal to” that day,
                // and will automatically add one day and then search for the next valid day of the week.
                return getNextAlarmTime(localEndOfPause)
            }
        } else {
            nextInstanceTime.set(Calendar.YEAR, year)
            nextInstanceTime.set(Calendar.MONTH, month)
            nextInstanceTime.set(Calendar.DAY_OF_MONTH, day)
            nextInstanceTime.set(Calendar.HOUR_OF_DAY, hour)
            nextInstanceTime.set(Calendar.MINUTE, minutes)

            // If we are still behind the passed in currentTime, then add a day
            if (nextInstanceTime.timeInMillis <= currentTime.timeInMillis) {
                nextInstanceTime.add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        return nextInstanceTime
    }

    /**
     * Returns the day of the week (as Calendar.DAY_OF_WEEK) when the alarm will next trigger.
     *
     * <p>If a valid [AlarmInstance] is provided and its scheduled time is in the future,
     * that time is used to determine the next alarm day.
     * Otherwise, the method calculates the next scheduled alarm time based on the current time
     * and the alarm's repeat settings.</p>
     *
     * @param alarmInstance the current [AlarmInstance], or null if not yet created
     * @return the day of the week (e.g., [Calendar.MONDAY], [Calendar.TUESDAY], ...)
     */
    fun getNextAlarmDayOfWeek(alarmInstance: AlarmInstance): Int {
        return getNextAlarmTimeCalendar(alarmInstance).get(Calendar.DAY_OF_WEEK)
    }

    /**
     * Retrieves the exact [Calendar] date and time when the alarm will next trigger.
     *
     * <p>This method ensures temporal accuracy by verifying the provided [AlarmInstance].
     * If the instance exists and is scheduled in the future, its time is returned directly.
     * If the instance is null or its scheduled time has already passed (e.g., the alarm just fired),
     * this method dynamically calculates the next valid chronological trigger time based on the
     * current time and the alarm's recurrence rules.</p>
     *
     * @param alarmInstance the current [AlarmInstance] associated with this alarm, or null.
     * @return a [Calendar] object representing the next valid upcoming alarm time.
     */
    fun getNextAlarmTimeCalendar(alarmInstance: AlarmInstance?): Calendar {
        val referenceTime = Calendar.getInstance(getTimeZone())
        return if (alarmInstance != null && alarmInstance.getAlarmTime().after(referenceTime)) {
            alarmInstance.getAlarmTime()
        } else {
            getNextAlarmTime(referenceTime)
        }
    }

    /**
     * Returns the next alarm time for sorting purposes.
     */
    fun getSortableNextAlarmTime(context: Context, instance: AlarmInstance?, now: Calendar): Calendar {
        val alarmNow = Calendar.getInstance(getTimeZone())
        alarmNow.timeInMillis = now.timeInMillis

        // Rely on the instance only if the alarm is enabled.
        if (enabled && instance != null) {
            // Return the instance time directly if the alarm is scheduled in the future or exactly now.
            if (instance.getAlarmTime().timeInMillis >= now.timeInMillis) {
                return instance.getAlarmTime()
            }

            // Rely on the timeout algorithm to determine if the past instance is still firing or is an obsolete ghost.
            val timeout = instance.getTimeout(context, false)

            if (timeout != null) {
                // Return the instance time if the current time has not exceeded the timeout limit.
                if (now.timeInMillis <= timeout.timeInMillis) {
                    return instance.getAlarmTime()
                }
            } else {
                // Apply a 12-hour safety net to filter out obsolete instances when the timeout is set to never.
                val timeDiff = now.timeInMillis - instance.getAlarmTime().timeInMillis
                if (timeDiff < 12 * 60 * 60 * 1000) {
                    return instance.getAlarmTime()
                }
            }
        }

        // Calculate the theoretical absolute time for disabled alarms or obsolete instances.
        val result = Calendar.getInstance(getTimeZone())
        result.set(Calendar.SECOND, 0)
        result.set(Calendar.MILLISECOND, 0)

        if (daysOfWeek!!.isRepeating()) {
            // Calculate the next theoretical occurrence from the current time.
            return getNextAlarmTime(alarmNow)
        } else {
            if (isSpecifiedDate()) {
                if (isDateInThePast()) {
                    // Expired specific date → anchor to today at the alarm's time
                    result.set(Calendar.YEAR, alarmNow.get(Calendar.YEAR))
                    result.set(Calendar.MONTH, alarmNow.get(Calendar.MONTH))
                    result.set(Calendar.DAY_OF_MONTH, alarmNow.get(Calendar.DAY_OF_MONTH))
                    result.set(Calendar.HOUR_OF_DAY, hour)
                    result.set(Calendar.MINUTE, minutes)

                    // Shift to tomorrow if the time has already passed today
                    if (result.timeInMillis < alarmNow.timeInMillis) {
                        result.add(Calendar.DAY_OF_YEAR, 1)
                    }
                } else {
                    // Apply the defined date and time for future or today's specified dates
                    result.set(Calendar.YEAR, year)
                    result.set(Calendar.MONTH, month)
                    result.set(Calendar.DAY_OF_MONTH, day)
                    result.set(Calendar.HOUR_OF_DAY, hour)
                    result.set(Calendar.MINUTE, minutes)
                }

                return result
            }
        }

        // Set alarms with no date and no repetition to today at the alarm time.
        result.set(Calendar.YEAR, alarmNow.get(Calendar.YEAR))
        result.set(Calendar.MONTH, alarmNow.get(Calendar.MONTH))
        result.set(Calendar.DAY_OF_MONTH, alarmNow.get(Calendar.DAY_OF_MONTH))
        result.set(Calendar.HOUR_OF_DAY, hour)
        result.set(Calendar.MINUTE, minutes)

        // Shift to tomorrow if the time has already passed today.
        if (result.timeInMillis < alarmNow.timeInMillis) {
            result.add(Calendar.DAY_OF_YEAR, 1)
        }

        return result
    }

    fun getTimeZone(): TimeZone {
        return if (TextUtils.isEmpty(timeZone)) TimeZone.getDefault() else TimeZone.getTimeZone(timeZone)
    }

    override fun equals(o: Any?): Boolean {
        if (o !is Alarm) return false
        return id == o.id
    }

    override fun hashCode(): Int {
        return java.lang.Long.valueOf(id).hashCode()
    }

    override fun toString(): String {
        return "Alarm{" +
            "alert=" + alert +
            ", id=" + id +
            ", enabled=" + enabled +
            ", year=" + year +
            ", month=" + month +
            ", day=" + day +
            ", hour=" + hour +
            ", minutes=" + minutes +
            ", daysOfWeek=" + daysOfWeek +
            ", vibrate=" + vibrate +
            ", vibrationPattern=" + vibrationPattern +
            ", flash=" + flash +
            ", label='" + label + '\'' +
            ", syncByLabel=" + syncByLabel +
            ", deleteAfterUse=" + deleteAfterUse +
            ", autoSilenceDuration=" + autoSilenceDuration +
            ", snoozeDuration=" + snoozeDuration +
            ", missedAlarmRepeatLimit=" + missedAlarmRepeatLimit +
            ", crescendoDuration=" + crescendoDuration +
            ", alarmVolume=" + alarmVolume +
            ", manualSortOrder=" + manualSortOrder +
            ", pauseStartDate=" + pauseStartDate +
            ", pauseEndDate=" + pauseEndDate +
            ", backgroundImage=" + backgroundImage +
            ", blurIntensity=" + blurIntensity +
            ", mathHardnessLevel=" + mathHardnessLevel +
            ", lock=" + lock +
            ", timeZone=" + timeZone +
            ", categoryIds=" + Arrays.toString(categoryIds) +
            ", taskName=" + taskName +
            ", taskUrl=" + taskUrl +
            ", disableDND=" + disableDND +
            '}'
    }

    companion object {
        /**
         * Alarms start with an invalid id when it hasn't been saved to the database.
         */
        const val INVALID_ID: Long = -1

        const val DEFAULT_CATEGORY_ID: Long = 0

        @JvmField
        val CREATOR: Parcelable.Creator<Alarm> = object : Parcelable.Creator<Alarm> {
            override fun createFromParcel(p: Parcel): Alarm {
                return Alarm(p)
            }

            override fun newArray(size: Int): Array<Alarm?> {
                return arrayOfNulls(size)
            }
        }

        private val QUERY_COLUMNS = arrayOf(
            BaseColumns._ID,
            AlarmsColumns.YEAR,
            AlarmsColumns.MONTH,
            AlarmsColumns.DAY,
            AlarmsColumns.HOUR,
            AlarmsColumns.MINUTES,
            AlarmsColumns.DAYS_OF_WEEK,
            AlarmsColumns.ENABLED,
            AlarmSettingColumns.VIBRATE,
            AlarmSettingColumns.VIBRATION_PATTERN,
            AlarmSettingColumns.FLASH,
            AlarmSettingColumns.LABEL,
            AlarmSettingColumns.SYNC_BY_LABEL,
            AlarmSettingColumns.RINGTONE,
            AlarmsColumns.DELETE_AFTER_USE,
            AlarmSettingColumns.AUTO_SILENCE_DURATION,
            AlarmSettingColumns.SNOOZE_DURATION,
            AlarmSettingColumns.MISSED_ALARM_REPEAT_LIMIT,
            AlarmSettingColumns.CRESCENDO_DURATION,
            AlarmSettingColumns.ALARM_VOLUME,
            AlarmsColumns.MANUAL_SORT_ORDER,
            AlarmsColumns.PAUSE_START_DATE,
            AlarmsColumns.PAUSE_END_DATE,
            AlarmsColumns.BACKGROUND_IMAGE,
            AlarmsColumns.BLUR_INTENSITY,
            AlarmsColumns.MATH_HARDNESS_LEVEL,
            AlarmsColumns.LOCK,
            AlarmSettingColumns.TIMEZONE,
            AlarmsColumns.CATEGORY_IDS,
            AlarmsColumns.TASK_NAME,
            AlarmsColumns.TASK_URL,
            AlarmsColumns.DISABLE_DND
        )

        private val QUERY_ALARMS_WITH_INSTANCES_COLUMNS = arrayOf(
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + BaseColumns._ID,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmsColumns.YEAR,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmsColumns.MONTH,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmsColumns.DAY,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmsColumns.HOUR,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmsColumns.MINUTES,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmsColumns.DAYS_OF_WEEK,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmsColumns.ENABLED,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmSettingColumns.VIBRATE,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmSettingColumns.VIBRATION_PATTERN,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmSettingColumns.FLASH,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmSettingColumns.LABEL,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmSettingColumns.SYNC_BY_LABEL,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmSettingColumns.RINGTONE,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmsColumns.DELETE_AFTER_USE,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmSettingColumns.AUTO_SILENCE_DURATION,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmSettingColumns.SNOOZE_DURATION,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmSettingColumns.MISSED_ALARM_REPEAT_LIMIT,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmSettingColumns.CRESCENDO_DURATION,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmSettingColumns.ALARM_VOLUME,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmsColumns.MANUAL_SORT_ORDER,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmsColumns.PAUSE_START_DATE,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmsColumns.PAUSE_END_DATE,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmsColumns.BACKGROUND_IMAGE,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmsColumns.BLUR_INTENSITY,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmsColumns.MATH_HARDNESS_LEVEL,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmsColumns.LOCK,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmSettingColumns.TIMEZONE,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmsColumns.CATEGORY_IDS,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmsColumns.TASK_NAME,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmsColumns.TASK_URL,
            ClockDatabaseHelper.ALARMS_TABLE_NAME + "." + AlarmsColumns.DISABLE_DND,
            ClockDatabaseHelper.INSTANCES_TABLE_NAME + "." + ClockContract.InstancesColumns.ALARM_STATE,
            ClockDatabaseHelper.INSTANCES_TABLE_NAME + "." + BaseColumns._ID,
            ClockDatabaseHelper.INSTANCES_TABLE_NAME + "." + ClockContract.InstancesColumns.YEAR,
            ClockDatabaseHelper.INSTANCES_TABLE_NAME + "." + ClockContract.InstancesColumns.MONTH,
            ClockDatabaseHelper.INSTANCES_TABLE_NAME + "." + ClockContract.InstancesColumns.DAY,
            ClockDatabaseHelper.INSTANCES_TABLE_NAME + "." + ClockContract.InstancesColumns.HOUR,
            ClockDatabaseHelper.INSTANCES_TABLE_NAME + "." + ClockContract.InstancesColumns.MINUTES,
            ClockDatabaseHelper.INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.LABEL,
            ClockDatabaseHelper.INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.SYNC_BY_LABEL,
            ClockDatabaseHelper.INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.VIBRATE,
            ClockDatabaseHelper.INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.VIBRATION_PATTERN,
            ClockDatabaseHelper.INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.FLASH,
            ClockDatabaseHelper.INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.AUTO_SILENCE_DURATION,
            ClockDatabaseHelper.INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.SNOOZE_DURATION,
            ClockDatabaseHelper.INSTANCES_TABLE_NAME + "." + ClockContract.InstancesColumns.MISSED_ALARM_REPEAT_COUNT,
            ClockDatabaseHelper.INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.MISSED_ALARM_REPEAT_LIMIT,
            ClockDatabaseHelper.INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.CRESCENDO_DURATION,
            ClockDatabaseHelper.INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.ALARM_VOLUME,
            ClockDatabaseHelper.INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.TIMEZONE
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
        private const val DAYS_OF_WEEK_INDEX = 6
        private const val ENABLED_INDEX = 7
        private const val VIBRATE_INDEX = 8
        private const val VIBRATION_PATTERN_INDEX = 9
        private const val FLASH_INDEX = 10
        private const val LABEL_INDEX = 11
        private const val SYNC_BY_LABEL_INDEX = 12
        private const val RINGTONE_INDEX = 13
        private const val DELETE_AFTER_USE_INDEX = 14
        private const val AUTO_SILENCE_DURATION_INDEX = 15
        private const val SNOOZE_DURATION_INDEX = 16
        private const val MISSED_ALARM_REPEAT_LIMIT_INDEX = 17
        private const val CRESCENDO_DURATION_INDEX = 18
        private const val ALARM_VOLUME_INDEX = 19
        private const val MANUAL_SORT_ORDER_INDEX = 20
        private const val PAUSE_START_DATE_INDEX = 21
        private const val PAUSE_END_DATE_INDEX = 22
        private const val BACKGROUND_IMAGE_INDEX = 23
        private const val BLUR_INTENSITY_INDEX = 24
        private const val MATH_HARDNESS_LEVEL_INDEX = 25
        private const val LOCK_INDEX = 26
        private const val TIMEZONE_INDEX = 27
        private const val CATEGORY_ID_INDEX = 28
        private const val TASK_NAME_INDEX = 29
        private const val TASK_URL_INDEX = 30
        private const val DISABLE_DND_INDEX = 31

        private const val INSTANCE_STATE_INDEX = 32
        const val INSTANCE_ID_INDEX = 33
        const val INSTANCE_YEAR_INDEX = 34
        const val INSTANCE_MONTH_INDEX = 35
        const val INSTANCE_DAY_INDEX = 36
        const val INSTANCE_HOUR_INDEX = 37
        const val INSTANCE_MINUTE_INDEX = 38
        const val INSTANCE_LABEL_INDEX = 39
        const val INSTANCE_SYNC_BY_LABEL_INDEX = 40
        const val INSTANCE_VIBRATE_INDEX = 41
        const val INSTANCE_VIBRATION_PATTERN_INDEX = 42
        const val INSTANCE_FLASH_INDEX = 43
        const val INSTANCE_AUTO_SILENCE_DURATION_INDEX = 44
        const val INSTANCE_SNOOZE_DURATION_INDEX = 45
        const val INSTANCE_MISSED_ALARM_REPEAT_COUNT_INDEX = 46
        const val INSTANCE_MISSED_ALARM_REPEAT_LIMIT_INDEX = 47
        const val INSTANCE_CRESCENDO_DURATION_INDEX = 48
        const val INSTANCE_ALARM_VOLUME_INDEX = 49
        const val INSTANCE_TIMEZONE_INDEX = 50

        private const val COLUMN_COUNT = DISABLE_DND_INDEX + 1
        private const val ALARM_JOIN_INSTANCE_COLUMN_COUNT = INSTANCE_TIMEZONE_INDEX + 1

        @JvmStatic
        fun createIntent(context: Context, cls: Class<*>, alarmId: Long): Intent {
            return Intent(context, cls).setData(getContentUri(alarmId))
        }

        @JvmStatic
        fun getContentUri(alarmId: Long): Uri {
            return ContentUris.withAppendedId(AlarmsColumns.CONTENT_URI, alarmId)
        }

        @JvmStatic
        fun getId(contentUri: Uri): Long {
            return ContentUris.parseId(contentUri)
        }

        /**
         * Get alarm cursor loader for all alarms.
         *
         * @param context               to query the database.
         * @param areEnabledAlarmsFirst `true` if enabled alarms are placed at the top of the list; `false` otherwise.
         * @param sortingPref           the alarm sorting.
         * @return cursor loader with all the alarms.
         */
        @JvmStatic
        fun getAlarmsCursorLoader(context: Context, sortingPref: String, areEnabledAlarmsFirst: Boolean,
                                  areLockedAlarmsFirst: Boolean, isSortedByCategory: Boolean, categoryId: Long): CursorLoader {

            val sortOrder = StringBuilder()

            if (areLockedAlarmsFirst) {
                sortOrder.append(ClockDatabaseHelper.ALARMS_TABLE_NAME).append(".").append(AlarmsColumns.LOCK).append(" DESC, ")
            }

            if (areEnabledAlarmsFirst) {
                sortOrder.append(ClockDatabaseHelper.ALARMS_TABLE_NAME).append(".").append(AlarmsColumns.ENABLED).append(" DESC, ")
            }

            when (sortingPref) {
                PreferencesDefaultValues.SORT_ALARM_BY_DESCENDING_CREATION_ORDER ->
                    sortOrder.append(ClockDatabaseHelper.ALARMS_TABLE_NAME).append(".").append(BaseColumns._ID).append(" DESC")

                PreferencesDefaultValues.SORT_ALARM_BY_ASCENDING_CREATION_ORDER ->
                    sortOrder.append(ClockDatabaseHelper.ALARMS_TABLE_NAME).append(".").append(BaseColumns._ID).append(" ASC")

                PreferencesDefaultValues.SORT_ALARM_MANUALLY ->
                    sortOrder.append(ClockDatabaseHelper.ALARMS_TABLE_NAME).append(".").append(AlarmsColumns.MANUAL_SORT_ORDER).append(" ASC, ")
                        .append(ClockDatabaseHelper.ALARMS_TABLE_NAME).append(".").append(AlarmsColumns.HOUR).append(" ASC, ")
                        .append(ClockDatabaseHelper.ALARMS_TABLE_NAME).append(".").append(AlarmsColumns.MINUTES).append(" ASC, ")
                        .append(ClockDatabaseHelper.ALARMS_TABLE_NAME).append(".").append(BaseColumns._ID).append(" DESC")

                else ->
                    // Sort by alarm time
                    sortOrder.append(ClockDatabaseHelper.ALARMS_TABLE_NAME).append(".").append(AlarmsColumns.HOUR).append(" ASC, ")
                        .append(ClockDatabaseHelper.ALARMS_TABLE_NAME).append(".").append(AlarmsColumns.MINUTES).append(" ASC, ")
                        .append(ClockDatabaseHelper.ALARMS_TABLE_NAME).append(".").append(BaseColumns._ID).append(" DESC")
            }

            var selection: String? = null
            var selectionArgs: Array<String>? = null

            if (isSortedByCategory) {
                selection = AlarmsColumns.CATEGORY_IDS + " LIKE ?"
                selectionArgs = arrayOf("%," + categoryId + ",%")
            }

            return object : CursorLoader(context, AlarmsColumns.ALARMS_WITH_INSTANCES_URI, QUERY_ALARMS_WITH_INSTANCES_COLUMNS, selection, selectionArgs,
                sortOrder.toString()) {

                override fun loadInBackground(): Cursor {
                    // Prime the ringtone title cache for later access. Most alarms will refer to system ringtones.
                    DataModel.getDataModel().loadRingtoneTitles()

                    return super.loadInBackground()!!
                }
            }
        }

        /**
         * Get alarm by id.
         *
         * @param cr      provides access to the content model
         * @param alarmId for the desired alarm.
         * @return alarm if found, null otherwise
         */
        @JvmStatic
        fun getAlarm(cr: ContentResolver, alarmId: Long): Alarm? {
            cr.query(getContentUri(alarmId), QUERY_COLUMNS, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    return Alarm(cursor)
                }
            }

            return null
        }

        /**
         * Get all alarms given conditions.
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
        fun getAlarms(cr: ContentResolver, selection: String?, vararg selectionArgs: String): List<Alarm> {
            val result = LinkedList<Alarm>()
            cr.query(AlarmsColumns.CONTENT_URI, QUERY_COLUMNS, selection, selectionArgs, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    do {
                        result.add(Alarm(cursor))
                    } while (cursor.moveToNext())
                }
            }

            return result
        }

        /**
         * @return a list of enabled alarms.
         */
        @JvmStatic
        fun getEnabledAlarms(context: Context): List<Alarm> {
            val selection = String.format("%s=?", AlarmsColumns.ENABLED)
            val args = arrayOf("1")
            return getAlarms(context.contentResolver, selection, *args)
        }

        /**
         * Deletes the category from the database.
         */
        @JvmStatic
        fun deleteCategory(cr: ContentResolver, categoryId: Long) {
            val deleteUri = ContentUris.withAppendedId(ClockContract.CategoryColumns.CONTENT_URI, categoryId)
            cr.delete(deleteUri, null, null)
        }

        @JvmStatic
        fun deleteAlarm(contentResolver: ContentResolver, alarmId: Long): Boolean {
            if (alarmId == INVALID_ID) {
                return false
            }
            val deletedRows = contentResolver.delete(getContentUri(alarmId), "", null)
            return deletedRows == 1
        }

        /**
         * Retrieves all categories as a Map (ID -> Name) while preserving the sort order (ASC).
         */
        @JvmStatic
        fun getCategories(cr: ContentResolver): LinkedHashMap<Long, String> {
            val categories = LinkedHashMap<Long, String>()

            cr.query(
                ClockContract.CategoryColumns.CONTENT_URI,
                arrayOf(BaseColumns._ID, ClockContract.CategoryColumns.NAME),
                null, null,
                ClockContract.CategoryColumns.SORT_ORDER + " ASC"
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idIndex = cursor.getColumnIndexOrThrow(BaseColumns._ID)
                    val nameIndex = cursor.getColumnIndexOrThrow(ClockContract.CategoryColumns.NAME)
                    do {
                        categories.put(cursor.getLong(idIndex), cursor.getString(nameIndex))
                    } while (cursor.moveToNext())
                }
            }

            return categories
        }

        /**
         * Retrieves all alarms belonging to a specific category.
         */
        @JvmStatic
        fun getAlarmsByCategory(cr: ContentResolver, categoryId: Long): List<Alarm> {
            val selection = AlarmsColumns.CATEGORY_IDS + " LIKE ?"
            val selectionArgs = arrayOf("%," + categoryId + ",%")

            return getAlarms(cr, selection, *selectionArgs)
        }

        /**
         * Updates category IDs for a specific alarm.
         */
        @JvmStatic
        fun updateCategoryIds(cr: ContentResolver, alarmId: Long, newCategoryIds: LongArray?) {
            val values = ContentValues()
            values.put(AlarmsColumns.CATEGORY_IDS, formatCategoryIds(newCategoryIds))

            val updateUri = ContentUris.withAppendedId(AlarmsColumns.CONTENT_URI, alarmId)
            cr.update(updateUri, values, null, null)
        }

        /**
         * Converts the database string (e.g., ",0,5,") into an array [0, 5]
         */
        @JvmStatic
        fun parseCategoryIds(dbString: String?): LongArray {
            if (TextUtils.isEmpty(dbString)) {
                return longArrayOf(DEFAULT_CATEGORY_ID)
            }

            val parts = dbString!!.split(",")
            val tempList = ArrayList<Long>()

            for (part in parts) {
                if (part.isNotEmpty()) {
                    try {
                        tempList.add(java.lang.Long.parseLong(part))
                    } catch (ignored: NumberFormatException) {
                    }
                }
            }

            val result = LongArray(tempList.size)
            for (i in tempList.indices) {
                result[i] = tempList[i]
            }

            return result
        }

        /**
         * Convert the array [0, 5] into a string for the database (e.g., ",0,5,").
         */
        @JvmStatic
        fun formatCategoryIds(ids: LongArray?): String {
            if (ids == null || ids.isEmpty()) {
                return "," + DEFAULT_CATEGORY_ID + ","
            }

            val sb = StringBuilder(",")
            for (id in ids) {
                sb.append(id).append(",")
            }

            return sb.toString()
        }
    }
}
