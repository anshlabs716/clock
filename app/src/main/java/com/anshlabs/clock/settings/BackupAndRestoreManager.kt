/*
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.anshlabs.clock.settings

import android.annotation.SuppressLint
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.SharedPreferences
import android.media.AudioManager
import android.media.RingtoneManager
import android.net.Uri
import android.provider.BaseColumns
import android.provider.MediaStore
import android.text.TextUtils

import com.anshlabs.clock.BuildConfig
import com.anshlabs.clock.R
import com.anshlabs.clock.alarms.AlarmStateManager
import com.anshlabs.clock.data.CustomRingtoneDAO
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.data.Timer
import com.anshlabs.clock.data.TimerDAO
import com.anshlabs.clock.data.Weekdays
import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.provider.AlarmInstance
import com.anshlabs.clock.provider.ClockContract
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_ALARM_BACKGROUND_IMAGE
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_BLUR_INTENSITY
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_MATH_HARDNESS_LEVEL
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_BACKGROUND_IMAGE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ALARM_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DEFAULT_ALARM_RINGTONE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_DIGITAL_CLOCK_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_ESSENTIAL_PERMISSIONS_GRANTED
import com.anshlabs.clock.settings.PreferencesKeys.KEY_GENERAL_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_BACKGROUND_IMAGE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SCREENSAVER_DIGITAL_CLOCK_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_SW_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_BACKGROUND_IMAGE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_DURATION_FONT
import com.anshlabs.clock.settings.PreferencesKeys.KEY_TIMER_RINGTONE
import com.anshlabs.clock.settings.PreferencesKeys.KEY_VISIBLE_TABS
import com.anshlabs.clock.utils.AlarmUtils
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.RingtoneUtils
import com.anshlabs.clock.utils.Utils

import android.media.AudioManager.STREAM_ALARM
import com.anshlabs.clock.data.SettingsDAO.Companion.KEY_SELECTED_ALARM_RINGTONE_URI

import org.json.JSONArray
import org.json.JSONObject

import java.io.BufferedReader
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.ArrayList
import java.util.Calendar
import java.util.Collections
import java.util.Date
import java.util.HashMap
import java.util.Locale
import java.util.TimeZone

/**
 * This class lists all settings that can be backed up or restored.
 */
class BackupAndRestoreManager {

