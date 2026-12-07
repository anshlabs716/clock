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
import android.widget.Space
import android.widget.TextClock
import android.widget.TextView
import androidx.annotation.Keep
import com.anshlabs.clock.R
import com.anshlabs.clock.data.WidgetDAO
import com.anshlabs.clock.utils.AlarmUtils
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
 * 12:59 AM
 * ⏰ THU 9:30 AM
 * </pre>
 *
 *
 * If no alarm is scheduled to ring in the future:
 * <pre>
 * WED, FEB 3
 * 12:59 AM
 * </pre>
 *
 *
 * This widget is scaling the font sizes to fit within the widget bounds chosen by the user without
 * any clipping. To do so it measures layouts offscreen using a range of font sizes in order to
 * choose optimal values.
 */
class DigitalAppWidgetProvider : BaseDigitalAppWidgetProvider() {

    override fun getLayoutWithShadowId(): Int {
        return R.layout.appwidget_digital_with_shadow
    }

    override fun getLayoutWithoutShadowId(): Int {
        return R.layout.appwidget_digital
    }

    override fun getSizerLayoutWithShadowId(): Int {
        return R.layout.appwidget_digital_sizer_with_shadow
    }

    override fun getSizerLayoutWithoutShadowId(): Int {
        return R.layout.appwidget_digital_sizer
    }

    override fun getWidgetViewId(): Int {
        return R.id.digital_widget
    }

    override fun getClockViewId(): Int {
        return R.id.clock
    }

    override fun getClockHoursViewId(): Int {
        return 0
    }

    override fun getClockMinutesViewId(): Int {
        return 0
    }

    override fun getTopDateViewId(): Int {
        return R.id.topDate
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
        return R.id.timeZone
    }

    override fun getNoAlarmTitleViewId(): Int {
        return 0
    }

    override fun getLabelIconViewId(): Int {
        return R.id.labelIcon
    }

    override fun getNextAlarmTitleViewId(): Int {
        return R.id.nextAlarmTitle
    }

    override fun getWorldCityListViewId(): Int {
        return R.id.worldCityList
    }

    override fun getClockCustomViewId(): Int {
        return R.id.clockForCustomColor
    }

    override fun getClockHoursCustomViewId(): Int {
        return 0
    }

    override fun getClockMinutesCustomViewId(): Int {
        return 0
    }

    override fun getTopDateCustomViewId(): Int {
        return R.id.topDateForCustomColor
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
        return R.id.timeZoneForCustomColor
    }

    override fun getNoAlarmTitleCustomViewId(): Int {
        return 0
    }

    override fun getLabelIconCustomViewId(): Int {
        return R.id.labelIconForCustomColor
    }

    override fun getNextAlarmTitleCustomViewId(): Int {
        return R.id.nextAlarmTitleForCustomColor
    }

    override fun isTextUppercase(prefs: SharedPreferences): Boolean {
        return WidgetDAO.isTextUppercaseDisplayedOnDigitalWidget(prefs)
    }

    override fun isTextShadowDisplayed(prefs: SharedPreferences): Boolean {
        return WidgetDAO.isTextShadowDisplayedOnDigitalWidget(prefs)
    }

    override fun areWorldCitiesDisplayed(prefs: SharedPreferences): Boolean {
        return WidgetDAO.areWorldCitiesDisplayedOnDigitalWidget(prefs)
    }

    override fun isCityFlagEnabled(prefs: SharedPreferences): Boolean {
        return WidgetDAO.isCityFlagEnabled(prefs)
    }

    override fun isHorizontalPaddingApplied(prefs: SharedPreferences): Boolean {
        return WidgetDAO.isDigitalWidgetHorizontalPaddingApplied(prefs)
    }

    override fun getMaxWidgetFontSize(prefs: SharedPreferences): Int {
        return WidgetDAO.getDigitalWidgetMaxClockFontSize(prefs)
    }

    override fun getFontScaleFactor(): Float {
        return 4f
    }

    override fun getNextAlarmTime(context: Context): String {
        // Java passed a @Nullable value through; every consumer guards with TextUtils.isEmpty,
        // so an empty string follows exactly the same code path as the null Java produced.
        return AlarmUtils.getNextAlarm(context, false) ?: ""
    }

    override fun getCityServiceClass(): Class<*>? {
        return AppWidgetCityService.DigitalAppWidgetCityService::class.java
    }

