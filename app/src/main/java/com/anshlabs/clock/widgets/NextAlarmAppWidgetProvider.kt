// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.drawable.Icon
import android.text.TextUtils
import android.util.DisplayMetrics
import android.util.TypedValue.COMPLEX_UNIT_PX
import android.view.View
import android.view.View.GONE
import android.view.View.VISIBLE
import android.widget.RemoteViews
import android.widget.TextView
import androidx.annotation.Keep
import com.anshlabs.clock.DeskClock
import com.anshlabs.clock.R
import com.anshlabs.clock.data.SettingsDAO
import com.anshlabs.clock.data.WidgetDAO
import com.anshlabs.clock.utils.AlarmUtils
import com.anshlabs.clock.utils.ClockUtils
import com.anshlabs.clock.utils.SdkUtils
import com.anshlabs.clock.utils.Utils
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
 * ⏰ THU 9:30 AM
 * 🏷️ Alarm title
 * </pre>
 *
 *
 * If no alarm is scheduled to ring in the future:
 * <pre>
 * No upcoming alarm
 * </pre>
 *
 *
 * This widget is scaling the font sizes to fit within the widget bounds chosen by the user without
 * any clipping. To do so it measures layouts offscreen using a range of font sizes in order to
 * choose optimal values.
 */
class NextAlarmAppWidgetProvider : BaseDigitalAppWidgetProvider() {

    override fun getLayoutWithShadowId(): Int {
        return R.layout.appwidget_next_alarm_with_shadow
    }

    override fun getLayoutWithoutShadowId(): Int {
        return R.layout.appwidget_next_alarm
    }

    override fun getSizerLayoutWithShadowId(): Int {
        return R.layout.appwidget_next_alarm_sizer_with_shadow
    }

    override fun getSizerLayoutWithoutShadowId(): Int {
        return R.layout.appwidget_next_alarm_sizer
    }

    override fun getWidgetViewId(): Int {
        return R.id.next_alarm_widget
    }

    override fun getTopDateViewId(): Int {
        return 0
    }

    override fun getDateViewId(): Int {
        return 0
    }

    override fun getClockViewId(): Int {
        return 0
    }

    override fun getClockHoursViewId(): Int {
        return 0
    }

    override fun getClockMinutesViewId(): Int {
        return 0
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
        return R.id.noAlarmTitle
    }

    override fun getLabelIconViewId(): Int {
        return R.id.labelIcon
    }

    override fun getNextAlarmTitleViewId(): Int {
        return R.id.nextAlarmTitle
    }

    override fun getWorldCityListViewId(): Int {
        return 0
    }

    override fun getClockCustomViewId(): Int {
        return 0
    }

    override fun getClockHoursCustomViewId(): Int {
        return 0
    }

    override fun getClockMinutesCustomViewId(): Int {
        return 0
    }

    override fun getTopDateCustomViewId(): Int {
        return 0
    }

    override fun getDateCustomViewId(): Int {
        return 0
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
        return R.id.noAlarmTitleForCustomColor
    }

    override fun getLabelIconCustomViewId(): Int {
        return R.id.labelIconForCustomColor
    }

    override fun getNextAlarmTitleCustomViewId(): Int {
        return R.id.nextAlarmTitleForCustomColor
    }

    override fun isTextUppercase(prefs: SharedPreferences): Boolean {
        return WidgetDAO.isTextUppercaseDisplayedOnNextAlarmWidget(prefs)
    }

    override fun isTextShadowDisplayed(prefs: SharedPreferences): Boolean {
        return WidgetDAO.isTextShadowDisplayedOnNextAlarmWidget(prefs)
    }

    override fun areWorldCitiesDisplayed(prefs: SharedPreferences): Boolean {
        return false
    }

    override fun isCityFlagEnabled(prefs: SharedPreferences): Boolean {
        return false
    }

    override fun isHorizontalPaddingApplied(prefs: SharedPreferences): Boolean {
        return WidgetDAO.isNextAlarmWidgetHorizontalPaddingApplied(prefs)
    }

    override fun getMaxWidgetFontSize(prefs: SharedPreferences): Int {
        return WidgetDAO.getNextAlarmWidgetMaxFontSize(prefs)
    }

    override fun getFontScaleFactor(): Float {
        return 3f
    }

    override fun getNextAlarmTime(context: Context): String {
        // Java passed a @Nullable value through; every consumer guards with TextUtils.isEmpty,
        // so an empty string follows exactly the same code path as the null Java produced.
        return AlarmUtils.getNextAlarm(context, false) ?: ""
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
    }

    override fun configureClock(rv: RemoteViews, prefs: SharedPreferences) {
    }

