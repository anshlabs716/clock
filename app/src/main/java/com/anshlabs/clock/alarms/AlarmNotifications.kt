/*
 * Copyright (C) 2013 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.alarms

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.service.notification.StatusBarNotification

import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

import com.anshlabs.clock.DeskClock
import com.anshlabs.clock.R
import com.anshlabs.clock.provider.Alarm
import com.anshlabs.clock.provider.AlarmInstance
import com.anshlabs.clock.settings.PreferencesDefaultValues.ALARM_SNOOZE_DURATION_DISABLED
import com.anshlabs.clock.utils.AlarmUtils
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.NotificationUtils
import com.anshlabs.clock.utils.NotificationUtils.Companion.ALARM_MISSED_NOTIFICATION_CHANNEL_ID
import com.anshlabs.clock.utils.NotificationUtils.Companion.ALARM_SNOOZE_NOTIFICATION_CHANNEL_ID
import com.anshlabs.clock.utils.NotificationUtils.Companion.ALARM_UPCOMING_NOTIFICATION_CHANNEL_ID
import com.anshlabs.clock.utils.NotificationUtils.Companion.FIRING_NOTIFICATION_CHANNEL_ID
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.Utils

import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.Objects

class AlarmNotifications {

    companion object {
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_MISSED_ALARM_NOTIFICATION = "extra_missed_alarm_notification"
        const val EXTRA_MISSED_ALARM_INSTANCE_ID = "extra_missed_alarm_instance_id"

        /**
         * Action of the intent used by the full-screen notification and the cover screen launch.
         */
        const val ACTION_FULLSCREEN_ACTIVITY = "fullscreen_activity"

        /**
         * Formats times such that chronological order and lexicographical order agree.
         */
        private val SORT_KEY_FORMAT: DateFormat =
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

        /**
         * This value is coordinated with group ids from
         * {link com.anshlabs.clock.data.NotificationModel}
         */
        private const val UPCOMING_GROUP_KEY = "1"

        /**
         * This value is coordinated with group ids from
         * {link com.anshlabs.clock.data.NotificationModel}
         */
        private const val MISSED_GROUP_KEY = "4"

        /**
         * This value is coordinated with notification ids from
         * {link com.anshlabs.clock.data.NotificationModel}
         */
        private const val ALARM_GROUP_NOTIFICATION_ID = Int.MAX_VALUE - 4

        /**
         * This value is coordinated with notification ids from
         * {link com.anshlabs.clock.data.NotificationModel}
         */
        private const val ALARM_GROUP_MISSED_NOTIFICATION_ID = Int.MAX_VALUE - 5

        /**
         * This value is coordinated with notification ids from
         * {link com.anshlabs.clock.data.NotificationModel}
         */
        private const val ALARM_FIRING_NOTIFICATION_ID = Int.MAX_VALUE - 7

        private fun isGroupSummary(notification: Notification): Boolean {
            return notification.flags and Notification.FLAG_GROUP_SUMMARY == Notification.FLAG_GROUP_SUMMARY
        }

        /**
         * Method which returns the first active notification for a given group. If a notification was
         * just posted, provide it to make sure it is included as a potential result. If a notification
         * was just canceled, provide the id so that it is not included as a potential result. These
         * extra parameters are needed due to a race condition which exists in
         * {@link NotificationManager#getActiveNotifications()}.
         *
         * @param context                Context from which to grab the NotificationManager
         * @param group                  The group key to query for notifications
         * @param canceledNotificationId The id of the just-canceled notification (-1 if none)
         * @param postedNotification     The notification that was just posted
         * @return The first active notification for the group
         */
        private fun getFirstActiveNotification(context: Context, group: String, canceledNotificationId: Int,
                                               postedNotification: Notification?): Notification? {

            val nm = context.applicationContext.getSystemService(NotificationManager::class.java)
            val notifications = nm.activeNotifications
            var firstActiveNotification = postedNotification

            for (statusBarNotification in notifications) {
                val n = statusBarNotification.notification
                if (!isGroupSummary(n) && group == n.group && statusBarNotification.id != canceledNotificationId) {
                    if (firstActiveNotification == null) {
                        firstActiveNotification = n
                    } else {
                        val sortKey1 = if (n.sortKey != null) n.sortKey else ""
                        val sortKey2 = if (firstActiveNotification.sortKey != null) firstActiveNotification.sortKey else ""

                        if (sortKey1!!.compareTo(sortKey2!!) < 0) {
                            firstActiveNotification = n
                        }
                    }
                }
            }

            return firstActiveNotification
        }

        private fun getActiveGroupSummaryNotification(context: Context, group: String): Notification? {
            val nm = context.applicationContext.getSystemService(NotificationManager::class.java)
            val notifications = nm.activeNotifications

            for (statusBarNotification in notifications) {
                val n = statusBarNotification.notification
                if (isGroupSummary(n) && group == n.group) {
                    return n
                }
            }

            return null
        }

        private fun updateUpcomingAlarmGroupNotification(context: Context, canceledNotificationId: Int,
                                                         postedNotification: Notification?) {

            val nm = NotificationManagerCompat.from(context)
            val firstUpcoming = getFirstActiveNotification(
                context, UPCOMING_GROUP_KEY, canceledNotificationId, postedNotification)

            if (firstUpcoming == null) {
                nm.cancel(ALARM_GROUP_NOTIFICATION_ID)
                return
            }

            var summary = getActiveGroupSummaryNotification(context, UPCOMING_GROUP_KEY)

            if (summary == null || !Objects.equals(summary.contentIntent, firstUpcoming.contentIntent)) {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    // Always false, because notification activation is always checked when the application is started.
                    return
                }

                summary = NotificationCompat.Builder(context, ALARM_UPCOMING_NOTIFICATION_CHANNEL_ID)
                    .setShowWhen(true)
                    .setContentIntent(firstUpcoming.contentIntent)
                    .setColor(ContextCompat.getColor(context, R.color.notificationColor))
                    .setSmallIcon(R.drawable.ic_tab_alarm_static)
                    .setGroup(UPCOMING_GROUP_KEY)
                    .setGroupSummary(true)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setCategory(NotificationCompat.CATEGORY_EVENT)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setLocalOnly(true)
                    .build()

                nm.notify(ALARM_GROUP_NOTIFICATION_ID, summary)
            }
        }

        @JvmStatic
        fun updateMissedAlarmGroupNotification(context: Context, canceledNotificationId: Int,
                                               postedNotification: Notification?) {

            val nm = NotificationManagerCompat.from(context)
            val firstMissed = getFirstActiveNotification(context, MISSED_GROUP_KEY,
                canceledNotificationId, postedNotification)

            if (firstMissed == null) {
                nm.cancel(ALARM_GROUP_MISSED_NOTIFICATION_ID)
                return
            }

            var summary = getActiveGroupSummaryNotification(context, MISSED_GROUP_KEY)

            if (summary == null || !Objects.equals(summary.contentIntent, firstMissed.contentIntent)) {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    // Always false, because notification activation is always checked when the application is started.
                    return
                }

                summary = NotificationCompat.Builder(context, ALARM_MISSED_NOTIFICATION_CHANNEL_ID)
                    .setShowWhen(true)
                    .setContentIntent(firstMissed.contentIntent)
                    .setColor(ContextCompat.getColor(context, R.color.colorAlert))
                    .setSmallIcon(R.drawable.ic_tab_alarm_static)
                    .setGroup(MISSED_GROUP_KEY)
                    .setGroupSummary(true)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setCategory(NotificationCompat.CATEGORY_EVENT)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setLocalOnly(true)
                    .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
                    .setOnlyAlertOnce(true)
                    .build()

                nm.notify(ALARM_GROUP_MISSED_NOTIFICATION_ID, summary)
            }
        }

        @JvmStatic
        @Synchronized
        fun showUpcomingNotification(context: Context, instance: AlarmInstance,
                                     languageCode: String, globalIntentId: Int) {

            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                // Always false, because notification activation is always checked when the application is started.
                return
            }

            LogUtils.v("Displaying upcoming alarm notification for alarm instance: " + instance.mId)

            val localizedContext = Utils.getLocalizedContext(context, languageCode)

            val alarm = Alarm.getAlarm(context.contentResolver, instance.mAlarmId!!)

            if (alarm == null) {
                LogUtils.wtf("Failed to retrieve alarm with ID: %d", instance.mAlarmId)
                return
            }

            val id = instance.hashCode()

            val contentTitle = localizedContext.getString(if (alarm.isDeleteAfterUse())
                R.string.occasional_alarm_alert_predismiss_title
            else
                R.string.alarm_alert_predismiss_title)

            val dismissActionTitle = localizedContext.getString(if (alarm.isDeleteAfterUse())
                R.string.alarm_alert_dismiss_and_delete_text
            else
                R.string.alarm_alert_dismiss_text)

            // Setup content action if instance is owned by alarm
            val viewAlarmIntent = createViewAlarmIntent(context, instance)
            val contentIntent = PendingIntent.getActivity(context, id, viewAlarmIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

            val builder = NotificationCompat.Builder(context, ALARM_UPCOMING_NOTIFICATION_CHANNEL_ID)
                .setShowWhen(false)
                .setContentTitle(contentTitle)
                .setContentText(NotificationUtils.getNotificationAlarmText(localizedContext, instance, languageCode, false))
                .setContentIntent(contentIntent)
                .setColor(ContextCompat.getColor(context, R.color.notificationColor))
                .setSmallIcon(R.drawable.ic_tab_alarm_static)
                .setSortKey(createSortKey(instance))
                .setDefaults(0) // No sound on Android 7 and earlier versions
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setCategory(NotificationCompat.CATEGORY_EVENT)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setLocalOnly(true)
                .setOngoing(true)
                .setGroup(UPCOMING_GROUP_KEY)

            // Setup up dismiss action
            val dismissIntent = AlarmStateManager.createStateChangeIntent(
                context, instance, AlarmStateManager.ALARM_DISMISS_TAG, AlarmInstance.PREDISMISSED_STATE, globalIntentId)
            dismissIntent.addFlags(Intent.FLAG_RECEIVER_FOREGROUND)

            builder.addAction(R.drawable.ic_alarm_off, dismissActionTitle, PendingIntent.getBroadcast(
                context, id, dismissIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))

            val nm = NotificationManagerCompat.from(context)
            val notification = builder.build()

            nm.notify(id, notification)

            updateUpcomingAlarmGroupNotification(context, -1, notification)
        }

        @JvmStatic
        @Synchronized
        fun showSnoozeNotification(context: Context, instance: AlarmInstance,
                                   languageCode: String, globalIntentId: Int) {

            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                // Always false, because notification activation is always checked when the application is started.
                return
            }

            LogUtils.v("Displaying snoozed notification for alarm instance: " + instance.mId)

            val localizedContext = Utils.getLocalizedContext(context, languageCode)

            val alarm = Alarm.getAlarm(context.contentResolver, instance.mAlarmId!!)

            if (alarm == null) {
                LogUtils.wtf("Failed to retrieve alarm with ID: %d", instance.mAlarmId)
                return
            }

            val dismissActionTitle = localizedContext.getString(if (alarm.isDeleteAfterUse())
                R.string.alarm_alert_dismiss_and_delete_text
            else
                R.string.alarm_alert_dismiss_text)

            val id = instance.hashCode()

            // Setup content action if instance is owned by alarm
            val viewAlarmIntent = createViewAlarmIntent(context, instance)
            val contentIntent = PendingIntent.getActivity(context, id, viewAlarmIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

            // Setup up dismiss action
            val dismissIntent = AlarmStateManager.createStateChangeIntent(
                context, instance, AlarmStateManager.ALARM_DISMISS_TAG, AlarmInstance.DISMISSED_STATE, globalIntentId)
            dismissIntent.setClass(context, AlarmActionRoutingActivity::class.java)

            val dismissPendingIntent = PendingIntent.getActivity(
                context, id, dismissIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

            val builder = NotificationCompat.Builder(context, ALARM_SNOOZE_NOTIFICATION_CHANNEL_ID)
                .setShowWhen(false)
                .setContentTitle(instance.getLabelOrDefault(localizedContext))
                .setContentText(localizedContext.getString(R.string.alarm_alert_snooze_until,
                    NotificationUtils.getNotificationAlarmText(localizedContext, instance, languageCode, true)))
                .setContentIntent(contentIntent)
                .setColor(ContextCompat.getColor(context, R.color.notificationColor))
                .setSmallIcon(R.drawable.ic_snooze)
                .setSortKey(createSortKey(instance))
                .setDefaults(0) // No sound on Android 7 and earlier versions
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setCategory(NotificationCompat.CATEGORY_EVENT)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setLocalOnly(true)
                .setGroup(UPCOMING_GROUP_KEY)

            builder.addAction(R.drawable.ic_alarm_off, dismissActionTitle, dismissPendingIntent)

            val nm = NotificationManagerCompat.from(context)
            val notification = builder.build()

            nm.notify(id, notification)

            updateUpcomingAlarmGroupNotification(context, -1, notification)
        }

        @JvmStatic
        @SuppressLint("LaunchActivityFromNotification")
        @Synchronized
        fun showMissedNotification(context: Context, instance: AlarmInstance,
                                   languageCode: String) {

            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                // Always false, because notification activation is always checked when the application is started.
                return
            }

            LogUtils.v("Displaying missed notification for alarm instance: " + instance.mId)

            val localizedContext = Utils.getLocalizedContext(context, languageCode)

            val label = instance.mLabel
            val alarmTime = AlarmUtils.getFormattedTime(localizedContext, instance.getAlarmTime())
            val id = instance.hashCode()

            // Setup dismiss intent
            val dismissIntent = Intent(context, AlarmStateManager::class.java)
                .setAction(AlarmStateManager.ACTION_DISMISS_MISSED_ALARM)
                .putExtra(EXTRA_NOTIFICATION_ID, id)
                .putExtra(EXTRA_MISSED_ALARM_INSTANCE_ID, instance.mId)
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)

            val deleteIntent = PendingIntent.getBroadcast(
                context, id, dismissIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

            // Setup content intent
            val viewAlarmIntent = createViewAlarmIntent(context, instance)
            viewAlarmIntent.putExtra(EXTRA_MISSED_ALARM_NOTIFICATION, true)
            viewAlarmIntent.putExtra(EXTRA_NOTIFICATION_ID, id)
            viewAlarmIntent.putExtra(EXTRA_MISSED_ALARM_INSTANCE_ID, instance.mId)
            val contentIntent = PendingIntent.getActivity(
                context, id, viewAlarmIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

            val builder = NotificationCompat.Builder(context, ALARM_MISSED_NOTIFICATION_CHANNEL_ID)
                .setShowWhen(false)
                .setContentTitle(localizedContext.getString(R.string.alarm_missed_title))
                .setContentText(if (label!!.isEmpty())
                    alarmTime
                else
                    localizedContext.getString(R.string.alarm_missed_text, alarmTime, label))
                .setContentIntent(contentIntent)
                .setDeleteIntent(deleteIntent)
                .setColor(ContextCompat.getColor(context, R.color.colorAlert))
                .setSortKey(createSortKey(instance))
                .setSmallIcon(R.drawable.ic_alarm_miss)
                .setDefaults(NotificationCompat.DEFAULT_ALL) // Sound + Vibrate on Android 7 and earlier versions
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_EVENT)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setLocalOnly(true)
                .setAutoCancel(true)
                .setGroup(MISSED_GROUP_KEY)

            val nm = NotificationManagerCompat.from(context)

            val notification = builder.build()

            nm.notify(id, notification)
            updateMissedAlarmGroupNotification(context, -1, notification)
        }

        /**
         * @return the intent that opens AlarmActivity in full screen for the given alarm instance.
         */
        @JvmStatic
        fun createFullScreenIntent(context: Context, instance: AlarmInstance): Intent {
            val fullScreenIntent = AlarmInstance.createIntent(context, AlarmActivity::class.java, instance.mId)
            // Set action, so we can be different from content pending intent
            fullScreenIntent.action = ACTION_FULLSCREEN_ACTIVITY
            fullScreenIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION
            return fullScreenIntent
        }

        @JvmStatic
        @SuppressLint("FullScreenIntentPolicy")
        @Synchronized
        fun showAlarmNotification(context: Context, instance: AlarmInstance,
                                  languageCode: String, globalIntentId: Int) {

            LogUtils.v("Displaying alarm notification for alarm instance: " + instance.mId)

            val localizedContext = Utils.getLocalizedContext(context, languageCode)

            val alarm = Alarm.getAlarm(context.contentResolver, instance.mAlarmId!!)

            if (alarm == null) {
                LogUtils.wtf("Failed to retrieve alarm with ID: %d", instance.mAlarmId)
                return
            }

            val dismissActionTitle = localizedContext.getString(if (alarm.isDeleteAfterUse())
                R.string.alarm_alert_dismiss_and_delete_text
            else
                R.string.alarm_alert_dismiss_text)

            // Setup Content Action
            val viewAlarmIntent = AlarmInstance.createIntent(context, AlarmActivity::class.java, instance.mId)
            val contentIntent = PendingIntent.getActivity(context, ALARM_FIRING_NOTIFICATION_ID,
                viewAlarmIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

            // Setup up dismiss action
            val dismissIntent = AlarmStateManager.createStateChangeIntent(
                context, instance, AlarmStateManager.ALARM_DISMISS_TAG, AlarmInstance.DISMISSED_STATE, globalIntentId)
            dismissIntent.putExtra(AlarmStateManager.FROM_NOTIFICATION_EXTRA, true)
            dismissIntent.setClass(context, AlarmActionRoutingActivity::class.java)

            val dismissPendingIntent = PendingIntent.getActivity(context,
                ALARM_FIRING_NOTIFICATION_ID, dismissIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

            // Setup delete intent (swipe on Android 14+: direct broadcast to AlarmStateManager, never blocked in the background)
            val deleteIntent = AlarmStateManager.createStateChangeIntent(
                context, instance, AlarmStateManager.ALARM_DISMISS_TAG, AlarmInstance.DISMISSED_STATE, globalIntentId)
            deleteIntent.putExtra(AlarmStateManager.FROM_NOTIFICATION_EXTRA, true)
            deleteIntent.addFlags(Intent.FLAG_RECEIVER_FOREGROUND)

            val deletePendingIntent = PendingIntent.getBroadcast(context,
                ALARM_FIRING_NOTIFICATION_ID, deleteIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

            val notification = NotificationCompat.Builder(context, FIRING_NOTIFICATION_CHANNEL_ID)
                .setContentTitle(instance.getLabelOrDefault(localizedContext))
                .setContentText(AlarmUtils.getFormattedTime(localizedContext, instance.getAlarmTime()))
                .setContentIntent(contentIntent)
                .setDeleteIntent(deletePendingIntent)
                .setColor(ContextCompat.getColor(context, R.color.notificationColor))
                .setSmallIcon(R.drawable.ic_tab_alarm_static)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setDefaults(NotificationCompat.DEFAULT_LIGHTS)
                .setWhen(0)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setLocalOnly(true)

            // Setup Snooze Action only if snooze duration has NOT been set to "None" in the settings
            // or if "Enable alarm snooze actions" is enabled in the alarm editing panel.
            if (instance.mSnoozeDuration != ALARM_SNOOZE_DURATION_DISABLED) {
                val snoozeIntent = AlarmStateManager.createStateChangeIntent(
                    context, instance, AlarmStateManager.ALARM_SNOOZE_TAG, AlarmInstance.SNOOZE_STATE, globalIntentId)
                snoozeIntent.putExtra(AlarmStateManager.FROM_NOTIFICATION_EXTRA, true)
                snoozeIntent.addFlags(Intent.FLAG_RECEIVER_FOREGROUND)

                val snoozePendingIntent = PendingIntent.getBroadcast(context,
                    ALARM_FIRING_NOTIFICATION_ID, snoozeIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

                notification.addAction(R.drawable.ic_snooze, localizedContext.getString(R.string.alarm_alert_snooze_text), snoozePendingIntent)
            }

            notification.addAction(R.drawable.ic_alarm_off, dismissActionTitle, dismissPendingIntent)

            // Setup fullscreen intent
            val fullScreenIntent = createFullScreenIntent(context, instance)
            notification.setFullScreenIntent(PendingIntent.getActivity(context, ALARM_FIRING_NOTIFICATION_ID, fullScreenIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE), true)

            clearNotification(context, instance)

            val builtNotification = notification.build()

            if (context is Service) {
                var foregroundServiceType = 0

                if (SdkUtils.isAtLeastAndroid14()) {
                    foregroundServiceType = ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED
                }

                ServiceCompat.startForeground(context, ALARM_FIRING_NOTIFICATION_ID, builtNotification, foregroundServiceType)
            } else {
                val nm = NotificationManagerCompat.from(context)

                if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    // Always false, because notification activation is always checked when the application is started.
                    return
                }

                nm.notify(ALARM_FIRING_NOTIFICATION_ID, builtNotification)
            }
        }

        @JvmStatic
        @Synchronized
        fun clearNotification(context: Context, instance: AlarmInstance) {
            LogUtils.v("Clearing notifications for alarm instance: " + instance.mId)
            val nm = NotificationManagerCompat.from(context)
            val id = instance.hashCode()
            nm.cancel(id)
            updateUpcomingAlarmGroupNotification(context, id, null)
            updateMissedAlarmGroupNotification(context, id, null)
        }

        /**
         * Updates the notification for an existing alarm.
         */
        @JvmStatic
        fun updateNotification(context: Context, instance: AlarmInstance, languageCode: String,
                               globalIntentId: Int) {

            when (instance.mAlarmState) {
                AlarmInstance.NOTIFICATION_STATE -> showUpcomingNotification(context, instance, languageCode, globalIntentId)
                AlarmInstance.FIRED_STATE -> showAlarmNotification(context, instance, languageCode, globalIntentId)
                AlarmInstance.SNOOZE_STATE -> showSnoozeNotification(context, instance, languageCode, globalIntentId)
                AlarmInstance.MISSED_STATE -> showMissedNotification(context, instance, languageCode)
                else -> LogUtils.d("No notification to update")
            }
        }

        @JvmStatic
        fun createViewAlarmIntent(context: Context, instance: AlarmInstance): Intent {
            val alarmId: Long = instance.mAlarmId ?: Alarm.INVALID_ID
            return Alarm.createIntent(context, DeskClock::class.java, alarmId)
                .putExtra(AlarmFragment.SCROLL_TO_ALARM_INTENT_EXTRA, alarmId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        /**
         * Alarm notifications are sorted chronologically. Missed alarms are sorted chronologically
         * <strong>after</strong> all upcoming/snoozed alarms by including the "MISSED" prefix on the
         * sort key.
         *
         * @param instance the alarm instance for which the notification is generated
         * @return the sort key that specifies the order of this alarm notification
         */
        private fun createSortKey(instance: AlarmInstance): String {
            val timeKey = SORT_KEY_FORMAT.format(instance.getAlarmTime().time)
            val missedAlarm = instance.mAlarmState == AlarmInstance.MISSED_STATE
            return if (missedAlarm) ("MISSED " + timeKey) else timeKey
        }
    }
}
