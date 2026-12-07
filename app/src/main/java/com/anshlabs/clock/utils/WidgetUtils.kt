/*
 * Copyright (C) 2016 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package com.anshlabs.clock.utils

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Icon
import android.os.Bundle
import android.text.TextUtils
import android.text.format.DateFormat
import android.util.DisplayMetrics
import android.view.View
import android.widget.RemoteViews
import android.widget.TextClock

import androidx.activity.OnBackPressedCallback
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.util.TypedValueCompat.dpToPx
import androidx.fragment.app.Fragment

import com.anshlabs.clock.R
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.data.City
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.events.Events
import com.anshlabs.clock.provider.AlarmInstance
import com.anshlabs.clock.widgets.AnalogAppWidgetProvider
import com.anshlabs.clock.widgets.DigitalAppWidgetProvider
import com.anshlabs.clock.widgets.NextAlarmAppWidgetProvider
import com.anshlabs.clock.widgets.VerticalAppWidgetProvider

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class WidgetUtils {

    companion object {

        const val EXTRA_UPDATE_WIDGETS = "EXTRA_UPDATE_WIDGETS"

        const val KEY_LAUNCHED_FROM_WIDGET = "launched_from_widget"

        private const val METHOD_UPDATE_APP_WIDGET = "updateAppWidget"
        private const val METHOD_SET_FORMAT_24 = "setFormat24Hour"
        private const val METHOD_SET_FORMAT_12 = "setFormat12Hour"
        const val METHOD_SET_TIME_ZONE = "setTimeZone"
        const val METHOD_SET_IMAGE_ICON = "setImageIcon"

        const val EXTRA_CITY_INDEX = "city_index"
        const val EXTRA_WIDGET_ID = "widget_id"

        /**
         * Helper method to know if the fragment displayed comes from the widget or from the settings.
         */
        @JvmStatic
        fun isLaunchedFromWidget(args: Bundle?): Boolean {
            return args != null && args.getBoolean(KEY_LAUNCHED_FROM_WIDGET, false)
        }

        /**
         * Adds a back-press callback that finishes the activity if the fragment was launched from a widget.
         *
         * @param fragment The fragment in which to add the back-press behavior.
         */
        @JvmStatic
        fun addFinishOnBackPressedIfLaunchedFromWidget(fragment: Fragment) {
            if (isLaunchedFromWidget(fragment.arguments)) {
                fragment.requireActivity()
                    .onBackPressedDispatcher
                    .addCallback(fragment, object : OnBackPressedCallback(true) {
                        override fun handleOnBackPressed() {
                            fragment.requireActivity().finish()
                        }
                    })
            }
        }

        /**
         * Calculate the scale factor of the fonts in the widget
         */
        @JvmStatic
        fun getScaleRatio(context: Context, displayMetrics: DisplayMetrics, options: Bundle?,
                          id: Int, cityCount: Int): Float {

            var options = options

            if (options == null) {
                val widgetManager = AppWidgetManager.getInstance(context)
                if (widgetManager == null) {
                    // no manager , do no scaling
                    return 1f
                }
                options = widgetManager.getAppWidgetOptions(id)
            }
            if (options != null) {
                val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
                if (minWidth == 0) {
                    // No data , do no scaling
                    return 1f
                }

                val density = displayMetrics.density
                val minDigitalWidgetWidth = dpToPx(if (ThemeUtils.isTablet()) 300f else 206f, displayMetrics).toInt()
                var ratio = density * minWidth / minDigitalWidgetWidth
                ratio = Math.min(ratio, getHeightScaleRatio(context, displayMetrics, options, id))
                ratio *= .83f

                if (cityCount > 0) {
                    return Math.min(ratio, 1f)
                }

                ratio = Math.min(ratio, 1.6f)
                if (ThemeUtils.isPortrait()) {
                    ratio = Math.max(ratio, .71f)
                } else {
                    ratio = Math.max(ratio, .45f)
                }
                return ratio
            }
            return 1f
        }

        /**
         * Calculate the scale factor of the fonts in the list of  the widget using the widget height
         */
        private fun getHeightScaleRatio(context: Context, displayMetrics: DisplayMetrics, options: Bundle?,
                                        id: Int): Float {

            var options = options

            if (options == null) {
                val widgetManager = AppWidgetManager.getInstance(context)
                if (widgetManager == null) {
                    // no manager , do no scaling
                    return 1f
                }
                options = widgetManager.getAppWidgetOptions(id)
            }
            if (options != null) {
                val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
                if (minHeight == 0) {
                    // No data , do no scaling
                    return 1f
                }

                val density = displayMetrics.density
                val minDigitalWidgetHeight = dpToPx(if (ThemeUtils.isTablet()) 170f else 129f, displayMetrics).toInt()
                val ratio = density * minHeight / minDigitalWidgetHeight
                if (ThemeUtils.isPortrait()) {
                    return ratio * 1.75f
                }
                return ratio
            }
            return 1f
        }

        /**
         * Combine two 32-bit stable ids into a single 64-bit stable id.
         *
         * <p>The inputs are treated as unsigned 32-bit values: `a` occupies the high 32 bits
         * (bits 63..32) and `b` the low 32 bits (bits 31..0). If the combined result equals 0L
         * (reserved/fallback), the method returns 1L to avoid using 0 as a valid id.
         *
         * @param a stable 32-bit id (placed in the high part of the long)
         * @param b stable 32-bit id (placed in the low part of the long)
         * @return a non-zero 64-bit combined id (returns 1L if the combined value would be 0L)
         */
        @JvmStatic
        fun combineStableIds(a: Long, b: Long): Long {
            val combined = (a and 0xffffffffL shl 32) or (b and 0xffffffffL)
            return if (combined == 0L) 1L else combined
        }

        /**
         * Returns a stable identifier for a city based on its internal id.
         *
         * <p>Assumes city IDs follow the "C<number>" pattern (e.g. "C1", "C2").
         * Extracts the numeric part of the id and converts it to a long. If the city
         * object is null or the id is missing, the method returns 1L.
         *
         * @param city the City object to derive the stable id from (can be null)
         * @return a long representing the stable id extracted from the city id (or 1L as fallback)
         */
        @JvmStatic
        fun getStableIdForCity(city: City?): Long {
            if (city == null) {
                return 1L
            }

            val id = city.getId()
            // City IDs are in the format C1, C2, C3, etc., so remove everything that is not a number
            val digits = id.replace("\\D+".toRegex(), "")
            return digits.toLong()
        }

        /**
         * @param delta           the difference between the new and old widget count
         * @param eventCategoryId identifies the category of event to send
         */
        @JvmStatic
        fun updateWidgetCount(delta: Int, @StringRes eventCategoryId: Int) {
            var delta = delta
            while (delta > 0) {
                Events.sendEvent(eventCategoryId, R.string.action_create, 0)
                delta--
            }
            while (delta < 0) {
                Events.sendEvent(eventCategoryId, R.string.action_delete, 0)
                delta++
            }
        }

        /**
         * @return {@code true} if the widget is being hosted in a container where tapping is allowed
         */
        @JvmStatic
        fun isWidgetClickable(widgetManager: AppWidgetManager, widgetId: Int): Boolean {
            val wo = widgetManager.getAppWidgetOptions(widgetId)
            return wo != null && wo.getInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY, -1) != AppWidgetProviderInfo.WIDGET_CATEGORY_KEYGUARD
        }

        /**
         * This method assumes the given {@code view} has already been layed out.
         *
         * @return a Bitmap containing an image of the {@code view} at its current size
         */
        @JvmStatic
        fun createBitmap(view: View): Bitmap {
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            view.draw(canvas)
            return bitmap
        }

        /**
         * Creates a rounded icon with the specified dimensions, color, and corner radius.
         * <p>
         * This method generates a {@link Bitmap} with rounded corners using the given width,
         * height, fill color, and corner radius, then wraps it into an {@link Icon} object.
         * It is useful for dynamically creating background visuals for widgets.
         *
         * @param width  the width of the bitmap in pixels
         * @param height the height of the bitmap in pixels
         * @param color  the fill color of the rounded rectangle
         * @param radius the corner radius in pixels to apply to all four corners
         * @return an {@link Icon} containing the rounded bitmap
         */
        @JvmStatic
        fun createRoundedIcon(width: Int, height: Int, color: Int, radius: Int): Icon {
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.setColor(color)

            val rect = RectF(0f, 0f, width.toFloat(), height.toFloat())
            canvas.drawRoundRect(rect, radius.toFloat(), radius.toFloat(), paint)

            return Icon.createWithBitmap(bitmap)
        }

        /**
         * @return the default background color for day mode.
         */
        @JvmStatic
        fun getBackgroundColorDay(context: Context): Int {
            return if (SdkUtils.isAtLeastAndroid12())
                ContextCompat.getColor(context, android.R.color.system_accent2_50)
            else
                Color.TRANSPARENT
        }

        /**
         * @return the default background color for night mode.
         */
        @JvmStatic
        fun getBackgroundColorNight(context: Context): Int {
            return if (SdkUtils.isAtLeastAndroid12())
                ContextCompat.getColor(context, android.R.color.system_accent2_800)
            else
                Color.TRANSPARENT
        }

        /**
         * @return "11:59" or "23:59" in the current locale
         */
        @JvmStatic
        fun getLongestTimeString(clock: TextClock, includeSeconds: Boolean, isAmPmHidden: Boolean): CharSequence {
            val amPmRatio = if (isAmPmHidden) 0f else 0.4f
            val format: CharSequence = if (clock.is24HourModeEnabled())
                ClockUtils.get24ModeFormat(includeSeconds, false)
            else
                ClockUtils.get12ModeFormat(includeSeconds, amPmRatio, null, "sans-serif", Typeface.BOLD, false)
            val longestPMTime = Calendar.getInstance()

            longestPMTime.set(0, 0, 0, 23, 59)

            return DateFormat.format(format, longestPMTime)
        }

        /**
         * Configure the TextClock format on a RemoteViews instance.
         *
         * @param rv          {@link RemoteViews} to update
         * @param clockViewId the TextClock view id
         * @param amPmRatio   am/pm ratio for 12h format
         * @param showSeconds whether seconds should be shown
         */
        @JvmStatic
        fun applyClockFormat(rv: RemoteViews?, clockViewId: Int, amPmRatio: Float, showSeconds: Boolean) {
            if (rv == null || clockViewId == 0) {
                return
            }

            if (DataModel.getDataModel().is24HourFormat()) {
                rv.setCharSequence(clockViewId, METHOD_SET_FORMAT_24, ClockUtils.get24ModeFormat(showSeconds, false))
            } else {
                rv.setCharSequence(clockViewId, METHOD_SET_FORMAT_12, ClockUtils.get12ModeFormat(
                    showSeconds, amPmRatio, null, "sans-serif", Typeface.BOLD, false)
                )
            }
        }

        /**
         * @return The locale-specific date pattern.
         */
        @JvmStatic
        fun getDateFormat(context: Context, isAlarmVisible: Boolean): String {
            val locale = Utils.getLocaleFromContext(context)
            val skeleton = context.getString(if (isAlarmVisible)
                R.string.abbrev_wday_month_day_no_year
            else
                R.string.full_wday_month_day_no_year
            )
            val simpleDateFormat = SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
            val formattedDate = simpleDateFormat.format(Date())

            return FormattedTextUtils.capitalizeFirstLetter(formattedDate, locale)
        }

        /**
         * @return The text of the next alarm, written across multiple lines.
         */
        @JvmStatic
        fun getMultiLineNextAlarm(context: Context): String? {
            val instance = AlarmInstance.getNextFiringAlarm(context)
            if (instance != null) {
                val alarmCalendar = Calendar.getInstance(instance.getTimeZone())
                alarmCalendar.timeInMillis = instance.getAlarmTime().timeInMillis
                return getMultiLineFormattedTime(context, alarmCalendar)
            }
            return null
        }

        /**
         * @return the date and time of the next alarm formatted on two lines.
         */
        @JvmStatic
        fun getMultiLineFormattedTime(context: Context, alarmTime: Calendar): String {
            val timeZone = alarmTime.timeZone
            val now = Calendar.getInstance(timeZone)
            val today = now.clone() as Calendar
            val tomorrow = now.clone() as Calendar
            tomorrow.add(Calendar.DAY_OF_YEAR, 1)

            val is24HourFormat = DateFormat.is24HourFormat(context)
            val locale = Utils.getLocaleFromContext(context)

            val timeSkeleton = context.getString(if (is24HourFormat) R.string.time_24_hour else R.string.time_12_hour)
            val timePattern = DateFormat.getBestDateTimePattern(locale, timeSkeleton)
            val timeFormat = SimpleDateFormat(timePattern, locale)
            timeFormat.timeZone = timeZone

            var timeZoneSuffix = ""
            val rawSuffix = AlarmUtils.getAlarmTimeZoneSuffix(context, alarmTime)
            if (!TextUtils.isEmpty(rawSuffix)) {
                timeZoneSuffix = " (" + rawSuffix + ")"
            }

            val timeStr = timeFormat.format(alarmTime.time) + timeZoneSuffix

            val result: String

            if (AlarmUtils.isSameDayAndTimeZone(alarmTime, today)) {
                // Returns:  "Today
                //           8:30 AM"
                result = context.getString(R.string.alarm_today) + "\n" + timeStr
            } else if (AlarmUtils.isSameDayAndTimeZone(alarmTime, tomorrow)) {
                // Returns: "Tomorrow
                //           8:30 AM"
                result = context.getString(R.string.alarm_tomorrow) + "\n" + timeStr
            } else {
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
                    // Returns: "Sat, Oct 28
                    //             8:30 AM"
                    val isDifferentYear = now.get(Calendar.YEAR) != alarmTime.get(Calendar.YEAR)
                    val dateSkeleton = context.getString(if (isDifferentYear)
                        R.string.abbrev_wday_month_day_with_year
                    else
                        R.string.abbrev_wday_month_day_no_year)

                    val datePattern = DateFormat.getBestDateTimePattern(locale, dateSkeleton)
                    val dateFormat = SimpleDateFormat(datePattern, locale)
                    dateFormat.timeZone = timeZone
                    val dateStr = dateFormat.format(alarmTime.time)
                    result = dateStr + "\n" + timeStr
                } else {
                    // Returns: "Wed 8:30 AM"
                    val skeleton = context.getString(if (is24HourFormat) R.string.abbrev_wday_24_hour else R.string.abbrev_wday_12_hour)
                    val pattern = DateFormat.getBestDateTimePattern(locale, skeleton)
                    val shortFormat = SimpleDateFormat(pattern, locale)
                    shortFormat.timeZone = timeZone
                    result = shortFormat.format(alarmTime.time) + timeZoneSuffix
                }
            }

            return FormattedTextUtils.capitalizeFirstLetter(result, locale)
        }

        /**
         * Schedule alarm for daily widget update at midnight.
         */
        @JvmStatic
        fun scheduleDailyWidgetUpdate(context: Context, receiverClass: Class<out BroadcastReceiver>) {
            val calendar = Calendar.getInstance()
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)

            if (calendar.timeInMillis <= System.currentTimeMillis()) {
                calendar.add(Calendar.DAY_OF_YEAR, 1)
            }

            val intent = Intent(context, receiverClass)
            val pendingIntent = PendingIntent.getBroadcast(context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

            getAlarmManager(context).setExact(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pendingIntent)

            LogUtils.i("Alarm scheduled for widget receiver: " + receiverClass.getSimpleName())
        }

        /**
         * Helper method to cancel daily widget update.
         */
        @JvmStatic
        fun cancelDailyWidgetUpdate(context: Context, receiverClass: Class<out BroadcastReceiver>) {
            val intent = Intent(context, receiverClass)

            val pendingIntent = PendingIntent.getBroadcast(context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

            if (getAlarmManager(context) != null && pendingIntent != null) {
                getAlarmManager(context).cancel(pendingIntent)
                pendingIntent.cancel()
            }

            LogUtils.i("Alarm cancelled for widget receiver: " + receiverClass.getSimpleName())
        }

        /**
         * Retrieves the system AlarmManager service, which allows scheduling and managing alarms.
         *
         * @param context The Context used to access the system service.
         * @return The AlarmManager system service instance, which can be used to set, cancel, or query alarms.
         */
        @JvmStatic
        fun getAlarmManager(context: Context): AlarmManager {
            return context.applicationContext.getSystemService(AlarmManager::class.java)
        }

        /**
         * Helper method to update a widget.
         * <p>Note: The widget provider class must declare a public static method named
         * {@code updateAppWidget(Context, AppWidgetManager, int)}.</p>
         */
        @JvmStatic
        fun updateWidget(context: Context, widgetProviderClass: Class<*>) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val widget = ComponentName(context, widgetProviderClass)
            val widgetIds = appWidgetManager.getAppWidgetIds(widget)

            for (widgetId in widgetIds) {
                try {
                    // Use the static "updateAppWidget()" method on the appropriate provider
                    widgetProviderClass.getMethod(METHOD_UPDATE_APP_WIDGET, Context::class.java, AppWidgetManager::class.java, Int::class.java)
                        .invoke(null, context, appWidgetManager, widgetId)
                } catch (e: Exception) {
                    LogUtils.e("Error updating widget " + widgetProviderClass.getSimpleName(), e)
                }
            }
        }

        /**
         * Helper method to update a specific widget with a 600ms delay.
         */
        @JvmStatic
        fun scheduleWidgetUpdate(context: Context, widgetProviderClass: Class<*>) {
            AppExecutors.getMainThread().postDelayed({ updateWidget(context, widgetProviderClass) }, 600)
        }

        /**
         * Helper method to update all widgets.
         */
        @JvmStatic
        fun updateAllWidgets(context: Context) {
            val widgetProviders = arrayOf<Class<*>>(
                AnalogAppWidgetProvider::class.java,
                DigitalAppWidgetProvider::class.java,
                NextAlarmAppWidgetProvider::class.java,
                VerticalAppWidgetProvider::class.java
            )

            for (provider in widgetProviders) {
                updateWidget(context, provider)
            }
        }

        /**
         * Helper method to update all digital widgets.
         */
        @JvmStatic
        fun updateAllDigitalWidgets(context: Context) {
            val widgetProviders = arrayOf<Class<*>>(
                DigitalAppWidgetProvider::class.java,
                NextAlarmAppWidgetProvider::class.java,
                VerticalAppWidgetProvider::class.java
            )

            for (provider in widgetProviders) {
                updateWidget(context, provider)
            }
        }
    }
}