    override fun configureDate(rv: RemoteViews, context: Context, prefs: SharedPreferences,
                               locale: Locale) {
    }

    override fun configureNextAlarm(rv: RemoteViews, context: Context, prefs: SharedPreferences,
                                    nextAlarmTime: String, timeZoneSuffix: String, locale: Locale) {

        val localizedContext = Utils.getLocalizedContext(context, SettingsDAO.getLanguageCode(prefs))
        val isDefaultTitleColor = WidgetDAO.isNextAlarmWidgetDefaultTitleColor(prefs)
        val customTitleColor = WidgetDAO.getNextAlarmWidgetCustomTitleColor(prefs)

        if (TextUtils.isEmpty(nextAlarmTime)) {
            rv.setViewVisibility(getNextAlarmViewId(), GONE)
            rv.setViewVisibility(getNextAlarmIconId(), GONE)
            rv.setViewVisibility(getTimeZoneViewId(), GONE)
            rv.setViewVisibility(getNextAlarmCustomViewId(), GONE)
            rv.setViewVisibility(getTimeZoneCustomViewId(), GONE)
            rv.setViewVisibility(getNextAlarmIconCustomId(), GONE)

            val noAlarmTitle = localizedContext.getString(R.string.next_alarm_widget_title_no_alarm)
            val noAlarmTitleText = if (isTextUppercase(prefs)) noAlarmTitle.uppercase(locale) else noAlarmTitle

            if (isDefaultTitleColor) {
                rv.setViewVisibility(getNoAlarmTitleViewId(), VISIBLE)
                rv.setViewVisibility(getNoAlarmTitleCustomViewId(), GONE)
                rv.setTextViewText(getNoAlarmTitleViewId(), noAlarmTitleText)
            } else {
                rv.setViewVisibility(getNoAlarmTitleViewId(), GONE)
                rv.setViewVisibility(getNoAlarmTitleCustomViewId(), VISIBLE)
                rv.setTextColor(getNoAlarmTitleCustomViewId(), customTitleColor)
                rv.setTextViewText(getNoAlarmTitleCustomViewId(), noAlarmTitleText)
            }
        } else {
            rv.setViewVisibility(getNoAlarmTitleViewId(), GONE)
            rv.setViewVisibility(getNoAlarmTitleCustomViewId(), GONE)

            val nextAlarmText = if (isTextUppercase(prefs)) nextAlarmTime.uppercase(locale) else nextAlarmTime

            if (WidgetDAO.isNextAlarmWidgetDefaultAlarmColor(prefs)) {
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
                val customAlarmColor = WidgetDAO.getNextAlarmWidgetCustomAlarmColor(prefs)

                rv.setViewVisibility(getNextAlarmViewId(), GONE)
                rv.setViewVisibility(getTimeZoneViewId(), GONE)
                rv.setViewVisibility(getNextAlarmIconId(), GONE)
                rv.setViewVisibility(getNextAlarmCustomViewId(), VISIBLE)
                rv.setViewVisibility(getNextAlarmIconCustomId(), VISIBLE)
                rv.setTextColor(getNextAlarmCustomViewId(), customAlarmColor)
                rv.setTextViewText(getNextAlarmCustomViewId(), nextAlarmText)

                if (TextUtils.isEmpty(timeZoneSuffix)) {
                    rv.setViewVisibility(getTimeZoneCustomViewId(), GONE)
                } else {
                    rv.setViewVisibility(getTimeZoneCustomViewId(), VISIBLE)
                    rv.setTextViewText(getTimeZoneCustomViewId(), timeZoneSuffix)
                    rv.setTextColor(getTimeZoneCustomViewId(), customAlarmColor)
                }
            }
        }
    }

    override fun configureNextAlarmTitle(rv: RemoteViews, prefs: SharedPreferences, nextAlarmTime: String,
                                         nextAlarmTitle: String?, locale: Locale) {

        if (TextUtils.isEmpty(nextAlarmTime) || TextUtils.isEmpty(nextAlarmTitle)) {
            rv.setViewVisibility(getLabelIconViewId(), GONE)
            rv.setViewVisibility(getNextAlarmTitleViewId(), GONE)
            rv.setViewVisibility(getLabelIconCustomViewId(), GONE)
            rv.setViewVisibility(getNextAlarmTitleCustomViewId(), GONE)
            return
        }

        val nextAlarmTitleText = if (isTextUppercase(prefs)) nextAlarmTitle!!.uppercase(locale) else nextAlarmTitle

        if (WidgetDAO.isNextAlarmWidgetDefaultAlarmTitleColor(prefs)) {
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
            rv.setTextColor(getNextAlarmTitleCustomViewId(), WidgetDAO.getNextAlarmWidgetCustomAlarmTitleColor(prefs))
            rv.setTextViewText(getNextAlarmTitleCustomViewId(), nextAlarmTitleText)
        }
    }

