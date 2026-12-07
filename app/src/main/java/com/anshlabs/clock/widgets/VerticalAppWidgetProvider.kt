// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.SharedPreferences
import android.graphics.drawable.Icon
import android.text.TextUtils
import android.util.DisplayMetrics
import android.util.TypedValue.COMPLEX_UNIT_PX
import android.view.View
import android.view.View.GONE
import android.view.View.VISIBLE
import android.widget.RemoteViews
import android.widget.TextClock
import android.widget.TextView
import androidx.annotation.Keep
import com.anshlabs.clock.R
import com.anshlabs.clock.data.WidgetDAO
import com.anshlabs.clock.utils.ClockUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.WidgetUtils
import com.anshlabs.clock.utils.WidgetUtils.Companion.METHOD_SET_IMAGE_ICON
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_WIDGET_BACKGROUND_CORNER_RADIUS
import androidx.core.util.TypedValueCompat.dpToPx
import java.util.Locale

/**
 * This provider produces a widget resembling one of the formats below.
 *
 *
 * If an alarm is scheduled to ring in the future:
 * <pre>
 * WED, FEB 3
 * 12
 * 59
 * ⏰ THU 9:30 AM
 * </pre>
 *
 *
 * If no alarm is scheduled to ring in the future:
 * <pre>
 * WED, FEB 3
 * 12
 * 59
 * </pre>
 *
 *
 * This widget is scaling the font sizes to fit within the widget bounds chosen by the user without
 * any clipping. To do so it measures layouts offscreen using a range of font sizes in order to
 * choose optimal values.
 */
class VerticalAppWidgetProvider : BaseDigitalAppWidgetProvider() {

    override fun getLayoutWithShadowId(): Int {
        return R.layout.appwidget_vertical_with_shadow
    }

    override fun getLayoutWithoutShadowId(): Int {
        return R.layout.appwidget_vertical
    }

    override fun getSizerLayoutWithShadowId(): Int {
        return R.layout.appwidget_vertical_sizer_with_shadow
    }

    override fun getSizerLayoutWithoutShadowId(): Int {
        return R.layout.appwidget_vertical_sizer
    }

    override fun getWidgetViewId(): Int {
        return R.id.vertical_widget
    }

    override fun getClockViewId(): Int {
        return 0
    }

    override fun getClockHoursViewId(): Int {
        return R.id.clockHours
    }

    override fun getClockMinutesViewId(): Int {
        return R.id.clockMinutes
    }

    override fun getTopDateViewId(): Int {
        return 0
    }

    override fun getDateViewId(): Int {
        return R.id.date
    }

    override fun getNextAlarmIconId(): Int {
        return R.id.nextAlarmIcon
    }

    override fun getNextAlarmViewId(): Int {
        return R.id.nextAlarm
    }

    override fun getTimeZoneViewId(): Int {
        return 0
    }

    override fun getNoAlarmTitleViewId(): Int {
        return 0
    }

    override fun getLabelIconViewId(): Int {
        return 0
    }

    override fun getNextAlarmTitleViewId(): Int {
        return 0
    }

    override fun getWorldCityListViewId(): Int {
        return 0
    }

    override fun getClockCustomViewId(): Int {
        return 0
    }

    override fun getClockHoursCustomViewId(): Int {
        return R.id.clockHoursForCustomColor
    }

    override fun getClockMinutesCustomViewId(): Int {
        return R.id.clockMinutesForCustomColor
    }

    override fun getTopDateCustomViewId(): Int {
        return 0
    }

    override fun getDateCustomViewId(): Int {
        return R.id.dateForCustomColor
    }

    override fun getNextAlarmIconCustomId(): Int {
        return R.id.nextAlarmIconForCustomColor
    }

    override fun getNextAlarmCustomViewId(): Int {
        return R.id.nextAlarmForCustomColor
    }

    override fun getTimeZoneCustomViewId(): Int {
        return 0
    }

    override fun getNoAlarmTitleCustomViewId(): Int {
        return 0
    }