    companion object {

        @JvmField
        var isRestoringBackupOrIsResettingApp = false

        @JvmField
        var appNeedsRestart = false

        /**
         * Read and export values in SharedPreferences to a file.
         */
        @JvmStatic
        fun settingsToJsonStream(context: Context, prefs: SharedPreferences, settings: Map<String, Any?>,
                                 out: OutputStream) {

            val booleans: MutableMap<String, Boolean> = HashMap()
            val strings: MutableMap<String, String> = HashMap()
            val ints: MutableMap<String, Int> = HashMap()
            val longs: MutableMap<String, Long> = HashMap()
            val timerIds = prefs.getStringSet(TimerDAO.TIMER_IDS, Collections.emptySet())
            val visibleTabs = SettingsDAO.getVisibleTabs(prefs)

            for (entry in settings.entries) {
                if (entry.key != null) {
                    val key = entry.key
                    // Exclude keys from custom ringtones and the selected alarm ringtone as this causes bugs when restoring.
                    // Also, exclude keys related to images and fonts from the JSON backup. The physical files for these preferences are saved
                    // directly within the ZIP archive.
                    // Finally, exclude the essential permissions key, as it reflects the current system state and should not be saved,
                    // restored, or reset like other preferences.
                    if (key == CustomRingtoneDAO.RINGTONE_IDS
                        || key == KEY_GENERAL_FONT
                        || key.startsWith(CustomRingtoneDAO.RINGTONE_URI)
                        || key == CustomRingtoneDAO.NEXT_RINGTONE_ID
                        || key.startsWith(CustomRingtoneDAO.RINGTONE_TITLE)
                        || key == KEY_SELECTED_ALARM_RINGTONE_URI
                        || key == KEY_ALARM_FONT
                        || key == KEY_ALARM_BACKGROUND_IMAGE
                        || key == KEY_TIMER_DURATION_FONT
                        || key == KEY_TIMER_BACKGROUND_IMAGE
                        || key == KEY_SW_FONT
                        || key == KEY_DIGITAL_CLOCK_FONT
                        || key == KEY_SCREENSAVER_DIGITAL_CLOCK_FONT
                        || key == KEY_SCREENSAVER_BACKGROUND_IMAGE
                        || key == KEY_ESSENTIAL_PERMISSIONS_GRANTED) {
                        continue
                    }

                    if (entry.value is Boolean) {
                        booleans[entry.key] = prefs.getBoolean(entry.key, entry.value as Boolean)
                    } else if (entry.value is String) {
                        // Exclude these keys if the URI does not match a system ringtone
                        if (isRingtoneKey(key)) {
                            val value = prefs.getString(key, entry.value as String)
                            val uri = Uri.parse(value)
                            if (!RingtoneUtils.isSystemRingtone(uri)) {
                                continue
                            }
                        }

                        strings[entry.key] = prefs.getString(entry.key, entry.value as String)!!
                    } else if (entry.value is Int) {
                        var value = prefs.getInt(entry.key, entry.value as Int)
                        // Always save the timers in the Reset state
                        if (key.startsWith(TimerDAO.STATE)) {
                            value = Timer.State.RESET.getValue()
                        }

                        ints[entry.key] = value
                    } else if (entry.value is Long) {
                        longs[entry.key] = prefs.getLong(entry.key, entry.value as Long)
                    }
                }
            }

            val jsonObject = JSONObject()

            // Header
            val header = JSONObject()

            header.put("packageName", context.packageName)
            header.put("versionName", BuildConfig.VERSION_NAME)
            header.put("versionCode", BuildConfig.VERSION_CODE)

            val jsonDateFormat = SimpleDateFormat("yyyy_MM_dd_HH-mm-ss", Locale.US)
            header.put("backupDate", jsonDateFormat.format(Date()))

            jsonObject.put("Header", header)

            // Convert the Map of booleans to a JSONObject
            jsonObject.put("Boolean settings", convertMapToJsonObject(booleans))

            // Convert the Map of strings to a JSONObject
            jsonObject.put("String settings", convertMapToJsonObject(strings))

            // Convert the Map of integers to a JSONObject
            jsonObject.put("Integer settings", convertMapToJsonObject(ints))

            // Convert the Map of longs to a JSONObject
            jsonObject.put("Long settings", convertMapToJsonObject(longs))

            // Convert the Map of visible tabs to a JSONArray
            jsonObject.put("Visible tabs", JSONArray(visibleTabs))

            // Convert the Map of timers IDs to a JSONArray
            jsonObject.put("Timers IDs", JSONArray(timerIds))

            // Convert the alarms to a JSONArray
            val alarmsArray = JSONArray()
            val alarmsWithDateArray = JSONArray()
            val categoriesArray = JSONArray()

            context.contentResolver.query(
                ClockContract.CategoryColumns.CONTENT_URI,
                arrayOf(BaseColumns._ID, ClockContract.CategoryColumns.NAME),
                null, null, ClockContract.CategoryColumns.SORT_ORDER + " ASC"
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idIndex = cursor.getColumnIndexOrThrow(BaseColumns._ID)
                    val nameIndex = cursor.getColumnIndexOrThrow(ClockContract.CategoryColumns.NAME)
                    do {
                        val categoryObject = JSONObject()
                        categoryObject.put("id", cursor.getLong(idIndex))
                        categoryObject.put("name", cursor.getString(nameIndex))
                        categoriesArray.put(categoryObject)
                    } while (cursor.moveToNext())
                }
            }

            jsonObject.put("Alarm categories", categoriesArray)

            val alarms: List<Alarm> = Alarm.getAlarms(context.contentResolver, null)
            for (alarm in alarms) {
                val alarmObject = JSONObject()

                alarmObject.put("id", alarm.id)
                alarmObject.put("enabled", alarm.enabled)
                alarmObject.put("hour", alarm.hour)
                alarmObject.put("minutes", alarm.minutes)
                alarmObject.put("vibrate", alarm.vibrate)
                alarmObject.put("vibrationPattern", alarm.vibrationPattern)
                alarmObject.put("flash", alarm.flash)
                alarmObject.put("daysOfWeek", alarm.daysOfWeek!!.getBits())
                alarmObject.put("label", alarm.label)
                alarmObject.put("syncByLabel", alarm.syncByLabel)
                alarmObject.put("alert", alarm.alert)
                alarmObject.put("deleteAfterUse", alarm.deleteAfterUse)
                alarmObject.put("autoSilenceDuration", alarm.autoSilenceDuration)
                alarmObject.put("snoozeDuration", alarm.snoozeDuration)
                alarmObject.put("missedAlarmRepeatLimit", alarm.missedAlarmRepeatLimit)
                alarmObject.put("crescendoDuration", alarm.crescendoDuration)
                alarmObject.put("alarmVolume", alarm.alarmVolume)
                alarmObject.put("manualSortOrder", alarm.manualSortOrder)
                alarmObject.put("pauseStartDate", alarm.pauseStartDate)
                alarmObject.put("pauseEndDate", alarm.pauseEndDate)
                alarmObject.put("backgroundImage", alarm.backgroundImage)
                alarmObject.put("blurIntensity", alarm.blurIntensity)
                alarmObject.put("mathHardnessLevel", alarm.mathHardnessLevel)
                alarmObject.put("lock", alarm.lock)
                alarmObject.put("timeZone", alarm.timeZone)
                alarmObject.put("taskName", alarm.taskName)
                alarmObject.put("taskUrl", alarm.taskUrl)
                alarmObject.put("disableDND", alarm.disableDND)

                val categoryIdsArray = JSONArray()
                if (alarm.categoryIds != null) {
                    for (id in alarm.categoryIds!!) {
                        categoryIdsArray.put(id)
                    }
                } else {
                    categoryIdsArray.put(Alarm.DEFAULT_CATEGORY_ID)
                }
                alarmObject.put("categoryIds", categoryIdsArray)

                if (alarm.daysOfWeek!!.isRepeating() || !alarm.isSpecifiedDate()) {
                    alarmsArray.put(alarmObject)
                } else {
                    alarmObject.put("year", alarm.year)
                    alarmObject.put("month", alarm.month)
                    alarmObject.put("day", alarm.day)

                    alarmsWithDateArray.put(alarmObject)
                }
            }

            jsonObject.put("Alarms", alarmsArray)

            jsonObject.put("Alarms with specified date", alarmsWithDateArray)

            out.write(jsonObject.toString(4).toByteArray(StandardCharsets.UTF_8))

            out.flush()
        }

