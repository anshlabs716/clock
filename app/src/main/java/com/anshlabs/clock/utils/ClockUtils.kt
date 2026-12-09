// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.utils

import android.content.Context
import android.graphics.Typeface
import android.text.Spannable
import android.text.SpannableString
import android.text.Spanned
import android.text.format.DateFormat
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.View
import android.widget.TextClock
import android.widget.TextView

import androidx.core.util.TypedValueCompat.dpToPx

import com.anshlabs.clock.R
import com.anshlabs.clock.data.DataModel
import com.anshlabs.clock.settings.PreferencesDefaultValues.DEFAULT_ANALOG_CLOCK_SIZE
import com.anshlabs.clock.uicomponents.AnalogClock
import com.anshlabs.clock.uicomponents.CustomTypefaceSpan

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Collection
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class ClockUtils {

    companion object {

        /**
         * Configure the analog clock that is visible to display seconds.
         * If the analog clock is not visible, it never displays seconds to avoid it scheduling unnecessary
         * ticking runnable.
         */
        @JvmStatic
        fun setAnalogClockSecondsEnabled(clockStyle: DataModel.ClockStyle, analogClock: AnalogClock,
                                         displaySeconds: Boolean) {

            when (clockStyle) {
                DataModel.ClockStyle.ANALOG, DataModel.ClockStyle.ANALOG_MATERIAL -> {
                    analogClock.enableSeconds(displaySeconds)
                    return
                }
                DataModel.ClockStyle.DIGITAL -> {
                    analogClock.enableSeconds(false)
                    return
                }
            }

            throw IllegalStateException("unexpected clock style: " + clockStyle)
        }

        /**
         * Set whether the digital or analog clock should be displayed in the application.
         * Returns the view to be displayed.
         *
         * @param digitalClock if the view concerned is the digital clock
         * @param analogClock  if the view concerned is the analog clock
         */
        @JvmStatic
        fun setClockStyle(clockStyle: DataModel.ClockStyle, digitalClock: View, analogClock: View) {
            when (clockStyle) {
                DataModel.ClockStyle.ANALOG, DataModel.ClockStyle.ANALOG_MATERIAL -> {
                    analogClock.visibility = View.VISIBLE
                    digitalClock.visibility = View.GONE
                    return
                }
                DataModel.ClockStyle.DIGITAL -> {
                    digitalClock.visibility = View.VISIBLE
                    analogClock.visibility = View.GONE
                    return
                }
            }

            throw IllegalStateException("unexpected clock style: " + clockStyle)
        }

        /**
         * Adjusts the size of the analog clock view based on the current screen orientation.
         *
         * @param analogClock    the analog clock view whose size should be adjusted
         * @param displayMetrics the display metrics containing screen size and density
         * @param sizePercent    the analog clock size defined in the settings
         */
        @JvmStatic
        fun adjustAnalogClockSize(analogClock: View, displayMetrics: DisplayMetrics, sizePercent: Float,
                                  isCityClock: Boolean, isTablet: Boolean, isLandscape: Boolean) {

            val factor = computeFactor(sizePercent)

            val baseSize: Int

            if (isCityClock) {
                baseSize = dpToPx(if (isTablet) 150f else 80f, displayMetrics).toInt()
            } else {
                val screenHeight = displayMetrics.heightPixels

                baseSize = if (isLandscape)
                    (screenHeight / 2.6).toInt()
                else
                    (screenHeight / 3.8).toInt()
            }

            val finalSize = (baseSize * factor).toInt()

            analogClock.layoutParams.height = finalSize
            analogClock.layoutParams.width = finalSize

            analogClock.requestLayout()
        }

        /**
         * Computes a scaling factor for the analog clock size based on a user-defined
         * percentage value. The percentage ranges from 1 to 100 and is mapped to a
         * size multiplier between 0.5× and 1.2×. Values from 1 to 70 scale linearly
         * from 0.5× to 1.0×, while values from 70 to 100 scale from 1.0× to 1.2×.
         *
         * @param sizePercent the user-selected size percentage (1–100)
         * @return the computed scaling factor to apply to the base clock size
         */
        private fun computeFactor(sizePercent: Float): Float {
            return if (sizePercent <= DEFAULT_ANALOG_CLOCK_SIZE) {
                // 1 → 70  => 0.5 → 1.0
                0.5f + (sizePercent - 1) / 69f * 0.5f
            } else {
                // 70 → 100 => 1.0 → 1.2
                1.0f + (sizePercent - 70) / 30f * 0.2f
            }
        }

        /**
         * Formats the time in the TextClock according to the Locale with a special
         * formatting treatment for the am/pm label.
         *
         * @param clock                 TextClock to format
         * @param includeSeconds        whether to include seconds in the clock's time
         * @param amPmRatio             a value between 0 and 1 that is the ratio of the relative size of the am/pm string to the time string
         * @param amPmTypeface          the {@link Typeface} applied to the am/pm text
         * @param fallbackFontFamily    the fallback font family used if amPmTypeface is null
         * @param textStyle             the font style (e.g., 'Typeface.BOLD') to apply to the am/pm text
         * @param addScreensaverPadding {@code true} if an EM space should be added around the am/pm text
         *                              to prevent it from being cut off on some screensavers
         */
        @JvmStatic
        fun setDigitalClockTimeFormat(clock: TextClock?, includeSeconds: Boolean, amPmRatio: Float,
                                      amPmTypeface: Typeface?, fallbackFontFamily: String, textStyle: Int,
                                      addScreensaverPadding: Boolean) {
            if (clock != null) {
                // Get the best format for 12 hours mode according to the locale
                clock.format12Hour = get12ModeFormat(includeSeconds, amPmRatio, amPmTypeface, fallbackFontFamily, textStyle, addScreensaverPadding)
                // Get the best format for 24 hours mode according to the locale
                clock.format24Hour = get24ModeFormat(includeSeconds, addScreensaverPadding)
            }
        }

        /**
         * @param includeSeconds        whether to include seconds in the time string
         * @param amPmRatio             a value between 0 and 1 that is the ratio of the relative size of the am/pm string to the time string
         * @param amPmTypeface          the {@link Typeface} applied to the am/pm text
         * @param fallbackFontFamily    the fallback font family used if amPmTypeface is null
         * @param textStyle             the font style (e.g., 'Typeface.BOLD') to apply to the am/pm text
         * @param addScreensaverPadding {@code true} if an EM space should be added around the am/pm text
         *                              to prevent it from being cut off on some screensavers
         * @return a formatted CharSequence for 12-hour mode time, with styled AM/PM text
         */
        @JvmStatic
        fun get12ModeFormat(includeSeconds: Boolean, amPmRatio: Float, amPmTypeface: Typeface?,
                            fallbackFontFamily: String, textStyle: Int, addScreensaverPadding: Boolean): CharSequence {

            var pattern = DateFormat.getBestDateTimePattern(Locale.getDefault(), if (includeSeconds) "hmsa" else "hma")

            // Replace spaces with "Hair Space"
            pattern = pattern.replace("\\s".toRegex(), " ")

            if (amPmRatio <= 0) {
                pattern = pattern.replace(" a", "").trim()
            } else if (addScreensaverPadding) {
                // For screensaver, add an "EM Space" (\u2003) at the end of the AM/PM to prevent
                // its display from being cut off on some devices.
                pattern = "\u2003" + pattern.replace("a", "a" + "\u2003")
            }

            // Build a spannable so that the am/pm will be formatted
            val amPmPos = pattern.indexOf('a')
            if (amPmPos == -1) {
                return pattern
            }

            val sp: Spannable = SpannableString(pattern)
            sp.setSpan(RelativeSizeSpan(amPmRatio), amPmPos, amPmPos + 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)

            if (amPmTypeface != null) {
                if (SdkUtils.isAtLeastAndroid9()) {
                    sp.setSpan(TypefaceSpan(amPmTypeface), amPmPos, amPmPos + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                } else {
                    sp.setSpan(CustomTypefaceSpan(amPmTypeface), amPmPos, amPmPos + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            } else {
                sp.setSpan(TypefaceSpan(fallbackFontFamily), amPmPos, amPmPos + 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }

            sp.setSpan(StyleSpan(textStyle), amPmPos, amPmPos + 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)

            return sp
        }

        @JvmStatic
        fun get24ModeFormat(includeSeconds: Boolean, isScreensaver: Boolean): CharSequence {
            if (isScreensaver) {
                // For screensaver, add an "EM Space" (\u2003) at the end of the time to prevent
                // its display from being cut off on some devices.
                return ("\u2003"
                    + DateFormat.getBestDateTimePattern(Locale.getDefault(), if (includeSeconds) "Hms" else "Hm")
                    + "\u2003")
            } else {
                return DateFormat.getBestDateTimePattern(Locale.getDefault(), if (includeSeconds) "Hms" else "Hm")
            }
        }

        /**
         * Clock views can call this to refresh their date.
         */
        @JvmStatic
        fun updateDate(dateSkeleton: String, descriptionSkeleton: String, clock: View,
                       dateSize: Int, isUppercase: Boolean) {

            val dateDisplay = clock.findViewById<TextView>(R.id.date)

            if (dateDisplay == null) {
                return
            }

            val locale = Utils.getLocaleFromContext(clock.context)
            val datePattern = DateFormat.getBestDateTimePattern(locale, dateSkeleton)
            val descriptionPattern = DateFormat.getBestDateTimePattern(locale, descriptionSkeleton)

            val now = Date()
            val formattedDate = SimpleDateFormat(datePattern, locale).format(now)
            val dateText: CharSequence = "\u2009" + FormattedTextUtils.capitalizeFirstLetter(formattedDate, locale) + "\u2009"

            dateDisplay.isAllCaps = isUppercase
            dateDisplay.text = dateText
            dateDisplay.setTextSize(TypedValue.COMPLEX_UNIT_SP, dateSize.toFloat())
            dateDisplay.visibility = View.VISIBLE
            dateDisplay.contentDescription = SimpleDateFormat(descriptionPattern, locale).format(now)
        }

        /**
         * Applies a bold font to the date.
         */
        @JvmStatic
        fun applyBoldDateTypeface(clock: View, boldTypeface: Typeface) {
            val date = clock.findViewById<TextView>(R.id.date)

            if (date == null) {
                return
            }

            date.typeface = boldTypeface
        }

        /**
         * Given a point in time, return the subsequent moment any of the time zones changes days.
         * e.g. Given 8:00pm on 1/1/2016 and time zones in LA and NY this method would return a Date for
         * midnight on 1/2/2016 in the NY timezone since it changes days first.
         *
         * @param time  a point in time from which to compute midnight on the subsequent day
         * @param zones a collection of time zones
         * @return the nearest point in the future at which any of the time zones changes days
         */
        @JvmStatic
        fun getNextDay(time: Date, zones: Collection<TimeZone>): Date? {
            var next: Calendar? = null
            for (tz in zones) {
                val c = Calendar.getInstance(tz)
                c.time = time

                // Advance to the next day.
                c.add(Calendar.DAY_OF_YEAR, 1)

                // Reset the time to midnight.
                c.set(Calendar.HOUR_OF_DAY, 0)
                c.set(Calendar.MINUTE, 0)
                c.set(Calendar.SECOND, 0)
                c.set(Calendar.MILLISECOND, 0)

                if (next == null || c.compareTo(next) < 0) {
                    next = c
                }
            }

            return next?.time
        }

        /**
         * Apply the clock icon font to the next alarm view.
         */
        @JvmStatic
        fun setClockIconTypeface(clock: View) {
            val nextAlarmIconView = clock.findViewById<TextView>(R.id.nextAlarmIcon)
            nextAlarmIconView?.typeface = getAlarmIconTypeface(clock.context)
        }

        /**
         * <ul>
         *     <li>To display the alarm clock in this font, use the character {@link R.string#clock_emoji}.</li>
         *     <li>To display the label in this font, use the character {@link R.string#label_emoji}.</li>
         * </ul>
         *
         * @return a special font containing a glyph that draws an alarm clock or a label.
         */
        @JvmStatic
        fun getAlarmIconTypeface(context: Context): Typeface {
            return Typeface.createFromAsset(context.assets, "fonts/clock.ttf")
        }
    }
}