    override fun getCityLayoutId(): Int {
        return R.layout.world_clock_remote_list_item_modern
    }

    override fun isDefaultCityClockColor(prefs: SharedPreferences): Boolean {
        return WidgetDAO.isDigitalWidgetDefaultCityClockColor(prefs)
    }

    override fun getCityClockColor(prefs: SharedPreferences): Int {
        return WidgetDAO.getDigitalWidgetCustomCityClockColor(prefs)
    }

    override fun isDefaultCityNameColor(prefs: SharedPreferences): Boolean {
        return WidgetDAO.isDigitalWidgetDefaultCityNameColor(prefs)
    }

    override fun getCityNameColor(prefs: SharedPreferences): Int {
        return WidgetDAO.getDigitalWidgetCustomCityNameColor(prefs)
    }

    override fun isDefaultCityNoteColor(prefs: SharedPreferences): Boolean {
        return WidgetDAO.isDigitalWidgetDefaultCityNoteColor(prefs)
    }

    override fun getCityNoteColor(prefs: SharedPreferences): Int {
        return WidgetDAO.getDigitalWidgetCustomCityNoteColor(prefs)
    }

    override fun bindDateClickAction(rv: RemoteViews, prefs: SharedPreferences,
                                     calendarPendingIntent: PendingIntent) {

        val isTopDateDisplayed = WidgetDAO.isTopDateDisplayedOnDigitalWidget(prefs)

        if (WidgetDAO.isDigitalWidgetDefaultDateColor(prefs)) {
            rv.setOnClickPendingIntent(if (isTopDateDisplayed) getTopDateViewId() else getDateViewId(), calendarPendingIntent)
        } else {
            rv.setOnClickPendingIntent(if (isTopDateDisplayed) getTopDateCustomViewId() else getDateCustomViewId(), calendarPendingIntent)
        }
    }

    override fun configureClock(rv: RemoteViews, prefs: SharedPreferences) {
        val areSecondsDisplayed = WidgetDAO.areSecondsDisplayedOnDigitalWidget(prefs)
        val amPmRatio = if (WidgetDAO.isAmPmHiddenOnDigitalWidget(prefs)) 0f else 0.4f

        if (WidgetDAO.isDigitalWidgetDefaultClockColor(prefs)) {
            rv.setViewVisibility(getClockViewId(), VISIBLE)
            rv.setViewVisibility(getClockCustomViewId(), GONE)

            WidgetUtils.applyClockFormat(rv, getClockViewId(), amPmRatio, areSecondsDisplayed)
        } else {
            rv.setViewVisibility(getClockViewId(), GONE)
            rv.setViewVisibility(getClockCustomViewId(), VISIBLE)

            WidgetUtils.applyClockFormat(rv, getClockCustomViewId(), amPmRatio, areSecondsDisplayed)

            rv.setTextColor(getClockCustomViewId(), WidgetDAO.getDigitalWidgetCustomClockColor(prefs))
        }
    }

