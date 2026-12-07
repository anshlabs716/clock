/*
 * Copyright (C) 2013 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.provider

import android.net.Uri
import android.provider.BaseColumns

import com.anshlabs.clock.BuildConfig

/**
 * <p>
 * The contract between the clock provider and desk clock. Contains
 * definitions for the supported URIs and data columns.
 * </p>
 * <h3>Overview</h3>
 * <p>
 * ClockContract defines the data model of clock related information.
 * This data is stored in a number of tables:
 * </p>
 * <ul>
 * <li>The [AlarmsColumns] table holds the user created alarms</li>
 * <li>The [InstancesColumns] table holds the current state of each
 * alarm in the AlarmsColumn table.
 * </li>
 * </ul>
 */
class ClockContract private constructor() {

    /**
     * This authority is used for writing to or querying from the clock
     * provider.
     */
    companion object {
        const val AUTHORITY: String = BuildConfig.APPLICATION_ID
    }

    /**
     * Constants for tables with AlarmSettings.
     */
    // Public (was private in Java): a public sub-interface (AlarmsColumns) extends it,
    // and Kotlin forbids a public type from exposing an internal supertype.
    interface AlarmSettingColumns : BaseColumns {

        companion object {
            /**
             * True if alarm should vibrate
             * <p>Type: BOOLEAN</p>
             */
            const val VIBRATE = "vibrate"

            /**
             * Alarm vibration pattern.
             *
             * <p>Type: STRING</p>
             */
            const val VIBRATION_PATTERN = "vibrationPattern"

            /**
             * True if flash should turn on
             * <p>Type: BOOLEAN</p>
             */
            const val FLASH = "flash"

            /**
             * Alarm label.
             *
             * <p>Type: STRING</p>
             */
            const val LABEL = "label"

            /**
             * True if alarms sharing the same label should be enabled or disabled together.
             *
             * <p>Type: BOOLEAN</p>
             */
            const val SYNC_BY_LABEL = "syncByLabel"

            /**
             * Audio alert to play when alarm triggers. Null entry
             * means use system default and entry that equal
             * Uri.EMPTY.toString() means no ringtone.
             *
             * <p>Type: STRING</p>
             */
            const val RINGTONE = "ringtone"

            /**
             * Alarm auto silence duration.
             * <p>Type: INTEGER</p>
             */
            const val AUTO_SILENCE_DURATION = "autoSilenceDuration"

            /**
             * Alarm snooze duration.
             * <p>Type: INTEGER</p>
             */
            const val SNOOZE_DURATION = "snoozeDuration"

            /**
             * Missed alarm repeat limit
             * <p>Type: INTEGER</p>
             */
            const val MISSED_ALARM_REPEAT_LIMIT = "missed_alarm_repeat_limit"

            /**
             * Alarm crescendo duration.
             * <p>Type: INTEGER</p>
             */
            const val CRESCENDO_DURATION = "crescendoDuration"

            /**
             * Alarm crescendo duration.
             * <p>Type: INTEGER</p>
             */
            const val ALARM_VOLUME = "alarmVolume"

            /**
             * The alarm timezone
             * <p>Type: STRING</p>
             */
            const val TIMEZONE = "timeZone"
        }
    }

    /**
     * Constants for the Alarms table, which contains the user created alarms.
     */
    interface AlarmsColumns : AlarmSettingColumns, BaseColumns {

