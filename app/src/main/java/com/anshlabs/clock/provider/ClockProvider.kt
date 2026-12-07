/*
 * Copyright (C) 2013 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.provider

import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.UriMatcher
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteQueryBuilder
import android.net.Uri
import android.provider.BaseColumns
import android.text.TextUtils
import android.util.ArrayMap

import com.anshlabs.clock.provider.ClockContract.AlarmSettingColumns
import com.anshlabs.clock.provider.ClockContract.AlarmsColumns
import com.anshlabs.clock.provider.ClockContract.InstancesColumns
import com.anshlabs.clock.provider.ClockDatabaseHelper.Companion.ALARMS_TABLE_NAME
import com.anshlabs.clock.provider.ClockDatabaseHelper.Companion.INSTANCES_TABLE_NAME
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.SdkUtils

import java.util.Objects

class ClockProvider : ContentProvider() {

    private lateinit var mOpenHelper: ClockDatabaseHelper

    override fun onCreate(): Boolean {
        val context = getContext()
        val storageContext: Context?
        if (SdkUtils.isAtLeastAndroid7()) {
            // All N devices have split storage areas, but we may need to
            // migrate existing database into the new device encrypted
            // storage area, which is where our data lives from now on.
            if (context != null) {
                storageContext = context.createDeviceProtectedStorageContext()
                if (!storageContext.moveDatabaseFrom(context, ClockDatabaseHelper.DATABASE_NAME)) {
                    LogUtils.wtf("Failed to migrate database: %s", ClockDatabaseHelper.DATABASE_NAME)
                }
            } else {
                LogUtils.wtf("Context is null, cannot create device protected storage context.")
                return false
            }
        } else {
            storageContext = context
        }

        mOpenHelper = ClockDatabaseHelper(storageContext)
        return true
    }

    override fun query(uri: Uri, projectionIn: Array<String>?, selection: String?, selectionArgs: Array<String>?,
                       sort: String?): Cursor? {

        val qb = SQLiteQueryBuilder()
        val db = mOpenHelper.readableDatabase

        // Generate the body of the query
        val match = sURIMatcher.match(uri)
        when (match) {
            ALARMS -> qb.setTables(ALARMS_TABLE_NAME)

            ALARMS_ID -> {
                qb.setTables(ALARMS_TABLE_NAME)
                qb.appendWhere(BaseColumns._ID + "=")
                qb.appendWhere(Objects.requireNonNull(uri.lastPathSegment)!!)
            }

            INSTANCES -> qb.setTables(INSTANCES_TABLE_NAME)

            INSTANCES_ID -> {
                qb.setTables(INSTANCES_TABLE_NAME)
                qb.appendWhere(BaseColumns._ID + "=")
                qb.appendWhere(Objects.requireNonNull(uri.lastPathSegment)!!)
            }

            ALARMS_WITH_INSTANCES -> {
                qb.setTables(ALARM_JOIN_INSTANCE_TABLE_STATEMENT)
                qb.appendWhere(ALARM_JOIN_INSTANCE_WHERE_STATEMENT)
                qb.setProjectionMap(sAlarmsWithInstancesProjection)
            }

            CATEGORIES -> qb.setTables(ClockDatabaseHelper.CATEGORIES_TABLE_NAME)

            CATEGORIES_ID -> {
                qb.setTables(ClockDatabaseHelper.CATEGORIES_TABLE_NAME)
                qb.appendWhere(BaseColumns._ID + "=")
                qb.appendWhere(Objects.requireNonNull(uri.lastPathSegment)!!)
            }
            else -> throw IllegalArgumentException("Unknown URI " + uri)
        }

        val ret = qb.query(db, projectionIn, selection, selectionArgs, null, null, sort)

        if (ret == null) {
            LogUtils.e("Alarms.query: failed")
        } else {
            ret.setNotificationUri(Objects.requireNonNull(getContext())!!.contentResolver, uri)
        }

        return ret
    }

    override fun getType(uri: Uri): String? {
        val match = sURIMatcher.match(uri)
        return when (match) {
            ALARMS -> "vnd.android.cursor.dir/alarms"
            ALARMS_ID -> "vnd.android.cursor.item/alarms"
            INSTANCES -> "vnd.android.cursor.dir/instances"
            INSTANCES_ID -> "vnd.android.cursor.item/instances"
            CATEGORIES -> "vnd.android.cursor.dir/categories"
            CATEGORIES_ID -> "vnd.android.cursor.item/categories"
            else -> throw IllegalArgumentException("Unknown URI")
        }
    }

    override fun update(uri: Uri, values: ContentValues?, where: String?, whereArgs: Array<String?>?): Int {
        var count: Int
        var id: String? = null
        val db = mOpenHelper.writableDatabase

        when (sURIMatcher.match(uri)) {
            ALARMS -> count = db.update(ALARMS_TABLE_NAME, values, where, whereArgs)

            ALARMS_ID -> {
                id = uri.lastPathSegment
                count = db.update(ALARMS_TABLE_NAME, values, BaseColumns._ID + "=" + id, null)
            }

            INSTANCES_ID -> {
                id = uri.lastPathSegment
                count = db.update(INSTANCES_TABLE_NAME, values, BaseColumns._ID + "=" + id, null)
            }

            CATEGORIES_ID -> {
                id = uri.lastPathSegment
                count = db.update(ClockDatabaseHelper.CATEGORIES_TABLE_NAME, values,
                    BaseColumns._ID + "=" + id, null)
            }

            else -> throw UnsupportedOperationException("Cannot update URI: " + uri)
        }

        LogUtils.v("*** notifyChange() id: " + id + " url " + uri)
        notifyChange(uri)
        return count
    }

    override fun insert(uri: Uri, initialValues: ContentValues?): Uri? {
        val db = mOpenHelper.writableDatabase
        val rowId = when (sURIMatcher.match(uri)) {
            ALARMS -> mOpenHelper.fixAlarmInsert(initialValues)
            INSTANCES -> db.insert(INSTANCES_TABLE_NAME, null, initialValues)
            CATEGORIES -> db.insert(ClockDatabaseHelper.CATEGORIES_TABLE_NAME, null, initialValues)
            else -> throw IllegalArgumentException("Cannot insert from URI: " + uri)
        }

        val uriResult = ContentUris.withAppendedId(uri, rowId)
        notifyChange(uriResult)
        return uriResult
    }

    override fun delete(uri: Uri, where: String?, whereArgs: Array<String?>?): Int {
        var count: Int
        var primaryKey: String?
        val db = mOpenHelper.writableDatabase
        // Local mutable copy: the Java code reassigns the `where` parameter, which Kotlin does not allow.
        var whereClause: String? = where
        when (sURIMatcher.match(uri)) {
            ALARMS -> count = db.delete(ALARMS_TABLE_NAME, whereClause, whereArgs)

            ALARMS_ID -> {
                primaryKey = uri.lastPathSegment
                if (TextUtils.isEmpty(whereClause)) {
                    whereClause = BaseColumns._ID + "=" + primaryKey
                } else {
                    whereClause = BaseColumns._ID + "=" + primaryKey + " AND (" + whereClause + ")"
                }
                count = db.delete(ALARMS_TABLE_NAME, whereClause, whereArgs)
            }

            INSTANCES -> count = db.delete(INSTANCES_TABLE_NAME, whereClause, whereArgs)

            INSTANCES_ID -> {
                primaryKey = uri.lastPathSegment
                if (TextUtils.isEmpty(whereClause)) {
                    whereClause = BaseColumns._ID + "=" + primaryKey
                } else {
                    whereClause = BaseColumns._ID + "=" + primaryKey + " AND (" + whereClause + ")"
                }
                count = db.delete(INSTANCES_TABLE_NAME, whereClause, whereArgs)
            }

            CATEGORIES -> count = db.delete(ClockDatabaseHelper.CATEGORIES_TABLE_NAME, whereClause, whereArgs)

            CATEGORIES_ID -> {
                primaryKey = uri.lastPathSegment
                if (TextUtils.isEmpty(whereClause)) {
                    whereClause = BaseColumns._ID + "=" + primaryKey
                } else {
                    whereClause = BaseColumns._ID + "=" + primaryKey + " AND (" + whereClause + ")"
                }
                count = db.delete(ClockDatabaseHelper.CATEGORIES_TABLE_NAME, whereClause, whereArgs)
            }
            else -> throw IllegalArgumentException("Cannot delete from URI: " + uri)
        }

        notifyChange(uri)

        return count
    }

    /**
     * Notify affected URIs of changes.
     */
    private fun notifyChange(uri: Uri) {
        val context = context
        if (context != null) {
            val resolver = context.contentResolver
            resolver.notifyChange(uri, null)

            val match = sURIMatcher.match(uri)
            if (match == ALARMS || match == INSTANCES || match == ALARMS_ID || match == INSTANCES_ID) {
                resolver.notifyChange(AlarmsColumns.ALARMS_WITH_INSTANCES_URI, null)
            }
        }
    }

    companion object {
        private const val ALARMS = 1
        private const val ALARMS_ID = 2
        private const val INSTANCES = 3
        private const val INSTANCES_ID = 4
        private const val ALARMS_WITH_INSTANCES = 5
        private const val CATEGORIES = 6
        private const val CATEGORIES_ID = 7

        /**
         * Projection map used by query for snoozed alarms.
         */
        private val sAlarmsWithInstancesProjection: MutableMap<String, String> = ArrayMap()
        private val ALARM_JOIN_INSTANCE_TABLE_STATEMENT =
            ALARMS_TABLE_NAME + " LEFT JOIN " + INSTANCES_TABLE_NAME + " ON (" +
                ALARMS_TABLE_NAME + "." + BaseColumns._ID + " = " + InstancesColumns.ALARM_ID + ")"
        private val ALARM_JOIN_INSTANCE_WHERE_STATEMENT =
            INSTANCES_TABLE_NAME + "." + BaseColumns._ID + " IS NULL OR " +
                INSTANCES_TABLE_NAME + "." + BaseColumns._ID + " = (" +
                "SELECT " + BaseColumns._ID +
                " FROM " + INSTANCES_TABLE_NAME +
                " WHERE " + InstancesColumns.ALARM_ID +
                " = " + ALARMS_TABLE_NAME + "." + BaseColumns._ID +
                " ORDER BY " + InstancesColumns.ALARM_STATE + ", " +
                InstancesColumns.YEAR + ", " + InstancesColumns.MONTH + ", " +
                InstancesColumns.DAY + " LIMIT 1)"
        private val sURIMatcher = UriMatcher(UriMatcher.NO_MATCH)

        init {
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + BaseColumns._ID] =
                ALARMS_TABLE_NAME + "." + BaseColumns._ID
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmsColumns.YEAR] =
                ALARMS_TABLE_NAME + "." + AlarmsColumns.YEAR
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmsColumns.MONTH] =
                ALARMS_TABLE_NAME + "." + AlarmsColumns.MONTH
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmsColumns.DAY] =
                ALARMS_TABLE_NAME + "." + AlarmsColumns.DAY
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmsColumns.HOUR] =
                ALARMS_TABLE_NAME + "." + AlarmsColumns.HOUR
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmsColumns.MINUTES] =
                ALARMS_TABLE_NAME + "." + AlarmsColumns.MINUTES
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmsColumns.DAYS_OF_WEEK] =
                ALARMS_TABLE_NAME + "." + AlarmsColumns.DAYS_OF_WEEK
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmsColumns.ENABLED] =
                ALARMS_TABLE_NAME + "." + AlarmsColumns.ENABLED
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmSettingColumns.VIBRATE] =
                ALARMS_TABLE_NAME + "." + AlarmSettingColumns.VIBRATE
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmSettingColumns.VIBRATION_PATTERN] =
                ALARMS_TABLE_NAME + "." + AlarmSettingColumns.VIBRATION_PATTERN
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmSettingColumns.FLASH] =
                ALARMS_TABLE_NAME + "." + AlarmSettingColumns.FLASH
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmSettingColumns.LABEL] =
                ALARMS_TABLE_NAME + "." + AlarmSettingColumns.LABEL
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmSettingColumns.SYNC_BY_LABEL] =
                ALARMS_TABLE_NAME + "." + AlarmSettingColumns.SYNC_BY_LABEL
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmSettingColumns.RINGTONE] =
                ALARMS_TABLE_NAME + "." + AlarmSettingColumns.RINGTONE
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmsColumns.DELETE_AFTER_USE] =
                ALARMS_TABLE_NAME + "." + AlarmsColumns.DELETE_AFTER_USE
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmSettingColumns.AUTO_SILENCE_DURATION] =
                ALARMS_TABLE_NAME + "." + AlarmSettingColumns.AUTO_SILENCE_DURATION
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmSettingColumns.SNOOZE_DURATION] =
                ALARMS_TABLE_NAME + "." + AlarmSettingColumns.SNOOZE_DURATION
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmSettingColumns.MISSED_ALARM_REPEAT_LIMIT] =
                ALARMS_TABLE_NAME + "." + AlarmSettingColumns.MISSED_ALARM_REPEAT_LIMIT
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmSettingColumns.CRESCENDO_DURATION] =
                ALARMS_TABLE_NAME + "." + AlarmSettingColumns.CRESCENDO_DURATION
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmSettingColumns.ALARM_VOLUME] =
                ALARMS_TABLE_NAME + "." + AlarmSettingColumns.ALARM_VOLUME
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmsColumns.MANUAL_SORT_ORDER] =
                ALARMS_TABLE_NAME + "." + AlarmsColumns.MANUAL_SORT_ORDER
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmsColumns.PAUSE_START_DATE] =
                ALARMS_TABLE_NAME + "." + AlarmsColumns.PAUSE_START_DATE
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmsColumns.PAUSE_END_DATE] =
                ALARMS_TABLE_NAME + "." + AlarmsColumns.PAUSE_END_DATE
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmsColumns.BACKGROUND_IMAGE] =
                ALARMS_TABLE_NAME + "." + AlarmsColumns.BACKGROUND_IMAGE
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmsColumns.BLUR_INTENSITY] =
                ALARMS_TABLE_NAME + "." + AlarmsColumns.BLUR_INTENSITY
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmsColumns.MATH_HARDNESS_LEVEL] =
                ALARMS_TABLE_NAME + "." + AlarmsColumns.MATH_HARDNESS_LEVEL
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmsColumns.LOCK] =
                ALARMS_TABLE_NAME + "." + AlarmsColumns.LOCK
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmSettingColumns.TIMEZONE] =
                ALARMS_TABLE_NAME + "." + AlarmSettingColumns.TIMEZONE
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmsColumns.CATEGORY_IDS] =
                ALARMS_TABLE_NAME + "." + AlarmsColumns.CATEGORY_IDS
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmsColumns.TASK_NAME] =
                ALARMS_TABLE_NAME + "." + AlarmsColumns.TASK_NAME
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmsColumns.TASK_URL] =
                ALARMS_TABLE_NAME + "." + AlarmsColumns.TASK_URL
            sAlarmsWithInstancesProjection[ALARMS_TABLE_NAME + "." + AlarmsColumns.DISABLE_DND] =
                ALARMS_TABLE_NAME + "." + AlarmsColumns.DISABLE_DND

            sAlarmsWithInstancesProjection[INSTANCES_TABLE_NAME + "." + InstancesColumns.ALARM_STATE] =
                INSTANCES_TABLE_NAME + "." + InstancesColumns.ALARM_STATE
            sAlarmsWithInstancesProjection[INSTANCES_TABLE_NAME + "." + BaseColumns._ID] =
                INSTANCES_TABLE_NAME + "." + BaseColumns._ID
            sAlarmsWithInstancesProjection[INSTANCES_TABLE_NAME + "." + InstancesColumns.YEAR] =
                INSTANCES_TABLE_NAME + "." + InstancesColumns.YEAR
            sAlarmsWithInstancesProjection[INSTANCES_TABLE_NAME + "." + InstancesColumns.MONTH] =
                INSTANCES_TABLE_NAME + "." + InstancesColumns.MONTH
            sAlarmsWithInstancesProjection[INSTANCES_TABLE_NAME + "." + InstancesColumns.DAY] =
                INSTANCES_TABLE_NAME + "." + InstancesColumns.DAY
            sAlarmsWithInstancesProjection[INSTANCES_TABLE_NAME + "." + InstancesColumns.HOUR] =
                INSTANCES_TABLE_NAME + "." + InstancesColumns.HOUR
            sAlarmsWithInstancesProjection[INSTANCES_TABLE_NAME + "." + InstancesColumns.MINUTES] =
                INSTANCES_TABLE_NAME + "." + InstancesColumns.MINUTES
            sAlarmsWithInstancesProjection[INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.LABEL] =
                INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.LABEL
            sAlarmsWithInstancesProjection[INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.SYNC_BY_LABEL] =
                INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.SYNC_BY_LABEL
            sAlarmsWithInstancesProjection[INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.VIBRATE] =
                INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.VIBRATE
            sAlarmsWithInstancesProjection[INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.VIBRATION_PATTERN] =
                INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.VIBRATION_PATTERN
            sAlarmsWithInstancesProjection[INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.FLASH] =
                INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.FLASH
            sAlarmsWithInstancesProjection[INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.AUTO_SILENCE_DURATION] =
                INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.AUTO_SILENCE_DURATION
            sAlarmsWithInstancesProjection[INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.SNOOZE_DURATION] =
                INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.SNOOZE_DURATION
            sAlarmsWithInstancesProjection[INSTANCES_TABLE_NAME + "." + InstancesColumns.MISSED_ALARM_REPEAT_COUNT] =
                INSTANCES_TABLE_NAME + "." + InstancesColumns.MISSED_ALARM_REPEAT_COUNT
            sAlarmsWithInstancesProjection[INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.MISSED_ALARM_REPEAT_LIMIT] =
                INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.MISSED_ALARM_REPEAT_LIMIT
            sAlarmsWithInstancesProjection[INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.CRESCENDO_DURATION] =
                INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.CRESCENDO_DURATION
            sAlarmsWithInstancesProjection[INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.ALARM_VOLUME] =
                INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.ALARM_VOLUME
            sAlarmsWithInstancesProjection[INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.TIMEZONE] =
                INSTANCES_TABLE_NAME + "." + AlarmSettingColumns.TIMEZONE
        }

        init {
            sURIMatcher.addURI(ClockContract.AUTHORITY, "alarms", ALARMS)
            sURIMatcher.addURI(ClockContract.AUTHORITY, "alarms/#", ALARMS_ID)
            sURIMatcher.addURI(ClockContract.AUTHORITY, "instances", INSTANCES)
            sURIMatcher.addURI(ClockContract.AUTHORITY, "instances/#", INSTANCES_ID)
            sURIMatcher.addURI(ClockContract.AUTHORITY, "alarms_with_instances", ALARMS_WITH_INSTANCES)
            sURIMatcher.addURI(ClockContract.AUTHORITY, "categories", CATEGORIES)
            sURIMatcher.addURI(ClockContract.AUTHORITY, "categories/#", CATEGORIES_ID)
        }
    }
}