    override fun configureDate(rv: RemoteViews, context: Context, prefs: SharedPreferences,
                               locale: Locale) {

        if (!WidgetDAO.isDateDisplayedOnDigitalWidget(prefs)) {
            rv.setViewVisibility(getDateViewId(), GONE)
            rv.setViewVisibility(getTopDateViewId(), GONE)
            rv.setViewVisibility(getDateCustomViewId(), GONE)
            rv.setViewVisibility(getTopDateCustomViewId(), GONE)
            rv.setViewVisibility(R.id.clockSpacer, VISIBLE)
            return
        }

        val nextAlarmTime = getNextAlarmTime(context)
        val isAlarmVisible = WidgetDAO.isNextAlarmDisplayedOnDigitalWidget(prefs) && !TextUtils.isEmpty(nextAlarmTime)
        val isTopDateDisplayed = WidgetDAO.isTopDateDisplayedOnDigitalWidget(prefs)
        val isDefaultDateColor = WidgetDAO.isDigitalWidgetDefaultDateColor(prefs)
        val dateFormat = WidgetUtils.getDateFormat(context, isAlarmVisible)
        val dateText = if (isTextUppercase(prefs)) dateFormat.uppercase(locale) else dateFormat

        if (isTopDateDisplayed) {
            rv.setViewVisibility(R.id.clockSpacer, GONE)
            rv.setViewVisibility(getDateViewId(), GONE)
            rv.setViewVisibility(getDateCustomViewId(), GONE)

            if (isDefaultDateColor) {
                rv.setViewVisibility(getTopDateViewId(), VISIBLE)
                rv.setViewVisibility(getTopDateCustomViewId(), GONE)
                rv.setTextViewText(getTopDateViewId(), dateText)
            } else {
                rv.setViewVisibility(getTopDateViewId(), GONE)
                rv.setViewVisibility(getTopDateCustomViewId(), VISIBLE)
                rv.setTextColor(getTopDateCustomViewId(), WidgetDAO.getDigitalWidgetCustomDateColor(prefs))
                rv.setTextViewText(getTopDateCustomViewId(), dateText)
            }
        } else {
            rv.setViewVisibility(R.id.clockSpacer, VISIBLE)
            rv.setViewVisibility(getTopDateViewId(), GONE)
            rv.setViewVisibility(getTopDateCustomViewId(), GONE)

            if (isDefaultDateColor) {
                rv.setViewVisibility(getDateViewId(), VISIBLE)
                rv.setViewVisibility(getDateCustomViewId(), GONE)
                rv.setTextViewText(getDateViewId(), dateText)
            } else {
                rv.setViewVisibility(getDateViewId(), GONE)
                rv.setViewVisibility(getDateCustomViewId(), VISIBLE)
                rv.setTextColor(getDateCustomViewId(), WidgetDAO.getDigitalWidgetCustomDateColor(prefs))
                rv.setTextViewText(getDateCustomViewId(), dateText)
            }
        }
    }

    override fun configureNextAlarm(rv: RemoteViews, context: Context, prefs: SharedPreferences,
                                    nextAlarmTime: String, timeZoneSuffix: String, locale: Locale) {

        if (!WidgetDAO.isNextAlarmDisplayedOnDigitalWidget(prefs) || TextUtils.isEmpty(nextAlarmTime)) {
            rv.setViewVisibility(getNextAlarmViewId(), GONE)
            rv.setViewVisibility(getTimeZoneViewId(), GONE)
            rv.setViewVisibility(getNextAlarmIconId(), GONE)
            rv.setViewVisibility(getNextAlarmCustomViewId(), GONE)
            rv.setViewVisibility(getTimeZoneCustomViewId(), GONE)
            rv.setViewVisibility(getNextAlarmIconCustomId(), GONE)
            return
        }

        val nextAlarmText = if (isTextUppercase(prefs)) nextAlarmTime.uppercase(locale) else nextAlarmTime

        if (WidgetDAO.isDigitalWidgetDefaultNextAlarmColor(prefs)) {
            rv.setViewVisibility(getNextAlarmViewId(), VISIBLE)
            rv.setViewVisibility(getNextAlarmIconId(), VISIBLE)
            rv.setViewVisibility(getNextAlarmCustomViewId(), GONE)
            rv.setViewVisibility(getTimeZoneCustomViewId(), GONE)
            rv.setViewVisibility(getNextAlarmIconCustomId(), GONE)
            rv.setTextViewText(getNextAlarmViewId(), nextAlarmText)

            if (TextUtils.isEmpty(timeZoneSuffix)) {
                rv.setViewVisibility(getTimeZoneViewId(), GONE)
            } else {
                rv.setViewVisibility(getTimeZoneViewId(), VISIBLE)
                rv.setTextViewText(getTimeZoneViewId(), timeZoneSuffix)
            }
        } else {
            val customColor = WidgetDAO.getDigitalWidgetCustomNextAlarmColor(prefs)

            rv.setViewVisibility(getNextAlarmViewId(), GONE)
            rv.setViewVisibility(getTimeZoneViewId(), GONE)
            rv.setViewVisibility(getNextAlarmIconId(), GONE)
            rv.setViewVisibility(getNextAlarmCustomViewId(), VISIBLE)
            rv.setViewVisibility(getNextAlarmIconCustomId(), VISIBLE)
            rv.setTextColor(getNextAlarmCustomViewId(), customColor)
            rv.setTextViewText(getNextAlarmCustomViewId(), nextAlarmText)

            if (TextUtils.isEmpty(timeZoneSuffix)) {
                rv.setViewVisibility(getTimeZoneCustomViewId(), GONE)
            } else {
                rv.setViewVisibility(getTimeZoneCustomViewId(), VISIBLE)
                rv.setTextViewText(getTimeZoneCustomViewId(), timeZoneSuffix)
                rv.setTextColor(getTimeZoneCustomViewId(), customColor)
            }
        }
    }

