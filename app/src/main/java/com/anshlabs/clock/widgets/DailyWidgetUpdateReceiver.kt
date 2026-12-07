// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.widgets

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.WidgetUtils
import java.util.Calendar

/**
 * This class is responsible for handling the daily update of app widgets at midnight
 * and more mainly the widgets that display the date.
 *
 */
class DailyWidgetUpdateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        LOGGER.i("onReceive:" + intent)

        WidgetUtils.updateWidget(context, DigitalAppWidgetProvider::class.java)
        WidgetUtils.updateWidget(context, VerticalAppWidgetProvider::class.java)

        // Reschedule the alarm for the next day at midnight
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)

        if (calendar.timeInMillis <= System.currentTimeMillis()) {
            calendar.add(Calendar.DAY_OF_YEAR, 1)
        }

        val newIntent = Intent(context, DailyWidgetUpdateReceiver::class.java)
        val newPendingIntent = PendingIntent.getBroadcast(
            context, 0, newIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val alarmManager = context.applicationContext.getSystemService(AlarmManager::class.java)
        alarmManager.setExact(AlarmManager.RTC, calendar.timeInMillis, newPendingIntent)
    }

    companion object {
        private val LOGGER = LogUtils.Logger("WidgetUpdateReceiver")
    }
}
