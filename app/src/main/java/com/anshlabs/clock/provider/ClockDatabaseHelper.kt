/*
 * Copyright (C) 2013 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.provider

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.SQLException
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.provider.BaseColumns

import com.anshlabs.clock.utils.LogUtils

import java.util.Calendar

/**
 * Helper class for opening the database from multiple providers.  Also provides
 * some common functionality.
 */
internal class ClockDatabaseHelper(context: Context?) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        createCategoriesTable(db)
        createAlarmsTable(db, ALARMS_TABLE_NAME)
        createInstanceTable(db, INSTANCES_TABLE_NAME)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, currentVersion: Int) {
        if (oldVersion < MINIMUM_SUPPORTED_VERSION) {
            throw IllegalStateException(
                "Database version too old (" + oldVersion + "). Minimum supported version is " + MINIMUM_SUPPORTED_VERSION + "."
            )
        }

        LogUtils.v("Upgrading alarms database from version %d to %d", oldVersion, currentVersion)

        // Add the ability to set an alarm on a specific date
        if (oldVersion < 16) {
            val year = Calendar.getInstance().get(Calendar.YEAR)
            val month = Calendar.getInstance().get(Calendar.MONTH)
            val day = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)

            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN year INTEGER NOT NULL DEFAULT 0;")
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN month INTEGER NOT NULL DEFAULT 0;")
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN day INTEGER NOT NULL DEFAULT 0;")

            db.execSQL("UPDATE " + ALARMS_TABLE_NAME + " SET year = " + year + ", month = " + month + ", day = " + day + ";")

            LogUtils.i("Added jear, month and day columns to alarm table for version 16 upgrade.")
        }

        // Add the ability to set the volume crescendo duration per alarm
        if (oldVersion < 17) {
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN crescendoDuration" + " INTEGER NOT NULL DEFAULT 0;")
            db.execSQL("ALTER TABLE " + INSTANCES_TABLE_NAME + " ADD COLUMN crescendoDuration" + " INTEGER NOT NULL DEFAULT 0;")

            LogUtils.i("Added crescendoDuration column for version 17 upgrade.")
        }

        // Add the ability to set the snooze duration per alarm
        if (oldVersion < 18) {
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN snoozeDuration" + " INTEGER NOT NULL DEFAULT 10;")
            db.execSQL("ALTER TABLE " + INSTANCES_TABLE_NAME + " ADD COLUMN snoozeDuration" + " INTEGER NOT NULL DEFAULT 10;")

            LogUtils.i("Added snoozeDuration column for version 18 upgrade.")
        }

        // Add the ability to set the auto silence duration per alarm
        if (oldVersion < 19) {
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN autoSilenceDuration" + " INTEGER NOT NULL DEFAULT 10;")
            db.execSQL("ALTER TABLE " + INSTANCES_TABLE_NAME + " ADD COLUMN autoSilenceDuration" + " INTEGER NOT NULL DEFAULT 10;")

            LogUtils.i("Added autoSilenceDuration column for version 19 upgrade.")
        }

        // Add the ability to set the alarm volume per alarm
        if (oldVersion < 20) {
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN alarmVolume" + " INTEGER NOT NULL DEFAULT 11;")
            db.execSQL("ALTER TABLE " + INSTANCES_TABLE_NAME + " ADD COLUMN alarmVolume" + " INTEGER NOT NULL DEFAULT 11;")

            LogUtils.i("Added alarmVolume column for version 20 upgrade.")
        }

        // Remove "Dismiss alarm when ringtone ends", "Alarm snooze action" and "Increasing volume"
        if (oldVersion < 21) {
            LogUtils.i("Copying alarms to temporary table")
            val TEMP_ALARMS_TABLE_NAME = ALARMS_TABLE_NAME + "_temp"
            val TEMP_INSTANCES_TABLE_NAME = INSTANCES_TABLE_NAME + "_temp"
            createAlarmsTable(db, TEMP_ALARMS_TABLE_NAME)
            createInstanceTable(db, TEMP_INSTANCES_TABLE_NAME)
            val OLD_TABLE_COLUMNS = arrayOf(
                BaseColumns._ID,
                ClockContract.AlarmsColumns.YEAR,
                ClockContract.AlarmsColumns.MONTH,
                ClockContract.AlarmsColumns.DAY,
                ClockContract.AlarmsColumns.HOUR,
                ClockContract.AlarmsColumns.MINUTES,
                ClockContract.AlarmsColumns.DAYS_OF_WEEK,
                ClockContract.AlarmsColumns.ENABLED,
                ClockContract.AlarmSettingColumns.VIBRATE,
                ClockContract.AlarmSettingColumns.FLASH,
                ClockContract.AlarmSettingColumns.LABEL,
                ClockContract.AlarmSettingColumns.RINGTONE,
                ClockContract.AlarmsColumns.DELETE_AFTER_USE,
                ClockContract.AlarmSettingColumns.AUTO_SILENCE_DURATION,
                ClockContract.AlarmSettingColumns.SNOOZE_DURATION,
                ClockContract.AlarmSettingColumns.CRESCENDO_DURATION,
                ClockContract.AlarmSettingColumns.ALARM_VOLUME
            )

            db.query(ALARMS_TABLE_NAME, OLD_TABLE_COLUMNS, null, null, null, null, null).use { cursor ->
                val currentTime = Calendar.getInstance()
                while (cursor.moveToNext()) {
                    val alarm = Alarm(cursor)
                    // Save new version of alarm and create alarm instance for it
                    db.insert(TEMP_ALARMS_TABLE_NAME, null, alarm.createContentValues())
                    if (alarm.enabled) {
                        val newInstance = alarm.createInstanceAfter(currentTime)
                        db.insert(TEMP_INSTANCES_TABLE_NAME, null, newInstance.createContentValues())
                    }
                }
            }
            db.execSQL("DROP TABLE IF EXISTS " + ALARMS_TABLE_NAME + ";")
            db.execSQL("DROP TABLE IF EXISTS " + INSTANCES_TABLE_NAME + ";")
            db.execSQL("ALTER TABLE " + TEMP_ALARMS_TABLE_NAME + " RENAME TO " + ALARMS_TABLE_NAME + ";")
            db.execSQL("ALTER TABLE " + TEMP_INSTANCES_TABLE_NAME + " RENAME TO " + INSTANCES_TABLE_NAME + ";")

            LogUtils.i("dismissAlarmWhenRingtoneEnds, alarmSnoozeActions and increasingVolume " +
                "columns removed for version 21 upgrade.")
        }

        if (oldVersion < 22) {
            // Convert the auto silence duration into seconds
            db.execSQL("UPDATE " + ALARMS_TABLE_NAME +
                " SET " + ClockContract.AlarmSettingColumns.AUTO_SILENCE_DURATION +
                " = " + ClockContract.AlarmSettingColumns.AUTO_SILENCE_DURATION + " * 60 " +
                "WHERE " + ClockContract.AlarmSettingColumns.AUTO_SILENCE_DURATION + " > 0")

            db.execSQL("UPDATE " + INSTANCES_TABLE_NAME +
                " SET " + ClockContract.AlarmSettingColumns.AUTO_SILENCE_DURATION +
                " = " + ClockContract.AlarmSettingColumns.AUTO_SILENCE_DURATION + " * 60 " +
                "WHERE " + ClockContract.AlarmSettingColumns.AUTO_SILENCE_DURATION + " > 0")

            // Add columns related to the “Repeat missed alarms” feature
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME
                + " ADD COLUMN " + ClockContract.AlarmSettingColumns.MISSED_ALARM_REPEAT_LIMIT
                + " INTEGER NOT NULL DEFAULT -1;")

            db.execSQL("ALTER TABLE " + INSTANCES_TABLE_NAME
                + " ADD COLUMN " + ClockContract.InstancesColumns.MISSED_ALARM_REPEAT_COUNT
                + " INTEGER NOT NULL DEFAULT 0;")

            db.execSQL("ALTER TABLE " + INSTANCES_TABLE_NAME
                + " ADD COLUMN " + ClockContract.AlarmSettingColumns.MISSED_ALARM_REPEAT_LIMIT
                + " INTEGER NOT NULL DEFAULT -1;")

            LogUtils.i("Migrating autoSilenceDuration values from minutes to seconds and " +
                "added missed_alarm_repeat_count + missed_alarm_repeat_limit columns for version 22 upgrade.")
        }

        if (oldVersion < 23) {
            // Add columns related to the "Vibration pattern" feature
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME
                + " ADD COLUMN " + ClockContract.AlarmSettingColumns.VIBRATION_PATTERN
                + " TEXT NOT NULL DEFAULT 'default';")

            db.execSQL("ALTER TABLE " + INSTANCES_TABLE_NAME
                + " ADD COLUMN " + ClockContract.AlarmSettingColumns.VIBRATION_PATTERN
                + " TEXT NOT NULL DEFAULT 'default';")

            LogUtils.i("vibrationPattern column added for version 23 upgrade.")
        }

        if (oldVersion < 24) {
            // Add columns related to the "synchronization of alarms by label" feature
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME
                + " ADD COLUMN " + ClockContract.AlarmSettingColumns.SYNC_BY_LABEL
                + " INTEGER NOT NULL DEFAULT 0;")

            db.execSQL("ALTER TABLE " + INSTANCES_TABLE_NAME
                + " ADD COLUMN " + ClockContract.AlarmSettingColumns.SYNC_BY_LABEL
                + " INTEGER NOT NULL DEFAULT 0;")

            LogUtils.i("syncByLabel column added for version 24 upgrade.")
        }

        if (oldVersion < 25) {
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME
                + " ADD COLUMN " + ClockContract.AlarmsColumns.MANUAL_SORT_ORDER
                + " INTEGER NOT NULL DEFAULT 0;")

            LogUtils.i("manualSortOrder column added for version 25 upgrade.")
        }

        if (oldVersion < 26) {
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmsColumns.PAUSE_START_DATE
                + " INTEGER NOT NULL DEFAULT 0;")

            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmsColumns.PAUSE_END_DATE
                + " INTEGER NOT NULL DEFAULT 0;")

            LogUtils.i("pauseStartDate and pauseEndDate columns added for version 26 upgrade.")
        }

        if (oldVersion < 27) {
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmsColumns.BACKGROUND_IMAGE
                + " TEXT NOT NULL DEFAULT '';")

            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmsColumns.BLUR_INTENSITY
                + " INTEGER NOT NULL DEFAULT 0;")

            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmsColumns.MATH_HARDNESS_LEVEL
                + " TEXT NOT NULL DEFAULT 'off';")

            LogUtils.i("backgroundImage + blurIntensity + mathHardnessLevel columns added for version 27 upgrade.")
        }

        if (oldVersion < 28) {
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmsColumns.LOCK
                + " INTEGER NOT NULL DEFAULT 0;")

            LogUtils.i("lock column added for version 28 upgrade.")
        }

        if (oldVersion < 29) {
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmSettingColumns.TIMEZONE + " TEXT DEFAULT '';")

            db.execSQL("ALTER TABLE " + INSTANCES_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmSettingColumns.TIMEZONE
                + " TEXT DEFAULT '';")

            LogUtils.i("timezone column added for version 29 upgrade.")
        }

        if (oldVersion < 30) {
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN " +
                ClockContract.AlarmsColumns.CATEGORY_IDS + " TEXT NOT NULL DEFAULT ',0,';")

            createCategoriesTable(db)

            LogUtils.i("categoryId column and categories table added for version 30 upgrade.")
        }

        if (oldVersion < 31) {
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmsColumns.TASK_NAME + " TEXT DEFAULT '';")
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmsColumns.TASK_URL + " TEXT DEFAULT '';")

            LogUtils.i("taskName and taskUrl columns added for version 31 upgrade.")
        }

        if (oldVersion < 32) {
            db.execSQL("ALTER TABLE " + ALARMS_TABLE_NAME + " ADD COLUMN " + ClockContract.AlarmsColumns.DISABLE_DND
                + " INTEGER NOT NULL DEFAULT 0;")

            LogUtils.i("disableDND column added for version 32 upgrade.")
        }
    }

    internal fun fixAlarmInsert(values: ContentValues?): Long {
        // Why are we doing this? Is this not a programming bug if we try to
        // insert an already used id?
        val db = writableDatabase
        db.beginTransaction()
        var rowId: Long = 0
        try {
            // Check if we are trying to re-use an existing id.
            val nonNullValues = values ?: ContentValues()
            val value = nonNullValues.get(BaseColumns._ID)
            if (value != null) {
                val id = value as Long
                if (id > -1) {
                    val columns = arrayOf(BaseColumns._ID)
                    val selection = BaseColumns._ID + " = ?"
                    val selectionArgs = arrayOf(java.lang.String.valueOf(id))
                    db.query(ALARMS_TABLE_NAME, columns, selection, selectionArgs, null, null, null).use { cursor ->
                        if (cursor.moveToFirst()) {
                            // Record exists. Remove the id so sqlite can generate a new one.
                            nonNullValues.putNull(BaseColumns._ID)
                        }
                    }
                }
            }

            rowId = db.insert(ALARMS_TABLE_NAME, ClockContract.AlarmSettingColumns.RINGTONE, nonNullValues)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        if (rowId < 0) {
            throw SQLException("Failed to insert row")
        }
        LogUtils.v("Added alarm rowId = " + rowId)

        return rowId
    }

    companion object {
        const val DATABASE_NAME = "alarms.db"
        const val ALARMS_TABLE_NAME = "alarm_templates"
        const val INSTANCES_TABLE_NAME = "alarm_instances"
        const val CATEGORIES_TABLE_NAME = "alarm_categories"

        private const val DATABASE_VERSION = 32
        private const val MINIMUM_SUPPORTED_VERSION = 15

        private fun createCategoriesTable(db: SQLiteDatabase) {
            db.execSQL("CREATE TABLE " + CATEGORIES_TABLE_NAME + " (" +
                BaseColumns._ID + " INTEGER PRIMARY KEY AUTOINCREMENT," +
                ClockContract.CategoryColumns.NAME + " TEXT NOT NULL, " +
                ClockContract.CategoryColumns.SORT_ORDER + " INTEGER NOT NULL DEFAULT 0);")

            LogUtils.i("Categories Table created")
        }

        private fun createAlarmsTable(db: SQLiteDatabase, alarmsTableName: String) {
            db.execSQL("CREATE TABLE " + alarmsTableName + " (" +
                BaseColumns._ID + " INTEGER PRIMARY KEY," +
                ClockContract.AlarmsColumns.YEAR + " INTEGER NOT NULL, " +
                ClockContract.AlarmsColumns.MONTH + " INTEGER NOT NULL, " +
                ClockContract.AlarmsColumns.DAY + " INTEGER NOT NULL, " +
                ClockContract.AlarmsColumns.HOUR + " INTEGER NOT NULL, " +
                ClockContract.AlarmsColumns.MINUTES + " INTEGER NOT NULL, " +
                ClockContract.AlarmsColumns.DAYS_OF_WEEK + " INTEGER NOT NULL, " +
                ClockContract.AlarmsColumns.ENABLED + " INTEGER NOT NULL, " +
                ClockContract.AlarmSettingColumns.VIBRATE + " INTEGER NOT NULL, " +
                ClockContract.AlarmSettingColumns.VIBRATION_PATTERN + " TEXT NOT NULL DEFAULT 'default', " +
                ClockContract.AlarmSettingColumns.FLASH + " INTEGER NOT NULL, " +
                ClockContract.AlarmSettingColumns.LABEL + " TEXT NOT NULL, " +
                ClockContract.AlarmSettingColumns.SYNC_BY_LABEL + " INTEGER NOT NULL, " +
                ClockContract.AlarmSettingColumns.RINGTONE + " TEXT, " +
                ClockContract.AlarmsColumns.DELETE_AFTER_USE + " INTEGER NOT NULL DEFAULT 0, " +
                ClockContract.AlarmSettingColumns.AUTO_SILENCE_DURATION + " INTEGER NOT NULL DEFAULT 600, " +
                ClockContract.AlarmSettingColumns.SNOOZE_DURATION + " INTEGER NOT NULL DEFAULT 10, " +
                ClockContract.AlarmSettingColumns.MISSED_ALARM_REPEAT_LIMIT + " INTEGER NOT NULL DEFAULT -1, " +
                ClockContract.AlarmSettingColumns.CRESCENDO_DURATION + " INTEGER NOT NULL DEFAULT 0, " +
                ClockContract.AlarmSettingColumns.ALARM_VOLUME + " INTEGER NOT NULL DEFAULT 5, " +
                ClockContract.AlarmsColumns.MANUAL_SORT_ORDER + " INTEGER NOT NULL DEFAULT 0, " +
                ClockContract.AlarmsColumns.PAUSE_START_DATE + " INTEGER NOT NULL DEFAULT 0, " +
                ClockContract.AlarmsColumns.PAUSE_END_DATE + " INTEGER NOT NULL DEFAULT 0, " +
                ClockContract.AlarmsColumns.BACKGROUND_IMAGE + " TEXT NOT NULL, " +
                ClockContract.AlarmsColumns.BLUR_INTENSITY + " INTEGER NOT NULL DEFAULT 0, " +
                ClockContract.AlarmsColumns.MATH_HARDNESS_LEVEL + " TEXT NOT NULL DEFAULT 'off', " +
                ClockContract.AlarmsColumns.LOCK + " INTEGER NOT NULL DEFAULT 0, " +
                ClockContract.AlarmSettingColumns.TIMEZONE + " TEXT DEFAULT '', " +
                ClockContract.AlarmsColumns.CATEGORY_IDS + " TEXT NOT NULL DEFAULT ',0,', " +
                ClockContract.AlarmsColumns.TASK_NAME + " TEXT NOT NULL DEFAULT '', " +
                ClockContract.AlarmsColumns.TASK_URL + " TEXT NOT NULL DEFAULT '', " +
                ClockContract.AlarmsColumns.DISABLE_DND + " INTEGER NOT NULL DEFAULT 0);")

            LogUtils.i("Alarms Table created")
        }

        private fun createInstanceTable(db: SQLiteDatabase, instanceTableName: String) {
            db.execSQL("CREATE TABLE " + instanceTableName + " (" +
                BaseColumns._ID + " INTEGER PRIMARY KEY," +
                ClockContract.InstancesColumns.YEAR + " INTEGER NOT NULL, " +
                ClockContract.InstancesColumns.MONTH + " INTEGER NOT NULL, " +
                ClockContract.InstancesColumns.DAY + " INTEGER NOT NULL, " +
                ClockContract.InstancesColumns.HOUR + " INTEGER NOT NULL, " +
                ClockContract.InstancesColumns.MINUTES + " INTEGER NOT NULL, " +
                ClockContract.AlarmSettingColumns.VIBRATE + " INTEGER NOT NULL, " +
                ClockContract.AlarmSettingColumns.VIBRATION_PATTERN + " TEXT NOT NULL DEFAULT 'default', " +
                ClockContract.AlarmSettingColumns.FLASH + " INTEGER NOT NULL, " +
                ClockContract.AlarmSettingColumns.LABEL + " TEXT NOT NULL, " +
                ClockContract.AlarmSettingColumns.SYNC_BY_LABEL + " INTEGER NOT NULL, " +
                ClockContract.AlarmSettingColumns.RINGTONE + " TEXT, " +
                ClockContract.InstancesColumns.ALARM_STATE + " INTEGER NOT NULL, " +
                ClockContract.AlarmSettingColumns.AUTO_SILENCE_DURATION + " INTEGER NOT NULL, " +
                ClockContract.AlarmSettingColumns.SNOOZE_DURATION + " INTEGER NOT NULL, " +
                ClockContract.InstancesColumns.MISSED_ALARM_REPEAT_COUNT + " INTEGER NOT NULL, " +
                ClockContract.AlarmSettingColumns.MISSED_ALARM_REPEAT_LIMIT + " INTEGER NOT NULL, " +
                ClockContract.AlarmSettingColumns.CRESCENDO_DURATION + " INTEGER NOT NULL, " +
                ClockContract.AlarmSettingColumns.ALARM_VOLUME + " INTEGER NOT NULL, " +
                ClockContract.AlarmSettingColumns.TIMEZONE + " TEXT DEFAULT '', " +
                ClockContract.InstancesColumns.ALARM_ID + " INTEGER REFERENCES " +
                ALARMS_TABLE_NAME + "(" + BaseColumns._ID + ") " +
                "ON UPDATE CASCADE ON DELETE CASCADE);")

            LogUtils.i("Instance table created")
        }
    }
}