    override fun getLabelIconCustomViewId(): Int {
        return 0
    }

    override fun getNextAlarmTitleCustomViewId(): Int {
        return 0
    }

    override fun isTextUppercase(prefs: SharedPreferences): Boolean {
        return WidgetDAO.isTextUppercaseDisplayedOnVerticalWidget(prefs)
    }

    override fun isTextShadowDisplayed(prefs: SharedPreferences): Boolean {
        return WidgetDAO.isTextShadowDisplayedOnVerticalWidget(prefs)
    }

    override fun areWorldCitiesDisplayed(prefs: SharedPreferences): Boolean {
        return false
    }

    override fun isCityFlagEnabled(prefs: SharedPreferences): Boolean {
        return false
    }

    override fun isHorizontalPaddingApplied(prefs: SharedPreferences): Boolean {
        return WidgetDAO.isVerticalWidgetHorizontalPaddingApplied(prefs)
    }

    override fun getMaxWidgetFontSize(prefs: SharedPreferences): Int {
        return WidgetDAO.getVerticalWidgetMaxClockFontSize(prefs)
    }

    override fun getFontScaleFactor(): Float {
        return 4f
    }

    override fun getNextAlarmTime(context: Context): String {
        // Java passed a @Nullable value through; every consumer guards with TextUtils.isEmpty,
        // so an empty string follows exactly the same code path as the null Java produced.
        return WidgetUtils.getMultiLineNextAlarm(context) ?: ""
    }

    override fun getCityServiceClass(): Class<*>? {
        return null
    }

    override fun getCityLayoutId(): Int {
        return 0
    }

    override fun isDefaultCityClockColor(prefs: SharedPreferences): Boolean {
        return true
    }

    override fun getCityClockColor(prefs: SharedPreferences): Int {
        return 0
    }

    override fun isDefaultCityNameColor(prefs: SharedPreferences): Boolean {
        return true
    }

    override fun getCityNameColor(prefs: SharedPreferences): Int {
        return 0
    }

    override fun isDefaultCityNoteColor(prefs: SharedPreferences): Boolean {
        return true
    }

    override fun getCityNoteColor(prefs: SharedPreferences): Int {
        return 0
    }

    override fun bindDateClickAction(rv: RemoteViews, prefs: SharedPreferences,
                                     calendarPendingIntent: PendingIntent) {

        if (WidgetDAO.isVerticalWidgetDefaultDateColor(prefs)) {
            rv.setOnClickPendingIntent(getDateViewId(), calendarPendingIntent)
        } else {
            rv.setOnClickPendingIntent(getDateCustomViewId(), calendarPendingIntent)
        }
    }

    override fun configureClock(rv: RemoteViews, prefs: SharedPreferences) {
        if (WidgetDAO.isVerticalWidgetDefaultHoursColor(prefs)) {
            rv.setViewVisibility(getClockHoursViewId(), VISIBLE)
            rv.setViewVisibility(getClockHoursCustomViewId(), GONE)
        } else {
            rv.setViewVisibility(getClockHoursViewId(), GONE)
            rv.setViewVisibility(getClockHoursCustomViewId(), VISIBLE)
            rv.setTextColor(getClockHoursCustomViewId(), WidgetDAO.getVerticalWidgetCustomHoursColor(prefs))
        }

        if (WidgetDAO.isVerticalWidgetDefaultMinutesColor(prefs)) {
            rv.setViewVisibility(getClockMinutesViewId(), VISIBLE)
            rv.setViewVisibility(getClockMinutesCustomViewId(), GONE)
        } else {
            rv.setViewVisibility(getClockMinutesViewId(), GONE)
            rv.setViewVisibility(getClockMinutesCustomViewId(), VISIBLE)
            rv.setTextColor(getClockMinutesCustomViewId(), WidgetDAO.getVerticalWidgetCustomMinutesColor(prefs))
        }
    }