    override fun configureNextAlarmTitle(rv: RemoteViews, prefs: SharedPreferences, nextAlarmTime: String,
                                         nextAlarmTitle: String?, locale: Locale) {

        if (!WidgetDAO.isNextAlarmDisplayedOnDigitalWidget(prefs) || !WidgetDAO.isNextAlarmTitleDisplayedOnDigitalWidget(prefs)) {
            rv.setViewVisibility(getLabelIconViewId(), GONE)
            rv.setViewVisibility(getNextAlarmTitleViewId(), GONE)
            rv.setViewVisibility(getLabelIconCustomViewId(), GONE)
            rv.setViewVisibility(getNextAlarmTitleCustomViewId(), GONE)
            return
        }

        if (TextUtils.isEmpty(nextAlarmTime) || TextUtils.isEmpty(nextAlarmTitle)) {
            rv.setViewVisibility(getLabelIconViewId(), GONE)
            rv.setViewVisibility(getNextAlarmTitleViewId(), GONE)
            rv.setViewVisibility(getLabelIconCustomViewId(), GONE)
            rv.setViewVisibility(getNextAlarmTitleCustomViewId(), GONE)
            return
        }

        val nextAlarmTitleText = if (isTextUppercase(prefs)) nextAlarmTitle!!.uppercase(locale) else nextAlarmTitle

        if (WidgetDAO.isDigitalWidgetDefaultNextAlarmTitleColor(prefs)) {
            rv.setViewVisibility(getLabelIconViewId(), VISIBLE)
            rv.setViewVisibility(getNextAlarmTitleViewId(), VISIBLE)
            rv.setViewVisibility(getLabelIconCustomViewId(), GONE)
            rv.setViewVisibility(getNextAlarmTitleCustomViewId(), GONE)
            rv.setTextViewText(getNextAlarmTitleViewId(), nextAlarmTitleText)
        } else {
            rv.setViewVisibility(getLabelIconViewId(), GONE)
            rv.setViewVisibility(getNextAlarmTitleViewId(), GONE)
            rv.setViewVisibility(getLabelIconCustomViewId(), VISIBLE)
            rv.setViewVisibility(getNextAlarmTitleCustomViewId(), VISIBLE)
            rv.setTextColor(getNextAlarmTitleCustomViewId(), WidgetDAO.getDigitalWidgetCustomNextAlarmTitleColor(prefs))
            rv.setTextViewText(getNextAlarmTitleCustomViewId(), nextAlarmTitleText)
        }
    }

    override fun configureBackground(rv: RemoteViews, context: Context, prefs: SharedPreferences,
                                     displayMetrics: DisplayMetrics, widthPx: Int, heightPx: Int) {

        if (!WidgetDAO.isBackgroundDisplayedOnDigitalWidget(prefs) || widthPx <= 0 || heightPx <= 0) {
            rv.setIcon(R.id.digitalWidgetBackground, METHOD_SET_IMAGE_ICON, null)
            return
        }

        val radius = dpToPx(
            (if (WidgetDAO.isDigitalWidgetBackgroundCornerRadiusCustomizable(prefs))
                WidgetDAO.getDigitalWidgetBackgroundCornerRadius(prefs)
            else
                DEFAULT_WIDGET_BACKGROUND_CORNER_RADIUS).toFloat(), displayMetrics).toInt()

        val color = WidgetDAO.getDigitalWidgetBackgroundColor(prefs)

        val isDefaultBackgroundColor = WidgetDAO.isDigitalWidgetDefaultBackgroundColor(prefs)

        if (SdkUtils.isAtLeastAndroid12()) {
            if (isDefaultBackgroundColor) {
                val dayIcon = WidgetUtils.createRoundedIcon(widthPx, heightPx, WidgetUtils.getBackgroundColorDay(context), radius)

                val nightIcon = WidgetUtils.createRoundedIcon(
                    widthPx, heightPx, WidgetUtils.getBackgroundColorNight(context), radius)

                rv.setIcon(R.id.digitalWidgetBackground, METHOD_SET_IMAGE_ICON, dayIcon, nightIcon)
            } else {
                val icon = WidgetUtils.createRoundedIcon(widthPx, heightPx, color, radius)
                rv.setIcon(R.id.digitalWidgetBackground, METHOD_SET_IMAGE_ICON, icon)
            }
        } else {
            if (isDefaultBackgroundColor) {
                val backgroundIcon = Icon.createWithResource(context, R.drawable.appwidget_digital_background)
                rv.setIcon(R.id.digitalWidgetBackground, METHOD_SET_IMAGE_ICON, backgroundIcon)
            } else {
                val icon = WidgetUtils.createRoundedIcon(widthPx, heightPx, color, radius)
                rv.setIcon(R.id.digitalWidgetBackground, METHOD_SET_IMAGE_ICON, icon)
            }
        }
    }

