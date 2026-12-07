// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.widgets

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.app.PendingIntent.FLAG_NO_CREATE
import android.app.PendingIntent.FLAG_UPDATE_CURRENT
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT
import android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH
import android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT
import android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.Intent.ACTION_APPLICATION_LOCALE_CHANGED
import android.content.Intent.ACTION_CONFIGURATION_CHANGED
import android.content.Intent.ACTION_LOCALE_CHANGED
import android.content.Intent.ACTION_TIMEZONE_CHANGED
import android.content.Intent.ACTION_TIME_CHANGED
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.res.Resources
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.CalendarContract
import android.text.format.DateFormat
import android.util.ArraySet
import android.util.DisplayMetrics
import android.util.TypedValue
import android.util.TypedValue.COMPLEX_UNIT_PX
import android.view.LayoutInflater
import android.view.View
import android.view.View.GONE
import android.view.View.MeasureSpec.UNSPECIFIED
import android.view.View.VISIBLE
import android.widget.RemoteViews
import androidx.annotation.RequiresApi
import androidx.core.util.TypedValueCompat.dpToPx
import com.anshlabs.clock.DeskClock
import com.anshlabs.clock.DeskClockApplication.Companion.getDefaultSharedPreferences
import com.anshlabs.clock.R
import com.anshlabs.clock.base.AppExecutors
import com.anshlabs.clock.data.City
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.data.WidgetDAO
import com.anshlabs.clock.settings.PreferencesKeys.KEY_CITY_NOTE
import com.anshlabs.clock.utils.AlarmUtils
import com.anshlabs.clock.utils.ClockUtils
import com.anshlabs.clock.utils.LogUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.ThemeUtils
import com.anshlabs.clock.utils.Utils
import com.anshlabs.clock.utils.WidgetUtils
import com.anshlabs.clock.utils.WidgetUtils.Companion.EXTRA_CITY_INDEX
import com.anshlabs.clock.utils.WidgetUtils.Companion.EXTRA_WIDGET_ID
import com.anshlabs.clock.utils.WidgetUtils.Companion.METHOD_SET_TIME_ZONE
import com.anshlabs.clock.worldclock.CitySelectionActivity
import java.util.ArrayList
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.Objects
import java.util.Set
import java.util.TimeZone

/**
 * Abstract base class for digital app widget providers.
 *
 *
 * This class encapsulates the shared logic for rendering digital clock widgets,
 * including layout inflation, size optimization, and view configuration.
 * It supports both portrait and landscape orientations and handles system broadcasts
 * such as time changes, locale updates, and daily refreshes.
 *
 */
abstract class BaseDigitalAppWidgetProvider : AppWidgetProvider() {