        companion object {
            /**
             * The content:// style URL for this table.
             */
            val CONTENT_URI: Uri = Uri.parse("content://" + ClockContract.AUTHORITY + "/alarms")

            /**
             * The content:// style URL for the alarms with instance tables, which is used to get the
             * next firing instance and the current state of an alarm.
             */
            val ALARMS_WITH_INSTANCES_URI: Uri = Uri.parse("content://" + ClockContract.AUTHORITY + "/alarms_with_instances")

            /**
             * Alarm year.
             *
             * <p>Type: INTEGER</p>
             */
            const val YEAR = "year"

            /**
             * Alarm month in year.
             *
             * <p>Type: INTEGER</p>
             */
            const val MONTH = "month"

            /**
             * Alarm day in month.
             *
             * <p>Type: INTEGER</p>
             */
            const val DAY = "day"

            /**
             * Hour in 24-hour localtime 0 - 23.
             * <p>Type: INTEGER</p>
             */
            const val HOUR = "hour"

            /**
             * Minutes in localtime 0 - 59.
             * <p>Type: INTEGER</p>
             */
            const val MINUTES = "minutes"

            /**
             * Days of the week encoded as a bit set.
             * <p>Type: INTEGER</p>
             * <p>
             * {@link com.anshlabs.clock.data.Weekdays}
             */
            const val DAYS_OF_WEEK = "daysofweek"

            /**
             * True if alarm is active.
             * <p>Type: BOOLEAN</p>
             */
            const val ENABLED = "enabled"

            /**
             * Determine if alarm is deleted after it has been used.
             * <p>Type: INTEGER</p>
             */
            const val DELETE_AFTER_USE = "delete_after_use"

            /**
             * Manuel sort order.
             * <p>Type: INTEGER</p>
             */
            const val MANUAL_SORT_ORDER = "manualSortOrder"

            /**
             * Start of the pause.
             * <p>Type: LONG</p>
             */
            const val PAUSE_START_DATE = "pauseStartDate"

            /**
             * End of the pause.
             * <p>Type: LONG</p>
             */
            const val PAUSE_END_DATE = "pauseEndDate"

            /**
             * The alarm background image
             * Type: STRING
             */
            const val BACKGROUND_IMAGE = "backgroundImage"

            /**
             * The blur intensity of the alarm background image
             * Type: INTEGER
             */
            const val BLUR_INTENSITY = "blurIntensity"

            /**
             * The math hardness level to dismiss or snooze the alarms
             * Type: STRING
             */
            const val MATH_HARDNESS_LEVEL = "mathHardnessLevel"

            /**
             * True if alarm is locked
             * <p>Type: BOOLEAN</p>
             */
            const val LOCK = "lock"

            /**
             * The categories where alarms are stored (Formatted as a comma-separated string, e.g. ",0,3,15,")
             * Type: TEXT
             */
            const val CATEGORY_IDS = "categoryIds"

            /**
             * The name of the task to be performed after dismissing/snoozing the alarm
             * Type: STRING
             */
            const val TASK_NAME = "taskName"

            /**
             * The URL of the task to be performed after dismissing/snoozing the alarm
             * Type: STRING
             */
            const val TASK_URL = "taskURL"

            /**
             * True if "Do Not Disturb" mode should be disabled.
             * <p>Type: BOOLEAN</p>
             */
            const val DISABLE_DND = "disableDND"
        }
    }

    /**
     * Constants for the Instance table, which contains the state of each alarm.
     */
    internal interface InstancesColumns : AlarmSettingColumns, BaseColumns {

        companion object {
            /**
             * The content:// style URL for this table.
             */
            val CONTENT_URI: Uri = Uri.parse("content://" + ClockContract.AUTHORITY + "/instances")

            /**
             * Alarm state when to show no notification.
             * <p>
             * Can transitions to:
             * NOTIFICATION_STATE
             */
            const val SILENT_STATE = 0

            /**
             * Alarm state to show alarm notification.
             * <p>
             * Can transitions to:
             * DISMISSED_STATE
             * FIRED_STATE
             */
            const val NOTIFICATION_STATE = 1

            /**
             * Alarm state when alarm is in snooze.
             * <p>
             * Can transitions to:
             * DISMISSED_STATE
             * FIRED_STATE
             */
            const val SNOOZE_STATE = 2

            /**
             * Alarm state when alarm is being fired.
             * <p>
             * Can transitions to:
             * DISMISSED_STATE
             * SNOOZED_STATE
             * MISSED_STATE
             */
            const val FIRED_STATE = 3

            /**
             * Alarm state when alarm has been missed.
             * <p>
             * Can transitions to:
             * DISMISSED_STATE
             */
            const val MISSED_STATE = 4

            /**
             * Alarm state when alarm is done.
             */
            const val DISMISSED_STATE = 5

            /**
             * Alarm state when alarm has been dismissed before its intended firing time.
             */
            const val PREDISMISSED_STATE = 6

            /**
             * Alarm year.
             *
             * <p>Type: INTEGER</p>
             */
            const val YEAR = "year"

            /**
             * Alarm month in year.
             *
             * <p>Type: INTEGER</p>
             */
            const val MONTH = "month"

            /**
             * Alarm day in month.
             *
             * <p>Type: INTEGER</p>
             */
            const val DAY = "day"

            /**
             * Alarm hour in 24-hour localtime 0 - 23.
             * <p>Type: INTEGER</p>
             */
            const val HOUR = "hour"

            /**
             * Alarm minutes in localtime 0 - 59
             * <p>Type: INTEGER</p>
             */
            const val MINUTES = "minutes"

            /**
             * Foreign key to Alarms table
             * <p>Type: INTEGER (long)</p>
             */
            const val ALARM_ID = "alarm_id"

            /**
             * Alarm state
             * <p>Type: INTEGER</p>
             */
            const val ALARM_STATE = "alarm_state"

            /**
             * Missed alarm repeat count
             * <p>Type: INTEGER</p>
             */
            const val MISSED_ALARM_REPEAT_COUNT = "missed_alarm_repeat_count"
        }
    }

    interface CategoryColumns : BaseColumns {

        companion object {
            /**
             * The content:// style URL for this table.
             */
            val CONTENT_URI: Uri = Uri.parse("content://" + ClockContract.AUTHORITY + "/categories")

            /**
             * The name of the category (e.g. "Work", "Study").
             *
             * <p>Type: STRING</p>
             */
            const val NAME = "name"

            /**
             * The manual sort order of the category to arrange the tabs.
             *
             * <p>Type: INTEGER</p>
             */
            const val SORT_ORDER = "sort_order"
        }
    }
}