    override fun configureSizerClock(sizer: View, prefs: SharedPreferences) {
        val clock = sizer.findViewById<TextClock>(getClockViewId())
        val clockForCustomColor = sizer.findViewById<TextClock>(getClockCustomViewId())

        if (WidgetDAO.isDigitalWidgetDefaultClockColor(prefs)) {
            clock.visibility = VISIBLE
            clockForCustomColor.visibility = GONE
        } else {
            clock.visibility = GONE
            clockForCustomColor.visibility = VISIBLE
        }
    }

    override fun configureSizerDate(sizer: View, context: Context, prefs: SharedPreferences,
                                    locale: Locale) {

        val date = sizer.findViewById<TextView>(getDateViewId())
        val topDate = sizer.findViewById<TextView>(getTopDateViewId())
        val dateForCustomColor = sizer.findViewById<TextView>(getDateCustomViewId())
        val topDateForCustomColor = sizer.findViewById<TextView>(getTopDateCustomViewId())
        val clockSpacer = sizer.findViewById<Space>(R.id.clockSpacer)

        if (!WidgetDAO.isDateDisplayedOnDigitalWidget(prefs)) {
            date.visibility = GONE
            topDate.visibility = GONE
            dateForCustomColor.visibility = GONE
            topDateForCustomColor.visibility = GONE
            clockSpacer.visibility = VISIBLE
            return
        }

        val nextAlarmTime = getNextAlarmTime(context)
        val isAlarmVisible = WidgetDAO.isNextAlarmDisplayedOnDigitalWidget(prefs) && !TextUtils.isEmpty(nextAlarmTime)
        val isTopDateDisplayed = WidgetDAO.isTopDateDisplayedOnDigitalWidget(prefs)
        val isDefaultDateColor = WidgetDAO.isDigitalWidgetDefaultDateColor(prefs)
        val dateFormat = WidgetUtils.getDateFormat(context, isAlarmVisible)
        val dateText = if (isTextUppercase(prefs)) dateFormat.uppercase(locale) else dateFormat

        if (isTopDateDisplayed) {
            clockSpacer.visibility = GONE
            date.visibility = GONE
            dateForCustomColor.visibility = GONE

            if (isDefaultDateColor) {
                topDate.visibility = VISIBLE
                topDateForCustomColor.visibility = GONE
                topDate.text = dateText
            } else {
                topDate.visibility = GONE
                topDateForCustomColor.visibility = VISIBLE
                topDateForCustomColor.text = dateText
            }
        } else {
            clockSpacer.visibility = VISIBLE
            topDate.visibility = GONE
            topDateForCustomColor.visibility = GONE

            if (isDefaultDateColor) {
                date.visibility = VISIBLE
                dateForCustomColor.visibility = GONE
                date.text = dateText
            } else {
                date.visibility = GONE
                dateForCustomColor.visibility = VISIBLE
                dateForCustomColor.text = dateText
            }
        }
    }

