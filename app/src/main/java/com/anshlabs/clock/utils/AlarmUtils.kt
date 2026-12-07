/*
 * Copyright (C) 2012 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.utils

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.net.Uri
import android.text.TextUtils
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.util.TypedValue
import android.view.View
import android.widget.TextView
import android.widget.Toast

import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import androidx.annotation.VisibleForTesting
import androidx.core.view.ViewCompat

import com.anshlabs.clock.R
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.events.Events
import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.provider.AlarmInstance
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_MATH_HARDNESS_LEVEL
import com.anshlabs.clock.uicomponents.toast.CustomToast
import com.anshlabs.clock.uicomponents.toast.SnackbarManager
import com.google.android.material.snackbar.Snackbar

import java.text.SimpleDateFormat
import java.util.ArrayList
import java.util.Calendar
import java.util.Date
import java.util.Formatter
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Static utility methods for Alarms.
 */
class AlarmUtils {

    companion object {

        /**
         * Key to pass the temporary alarm hour (int) to the preview screen.
         */
        const val EXTRA_PREVIEW_HOUR = "extra_preview_hour"

        /**
         * Key to pass the temporary alarm minute (int) to the preview screen.
         */
        const val EXTRA_PREVIEW_MINUTE = "extra_preview_minute"

        /**
         * Key to pass the temporary alarm label (String) to the preview screen.
         */
        const val EXTRA_PREVIEW_LABEL = "extra_preview_label"

        /**
         * Key to pass the snooze length to the preview screen.
         */
        const val EXTRA_PREVIEW_SNOOZE_LENGTH = "extra_preview_snooze_length"

        /**
         * Key to pass the temporary ringtone URI (String) to the preview screen.
         * An empty string represents a silent ringtone.
         */
        const val EXTRA_PREVIEW_RINGTONE = "extra_preview_ringtone"

        /**
         * Key to pass the temporary vibrations to the preview screen.
         */
        const val EXTRA_PREVIEW_VIBRATE = "extra_preview_vibrate"

        /**
         * Key to pass the temporary vibration pattern to the preview screen.
         */
        const val EXTRA_PREVIEW_VIBRATION_PATTERN = "extra_preview_vibration_pattern"

        /**
         * Key to pass the temporary flash to the preview screen.
         */
        const val EXTRA_PREVIEW_FLASH = "extra_preview_flash"

        /**
         * Key to pass the temporary "Delete after use" to the preview screen.
         */
        const val EXTRA_PREVIEW_DELETE_AFTER_USE = "extra_preview_delete_after_use"

        /**
         * Key to pass the temporary background image path (String) to the preview screen.
         */
        const val EXTRA_PREVIEW_BACKGROUND_IMAGE = "extra_preview_background_image"

        /**
         * Key to pass the temporary blur intensity value (int) to the preview screen.
         */
        const val EXTRA_PREVIEW_BLUR_INTENSITY = "extra_preview_blur_intensity"

        /**
         * Key to pass the temporary math hardness level to the preview screen.
         */
        const val EXTRA_PREVIEW_MATH_HARDNESS_LEVEL = "extra_preview_math_hardness_level"

        /**
         * Intent action sent when the alarm has been either created or updated in the Clock app.
         * <p>
         * This action will display the next alarm of this app only in the clock tab and screensaver.
         */
        const val ACTION_NEXT_ALARM_CHANGED_BY_CLOCK = "com.anshlabs.clock.NEXT_ALARM_CHANGED_BY_CLOCK"

        @JvmStatic
        fun showDismissToast(context: Context, customLanguageCode: String?, accentStyle: Int,
                             font: Typeface?, alarm: Alarm, instance: AlarmInstance) {

            val localizedContext = Utils.getLocalizedContext(context, customLanguageCode)

            val timeFormat: java.text.DateFormat = android.text.format.DateFormat.getTimeFormat(localizedContext)
            timeFormat.timeZone = instance.getTimeZone()

            val time = timeFormat.format(instance.getAlarmTime().time)
            val nextTime = alarm.getNextAlarmTime(instance.getAlarmTime())
            val date = getDateFormat(localizedContext, nextTime)

            val text: String
            if (alarm.isDeleteAfterUse()) {
                text = localizedContext.getString(R.string.alarm_is_dismissed_and_deleted, time)
            } else if (alarm.daysOfWeek!!.isRepeating()) {
                text = localizedContext.getString(R.string.repetitive_alarm_is_dismissed, date)
            } else {
                text = localizedContext.getString(R.string.alarm_is_dismissed, time)
            }

            if (DataModel.getDataModel().isApplicationInForeground()) {
                CustomToast.showLongWithManager(context, accentStyle, font, text)
            } else {
                Toast.makeText(context, text, Toast.LENGTH_LONG).show()
            }
        }

        /**
         * Returns a localized string representing the given date.
         *
         * @param calendar The {@link Calendar} instance representing the date to format.
         * @return A formatted date string (e.g., "Tue, Oct 21" in en-US locale).
         */
        private fun getDateFormat(context: Context, calendar: Calendar): String {
            val locale = Utils.getLocaleFromContext(context)
            val skeleton = context.getString(R.string.full_wday_month_day_no_year)
            val simpleDateFormat = SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
            simpleDateFormat.timeZone = calendar.timeZone

            return simpleDateFormat.format(Date(calendar.timeInMillis))
        }

        /**
         * Formats the date of the given alarm into a localized string.
         * The year is automatically omitted if the alarm is scheduled for the current year.
         *
         * @param alarm The alarm containing the date to be formatted.
         * @return A localized string representing the alarm's date.
         */
        @JvmStatic
        fun formatAlarmDate(context: Context, alarm: Alarm): String {
            val timeZone = alarm.getTimeZone()
            val calendar = Calendar.getInstance(timeZone)
            val isCurrentYear = alarm.year == calendar.get(Calendar.YEAR)
            calendar.set(alarm.year, alarm.month, alarm.day)

            val locale = Utils.getLocaleFromContext(context)
            val skeleton = context.getString(if (isCurrentYear)
                R.string.full_month_day_no_year
            else
                R.string.full_month_day_with_year)

            val pattern = DateFormat.getBestDateTimePattern(locale, skeleton)

            val simpleDateFormat = SimpleDateFormat(pattern, locale)
            simpleDateFormat.timeZone = timeZone

            return simpleDateFormat.format(calendar.time)
        }

        /**
         * @return The text of the next alarm including the time zone.
         */
        @JvmStatic
        fun getNextAlarm(context: Context): String? {
            return getNextAlarm(context, true)
        }

        /**
         * @param includeTimeZoneSuffix {@code true} if the time zone suffix should be displayed, {@code fale} otherwise
         * @return The text of the next alarm and the time zone if it differs from the device's current time zone.
         */
        @JvmStatic
        fun getNextAlarm(context: Context, includeTimeZoneSuffix: Boolean): String? {
            val instance = AlarmInstance.getNextFiringAlarm(context)
            if (instance != null) {
                val alarmCalendar = Calendar.getInstance(instance.getTimeZone())
                val alarmTime = instance.getAlarmTime().timeInMillis
                alarmCalendar.timeInMillis = alarmTime
                return getFormattedTime(context, alarmCalendar, includeTimeZoneSuffix)
            }

            return null
        }

        /**
         * @return the time zone of the next alarm if it differs from the device's current time zone.
         */
        @JvmStatic
        fun getNextAlarmTimeZoneSuffix(context: Context): String {
            val instance = AlarmInstance.getNextFiringAlarm(context)
            if (instance != null) {
                val alarmCalendar = Calendar.getInstance(instance.getTimeZone())
                alarmCalendar.timeInMillis = instance.getAlarmTime().timeInMillis
                return getAlarmTimeZoneSuffix(context, alarmCalendar)
            }

            return ""
        }

        /**
         * @return The next alarm title.
         */
        @JvmStatic
        fun getNextAlarmTitle(context: Context): String? {
            val instance = AlarmInstance.getNextFiringAlarm(context)
            if (instance != null) {
                return if (instance.mLabel!!.isEmpty()) "" else instance.mLabel
            }
            return null
        }

        /**
         * Clock views can call this to refresh their alarm to the next upcoming value.
         *
         * @param clock                    The view containing the alarm elements.
         * @param isUppercase              {@code true} if the alarm text should be displayed in uppercase; {@code false} otherwise.
         * @param isScreensaver            {@code true} if the calling view is the screensaver; {@code false} otherwise.
         * @param isScreensaverDateItalic  {@code true} if the screensaver date is in italics; {@code false} otherwise.
         * @param isScreensaverAlarmItalic {@code true} if the next alarm of the screensaver is in italics; {@code false} otherwise.
         * @return True if an upcoming alarm is active and currently displayed; false otherwise.
         */
        @JvmStatic
        fun refreshAlarm(clock: View, dateSize: Int, isUppercase: Boolean, isScreensaver: Boolean,
                         isScreensaverDateItalic: Boolean, isScreensaverAlarmItalic: Boolean): Boolean {

            val context = clock.context
            val alarmInfoGroup = clock.findViewById<View>(R.id.alarm_info_group)
            val nextAlarmIconView = clock.findViewById<TextView>(R.id.nextAlarmIcon)
            val nextAlarmView = clock.findViewById<TextView>(R.id.nextAlarm)

            if (alarmInfoGroup == null || nextAlarmIconView == null || nextAlarmView == null) {
                return false
            }

            val instance = AlarmInstance.getNextFiringAlarm(context)
            if (instance == null) {
                alarmInfoGroup.visibility = View.GONE
                return false
            }

            val alarmCalendar = Calendar.getInstance(instance.getTimeZone())
            val alarmTime = instance.getAlarmTime().timeInMillis
            alarmCalendar.timeInMillis = alarmTime
            val alarmFormattedTime = if (isScreensaver)
                ScreensaverUtils.getScreensaverFormattedTime(context, alarmCalendar, isScreensaverDateItalic, isScreensaverAlarmItalic)
            else
                getFormattedTime(context, alarmCalendar)

            if (TextUtils.isEmpty(alarmFormattedTime)) {
                alarmInfoGroup.visibility = View.GONE
                return false
            } else {
                val description = context.getString(R.string.next_alarm_description, alarmFormattedTime)
                val nextAlarmText: CharSequence = " " + alarmFormattedTime + " "

                nextAlarmView.isAllCaps = isUppercase
                nextAlarmView.text = nextAlarmText
                nextAlarmView.setTextSize(TypedValue.COMPLEX_UNIT_SP, dateSize.toFloat())
                nextAlarmView.contentDescription = description

                nextAlarmIconView.setTextSize(TypedValue.COMPLEX_UNIT_SP, dateSize * 1.4f)

                alarmInfoGroup.visibility = View.VISIBLE
                return true
            }
        }

        /**
         * Applies a custom bold font to the next alarm.
         */
        @JvmStatic
        fun applyBoldNextAlarmTypeface(clock: View, boldTypeface: Typeface) {
            val nextAlarm = clock.findViewById<TextView>(R.id.nextAlarm)

            if (nextAlarm == null) {
                return
            }

            nextAlarm.typeface = boldTypeface
        }

        /**
         * Returns a human‑readable string representing the time of the next alarm including the time zone
         * if it differs from the device's current time zone.
         *
         * @return a formatted string describing when the alarm will ring including the time zone
         */
        @JvmStatic
        fun getFormattedTime(context: Context, alarmTime: Calendar): String {
            return getFormattedTime(context, alarmTime, true)
        }

        /**
         * Returns a human‑readable string representing the time of the next alarm.
         * <p>
         * The returned text adapts to the user's 12/24‑hour preference and includes
         * contextual prefixes such as "Today" or "Tomorrow" when appropriate.
         * For alarms scheduled further in the future, the formatted output expands
         * to include the weekday or full date depending on the distance in days.
         *
         * @param context               the context used to access locale and time format settings
         * @param alarmTime             the time of the next scheduled alarm
         * @param includeTimeZoneSuffix {@code true} if the time zone suffix should be displayed, {@code fale} otherwise
         * @return a formatted string describing when the alarm will ring
         */
        @JvmStatic
        fun getFormattedTime(context: Context, alarmTime: Calendar, includeTimeZoneSuffix: Boolean): String {
            val timeZone = alarmTime.timeZone
            val now = Calendar.getInstance(timeZone)
            val today = now.clone() as Calendar
            val tomorrow = now.clone() as Calendar
            tomorrow.add(Calendar.DAY_OF_YEAR, 1)

            val is24HourFormat = DateFormat.is24HourFormat(context)
            val locale = Utils.getLocaleFromContext(context)

            var prefix = ""
            var skeleton: String

            if (isSameDayAndTimeZone(alarmTime, today)) {
                prefix = context.getString(R.string.alarm_today) + " "
                skeleton = context.getString(if (is24HourFormat) R.string.time_24_hour else R.string.time_12_hour)
            } else if (isSameDayAndTimeZone(alarmTime, tomorrow)) {
                prefix = context.getString(R.string.alarm_tomorrow) + " "
                skeleton = context.getString(if (is24HourFormat) R.string.time_24_hour else R.string.time_12_hour)
            } else {
                // Beyond tomorrow: show day or full date if distant
                val todayMidnight = now.clone() as Calendar
                todayMidnight.set(Calendar.HOUR_OF_DAY, 0)
                todayMidnight.set(Calendar.MINUTE, 0)
                todayMidnight.set(Calendar.SECOND, 0)
                todayMidnight.set(Calendar.MILLISECOND, 0)

                val targetMidnight = alarmTime.clone() as Calendar
                targetMidnight.set(Calendar.HOUR_OF_DAY, 0)
                targetMidnight.set(Calendar.MINUTE, 0)
                targetMidnight.set(Calendar.SECOND, 0)
                targetMidnight.set(Calendar.MILLISECOND, 0)

                val diffInMillis = targetMidnight.timeInMillis - todayMidnight.timeInMillis
                val diffInDays = Math.round(diffInMillis.toDouble() / (24 * 60 * 60 * 1000))

                if (diffInDays >= 6) {
                    val isDifferentYear = now.get(Calendar.YEAR) != alarmTime.get(Calendar.YEAR)
                    skeleton = context.getString(getFullDateSkeletonResId(is24HourFormat, isDifferentYear))
                } else {
                    // e.g., "Wed 20:30"
                    skeleton = context.getString(if (is24HourFormat) R.string.abbrev_wday_24_hour else R.string.abbrev_wday_12_hour)
                }
            }

            val pattern = DateFormat.getBestDateTimePattern(locale, skeleton)
            val simpleDateFormat = SimpleDateFormat(pattern, locale)
            simpleDateFormat.timeZone = timeZone

            var timeZoneSuffix = ""
            if (includeTimeZoneSuffix) {
                val rawSuffix = getAlarmTimeZoneSuffix(context, alarmTime)
                if (!TextUtils.isEmpty(rawSuffix)) {
                    timeZoneSuffix = rawSuffix
                }
            }

            val formattedTime = prefix + simpleDateFormat.format(alarmTime.time) + timeZoneSuffix

            return FormattedTextUtils.capitalizeFirstLetter(formattedTime, locale)
        }

        /**
         * Helper method to determine the correct string resource ID for a full date skeleton.
         */
        @StringRes
        private fun getFullDateSkeletonResId(is24HourFormat: Boolean, isDifferentYear: Boolean): Int {
            return if (isDifferentYear) {
                if (is24HourFormat)
                    R.string.abbrev_wday_month_day_with_year_24_hour
                else
                    R.string.abbrev_wday_month_day_with_year_12_hour
            } else {
                if (is24HourFormat)
                    R.string.abbrev_wday_month_day_no_year_24_hour
                else
                    R.string.abbrev_wday_month_day_no_year_12_hour
            }
        }

        /**
         * Returns the alarm's time zone suffix (e.g., "UTC+9:00") only if it differs from the device's current time zone.
         *
         * @return The formatted suffix, or an empty string if the time zones are identical.
         */
        @JvmStatic
        fun getAlarmTimeZoneSuffix(context: Context, alarmTime: Calendar): String {
            val timeZone = alarmTime.timeZone
            val defaultTimeZone = TimeZone.getDefault()

            val timeInMillis = alarmTime.timeInMillis
            val alarmOffset = timeZone.getOffset(timeInMillis)
            val defaultOffset = defaultTimeZone.getOffset(timeInMillis)

            if (alarmOffset == defaultOffset) {
                return ""
            }

            val absoluteOffset = Math.abs(alarmOffset)
            val hour = (absoluteOffset / (1000 * 60 * 60)).toLong()
            val minute = ((absoluteOffset / (1000 * 60)) % 60).toLong()
            val sign = if (alarmOffset < 0) '-' else '+'

            val locale = Utils.getLocaleFromContext(context)
            val shortName = String.format(locale, "UTC%c%d:%02d", sign, hour, minute)

            return " (" + shortName + ")"
        }

        /**
         * Formats the start and end dates of a pause into a readable, localized string.
         *
         * @param context     The context used to access formatting resources.
         * @param startMillis The start date of the pause in milliseconds (UTC).
         * @param endMillis   The end date of the pause in milliseconds (UTC).
         * @return A formatted date range string with the first letter capitalized, or an empty string if the provided dates are invalid.
         */
        @JvmStatic
        fun formatPauseDateRange(context: Context, startMillis: Long, endMillis: Long): String {
            if (startMillis <= 0 || endMillis <= 0) {
                return ""
            }

            // FORMAT_SHOW_DATE : Displays the day and month (and the year if it is a different year than the current one).
            // FORMAT_ABBREV_MONTH : Displays "Dec" instead of "December" to save space.
            val flags = DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_MONTH

            // The MaterialDatePicker returns the end date as 00:00:00.
            // To ensure that DateUtils includes this last day in the display, we artificially shift this date to
            // the very end of the day (11:59:59 p.m.).
            val adjustedEndMillis = getEndOfDayMillis(endMillis)

            val locale = Utils.getLocaleFromContext(context)
            val formatter = Formatter(StringBuilder(), locale)
            val dateRange = DateUtils.formatDateRange(context, formatter, startMillis, adjustedEndMillis, flags, "UTC").toString()

            return FormattedTextUtils.capitalizeFirstLetter(dateRange, locale)
        }

        /**
         * Shifts a timestamp to the very end of the day (11:59:59 PM).
         */
        @JvmStatic
        fun getEndOfDayMillis(timeMillis: Long): Long {
            return timeMillis + TimeUnit.DAYS.toMillis(1) - 1
        }

        /**
         * Checks whether the end date of a pause has completely passed.
         */
        @JvmStatic
        fun isPauseExpired(endMillis: Long): Boolean {
            if (endMillis <= 0) {
                return false
            }
            return System.currentTimeMillis() > getEndOfDayMillis(endMillis)
        }

        /**
         * Checks if two Calendar instances represent the same calendar day, taking into account their
         * respective time zones.
         * <p>
         * This method returns false if the two calendars use different time zones, even if the year
         * and day of year fields are numerically equal.</p>
         *
         * @param cal1 the first calendar instance
         * @param cal2 the second calendar instance
         * @return {@code true} if both calendars are in the same time zone and represent the same day;
         * {@code false} otherwise.
         */
        @JvmStatic
        fun isSameDayAndTimeZone(cal1: Calendar, cal2: Calendar): Boolean {
            // Normalize both calendars to their respective time zones
            if (cal1.timeZone != cal2.timeZone) {
                return false
            }

            return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) && cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR)
        }

        @JvmStatic
        fun getFormattedTime(context: Context, timeInMillis: Long): String {
            val c = Calendar.getInstance()
            c.timeInMillis = timeInMillis
            return getFormattedTime(context, c)
        }

        @JvmStatic
        fun formatElapsedTimeUntilAlarm(context: Context, delta: Long): String {
            return formatTimeRemaining(context, delta, R.array.alarm_set)
        }

        @JvmStatic
        fun formatTimeRemainingUntilNextAlarm(context: Context, delta: Long): String {
            return formatTimeRemaining(context, delta, R.array.time_remaining_until_next_alarm_set)
        }

        @VisibleForTesting
        private fun formatTimeRemaining(context: Context, delta: Long, @ArrayRes arrayResId: Int): String {
            val formats = context.resources.getStringArray(arrayResId)

            if (delta < DateUtils.MINUTE_IN_MILLIS) {
                return formats[0]
            }

            var delta = delta
            val remainder = delta % DateUtils.MINUTE_IN_MILLIS
            delta += if (remainder == 0L) 0 else (DateUtils.MINUTE_IN_MILLIS - remainder)

            val days = delta / (1000 * 60 * 60 * 24)
            var remainingMillis = delta % (1000 * 60 * 60 * 24)

            val hours = remainingMillis / (1000 * 60 * 60)
            remainingMillis %= (1000 * 60 * 60)

            val minutes = remainingMillis / (1000 * 60)

            val daySeq = FormattedTextUtils.getNumberFormattedQuantityString(context, R.plurals.days, days.toInt())
            val hourSeq = FormattedTextUtils.getNumberFormattedQuantityString(context, R.plurals.hours, hours.toInt())
            val minSeq = FormattedTextUtils.getNumberFormattedQuantityString(context, R.plurals.minutes, minutes.toInt())

            val showDays = days > 0
            val showHours = hours > 0
            val showMinutes = minutes > 0

            val index = (if (showDays) 1 else 0) or (if (showHours) 2 else 0) or (if (showMinutes) 4 else 0)

            return String.format(formats[index], daySeq, hourSeq, minSeq)
        }

        /**
         * Formats a snooze duration in minutes into a readable text string containing days, hours, and minutes.
         *
         * @param context        The context used to access string resources.
         * @param duration       The total snooze duration in minutes.
         * @param useShortFormat {@code true} to use abbreviated time units (e.g., "1 d 2 hr"),
         *                       {@code false} to use full words (e.g., "1 day 2 hours").
         * @return A localized string representing the formatted snooze duration.
         */
        @JvmStatic
        fun getSnoozeText(context: Context, duration: Int, useShortFormat: Boolean): String {
            val d = duration / 1440
            val h = (duration % 1440) / 60
            val m = duration % 60

            val parts = ArrayList<String>()

            if (d > 0) {
                parts.add(context.resources.getQuantityString(if (useShortFormat) R.plurals.days_short else R.plurals.days, d, d))
            }

            if (h > 0) {
                parts.add(context.resources.getQuantityString(if (useShortFormat) R.plurals.hours_short else R.plurals.hours, h, h))
            }

            if (m > 0) {
                parts.add(context.resources.getQuantityString(if (useShortFormat) R.plurals.minutes_short else R.plurals.minutes, m, m))
            }

            if (parts.isEmpty()) {
                return context.resources.getQuantityString(if (useShortFormat) R.plurals.minutes_short else R.plurals.minutes, 0, 0)
            }

            return TextUtils.join(" ", parts)
        }

        @JvmStatic
        fun popAlarmSetToast(context: Context, accentStyle: Int, font: Typeface?, alarmTime: Long) {
            val alarmTimeDelta = alarmTime - System.currentTimeMillis()
            val text = formatElapsedTimeUntilAlarm(context, alarmTimeDelta)
            CustomToast.showLongWithManager(context, accentStyle, font, text)
        }

        @JvmStatic
        fun popAlarmSetSnackbar(snackbarAnchor: View, font: Typeface, alarmTime: Long) {
            val alarmTimeDelta = alarmTime - System.currentTimeMillis()
            val text = formatElapsedTimeUntilAlarm(snackbarAnchor.context, alarmTimeDelta)
            SnackbarManager.show(Snackbar.make(snackbarAnchor, text, Snackbar.LENGTH_SHORT), font)
            ViewCompat.setStateDescription(snackbarAnchor, text)
        }

        /**
         * @return the math hardness level that applies to the given alarm: the global level when
         * per-alarm levels are disabled (or the alarm is unknown), otherwise the alarm's own level.
         */
        @JvmStatic
        fun getEffectiveMathHardnessLevel(alarm: Alarm?, mathHardnessLevel: String,
                                          isPerAlarmMathHardnessLevelDisabled: Boolean): String {

            return if (isPerAlarmMathHardnessLevelDisabled || alarm == null) mathHardnessLevel else alarm.mathHardnessLevel!!
        }

        /**
         * @return {@code true} if a math challenge must be solved to snooze or dismiss the given alarm.
         */
        @JvmStatic
        fun hasMathMission(alarm: Alarm?, mathHardnessLevel: String,
                           isPerAlarmMathHardnessLevelDisabled: Boolean): Boolean {

            return DEFAULT_MATH_HARDNESS_LEVEL != getEffectiveMathHardnessLevel(
                alarm, mathHardnessLevel, isPerAlarmMathHardnessLevelDisabled)
        }

        /**
         * @return {@code true} if a math challenge must be solved to snooze or dismiss the given alarm instance.
         */
        @JvmStatic
        fun hasMathMission(context: Context, instance: AlarmInstance?, mathHardnessLevel: String,
                           isPerAlarmMathHardnessLevelDisabled: Boolean): Boolean {

            val alarm = if (instance == null || instance.mAlarmId == null) null
            else Alarm.getAlarm(context.contentResolver, instance.mAlarmId!!)

            return hasMathMission(alarm, mathHardnessLevel, isPerAlarmMathHardnessLevelDisabled)
        }

        /**
         * Opens the website or launches the application associated with the alarm's task.
         *
         * <p>Does nothing if the task URL is empty, if the application is not installed,
         * or if the device is currently locked.</p>
         *
         * @param context the context used to start the activity
         * @param alarm   the alarm containing the task URL or application package name
         */
        @JvmStatic
        fun launchTask(context: Context, alarm: Alarm?) {
            if (alarm == null || TextUtils.isEmpty(alarm.taskUrl) || !DeviceUtils.isUserUnlocked(context)) {
                return
            }

            val url = alarm.taskUrl!!.trim()

            try {
                if (url.startsWith("app://")) {
                    val packageName = url.substring(6)
                    val pm = context.packageManager
                    val launchIntent = pm.getLaunchIntentForPackage(packageName)

                    if (launchIntent != null) {
                        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(launchIntent)
                        Events.sendAlarmEvent(R.string.action_launch_alarm_app, R.string.label_deskclock)
                    } else {
                        LogUtils.e("Application not found: " + packageName)
                    }
                } else {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                    Events.sendAlarmEvent(R.string.action_launch_alarm_task, R.string.label_deskclock)
                }
            } catch (e: ActivityNotFoundException) {
                LogUtils.e("No application can open this: " + url, e)
            } catch (e: Exception) {
                LogUtils.e("Unexpected error", e)
            }
        }
    }
}
