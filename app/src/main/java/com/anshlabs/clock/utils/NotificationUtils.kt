/*
 * Copyright (C) 2020 The LineageOS Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.utils

import android.app.NotificationChannel
import android.content.ContentResolver
import android.content.Context
import android.os.Build
import android.text.format.DateFormat
import android.util.Log

import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.NotificationManagerCompat.IMPORTANCE_DEFAULT
import androidx.core.app.NotificationManagerCompat.IMPORTANCE_HIGH
import androidx.core.app.NotificationManagerCompat.IMPORTANCE_LOW

import com.anshlabs.clock.R
import com.anshlabs.clock.alarms.AlarmNotifications
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.provider.AlarmInstance

import java.text.SimpleDateFormat
import java.util.ArrayList
import java.util.Calendar
import java.util.HashMap
import java.util.Locale
import java.util.Objects

class NotificationUtils {

    companion object {

        /**
         * Notification channel containing the foreground service.
         */
        const val FOREGROUND_SERVICE_CHANNEL_ID = "foregroundService"

        /**
         * Notification channel containing all missed alarm notifications.
         */
        const val ALARM_MISSED_NOTIFICATION_CHANNEL_ID = "alarmMissedNotification"

        /**
         * Notification channel containing all upcoming alarm notifications.
         */
        const val ALARM_UPCOMING_NOTIFICATION_CHANNEL_ID = "alarmUpcomingNotification_v2"

        /**
         * Notification channel containing all snooze notifications.
         */
        const val ALARM_SNOOZE_NOTIFICATION_CHANNEL_ID = "alarmSnoozingNotification_v2"

        /**
         * Notification channel containing all firing alarm and timer notifications.
         */
        const val FIRING_NOTIFICATION_CHANNEL_ID = "firingAlarmsAndTimersNotification"

        /**
         * Notification channel containing all TimerModel notifications.
         */
        const val TIMER_MODEL_NOTIFICATION_CHANNEL_ID = "timerNotification_v2"

        /**
         * Notification channel containing all missed timer notifications.
         */
        const val TIMER_MISSED_NOTIFICATION_CHANNEL_ID = "timerMissedNotification"

        /**
         * Notification channel containing all stopwatch notifications.
         */
        const val STOPWATCH_NOTIFICATION_CHANNEL_ID = "stopwatchNotification_v2"

        const val EXTRA_UPDATE_ALARM_NOTIFICATIONS = "EXTRA_UPDATE_ALARM_NOTIFICATIONS"

        private val TAG = NotificationUtils::class.java.simpleName

        /**
         * Values used to bitmask certain channel defaults
         */
        private const val PLAY_SOUND = 0x01
        private const val ENABLE_LIGHTS = 0x02
        private const val ENABLE_VIBRATION = 0x04
        private const val LOCKSCREEN_PUBLIC = 0x08
        private const val HIDE_BADGE = 0x10

        private val CHANNEL_PROPS: MutableMap<String, IntArray> = HashMap()

        init {
            CHANNEL_PROPS[FOREGROUND_SERVICE_CHANNEL_ID] = intArrayOf(
                R.string.foreground_service_channel, IMPORTANCE_LOW, LOCKSCREEN_PUBLIC or HIDE_BADGE
            )

            CHANNEL_PROPS[ALARM_MISSED_NOTIFICATION_CHANNEL_ID] = intArrayOf(
                R.string.alarm_missed_channel, IMPORTANCE_HIGH
            )

            CHANNEL_PROPS[ALARM_SNOOZE_NOTIFICATION_CHANNEL_ID] = intArrayOf(
                R.string.alarm_snooze_channel, IMPORTANCE_DEFAULT, LOCKSCREEN_PUBLIC or HIDE_BADGE
            )

            CHANNEL_PROPS[ALARM_UPCOMING_NOTIFICATION_CHANNEL_ID] = intArrayOf(
                R.string.alarm_upcoming_channel, IMPORTANCE_DEFAULT, LOCKSCREEN_PUBLIC or HIDE_BADGE
            )

            CHANNEL_PROPS[FIRING_NOTIFICATION_CHANNEL_ID] = intArrayOf(
                R.string.firing_alarms_timers_channel, IMPORTANCE_HIGH, ENABLE_LIGHTS
            )

            CHANNEL_PROPS[STOPWATCH_NOTIFICATION_CHANNEL_ID] = intArrayOf(
                R.string.stopwatch_channel, IMPORTANCE_DEFAULT, LOCKSCREEN_PUBLIC or HIDE_BADGE
            )

            CHANNEL_PROPS[TIMER_MODEL_NOTIFICATION_CHANNEL_ID] = intArrayOf(
                R.string.timer_channel, IMPORTANCE_DEFAULT, LOCKSCREEN_PUBLIC or HIDE_BADGE
            )

            CHANNEL_PROPS[TIMER_MISSED_NOTIFICATION_CHANNEL_ID] = intArrayOf(
                R.string.timer_missed_channel, IMPORTANCE_DEFAULT, LOCKSCREEN_PUBLIC
            )
        }

        @RequiresApi(api = Build.VERSION_CODES.O)
        @JvmStatic
        fun createChannel(context: Context, id: String) {
            if (!CHANNEL_PROPS.containsKey(id)) {
                Log.e(TAG, "Invalid channel requested: " + id)
                return
            }

            val properties = CHANNEL_PROPS[id]
            val nameId = Objects.requireNonNull(properties)!![0]
            val importance = properties!![1]
            val channel = NotificationChannel(id, context.getString(nameId), importance)

            if (properties.size >= 3) {
                val bits = properties[2]

                channel.enableLights(bits and ENABLE_LIGHTS != 0)
                channel.enableVibration(bits and ENABLE_VIBRATION != 0)

                if (bits and PLAY_SOUND == 0) {
                    channel.setSound(null, null)
                }

                if (bits and LOCKSCREEN_PUBLIC != 0) {
                    channel.setLockscreenVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                }

                if (bits and HIDE_BADGE != 0) {
                    channel.setShowBadge(false)
                }
            }

            val nm = NotificationManagerCompat.from(context)
            nm.createNotificationChannel(channel)
        }

        @RequiresApi(api = Build.VERSION_CODES.O)
        private fun deleteChannel(nm: NotificationManagerCompat, channelId: String) {
            val channel = nm.getNotificationChannel(channelId)
            if (channel != null) {
                nm.deleteNotificationChannel(channelId)
            }
        }

        @RequiresApi(api = Build.VERSION_CODES.O)
        @JvmStatic
        fun updateNotificationChannels(context: Context) {
            val nm = NotificationManagerCompat.from(context)

            // Whenever a channel's properties are updated, we must first delete the old channel ID,
            // which will then be recreated with new id.
            deleteChannel(nm, "alarmSnoozingNotification")
            deleteChannel(nm, "alarmUpcomingNotification")
            deleteChannel(nm, "stopwatchNotification")
            deleteChannel(nm, "timerNotification")

            // We recreate all existing channels so any language change or our name changes propagate to the actual channels
            for (id in CHANNEL_PROPS.keys) {
                createChannel(context, id)
            }
        }

        /**
         * Clear all notifications. Useful after a restore or reset, for example.
         */
        @JvmStatic
        fun clearAllNotifications(context: Context) {
            val notificationManager = NotificationManagerCompat.from(context)
            notificationManager.cancelAll()
        }

        /**
         * Updates alarm notifications. Useful when changing languages, for example.
         */
        @JvmStatic
        fun updateAlarmNotifications(appContext: Context, languageCode: String, globalIntentId: Int) {
            val safeContext = appContext.applicationContext
            val contentResolver = safeContext.contentResolver

            AppExecutors.getDiskIO().execute {
                val activeInstances = ArrayList<AlarmInstance>()

                activeInstances.addAll(AlarmInstance.getInstancesByState(contentResolver, AlarmInstance.NOTIFICATION_STATE))
                activeInstances.addAll(AlarmInstance.getInstancesByState(contentResolver, AlarmInstance.FIRED_STATE))
                activeInstances.addAll(AlarmInstance.getInstancesByState(contentResolver, AlarmInstance.SNOOZE_STATE))
                activeInstances.addAll(AlarmInstance.getInstancesByState(contentResolver, AlarmInstance.MISSED_STATE))

                AppExecutors.getMainThread().post {
                    for (instance in activeInstances) {
                        AlarmNotifications.updateNotification(safeContext, instance, languageCode, globalIntentId)
                    }
                }
            }
        }

        @JvmStatic
        fun getNotificationAlarmText(context: Context, instance: AlarmInstance, languageCode: String,
                                    isSnoozeNotification: Boolean): String {

            val localizedContext = Utils.getLocalizedContext(context, languageCode)
            val locale = Utils.getLocaleFromContext(localizedContext)
            val is24HourFormat = DateFormat.is24HourFormat(localizedContext)
            val skeletonResId = getSkeletonResId(is24HourFormat, instance)
            val skeleton = localizedContext.getString(skeletonResId)
            val pattern = DateFormat.getBestDateTimePattern(locale, skeleton)
            val simpleDateFormat = SimpleDateFormat(pattern, locale)
            simpleDateFormat.timeZone = instance.getTimeZone()
            val alarmTimeStr = simpleDateFormat.format(instance.getAlarmTime().time)
            val formattedText = if (instance.mLabel!!.isEmpty()) alarmTimeStr else alarmTimeStr + " - " + instance.mLabel

            return if (isSnoozeNotification) formattedText else FormattedTextUtils.capitalizeFirstLetter(formattedText, locale)
        }

        @StringRes
        private fun getSkeletonResId(is24HourFormat: Boolean, instance: AlarmInstance): Int {
            val now = Calendar.getInstance(instance.getTimeZone())
            val alarmTime = instance.getAlarmTime()

            val currentYear = now.get(Calendar.YEAR)
            val instanceYear = alarmTime.get(Calendar.YEAR)
            val currentDayOfYear = now.get(Calendar.DAY_OF_YEAR)
            val instanceDayOfYear = alarmTime.get(Calendar.DAY_OF_YEAR)

            val isToday = currentYear == instanceYear && currentDayOfYear == instanceDayOfYear

            if (isToday) {
                // The alarm is set for today: display the time only
                return if (is24HourFormat) R.string.time_24_hour else R.string.time_12_hour
            } else if (currentYear != instanceYear) {
                // The alarm is set for another year: display the full date + time
                return if (is24HourFormat) R.string.abbrev_wday_month_day_with_year_24_hour else R.string.abbrev_wday_month_day_with_year_12_hour
            } else {
                // The alarm is for another day in the same year: display the date without the year + time.
                return if (is24HourFormat) R.string.abbrev_wday_month_day_no_year_24_hour else R.string.abbrev_wday_month_day_no_year_12_hour
            }
        }
    }
}
