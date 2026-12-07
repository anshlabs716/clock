// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.drawable.Icon
import android.widget.RemoteViews
import com.anshlabs.clock.DeskClock
import com.anshlabs.clock.DeskClockApplication.Companion.getDefaultSharedPreferences
import com.anshlabs.clock.R
import com.anshlabs.clock.data.WidgetDAO
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.WidgetUtils

/**
 * Abstract base class for analog app widget providers.
 *
 *
 * This class encapsulates the shared logic for rendering analog clock widgets,
 * including layout inflation and view configuration.
 *
 */
abstract class BaseAnalogAppWidgetProvider : AppWidgetProvider() {

    protected abstract fun getLayoutId(prefs: SharedPreferences): Int

    protected abstract fun getWidgetViewId(): Int

    protected abstract fun getDialIcon(context: Context, prefs: SharedPreferences): Icon

    protected abstract fun getHourHandIcon(context: Context, prefs: SharedPreferences): Icon

    protected abstract fun getMinuteHandIcon(context: Context, prefs: SharedPreferences): Icon

    protected abstract fun getSecondHandIcon(context: Context, prefs: SharedPreferences): Icon

    protected abstract fun isSecondHandDisplayed(prefs: SharedPreferences): Boolean

    protected abstract fun applyDialColor(dialIcon: Icon, prefs: SharedPreferences)

    protected abstract fun applyHourHandColor(hourHandIcon: Icon, prefs: SharedPreferences)

    protected abstract fun applyMinuteHandColor(minuteHandIcon: Icon, prefs: SharedPreferences)

    protected abstract fun applySecondHandColor(secondHandIcon: Icon, prefs: SharedPreferences)

    protected fun updateAnalogWidget(context: Context, wm: AppWidgetManager, widgetId: Int) {
        val prefs: SharedPreferences = getDefaultSharedPreferences(context)
        val views = relayoutWidget(context, prefs, wm, widgetId)
        wm.updateAppWidget(widgetId, views)
    }

    protected fun relayoutWidget(context: Context, prefs: SharedPreferences, wm: AppWidgetManager,
                                 widgetId: Int): RemoteViews {

        val rv = RemoteViews(context.packageName, getLayoutId(prefs))

        // Tapping on the widget opens the app (if not on the lock screen).
        if (WidgetUtils.isWidgetClickable(wm, widgetId)) {
            val openApp = Intent(context, DeskClock::class.java)
            val pi = PendingIntent.getActivity(context, 0, openApp, PendingIntent.FLAG_IMMUTABLE)
            rv.setOnClickPendingIntent(getWidgetViewId(), pi)
        }

        // Configure child views of the remote view for Android 12+.
        if (SdkUtils.isAtLeastAndroid12()) {
            val dialIcon = getDialIcon(context, prefs)
            val hourHandIcon = getHourHandIcon(context, prefs)
            val minuteHandIcon = getMinuteHandIcon(context, prefs)
            val secondHandIcon = getSecondHandIcon(context, prefs)

            rv.setIcon(getWidgetViewId(), "setDial", dialIcon)
            rv.setIcon(getWidgetViewId(), "setHourHand", hourHandIcon)
            rv.setIcon(getWidgetViewId(), "setMinuteHand", minuteHandIcon)

            applyDialColor(dialIcon, prefs)
            applyHourHandColor(hourHandIcon, prefs)
            applyMinuteHandColor(minuteHandIcon, prefs)

            if (isSecondHandDisplayed(prefs)) {
                rv.setIcon(getWidgetViewId(), "setSecondHand", secondHandIcon)
                applySecondHandColor(secondHandIcon, prefs)
            } else {
                rv.setIcon(getWidgetViewId(), "setSecondHand", null)
            }
        }

        return rv
    }

    /**
     * Called when widgets must provide remote views.
     */
    override fun onUpdate(context: Context, wm: AppWidgetManager, widgetIds: IntArray) {
        for (widgetId in widgetIds) {
            updateAnalogWidget(context, wm, widgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        LogUtils.i(javaClass.simpleName + " - onReceive: " + intent)

        super.onReceive(context, intent)

        val wm = AppWidgetManager.getInstance(context)
        if (wm == null) {
            return
        }

        val provider = ComponentName(context, javaClass)
        val widgetCount = wm.getAppWidgetIds(provider).size
        val delta = WidgetDAO.updateWidgetCount(getDefaultSharedPreferences(context), javaClass, widgetCount)

        WidgetUtils.updateWidgetCount(delta, R.string.category_analog_widget)
    }
}