    override fun configureDate(rv: RemoteViews, context: Context, prefs: SharedPreferences,
                               locale: Locale) {

        if (!WidgetDAO.isDateDisplayedOnVerticalWidget(prefs)) {
            rv.setViewVisibility(getDateViewId(), GONE)
            rv.setViewVisibility(getDateCustomViewId(), GONE)
            return
        }

        val dateFormat = WidgetUtils.getDateFormat(context, true)
        val dateText = if (isTextUppercase(prefs)) dateFormat.uppercase(locale) else dateFormat

        if (WidgetDAO.isVerticalWidgetDefaultDateColor(prefs)) {
            rv.setViewVisibility(getDateViewId(), VISIBLE)
            rv.setViewVisibility(getDateCustomViewId(), GONE)
            rv.setTextViewText(getDateViewId(), dateText)
        } else {
            rv.setViewVisibility(getDateViewId(), GONE)
            rv.setViewVisibility(getDateCustomViewId(), VISIBLE)
            rv.setTextColor(getDateCustomViewId(), WidgetDAO.getVerticalWidgetCustomDateColor(prefs))
            rv.setTextViewText(getDateCustomViewId(), dateText)
        }
    }

    override fun configureNextAlarm(rv: RemoteViews, context: Context, prefs: SharedPreferences,
                                    nextAlarmTime: String, timeZoneSuffix: String, locale: Locale) {

        if (TextUtils.isEmpty(nextAlarmTime) || !WidgetDAO.isNextAlarmDisplayedOnVerticalWidget(prefs)) {
            rv.setViewVisibility(getNextAlarmViewId(), GONE)
            rv.setViewVisibility(getNextAlarmIconId(), GONE)
            rv.setViewVisibility(getNextAlarmCustomViewId(), GONE)
            rv.setViewVisibility(getNextAlarmIconCustomId(), GONE)
            return
        }

        val nextAlarmText = if (isTextUppercase(prefs)) nextAlarmTime.uppercase(locale) else nextAlarmTime

        if (WidgetDAO.isVerticalWidgetDefaultNextAlarmColor(prefs)) {
            rv.setViewVisibility(getNextAlarmViewId(), VISIBLE)
            rv.setViewVisibility(getNextAlarmIconId(), VISIBLE)
            rv.setViewVisibility(getNextAlarmCustomViewId(), GONE)
            rv.setViewVisibility(getNextAlarmIconCustomId(), GONE)
            rv.setTextViewText(getNextAlarmViewId(), nextAlarmText)
        } else {
            rv.setViewVisibility(getNextAlarmViewId(), GONE)
            rv.setViewVisibility(getNextAlarmIconId(), GONE)
            rv.setViewVisibility(getNextAlarmCustomViewId(), VISIBLE)
            rv.setViewVisibility(getNextAlarmIconCustomId(), VISIBLE)
            rv.setTextColor(getNextAlarmCustomViewId(), WidgetDAO.getVerticalWidgetCustomNextAlarmColor(prefs))
            rv.setTextViewText(getNextAlarmCustomViewId(), nextAlarmText)
        }
    }

    override fun configureNextAlarmTitle(rv: RemoteViews, prefs: SharedPreferences, nextAlarmTime: String,
                                         nextAlarmTitle: String?, locale: Locale) {
    }

