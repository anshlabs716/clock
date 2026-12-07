// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.base

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.IBinder

import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

import com.anshlabs.clock.DeskClock
import com.anshlabs.clock.DeskClockApplication
import com.anshlabs.clock.R
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.NotificationUtils
import com.anshlabs.clock.utils.NotificationUtils.Companion.FOREGROUND_SERVICE_CHANNEL_ID
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.Utils

/**
 * A Foreground Service designed to keep the application process alive in the background.
 *
 * <p>By displaying a persistent notification, this service elevates the process priority,
 * significantly reducing the chance of the Android system killing the app to save memory
 * or battery.</p>
 */
class KeepAliveService : Service() {

    private lateinit var mPrefs: SharedPreferences

    override fun onCreate() {
        super.onCreate()

        sIsRunning = true

        mPrefs = DeskClockApplication.getDefaultSharedPreferences(this)

        if (SdkUtils.isAtLeastAndroid8()) {
            NotificationUtils.createChannel(this, FOREGROUND_SERVICE_CHANNEL_ID)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        LogUtils.v("KeepAliveService.onStartCommand() with %s", intent)

        val notification = buildNotification(this, SettingsDAO.getLanguageCode(mPrefs))

        var foregroundServiceType = 0

        if (SdkUtils.isAtLeastAndroid14()) {
            foregroundServiceType = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        }

        ServiceCompat.startForeground(this, FOREGROUND_SERVICE_NOTIFICATION_ID, notification, foregroundServiceType)

        return START_STICKY
    }

    override fun onDestroy() {
        LogUtils.v("KeepAliveService.onDestroy() called")
        sIsRunning = false

        super.onDestroy()
    }

    override fun onBind(intent: Intent): IBinder? {
        return null
    }

    companion object {
        /**
         * This value is coordinated with notification ids from
         * {link com.anshlabs.clock.data.NotificationModel}
         */
        private const val FOREGROUND_SERVICE_NOTIFICATION_ID = Int.MAX_VALUE - 6

        private var sIsRunning = false

        private fun buildNotification(context: Context, languageCode: String): Notification {
            val localizedContext = Utils.getLocalizedContext(context, languageCode)

            val notificationIntent = Intent(context, DeskClock::class.java)
            val pendingIntent = PendingIntent.getActivity(
                context, 0, notificationIntent, PendingIntent.FLAG_IMMUTABLE)

            return NotificationCompat.Builder(context, FOREGROUND_SERVICE_CHANNEL_ID)
                .setContentTitle(localizedContext.getString(Utils.getStringResByBuildType(
                    R.string.app_label, R.string.app_label_debug, R.string.app_label_nightly)))
                .setContentText(localizedContext.getString(R.string.foreground_service_message))
                .setColor(ContextCompat.getColor(context, R.color.notificationColor))
                .setSmallIcon(R.drawable.ic_tab_alarm_static)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setShowWhen(false)
                .build()
        }

        @JvmStatic
        fun updateKeepAliveServiceNotification(appContext: Context, languageCode: String) {
            if (!sIsRunning) {
                return
            }

            if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                // Always false, because notification activation is always checked when the application is started.
                return
            }

            val notification = buildNotification(appContext, languageCode)

            NotificationManagerCompat.from(appContext).notify(FOREGROUND_SERVICE_NOTIFICATION_ID, notification)
        }
    }
}