    override fun configureSizerNextAlarm(sizer: View, context: Context, prefs: SharedPreferences,
                                         nextAlarmTime: String, timeZoneSuffix: String, locale: Locale) {

        val nextAlarmIcon = sizer.findViewById<TextView>(getNextAlarmIconId())
        val nextAlarm = sizer.findViewById<TextView>(getNextAlarmViewId())
        val timeZone = sizer.findViewById<TextView>(getTimeZoneViewId())
        val nextAlarmIconForCustomColor = sizer.findViewById<TextView>(getNextAlarmIconCustomId())
        val nextAlarmForCustomColor = sizer.findViewById<TextView>(getNextAlarmCustomViewId())
        val timeZoneForCustomColor = sizer.findViewById<TextView>(getTimeZoneCustomViewId())

        if (!WidgetDAO.isNextAlarmDisplayedOnDigitalWidget(prefs) || TextUtils.isEmpty(nextAlarmTime)) {
            nextAlarm.visibility = GONE
            timeZone.visibility = GONE
            nextAlarmIcon.visibility = GONE
            nextAlarmForCustomColor.visibility = GONE
            timeZoneForCustomColor.visibility = GONE
            nextAlarmIconForCustomColor.visibility = GONE
            return
        }

        val nextAlarmText = if (isTextUppercase(prefs)) nextAlarmTime.uppercase(locale) else nextAlarmTime

        if (WidgetDAO.isDigitalWidgetDefaultNextAlarmColor(prefs)) {
            nextAlarm.text = nextAlarmText
            nextAlarm.visibility = VISIBLE
            nextAlarmIcon.visibility = VISIBLE
            nextAlarmForCustomColor.visibility = GONE
            timeZoneForCustomColor.visibility = GONE
            nextAlarmIconForCustomColor.visibility = GONE
            nextAlarmIcon.typeface = ClockUtils.getAlarmIconTypeface(context)

            if (TextUtils.isEmpty(timeZoneSuffix)) {
                timeZone.visibility = GONE
            } else {
                timeZone.visibility = VISIBLE
                timeZone.text = timeZoneSuffix
            }
        } else {
            val customColor = WidgetDAO.getDigitalWidgetCustomNextAlarmColor(prefs)

            nextAlarm.visibility = GONE
            timeZone.visibility = GONE
            nextAlarmIcon.visibility = GONE
            nextAlarmForCustomColor.visibility = VISIBLE
            nextAlarmIconForCustomColor.visibility = VISIBLE
            nextAlarmIconForCustomColor.typeface = ClockUtils.getAlarmIconTypeface(context)
            nextAlarmIconForCustomColor.setTextColor(customColor)
            nextAlarmForCustomColor.text = nextAlarmText

            if (TextUtils.isEmpty(timeZoneSuffix)) {
                timeZoneForCustomColor.visibility = GONE
            } else {
                timeZoneForCustomColor.visibility = VISIBLE
                timeZoneForCustomColor.text = timeZoneSuffix
                timeZoneForCustomColor.setTextColor(customColor)
            }
        }
    }

    override fun configureSizerNextAlarmTitle(sizer: View, context: Context, prefs: SharedPreferences,
                                              nextAlarmTime: String, locale: Locale) {

        val nextAlarmTitle = AlarmUtils.getNextAlarmTitle(context)
        val labelIcon = sizer.findViewById<TextView>(getLabelIconViewId())
        val nextAlarmTitleView = sizer.findViewById<TextView>(getNextAlarmTitleViewId())
        val labelIconForCustomColor = sizer.findViewById<TextView>(getLabelIconCustomViewId())
        val nextAlarmTitleViewForCustomColor = sizer.findViewById<TextView>(getNextAlarmTitleCustomViewId())

        if (!WidgetDAO.isNextAlarmDisplayedOnDigitalWidget(prefs) || !WidgetDAO.isNextAlarmTitleDisplayedOnDigitalWidget(prefs)) {
            labelIcon.visibility = GONE
            nextAlarmTitleView.visibility = GONE
            labelIconForCustomColor.visibility = GONE
            nextAlarmTitleViewForCustomColor.visibility = GONE
            return
        }

        if (TextUtils.isEmpty(nextAlarmTime) || TextUtils.isEmpty(nextAlarmTitle)) {
            labelIcon.visibility = GONE
            nextAlarmTitleView.visibility = GONE
            labelIconForCustomColor.visibility = GONE
            nextAlarmTitleViewForCustomColor.visibility = GONE
            return
        }

        val nextAlarmTitleText = if (isTextUppercase(prefs)) nextAlarmTitle!!.uppercase(locale) else nextAlarmTitle

        if (WidgetDAO.isDigitalWidgetDefaultNextAlarmTitleColor(prefs)) {
            labelIcon.visibility = VISIBLE
            nextAlarmTitleView.visibility = VISIBLE
            labelIconForCustomColor.visibility = GONE
            nextAlarmTitleViewForCustomColor.visibility = GONE
            labelIcon.typeface = ClockUtils.getAlarmIconTypeface(context)
            nextAlarmTitleView.text = nextAlarmTitleText
        } else {
            val nextAlarmTitleColor = WidgetDAO.getDigitalWidgetCustomNextAlarmTitleColor(prefs)

            labelIcon.visibility = GONE
            nextAlarmTitleView.visibility = GONE
            labelIconForCustomColor.visibility = VISIBLE
            nextAlarmTitleViewForCustomColor.visibility = VISIBLE
            labelIconForCustomColor.typeface = ClockUtils.getAlarmIconTypeface(context)
            labelIconForCustomColor.setTextColor(nextAlarmTitleColor)
            nextAlarmTitleViewForCustomColor.text = nextAlarmTitleText
            nextAlarmTitleViewForCustomColor.setTextColor(nextAlarmTitleColor)
        }
    }