    override fun configureBackground(rv: RemoteViews, context: Context, prefs: SharedPreferences,
                                     displayMetrics: DisplayMetrics, widthPx: Int, heightPx: Int) {

        if (!WidgetDAO.isBackgroundDisplayedOnVerticalWidget(prefs) || widthPx <= 0 || heightPx <= 0) {
            rv.setIcon(R.id.digitalWidgetBackground, METHOD_SET_IMAGE_ICON, null)
            return
        }

        val radius = dpToPx(
            (if (WidgetDAO.isVerticalWidgetBackgroundCornerRadiusCustomizable(prefs))
                WidgetDAO.getVerticalWidgetBackgroundCornerRadius(prefs)
            else
                DEFAULT_WIDGET_BACKGROUND_CORNER_RADIUS).toFloat(), displayMetrics).toInt()

        val color = WidgetDAO.getVerticalWidgetBackgroundColor(prefs)

        val isDefaultBackgroundColor = WidgetDAO.isVerticalWidgetDefaultBackgroundColor(prefs)

        if (SdkUtils.isAtLeastAndroid12()) {
            if (isDefaultBackgroundColor) {
                val dayIcon = WidgetUtils.createRoundedIcon(widthPx, heightPx, WidgetUtils.getBackgroundColorDay(context), radius)

                val nightIcon = WidgetUtils.createRoundedIcon(widthPx, heightPx, WidgetUtils.getBackgroundColorNight(context), radius)

                rv.setIcon(R.id.digitalWidgetBackground, METHOD_SET_IMAGE_ICON, dayIcon, nightIcon)
            } else {
                val icon = WidgetUtils.createRoundedIcon(widthPx, heightPx, color, radius)
                rv.setIcon(R.id.digitalWidgetBackground, METHOD_SET_IMAGE_ICON, icon)
            }
        } else {
            if (isDefaultBackgroundColor) {
                val backgroundIcon = Icon.createWithResource(context, R.drawable.appwidget_vertical_background)
                rv.setIcon(R.id.digitalWidgetBackground, METHOD_SET_IMAGE_ICON, backgroundIcon)
            } else {
                val icon = WidgetUtils.createRoundedIcon(widthPx, heightPx, color, radius)
                rv.setIcon(R.id.digitalWidgetBackground, METHOD_SET_IMAGE_ICON, icon)
            }
        }
    }

    override fun configureSizerClock(sizer: View, prefs: SharedPreferences) {
        val hours = sizer.findViewById<TextClock>(getClockHoursViewId())
        val hoursForCustomColor = sizer.findViewById<TextClock>(getClockHoursCustomViewId())
        val minutes = sizer.findViewById<TextClock>(getClockMinutesViewId())
        val minutesForCustomColor = sizer.findViewById<TextClock>(getClockMinutesCustomViewId())

        if (WidgetDAO.isDigitalWidgetDefaultClockColor(prefs)) {
            hours.visibility = VISIBLE
            hoursForCustomColor.visibility = GONE
        } else {
            hours.visibility = GONE
            hoursForCustomColor.visibility = VISIBLE
        }

        if (WidgetDAO.isVerticalWidgetDefaultMinutesColor(prefs)) {
            minutes.visibility = VISIBLE
            minutesForCustomColor.visibility = GONE
        } else {
            minutes.visibility = GONE
            minutesForCustomColor.visibility = VISIBLE
        }
    }

    override fun configureSizerDate(sizer: View, context: Context, prefs: SharedPreferences,
                                    locale: Locale) {

        val date = sizer.findViewById<TextView>(getDateViewId())
        val dateForCustomColor = sizer.findViewById<TextView>(getDateCustomViewId())

        if (!WidgetDAO.isDateDisplayedOnVerticalWidget(prefs)) {
            date.visibility = GONE
            dateForCustomColor.visibility = GONE
            return
        }

        val dateFormat = WidgetUtils.getDateFormat(context, true)
        val dateText = if (isTextUppercase(prefs)) dateFormat.uppercase(locale) else dateFormat

        if (WidgetDAO.isVerticalWidgetDefaultDateColor(prefs)) {
            date.visibility = VISIBLE
            dateForCustomColor.visibility = GONE
            date.text = dateText
        } else {
            date.visibility = GONE
            dateForCustomColor.visibility = VISIBLE
            dateForCustomColor.text = dateText
        }
    }

