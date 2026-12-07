// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.uidata

import android.content.Context
import android.graphics.Typeface
import android.util.DisplayMetrics

import androidx.annotation.StringRes

import com.anshlabs.clock.R

import java.util.Locale

/**
 * A container class that groups UI-related configurations.
 * This helps avoid "Long Parameter List" code smells in Adapters and ViewHolders by bundling related variables together
 * (Parameter Object Pattern).
 */
class UiConfig {

    /**
     * Groups typeface configurations used across the application.
     *
     * @param general        The standard regular typeface.
     * @param bold           The bold version of the general typeface.
     * @param alarmClockFont The specific digital font used for alarm clocks (can be null if not needed).
     * @param timerFont      The specific font used for timers (can be null if not needed).
     */
    data class Fonts(
        val general: Typeface,
        val bold: Typeface,
        val alarmClockFont: Typeface?,
        val timerFont: Typeface?,
        val clockFont: Typeface?,
        val clockBoldFont: Typeface?
    )

    /**
     * Groups date localization and formatting patterns.
     *
     * @param locale          The current locale of the device.
     * @param pattern         The standard date format pattern (e.g., without year).
     * @param patternWithYear The date format pattern including the year.
     */
    data class DateFormat(
        val locale: Locale,
        val pattern: String,
        val patternWithYear: String
    )

    /**
     * Groups time formatting patterns, typically used for clocks and timers.
     *
     * @param locale        The current locale of the device.
     * @param pattern12     The time format pattern for 12-hour mode (AM/PM).
     * @param pattern24     The time format pattern for 24-hour mode.
     * @param is24HoursMode {@code true} if the time is in 24-hour format; 12-hour mode otherwise.
     */
    data class TimeFormat(
        val locale: Locale,
        val pattern12: String,
        val pattern24: String,
        val is24HoursMode: Boolean
    )

    /**
     * Groups display metrics and layout state flags.
     *
     * @param metrics     The display metrics containing screen size and density.
     * @param isTablet    {@code true} if the device is currently using a tablet layout; {@code false} otherwise.
     * @param isPortrait  {@code true} if the device is in portrait orientation; {@code false} otherwise.
     * @param isLandscape {@code true} if the device is in landscape orientation; {@code false} otherwise.
     * @param isRtl       {@code true} if the layout direction is Right-To-Left (RTL); {@code false} otherwise.
     */
    data class Screen(
        val metrics: DisplayMetrics,
        val isTablet: Boolean,
        val isPortrait: Boolean,
        val isLandscape: Boolean,
        val isRtl: Boolean
    )

    /**
     * Groups theme and card styling configurations used across the application.
     *
     * @param isBackgroundDisplayed {@code true} if the card background color should be displayed.
     * @param isBorderDisplayed     {@code true} if a border stroke should be drawn around the cards.
     * @param isAmoledDarkMode      {@code true} if the pure black AMOLED dark mode is currently active.
     */
    data class CardStyle(
        val isBackgroundDisplayed: Boolean,
        val isBorderDisplayed: Boolean,
        val isAmoledDarkMode: Boolean
    )

    /**
     * Groups global user haptics settings.
     *
     * @param isVibrationsEnabled {@code true} if haptic feedback is allowed globally.
     */
    data class Haptics(
        val isVibrationsEnabled: Boolean
    )

    /**
     * Helper class to hold formatted button string data.
     */
    data class ButtonTimeConfig(
        val isZero: Boolean,
        val text: String,
        val contentDescription: String
    )

    companion object {

        /**
         * Formats total seconds into a ButtonTimeConfig object containing text and content description.
         */
        @JvmStatic
        fun formatButtonTime(
            context: Context,
            locale: Locale,
            totalSeconds: Long,
            isRemoveType: Boolean,
            @StringRes descMinutesResId: Int,
            @StringRes descMinutesSecsResId: Int
        ): ButtonTimeConfig {

            val isZero = totalSeconds == 0L
            val minutes = totalSeconds / 60
            val seconds = totalSeconds % 60

            val buttonTimeFormatted = String.format(
                locale,
                if (minutes < 10) "%d:%02d" else "%02d:%02d",
                minutes,
                seconds
            )

            val prefix = if (isRemoveType) "- " else "+ "
            val text = prefix + context.getString(R.string.timer_add_remove_custom_time, buttonTimeFormatted)

            val contentDescription = if (descMinutesResId == 0) ""
            else if (seconds == 0L) context.getString(descMinutesResId, minutes.toString())
            else context.getString(descMinutesSecsResId, minutes.toString(), seconds.toString())

            return ButtonTimeConfig(isZero, text, contentDescription)
        }
    }
}
