// SPDX-License-Identifier: GPL-3.0-only

package com.anshlabs.clock.clock

import com.anshlabs.clock.data.DataModel

/**
 * A container class that holds all user preferences and UI configurations specific to the main Clock and World Clock features.
 */
class ClockSettings {

    // --- Main Clock ---

    /** The overall style of the clock (e.g., Digital or Analog). */
    @JvmField
    var clockStyle: DataModel.ClockStyle? = null

    /** True if the clock uses a 24-hour format, false for 12-hour (AM/PM) format. */
    @JvmField
    var is24HourFormat: Boolean = false

    /** True if the clock should display the current seconds. */
    @JvmField
    var showSeconds: Boolean = false

    /** True if the upcoming scheduled alarm should be displayed under the clock. */
    @JvmField
    var isNextAlarmDisplayed: Boolean = false

    /** True if text elements (like AM/PM or date) should be forced to uppercase. */
    @JvmField
    var isTextUppercase: Boolean = false

    /** The size of the date. */
    @JvmField
    var dateSize: Int = 0

    // --- Digital Clock ---

    /** The font size used for the digital clock display. */
    @JvmField
    var digitalClockFontSize: Int = 0

    // --- Analog Clock ---

    /** The classic analog clock dial style. */
    @JvmField
    var clockDial: String? = null

    /** The Material analog clock dial style. */
    @JvmField
    var clockDialMaterial: String? = null

    /** The analog clock second hand style. */
    @JvmField
    var clockSecondHand: String? = null

    /** The resolved accent color (taking auto night mode into account) used to tint the analog clock components. */
    @JvmField
    var activeAccentColor: String? = null

    /** The size of the analog clock face, expressed as a percentage of the screen space. */
    @JvmField
    var analogClockSizePercent: Int = 0

    // --- City List (World Clock) ---

    /** The size of the city name. */
    @JvmField
    var cityNameSize: Int = 0

    /** The size of the city time difference. */
    @JvmField
    var cityTimeDifferenceSize: Int = 0

    /** The size of the city note. */
    @JvmField
    var cityNoteSize: Int = 0

    /** The size of the city digital clock. */
    @JvmField
    var cityDigitalClockSize: Int = 0

    /** The size of the city analog clock. */
    @JvmField
    var cityAnalogClockSize: Int = 0

    /** True if a secondary clock showing the home time zone should be displayed when traveling. */
    @JvmField
    var showHomeClock: Boolean = false

    /** True if a flag should be displayed next to the city name. */
    @JvmField
    var isCityFlagEnabled: Boolean = false

    /** True if custom notes or descriptions for saved cities are enabled and displayed. */
    @JvmField
    var isCityNoteEnabled: Boolean = false

    /** The sorting criteria used to order the selected cities in the World Clock list. */
    @JvmField
    var citySorting: String? = null
}