    override fun configureSizerNextAlarm(sizer: View, context: Context, prefs: SharedPreferences,
                                         nextAlarmTime: String, timeZoneSuffix: String, locale: Locale) {

        val nextAlarmIcon = sizer.findViewById<TextView>(getNextAlarmIconId())
        val nextAlarm = sizer.findViewById<TextView>(getNextAlarmViewId())
        val nextAlarmIconForCustomColor = sizer.findViewById<TextView>(getNextAlarmIconCustomId())
        val nextAlarmForCustomColor = sizer.findViewById<TextView>(getNextAlarmCustomViewId())

        if (TextUtils.isEmpty(nextAlarmTime) || !WidgetDAO.isNextAlarmDisplayedOnVerticalWidget(prefs)) {
            nextAlarm.visibility = GONE
            nextAlarmIcon.visibility = GONE
            nextAlarmForCustomColor.visibility = GONE
            nextAlarmIconForCustomColor.visibility = GONE
            return
        }

        val nextAlarmText = if (isTextUppercase(prefs)) nextAlarmTime.uppercase(locale) else nextAlarmTime

        if (WidgetDAO.isVerticalWidgetDefaultNextAlarmColor(prefs)) {
            nextAlarm.text = nextAlarmText
            nextAlarm.visibility = VISIBLE
            nextAlarmIcon.visibility = VISIBLE
            nextAlarmForCustomColor.visibility = GONE
            nextAlarmIconForCustomColor.visibility = GONE
            nextAlarmIcon.typeface = ClockUtils.getAlarmIconTypeface(context)
        } else {
            nextAlarmForCustomColor.text = nextAlarmText
            nextAlarm.visibility = GONE
            nextAlarmIcon.visibility = GONE
            nextAlarmForCustomColor.visibility = VISIBLE
            nextAlarmIconForCustomColor.visibility = VISIBLE
            nextAlarmIconForCustomColor.typeface = ClockUtils.getAlarmIconTypeface(context)
            nextAlarmIconForCustomColor.setTextColor(WidgetDAO.getVerticalWidgetCustomNextAlarmColor(prefs))
        }
    }

    override fun configureSizerNextAlarmTitle(sizer: View, context: Context, prefs: SharedPreferences,
                                              nextAlarmTime: String, locale: Locale) {
    }

    override fun configureClockForMeasurement(sizer: View, measuredSizes: DigitalWidgetSizes,
                                              prefs: SharedPreferences) {

        if (WidgetDAO.isVerticalWidgetDefaultHoursColor(prefs)) {
            val hours = sizer.findViewById<TextClock>(getClockHoursViewId())
            hours.setTextSize(COMPLEX_UNIT_PX, measuredSizes.mWidgetFontSizePx.toFloat())
        } else {
            val hoursForCustomColor = sizer.findViewById<TextClock>(getClockHoursCustomViewId())
            hoursForCustomColor.setTextSize(COMPLEX_UNIT_PX, measuredSizes.mWidgetFontSizePx.toFloat())
        }

        if (WidgetDAO.isVerticalWidgetDefaultMinutesColor(prefs)) {
            val minutes = sizer.findViewById<TextClock>(getClockMinutesViewId())
            minutes.setTextSize(COMPLEX_UNIT_PX, measuredSizes.mWidgetFontSizePx.toFloat())
        } else {
            val minutesForCustomColor = sizer.findViewById<TextClock>(getClockMinutesCustomViewId())
            minutesForCustomColor.setTextSize(COMPLEX_UNIT_PX, measuredSizes.mWidgetFontSizePx.toFloat())
        }
    }

    override fun configureDateForMeasurement(sizer: View, measuredSizes: DigitalWidgetSizes,
                                             prefs: SharedPreferences) {

        if (WidgetDAO.isVerticalWidgetDefaultDateColor(prefs)) {
            val date = sizer.findViewById<TextView>(getDateViewId())
            date.setTextSize(COMPLEX_UNIT_PX, measuredSizes.mFontSizePx.toFloat())
        } else {
            val dateForCustomColor = sizer.findViewById<TextView>(getDateCustomViewId())
            dateForCustomColor.setTextSize(COMPLEX_UNIT_PX, measuredSizes.mFontSizePx.toFloat())
        }
    }