    override fun configureClockForMeasurement(sizer: View, measuredSizes: DigitalWidgetSizes,
                                              prefs: SharedPreferences) {

        val areSecondsDisplayed = WidgetDAO.areSecondsDisplayedOnDigitalWidget(prefs)
        val isAmPmHidden = WidgetDAO.isAmPmHiddenOnDigitalWidget(prefs)

        if (WidgetDAO.isDigitalWidgetDefaultClockColor(prefs)) {
            val clock = sizer.findViewById<TextClock>(getClockViewId())
            clock.text = WidgetUtils.getLongestTimeString(clock, areSecondsDisplayed, isAmPmHidden)
            clock.setTextSize(COMPLEX_UNIT_PX, measuredSizes.mWidgetFontSizePx.toFloat())
        } else {
            val clockForCustomColor = sizer.findViewById<TextClock>(getClockCustomViewId())
            clockForCustomColor.text = WidgetUtils.getLongestTimeString(clockForCustomColor, areSecondsDisplayed, isAmPmHidden)
            clockForCustomColor.setTextSize(COMPLEX_UNIT_PX, measuredSizes.mWidgetFontSizePx.toFloat())
            clockForCustomColor.text = WidgetUtils.getLongestTimeString(clockForCustomColor, areSecondsDisplayed, isAmPmHidden)
            clockForCustomColor.setTextSize(COMPLEX_UNIT_PX, measuredSizes.mWidgetFontSizePx.toFloat())
        }
    }

    override fun configureDateForMeasurement(sizer: View, measuredSizes: DigitalWidgetSizes,
                                             prefs: SharedPreferences) {

        val isTopDateDisplayed = WidgetDAO.isTopDateDisplayedOnDigitalWidget(prefs)

        if (WidgetDAO.isDigitalWidgetDefaultDateColor(prefs)) {
            val date = sizer.findViewById<TextView>(if (isTopDateDisplayed) getTopDateViewId() else getDateViewId())
            date.setTextSize(COMPLEX_UNIT_PX, measuredSizes.mFontSizePx.toFloat())
        } else {
            val dateForCustomColor = sizer.findViewById<TextView>(if (isTopDateDisplayed) getTopDateCustomViewId() else getDateCustomViewId())
            dateForCustomColor.setTextSize(COMPLEX_UNIT_PX, measuredSizes.mFontSizePx.toFloat())
        }
    }