        /**
         * Helper method to convert a Map to JSONObject.
         */
        private fun convertMapToJsonObject(map: Map<String, Any>): JSONObject {
            val jsonObject = JSONObject()
            for (entry in map.entries) {
                val value = entry.value
                if (value is Boolean) {
                    jsonObject.put(entry.key, value)
                } else if (value is String) {
                    jsonObject.put(entry.key, value)
                } else if (value is Int) {
                    jsonObject.put(entry.key, value)
                } else if (value is Long) {
                    jsonObject.put(entry.key, value)
                } else if (value is Set<*>) {
                    if (!value.isEmpty() && value.iterator().next() is String) {
                        jsonObject.put(entry.key, JSONArray(value))
                    } else {
                        LogUtils.w("Expected Set<String>, but got: " + value.javaClass.name)
                    }
                }
            }
            return jsonObject
        }

        /**
         * Read and apply values to restore in SharedPreferences.
         */
        @SuppressLint("ApplySharedPref")
        @JvmStatic
        fun readJson(context: Context, prefs: SharedPreferences, inputStream: InputStream) {

            val editor = prefs.edit()

            // Exclude keys corresponding to custom ringtones and the selected alarm ringtone, as this causes bugs for alarms.
            // Next, exclude keys related to images and fonts because they are not stored in the JSON. They will be updated dynamically later
            // if the corresponding files are found in the ZIP archive.
            // Finally, exclude the essential permissions key, as it reflects the current system state and should not be saved, restored,
            // or reset like other preferences.
            for (entry in prefs.getAll().entries) {
                val key = entry.key

                if (key != KEY_GENERAL_FONT
                    && !key.startsWith(CustomRingtoneDAO.RINGTONE_URI)
                    && key != CustomRingtoneDAO.RINGTONE_IDS
                    && key != CustomRingtoneDAO.NEXT_RINGTONE_ID
                    && !key.startsWith(CustomRingtoneDAO.RINGTONE_TITLE)
                    && key != KEY_SELECTED_ALARM_RINGTONE_URI
                    && key != KEY_ALARM_FONT
                    && key != KEY_ALARM_BACKGROUND_IMAGE
                    && key != KEY_TIMER_DURATION_FONT
                    && key != KEY_TIMER_BACKGROUND_IMAGE
                    && key != KEY_SW_FONT
                    && key != KEY_DIGITAL_CLOCK_FONT
                    && key != KEY_SCREENSAVER_DIGITAL_CLOCK_FONT
                    && key != KEY_SCREENSAVER_BACKGROUND_IMAGE
                    && key != KEY_ESSENTIAL_PERMISSIONS_GRANTED
                ) {
                    editor.remove(key)
                }
            }

            val reader = BufferedReader(InputStreamReader(inputStream, StandardCharsets.UTF_8))
            val jsonBuilder = StringBuilder()
            var line: String?

            while (reader.readLine().also { line = it } != null) {
                jsonBuilder.append(line)
            }

            val jsonObject = JSONObject(jsonBuilder.toString())

            val booleans = jsonObject.getJSONObject("Boolean settings")
            val booleansKeys = booleans.keys()
            while (booleansKeys.hasNext()) {
                val key = booleansKeys.next()
                val value = booleans.getBoolean(key)
                editor.putBoolean(key, value)
            }

            val strings = jsonObject.getJSONObject("String settings")
            val stringsKeys = strings.keys()
            while (stringsKeys.hasNext()) {
                val key = stringsKeys.next()
                val value = strings.getString(key)

                if (isRingtoneKey(key)) {
                    if (!isRingtoneAvailable(context, value)) {
                        if (KEY_TIMER_RINGTONE == key || key.startsWith(TimerDAO.TIMER_RINGTONE)) {
                            editor.putString(key, RingtoneUtils.getResourceUri(context, R.raw.timer_expire).toString())
                        } else if (KEY_DEFAULT_ALARM_RINGTONE == key) {
                            editor.putString(key, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM).toString())
                        }
                    } else {
                        editor.putString(key, value)
                    }
                } else {
                    editor.putString(key, value)
                }
            }