    override fun configureNextAlarmForMeasurement(sizer: View, measuredSizes: DigitalWidgetSizes,
                                                  prefs: SharedPreferences) {

        if (WidgetDAO.isVerticalWidgetDefaultNextAlarmColor(prefs)) {
            val nextAlarm = sizer.findViewById<TextView>(getNextAlarmViewId())
            val nextAlarmIcon = sizer.findViewById<TextView>(getNextAlarmIconId())

            nextAlarm.setTextSize(COMPLEX_UNIT_PX, measuredSizes.mFontSizePx.toFloat())
            nextAlarm.setPadding(0, 0, measuredSizes.mIconPaddingPx, 0)
            nextAlarmIcon.setTextSize(COMPLEX_UNIT_PX, measuredSizes.mIconFontSizePx.toFloat())
            nextAlarmIcon.setPadding(measuredSizes.mIconPaddingPx, 0, measuredSizes.mIconPaddingPx, 0)
        } else {
            val nextAlarmForCustomColor = sizer.findViewById<TextView>(getNextAlarmCustomViewId())
            val nextAlarmIconForCustomColor = sizer.findViewById<TextView>(getNextAlarmIconCustomId())

            nextAlarmForCustomColor.setTextSize(COMPLEX_UNIT_PX, measuredSizes.mFontSizePx.toFloat())
            nextAlarmForCustomColor.setPadding(0, 0, measuredSizes.mIconPaddingPx, 0)
            nextAlarmIconForCustomColor.setTextSize(COMPLEX_UNIT_PX, measuredSizes.mIconFontSizePx.toFloat())
            nextAlarmIconForCustomColor.setPadding(measuredSizes.mIconPaddingPx, 0, measuredSizes.mIconPaddingPx, 0)
        }
    }

    override fun finalizeMeasurement(sizer: View, measuredSizes: DigitalWidgetSizes, prefs: SharedPreferences) {
        if (WidgetDAO.isVerticalWidgetDefaultHoursColor(prefs)) {
            val hours = sizer.findViewById<TextClock>(getClockHoursViewId())
            val minutes = sizer.findViewById<TextClock>(getClockMinutesViewId())

            measuredSizes.mMeasuredTextWidthPx = hours.measuredWidth
            measuredSizes.mMeasuredTextHeightPx = hours.measuredHeight
            measuredSizes.mMeasuredTextWidthPx = minutes.measuredWidth
            measuredSizes.mMeasuredTextHeightPx = minutes.measuredHeight
        } else {
            val hoursForCustomColor = sizer.findViewById<TextClock>(getClockHoursCustomViewId())
            val minutesForCustomColor = sizer.findViewById<TextClock>(getClockMinutesCustomViewId())

            measuredSizes.mMeasuredTextWidthPx = hoursForCustomColor.measuredWidth
            measuredSizes.mMeasuredTextHeightPx = hoursForCustomColor.measuredHeight
            measuredSizes.mMeasuredTextWidthPx = minutesForCustomColor.measuredWidth
            measuredSizes.mMeasuredTextHeightPx = minutesForCustomColor.measuredHeight
        }

        if (WidgetDAO.isVerticalWidgetDefaultNextAlarmColor(prefs)) {
            val nextAlarmIcon = sizer.findViewById<TextView>(getNextAlarmIconId())

            if (nextAlarmIcon.visibility == VISIBLE) {
                measuredSizes.mIconBitmap = WidgetUtils.createBitmap(nextAlarmIcon)
            }
        } else {
            val nextAlarmIconForCustomColor = sizer.findViewById<TextView>(getNextAlarmIconCustomId())

            if (nextAlarmIconForCustomColor.visibility == VISIBLE) {
                measuredSizes.mIconBitmap = WidgetUtils.createBitmap(nextAlarmIconForCustomColor)
            }
        }
    }

    companion object {
        @Keep
        @JvmStatic
        fun updateAppWidget(context: Context, wm: AppWidgetManager, widgetId: Int) {
            VerticalAppWidgetProvider().relayoutWidget(context, wm, widgetId, wm.getAppWidgetOptions(widgetId))
        }
    }
}