    override fun configureBackground(rv: RemoteViews, context: Context, prefs: SharedPreferences,
                                     displayMetrics: DisplayMetrics, widthPx: Int, heightPx: Int) {

        if (!WidgetDAO.isBackgroundDisplayedOnNextAlarmWidget(prefs) || widthPx <= 0 || heightPx <= 0) {
            rv.setIcon(R.id.digitalWidgetBackground, METHOD_SET_IMAGE_ICON, null)
            return
        }

        val radius = dpToPx(
            (if (WidgetDAO.isNextAlarmWidgetBackgroundCornerRadiusCustomizable(prefs))
                WidgetDAO.getNextAlarmWidgetBackgroundCornerRadius(prefs)
            else
                DEFAULT_WIDGET_BACKGROUND_CORNER_RADIUS).toFloat(), displayMetrics).toInt()

        val color = WidgetDAO.getNextAlarmWidgetBackgroundColor(prefs)

        val isDefaultBackgroundColor = WidgetDAO.isNextAlarmWidgetDefaultBackgroundColor(prefs)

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
                val backgroundIcon = Icon.createWithResource(context, R.drawable.appwidget_digital_background)
                rv.setIcon(R.id.digitalWidgetBackground, METHOD_SET_IMAGE_ICON, backgroundIcon)
            } else {
                val icon = WidgetUtils.createRoundedIcon(widthPx, heightPx, color, radius)
                rv.setIcon(R.id.digitalWidgetBackground, METHOD_SET_IMAGE_ICON, icon)
            }
        }
    }

    override fun configureSizerClock(sizer: View, prefs: SharedPreferences) {
    }

    override fun configureSizerDate(sizer: View, context: Context, prefs: SharedPreferences,
                                    locale: Locale) {
    }

    override fun configureSizerNextAlarm(sizer: View, context: Context, prefs: SharedPreferences,
                                         nextAlarmTime: String, timeZoneSuffix: String, locale: Locale) {

        val localizedContext = Utils.getLocalizedContext(context, SettingsDAO.getLanguageCode(prefs))
        val nextAlarmIcon = sizer.findViewById<TextView>(getNextAlarmIconId())
        val nextAlarm = sizer.findViewById<TextView>(getNextAlarmViewId())
        val timeZone = sizer.findViewById<TextView>(getTimeZoneViewId())
        val nextAlarmIconForCustomColor = sizer.findViewById<TextView>(getNextAlarmIconCustomId())
        val nextAlarmForCustomColor = sizer.findViewById<TextView>(getNextAlarmCustomViewId())
        val timeZoneForCustomColor = sizer.findViewById<TextView>(getTimeZoneCustomViewId())
        val noAlarmTitle = sizer.findViewById<TextView>(getNoAlarmTitleViewId())
        val noAlarmTitleForCustomColor = sizer.findViewById<TextView>(getNoAlarmTitleCustomViewId())

        val isDefaultTitleColor = WidgetDAO.isNextAlarmWidgetDefaultTitleColor(prefs)
        val customTitleColor = WidgetDAO.getNextAlarmWidgetCustomTitleColor(prefs)
        val customAlarmColor = WidgetDAO.getNextAlarmWidgetCustomAlarmColor(prefs)

        if (TextUtils.isEmpty(nextAlarmTime)) {
            nextAlarm.visibility = GONE
            timeZone.visibility = GONE
            nextAlarmIcon.visibility = GONE
            nextAlarmForCustomColor.visibility = GONE
            timeZoneForCustomColor.visibility = GONE
            nextAlarmIconForCustomColor.visibility = GONE

            val noAlarm = localizedContext.getString(R.string.next_alarm_widget_title_no_alarm)
            val noAlarmText = if (isTextUppercase(prefs)) noAlarm.uppercase(locale) else noAlarm

            if (isDefaultTitleColor) {
                noAlarmTitle.visibility = VISIBLE
                noAlarmTitleForCustomColor.visibility = GONE
                noAlarmTitle.text = noAlarmText
            } else {
                noAlarmTitle.visibility = GONE
                noAlarmTitleForCustomColor.visibility = VISIBLE
                noAlarmTitleForCustomColor.text = noAlarmText
                noAlarmTitleForCustomColor.setTextColor(customTitleColor)
            }
        } else {
            noAlarmTitle.visibility = GONE
            noAlarmTitleForCustomColor.visibility = GONE

            val nextAlarmText = if (isTextUppercase(prefs)) nextAlarmTime.uppercase(locale) else nextAlarmTime

            if (WidgetDAO.isNextAlarmWidgetDefaultAlarmColor(prefs)) {
                nextAlarm.visibility = VISIBLE
                nextAlarmIcon.visibility = VISIBLE
                nextAlarmForCustomColor.visibility = GONE
                timeZoneForCustomColor.visibility = GONE
                nextAlarmIconForCustomColor.visibility = GONE
                nextAlarm.text = nextAlarmText
                nextAlarmIcon.typeface = ClockUtils.getAlarmIconTypeface(context)

                if (TextUtils.isEmpty(timeZoneSuffix)) {
                    timeZone.visibility = GONE
                } else {
                    timeZone.visibility = VISIBLE
                    timeZone.text = timeZoneSuffix
                }
            } else {
                nextAlarm.visibility = GONE
                timeZone.visibility = GONE
                nextAlarmIcon.visibility = GONE
                nextAlarmForCustomColor.visibility = VISIBLE
                nextAlarmIconForCustomColor.visibility = VISIBLE
                nextAlarmForCustomColor.text = nextAlarmText
                nextAlarmForCustomColor.setTextColor(customAlarmColor)
                nextAlarmIconForCustomColor.typeface = ClockUtils.getAlarmIconTypeface(context)
                nextAlarmIconForCustomColor.setTextColor(customAlarmColor)

                if (TextUtils.isEmpty(timeZoneSuffix)) {
                    timeZoneForCustomColor.visibility = GONE
                } else {
                    timeZoneForCustomColor.visibility = VISIBLE
                    timeZoneForCustomColor.text = timeZoneSuffix
                    timeZoneForCustomColor.setTextColor(customAlarmColor)
                }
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

        if (TextUtils.isEmpty(nextAlarmTime) || TextUtils.isEmpty(nextAlarmTitle)) {
            labelIcon.visibility = GONE
            nextAlarmTitleView.visibility = GONE
            labelIconForCustomColor.visibility = GONE
            nextAlarmTitleViewForCustomColor.visibility = GONE
            return
        }

        val nextAlarmTitleText = if (isTextUppercase(prefs)) nextAlarmTitle!!.uppercase(locale) else nextAlarmTitle

        if (WidgetDAO.isNextAlarmWidgetDefaultAlarmTitleColor(prefs)) {
            labelIcon.visibility = VISIBLE
            nextAlarmTitleView.visibility = VISIBLE
            labelIconForCustomColor.visibility = GONE
            nextAlarmTitleViewForCustomColor.visibility = GONE
            labelIcon.typeface = ClockUtils.getAlarmIconTypeface(context)
            nextAlarmTitleView.text = nextAlarmTitleText
        } else {
            val nextAlarmTitleColor = WidgetDAO.getNextAlarmWidgetCustomAlarmTitleColor(prefs)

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
    }

    override fun configureDateForMeasurement(sizer: View, measuredSizes: DigitalWidgetSizes,
                                             prefs: SharedPreferences) {
    }

    override fun configureNextAlarmForMeasurement(sizer: View, measuredSizes: DigitalWidgetSizes,
                                                  prefs: SharedPreferences) {

        if (WidgetDAO.isNextAlarmWidgetDefaultAlarmColor(prefs)) {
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

        if (WidgetDAO.isNextAlarmWidgetDefaultTitleColor(prefs)) {
            val nextAlarmText = sizer.findViewById<TextView>(getNoAlarmTitleViewId())
            nextAlarmText.setTextSize(COMPLEX_UNIT_PX, measuredSizes.mFontSizePx.toFloat())
        } else {
            val nextAlarmTextForCustomColor = sizer.findViewById<TextView>(getNoAlarmTitleCustomViewId())
            nextAlarmTextForCustomColor.setTextSize(COMPLEX_UNIT_PX, measuredSizes.mFontSizePx.toFloat())
        }

        if (WidgetDAO.isNextAlarmWidgetDefaultAlarmTitleColor(prefs)) {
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
        if (WidgetDAO.isNextAlarmWidgetDefaultAlarmColor(prefs)) {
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

        if (WidgetDAO.isNextAlarmWidgetDefaultAlarmTitleColor(prefs)) {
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

    override fun getClockIntent(context: Context): Intent {
        val intent = super.getClockIntent(context)
        intent.action = DeskClock.ACTION_SHOW_ALARMS_FROM_NEXT_ALARM_WIDGET

        return intent
    }

    companion object {
        @Keep
        @JvmStatic
        fun updateAppWidget(context: Context, wm: AppWidgetManager, widgetId: Int) {
            NextAlarmAppWidgetProvider().relayoutWidget(context, wm, widgetId, wm.getAppWidgetOptions(widgetId))
        }
    }
}