    override fun configureNextAlarmForMeasurement(sizer: View, measuredSizes: DigitalWidgetSizes,
                                                  prefs: SharedPreferences) {

        if (WidgetDAO.isDigitalWidgetDefaultNextAlarmColor(prefs)) {
            val nextAlarm = sizer.findViewById<TextView>(getNextAlarmViewId())
            val timeZone = sizer.findViewById<TextView>(getTimeZoneViewId())
            val nextAlarmIcon = sizer.findViewById<TextView>(getNextAlarmIconId())

            nextAlarm.setTextSize(COMPLEX_UNIT_PX, measuredSizes.mFontSizePx.toFloat())
            timeZone.setTextSize(COMPLEX_UNIT_PX, measuredSizes.mTimeZoneFontSizePx.toFloat())
            nextAlarmIcon.setTextSize(COMPLEX_UNIT_PX, measuredSizes.mIconFontSizePx.toFloat())
            nextAlarmIcon.setPadding(measuredSizes.mIconPaddingPx, 0, measuredSizes.mIconPaddingPx, 0)
        } else {
            val nextAlarmForCustomColor = sizer.findViewById<TextView>(getNextAlarmCustomViewId())
            val timeZoneForCustomColor = sizer.findViewById<TextView>(getTimeZoneCustomViewId())
            val nextAlarmIconForCustomColor = sizer.findViewById<TextView>(getNextAlarmIconCustomId())

            nextAlarmForCustomColor.setTextSize(COMPLEX_UNIT_PX, measuredSizes.mFontSizePx.toFloat())
            timeZoneForCustomColor.setTextSize(COMPLEX_UNIT_PX, measuredSizes.mTimeZoneFontSizePx.toFloat())
            nextAlarmIconForCustomColor.setTextSize(COMPLEX_UNIT_PX, measuredSizes.mIconFontSizePx.toFloat())
            nextAlarmIconForCustomColor.setPadding(measuredSizes.mIconPaddingPx, 0, measuredSizes.mIconPaddingPx, 0)
        }

        if (WidgetDAO.isDigitalWidgetDefaultNextAlarmTitleColor(prefs)) {
            val labelIcon = sizer.findViewById<TextView>(getLabelIconViewId())
            val nextAlarmTitle = sizer.findViewById<TextView>(getNextAlarmTitleViewId())
            labelIcon.setTextSize(COMPLEX_UNIT_PX, measuredSizes.mIconFontSizePx.toFloat())
            labelIcon.setPadding(measuredSizes.mIconPaddingPx, 0, measuredSizes.mIconPaddingPx, 0)
            nextAlarmTitle.setTextSize(COMPLEX_UNIT_PX, measuredSizes.mFontSizePx.toFloat())
        } else {
            val labelIconForCustomColor = sizer.findViewById<TextView>(getLabelIconCustomViewId())
            val nextAlarmTitleForCustomColor = sizer.findViewById<TextView>(getNextAlarmTitleCustomViewId())
            labelIconForCustomColor.setTextSize(COMPLEX_UNIT_PX, measuredSizes.mIconFontSizePx.toFloat())
            labelIconForCustomColor.setPadding(measuredSizes.mIconPaddingPx, 0, measuredSizes.mIconPaddingPx, 0)
            nextAlarmTitleForCustomColor.setTextSize(COMPLEX_UNIT_PX, measuredSizes.mFontSizePx.toFloat())
        }
    }

    override fun finalizeMeasurement(sizer: View, measuredSizes: DigitalWidgetSizes, prefs: SharedPreferences) {
        if (WidgetDAO.isDigitalWidgetDefaultClockColor(prefs)) {
            val clock = sizer.findViewById<TextClock>(getClockViewId())
            measuredSizes.mMeasuredTextWidthPx = clock.measuredWidth
            measuredSizes.mMeasuredTextHeightPx = clock.measuredHeight
        } else {
            val clockForCustomColor = sizer.findViewById<TextClock>(getClockCustomViewId())
            measuredSizes.mMeasuredTextForCustomColorWidthPx = clockForCustomColor.measuredWidth
            measuredSizes.mMeasuredTextForCustomColorHeightPx = clockForCustomColor.measuredHeight
        }

        if (WidgetDAO.isDigitalWidgetDefaultNextAlarmColor(prefs)) {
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

        if (WidgetDAO.isDigitalWidgetDefaultNextAlarmTitleColor(prefs)) {
            val labelIcon = sizer.findViewById<TextView>(getLabelIconViewId())
            if (labelIcon.visibility == VISIBLE) {
                measuredSizes.mLabelBitmap = WidgetUtils.createBitmap(labelIcon)
            }
        } else {
            val labelIconForCustomColor = sizer.findViewById<TextView>(getLabelIconCustomViewId())
            if (labelIconForCustomColor.visibility == VISIBLE) {
                measuredSizes.mLabelBitmap = WidgetUtils.createBitmap(labelIconForCustomColor)
            }
        }
    }

    companion object {
        @Keep
        @JvmStatic
        fun updateAppWidget(context: Context, wm: AppWidgetManager, widgetId: Int) {
            DigitalAppWidgetProvider().relayoutWidget(context, wm, widgetId, wm.getAppWidgetOptions(widgetId))
        }
    }
}