    companion object {
        private val LOGGER = LogUtils.Logger("BaseDgtlWdgtProv")

        private var sReceiversRegistered = false

        /**
         * Intent action used for refreshing a world city display when any of them changes days or when
         * the default TimeZone changes days. This affects the widget display because the day-of-week is
         * only visible when the world city day-of-week differs from the default TimeZone's day-of-week.
         */
        private const val ACTION_ON_DAY_CHANGE = "com.anshlabs.clock.ON_DAY_CHANGE"

        /**
         * Intent used to deliver the [ACTION_ON_DAY_CHANGE] callback.
         */
        private val DAY_CHANGE_INTENT = Intent(ACTION_ON_DAY_CHANGE)

        @SuppressLint("UnspecifiedRegisterReceiverFlag")
        @JvmStatic
        private fun registerReceivers(context: Context, receiver: BroadcastReceiver) {
            if (sReceiversRegistered) return
            val intentFilter = IntentFilter()
            intentFilter.addAction(ACTION_CONFIGURATION_CHANGED)
            intentFilter.addAction(ACTION_ON_DAY_CHANGE)

            if (SdkUtils.isAtLeastAndroid13()) {
                context.applicationContext.registerReceiver(receiver, intentFilter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.applicationContext.registerReceiver(receiver, intentFilter)
            }
            sReceiversRegistered = true
        }
    }

    protected abstract fun getLayoutWithShadowId(): Int

    protected abstract fun getLayoutWithoutShadowId(): Int

    protected abstract fun getSizerLayoutWithShadowId(): Int

    protected abstract fun getSizerLayoutWithoutShadowId(): Int

    protected abstract fun getWidgetViewId(): Int

    protected abstract fun getClockViewId(): Int

    protected abstract fun getClockHoursViewId(): Int

    protected abstract fun getClockMinutesViewId(): Int

    protected abstract fun getTopDateViewId(): Int

    protected abstract fun getDateViewId(): Int

    protected abstract fun getNextAlarmIconId(): Int

    protected abstract fun getNextAlarmViewId(): Int
    protected abstract fun getTimeZoneViewId(): Int

    protected abstract fun getNoAlarmTitleViewId(): Int

    protected abstract fun getLabelIconViewId(): Int

    protected abstract fun getNextAlarmTitleViewId(): Int

    protected abstract fun getWorldCityListViewId(): Int

    protected abstract fun getClockCustomViewId(): Int

    protected abstract fun getClockHoursCustomViewId(): Int

    protected abstract fun getClockMinutesCustomViewId(): Int

    protected abstract fun getTopDateCustomViewId(): Int

    protected abstract fun getDateCustomViewId(): Int

    protected abstract fun getNextAlarmIconCustomId(): Int

    protected abstract fun getNextAlarmCustomViewId(): Int
    protected abstract fun getTimeZoneCustomViewId(): Int

    protected abstract fun getNoAlarmTitleCustomViewId(): Int

    protected abstract fun getLabelIconCustomViewId(): Int

    protected abstract fun getNextAlarmTitleCustomViewId(): Int

    protected abstract fun isTextUppercase(prefs: SharedPreferences): Boolean

    protected abstract fun isTextShadowDisplayed(prefs: SharedPreferences): Boolean

    protected abstract fun isCityFlagEnabled(prefs: SharedPreferences): Boolean

    protected abstract fun areWorldCitiesDisplayed(prefs: SharedPreferences): Boolean

    protected abstract fun isHorizontalPaddingApplied(prefs: SharedPreferences): Boolean

    protected abstract fun getMaxWidgetFontSize(prefs: SharedPreferences): Int

    protected abstract fun getFontScaleFactor(): Float

    protected abstract fun getNextAlarmTime(context: Context): String

    protected abstract fun getCityServiceClass(): Class<*>?

    protected abstract fun getCityLayoutId(): Int

    protected abstract fun isDefaultCityClockColor(prefs: SharedPreferences): Boolean

    protected abstract fun getCityClockColor(prefs: SharedPreferences): Int

    protected abstract fun isDefaultCityNameColor(prefs: SharedPreferences): Boolean

    protected abstract fun getCityNameColor(prefs: SharedPreferences): Int

    protected abstract fun isDefaultCityNoteColor(prefs: SharedPreferences): Boolean

    protected abstract fun getCityNoteColor(prefs: SharedPreferences): Int

    protected abstract fun bindDateClickAction(rv: RemoteViews, prefs: SharedPreferences,
                                               calendarPendingIntent: PendingIntent)

    protected abstract fun configureClock(rv: RemoteViews, prefs: SharedPreferences)

    protected abstract fun configureDate(rv: RemoteViews, context: Context, prefs: SharedPreferences,
                                         locale: Locale)

    protected abstract fun configureNextAlarm(rv: RemoteViews, context: Context, prefs: SharedPreferences,
                                              nextAlarmTime: String, timeZoneSuffix: String, locale: Locale)

    protected abstract fun configureNextAlarmTitle(rv: RemoteViews, prefs: SharedPreferences,
                                                   nextAlarmTime: String, nextAlarmTitle: String?, locale: Locale)

    protected abstract fun configureBackground(rv: RemoteViews, context: Context, prefs: SharedPreferences,
                                               displayMetrics: DisplayMetrics, widthPx: Int, heightPx: Int)

    protected abstract fun configureSizerClock(sizer: View, prefs: SharedPreferences)

    protected abstract fun configureSizerDate(sizer: View, context: Context, prefs: SharedPreferences,
                                              locale: Locale)

    protected abstract fun configureSizerNextAlarm(sizer: View, context: Context, prefs: SharedPreferences,
                                                   nextAlarmTime: String, timeZoneSuffix: String, locale: Locale)

    protected abstract fun configureSizerNextAlarmTitle(sizer: View, context: Context, prefs: SharedPreferences,
                                                        nextAlarmTime: String, locale: Locale)

    protected abstract fun configureClockForMeasurement(sizer: View, measuredSizes: DigitalWidgetSizes,
                                                        prefs: SharedPreferences)

    protected abstract fun configureDateForMeasurement(sizer: View, measuredSizes: DigitalWidgetSizes,
                                                       prefs: SharedPreferences)

    protected abstract fun configureNextAlarmForMeasurement(sizer: View, measuredSizes: DigitalWidgetSizes,
                                                            prefs: SharedPreferences)

    protected abstract fun finalizeMeasurement(sizer: View, measuredSizes: DigitalWidgetSizes,
                                               prefs: SharedPreferences)

    /**
     * Rebuild and update the widget for the given instance.
     *
     *
     *  * Take a stable snapshot of the selected cities and optionally prefix the home city.
     *  * Build RemoteViews for both portrait and landscape orientations.
     *  * On Android 12 and later, construct [RemoteViews.RemoteCollectionItems] from the
     * snapshot and assign the collection adapter to both orientation RemoteViews before
     * combining them.
     *  * Combine the two orientation RemoteViews into a single RemoteViews and call
     * [AppWidgetManager.updateAppWidget] to push the update.
     *  * On pre-Android 12 devices, call `AppWidgetManager.notifyAppWidgetViewDataChanged(int, int)`
     * after updating the RemoteViews.
     *
     *
     * @param context  application context; used to read preferences and resources
     * @param wm       AppWidgetManager instance used to query options and push updates
     * @param widgetId id of the widget instance to update
     * @param options  widget options bundle (can be `null`; the method will query the manager)
     */
    protected fun relayoutWidget(context: Context, wm: AppWidgetManager, widgetId: Int, options: Bundle) {
        val appContext = context.applicationContext
        val prefs: SharedPreferences = getDefaultSharedPreferences(appContext)
        val localizedContext = Utils.getLocalizedContext(appContext, SettingsDAO.getLanguageCode(prefs))
        val appLocale = Utils.getLocaleFromContext(localizedContext)
        val displayMetrics = appContext.resources.displayMetrics
        val dataModel = DataModel.getDataModel()
        val cities: MutableList<City> = ArrayList(dataModel.getSelectedCities())
        val home = dataModel.getHomeCity()
        val showHomeClock = SettingsDAO.getShowHomeClock(appContext, prefs)

        if (showHomeClock) {
            cities.add(0, home)
        }

        updateDayChangeCallback(appContext)

        AppExecutors.getBackgroundPool().execute {
            val portrait = buildRemoteViewsForOrientation(
                localizedContext, prefs, displayMetrics, wm, appLocale, widgetId, options, true, cities)
            val landscape = buildRemoteViewsForOrientation(
                localizedContext, prefs, displayMetrics, wm, appLocale, widgetId, options, false, cities)

            if (SdkUtils.isAtLeastAndroid12()) {
                if (cities.isEmpty()) {
                    val widget = RemoteViews(landscape, portrait)
                    wm.updateAppWidget(widgetId, widget)
                    return@execute
                }

                val items = buildRemoteCollectionItemsForCities(localizedContext, prefs, displayMetrics, appLocale, widgetId, cities)
                portrait.setRemoteAdapter(getWorldCityListViewId(), items)
                landscape.setRemoteAdapter(getWorldCityListViewId(), items)
            }

            val widget = RemoteViews(landscape, portrait)
            wm.updateAppWidget(widgetId, widget)

            if (SdkUtils.isBeforeAndroid12()) {
                //noinspection deprecation
                wm.notifyAppWidgetViewDataChanged(widgetId, getWorldCityListViewId())
            }
        }
    }

    /**
     * Compute optimal font and icon sizes offscreen for the given orientation.
     */
    protected fun buildRemoteViewsForOrientation(context: Context, prefs: SharedPreferences,
                                                 displayMetrics: DisplayMetrics, wm: AppWidgetManager,
                                                 locale: Locale, widgetId: Int, options: Bundle?, portrait: Boolean,
                                                 cities: List<City>): RemoteViews {

        // Create a remote view for the digital clock.
        val rv = RemoteViews(context.packageName, if (isTextShadowDisplayed(prefs))
            getLayoutWithShadowId()
        else
            getLayoutWithoutShadowId())

        // Tapping on the widget opens the app or the calendar (if not on the lock screen).
        if (WidgetUtils.isWidgetClickable(wm, widgetId)) {
            val clockIntent = getClockIntent(context)
            val clockPendingIntent = PendingIntent.getActivity(context, widgetId, clockIntent, PendingIntent.FLAG_IMMUTABLE)

            rv.setOnClickPendingIntent(getWidgetViewId(), clockPendingIntent)

            val calendarUri = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build()
            val calendarIntent = Intent(Intent.ACTION_VIEW)
            calendarIntent.data = calendarUri
            calendarIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK

            val calendarPendingIntent = PendingIntent.getActivity(context, 1, calendarIntent, PendingIntent.FLAG_IMMUTABLE)

            bindDateClickAction(rv, prefs, calendarPendingIntent)
        }

        // Configure child views of the remote view.
        val options = options ?: wm.getAppWidgetOptions(widgetId)

        // Compute optimal font sizes and icon sizes to fit within the widget bounds.
        val nextAlarmTime = getNextAlarmTime(context)
        val timeZoneSuffix = AlarmUtils.getNextAlarmTimeZoneSuffix(context)
        val nextAlarmTitle = AlarmUtils.getNextAlarmTitle(context)

        configureClock(rv, prefs)
        configureDate(rv, context, prefs, locale)
        configureNextAlarm(rv, context, prefs, nextAlarmTime, timeZoneSuffix, locale)
        configureNextAlarmTitle(rv, prefs, nextAlarmTime, nextAlarmTitle, locale)

        // Fetch the widget size selected by the user.
        val density = displayMetrics.density
        val minWidthPx = (density * options.getInt(OPTION_APPWIDGET_MIN_WIDTH)).toInt()
        val minHeightPx = (density * options.getInt(OPTION_APPWIDGET_MIN_HEIGHT)).toInt()
        val maxWidthPx = (density * options.getInt(OPTION_APPWIDGET_MAX_WIDTH)).toInt()
        val maxHeightPx = (density * options.getInt(OPTION_APPWIDGET_MAX_HEIGHT)).toInt()
        val targetWidthPx = if (portrait) minWidthPx else maxWidthPx
        val targetHeightPx = if (portrait) maxHeightPx else minHeightPx
        val largestClockFontSizePx = dpToPx((if (areWorldCitiesDisplayed(prefs) && cities.isNotEmpty())
            80
        else
            getMaxWidgetFontSize(prefs)).toFloat(), displayMetrics).toInt()

        // Create a size template that describes the widget bounds.
        val template = DigitalWidgetSizes(targetWidthPx, targetHeightPx, largestClockFontSizePx)
        val sizes = optimizeSizes(context, prefs, displayMetrics, template, nextAlarmTime, timeZoneSuffix, locale)
        if (LOGGER.isVerboseLoggable()) {
            LOGGER.v(sizes.toString())
        }

        // Apply the computed sizes to the remote views.
        configureBackground(rv, context, prefs, displayMetrics, targetWidthPx, targetHeightPx)
        configureSizes(rv, sizes)
        configureBitmaps(rv, sizes)
        configureWorldCityList(rv, context, prefs, displayMetrics, wm, locale, widgetId, sizes, cities)

        return rv
    }

    protected open fun getClockIntent(context: Context): Intent {
        return Intent(context, DeskClock::class.java)
    }

    protected fun configureSizes(rv: RemoteViews, sizes: DigitalWidgetSizes) {
        safeSetTextSize(rv, getClockViewId(), sizes.mWidgetFontSizePx.toFloat())
        safeSetTextSize(rv, getClockHoursViewId(), sizes.mWidgetFontSizePx.toFloat())
        safeSetTextSize(rv, getClockMinutesViewId(), sizes.mWidgetFontSizePx.toFloat())
        safeSetTextSize(rv, getTopDateViewId(), sizes.mFontSizePx.toFloat())
        safeSetTextSize(rv, getDateViewId(), sizes.mFontSizePx.toFloat())
        safeSetTextSize(rv, getNextAlarmViewId(), sizes.mFontSizePx.toFloat())
        safeSetTextSize(rv, getTimeZoneViewId(), sizes.mTimeZoneFontSizePx.toFloat())
        safeSetTextSize(rv, getNoAlarmTitleViewId(), sizes.mFontSizePx.toFloat())
        safeSetTextSize(rv, getNextAlarmTitleViewId(), sizes.mFontSizePx.toFloat())

        safeSetTextSize(rv, getClockCustomViewId(), sizes.mWidgetFontSizePx.toFloat())
        safeSetTextSize(rv, getClockHoursCustomViewId(), sizes.mWidgetFontSizePx.toFloat())
        safeSetTextSize(rv, getClockMinutesCustomViewId(), sizes.mWidgetFontSizePx.toFloat())
        safeSetTextSize(rv, getTopDateCustomViewId(), sizes.mFontSizePx.toFloat())
        safeSetTextSize(rv, getDateCustomViewId(), sizes.mFontSizePx.toFloat())
        safeSetTextSize(rv, getNextAlarmCustomViewId(), sizes.mFontSizePx.toFloat())
        safeSetTextSize(rv, getTimeZoneCustomViewId(), sizes.mTimeZoneFontSizePx.toFloat())
        safeSetTextSize(rv, getNoAlarmTitleCustomViewId(), sizes.mFontSizePx.toFloat())
        safeSetTextSize(rv, getNextAlarmTitleCustomViewId(), sizes.mFontSizePx.toFloat())
    }

    protected fun configureBitmaps(rv: RemoteViews, sizes: DigitalWidgetSizes) {
        safeSetImageBitmap(rv, getNextAlarmIconId(), sizes.mIconBitmap)
        safeSetImageBitmap(rv, getNextAlarmIconCustomId(), sizes.mIconBitmap)
        safeSetImageBitmap(rv, getLabelIconViewId(), sizes.mLabelBitmap)
        safeSetImageBitmap(rv, getLabelIconCustomViewId(), sizes.mLabelBitmap)
    }

    protected fun safeSetTextSize(rv: RemoteViews, viewId: Int, sizePx: Float) {
        if (viewId != 0) {
            rv.setTextViewTextSize(viewId, COMPLEX_UNIT_PX, sizePx)
        }
    }

    protected fun safeSetImageBitmap(rv: RemoteViews, viewId: Int, bitmap: Bitmap?) {
        if (viewId != 0 && bitmap != null) {
            rv.setImageViewBitmap(viewId, bitmap)
        }
    }

    protected fun configureWorldCityList(rv: RemoteViews, context: Context, prefs: SharedPreferences,
                                         displayMetrics: DisplayMetrics, wm: AppWidgetManager, locale: Locale,
                                         widgetId: Int, sizes: DigitalWidgetSizes, cities: List<City>) {

        if (getCityServiceClass() == null) {
            return
        }

        val smallestWorldCityListSizePx = dpToPx(80f, displayMetrics).toInt()
        if (!SettingsDAO.isClockTabVisible(prefs)
            || !areWorldCitiesDisplayed(prefs)
            || cities.isEmpty()
            || sizes.getListHeight() <= smallestWorldCityListSizePx) {
            rv.setViewVisibility(getWorldCityListViewId(), GONE)
            return
        }

        rv.setViewVisibility(getWorldCityListViewId(), VISIBLE)

        if (SdkUtils.isAtLeastAndroid12()) {
            val items = buildRemoteCollectionItemsForCities(context, prefs, displayMetrics, locale, widgetId, cities)
            rv.setRemoteAdapter(getWorldCityListViewId(), items)
        } else {
            val intent = Intent(context, getCityServiceClass())
            intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            intent.data = Uri.parse(intent.toUri(Intent.URI_INTENT_SCHEME))
            //noinspection deprecation
            rv.setRemoteAdapter(getWorldCityListViewId(), intent)
        }

        if (WidgetUtils.isWidgetClickable(wm, widgetId)) {
            val selectCity = Intent(context, CitySelectionActivity::class.java)
            val pi = PendingIntent.getActivity(context, widgetId, selectCity, PendingIntent.FLAG_IMMUTABLE)
            rv.setPendingIntentTemplate(getWorldCityListViewId(), pi)
        }
    }

    /**
     * Inflate an offscreen copy of the widget views. Binary search through the range of sizes until
     * the optimal sizes that fit within the widget bounds are located.
     */
    protected fun optimizeSizes(context: Context, prefs: SharedPreferences,
                                displayMetrics: DisplayMetrics, template: DigitalWidgetSizes,
                                nextAlarmTime: String, timeZoneSuffix: String, locale: Locale): DigitalWidgetSizes {

        // Inflate a test layout to compute sizes at different font sizes.
        val inflater = LayoutInflater.from(context)
        @SuppressLint("InflateParams")
        val sizer = inflater.inflate(if (isTextShadowDisplayed(prefs))
            getSizerLayoutWithShadowId()
        else
            getSizerLayoutWithoutShadowId(), null)

        val horizontalPadding = dpToPx((if (isHorizontalPaddingApplied(prefs)) 20 else 0).toFloat(), displayMetrics).toInt()
        sizer.setPadding(horizontalPadding, 0, horizontalPadding, 0)

        configureSizerClock(sizer, prefs)
        configureSizerDate(sizer, context, prefs, locale)
        configureSizerNextAlarm(sizer, context, prefs, nextAlarmTime, timeZoneSuffix, locale)
        configureSizerNextAlarmTitle(sizer, context, prefs, nextAlarmTime, locale)

        // Measure the widget at the largest possible size.
        var high = measure(template, template.getLargestFontSizePx(), sizer, prefs)
        if (!high.hasViolations()) {
            return high
        }

        // Measure the widget at the smallest possible size.
        var low = measure(template, template.getSmallestFontSizePx(), sizer, prefs)
        if (low.hasViolations()) {
            return low
        }

        // Binary search between the smallest and largest sizes until an optimum size is found.
        while (low.getWidgetFontSizePx() != high.getWidgetFontSizePx()) {
            val midFontSize = (low.getWidgetFontSizePx() + high.getWidgetFontSizePx()) / 2
            if (midFontSize == low.getWidgetFontSizePx()) return low

            val midSize = measure(template, midFontSize, sizer, prefs)
            if (midSize.hasViolations()) {
                high = midSize
            } else {
                low = midSize
            }
        }

        return low
    }

    /**
     * Compute all font and icon sizes based on the given `clockFontSize` and apply them to
     * the offscreen `sizer` view. Measure the `sizer` view and return the resulting
     * size measurements.
     */
    protected fun measure(template: DigitalWidgetSizes, widgetFontSize: Int, sizer: View,
                          prefs: SharedPreferences): DigitalWidgetSizes {

        // Create a copy of the given template sizes.
        val measuredSizes = template.newSize()

        // Adjust the font sizes.
        measuredSizes.setWidgetFontSizePx(widgetFontSize, getFontScaleFactor())

        // Configure items to display the widest strings.
        configureClockForMeasurement(sizer, measuredSizes, prefs)
        configureDateForMeasurement(sizer, measuredSizes, prefs)
        configureNextAlarmForMeasurement(sizer, measuredSizes, prefs)

        // Measure and layout the sizer.
        val widthSize = View.MeasureSpec.getSize(measuredSizes.mTargetWidthPx)
        val heightSize = View.MeasureSpec.getSize(measuredSizes.mTargetHeightPx)
        val widthMeasureSpec = View.MeasureSpec.makeMeasureSpec(widthSize, UNSPECIFIED)
        val heightMeasureSpec = View.MeasureSpec.makeMeasureSpec(heightSize, UNSPECIFIED)

        sizer.measure(widthMeasureSpec, heightMeasureSpec)
        sizer.layout(0, 0, sizer.measuredWidth, sizer.measuredHeight)

        // Copy the measurements into the result object.
        measuredSizes.mMeasuredWidthPx = sizer.measuredWidth
        measuredSizes.mMeasuredHeightPx = sizer.measuredHeight

        finalizeMeasurement(sizer, measuredSizes, prefs)

        return measuredSizes
    }

    /**
     * Build the RemoteCollectionItems representing the rows of the widget city list.
     *
     *
     * For each pair of cities (left/right) this method creates a RemoteViews for the row,
     * configures texts, formats and fill-in intents, and collects them into a RemoteCollectionItems
     * object returned to the system.
     *
     * @param context  context used to access resources and services
     * @param prefs    the [SharedPreferences] containing user preferences
     * @param widgetId id of the widget for which the collection is built
     * @param cities   list of cities to display (order and possible presence of the home city)
     * @return RemoteViews.RemoteCollectionItems ready to be passed to RemoteViews.setRemoteAdapter(...)
     */
    @RequiresApi(api = Build.VERSION_CODES.S)
    private fun buildRemoteCollectionItemsForCities(context: Context,
                                                    prefs: SharedPreferences,
                                                    displayMetrics: DisplayMetrics,
                                                    locale: Locale, widgetId: Int,
                                                    cities: List<City>?): RemoteViews.RemoteCollectionItems {

        val builder = RemoteViews.RemoteCollectionItems.Builder()
        if (cities == null || cities.isEmpty()) {
            return builder.build()
        }

        val isTablet = ThemeUtils.isTablet()
        val shadowEnabled = isTextShadowDisplayed(prefs)
        val isTextUppercase = isTextUppercase(prefs)
        val is24HourFormat = DateFormat.is24HourFormat(context)

        val hour12FontSize = dpToPx((if (isTablet) 52 else 32).toFloat(), displayMetrics)
        val hour24FontSize = dpToPx((if (isTablet) 65 else 40).toFloat(), displayMetrics)
        val cityAndDayFontSize = dpToPx((if (isTablet) 20 else 14).toFloat(), displayMetrics)

        val totalRows = Math.ceil(cities.size.toDouble() / 2).toInt()
        var rowIndex = 0

        val localCal = Calendar.getInstance(TimeZone.getDefault())

        var i = 0
        while (i < cities.size) {
            val left = cities[i]
            val right = if (i + 1 < cities.size) cities[i + 1] else null

            val rowRv = RemoteViews(context.packageName, getCityLayoutId())
            val fontScale = WidgetUtils.getScaleRatio(context, displayMetrics, null, widgetId, cities.size)

            if (right != null) {
                rowRv.setViewVisibility(R.id.twoColumnContainer, View.VISIBLE)
                rowRv.setViewVisibility(R.id.singleColumnContainer, View.GONE)

                fillColumn(context, prefs, rowRv, left, locale, localCal, i, widgetId, true, false, shadowEnabled,
                    isTextUppercase, is24HourFormat, hour12FontSize, hour24FontSize, cityAndDayFontSize, fontScale,
                    isDefaultCityClockColor(prefs), getCityClockColor(prefs), isDefaultCityNameColor(prefs), getCityNameColor(prefs),
                    isDefaultCityNoteColor(prefs), getCityNoteColor(prefs), isCityFlagEnabled(prefs))

                fillColumn(context, prefs, rowRv, right, locale, localCal, i + 1, widgetId, false, false,
                    shadowEnabled, isTextUppercase, is24HourFormat, hour12FontSize, hour24FontSize, cityAndDayFontSize, fontScale,
                    isDefaultCityClockColor(prefs), getCityClockColor(prefs), isDefaultCityNameColor(prefs), getCityNameColor(prefs),
                    isDefaultCityNoteColor(prefs), getCityNoteColor(prefs), isCityFlagEnabled(prefs))
            } else {
                rowRv.setViewVisibility(R.id.twoColumnContainer, View.GONE)
                rowRv.setViewVisibility(R.id.singleColumnContainer, View.VISIBLE)

                fillColumn(context, prefs, rowRv, left, locale, localCal, i, widgetId, true, true, shadowEnabled,
                    isTextUppercase, is24HourFormat, hour12FontSize, hour24FontSize, cityAndDayFontSize, fontScale,
                    isDefaultCityClockColor(prefs), getCityClockColor(prefs), isDefaultCityNameColor(prefs), getCityNameColor(prefs),
                    isDefaultCityNoteColor(prefs), getCityNoteColor(prefs), isCityFlagEnabled(prefs))
            }

            val lastRow = (rowIndex == totalRows - 1)
            rowRv.setViewVisibility(R.id.citySpacer, if (lastRow) View.GONE else View.VISIBLE)

            val leftId = if (left != null) WidgetUtils.getStableIdForCity(left) else 0L
            val rightId = if (right != null) WidgetUtils.getStableIdForCity(right) else 0L
            val rowStableId = WidgetUtils.combineStableIds(leftId, rightId)
            builder.addItem(rowStableId, rowRv)

            i += 2
            rowIndex++
        }

        return builder.build()
    }

    /**
     * Fill a column (left, right or single) of a city list row.
     *
     *
     * Configures the clock (12/24h format, timezone), the city name and optional day label,
     * applies sizes and colors, manages the container visibility and prepares the click fill‑in intent.
     *
     * @param rowRv                   RemoteViews representing the row to populate
     * @param city                    City object to display in the column (can be null to hide the column)
     * @param cityIndex               index of the city in the list (used for the fill‑in intent)
     * @param widgetId                id of the widget (used for the fill‑in intent)
     * @param isLeft                  true if the column is the left column
     * @param isSingle                true if the column is the single-column layout
     * @param shadowEnabled           true to use the shadowed variant
     * @param isTextUppercase         true to display text in uppercase
     * @param is24HourFormat          true for 24-hour format, false for 12-hour
     * @param hour12FontSize          font size for 12-hour format (px)
     * @param hour24FontSize          font size for 24-hour format (px)
     * @param cityAndDayFontSize      font size for city name and day label (px)
     * @param fontScale               scale factor applied to font sizes
     * @param useDefaultClockColor    true if the default clock color is used
     * @param customClockColor        custom color for the clock text
     * @param useDefaultCityNameColor true if the default city name color is used
     * @param customCityNameColor     custom color for the city name and day text
     * @param useDefaultCityNoteColor true if the default city note color is used
     * @param customCityNoteColor     custom color for the city note
     * @param context                 context used to access resources
     * @param localCal                local Calendar used to determine whether to show the day label
     */
    private fun fillColumn(context: Context, prefs: SharedPreferences, rowRv: RemoteViews, city: City?,
                           locale: Locale, localCal: Calendar, cityIndex: Int, widgetId: Int, isLeft: Boolean,
                           isSingle: Boolean, shadowEnabled: Boolean, isTextUppercase: Boolean, is24HourFormat: Boolean,
                           hour12FontSize: Float, hour24FontSize: Float, cityAndDayFontSize: Float, fontScale: Float,
                           useDefaultClockColor: Boolean, customClockColor: Int, useDefaultCityNameColor: Boolean,
                           customCityNameColor: Int, useDefaultCityNoteColor: Boolean,
                           customCityNoteColor: Int, isCityFlagEnabled: Boolean) {

        if (city == null) {
            // Hide the corresponding container
            if (isSingle) {
                rowRv.setViewVisibility(R.id.singleContainer, View.GONE)
            } else if (isLeft) {
                rowRv.setViewVisibility(R.id.leftContainer, View.GONE)
            } else {
                rowRv.setViewVisibility(R.id.rightContainer, View.GONE)
            }
            return
        }

        // Choice of IDs according to left/right/single, shadow and default color
        val clockId: Int
        val nameId: Int
        val dayId: Int
        val noteId: Int
        val containerId: Int
        val clockIdsGroup: IntArray
        val nameIdsGroup: IntArray
        val dayIdsGroup: IntArray
        val noteIdsGroup: IntArray

        if (isSingle) {
            clockIdsGroup = intArrayOf(R.id.singleClock, R.id.singleClockNoShadow,
                R.id.singleClockForCustomColor, R.id.singleClockNoShadowForCustomColor)
            clockId = if (useDefaultClockColor)
                (if (shadowEnabled) R.id.singleClock else R.id.singleClockNoShadow)
            else
                (if (shadowEnabled) R.id.singleClockForCustomColor else R.id.singleClockNoShadowForCustomColor)

            nameIdsGroup = intArrayOf(R.id.singleCityName, R.id.singleCityNameNoShadow,
                R.id.singleCityNameForCustomColor, R.id.singleCityNameNoShadowForCustomColor)
            nameId = if (useDefaultCityNameColor)
                (if (shadowEnabled) R.id.singleCityName else R.id.singleCityNameNoShadow)
            else
                (if (shadowEnabled) R.id.singleCityNameForCustomColor else R.id.singleCityNameNoShadowForCustomColor)

            dayIdsGroup = intArrayOf(R.id.singleCityDay, R.id.singleCityDayNoShadow,
                R.id.singleCityDayForCustomColor, R.id.singleCityDayNoShadowForCustomColor)
            dayId = if (useDefaultCityNameColor)
                (if (shadowEnabled) R.id.singleCityDay else R.id.singleCityDayNoShadow)
            else
                (if (shadowEnabled) R.id.singleCityDayForCustomColor else R.id.singleCityDayNoShadowForCustomColor)

            noteIdsGroup = intArrayOf(R.id.singleCityNote, R.id.singleCityNoteNoShadow,
                R.id.singleCityNoteForCustomColor, R.id.singleCityNoteNoShadowForCustomColor)
            noteId = if (useDefaultCityNoteColor)
                (if (shadowEnabled) R.id.singleCityNote else R.id.singleCityNoteNoShadow)
            else
                (if (shadowEnabled) R.id.singleCityNoteForCustomColor else R.id.singleCityNoteNoShadowForCustomColor)

            containerId = R.id.singleContainer
        } else if (isLeft) {
            clockIdsGroup = intArrayOf(R.id.leftClock, R.id.leftClockNoShadow,
                R.id.leftClockForCustomColor, R.id.leftClockNoShadowForCustomColor)
            clockId = if (useDefaultClockColor)
                (if (shadowEnabled) R.id.leftClock else R.id.leftClockNoShadow)
            else
                (if (shadowEnabled) R.id.leftClockForCustomColor else R.id.leftClockNoShadowForCustomColor)

            nameIdsGroup = intArrayOf(R.id.cityNameLeft, R.id.cityNameLeftNoShadow,
                R.id.cityNameLeftForCustomColor, R.id.cityNameLeftNoShadowForCustomColor)

            nameId = if (useDefaultCityNameColor)
                (if (shadowEnabled) R.id.cityNameLeft else R.id.cityNameLeftNoShadow)
            else
                (if (shadowEnabled) R.id.cityNameLeftForCustomColor else R.id.cityNameLeftNoShadowForCustomColor)

            dayIdsGroup = intArrayOf(R.id.cityDayLeft, R.id.cityDayLeftNoShadow,
                R.id.cityDayLeftForCustomColor, R.id.cityDayLeftNoShadowForCustomColor)

            dayId = if (useDefaultCityNameColor)
                (if (shadowEnabled) R.id.cityDayLeft else R.id.cityDayLeftNoShadow)
            else
                (if (shadowEnabled) R.id.cityDayLeftForCustomColor else R.id.cityDayLeftNoShadowForCustomColor)

            noteIdsGroup = intArrayOf(R.id.cityNoteLeft, R.id.cityNoteLeftNoShadow,
                R.id.cityNoteLeftForCustomColor, R.id.cityNoteLeftNoShadowForCustomColor)
            noteId = if (useDefaultCityNoteColor)
                (if (shadowEnabled) R.id.cityNoteLeft else R.id.cityNoteLeftNoShadow)
            else
                (if (shadowEnabled) R.id.cityNoteLeftForCustomColor else R.id.cityNoteLeftNoShadowForCustomColor)

            containerId = R.id.leftContainer
        } else {
            clockIdsGroup = intArrayOf(R.id.rightClock, R.id.rightClockNoShadow,
                R.id.rightClockForCustomColor, R.id.rightClockNoShadowForCustomColor)
            clockId = if (useDefaultClockColor)
                (if (shadowEnabled) R.id.rightClock else R.id.rightClockNoShadow)
            else
                (if (shadowEnabled) R.id.rightClockForCustomColor else R.id.rightClockNoShadowForCustomColor)

            nameIdsGroup = intArrayOf(R.id.cityNameRight, R.id.cityNameRightNoShadow,
                R.id.cityNameRightForCustomColor, R.id.cityNameRightNoShadowForCustomColor)
            nameId = if (useDefaultCityNameColor)
                (if (shadowEnabled) R.id.cityNameRight else R.id.cityNameRightNoShadow)
            else
                (if (shadowEnabled) R.id.cityNameRightForCustomColor else R.id.cityNameRightNoShadowForCustomColor)

            dayIdsGroup = intArrayOf(R.id.cityDayRight, R.id.cityDayRightNoShadow,
                R.id.cityDayRightForCustomColor, R.id.cityDayRightNoShadowForCustomColor)
            dayId = if (useDefaultCityNameColor)
                (if (shadowEnabled) R.id.cityDayRight else R.id.cityDayRightNoShadow)
            else
                (if (shadowEnabled) R.id.cityDayRightForCustomColor else R.id.cityDayRightNoShadowForCustomColor)

            noteIdsGroup = intArrayOf(R.id.cityNoteRight, R.id.cityNoteRightNoShadow,
                R.id.cityNoteRightForCustomColor, R.id.cityNoteRightNoShadowForCustomColor)
            noteId = if (useDefaultCityNoteColor)
                (if (shadowEnabled) R.id.cityNoteRight else R.id.cityNoteRightNoShadow)
            else
                (if (shadowEnabled) R.id.cityNoteRightForCustomColor else R.id.cityNoteRightNoShadowForCustomColor)

            containerId = R.id.rightContainer
        }

        rowRv.setViewVisibility(containerId, View.VISIBLE)

        // Hide inactive variants, show active ones
        showActiveVariant(rowRv, clockId, *clockIdsGroup)
        showActiveVariant(rowRv, nameId, *nameIdsGroup)
        showActiveVariant(rowRv, dayId, *dayIdsGroup)
        showActiveVariant(rowRv, noteId, *noteIdsGroup)

        // Time format
        WidgetUtils.applyClockFormat(rowRv, clockId, 0.4f, false)

        rowRv.setString(clockId, METHOD_SET_TIME_ZONE, city.getTimeZone().id)
        rowRv.setTextViewTextSize(clockId, TypedValue.COMPLEX_UNIT_PX, (if (is24HourFormat) hour24FontSize else hour12FontSize) * fontScale)
        if (!useDefaultClockColor) {
            rowRv.setTextColor(clockId, customClockColor)
        }

        val isRtl = Resources.getSystem().configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
        val bidiMarker = if (isRtl) "\u200F" else "\u200E"

        // City name
        var cityName = city.getName()
        if (isCityFlagEnabled) {
            cityName = bidiMarker + city.getCountryFlag() + " " + cityName
        }

        rowRv.setTextViewTextSize(nameId, TypedValue.COMPLEX_UNIT_PX, cityAndDayFontSize * fontScale)
        rowRv.setTextViewText(nameId, if (isTextUppercase) cityName.uppercase(locale) else cityName)
        if (!useDefaultCityNameColor) {
            rowRv.setTextColor(nameId, customCityNameColor)
        }

        // Day if different
        val cityCal = Calendar.getInstance(city.getTimeZone())
        val displayDay = localCal.get(Calendar.DAY_OF_WEEK) != cityCal.get(Calendar.DAY_OF_WEEK)
        if (displayDay) {
            val weekday = cityCal.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, locale)
            val slashDay = bidiMarker + context.getString(R.string.world_day_of_week_label, weekday)

            rowRv.setTextViewText(dayId, if (isTextUppercase) slashDay.uppercase(locale) else slashDay)
            rowRv.setTextViewTextSize(dayId, TypedValue.COMPLEX_UNIT_PX, cityAndDayFontSize * fontScale)
            if (!useDefaultCityNameColor) {
                rowRv.setTextColor(dayId, customCityNameColor)
            }
        }
        rowRv.setViewVisibility(dayId, if (displayDay) View.VISIBLE else View.GONE)

        // City note
        val cityNote = prefs.getString(KEY_CITY_NOTE + city.getId(), null)
        val displayCityNote = cityNote != null && SettingsDAO.isCityNoteEnabled(prefs)
        if (displayCityNote) {
            rowRv.setTextViewTextSize(noteId, TypedValue.COMPLEX_UNIT_PX, cityAndDayFontSize * fontScale)
            rowRv.setTextViewText(noteId, if (isTextUppercase) cityNote!!.uppercase(locale) else cityNote)
            if (!useDefaultCityNoteColor) {
                rowRv.setTextColor(noteId, customCityNoteColor)
            }
        }
        rowRv.setViewVisibility(noteId, if (displayCityNote) View.VISIBLE else View.GONE)

        // Fill-in intent
        val fill = Intent()
        fill.putExtra(EXTRA_CITY_INDEX, cityIndex)
        fill.putExtra(EXTRA_WIDGET_ID, widgetId)
        rowRv.setOnClickFillInIntent(containerId, fill)

        if (isSingle) {
            rowRv.setOnClickFillInIntent(R.id.rightSpacer, fill)
        }
    }