            val integers = jsonObject.getJSONObject("Integer settings")
            val integersKeys = integers.keys()
            while (integersKeys.hasNext()) {
                val key = integersKeys.next()
                val value = integers.getInt(key)
                editor.putInt(key, value)
            }

            val longs = jsonObject.getJSONObject("Long settings")
            val longsKeys = longs.keys()
            while (longsKeys.hasNext()) {
                val key = longsKeys.next()
                val value = longs.getLong(key)
                editor.putLong(key, value)
            }

            if (jsonObject.has("Visible tabs")) {
                val visibleTabsArray = jsonObject.getJSONArray("Visible tabs")
                val visibleTabs: MutableSet<String> = HashSet()
                for (i in 0 until visibleTabsArray.length()) {
                    visibleTabs.add(visibleTabsArray.getString(i))
                }
                editor.putStringSet(KEY_VISIBLE_TABS, visibleTabs)
            }

            if (jsonObject.has("Timers IDs")) {
                val timerIdsArray = jsonObject.getJSONArray("Timers IDs")
                val timerIds: MutableSet<String> = HashSet()
                for (i in 0 until timerIdsArray.length()) {
                    timerIds.add(timerIdsArray.getString(i))
                }
                editor.putStringSet(TimerDAO.TIMER_IDS, timerIds)
            }

