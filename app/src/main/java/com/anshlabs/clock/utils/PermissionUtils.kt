// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.utils

import android.Manifest.permission.POST_NOTIFICATIONS

import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.PowerManager
import android.provider.Settings

import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

class PermissionUtils {

    companion object {

        private const val PERMISSION_POWER_OFF_ALARM = "org.codeaurora.permission.POWER_OFF_ALARM"

        /**
         * @return {@code true} when Ignore Battery Optimizations permission is granted; {@code false} otherwise.
         */
        @JvmStatic
        fun isIgnoringBatteryOptimizations(context: Context): Boolean {
            val powerManager = context.applicationContext.getSystemService(PowerManager::class.java)
            return powerManager.isIgnoringBatteryOptimizations(context.packageName)
        }

        /**
         * @return {@code true} when Notifications permission is granted; {@code false} otherwise.
         */
        @JvmStatic
        fun areNotificationsEnabled(context: Context): Boolean {
            if (SdkUtils.isAtLeastAndroid13()) {
                return ContextCompat.checkSelfPermission(context, POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            } else {
                return NotificationManagerCompat.from(context).areNotificationsEnabled()
            }
        }

        /**
         * @return {@code true} when "Do Not Disturb" permission is granted; {@code false} otherwise.
         */
        @JvmStatic
        fun isDNDPermissionEnabled(context: Context): Boolean {
            val notificationManager = context.applicationContext.getSystemService(NotificationManager::class.java)
            return notificationManager.isNotificationPolicyAccessGranted
        }

        /**
         * @return {@code true} when "Display over other apps" permission is granted; {@code false} otherwise.
         * Used to show alarms on the cover screen of a folded phone.
         */
        @JvmStatic
        fun canDrawOverlays(context: Context): Boolean {
            return Settings.canDrawOverlays(context)
        }

        /**
         * @return {@code true} when Full Screen Notifications permission is granted for Android 14+; {@code false} otherwise.
         */
        @JvmStatic
        fun areFullScreenNotificationsEnabled(context: Context): Boolean {
            if (SdkUtils.isAtLeastAndroid14()) {
                val notificationManager = context.applicationContext.getSystemService(NotificationManager::class.java)
                return notificationManager.canUseFullScreenIntent()
            }

            return false
        }

        /**
         * @return {@code true} when essential permissions are not granted; {@code false} otherwise.
         */
        @JvmStatic
        fun areEssentialPermissionsNotGranted(context: Context): Boolean {
            return !isIgnoringBatteryOptimizations(context)
                || !areNotificationsEnabled(context)
                || SdkUtils.isAtLeastAndroid14() && !areFullScreenNotificationsEnabled(context)
        }

        /**
         * Grant or revoke Power-off alarm permission (available only on specific devices).
         */
        @JvmStatic
        fun grantPowerOffAlarmPermission(activity: FragmentActivity) {
            val powerOffAlarmCode = 1001

            if (activity.checkSelfPermission(PERMISSION_POWER_OFF_ALARM) != PackageManager.PERMISSION_GRANTED) {
                activity.requestPermissions(arrayOf(PERMISSION_POWER_OFF_ALARM), powerOffAlarmCode)
            }
        }
    }
}