    /**
     * Show the active variant of a view and hide the inactive variants.
     *
     *
     * Hides all views specified by `inactiveIds` (visibility = GONE)
     * then makes the view specified by `activeId` visible (visibility = VISIBLE).
     *
     * @param rv            RemoteViews containing the views to modify
     * @param activeId      id of the view to activate (VISIBLE)
     * @param allVariantIds ids of all views
     */
    private fun showActiveVariant(rv: RemoteViews, activeId: Int, vararg allVariantIds: Int) {
        for (id in allVariantIds) {
            if (id != activeId) {
                rv.setViewVisibility(id, View.GONE)
            }
        }

        rv.setViewVisibility(activeId, View.VISIBLE)
    }


    override fun onEnabled(context: Context) {
        super.onEnabled(context)

        // Schedule the day-change callback if necessary.
        updateDayChangeCallback(context)

        // Schedule alarm for daily widget update at midnight
        WidgetUtils.scheduleDailyWidgetUpdate(context, DailyWidgetUpdateReceiver::class.java)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)

        // Remove any scheduled day-change callback.
        removeDayChangeCallback(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)

        WidgetUtils.cancelDailyWidgetUpdate(context, DailyWidgetUpdateReceiver::class.java)
    }

    override fun onReceive(context: Context, intent: Intent) {
        LogUtils.i(javaClass.simpleName + " - onReceive: " + intent)

        super.onReceive(context, intent)

        val wm = AppWidgetManager.getInstance(context)
        if (wm == null) {
            return
        }

        val provider = ComponentName(context, javaClass)
        val widgetIds = wm.getAppWidgetIds(provider)

        val action = intent.action
        if (action != null) {
            when (action) {
                ACTION_CONFIGURATION_CHANGED,
                ACTION_LOCALE_CHANGED,
                ACTION_APPLICATION_LOCALE_CHANGED,
                ACTION_TIME_CHANGED,
                ACTION_TIMEZONE_CHANGED,
                ACTION_ON_DAY_CHANGE
                -> for (widgetId in widgetIds) {
                    relayoutWidget(context, wm, widgetId, wm.getAppWidgetOptions(widgetId))
                }
            }
        }

        val widgetCount = widgetIds.size
        val delta = WidgetDAO.updateWidgetCount(getDefaultSharedPreferences(context), javaClass, widgetCount)

        WidgetUtils.updateWidgetCount(delta, R.string.category_digital_widget)

        if (widgetIds.isNotEmpty()) {
            WidgetUtils.scheduleDailyWidgetUpdate(context, DailyWidgetUpdateReceiver::class.java)
        }
    }

    /**
     * Called when widgets must provide remote views.
     */
    override fun onUpdate(context: Context, wm: AppWidgetManager, widgetIds: IntArray) {
        super.onUpdate(context, wm, widgetIds)

        registerReceivers(context, this)

        for (widgetId in widgetIds) {
            relayoutWidget(context, wm, widgetId, wm.getAppWidgetOptions(widgetId))
        }
    }

    /**
     * Called when the app widget changes sizes.
     */
    override fun onAppWidgetOptionsChanged(context: Context, wm: AppWidgetManager, widgetId: Int, options: Bundle) {
        super.onAppWidgetOptionsChanged(context, wm, widgetId, options)

        // Scale the fonts of the clock to fit inside the new size
        relayoutWidget(context, AppWidgetManager.getInstance(context), widgetId, options)
    }

    /**
     * Remove the existing day-change callback if it is not needed (no selected cities exist).
     * Add the day-change callback if it is needed (selected cities exist).
     */
    private fun updateDayChangeCallback(context: Context) {
        if (getCityServiceClass() == null) {
            return
        }

        val dataModel = DataModel.getDataModel()
        val selectedCities = dataModel.getSelectedCities()
        val showHomeClock = SettingsDAO.getShowHomeClock(context, getDefaultSharedPreferences(context))
        if (selectedCities.isEmpty() && !showHomeClock) {
            // Remove the existing day-change callback.
            removeDayChangeCallback(context)
            return
        }

        // Look up the time at which the next day change occurs across all timezones.
        val zones = ArraySet<TimeZone>(selectedCities.size + 2)
        zones.add(TimeZone.getDefault())
        if (showHomeClock) {
            zones.add(dataModel.getHomeCity().getTimeZone())
        }
        for (city in selectedCities) {
            zones.add(city.getTimeZone())
        }
        // ClockUtils.getNextDay() declares a java.util.Collection parameter (as in Java);
        // ArraySet implements java.util.Set, so the cast below is always true at runtime.
        val nextDay = ClockUtils.getNextDay(Date(), zones as java.util.Collection<TimeZone>)

        // Schedule the next day-change callback; at least one city is displayed.
        val pi = PendingIntent.getBroadcast(
            context, 0, DAY_CHANGE_INTENT, FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        WidgetUtils.getAlarmManager(context).setExact(AlarmManager.RTC, Objects.requireNonNull(nextDay)!!.time, pi)
    }

    /**
     * Remove the existing day-change callback.
     */
    private fun removeDayChangeCallback(context: Context) {
        val pi = PendingIntent.getBroadcast(
            context, 0, DAY_CHANGE_INTENT, FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
        if (pi != null) {
            WidgetUtils.getAlarmManager(context).cancel(pi)
            pi.cancel()
        }
    }
}