            editor.commit()

            val contentResolver: ContentResolver = context.contentResolver
            // Clear the alarm list before restoring to avoid adding duplicates
            val alarms: List<Alarm> = Alarm.getAlarms(contentResolver, null)
            for (alarm in alarms) {
                AlarmStateManager.deleteAllInstances(context, prefs, alarm.id)
                Alarm.deleteAlarm(contentResolver, alarm.id)
            }

            val categoryIdMapping: MutableMap<Long, Long> = HashMap()
            categoryIdMapping[Alarm.DEFAULT_CATEGORY_ID] = Alarm.DEFAULT_CATEGORY_ID

            if (jsonObject.has("Alarm categories")) {
                val categoriesArray = jsonObject.getJSONArray("Alarm categories")
                for (i in 0 until categoriesArray.length()) {
                    val catObj = categoriesArray.getJSONObject(i)
                    val oldId = catObj.optLong("id", -1)
                    val name = catObj.optString("name", "")

                    if (oldId != -1L && !TextUtils.isEmpty(name)) {
                        var newId: Long = -1

                        // Check if a category with this name already exists.
                        contentResolver.query(
                            ClockContract.CategoryColumns.CONTENT_URI,
                            arrayOf(BaseColumns._ID),
                            ClockContract.CategoryColumns.NAME + "=?",
                            arrayOf(name), null
                        )?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                // If it exists, retrieve its current ID.
                                newId = cursor.getLong(0)
                            }
                        }

                        // If it does not exist, create it.
                        if (newId == -1L) {
                            val values = ContentValues()
                            values.put(ClockContract.CategoryColumns.NAME, name)
                            val newUri = contentResolver.insert(ClockContract.CategoryColumns.CONTENT_URI, values)
                            if (newUri != null) {
                                newId = ContentUris.parseId(newUri)
                            }
                        }

                        if (newId != -1L) {
                            categoryIdMapping[oldId] = newId
                        }
                    }
                }
            }

            if (jsonObject.has("Alarms")) {
                val alarmsArray = jsonObject.getJSONArray("Alarms")
                for (i in 0 until alarmsArray.length()) {
                    val alarmObject = alarmsArray.getJSONObject(i)
                    restoreAlarm(context, prefs, contentResolver, alarmObject, false, categoryIdMapping)
                }
            }

            if (jsonObject.has("Alarms with specified date")) {
                val alarmsWithDateArray = jsonObject.getJSONArray("Alarms with specified date")
                for (i in 0 until alarmsWithDateArray.length()) {
                    val alarmObject = alarmsWithDateArray.getJSONObject(i)
                    restoreAlarm(context, prefs, contentResolver, alarmObject, true, categoryIdMapping)
                }
            }

            // Migrate all system ringtones currently used by alarms to the device's protected storage
            RingtoneUtils.migrateSystemRingtonesToLocal(context)

            AlarmStateManager.updateNextAlarm(context)
        }

        /**
         * Restore alarm data.
         * If the alarm is enabled, a future instance will be scheduled.
         */
        private fun restoreAlarm(context: Context, prefs: SharedPreferences, contentResolver: ContentResolver,
                                 alarmObject: JSONObject, hasSpecifiedDate: Boolean,
                                 categoryIdMapping: Map<Long, Long>) {

            val audioManager = context.applicationContext.getSystemService(AudioManager::class.java)

            val id = alarmObject.optLong("id", System.currentTimeMillis())
            val enabled = alarmObject.optBoolean("enabled", true)
            val hour = alarmObject.optInt("hour", 8)
            val minutes = alarmObject.optInt("minutes", 30)
            val vibrate = alarmObject.optBoolean("vibrate", SettingsDAO.areAlarmVibrationsEnabledByDefault(prefs))
            val vibrationPattern = alarmObject.optString("vibrationPattern", SettingsDAO.getVibrationPattern(prefs))
            val flash = alarmObject.optBoolean("flash", SettingsDAO.shouldTurnOnBackFlashForTriggeredAlarm(prefs))
            val daysOfWeek = alarmObject.optInt("daysOfWeek", 0)
            val label = alarmObject.optString("label", "")
            val syncAlarmByLabel = alarmObject.optBoolean("syncByLabel", false)
            val alert = alarmObject.optString("alert", RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM).toString())
            val deleteAfterUse = alarmObject.optBoolean("deleteAfterUse", SettingsDAO.isOccasionalAlarmDeletedByDefault(prefs))
            val autoSilenceDuration = alarmObject.optInt("autoSilenceDuration", SettingsDAO.getAlarmTimeout(prefs))
            val snoozeDuration = alarmObject.optInt("snoozeDuration", SettingsDAO.getSnoozeLength(prefs))
            val missedAlarmRepeatLimit = alarmObject.optInt("missedAlarmRepeatLimit", SettingsDAO.getMissedAlarmRepeatLimit(prefs))
            val crescendoDuration = alarmObject.optInt("crescendoDuration", SettingsDAO.getAlarmVolumeCrescendoDuration(prefs))
            val alarmVolume = alarmObject.optInt("alarmVolume", audioManager.getStreamVolume(STREAM_ALARM))
            val manualSortOrder = alarmObject.optInt("manualSortOrder", 0)
            var pauseStartDate = alarmObject.optLong("pauseStartDate", 0)
            var pauseEndDate = alarmObject.optLong("pauseEndDate", 0)
            val oldBackgroundImage = alarmObject.optString("backgroundImage", DEFAULT_ALARM_BACKGROUND_IMAGE)
            var newBackgroundImage = DEFAULT_ALARM_BACKGROUND_IMAGE
            val blurIntensity = alarmObject.optInt("blurIntensity", DEFAULT_BLUR_INTENSITY)
            val mathHardnessLevel = alarmObject.optString("mathHardnessLevel", DEFAULT_MATH_HARDNESS_LEVEL)
            val lock = alarmObject.optBoolean("lock", false)
            val timeZone = alarmObject.optString("timeZone", "")
            var categoryIds = longArrayOf(Alarm.DEFAULT_CATEGORY_ID)
            val catIdsArray = alarmObject.optJSONArray("categoryIds")
            val taskName = alarmObject.optString("taskName", "")
            val taskUrl = alarmObject.optString("taskUrl", "")
            val disableDND = alarmObject.optBoolean("disableDND", false)

            if (catIdsArray != null && catIdsArray.length() > 0) {
                val mappedIds: MutableList<Long> = ArrayList()

                for (i in 0 until catIdsArray.length()) {
                    val oldId = catIdsArray.optLong(i, Alarm.DEFAULT_CATEGORY_ID)

                    if (categoryIdMapping.containsKey(oldId)) {
                        mappedIds.add(categoryIdMapping[oldId]!!)
                    } else {
                        mappedIds.add(Alarm.DEFAULT_CATEGORY_ID)
                    }
                }

                if (!mappedIds.isEmpty()) {
                    categoryIds = LongArray(mappedIds.size)
                    for (i in mappedIds.indices) {
                        categoryIds[i] = mappedIds[i]
                    }
                }
            }

            if (!TextUtils.isEmpty(oldBackgroundImage)) {
                val fileName = File(oldBackgroundImage).getName()
                val safeContext: Context = Utils.getSafeStorageContext(context)
                newBackgroundImage = File(safeContext.filesDir, fileName).getAbsolutePath()
            }

            // If the pause is in the past during a restore, remove it.
            if (pauseEndDate > 0 && AlarmUtils.isPauseExpired(pauseEndDate)) {
                pauseStartDate = 0
                pauseEndDate = 0
            }

            val alarmRingtone: String
            if (RingtoneUtils.isRandomRingtone(Uri.parse(alert))) {
                alarmRingtone = RingtoneUtils.RANDOM_RINGTONE.toString()
            } else if (RingtoneUtils.isRandomCustomRingtone(Uri.parse(alert))) {
                alarmRingtone = RingtoneUtils.RANDOM_CUSTOM_RINGTONE.toString()
            } else if (RingtoneUtils.isSystemRingtone(Uri.parse(alert)) && isRingtoneAvailable(context, alert)) {
                alarmRingtone = alert
            } else {
                alarmRingtone = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM).toString()
            }

            val restoredAlarm: Alarm

            var year: Int
            var month: Int
            var day: Int

            if (hasSpecifiedDate) {
                year = alarmObject.getInt("year")
                month = alarmObject.getInt("month")
                day = alarmObject.getInt("day")
            } else {
                val tz = if (TextUtils.isEmpty(timeZone)) TimeZone.getDefault() else TimeZone.getTimeZone(timeZone)
                val calendar = Calendar.getInstance(tz)
                year = calendar.get(Calendar.YEAR)
                month = calendar.get(Calendar.MONTH)
                day = calendar.get(Calendar.DAY_OF_MONTH)
            }

            restoredAlarm = Alarm(id, enabled, year, month, day, hour, minutes, vibrate, vibrationPattern, flash,
                Weekdays.fromBits(daysOfWeek), label, syncAlarmByLabel, alarmRingtone, deleteAfterUse, autoSilenceDuration, snoozeDuration,
                missedAlarmRepeatLimit, crescendoDuration, alarmVolume, manualSortOrder, pauseStartDate, pauseEndDate, newBackgroundImage,
                blurIntensity, mathHardnessLevel, lock, timeZone, categoryIds, taskName, taskUrl, disableDND)

            restoredAlarm.addAlarm(contentResolver)

            if (restoredAlarm.enabled) {
                val alarmInstance = restoredAlarm.createInstanceAfter(Calendar.getInstance(restoredAlarm.getTimeZone()))
                alarmInstance.addInstance(contentResolver)
                AlarmStateManager.registerInstance(context, prefs, alarmInstance, false)
                LogUtils.i("BackupAndRestoreManager scheduled alarm instance: %s", alarmInstance)
            }
        }

        /**
         * @return {@code true} if a key matches a ringtone key. {@code false} otherwise.
         */
        private fun isRingtoneKey(key: String): Boolean {
            return KEY_TIMER_RINGTONE == key || key.startsWith(TimerDAO.TIMER_RINGTONE) || KEY_DEFAULT_ALARM_RINGTONE == key
        }

        /**
         * @return {@code true} if a ringtone is available in the device. {@code false} otherwise.
         * Useful when restoring between different devices.
         */
        private fun isRingtoneAvailable(context: Context, ringtoneUriString: String): Boolean {
            val ringtoneUri = Uri.parse(ringtoneUriString)

            // Check if the URI is of type "content" or "file"
            if ("content" == ringtoneUri.scheme || "file" == ringtoneUri.scheme) {
                try {
                    if ("content" == ringtoneUri.scheme) {
                        // For URI content:// (managed by ContentResolver)
                        val cursor = context.contentResolver.query(ringtoneUri, null, null, null, null)
                        if (cursor != null) {
                            cursor.use {
                                if (it.moveToFirst()) {
                                    val columnIndex = it.getColumnIndex(MediaStore.Audio.Media.DATA)

                                    if (columnIndex != -1) {
                                        val filePath = it.getString(columnIndex)
                                        val file = File(filePath)
                                        return file.exists()
                                    }
                                }
                            }
                        }
                    } else if ("file" == ringtoneUri.scheme) {
                        // For URI file:// (local files on the system)
                        val path = ringtoneUri.path
                        if (path != null) {
                            val file = File(path)
                            return file.exists()
                        }
                    }
                } catch (e: Exception) {
                    LogUtils.e("Error checking ringtone availability", e)
                }
            }

            return false
        }
    }
}
